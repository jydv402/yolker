package com.jdmakes.yolker.ui.onboarding

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jdmakes.yolker.R
import com.jdmakes.yolker.YolkerApplication
import com.jdmakes.yolker.data.FolderAccessState
import com.jdmakes.yolker.data.PickFolderResult
import com.jdmakes.yolker.data.SafScanner
import com.jdmakes.yolker.data.WhatsAppMediaFolder
import com.jdmakes.yolker.ime.ImeSetupHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

private const val ONBOARDING_PAGE_COUNT = 2

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingScreen(
    onCompleteOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val container = (context.applicationContext as YolkerApplication).container
    val safScanner = container.safScanner
    val liveStickerSource = container.liveStickerSource

    val pagerState = rememberPagerState(pageCount = { ONBOARDING_PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var mediaAccess by remember { mutableStateOf<FolderAccessState>(FolderAccessState.NotPicked) }
    var connectedSubfolders by remember { mutableStateOf<Set<WhatsAppMediaFolder>>(emptySet()) }
    var imeEnabled by remember { mutableStateOf(ImeSetupHelper.isYolkerImeEnabled(context)) }
    var isProcessingFolder by remember { mutableStateOf(false) }

    fun refreshSetupState() {
        imeEnabled = ImeSetupHelper.isYolkerImeEnabled(context)
        scope.launch {
            val access = safScanner.checkMediaAccess()
            mediaAccess = access
            connectedSubfolders = if (access is FolderAccessState.Ready) {
                safScanner.inspectConnectedSubfolders(access.treeUri)
            } else {
                emptySet()
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshSetupState()
    }

    LifecycleResumeEffect(Unit) {
        refreshSetupState()
        onPauseOrDispose {}
    }

    BackHandler(enabled = pagerState.currentPage > 0) {
        scope.launch {
            pagerState.animateScrollToPage(pagerState.currentPage - 1)
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingFolder = true
            try {
                when (val result = liveStickerSource.inspectAndScanPickedFolder(uri)) {
                    is PickFolderResult.Accepted -> {
                        mediaAccess = FolderAccessState.Ready(result.treeUri)
                        connectedSubfolders = safScanner.inspectConnectedSubfolders(result.treeUri)
                        snackbarHostState.showSnackbar("Connected WhatsApp Media.")
                    }

                    is PickFolderResult.WrongFolder,
                    is PickFolderResult.MissingSubfolders,
                    is PickFolderResult.Failed,
                    -> {
                        SafScanner.formatFolderPickError(result)?.let { msg ->
                            snackbarHostState.showSnackbar(msg)
                        }
                        refreshSetupState()
                    }
                }
            } finally {
                isProcessingFolder = false
            }
        }
    }

    val isMediaReady = mediaAccess is FolderAccessState.Ready

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            OnboardingBottomBar(
                currentPage = pagerState.currentPage,
                isMediaReady = isMediaReady,
                onBack = {
                    scope.launch { pagerState.animateScrollToPage(0) }
                },
                onNext = {
                    scope.launch { pagerState.animateScrollToPage(1) }
                },
                onFinish = onCompleteOnboarding,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PixelStepIndicator(
                currentPage = pagerState.currentPage,
                totalPages = ONBOARDING_PAGE_COUNT,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            )

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { page ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    when (page) {
                        0 -> WelcomeOnboardingPage(
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .fillMaxSize(),
                        )

                        else -> SetupOnboardingPage(
                            mediaAccess = mediaAccess,
                            connectedSubfolders = connectedSubfolders,
                            isProcessingFolder = isProcessingFolder,
                            imeEnabled = imeEnabled,
                            onSelectMediaFolder = {
                                folderPicker.launch(safScanner.initialMediaUriHint())
                            },
                            onOpenKeyboardSettings = {
                                ImeSetupHelper.openKeyboardSettings(context)
                            },
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PixelStepIndicator(
    currentPage: Int,
    totalPages: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(totalPages) { index ->
                val isSelected = index == currentPage
                val pillWidth by animateDpAsState(
                    targetValue = if (isSelected) 32.dp else 10.dp,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "step_pill_width",
                )
                val pillColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "step_pill_color",
                )
                Box(
                    modifier = Modifier
                        .size(width = pillWidth, height = 8.dp)
                        .clip(CircleShape)
                        .background(pillColor),
                )
            }
        }

        Text(
            text = "Step ${currentPage + 1} of $totalPages",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OnboardingBottomBar(
    currentPage: Int,
    isMediaReady: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onFinish: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedVisibility(
                    visible = currentPage > 0,
                    enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                    exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
                ) {
                    TextButton(
                        onClick = onBack,
                        shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
                    ) {
                        Text("Back")
                    }
                }

                if (currentPage == 0) {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                val motionScheme = MaterialTheme.motionScheme
                AnimatedContent(
                    targetState = currentPage,
                    transitionSpec = {
                        (fadeIn(motionScheme.fastEffectsSpec()) +
                            scaleIn(
                                initialScale = 0.94f,
                                animationSpec = motionScheme.fastSpatialSpec(),
                            )) togetherWith
                            (fadeOut(motionScheme.fastEffectsSpec()) +
                                scaleOut(
                                    targetScale = 0.94f,
                                    animationSpec = motionScheme.fastSpatialSpec(),
                                ))
                    },
                    label = "onboarding_primary_cta",
                ) { page ->
                    if (page == 0) {
                        Button(
                            onClick = onNext,
                            shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                            contentPadding = ButtonDefaults.contentPaddingFor(
                                ButtonDefaults.MediumContainerHeight,
                                hasEndIcon = true,
                            ),
                            modifier = Modifier.height(ButtonDefaults.MediumContainerHeight),
                        ) {
                            Text(
                                text = "Get started",
                                style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                            )
                            Spacer(modifier = Modifier.width(ButtonDefaults.iconSpacingFor(ButtonDefaults.MediumContainerHeight)))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)),
                            )
                        }
                    } else {
                        Button(
                            onClick = onFinish,
                            enabled = isMediaReady,
                            shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                            contentPadding = ButtonDefaults.contentPaddingFor(
                                ButtonDefaults.MediumContainerHeight,
                                hasStartIcon = isMediaReady,
                            ),
                            modifier = Modifier.height(ButtonDefaults.MediumContainerHeight),
                        ) {
                            if (isMediaReady) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)),
                                )
                                Spacer(modifier = Modifier.width(ButtonDefaults.iconSpacingFor(ButtonDefaults.MediumContainerHeight)))
                            }
                            Text(
                                text = "Open Yolker",
                                style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WelcomeOnboardingPage(
    modifier: Modifier = Modifier,
) {
    var revealedSteps by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        revealedSteps = 1
        delay(80L)
        revealedSteps = 2
        delay(80L)
        revealedSteps = 3
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        HeroMascotStage(
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp),
        )

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Your WhatsApp media, cleanly organized",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Browse stickers, send animated stickers from any chat, and replay statuses, video notes, and voice messages. Everything in one place.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(22.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CapabilityRow(
                visible = revealedSteps >= 1,
                title = "Stickers & Custom Packs",
                subtitle = "Load stickers right from storage and organize favorites into packs.",
                icon = Icons.Rounded.Collections,
                badgeShape = MaterialShapes.Cookie9Sided.toShape(),
                badgeColor = MaterialTheme.colorScheme.primaryContainer,
                badgeTint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            CapabilityRow(
                visible = revealedSteps >= 2,
                title = "Yolker Sticker Keyboard",
                subtitle = "Drop static or animated stickers straight into WhatsApp & chat apps.",
                icon = Icons.Rounded.Keyboard,
                badgeShape = MaterialShapes.Clover4Leaf.toShape(),
                badgeColor = MaterialTheme.colorScheme.secondaryContainer,
                badgeTint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            CapabilityRow(
                visible = revealedSteps >= 3,
                title = "Statuses, Video & Voice Notes",
                subtitle = "See and save Status media, Video notes, or Voice notes in a breeze.",
                icon = Icons.Rounded.AutoAwesomeMotion,
                badgeShape = MaterialShapes.SoftBurst.toShape(),
                badgeColor = MaterialTheme.colorScheme.tertiaryContainer,
                badgeTint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HeroMascotStage(
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "welcome_hero")
    val haloRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "halo_rotation",
    )
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "float_phase",
    )

    var shapeStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2_400L)
            shapeStep = (shapeStep + 1) % 4
        }
    }

    val mascotScale = 1f + 0.028f * sin(phase)
    val badgeShapes = listOf(
        MaterialShapes.Sunny.toShape(),
        MaterialShapes.Cookie9Sided.toShape(),
        MaterialShapes.Clover4Leaf.toShape(),
        MaterialShapes.Flower.toShape(),
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(196.dp)
                .graphicsLayer { rotationZ = haloRotation }
                .clip(MaterialShapes.SoftBurst.toShape())
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        )

        val motionScheme = MaterialTheme.motionScheme
        AnimatedContent(
            targetState = shapeStep,
            transitionSpec = {
                (fadeIn(motionScheme.slowEffectsSpec()) +
                    scaleIn(
                        initialScale = 0.84f,
                        animationSpec = motionScheme.defaultSpatialSpec(),
                    )) togetherWith
                    (fadeOut(motionScheme.fastEffectsSpec()) +
                        scaleOut(
                            targetScale = 0.88f,
                            animationSpec = motionScheme.fastSpatialSpec(),
                        ))
            },
            label = "hero_morph_frame",
        ) { step ->
            val containerColor = when (step % 3) {
                0 -> MaterialTheme.colorScheme.primaryContainer
                1 -> MaterialTheme.colorScheme.tertiaryContainer
                else -> MaterialTheme.colorScheme.secondaryContainer
            }
            Box(
                modifier = Modifier
                    .size(152.dp)
                    .graphicsLayer {
                        scaleX = mascotScale
                        scaleY = mascotScale
                    }
                    .clip(badgeShapes[step % badgeShapes.size])
                    .background(containerColor),
            )
        }

        Image(
            painter = painterResource(id = R.drawable.ic_launcher_artwork),
            contentDescription = "Yolker mascot",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(92.dp)
                .clip(CircleShape)
                .graphicsLayer {
                    // Zoom past adaptive-icon bleed margins so only the circular artwork shows.
                    scaleX = 1.28f * mascotScale
                    scaleY = 1.28f * mascotScale
                },
        )

        FloatingShapeChip(
            icon = Icons.Rounded.Collections,
            shape = MaterialShapes.Clover4Leaf.toShape(),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 24.dp, top = 14.dp)
                .offset { IntOffset(0, (8f * sin(phase)).roundToInt()) },
        )

        FloatingShapeChip(
            icon = Icons.Rounded.Keyboard,
            shape = MaterialShapes.Cookie6Sided.toShape(),
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 26.dp, top = 20.dp)
                .offset { IntOffset(0, (8f * sin(phase + 2.1f)).roundToInt()) },
        )

        FloatingShapeChip(
            icon = Icons.Rounded.GraphicEq,
            shape = MaterialShapes.Pill.toShape(),
            containerColor = MaterialTheme.colorScheme.primaryFixedDim,
            contentColor = MaterialTheme.colorScheme.onPrimaryFixed,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 36.dp, bottom = 10.dp)
                .offset { IntOffset(0, (7f * sin(phase + 4.2f)).roundToInt()) },
        )
    }
}

