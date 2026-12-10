package com.glasstube.app.data.local

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppIconOption(
    val id: String,
    val label: String,
    val description: String,
    val aliasClassName: String
) {
    PIXEL_MONO(
        id = "pixel_mono",
        label = "Pixel Monochrome",
        description = "Solid white pixel YT logo on obsidian",
        aliasClassName = "com.glasstube.app.LauncherPixel"
    ),
    OBSIDIAN_OUTLINE(
        id = "obsidian_outline",
        label = "Pixel Outline",
        description = "Stepped monochrome hollow outline",
        aliasClassName = "com.glasstube.app.LauncherObsidian"
    ),
    INVERTED_LIGHT(
        id = "inverted_light",
        label = "Light Pixel",
        description = "Dark pixel badge on crisp light tile",
        aliasClassName = "com.glasstube.app.LauncherInverted"
    ),
    DOT_MATRIX(
        id = "dot_matrix",
        label = "Dot Matrix",
        description = "Dithered pixel grid monochrome emblem",
        aliasClassName = "com.glasstube.app.LauncherMatrix"
    )
}

data class AppSettingsState(
    val selectedIconId: String = AppIconOption.PIXEL_MONO.id,
    val defaultQualityLabel: String = "Auto",
    val skipSeconds: Int = 10,
    val autoPip: Boolean = true,
    val startAudioOnly: Boolean = false,
    val edgeRefractionLevel: Float = 1.0f
)

/**
 * Persists user-facing App Settings and dynamically switches launcher app icons
 * via PackageManager activity-alias toggling.
 */
class AppSettingsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<AppSettingsState> = _state.asStateFlow()

    private fun loadState(): AppSettingsState = AppSettingsState(
        selectedIconId = prefs.getString(KEY_ICON, AppIconOption.PIXEL_MONO.id)
            ?: AppIconOption.PIXEL_MONO.id,
        defaultQualityLabel = prefs.getString(KEY_QUALITY, "Auto") ?: "Auto",
        skipSeconds = prefs.getInt(KEY_SKIP_SECONDS, 10),
        autoPip = prefs.getBoolean(KEY_AUTO_PIP, true),
        startAudioOnly = prefs.getBoolean(KEY_AUDIO_ONLY, false),
        edgeRefractionLevel = prefs.getFloat(KEY_REFRACTION, 1.0f)
    )

    fun selectAppIcon(option: AppIconOption) {
        val pm = appContext.packageManager
        AppIconOption.entries.forEach { entry ->
            val targetState = if (entry == option) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            pm.setComponentEnabledSetting(
                ComponentName(appContext, entry.aliasClassName),
                targetState,
                PackageManager.DONT_KILL_APP
            )
        }
        prefs.edit().putString(KEY_ICON, option.id).apply()
        _state.value = _state.value.copy(selectedIconId = option.id)
    }

    fun setDefaultQuality(qualityLabel: String) {
        prefs.edit().putString(KEY_QUALITY, qualityLabel).apply()
        _state.value = _state.value.copy(defaultQualityLabel = qualityLabel)
    }

    fun setSkipSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(5, 60)
        prefs.edit().putInt(KEY_SKIP_SECONDS, clamped).apply()
        _state.value = _state.value.copy(skipSeconds = clamped)
    }

    fun setAutoPip(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_PIP, enabled).apply()
        _state.value = _state.value.copy(autoPip = enabled)
    }

    fun setStartAudioOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUDIO_ONLY, enabled).apply()
        _state.value = _state.value.copy(startAudioOnly = enabled)
    }

    fun setEdgeRefractionLevel(level: Float) {
        val clamped = level.coerceIn(0.4f, 1.4f)
        prefs.edit().putFloat(KEY_REFRACTION, clamped).apply()
        _state.value = _state.value.copy(edgeRefractionLevel = clamped)
    }

    companion object {
        private const val PREFS_NAME = "glasstube_app_settings"
        private const val KEY_ICON = "selected_icon"
        private const val KEY_QUALITY = "default_quality"
        private const val KEY_SKIP_SECONDS = "skip_seconds"
        private const val KEY_AUTO_PIP = "auto_pip"
        private const val KEY_AUDIO_ONLY = "start_audio_only"
        private const val KEY_REFRACTION = "edge_refraction_level"
    }
}
