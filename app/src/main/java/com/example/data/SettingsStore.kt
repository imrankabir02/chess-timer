package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.ui.theme.BoardTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Which colour scheme the app uses. */
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light"),
}

/** The app-wide settings. Sound and haptics apply to chess, Ludo and the clock alike. */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val boardTheme: BoardTheme = BoardTheme.WOOD,
    /** "Board perspective": the chess board leans back. Off by default. */
    val boardPerspective: Boolean = false,
    val sound: Boolean = true,
    val haptics: Boolean = true,
    val reducedMotion: Boolean = false,
)

/**
 * Keeps [AppSettings] in SharedPreferences. Games and presets stay in Room; this file only holds
 * these few switches, so nothing in the database changes.
 */
class SettingsStore(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    )

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun update(change: (AppSettings) -> AppSettings) {
        val next = change(_settings.value)
        if (next == _settings.value) return
        prefs.edit()
            .putString(KEY_THEME, next.themeMode.name)
            .putString(KEY_BOARD, next.boardTheme.name)
            .putBoolean(KEY_PERSPECTIVE, next.boardPerspective)
            .putBoolean(KEY_SOUND, next.sound)
            .putBoolean(KEY_HAPTICS, next.haptics)
            .putBoolean(KEY_REDUCED_MOTION, next.reducedMotion)
            .apply()
        _settings.value = next
    }

    private fun read(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            themeMode = enumOr(prefs.getString(KEY_THEME, null), defaults.themeMode),
            boardTheme = enumOr(prefs.getString(KEY_BOARD, null), defaults.boardTheme),
            boardPerspective = prefs.getBoolean(KEY_PERSPECTIVE, defaults.boardPerspective),
            sound = prefs.getBoolean(KEY_SOUND, defaults.sound),
            haptics = prefs.getBoolean(KEY_HAPTICS, defaults.haptics),
            reducedMotion = prefs.getBoolean(KEY_REDUCED_MOTION, defaults.reducedMotion),
        )
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: fallback

    private companion object {
        const val FILE = "app_settings"
        const val KEY_THEME = "theme_mode"
        const val KEY_BOARD = "board_theme"
        const val KEY_PERSPECTIVE = "board_perspective"
        const val KEY_SOUND = "sound"
        const val KEY_HAPTICS = "haptics"
        const val KEY_REDUCED_MOTION = "reduced_motion"
    }
}
