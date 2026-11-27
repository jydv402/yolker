package com.jdmakes.yolker.data

import android.content.Context
import androidx.core.content.edit
import com.jdmakes.yolker.ui.theme.ThemeMode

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

    fun loadStickerTreeUri(): String? = prefs.getString(KEY_STICKER_TREE_URI, null)

    fun saveStickerTreeUri(uri: String?) {
        prefs.edit {
            if (uri == null) remove(KEY_STICKER_TREE_URI) else putString(KEY_STICKER_TREE_URI, uri)
        }
    }

    private companion object {
        const val PREFS_NAME = "yolker_prefs"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
        const val KEY_STICKER_TREE_URI = "sticker_tree_uri"
    }
}
