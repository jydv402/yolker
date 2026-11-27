package com.jdmakes.yolker.data

import android.content.Context
import androidx.core.content.edit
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

    private companion object {
        const val PREFS_NAME = "yolker_prefs"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
    }
}
