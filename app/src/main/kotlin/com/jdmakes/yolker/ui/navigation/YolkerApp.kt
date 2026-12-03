package com.jdmakes.yolker.ui.navigation

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.window.core.layout.WindowSizeClass
import com.jdmakes.yolker.YolkerApplication
import com.jdmakes.yolker.data.update.AppVersion
import com.jdmakes.yolker.ui.packs.PackDetailScreen
import com.jdmakes.yolker.ui.packs.PackDetailViewModel
import com.jdmakes.yolker.ui.packs.StickerPacksScreen
import com.jdmakes.yolker.ui.settings.SettingsScreen
import com.jdmakes.yolker.ui.statuses.StatusesScreen
import com.jdmakes.yolker.ui.statuses.StatusesViewModel
import com.jdmakes.yolker.ui.stickers.StickersScreen
import com.jdmakes.yolker.ui.stickers.StickersViewModel
import com.jdmakes.yolker.ui.theme.ThemeMode
import com.jdmakes.yolker.ui.update.UpdateAvailableSheet
import com.jdmakes.yolker.ui.videonotes.VideoNotesScreen
import com.jdmakes.yolker.ui.videonotes.VideoNotesViewModel
import com.jdmakes.yolker.ui.voicenotes.VoiceNotesScreen
import com.jdmakes.yolker.ui.voicenotes.VoiceNotesViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YolkerApp(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appContainer = (context.applicationContext as YolkerApplication).container
    val appUpdateController = appContainer.appUpdateController
    val updateState by appUpdateController.state.collectAsStateWithLifecycle()
    val installedVersionName = remember(context) { AppVersion.getInstalledVersionName(context) }
    val initialDestination = remember { appContainer.prefsStore.loadLastDestination() }
    val stickersViewModel: StickersViewModel = viewModel(
        factory = StickersViewModel.factory(
            repository = appContainer.stickerRepository,
            liveStickerSource = appContainer.liveStickerSource,
            safScanner = appContainer.safScanner,
            shareHelper = appContainer.shareHelper,
        ),
    )
    val stickersState by stickersViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(stickersViewModel) {
        stickersViewModel.shareIntents.collect { chooser ->
            appContainer.shareHelper.launchChooser(context, chooser)?.let(stickersViewModel::showMessage)
        }
    }

    LaunchedEffect(appUpdateController, installedVersionName) {
        appUpdateController.checkOnStartupIfDue(
            currentVersion = installedVersionName,
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
        )
    }

    LaunchedEffect(appUpdateController) {
        appUpdateController.launchIntents.collect { intent ->
            runCatching { context.startActivity(intent) }
        }
    }

    LifecycleResumeEffect(appUpdateController) {
        appUpdateController.onAppResumed()
        onPauseOrDispose {}
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val currentRoute = currentDestination?.route

    val isOnSettings = currentRoute == Routes.SETTINGS
    val underlyingDestination = YolkerDestination.entries
        .filter { it != YolkerDestination.Settings }
        .firstOrNull { dest ->
            currentDestination?.hierarchy?.any { it.route == dest.graphRoute } == true
        } ?: initialDestination

    val activeDestination = if (isOnSettings) YolkerDestination.Settings else underlyingDestination

    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val isMediumOrWider = windowSizeClass.isWidthAtLeastBreakpoint(
        WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND,
    )

    val railState = rememberWideNavigationRailState()
    val scope = rememberCoroutineScope()
    val railExpanded = railState.targetValue == WideNavigationRailValue.Expanded

    var packDetailEditingOrder by remember { mutableStateOf(false) }

    val showCompactFabMenu = !isMediumOrWider &&
        !(activeDestination == YolkerDestination.Stickers && stickersState.isSelecting) &&
        !(currentRoute == Routes.PACK_DETAIL && packDetailEditingOrder)

    var fabMenuExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(currentRoute, showCompactFabMenu) {
        if (!showCompactFabMenu) {
            fabMenuExpanded = false
        }
    }

    LaunchedEffect(currentRoute, isOnSettings, underlyingDestination) {
        if (currentDestination != null && !isOnSettings) {
            appContainer.prefsStore.saveLastDestination(underlyingDestination)
        }
    }

    BackHandler(enabled = showCompactFabMenu && fabMenuExpanded) {
        fabMenuExpanded = false
    }

    val onDestinationClick: (YolkerDestination) -> Unit = { dest ->
        when {
            dest == YolkerDestination.Settings -> {
                if (currentRoute != Routes.SETTINGS) {
                    navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                }
            }
            !isOnSettings && dest == underlyingDestination -> {
                navController.popBackStack(dest.rootRoute, inclusive = false)
            }
            else -> {
                switchDestination(navController, dest)
            }
        }
    }

    val navHostContent: @Composable (Modifier) -> Unit = { hostModifier ->
        NavHost(
            navController = navController,
            startDestination = initialDestination.graphRoute,
            modifier = hostModifier,
        ) {
            navigation(
                startDestination = YolkerDestination.Stickers.rootRoute,
                route = YolkerDestination.Stickers.graphRoute,
            ) {
                composable(YolkerDestination.Stickers.rootRoute) {
                    StickersScreen(
                        uiState = stickersState,
                        initialPickerHintUri = stickersViewModel.initialPickerHintUri(),
                        onFolderPicked = stickersViewModel::onFolderPicked,
                        onEnsureLoaded = stickersViewModel::ensureAccessAndLoaded,
                        onRefresh = stickersViewModel::checkAccessAndScanIfReady,
                        onLoadMoreStickers = stickersViewModel::loadMoreStickers,
                        onEnsureIndexLoaded = stickersViewModel::ensureLimitCoversIndex,
                        onSelectChipFilter = stickersViewModel::selectChipFilter,
                        onToggleFavorite = stickersViewModel::toggleFavorite,
                        onToggleSelection = stickersViewModel::toggleSelection,
                        onClearSelection = stickersViewModel::clearSelection,
                        onShareSelected = stickersViewModel::shareSelected,
                        onShareSingle = { sticker ->
                            stickersViewModel.shareStickers(listOf(sticker), clearSelectionAfter = false)
                        },
                        onExportSticker = stickersViewModel::exportSticker,
                        onDeleteFromDevice = stickersViewModel::deleteStickerFromDevice,
                        onClearWriteRegrantRequest = stickersViewModel::clearWritePermissionRegrantRequest,
                        onAddToPack = stickersViewModel::addStickersToPack,
                        onCreatePackWithStickers = stickersViewModel::createPackWithStickers,
                        onClearPackDialogError = stickersViewModel::clearPackDialogError,
                        onSnackbarShown = stickersViewModel::clearSnackbar,
                    )
                }
            }

            navigation(
                startDestination = YolkerDestination.StickerPacks.rootRoute,
                route = YolkerDestination.StickerPacks.graphRoute,
            ) {
                composable(YolkerDestination.StickerPacks.rootRoute) {
                    StickerPacksScreen(
                        packs = stickersState.packs,
                        packDialogError = stickersState.packDialogError,
                        snackbarMessage = stickersState.snackbarMessage,
                        onOpenPack = { packId ->
                            navController.navigate(Routes.packDetail(packId))
                        },
                        onCreateEmptyPack = { name, onCreated ->
                            stickersViewModel.createPackWithStickers(
                                name = name,
                                uris = emptyList(),
                                clearSelectionAfter = false,
                                onCreated = onCreated,
                            )
                        },
                        onClearPackDialogError = stickersViewModel::clearPackDialogError,
                        onSnackbarShown = stickersViewModel::clearSnackbar,
                    )
                }
                composable(
                    route = Routes.PACK_DETAIL,
                    arguments = listOf(navArgument("packId") { type = NavType.LongType }),
                ) { entry ->
                    val packId = entry.arguments?.getLong("packId") ?: 0L
                    val packViewModel: PackDetailViewModel = viewModel(
                        factory = PackDetailViewModel.factory(
                            packId = packId,
                            repository = appContainer.stickerRepository,
                            liveStickerSource = appContainer.liveStickerSource,
                            shareHelper = appContainer.shareHelper,
                        ),
                    )
                    val packState by packViewModel.uiState.collectAsStateWithLifecycle()
                    LaunchedEffect(packViewModel) {
                        packViewModel.shareIntents.collect { chooser ->
                            appContainer.shareHelper.launchChooser(context, chooser)?.let(packViewModel::showMessage)
                        }
                    }
                    PackDetailScreen(
                        uiState = packState,
                        onBack = { navController.popBackStack() },
                        onOpenStickersTab = {
                            switchDestination(navController, YolkerDestination.Stickers)
                        },
                        onRenamePack = packViewModel::renamePack,
                        onClearRenameError = packViewModel::clearRenameError,
                        onDeletePack = packViewModel::deletePack,
                        onRemoveSticker = packViewModel::removeSticker,
                        onMoveSticker = packViewModel::moveSticker,
                        onToggleFavorite = packViewModel::toggleFavorite,
                        onSharePack = packViewModel::sharePack,
                        onShareSingle = packViewModel::shareSingle,
                        onExportSticker = packViewModel::exportSticker,
                        onSnackbarShown = packViewModel::clearSnackbar,
                        onEditOrderModeChange = { packDetailEditingOrder = it },
                    )
                }
            }

            navigation(
                startDestination = YolkerDestination.Statuses.rootRoute,
                route = YolkerDestination.Statuses.graphRoute,
            ) {
                composable(YolkerDestination.Statuses.rootRoute) {
                    val statusesViewModel: StatusesViewModel = viewModel(
                        factory = StatusesViewModel.factory(
                            safScanner = appContainer.safScanner,
                            liveStickerSource = appContainer.liveStickerSource,
                            shareHelper = appContainer.shareHelper,
                        ),
                    )
                    val statusesState by statusesViewModel.uiState.collectAsStateWithLifecycle()
                    LaunchedEffect(statusesViewModel) {
                        statusesViewModel.shareIntents.collect { chooser ->
                            appContainer.shareHelper.launchChooser(context, chooser)?.let(statusesViewModel::showMessage)
                        }
                    }
                    StatusesScreen(
                        uiState = statusesState,
                        initialPickerHintUri = statusesViewModel.initialPickerHintUri(),
                        onFolderPicked = statusesViewModel::onFolderPicked,
                        onRefresh = statusesViewModel::checkAccessAndScanIfReady,
                        onSelectFilter = statusesViewModel::selectFilter,
                        onShareItem = { item ->
                            statusesViewModel.shareMedia(item, chooserTitle = "Share status")
                        },
                        onExportItem = { sourceUri, destUri ->
                            statusesViewModel.exportMedia(sourceUri, destUri, itemLabel = "status")
                        },
                        onSnackbarShown = statusesViewModel::clearSnackbar,
                    )
                }
            }

            navigation(
                startDestination = YolkerDestination.VideoNotes.rootRoute,
                route = YolkerDestination.VideoNotes.graphRoute,
            ) {
                composable(YolkerDestination.VideoNotes.rootRoute) {
                    val videoNotesViewModel: VideoNotesViewModel = viewModel(
                        factory = VideoNotesViewModel.factory(
                            safScanner = appContainer.safScanner,
                            liveStickerSource = appContainer.liveStickerSource,
                            shareHelper = appContainer.shareHelper,
                        ),
                    )
                    val videoNotesState by videoNotesViewModel.uiState.collectAsStateWithLifecycle()
                    LaunchedEffect(videoNotesViewModel) {
                        videoNotesViewModel.shareIntents.collect { chooser ->
                            appContainer.shareHelper.launchChooser(context, chooser)?.let(videoNotesViewModel::showMessage)
                        }
                    }
                    VideoNotesScreen(
                        uiState = videoNotesState,
                        initialPickerHintUri = videoNotesViewModel.initialPickerHintUri(),
                        onFolderPicked = videoNotesViewModel::onFolderPicked,
                        onEnsureLoaded = videoNotesViewModel::ensureAccessAndLoaded,
                        onRefresh = videoNotesViewModel::checkAccessAndScanIfReady,
                        onLoadMore = videoNotesViewModel::loadMore,
                        onShareItem = { item ->
                            videoNotesViewModel.shareMedia(item, chooserTitle = "Share video note")
                        },
                        onExportItem = { sourceUri, destUri ->
                            videoNotesViewModel.exportMedia(sourceUri, destUri, itemLabel = "video note")
                        },
                        onSnackbarShown = videoNotesViewModel::clearSnackbar,
                    )
                }
            }

            navigation(
                startDestination = YolkerDestination.VoiceNotes.rootRoute,
                route = YolkerDestination.VoiceNotes.graphRoute,
            ) {
                composable(YolkerDestination.VoiceNotes.rootRoute) {
                    val voiceNotesViewModel: VoiceNotesViewModel = viewModel(
                        factory = VoiceNotesViewModel.factory(
                            appContext = context.applicationContext,
                            safScanner = appContainer.safScanner,
                            liveStickerSource = appContainer.liveStickerSource,
                            shareHelper = appContainer.shareHelper,
                        ),
                    )
                    val voiceNotesState by voiceNotesViewModel.uiState.collectAsStateWithLifecycle()
                    LaunchedEffect(voiceNotesViewModel) {
                        voiceNotesViewModel.shareIntents.collect { chooser ->
                            appContainer.shareHelper.launchChooser(context, chooser)?.let(voiceNotesViewModel::showMessage)
                        }
                    }
                    VoiceNotesScreen(
                        uiState = voiceNotesState,
                        initialPickerHintUri = voiceNotesViewModel.initialPickerHintUri(),
                        onFolderPicked = voiceNotesViewModel::onFolderPicked,
                        onEnsureLoaded = voiceNotesViewModel::ensureAccessAndLoaded,
                        onRefresh = voiceNotesViewModel::checkAccessAndScanIfReady,
                        onLoadMore = voiceNotesViewModel::loadMore,
                        onTogglePlay = voiceNotesViewModel::togglePlay,
                        onSeekFraction = voiceNotesViewModel::seekToFraction,
                        onPausePlayback = voiceNotesViewModel::pausePlayback,
                        onShareItem = { item ->
                            voiceNotesViewModel.shareMedia(item, chooserTitle = "Share voice note")
                        },
                        onExportItem = { sourceUri, destUri ->
                            voiceNotesViewModel.exportMedia(sourceUri, destUri, itemLabel = "voice note")
                        },
                        onSnackbarShown = voiceNotesViewModel::clearSnackbar,
                    )
                }
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    themeMode = themeMode,
                    dynamicColor = dynamicColor,
                    stickersFolderAccess = stickersState.folderAccess,
                    onBack = { navController.popBackStack() },
                    onThemeModeChange = onThemeModeChange,
                    onDynamicColorChange = onDynamicColorChange,
                )
            }
        }
    }

    if (isMediumOrWider) {
        Row(modifier = modifier.fillMaxSize()) {
            WideNavigationRail(
                state = railState,
                header = {
                    IconButton(
                        onClick = { scope.launch { railState.toggle() } },
                        modifier = Modifier.padding(start = 20.dp),
                    ) {
                        Icon(
                            imageVector = if (railExpanded) Icons.AutoMirrored.Rounded.MenuOpen else Icons.Rounded.Menu,
                            contentDescription = if (railExpanded) "Collapse navigation" else "Expand navigation",
                        )
                    }
                },
            ) {
                YolkerDestination.entries.forEach { dest ->
                    val selected = dest == activeDestination
                    val label = stringResource(dest.labelRes)
                    WideNavigationRailItem(
                        railExpanded = railExpanded,
                        selected = selected,
                        onClick = { onDestinationClick(dest) },
                        icon = {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = label,
                            )
                        },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }

            navHostContent(
                Modifier
                    .weight(1f)
                    .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)),
            )
        }
    } else {
        Box(modifier = modifier.fillMaxSize()) {
            navHostContent(Modifier.fillMaxSize())

            AnimatedVisibility(
                visible = showCompactFabMenu && fabMenuExpanded,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClickLabel = "Close navigation menu",
                        ) { fabMenuExpanded = false },
                )
            }

            if (showCompactFabMenu) {
                val menuDestinations = remember {
                    YolkerDestination.entries.reversed()
                }
                val fabContainerColor = MaterialTheme.colorScheme.primary
                val fabContentColor = MaterialTheme.colorScheme.onPrimary
                FloatingActionButtonMenu(
                    expanded = fabMenuExpanded,
                    button = {
                        ToggleFloatingActionButton(
                            checked = fabMenuExpanded,
                            onCheckedChange = { fabMenuExpanded = it },
                            containerColor = { fabContainerColor },
                        ) {
                            val activeLabel = stringResource(activeDestination.labelRes)
                            CompositionLocalProvider(LocalContentColor provides fabContentColor) {
                                Crossfade(
                                    targetState = fabMenuExpanded,
                                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                    label = "fab_menu_icon",
                                ) { isExpanded ->
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.Close else activeDestination.selectedIcon,
                                        contentDescription = if (isExpanded) {
                                            "Close navigation menu"
                                        } else {
                                            "Open navigation menu ($activeLabel)"
                                        },
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.End,
                ) {
                    menuDestinations.forEach { dest ->
                        val isActive = dest == activeDestination
                        val label = stringResource(dest.labelRes)
                        FloatingActionButtonMenuItem(
                            onClick = {
                                fabMenuExpanded = false
                                onDestinationClick(dest)
                            },
                            icon = {
                                Icon(
                                    imageVector = dest.selectedIcon,
                                    contentDescription = null,
                                )
                            },
                            text = { Text(label) },
                            containerColor = if (isActive) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                        )
                    }
                }
            }
        }
    }

    updateState.activeUpdate?.let { update ->
        UpdateAvailableSheet(
            currentVersionName = installedVersionName,
            update = update,
            downloadState = updateState.downloadState,
            onUpdateNow = appUpdateController::startDownload,
            onCancelDownload = appUpdateController::cancelDownload,
            onInstallApk = appUpdateController::requestInstallOrLaunch,
            onDismiss = appUpdateController::dismissSheet,
        )
    }
}

private fun switchDestination(
    navController: NavHostController,
    destination: YolkerDestination,
) {
    navController.navigate(destination.graphRoute) {
        popUpTo(navController.graph.id)
        launchSingleTop = true
    }
}
