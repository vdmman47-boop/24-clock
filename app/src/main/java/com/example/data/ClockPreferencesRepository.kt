package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.example.model.ClockPreferences
import com.example.model.DialBackground
import com.example.model.HourlyChimeStyle
import com.example.model.WorldZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

class ClockPreferencesRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrateToV2IfNeeded()
    }

    private val _preferences = MutableStateFlow(loadFromDisk())
    val preferences: StateFlow<ClockPreferences> = _preferences.asStateFlow()

    private fun migrateToV2IfNeeded() {
        if (!prefs.getBoolean(KEY_V2_MIGRATED, false)) {
            prefs.edit()
                .putBoolean(KEY_PERSIAN_DIGITS, false)
                .putBoolean(KEY_12_HOUR_MODE, false)
                .putBoolean(KEY_V2_MIGRATED, true)
                .commit()
        }
    }

    fun reloadFromDisk(): ClockPreferences {
        val loaded = loadFromDisk()
        _preferences.value = loaded
        return loaded
    }

    @Synchronized
    fun update(transform: (ClockPreferences) -> ClockPreferences): ClockPreferences {
        val updated = transform(_preferences.value)
        _preferences.value = updated
        saveToDisk(updated)
        return updated
    }

    fun loadSync(): ClockPreferences = loadFromDisk()

    private fun loadFromDisk(): ClockPreferences {
        val isDark = prefs.getBoolean(KEY_DARK_THEME, true)
        val bg = DialBackground.fromKey(prefs.getString(KEY_BACKGROUND, DialBackground.CLEAN.key))
        val photoPath = prefs.getString(KEY_CUSTOM_PHOTO_PATH, null)?.takeIf { File(it).exists() }
        val effectiveBg = if (bg == DialBackground.CUSTOM_PHOTO && photoPath == null) {
            DialBackground.CLEAN
        } else {
            bg
        }
        val is12HourMode = prefs.getBoolean(KEY_12_HOUR_MODE, false)
        val isReverseHands = prefs.getBoolean(KEY_REVERSE_HANDS, false)
        val bezelColorArgb = prefs.getLong(KEY_BEZEL_COLOR, ClockPreferences.DEFAULT_BEZEL_COLOR)
        val showSunArc = prefs.getBoolean(KEY_SHOW_SUN_ARC, true)
        val hourlyChimeEnabled = prefs.getBoolean(KEY_HOURLY_CHIME, false)
        val hourlyChimeStyle = HourlyChimeStyle.fromKey(prefs.getString(KEY_HOURLY_CHIME_STYLE, HourlyChimeStyle.SEIKO.key))
        val hourlyChimeVolume = prefs.getFloat(KEY_HOURLY_CHIME_VOLUME, 0.85f).coerceIn(0.05f, 1.0f)
        val quietHoursEnabled = prefs.getBoolean(KEY_QUIET_HOURS_ENABLED, false)
        val quietStartHour = prefs.getInt(KEY_QUIET_START_HOUR, 23).coerceIn(0, 23)
        val quietEndHour = prefs.getInt(KEY_QUIET_END_HOUR, 7).coerceIn(0, 23)
        val isNightstandMode = prefs.getBoolean(KEY_NIGHTSTAND_MODE, false)
        val widgetGlassBackground = prefs.getBoolean(KEY_WIDGET_GLASS, false)
        val showPersianDigits = prefs.getBoolean(KEY_PERSIAN_DIGITS, false)
        val showMinuteTicks = prefs.getBoolean(KEY_MINUTE_TICKS, true)
        val showForexHalos = prefs.getBoolean(KEY_FOREX_HALOS, false)
        val marketAlertsEnabled = prefs.getBoolean(KEY_MARKET_ALERTS, false)
        val zonesJson = prefs.getString(KEY_ZONES_JSON, null)
        val zones = if (zonesJson == null) {
            ClockPreferences.DefaultZones
        } else {
            parseZones(zonesJson)
        }
        return ClockPreferences(
            isDarkTheme = isDark,
            background = effectiveBg,
            customPhotoPath = photoPath,
            is12HourMode = is12HourMode,
            isReverseHands = isReverseHands,
            bezelColorArgb = bezelColorArgb,
            showSunArc = showSunArc,
            hourlyChimeEnabled = hourlyChimeEnabled,
            hourlyChimeStyle = hourlyChimeStyle,
            hourlyChimeVolume = hourlyChimeVolume,
            quietHoursEnabled = quietHoursEnabled,
            quietStartHour = quietStartHour,
            quietEndHour = quietEndHour,
            isNightstandMode = isNightstandMode,
            widgetGlassBackground = widgetGlassBackground,
            showPersianDigits = showPersianDigits,
            showMinuteTicks = showMinuteTicks,
            showDigitalReadout = false,
            showForexHalos = showForexHalos,
            marketAlertsEnabled = marketAlertsEnabled,
            zones = zones.take(ClockPreferences.MAX_ZONES)
        )
    }

    private fun saveToDisk(data: ClockPreferences) {
        val zonesArray = JSONArray()
        data.zones.take(ClockPreferences.MAX_ZONES).forEach { z ->
            val obj = JSONObject()
                .put("id", z.id)
                .put("tz", z.timeZoneId)
                .put("label", z.cityNameFa)
                .put("code", z.shortCode)
                .put("color", z.colorArgb)
                .put("visible", z.isVisible)
            zonesArray.put(obj)
        }
        prefs.edit()
            .putBoolean(KEY_DARK_THEME, data.isDarkTheme)
            .putString(KEY_BACKGROUND, data.background.key)
            .putString(KEY_CUSTOM_PHOTO_PATH, data.customPhotoPath)
            .putBoolean(KEY_12_HOUR_MODE, data.is12HourMode)
            .putBoolean(KEY_REVERSE_HANDS, data.isReverseHands)
            .putLong(KEY_BEZEL_COLOR, data.bezelColorArgb)
            .putBoolean(KEY_SHOW_SUN_ARC, data.showSunArc)
            .putBoolean(KEY_HOURLY_CHIME, data.hourlyChimeEnabled)
            .putString(KEY_HOURLY_CHIME_STYLE, data.hourlyChimeStyle.key)
            .putFloat(KEY_HOURLY_CHIME_VOLUME, data.hourlyChimeVolume.coerceIn(0.05f, 1.0f))
            .putBoolean(KEY_QUIET_HOURS_ENABLED, data.quietHoursEnabled)
            .putInt(KEY_QUIET_START_HOUR, data.quietStartHour)
            .putInt(KEY_QUIET_END_HOUR, data.quietEndHour)
            .putBoolean(KEY_NIGHTSTAND_MODE, data.isNightstandMode)
            .putBoolean(KEY_WIDGET_GLASS, data.widgetGlassBackground)
            .putBoolean(KEY_PERSIAN_DIGITS, data.showPersianDigits)
            .putBoolean(KEY_MINUTE_TICKS, data.showMinuteTicks)
            .putBoolean(KEY_DIGITAL_READOUT, false)
            .putBoolean(KEY_FOREX_HALOS, data.showForexHalos)
            .putBoolean(KEY_MARKET_ALERTS, data.marketAlertsEnabled)
            .putString(KEY_ZONES_JSON, zonesArray.toString())
            .commit()
    }

    private fun parseZones(json: String): List<WorldZone> = runCatching {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    WorldZone(
                        id = obj.getString("id"),
                        timeZoneId = obj.getString("tz"),
                        cityNameFa = obj.getString("label"),
                        shortCode = obj.optString("code", obj.getString("label").take(3)),
                        colorArgb = obj.getLong("color"),
                        isVisible = obj.optBoolean("visible", true)
                    )
                )
            }
        }
    }.getOrDefault(ClockPreferences.DefaultZones)

    suspend fun saveCustomPhoto(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val orientation = resolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val targetSize = 960
            var sampleSize = 1
            val minDim = min(boundsOpts.outWidth, boundsOpts.outHeight)
            if (minDim > targetSize * 2) {
                while ((minDim / sampleSize) > targetSize * 2) {
                    sampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: error("Cannot decode selected image")

            val rotated = applyExifRotation(decoded, orientation)
            if (rotated !== decoded) decoded.recycle()

            val cropSize = min(rotated.width, rotated.height)
            if (cropSize <= 0) {
                rotated.recycle()
                error("Invalid image dimensions")
            }
            val xOffset = (rotated.width - cropSize) / 2
            val yOffset = (rotated.height - cropSize) / 2
            val cropped = Bitmap.createBitmap(rotated, xOffset, yOffset, cropSize, cropSize)
            if (cropped !== rotated) rotated.recycle()

            val scaled = Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
            if (scaled !== cropped) cropped.recycle()

            val outFile = File(context.filesDir, CUSTOM_PHOTO_FILE)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            scaled.recycle()

            val absolutePath = outFile.absolutePath
            update {
                it.copy(
                    customPhotoPath = absolutePath,
                    background = DialBackground.CUSTOM_PHOTO
                )
            }
            absolutePath
        }
    }

    fun clearCustomPhoto() {
        val path = _preferences.value.customPhotoPath
        if (path != null) {
            runCatching { File(path).delete() }
        }
        update {
            it.copy(
                customPhotoPath = null,
                background = if (it.background == DialBackground.CUSTOM_PHOTO) DialBackground.CLEAN else it.background
            )
        }
    }

    private fun applyExifRotation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    companion object {
        private const val PREFS_NAME = "saat24_prefs"
        private const val CUSTOM_PHOTO_FILE = "custom_dial_bg.jpg"
        private const val KEY_V2_MIGRATED = "v2_english_24top_migrated"
        private const val KEY_DARK_THEME = "is_dark_theme"
        private const val KEY_BACKGROUND = "dial_background"
        private const val KEY_CUSTOM_PHOTO_PATH = "custom_photo_path"
        private const val KEY_12_HOUR_MODE = "is_12_hour_mode"
        private const val KEY_REVERSE_HANDS = "is_reverse_hands"
        private const val KEY_BEZEL_COLOR = "bezel_color_argb"
        private const val KEY_SHOW_SUN_ARC = "show_sun_arc"
        private const val KEY_HOURLY_CHIME = "hourly_chime_enabled"
        private const val KEY_HOURLY_CHIME_STYLE = "hourly_chime_style"
        private const val KEY_HOURLY_CHIME_VOLUME = "hourly_chime_volume"
        private const val KEY_QUIET_HOURS_ENABLED = "quiet_hours_enabled"
        private const val KEY_QUIET_START_HOUR = "quiet_start_hour"
        private const val KEY_QUIET_END_HOUR = "quiet_end_hour"
        private const val KEY_NIGHTSTAND_MODE = "is_nightstand_mode"
        private const val KEY_WIDGET_GLASS = "widget_glass_bg"
        private const val KEY_PERSIAN_DIGITS = "show_persian_digits"
        private const val KEY_MINUTE_TICKS = "show_minute_ticks"
        private const val KEY_DIGITAL_READOUT = "show_digital_readout"
        private const val KEY_FOREX_HALOS = "show_forex_halos"
        private const val KEY_MARKET_ALERTS = "market_alerts_enabled"
        private const val KEY_ZONES_JSON = "world_zones_json"
    }
}
