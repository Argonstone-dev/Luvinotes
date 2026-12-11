package com.rustvideoplayer.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rustvideoplayer.ui.theme.ThemeMode

/** Pengaturan aplikasi + posisi resume, disimpan di SharedPreferences. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val positions = context.getSharedPreferences("playback", Context.MODE_PRIVATE)

    var themeMode by mutableStateOf(readTheme())
        private set

    var dynamicColor by mutableStateOf(prefs.getBoolean("dynamic_color", true))
        private set

    var pipEnabled by mutableStateOf(prefs.getBoolean("pip", true))
        private set

    var subtitleSize by mutableFloatStateOf(prefs.getFloat("subtitle_size", 18f))
        private set

    private fun readTheme(): ThemeMode {
        val name = prefs.getString("theme", ThemeMode.System.name) ?: ThemeMode.System.name
        return try {
            ThemeMode.valueOf(name)
        } catch (e: IllegalArgumentException) {
            ThemeMode.System
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        themeMode = mode
        prefs.edit().putString("theme", mode.name).apply()
    }

    fun updateDynamicColor(enabled: Boolean) {
        dynamicColor = enabled
        prefs.edit().putBoolean("dynamic_color", enabled).apply()
    }

    fun updatePipEnabled(enabled: Boolean) {
        pipEnabled = enabled
        prefs.edit().putBoolean("pip", enabled).apply()
    }

    fun updateSubtitleSize(size: Float) {
        subtitleSize = size
        prefs.edit().putFloat("subtitle_size", size).apply()
    }

    fun getPosition(uri: String): Long = positions.getLong(uri, 0L)

    fun savePosition(uri: String, positionMs: Long) {
        positions.edit().putLong(uri, positionMs).apply()
    }

    fun clearPosition(uri: String) {
        positions.edit().remove(uri).apply()
    }

    fun clearAllPositions() {
        positions.edit().clear().apply()
    }
}
