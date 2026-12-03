package com.jdmakes.yolker

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.animation.PathInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.jdmakes.yolker.ui.navigation.YolkerApp
import com.jdmakes.yolker.ui.onboarding.OnboardingScreen
import com.jdmakes.yolker.ui.theme.YolkerTheme
import com.jdmakes.yolker.ui.theme.resolveDarkTheme

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        splashScreen.setOnExitAnimationListener { splashScreenView ->
            val fadeOut = ObjectAnimator.ofFloat(splashScreenView.view, View.ALPHA, 1f, 0f)
            val scaleX = ObjectAnimator.ofFloat(splashScreenView.view, View.SCALE_X, 1f, 0.94f)
            val scaleY = ObjectAnimator.ofFloat(splashScreenView.view, View.SCALE_Y, 1f, 0.94f)
            AnimatorSet().apply {
                playTogether(fadeOut, scaleX, scaleY)
                duration = 220L
                interpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
                doOnEnd { splashScreenView.remove() }
                start()
            }
        }

        val container = (application as YolkerApplication).container
        container.appUpdateController.cleanupStaleApksOnStartup()
        val prefsStore = container.prefsStore
        val startWithOnboarding = prefsStore.shouldShowOnboarding()
        if (!startWithOnboarding) {
            container.liveStickerSource.ensureLoaded()
        }

        setContent {
            var themeMode by remember { mutableStateOf(prefsStore.loadThemeMode()) }
            var dynamicColor by remember { mutableStateOf(prefsStore.loadDynamicColor()) }
            var showOnboarding by remember { mutableStateOf(startWithOnboarding) }
            val darkTheme = resolveDarkTheme(themeMode)

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        Color.TRANSPARENT,
                        Color.TRANSPARENT,
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        LIGHT_SCRIM,
                        DARK_SCRIM,
                    ) { darkTheme },
                )
                onDispose {}
            }

            YolkerTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColor,
            ) {
                val motionScheme = MaterialTheme.motionScheme
                AnimatedContent(
                    targetState = showOnboarding,
                    transitionSpec = {
                        (fadeIn(motionScheme.slowEffectsSpec()) +
                            scaleIn(
                                initialScale = 0.96f,
                                animationSpec = motionScheme.defaultSpatialSpec(),
                            )) togetherWith fadeOut(motionScheme.fastEffectsSpec())
                    },
                    label = "root_onboarding_gate",
                ) { isOnboarding ->
                    if (isOnboarding) {
                        OnboardingScreen(
                            onCompleteOnboarding = {
                                prefsStore.saveOnboardingCompleted(true)
                                container.liveStickerSource.ensureLoaded()
                                showOnboarding = false
                            },
                        )
                    } else {
                        YolkerApp(
                            themeMode = themeMode,
                            dynamicColor = dynamicColor,
                            onThemeModeChange = { nextMode ->
                                themeMode = nextMode
                                prefsStore.saveThemeMode(nextMode)
                            },
                            onDynamicColorChange = { enabled ->
                                dynamicColor = enabled
                                prefsStore.saveDynamicColor(enabled)
                            },
                        )
                    }
                }
            }
        }
    }

    private companion object {
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
