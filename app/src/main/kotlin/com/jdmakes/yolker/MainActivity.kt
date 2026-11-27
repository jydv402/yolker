package com.jdmakes.yolker

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jdmakes.yolker.ui.navigation.YolkerApp
import com.jdmakes.yolker.ui.theme.ThemePrefs
import com.jdmakes.yolker.ui.theme.YolkerTheme
import com.jdmakes.yolker.ui.theme.resolveDarkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val themePrefs = ThemePrefs(this)

        setContent {
            var themeMode by remember { mutableStateOf(themePrefs.loadThemeMode()) }
            var dynamicColor by remember { mutableStateOf(themePrefs.loadDynamicColor()) }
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
                YolkerApp(
                    themeMode = themeMode,
                    dynamicColor = dynamicColor,
                    onThemeModeChange = { nextMode ->
                        themeMode = nextMode
                        themePrefs.saveThemeMode(nextMode)
                    },
                    onDynamicColorChange = { enabled ->
                        dynamicColor = enabled
                        themePrefs.saveDynamicColor(enabled)
                    },
                    onExitApp = { moveTaskToBack(true) },
                )
            }
        }
    }

    private companion object {
        // Standard Android edge-to-edge scrim values for 3-button navigation bars.
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
