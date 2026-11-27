package com.jdmakes.yolker.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import com.jdmakes.yolker.YolkerApplication
import com.jdmakes.yolker.ui.home.HomeScreen
import com.jdmakes.yolker.ui.home.HomeViewModel
import com.jdmakes.yolker.ui.home.SetupGuideScreen
import com.jdmakes.yolker.ui.packs.PackDetailScreen
import com.jdmakes.yolker.ui.packs.PackDetailViewModel
import com.jdmakes.yolker.ui.settings.AboutScreen
import com.jdmakes.yolker.ui.settings.SettingsScreen
import com.jdmakes.yolker.ui.stickers.StickersScreen
import com.jdmakes.yolker.ui.stickers.StickersViewModel
import com.jdmakes.yolker.ui.theme.ThemeMode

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

    val activeTab = YolkerTab.entries.firstOrNull { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.graphRoute } == true
    } ?: YolkerTab.Home

    BackHandler(enabled = true) {
        when (resolveBackAction(currentDestination?.route, activeTab)) {
            BackAction.PopInTab -> navController.popBackStack()
            BackAction.SwitchToHome -> switchTab(navController, YolkerTab.Home)
            BackAction.ExitToBackground -> onExitApp()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                YolkerTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val label = stringResource(tab.labelRes)
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (selected) {
                                navController.popBackStack(tab.rootRoute, inclusive = false)
                            } else {
                                switchTab(navController, tab)
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = label,
                            )
                        },
                        label = { Text(label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = YolkerTab.Home.graphRoute,
            modifier = Modifier.padding(innerPadding),
        ) {
            navigation(
                startDestination = YolkerTab.Home.rootRoute,
                route = YolkerTab.Home.graphRoute,
            ) {
                composable(YolkerTab.Home.rootRoute) {
                    val homeViewModel: HomeViewModel = viewModel(
                        factory = HomeViewModel.factory(
                            repository = appContainer.stickerRepository,
                            shareHelper = appContainer.shareHelper,
                        ),
                    )
                    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
                    LaunchedEffect(homeViewModel) {
                        homeViewModel.shareIntents.collect { chooser ->
                            appContainer.shareHelper.launchChooser(context, chooser)?.let(homeViewModel::showMessage)
                        }
                    }
                    HomeScreen(
                        uiState = homeState,
                        onOpenStickersTab = { switchTab(navController, YolkerTab.Stickers) },
                        onOpenPack = { packId ->
                            navController.navigate(Routes.homePackDetail(packId))
                        },
                        onCreatePack = homeViewModel::createEmptyPack,
                        onClearCreatePackError = homeViewModel::clearCreatePackError,
                        onToggleFavorite = homeViewModel::toggleFavorite,
                        onShareSticker = homeViewModel::shareSticker,
                        onExportSticker = homeViewModel::exportSticker,
                        onSnackbarShown = homeViewModel::clearSnackbar,
                        onOpenSetupGuide = { navController.navigate(Routes.HOME_SETUP_GUIDE) },
                    )
                }
                composable(
                    route = Routes.HOME_PACK_DETAIL,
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
                        onOpenStickersTab = { switchTab(navController, YolkerTab.Stickers) },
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
                composable(Routes.HOME_SETUP_GUIDE) {
                    SetupGuideScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
            }

            navigation(
                startDestination = YolkerTab.Stickers.rootRoute,
                route = YolkerTab.Stickers.graphRoute,
            ) {
                composable(YolkerTab.Stickers.rootRoute) {
                    StickersScreen(
                        uiState = stickersState,
                        initialPickerHintUri = stickersViewModel.initialPickerHintUri(),
                        onFolderPicked = stickersViewModel::onFolderPicked,
                        onRefresh = stickersViewModel::checkAccessAndScanIfReady,
                        onToggleFavoritesOnly = stickersViewModel::onToggleFavoritesOnly,
                        onShowAllStickers = stickersViewModel::showAllStickers,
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
                        onSnackbarShown = stickersViewModel::clearSnackbar,
                    )
                }
            }

            navigation(
                startDestination = YolkerTab.Settings.rootRoute,
                route = YolkerTab.Settings.graphRoute,
            ) {
                composable(YolkerTab.Settings.rootRoute) {
                    SettingsScreen(
                        themeMode = themeMode,
                        dynamicColor = dynamicColor,
                        folderAccess = stickersState.folderAccess,
                        initialPickerHintUri = stickersViewModel.initialPickerHintUri(),
                        onThemeModeChange = onThemeModeChange,
                        onDynamicColorChange = onDynamicColorChange,
                        onFolderPicked = stickersViewModel::onFolderPicked,
                        onOpenAbout = { navController.navigate(Routes.SETTINGS_ABOUT) },
                    )
                }
                composable(Routes.SETTINGS_ABOUT) {
                    AboutScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}

private fun switchTab(
    navController: NavHostController,
    tab: YolkerTab,
) {
    navController.navigate(tab.graphRoute) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
