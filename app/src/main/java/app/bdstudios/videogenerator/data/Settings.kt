package app.bdstudios.videogenerator.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, DARK, LIGHT }

/** Small preferences: look, how often a task is checked, and what the background job may use. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _theme = MutableStateFlow(ThemeMode.entries.firstOrNull { it.name == prefs.getString(KEY_THEME, null) } ?: ThemeMode.DARK)
    val theme: StateFlow<ThemeMode> = _theme.asStateFlow()

    var pollSeconds: Int
        get() = prefs.getInt(KEY_POLL, 10).coerceIn(5, 120)
        set(value) = prefs.edit().putInt(KEY_POLL, value.coerceIn(5, 120)).apply()

    var wifiOnly: Boolean
        get() = prefs.getBoolean(KEY_WIFI, false)
        set(value) = prefs.edit().putBoolean(KEY_WIFI, value).apply()

    var notify: Boolean
        get() = prefs.getBoolean(KEY_NOTIFY, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFY, value).apply()

    fun setTheme(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _theme.value = mode
    }

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_POLL = "poll_seconds"
        const val KEY_WIFI = "wifi_only"
        const val KEY_NOTIFY = "notify"
    }
}
