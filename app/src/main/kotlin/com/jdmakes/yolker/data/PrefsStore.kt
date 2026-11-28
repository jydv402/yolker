package com.jdmakes.yolker.data

import android.content.Context
import androidx.core.content.edit
import com.jdmakes.yolker.ui.navigation.YolkerDestination
import com.jdmakes.yolker.ui.navigation.resolveSavedDestination
import com.jdmakes.yolker.ui.theme.ThemeMode

enum class WhatsAppMediaFolder(
    val requiredFolderName: String,
    val initialDocumentId: String,
    val prefsKey: String,
    val displayTitle: String,
) {
    Stickers(
        requiredFolderName = "WhatsApp Stickers",
        initialDocumentId = "primary:Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers",
        prefsKey = "sticker_tree_uri",
        displayTitle = "WhatsApp Stickers",
    ),
    Statuses(
        requiredFolderName = ".Statuses",
        initialDocumentId = "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses",
        prefsKey = "statuses_tree_uri",
        displayTitle = "WhatsApp Statuses (.Statuses)",
    ),
    VideoNotes(
        requiredFolderName = "WhatsApp Video Notes",
        initialDocumentId = "primary:Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Video Notes",
        prefsKey = "video_notes_tree_uri",
        displayTitle = "WhatsApp Video Notes",
    ),
    VoiceNotes(
        requiredFolderName = "WhatsApp Voice Notes",
        initialDocumentId = "primary:Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes",
        prefsKey = "voice_notes_tree_uri",
        displayTitle = "WhatsApp Voice Notes",
    ),
}

class PrefsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.System.name)
        return ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.System
    }

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit { putString(KEY_THEME_MODE, mode.name) }
    }

    fun loadDynamicColor(): Boolean = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)

    fun saveDynamicColor(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_DYNAMIC_COLOR, enabled) }
    }

    fun loadTreeUri(folder: WhatsAppMediaFolder): String? = prefs.getString(folder.prefsKey, null)

    fun saveTreeUri(folder: WhatsAppMediaFolder, uri: String?) {
        prefs.edit {
            if (uri == null) remove(folder.prefsKey) else putString(folder.prefsKey, uri)
        }
    }

    fun loadStickerTreeUri(): String? = loadTreeUri(WhatsAppMediaFolder.Stickers)

    fun saveStickerTreeUri(uri: String?) = saveTreeUri(WhatsAppMediaFolder.Stickers, uri)

    fun loadKeyboardHeightDp(): Int =
        snapKeyboardHeightDp(prefs.getInt(KEY_KEYBOARD_HEIGHT_DP, DEFAULT_KEYBOARD_HEIGHT_DP))

    fun saveKeyboardHeightDp(heightDp: Int) {
        prefs.edit { putInt(KEY_KEYBOARD_HEIGHT_DP, snapKeyboardHeightDp(heightDp)) }
    }

    fun loadLastDestination(): YolkerDestination =
        resolveSavedDestination(prefs.getString(KEY_LAST_DESTINATION, null))

    fun saveLastDestination(destination: YolkerDestination) {
        if (destination == YolkerDestination.Settings) return
        prefs.edit { putString(KEY_LAST_DESTINATION, destination.name) }
    }

    companion object {
        private const val PREFS_NAME = "yolker_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_KEYBOARD_HEIGHT_DP = "keyboard_height_dp"
        private const val KEY_LAST_DESTINATION = "last_destination"

        const val DEFAULT_KEYBOARD_HEIGHT_DP = 330
        const val MIN_KEYBOARD_HEIGHT_DP = 240
        const val MAX_KEYBOARD_HEIGHT_DP = 420
        const val KEYBOARD_HEIGHT_STEP_DP = 10

        fun snapKeyboardHeightDp(rawDp: Int): Int {
            val clamped = rawDp.coerceIn(MIN_KEYBOARD_HEIGHT_DP, MAX_KEYBOARD_HEIGHT_DP)
            val offset = clamped - MIN_KEYBOARD_HEIGHT_DP
            val snappedSteps = (offset + KEYBOARD_HEIGHT_STEP_DP / 2) / KEYBOARD_HEIGHT_STEP_DP
            return (MIN_KEYBOARD_HEIGHT_DP + snappedSteps * KEYBOARD_HEIGHT_STEP_DP)
                .coerceIn(MIN_KEYBOARD_HEIGHT_DP, MAX_KEYBOARD_HEIGHT_DP)
        }
    }
}
