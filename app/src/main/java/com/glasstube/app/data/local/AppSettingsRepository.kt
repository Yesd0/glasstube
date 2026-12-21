package com.glasstube.app.data.local

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.glasstube.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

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

enum class GlassPreset(
    val id: String,
    val label: String,
    val description: String,
    val blurDp: Float,
    val opacity: Float,
    val refraction: Float
) {
    BALANCED(
        id = "balanced",
        label = "Mixed Clean",
        description = "Smooth frosted floating glass with crisp OLED cards",
        blurDp = 24f,
        opacity = 0.60f,
        refraction = 0.35f
    ),
    FROSTED(
        id = "frosted",
        label = "Frosted",
        description = "Deep ultra-smooth frosted blur over scrolling video",
        blurDp = 28f,
        opacity = 0.72f,
        refraction = 0.15f
    ),
    CLEAR(
        id = "clear",
        label = "Clear Glass",
        description = "Lighter translucent glass with crisp specular rim",
        blurDp = 12f,
        opacity = 0.36f,
        refraction = 0.85f
    ),
    MINIMAL(
        id = "minimal",
        label = "Pure OLED",
        description = "Zero blur shader • Maximum speed & battery",
        blurDp = 0f,
        opacity = 0.90f,
        refraction = 0.0f
    );

    companion object {
        fun fromId(id: String?): GlassPreset =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

data class AppSettingsState(
    val selectedIconId: String = AppIconOption.PIXEL_MONO.id,
    val customIconPath: String = "",
    val defaultQualityLabel: String = "Auto",
    val preferredVideoAudioCode: String = "default",
    val preferredShortsAudioCode: String = "default",
    val contentRegionCode: String = "US",
    val skipSeconds: Int = 10,
    val autoPip: Boolean = true,
    val startAudioOnly: Boolean = false,
    val ambientModeEnabled: Boolean = true,
    val glassPresetId: String = GlassPreset.BALANCED.id,
    val frostedBlurDp: Float = GlassPreset.BALANCED.blurDp,
    val glassOpacity: Float = GlassPreset.BALANCED.opacity,
    val edgeRefractionLevel: Float = GlassPreset.BALANCED.refraction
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
        customIconPath = prefs.getString(KEY_CUSTOM_ICON, "").orEmpty()
            .takeIf { it.isNotBlank() && File(it).exists() }.orEmpty(),
        defaultQualityLabel = prefs.getString(KEY_QUALITY, "Auto") ?: "Auto",
        preferredVideoAudioCode = prefs.getString(KEY_VIDEO_AUDIO_LANG, "default") ?: "default",
        preferredShortsAudioCode = prefs.getString(KEY_SHORTS_AUDIO_LANG, "default") ?: "default",
        contentRegionCode = prefs.getString(KEY_REGION, "US") ?: "US",
        skipSeconds = prefs.getInt(KEY_SKIP_SECONDS, 10),
        autoPip = prefs.getBoolean(KEY_AUTO_PIP, true),
        startAudioOnly = prefs.getBoolean(KEY_AUDIO_ONLY, false),
        ambientModeEnabled = prefs.getBoolean(KEY_AMBIENT_MODE, true),
        glassPresetId = prefs.getString(KEY_GLASS_PRESET, GlassPreset.BALANCED.id)
            ?: GlassPreset.BALANCED.id,
        frostedBlurDp = prefs.getFloat(KEY_FROSTED_BLUR, GlassPreset.BALANCED.blurDp).coerceIn(0f, 28f),
        glassOpacity = prefs.getFloat(KEY_GLASS_OPACITY, GlassPreset.BALANCED.opacity).coerceIn(0.05f, 0.92f),
        edgeRefractionLevel = prefs.getFloat(KEY_REFRACTION, GlassPreset.BALANCED.refraction).coerceIn(0f, 1.4f)
    )

    fun selectAppIcon(option: AppIconOption) {
        if (BuildConfig.IS_TV) return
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

    fun setPreferredVideoAudio(languageCode: String) {
        val clean = languageCode.trim().lowercase().ifBlank { "default" }
        prefs.edit().putString(KEY_VIDEO_AUDIO_LANG, clean).apply()
        _state.value = _state.value.copy(preferredVideoAudioCode = clean)
    }

    fun setPreferredShortsAudio(languageCode: String) {
        val clean = languageCode.trim().lowercase().ifBlank { "default" }
        prefs.edit().putString(KEY_SHORTS_AUDIO_LANG, clean).apply()
        _state.value = _state.value.copy(preferredShortsAudioCode = clean)
    }

    fun setContentRegion(regionCode: String) {
        val clean = regionCode.trim().uppercase().ifBlank { "US" }
        prefs.edit().putString(KEY_REGION, clean).apply()
        _state.value = _state.value.copy(contentRegionCode = clean)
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

    fun setAmbientModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AMBIENT_MODE, enabled).apply()
        _state.value = _state.value.copy(ambientModeEnabled = enabled)
    }

    fun applyGlassPreset(preset: GlassPreset) {
        prefs.edit()
            .putString(KEY_GLASS_PRESET, preset.id)
            .putFloat(KEY_FROSTED_BLUR, preset.blurDp)
            .putFloat(KEY_GLASS_OPACITY, preset.opacity)
            .putFloat(KEY_REFRACTION, preset.refraction)
            .apply()
        _state.value = _state.value.copy(
            glassPresetId = preset.id,
            frostedBlurDp = preset.blurDp,
            glassOpacity = preset.opacity,
            edgeRefractionLevel = preset.refraction
        )
    }

    fun setFrostedBlurDp(blurDp: Float) {
        val clamped = blurDp.coerceIn(0f, 28f)
        prefs.edit().putFloat(KEY_FROSTED_BLUR, clamped).apply()
        _state.value = _state.value.copy(frostedBlurDp = clamped)
    }

    fun setGlassOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0.05f, 0.92f)
        prefs.edit().putFloat(KEY_GLASS_OPACITY, clamped).apply()
        _state.value = _state.value.copy(glassOpacity = clamped)
    }

    fun setEdgeRefractionLevel(level: Float) {
        val clamped = level.coerceIn(0f, 1.4f)
        prefs.edit().putFloat(KEY_REFRACTION, clamped).apply()
        _state.value = _state.value.copy(edgeRefractionLevel = clamped)
    }

    suspend fun saveCustomIconFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val outFile = File(appContext.filesDir, "custom_app_icon.png")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                val raw = BitmapFactory.decodeStream(input)
                    ?: error("Could not read selected image.")
                val size = 256
                val minDim = minOf(raw.width, raw.height).coerceAtLeast(1)
                val cropX = (raw.width - minDim) / 2
                val cropY = (raw.height - minDim) / 2
                val square = Bitmap.createBitmap(raw, cropX, cropY, minDim, minDim)
                val scaled = Bitmap.createScaledBitmap(square, size, size, true)

                val rounded = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(rounded)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                val rect = RectF(0f, 0f, size.toFloat(), size.toFloat())
                canvas.drawRoundRect(rect, size * 0.22f, size * 0.22f, paint)
                paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                canvas.drawBitmap(scaled, 0f, 0f, paint)

                FileOutputStream(outFile).use { fos ->
                    rounded.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                if (square !== raw) square.recycle()
                if (scaled !== square) scaled.recycle()
                rounded.recycle()
                raw.recycle()
            } ?: error("Unable to open image.")

            val savedPath = outFile.absolutePath
            prefs.edit().putString(KEY_CUSTOM_ICON, savedPath).apply()
            _state.value = _state.value.copy(customIconPath = savedPath)
            savedPath
        }
    }

    fun clearCustomIcon() {
        prefs.getString(KEY_CUSTOM_ICON, null)?.let { runCatching { File(it).delete() } }
        prefs.edit().remove(KEY_CUSTOM_ICON).apply()
        _state.value = _state.value.copy(customIconPath = "")
    }

    fun pinCustomIconShortcut(): Boolean {
        val path = _state.value.customIconPath
        if (path.isBlank() || !File(path).exists()) return false
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(appContext)) return false
        val bmp = BitmapFactory.decodeFile(path) ?: return false
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)
            ?.apply { action = Intent.ACTION_MAIN }
            ?: return false
        val shortcut = ShortcutInfoCompat.Builder(appContext, "pixcletube_custom_icon")
            .setShortLabel("PixcleTube")
            .setLongLabel("PixcleTube")
            .setIcon(IconCompat.createWithBitmap(bmp))
            .setIntent(launchIntent)
            .build()
        return ShortcutManagerCompat.requestPinShortcut(appContext, shortcut, null)
    }

    companion object {
        private const val PREFS_NAME = "glasstube_app_settings"
        private const val KEY_ICON = "selected_icon"
        private const val KEY_CUSTOM_ICON = "custom_icon_path"
        private const val KEY_QUALITY = "default_quality"
        private const val KEY_VIDEO_AUDIO_LANG = "preferred_video_audio_lang"
        private const val KEY_SHORTS_AUDIO_LANG = "preferred_shorts_audio_lang"
        private const val KEY_REGION = "content_region_code"
        private const val KEY_SKIP_SECONDS = "skip_seconds"
        private const val KEY_AUTO_PIP = "auto_pip"
        private const val KEY_AUDIO_ONLY = "start_audio_only"
        private const val KEY_AMBIENT_MODE = "ambient_mode_enabled"
        private const val KEY_GLASS_PRESET = "glass_preset_id"
        private const val KEY_FROSTED_BLUR = "frosted_blur_dp"
        private const val KEY_GLASS_OPACITY = "glass_opacity"
        private const val KEY_REFRACTION = "edge_refraction_level"
    }
}
