package com.example.model

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val musicVolume: Float = 0.62f,
    val musicMuted: Boolean = false,
    val sfxVolume: Float = 0.78f,
    val sfxMuted: Boolean = false,
    val currentMonth: Int = 5 // May default
)

class AppSettingsRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "vertical_grip_settings",
        Context.MODE_PRIVATE
    )

    private object Keys {
        const val GRAPHICS_QUALITY = "graphics_quality"
        const val MUSIC_VOLUME = "music_volume"
        const val MUSIC_MUTED = "music_muted"
        const val SFX_VOLUME = "sfx_volume"
        const val SFX_MUTED = "sfx_muted"
        const val CURRENT_MONTH = "current_month"
    }

    private fun readCurrent(): AppSettings {
        val qName = prefs.getString(Keys.GRAPHICS_QUALITY, GraphicsQuality.HIGH.name)
            ?: GraphicsQuality.HIGH.name
        val quality = runCatching { GraphicsQuality.valueOf(qName) }.getOrDefault(GraphicsQuality.HIGH)
        val rawMonth = prefs.getInt(Keys.CURRENT_MONTH, 5)
        return AppSettings(
            graphicsQuality = quality,
            musicVolume = prefs.getFloat(Keys.MUSIC_VOLUME, 0.62f).coerceIn(0f, 1f),
            musicMuted = prefs.getBoolean(Keys.MUSIC_MUTED, false),
            sfxVolume = prefs.getFloat(Keys.SFX_VOLUME, 0.78f).coerceIn(0f, 1f),
            sfxMuted = prefs.getBoolean(Keys.SFX_MUTED, false),
            currentMonth = ((rawMonth - 1) % 12 + 12) % 12 + 1
        )
    }

    private val _settings = MutableStateFlow(readCurrent())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun setGraphicsQuality(quality: GraphicsQuality) {
        prefs.edit().putString(Keys.GRAPHICS_QUALITY, quality.name).apply()
        _settings.value = readCurrent()
    }

    fun setMusicVolume(volume: Float) {
        prefs.edit().putFloat(Keys.MUSIC_VOLUME, volume.coerceIn(0f, 1f)).apply()
        _settings.value = readCurrent()
    }

    fun setMusicMuted(muted: Boolean) {
        prefs.edit().putBoolean(Keys.MUSIC_MUTED, muted).apply()
        _settings.value = readCurrent()
    }

    fun setSfxVolume(volume: Float) {
        prefs.edit().putFloat(Keys.SFX_VOLUME, volume.coerceIn(0f, 1f)).apply()
        _settings.value = readCurrent()
    }

    fun setSfxMuted(muted: Boolean) {
        prefs.edit().putBoolean(Keys.SFX_MUTED, muted).apply()
        _settings.value = readCurrent()
    }

    fun setCurrentMonth(month: Int) {
        val m = ((month - 1) % 12 + 12) % 12 + 1
        prefs.edit().putInt(Keys.CURRENT_MONTH, m).apply()
        _settings.value = readCurrent()
    }
}
