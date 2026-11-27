package com.jdmakes.yolker.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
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
import com.jdmakes.yolker.ui.home.HomeScreen
import com.jdmakes.yolker.ui.home.HomeViewModel
import com.jdmakes.yolker.ui.home.SetupGuideScreen
import com.jdmakes.yolker.ui.packs.PackDetailScreen
import com.jdmakes.yolker.ui.packs.PackDetailViewModel
import com.jdmakes.yolker.ui.settings.AboutScreen
import com.jdmakes.yolker.ui.settings.SettingsScreen
import com.jdmakes.yolker.ui.statuses.StatusesScreen
import com.jdmakes.yolker.ui.statuses.StatusesViewModel
import com.jdmakes.yolker.ui.stickers.StickersScreen
import com.jdmakes.yolker.ui.stickers.StickersSubTab
import com.jdmakes.yolker.ui.stickers.StickersViewModel
import com.jdmakes.yolker.ui.theme.ThemeMode
import com.jdmakes.yolker.ui.videonotes.VideoNotesScreen
import com.jdmakes.yolker.ui.videonotes.VideoNotesViewModel
import com.jdmakes.yolker.ui.voicenotes.VoiceNotesScreen
import com.jdmakes.yolker.ui.voicenotes.VoiceNotesViewModel
import kotlinx.coroutines.launch

