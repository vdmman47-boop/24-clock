package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.ClockPreferences
import com.example.model.WorldCapitalsCatalog
import com.example.model.WorldCityCatalog
import com.example.ui.clock.ClockDialRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CapitalsAnd12HourHandsTest {

    @Test
    fun `All world capitals have valid IANA timezones and non-empty labels`() {
        val available = TimeZone.getAvailableIDs().toSet()
        val capitals = WorldCityCatalog.Cities
        assertTrue("Expected > 180 world capitals/cities, got ${capitals.size}", capitals.size > 180)
        assertEquals(WorldCapitalsCatalog.AllCapitals.size, capitals.size)

        val invalid = capitals.filter { it.timeZoneId !in available }.map { "${it.nameEn}=${it.timeZoneId}" }
        assertTrue("Invalid timezone IDs: $invalid", invalid.isEmpty())
        capitals.forEach { city ->
            assertTrue("Missing Persian name for ${city.nameEn}", city.nameFa.isNotBlank())
            assertTrue("Missing country name for ${city.nameEn}", city.countryFa.isNotBlank())
        }
    }

    @Test
    fun `Minute and second hands compute exact angles in normal and reverse modes`() {
        val utc = TimeZone.getTimeZone("UTC")
        val millis = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 27, 3, 15, 30)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Normal clockwise: 30s -> 180 - 90 = +90° (pointing down at 6)
        assertEquals(90f, ClockDialRenderer.secondAngleDegrees(millis, utc, isReverse = false), 0.01f)
        // Normal clockwise: 15m 30s -> 15.5 * 6 - 90 = 3°
        assertEquals(3f, ClockDialRenderer.minuteAngleDegrees(millis, utc, isReverse = false), 0.01f)

        // Reverse counter-clockwise: 30s -> -180 - 90 = -270° (equivalent to +90°)
        assertEquals(-270f, ClockDialRenderer.secondAngleDegrees(millis, utc, isReverse = true), 0.01f)
        // Reverse counter-clockwise: 15m 30s -> -93 - 90 = -183°
        assertEquals(-183f, ClockDialRenderer.minuteAngleDegrees(millis, utc, isReverse = true), 0.01f)

        // Sub-second smooth sweep check: 30.500s -> 183 - 90 = +93° clockwise, -273° reverse
        val halfSecondMillis = millis + 500L
        assertEquals(93f, ClockDialRenderer.secondAngleDegrees(halfSecondMillis, utc, isReverse = false), 0.01f)
        assertEquals(-273f, ClockDialRenderer.secondAngleDegrees(halfSecondMillis, utc, isReverse = true), 0.01f)
        assertEquals(3.05f, ClockDialRenderer.minuteAngleDegrees(halfSecondMillis, utc, isReverse = false), 0.01f)
    }

    @Test
    fun `12-hour classic dial renders cleanly with harmonized market halos`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ClockPreferences(
            is12HourMode = true,
            isDarkTheme = true,
            isReverseHands = false,
            showForexHalos = true,
            zones = listOf(
                com.example.model.WorldZone("lon", "Europe/London", "لندن", "LDN", 0xFF38BDF8L, true),
                com.example.model.WorldZone("ny", "America/New_York", "نیویورک", "NYC", 0xFF34D399L, true)
            )
        )
        // Wednesday 2026-12-23 14:00 UTC (both London and NY open)
        val openUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 23, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val bitmap = ClockDialRenderer.renderWidgetBitmap(
            context,
            480,
            480,
            openUtc,
            prefs,
            null
        )
        assertTrue(bitmap.byteCount < 1_000_000)
    }
}
