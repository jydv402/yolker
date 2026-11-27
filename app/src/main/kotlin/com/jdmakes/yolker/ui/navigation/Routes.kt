package com.jdmakes.yolker.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.ui.graphics.vector.ImageVector
import com.jdmakes.yolker.R

enum class YolkerDestination(
    val graphRoute: String,
    val rootRoute: String,
    @param:StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    Home(
        graphRoute = "dest_home",
        rootRoute = "home/root",
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
    ),
    Stickers(
        graphRoute = "dest_stickers",
        rootRoute = "stickers/root",
        labelRes = R.string.nav_stickers,
        selectedIcon = Icons.Rounded.Collections,
        unselectedIcon = Icons.Outlined.Collections,
    ),
    Statuses(
        graphRoute = "dest_statuses",
        rootRoute = "statuses/root",
        labelRes = R.string.nav_statuses,
        selectedIcon = Icons.Rounded.AutoAwesomeMotion,
        unselectedIcon = Icons.Outlined.AutoAwesomeMotion,
    ),
    VideoNotes(
        graphRoute = "dest_video_notes",
        rootRoute = "video_notes/root",
        labelRes = R.string.nav_video_notes,
        selectedIcon = Icons.Rounded.Videocam,
        unselectedIcon = Icons.Outlined.Videocam,
    ),
    VoiceNotes(
        graphRoute = "dest_voice_notes",
        rootRoute = "voice_notes/root",
        labelRes = R.string.nav_voice_notes,
        selectedIcon = Icons.Rounded.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
    ),
}

object Routes {
    const val HOME_SETUP_GUIDE = "home/setup_guide"
    const val HOME_SETTINGS = "home/settings"
    const val SETTINGS_ABOUT = "settings/about"
    const val STICKERS_PACK_DETAIL = "stickers/pack/{packId}"

    fun stickersPackDetail(packId: Long): String = "stickers/pack/$packId"
}

enum class BackAction {
    PopInDestination,
    SwitchToHome,
    ExitToBackground,
}

fun resolveBackAction(
    currentRoute: String?,
    activeDestination: YolkerDestination,
): BackAction = when {
    currentRoute != null && currentRoute != activeDestination.rootRoute -> BackAction.PopInDestination
    activeDestination != YolkerDestination.Home -> BackAction.SwitchToHome
    else -> BackAction.ExitToBackground
}
