package com.jdmakes.yolker.data

import android.content.Context
import androidx.core.content.edit
import com.jdmakes.yolker.ui.navigation.YolkerDestination
import com.jdmakes.yolker.ui.navigation.resolveSavedDestination
import com.jdmakes.yolker.ui.theme.ThemeMode

enum class WhatsAppMediaFolder(
    val subfolderName: String,
    val shortLabel: String,
) {
    Stickers(
        subfolderName = "WhatsApp Stickers",
        shortLabel = "Stickers",
    ),
    Statuses(
        subfolderName = ".Statuses",
        shortLabel = "Statuses",
    ),
    VideoNotes(
        subfolderName = "WhatsApp Video Notes",
        shortLabel = "Video Notes",
    ),
    VoiceNotes(
        subfolderName = "WhatsApp Voice Notes",
        shortLabel = "Voice Notes",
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

    fun loadMediaTreeUri(): String? = prefs.getString(KEY_MEDIA_TREE_URI, null)

    fun saveMediaTreeUri(uri: String?) {
        prefs.edit {
            if (uri == null) remove(KEY_MEDIA_TREE_URI) else putString(KEY_MEDIA_TREE_URI, uri)
            LEGACY_FOLDER_KEYS.forEach(::remove)
        }
    }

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

    fun loadOnboardingCompleted(): Boolean = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)

    fun saveOnboardingCompleted(completed: Boolean) {
        prefs.edit { putBoolean(KEY_ONBOARDING_COMPLETED, completed) }
    }

    fun shouldShowOnboarding(): Boolean {
        val completed = loadOnboardingCompleted()
        val hasMediaUri = !loadMediaTreeUri().isNullOrBlank()
        val shouldShow = resolveShouldShowOnboarding(
            onboardingCompleted = completed,
            hasMediaTreeUri = hasMediaUri,
        )
        if (!shouldShow && !completed) {
            saveOnboardingCompleted(true)
        }
        return shouldShow
    }

    fun loadLastUpdateCheckMs(): Long = prefs.getLong(KEY_LAST_UPDATE_CHECK_MS, 0L)

    fun saveLastUpdateCheckMs(timestampMs: Long) {
        prefs.edit { putLong(KEY_LAST_UPDATE_CHECK_MS, timestampMs) }
    }

    companion object {
        private const val PREFS_NAME = "yolker_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_MEDIA_TREE_URI = "media_tree_uri"
        private const val KEY_KEYBOARD_HEIGHT_DP = "keyboard_height_dp"
        private const val KEY_LAST_DESTINATION = "last_destination"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_LAST_UPDATE_CHECK_MS = "last_update_check_ms"
        private val LEGACY_FOLDER_KEYS = listOf(
            "sticker_tree_uri",
            "statuses_tree_uri",
            "video_notes_tree_uri",
            "voice_notes_tree_uri",
        )

        const val UPDATE_CHECK_COOLDOWN_MS = 12L * 60L * 60L * 1000L
        const val DEFAULT_KEYBOARD_HEIGHT_DP = 330
        const val MIN_KEYBOARD_HEIGHT_DP = 240
        const val MAX_KEYBOARD_HEIGHT_DP = 420
        const val KEYBOARD_HEIGHT_STEP_DP = 10

        fun resolveShouldShowOnboarding(
            onboardingCompleted: Boolean,
            hasMediaTreeUri: Boolean,
        ): Boolean = !onboardingCompleted && !hasMediaTreeUri

        fun shouldAutoCheckForUpdate(
            lastCheckedMs: Long,
            nowMs: Long,
            cooldownMs: Long = UPDATE_CHECK_COOLDOWN_MS,
        ): Boolean = lastCheckedMs <= 0L || (nowMs - lastCheckedMs) >= cooldownMs

        fun snapKeyboardHeightDp(rawDp: Int): Int {
            val clamped = rawDp.coerceIn(MIN_KEYBOARD_HEIGHT_DP, MAX_KEYBOARD_HEIGHT_DP)
            val offset = clamped - MIN_KEYBOARD_HEIGHT_DP
            val snappedSteps = (offset + KEYBOARD_HEIGHT_STEP_DP / 2) / KEYBOARD_HEIGHT_STEP_DP
            return (MIN_KEYBOARD_HEIGHT_DP + snappedSteps * KEYBOARD_HEIGHT_STEP_DP)
                .coerceIn(MIN_KEYBOARD_HEIGHT_DP, MAX_KEYBOARD_HEIGHT_DP)
        }
    }
}
