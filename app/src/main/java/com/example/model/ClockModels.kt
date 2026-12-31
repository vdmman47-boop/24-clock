package com.example.model

import java.util.Calendar

enum class DialBackground(val key: String) {
    CLEAN("clean"),
    MINIMAL_DISC("minimal_disc"),
    NIXIE_TUBE("nixie_tube"),
    RETRO_LCD("retro_lcd"),
    CARPET("carpet"),
    IRAN_MAP("iran_map"),
    LION_SUN("lion_sun"),
    FARAVAHAR("faravahar"),
    CUSTOM_PHOTO("custom_photo");

    companion object {
        fun fromKey(key: String?): DialBackground =
            entries.firstOrNull { it.key == key } ?: CLEAN
    }
}

enum class HourlyChimeStyle(
    val key: String,
    val labelFa: String,
    val subtitleFa: String
) {
    SEIKO("seiko", "بوق سیکو", "دو بیپ کلاسیک ساعت دیجیتال"),
    WOOD_CHIME("wood_chime", "زنگ چوبی ملایم", "نوای گرم و آرام زنگ چوبی"),
    WALL_CLOCK("wall_clock", "تیک‌تاک دیواری", "تک‌ضرب نرم شبیه ساعت دیواری");

    companion object {
        fun fromKey(key: String?): HourlyChimeStyle =
            entries.firstOrNull { it.key == key } ?: SEIKO
    }
}

data class WorldZone(
    val id: String,
    val timeZoneId: String,
    val cityNameFa: String,
    val shortCode: String,
    val colorArgb: Long,
    val isVisible: Boolean = true
)

data class AlarmItem(
    val id: String,
    val hour: Int,
    val minute: Int,
    val label: String = "",
    val enabled: Boolean = true,
    /** Calendar.SATURDAY .. Calendar.FRIDAY; empty set = one-time alarm */
    val repeatDays: Set<Int> = emptySet(),
    val speakWithVoiceProfile: Boolean = false
) {
    companion object {
        /** Ordered Saturday (شنبه) through Friday (جمعه) */
        val PersianWeekOrder = listOf(
            Calendar.SATURDAY,
            Calendar.SUNDAY,
            Calendar.MONDAY,
            Calendar.TUESDAY,
            Calendar.WEDNESDAY,
            Calendar.THURSDAY,
            Calendar.FRIDAY
        )

        fun shortDayName(calendarDay: Int): String = when (calendarDay) {
            Calendar.SATURDAY -> "ش"
            Calendar.SUNDAY -> "ی"
            Calendar.MONDAY -> "د"
            Calendar.TUESDAY -> "س"
            Calendar.WEDNESDAY -> "چ"
            Calendar.THURSDAY -> "پ"
            Calendar.FRIDAY -> "ج"
            else -> ""
        }

        fun fullDayName(calendarDay: Int): String = when (calendarDay) {
            Calendar.SATURDAY -> "شنبه"
            Calendar.SUNDAY -> "یکشنبه"
            Calendar.MONDAY -> "دوشنبه"
            Calendar.TUESDAY -> "سه‌شنبه"
            Calendar.WEDNESDAY -> "چهارشنبه"
            Calendar.THURSDAY -> "پنجشنبه"
            Calendar.FRIDAY -> "جمعه"
            else -> ""
        }
    }
}

data class BezelColorPreset(
    val nameFa: String,
    val colorArgb: Long
)

data class ClockPreferences(
    val isDarkTheme: Boolean = true,
    val background: DialBackground = DialBackground.CLEAN,
    val customPhotoPath: String? = null,
    val is12HourMode: Boolean = false,
    val isReverseHands: Boolean = false,
    val bezelColorArgb: Long = DEFAULT_BEZEL_COLOR,
    val showSunArc: Boolean = true,
    val hourlyChimeEnabled: Boolean = false,
    val hourlyChimeStyle: HourlyChimeStyle = HourlyChimeStyle.SEIKO,
    val hourlyChimeVolume: Float = 0.85f,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Int = 23,
    val quietEndHour: Int = 7,
    val isNightstandMode: Boolean = false,
    val widgetGlassBackground: Boolean = false,
    val showPersianDigits: Boolean = false,
    val showMinuteTicks: Boolean = true,
    val showDigitalReadout: Boolean = false,
    val showForexHalos: Boolean = false,
    val marketAlertsEnabled: Boolean = false,
    val zones: List<WorldZone> = DefaultZones
) {
    companion object {
        const val MAX_ZONES = 5
        const val DEFAULT_BEZEL_COLOR = 0xFFCBA352L

        val BezelPalette: List<BezelColorPreset> = listOf(
            BezelColorPreset("طلایی", 0xFFCBA352L),
            BezelColorPreset("نقره‌ای", 0xFFC0C7D1L),
            BezelColorPreset("رزگلد", 0xFFD49A89L),
            BezelColorPreset("مشکی", 0xFF282D36L),
            BezelColorPreset("پلاتینیوم", 0xFFE2E6ECL),
            BezelColorPreset("برنز", 0xFF8B5E3CL),
            BezelColorPreset("مسی", 0xFFB86B43L),
            BezelColorPreset("سرمه‌ای", 0xFF2C4A75L),
            BezelColorPreset("زمردی", 0xFF2A7A5FL),
            BezelColorPreset("زرشکی", 0xFF942E3BL)
        )

        val DefaultZones = listOf(
            WorldZone(
                id = "default_london",
                timeZoneId = "Europe/London",
                cityNameFa = "لندن",
                shortCode = "LDN",
                colorArgb = 0xFF0EA5E9,
                isVisible = true
            ),
            WorldZone(
                id = "default_newyork",
                timeZoneId = "America/New_York",
                cityNameFa = "نیویورک",
                shortCode = "NYC",
                colorArgb = 0xFFF59E0B,
                isVisible = true
            )
        )
    }
}

data class PresetCity(
    val timeZoneId: String,
    val nameFa: String,
    val nameEn: String,
    val countryFa: String,
    val shortCode: String,
    val suggestedColor: Long
)

object WorldCityCatalog {
    val HandPalette: List<Long> = listOf(
        0xFF0EA5E9,
        0xFFF59E0B,
        0xFF10B981,
        0xFF8B5CF6,
        0xFF14B8A6,
        0xFFEC4899,
        0xFF2563EB,
        0xFFEAB308,
        0xFFF97316,
        0xFF06B6D4,
        0xFF84CC16,
        0xFFA855F7,
        0xFF64748B,
        0xFF0F172A
    )

    val Cities: List<PresetCity> = WorldCapitalsCatalog.AllCapitals
}
