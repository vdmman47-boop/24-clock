package com.example.util

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Pure offline NOAA-formula sunrise & sunset calculator using the device's timezone
 * (zero GPS permission and zero network calls required).
 */
object SolarTimesUtil {
    data class SunTimes(
        val sunriseHour: Float,
        val sunsetHour: Float,
        val isPolarDay: Boolean = false,
        val isPolarNight: Boolean = false
    ) {
        fun formatSunrise(usePersianDigits: Boolean): String =
            if (isPolarDay || isPolarNight) "--:--" else formatHour(sunriseHour, usePersianDigits)

        fun formatSunset(usePersianDigits: Boolean): String =
            if (isPolarDay || isPolarNight) "--:--" else formatHour(sunsetHour, usePersianDigits)
    }

    private fun formatHour(hourFloat: Float, usePersianDigits: Boolean): String {
        val totalMinutes = ((hourFloat * 60f).roundToInt() % 1440 + 1440) % 1440
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        val raw = "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
        return PersianCalendarUtil.localizeDigits(raw, usePersianDigits)
    }

    fun computeForDate(
        epochMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): SunTimes {
        val (latDeg, lonDeg) = approximateCoords(timeZone, epochMillis)
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val offsetHours = timeZone.getOffset(epochMillis) / 3_600_000.0

        // Fractional year gamma (radians)
        val gamma = (2.0 * Math.PI / 365.0) * (dayOfYear - 1)

        // Equation of time (minutes)
        val eqTime = 229.18 * (
            0.000075 +
                0.001868 * cos(gamma) -
                0.032077 * sin(gamma) -
                0.014615 * cos(2.0 * gamma) -
                0.040849 * sin(2.0 * gamma)
            )

        // Solar declination (radians)
        val decl = 0.006918 -
            0.399912 * cos(gamma) +
            0.070257 * sin(gamma) -
            0.006758 * cos(2.0 * gamma) +
            0.000907 * sin(2.0 * gamma) -
            0.002697 * cos(3.0 * gamma) +
            0.00148 * sin(3.0 * gamma)

        val latRad = Math.toRadians(latDeg)
        val zenithRad = Math.toRadians(90.833) // Official sunrise/sunset refraction zenith

        val cosHa = (cos(zenithRad) / (cos(latRad) * cos(decl))) - (tan(latRad) * tan(decl))
        if (cosHa < -1.0) {
            return SunTimes(sunriseHour = 0f, sunsetHour = 24f, isPolarDay = true)
        }
        if (cosHa > 1.0) {
            return SunTimes(sunriseHour = 12f, sunsetHour = 12f, isPolarNight = true)
        }

        val haDeg = Math.toDegrees(acos(cosHa.coerceIn(-1.0, 1.0)))
        val sunriseUtcMin = 720.0 - 4.0 * (lonDeg + haDeg) - eqTime
        val sunsetUtcMin = 720.0 - 4.0 * (lonDeg - haDeg) - eqTime

        val sunriseLocalHrs = ((sunriseUtcMin + offsetHours * 60.0) / 60.0).let { ((it % 24.0) + 24.0) % 24.0 }
        val sunsetLocalHrs = ((sunsetUtcMin + offsetHours * 60.0) / 60.0).let { ((it % 24.0) + 24.0) % 24.0 }

        return SunTimes(
            sunriseHour = sunriseLocalHrs.toFloat(),
            sunsetHour = sunsetLocalHrs.toFloat()
        )
    }

    private fun approximateCoords(timeZone: TimeZone, epochMillis: Long): Pair<Double, Double> {
        return KNOWN_TIMEZONE_COORDS[timeZone.id] ?: run {
            val offsetHrs = timeZone.getOffset(epochMillis) / 3_600_000.0
            // Sensible mid-latitude fallback (Tehran latitude) with longitude estimated from TZ offset
            35.69 to (offsetHrs * 15.0)
        }
    }

    private val KNOWN_TIMEZONE_COORDS: Map<String, Pair<Double, Double>> = mapOf(
        "Asia/Tehran" to (35.69 to 51.39),
        "Europe/London" to (51.51 to -0.13),
        "America/New_York" to (40.71 to -74.01),
        "America/Los_Angeles" to (34.05 to -118.24),
        "America/Toronto" to (43.65 to -79.38),
        "America/Vancouver" to (49.28 to -123.12),
        "America/Chicago" to (41.88 to -87.63),
        "Europe/Paris" to (48.86 to 2.35),
        "Europe/Berlin" to (52.52 to 13.40),
        "Europe/Amsterdam" to (52.37 to 4.90),
        "Europe/Madrid" to (40.42 to -3.70),
        "Europe/Rome" to (41.90 to 12.50),
        "Europe/Zurich" to (47.37 to 8.54),
        "Europe/Vienna" to (48.21 to 16.37),
        "Europe/Stockholm" to (59.33 to 18.07),
        "Europe/Oslo" to (59.91 to 10.75),
        "Europe/Istanbul" to (41.01 to 28.98),
        "Europe/Moscow" to (55.76 to 37.62),
        "Europe/Athens" to (37.98 to 23.73),
        "Europe/Brussels" to (50.85 to 4.35),
        "Asia/Dubai" to (25.20 to 55.27),
        "Asia/Doha" to (25.29 to 51.53),
        "Asia/Baku" to (40.41 to 49.87),
        "Asia/Yerevan" to (40.18 to 44.51),
        "Asia/Tbilisi" to (41.72 to 44.83),
        "Asia/Kabul" to (34.56 to 69.21),
        "Asia/Karachi" to (24.86 to 67.00),
        "Asia/Kolkata" to (28.61 to 77.21),
        "Asia/Bangkok" to (13.76 to 100.50),
        "Asia/Singapore" to (1.35 to 103.82),
        "Asia/Kuala_Lumpur" to (3.14 to 101.69),
        "Asia/Shanghai" to (31.23 to 121.47),
        "Asia/Hong_Kong" to (22.32 to 114.17),
        "Asia/Seoul" to (37.57 to 126.98),
        "Asia/Tokyo" to (35.68 to 139.65),
        "Australia/Sydney" to (-33.87 to 151.21),
        "Australia/Melbourne" to (-37.81 to 144.96),
        "Pacific/Auckland" to (-36.85 to 174.76),
        "Africa/Cairo" to (30.04 to 31.24),
        "Africa/Johannesburg" to (-26.20 to 28.05),
        "America/Sao_Paulo" to (-23.55 to -46.63),
        "America/Mexico_City" to (19.43 to -99.13),
        "America/Buenos_Aires" to (-34.60 to -58.38),
        "UTC" to (51.48 to 0.0)
    )
}