@Composable
private fun FloatingShapeChip(
    icon: ImageVector,
    shape: Shape,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.size(46.dp),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 2.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CapabilityRow(
    visible: Boolean,
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeShape: Shape,
    badgeColor: Color,
    badgeTint: Color,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
            slideInVertically(
                initialOffsetY = { it / 3 },
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            ) +
            expandVertically(
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            ),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.largeIncreased,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = badgeShape,
                    color = badgeColor,
                    contentColor = badgeTint,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SetupOnboardingPage(
    mediaAccess: FolderAccessState,
    connectedSubfolders: Set<WhatsAppMediaFolder>,
    isProcessingFolder: Boolean,
    imeEnabled: Boolean,
    onSelectMediaFolder: () -> Unit,
    onOpenKeyboardSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isMediaReady = mediaAccess is FolderAccessState.Ready
    val subfolderSummary = remember(connectedSubfolders) {
        WhatsAppMediaFolder.entries
            .filter { it in connectedSubfolders }
            .joinToString(" • ") { it.shortLabel }
    }

    val mediaCardBorderColor by animateColorAsState(
        targetValue = if (isMediaReady) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "media_card_border",
    )

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = MaterialShapes.Cookie9Sided.toShape(),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Column {
                Text(
                    text = "Quick setup",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Connect WhatsApp Media to continue. Keyboard setup is optional.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Card 1: Required Storage Access Framework (SAF) permission
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(width = if (isMediaReady) 1.5.dp else 1.dp, color = mediaCardBorderColor),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (isMediaReady) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = if (isMediaReady) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        Text(
                            text = "WhatsApp Media access",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    StatusBadge(
                        text = if (isMediaReady) "Connected" else "Required",
                        highlighted = isMediaReady,
                    )
                }

                ExplanationSection(
                    heading = "Why Yolker needs this",
                    body = "Yolker uses Android's folder picker to read only WhatsApp's Media folder locally on your device. One storage grant unlocks Stickers, Statuses, Video Notes, and Voice Notes.",
                )

                ExplanationSection(
                    heading = "How to allow",
                    body = "1. Tap Select WhatsApp Media below.\n2. Yolker opens the WhatsApp Media folder for you.\n3. Tap Use this folder at the bottom.\n4. Click Allow in the resulting pop-up",
                )

                AnimatedVisibility(visible = isMediaReady && subfolderSummary.isNotEmpty()) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Detected: $subfolderSummary",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                if (isMediaReady) {
                    FilledTonalButton(
                        onClick = onSelectMediaFolder,
                        enabled = !isProcessingFolder,
                        shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Change WhatsApp Media folder")
                    }
                } else {
                    Button(
                        onClick = onSelectMediaFolder,
                        enabled = !isProcessingFolder,
                        shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isProcessingFolder) "Checking folder…" else "Select WhatsApp Media")
                    }
                }
            }
        }

        // Card 2: Optional Yolker Stickers Keyboard
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                width = 1.dp,
                color = if (imeEnabled) {
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                },
            ),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (imeEnabled) Icons.Rounded.CheckCircle else Icons.Rounded.Keyboard,
                            contentDescription = null,
                            tint = if (imeEnabled) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        Text(
                            text = "Stickers keyboard",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    StatusBadge(
                        text = if (imeEnabled) "Enabled" else "Optional",
                        highlighted = imeEnabled,
                        useTertiary = true,
                    )
                }

                ExplanationSection(
                    heading = "Why add the keyboard",
                    body = "Insert static and animated stickers directly inside WhatsApp or other messaging apps without leaving your chat. It's just a keyboard switch away. Done with sharing, you can switch back to your desired keyboard to continue typing.",
                )

                ExplanationSection(
                    heading = "How to enable",
                    body = "1. Tap Enable keyboard button below.\n2. Toggle Yolker Stickers on.\n3. Tap the keyboard switcher icon in any chat when you want to send stickers.",
                )

                FilledTonalButton(
                    onClick = onOpenKeyboardSettings,
                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (imeEnabled) "Keyboard settings" else "Enable keyboard")
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatusBadge(
    text: String,
    highlighted: Boolean,
    useTertiary: Boolean = false,
) {
    val containerColor by animateColorAsState(
        targetValue = when {
            highlighted && useTertiary -> MaterialTheme.colorScheme.tertiaryContainer
            highlighted -> MaterialTheme.colorScheme.primaryContainer
            !useTertiary -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "status_badge_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            highlighted && useTertiary -> MaterialTheme.colorScheme.onTertiaryContainer
            highlighted -> MaterialTheme.colorScheme.onPrimaryContainer
            !useTertiary -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "status_badge_fg",
    )

    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ExplanationSection(
    heading: String,
    body: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = heading,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
