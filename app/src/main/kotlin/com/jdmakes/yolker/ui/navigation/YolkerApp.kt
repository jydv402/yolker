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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.jdmakes.yolker.ui.home.HomeScreen
import com.jdmakes.yolker.ui.home.SetupGuideScreen
import com.jdmakes.yolker.ui.settings.AboutScreen
import com.jdmakes.yolker.ui.settings.SettingsScreen
import com.jdmakes.yolker.ui.stickers.StickersScreen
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
                    HomeScreen(
                        onOpenStickersTab = { switchTab(navController, YolkerTab.Stickers) },
                        onOpenSetupGuide = { navController.navigate(Routes.HOME_SETUP_GUIDE) },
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
                    StickersScreen()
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
                        onThemeModeChange = onThemeModeChange,
                        onDynamicColorChange = onDynamicColorChange,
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
