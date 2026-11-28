package com.jdmakes.yolker.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.ui.graphics.vector.ImageVector
import com.jdmakes.yolker.R

/**
 * Top-level destinations ordered bottom-to-top ("upwards order") for the M3 FAB Menu.
 */
enum class YolkerDestination(
    val graphRoute: String,
    val rootRoute: String,
    @param:StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    Stickers(
        graphRoute = "dest_stickers",
        rootRoute = "stickers/root",
        labelRes = R.string.nav_stickers,
        selectedIcon = Icons.Rounded.Collections,
        unselectedIcon = Icons.Outlined.Collections,
    ),
    StickerPacks(
        graphRoute = "dest_sticker_packs",
        rootRoute = "sticker_packs/root",
        labelRes = R.string.nav_sticker_packs,
        selectedIcon = Icons.Rounded.CollectionsBookmark,
        unselectedIcon = Icons.Outlined.CollectionsBookmark,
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
    Settings(
        graphRoute = "dest_settings",
        rootRoute = "settings/root",
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
}

object Routes {
    const val PACK_DETAIL = "sticker_packs/pack/{packId}"
    const val SETTINGS = "settings/root"
    const val SETTINGS_ABOUT = "settings/about"

    fun packDetail(packId: Long): String = "sticker_packs/pack/$packId"
}

enum class BackAction {
    CollapseFabMenu,
    PopInDestination,
    ExitToBackground,
}

fun resolveBackAction(
    currentRoute: String?,
    activeDestination: YolkerDestination,
    isFabMenuExpanded: Boolean = false,
): BackAction = when {
    isFabMenuExpanded -> BackAction.CollapseFabMenu
    currentRoute != null && currentRoute != activeDestination.rootRoute -> BackAction.PopInDestination
    else -> BackAction.ExitToBackground
}

fun resolveSavedDestination(rawName: String?): YolkerDestination {
    val parsed = YolkerDestination.entries.firstOrNull { it.name == rawName }
    return if (parsed != null && parsed != YolkerDestination.Settings) {
        parsed
    } else {
        YolkerDestination.Stickers
    }
}
