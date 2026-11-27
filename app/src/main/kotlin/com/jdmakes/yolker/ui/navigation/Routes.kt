package com.jdmakes.yolker.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.jdmakes.yolker.R

enum class YolkerTab(
    val graphRoute: String,
    val rootRoute: String,
    @param:StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    Home(
        graphRoute = "tab_home",
        rootRoute = "home/root",
        labelRes = R.string.tab_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
    ),
    Stickers(
        graphRoute = "tab_stickers",
        rootRoute = "stickers/root",
        labelRes = R.string.tab_stickers,
        selectedIcon = Icons.Rounded.Collections,
        unselectedIcon = Icons.Outlined.Collections,
    ),
    Settings(
        graphRoute = "tab_settings",
        rootRoute = "settings/root",
        labelRes = R.string.tab_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
}

object Routes {
    const val HOME_SETUP_GUIDE = "home/setup_guide"
    const val HOME_PACK_DETAIL = "home/pack/{packId}"
    const val SETTINGS_ABOUT = "settings/about"

    fun homePackDetail(packId: Long): String = "home/pack/$packId"
}

enum class BackAction {
    PopInTab,
    SwitchToHome,
    ExitToBackground,
}

fun resolveBackAction(
    currentRoute: String?,
    activeTab: YolkerTab,
): BackAction = when {
    currentRoute != null && currentRoute != activeTab.rootRoute -> BackAction.PopInTab
    activeTab != YolkerTab.Home -> BackAction.SwitchToHome
    else -> BackAction.ExitToBackground
}