@Composable
fun YolkerApp(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onExitApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appContainer = (context.applicationContext as YolkerApplication).container
    val stickersViewModel: StickersViewModel = viewModel(
        factory = StickersViewModel.factory(
            repository = appContainer.stickerRepository,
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

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val activeDestination = YolkerDestination.entries.firstOrNull { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.graphRoute } == true
    } ?: YolkerDestination.Home

    val isTopLevelRoute = YolkerDestination.entries.any { it.rootRoute == currentDestination?.route } ||
        currentDestination == null

    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val isMediumOrWider = windowSizeClass.isWidthAtLeastBreakpoint(
        WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND,
    )

    val railState = rememberWideNavigationRailState()
    val scope = rememberCoroutineScope()
    val railExpanded = railState.targetValue == WideNavigationRailValue.Expanded

    BackHandler(enabled = true) {
        when (resolveBackAction(currentDestination?.route, activeDestination)) {
            BackAction.PopInDestination -> navController.popBackStack()
            BackAction.SwitchToHome -> switchDestination(navController, YolkerDestination.Home)
            BackAction.ExitToBackground -> onExitApp()
        }
    }

    val onDestinationClick: (YolkerDestination) -> Unit = { dest ->
        if (dest == activeDestination) {
            navController.popBackStack(dest.rootRoute, inclusive = false)
        } else {
            switchDestination(navController, dest)
        }
    }

    val navHostContent: @Composable (Modifier) -> Unit = { hostModifier ->
        NavHost(
            navController = navController,
            startDestination = YolkerDestination.Home.graphRoute,
            modifier = hostModifier,
        ) {
            navigation(
                startDestination = YolkerDestination.Home.rootRoute,
                route = YolkerDestination.Home.graphRoute,
            ) {
                composable(YolkerDestination.Home.rootRoute) {
                    val homeViewModel: HomeViewModel = viewModel(
                        factory = HomeViewModel.factory(repository = appContainer.stickerRepository),
                    )
                    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
                    HomeScreen(
                        uiState = homeState,
                        onOpenStickers = {
                            stickersViewModel.selectSubTab(StickersSubTab.AllStickers)
                            switchDestination(navController, YolkerDestination.Stickers)
                        },
                        onOpenStickerPacks = {
                            stickersViewModel.selectSubTab(StickersSubTab.StickerPacks)
                            switchDestination(navController, YolkerDestination.Stickers)
                        },
                        onOpenStatuses = { switchDestination(navController, YolkerDestination.Statuses) },
                        onOpenVideoNotes = { switchDestination(navController, YolkerDestination.VideoNotes) },
                        onOpenVoiceNotes = { switchDestination(navController, YolkerDestination.VoiceNotes) },
                        onOpenSettings = { navController.navigate(Routes.HOME_SETTINGS) },
                        onOpenSetupGuide = { navController.navigate(Routes.HOME_SETUP_GUIDE) },
                    )
                }
                composable(Routes.HOME_SETTINGS) {
                    SettingsScreen(
                        themeMode = themeMode,
                        dynamicColor = dynamicColor,
                        stickersFolderAccess = stickersState.folderAccess,
                        onBack = { navController.popBackStack() },
                        onThemeModeChange = onThemeModeChange,
                        onDynamicColorChange = onDynamicColorChange,
                        onStickersFolderPicked = stickersViewModel::onFolderPicked,
                        onOpenAbout = { navController.navigate(Routes.SETTINGS_ABOUT) },
                    )
                }
                composable(Routes.SETTINGS_ABOUT) {
                    AboutScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.HOME_SETUP_GUIDE) {
                    SetupGuideScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
            }

            navigation(
                startDestination = YolkerDestination.Stickers.rootRoute,
                route = YolkerDestination.Stickers.graphRoute,
            ) {
                composable(YolkerDestination.Stickers.rootRoute) {
                    StickersScreen(
                        uiState = stickersState,
                        initialPickerHintUri = stickersViewModel.initialPickerHintUri(),
                        onFolderPicked = stickersViewModel::onFolderPicked,
                        onRefresh = stickersViewModel::checkAccessAndScanIfReady,
                        onSelectSubTab = stickersViewModel::selectSubTab,
                        onSelectChipFilter = stickersViewModel::selectChipFilter,
                        onToggleFavorite = stickersViewModel::toggleFavorite,
                        onToggleSelection = stickersViewModel::toggleSelection,
                        onClearSelection = stickersViewModel::clearSelection,
                        onShareSelected = stickersViewModel::shareSelected,
                        onShareSingle = { sticker ->
                            stickersViewModel.shareStickers(listOf(sticker), clearSelectionAfter = false)
                        },
                        onExportSticker = stickersViewModel::exportSticker,
                        onAddToPack = stickersViewModel::addStickersToPack,
                        onCreatePackWithStickers = stickersViewModel::createPackWithStickers,
                        onClearPackDialogError = stickersViewModel::clearPackDialogError,
                        onOpenPack = { packId ->
                            navController.navigate(Routes.stickersPackDetail(packId))
                        },
                        onSnackbarShown = stickersViewModel::clearSnackbar,
                    )
                }
                composable(
                    route = Routes.STICKERS_PACK_DETAIL,
                    arguments = listOf(navArgument("packId") { type = NavType.LongType }),
                ) { entry ->
                    val packId = entry.arguments?.getLong("packId") ?: 0L
                    val packViewModel: PackDetailViewModel = viewModel(
                        factory = PackDetailViewModel.factory(
                            packId = packId,
                            repository = appContainer.stickerRepository,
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
                            stickersViewModel.selectSubTab(StickersSubTab.AllStickers)
                            navController.popBackStack(YolkerDestination.Stickers.rootRoute, inclusive = false)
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
                        onRefresh = videoNotesViewModel::checkAccessAndScanIfReady,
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
                        onRefresh = voiceNotesViewModel::checkAccessAndScanIfReady,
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
        Column(modifier = modifier.fillMaxSize()) {
            val hostModifier = if (isTopLevelRoute) {
                Modifier
                    .weight(1f)
                    .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            } else {
                Modifier.weight(1f)
            }
            navHostContent(hostModifier)

            if (isTopLevelRoute) {
                ShortNavigationBar {
                    YolkerDestination.entries.forEach { dest ->
                        val selected = dest == activeDestination
                        val label = stringResource(dest.labelRes)
                        ShortNavigationBarItem(
                            selected = selected,
                            onClick = { onDestinationClick(dest) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = label,
                                )
                            },
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            iconPosition = NavigationItemIconPosition.Top,
                        )
                    }
                }
            }
        }
    }
}

private fun switchDestination(
    navController: NavHostController,
    destination: YolkerDestination,
) {
    navController.navigate(destination.graphRoute) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
