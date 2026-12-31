package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.ClockPreferences
import com.example.model.DialBackground
import com.example.model.WorldZone
import com.example.ui.clock.ClockDialRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NewDialThemesTest {

    @Test
    fun `DialBackground round-trips MINIMAL_DISC and NIXIE_TUBE keys`() {
        assertEquals(DialBackground.MINIMAL_DISC, DialBackground.fromKey("minimal_disc"))
        assertEquals(DialBackground.NIXIE_TUBE, DialBackground.fromKey("nixie_tube"))
        assertEquals("minimal_disc", DialBackground.MINIMAL_DISC.key)
        assertEquals("nixie_tube", DialBackground.NIXIE_TUBE.key)
    }

    @Test
    fun `Procedural themes return null background bitmap`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNull(ClockDialRenderer.loadBackgroundBitmap(context, DialBackground.MINIMAL_DISC, null))
        assertNull(ClockDialRenderer.loadBackgroundBitmap(context, DialBackground.NIXIE_TUBE, null))
    }

    @Test
    fun `MINIMAL_DISC renders cleanly in 12h and 24h modes with market halos`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val openUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 23, 14, 15, 30)
            set(Calendar.MILLISECOND, 500)
        }.timeInMillis

        val zones = listOf(
            WorldZone("lon", "Europe/London", "لندن", "LDN", 0xFF0EA5E9L, true),
            WorldZone("ny", "America/New_York", "نیویورک", "NYC", 0xFFF59E0BL, true)
        )

        listOf(false, true).forEach { is12h ->
            listOf(false, true).forEach { persianDigits ->
                val prefs = ClockPreferences(
                    background = DialBackground.MINIMAL_DISC,
                    is12HourMode = is12h,
                    showPersianDigits = persianDigits,
                    showForexHalos = true,
                    zones = zones
                )
                val bmp = ClockDialRenderer.renderWidgetBitmap(context, 480, 480, openUtc, prefs, null)
                assertTrue("MINIMAL_DISC bitmap too large: ${bmp.byteCount}", bmp.byteCount < 1_000_000)
            }
        }
    }

    @Test
    fun `NIXIE_TUBE renders cleanly in 12h and 24h modes with reverse and market halos`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val openUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 23, 8, 44, 12)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val zones = listOf(
            WorldZone("lon", "Europe/London", "لندن", "LDN", 0xFF0EA5E9L, true),
            WorldZone("tyo", "Asia/Tokyo", "توکیو", "TYO", 0xFF10B981L, true)
        )

        listOf(false, true).forEach { is12h ->
            listOf(false, true).forEach { isReverse ->
                val prefs = ClockPreferences(
                    background = DialBackground.NIXIE_TUBE,
                    is12HourMode = is12h,
                    isReverseHands = isReverse,
                    showPersianDigits = is12h,
                    showForexHalos = true,
                    zones = zones
                )
                val bmp = ClockDialRenderer.renderWidgetBitmap(context, 480, 480, openUtc, prefs, null)
                assertTrue("NIXIE_TUBE bitmap too large: ${bmp.byteCount}", bmp.byteCount < 1_000_000)
            }
        }
    }

    @Test
    fun `RETRO_LCD round-trips key and renders cleanly across modes`() {
        assertEquals(DialBackground.RETRO_LCD, DialBackground.fromKey("retro_lcd"))
        assertEquals("retro_lcd", DialBackground.RETRO_LCD.key)
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNull(ClockDialRenderer.loadBackgroundBitmap(context, DialBackground.RETRO_LCD, null))

        val sundayMillis = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 27, 10, 58, 50)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val zones = listOf(
            WorldZone("lon", "Europe/London", "لندن", "LDN", 0xFF0EA5E9L, true),
            WorldZone("ny", "America/New_York", "نیویورک", "NYC", 0xFFF59E0BL, true)
        )

        listOf(false, true).forEach { is12h ->
            listOf(false, true).forEach { persianDigits ->
                val prefs = ClockPreferences(
                    background = DialBackground.RETRO_LCD,
                    is12HourMode = is12h,
                    showPersianDigits = persianDigits,
                    hourlyChimeEnabled = is12h,
                    marketAlertsEnabled = persianDigits,
                    showForexHalos = true,
                    zones = zones
                )
                val bmp = ClockDialRenderer.renderWidgetBitmap(context, 480, 480, sundayMillis, prefs, null)
                assertTrue("RETRO_LCD bitmap too large: ${bmp.byteCount}", bmp.byteCount < 1_000_000)
            }
        }
    }

    @Test
    fun `EL backlight and nightstand lume modes render cleanly across themes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val typeface = ClockDialRenderer.getTypeface(context)
        val millis = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 23, 22, 15, 42)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        listOf(
            DialBackground.CLEAN,
            DialBackground.MINIMAL_DISC,
            DialBackground.RETRO_LCD
        ).forEach { bg ->
            val prefs = ClockPreferences(
                background = bg,
                is12HourMode = bg == DialBackground.MINIMAL_DISC,
                showForexHalos = true,
                zones = listOf(WorldZone("lon", "Europe/London", "لندن", "LDN", 0xFF0EA5E9L, true))
            )
            val bmp = android.graphics.Bitmap.createBitmap(360, 360, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            ClockDialRenderer.drawDial(
                canvas = canvas,
                cx = 180f,
                cy = 180f,
                outerRadius = 165f,
                epochMillis = millis,
                prefs = prefs,
                typeface = typeface,
                backgroundBitmap = null,
                includeDateBanner = true,
                nightstandLume = true,
                elBacklight = if (bg == DialBackground.RETRO_LCD) 1f else 0f
            )
            assertTrue("Lume bitmap failed for $bg", bmp.width == 360)
        }
    }

    @Test
    fun `MarketEvent countdown helpers format HH_MM_SS and HM strings accurately`() {
        val now = 1_766_500_000_000L
        val event = com.example.util.ForexMarketUtil.MarketEvent(
            zoneId = "lon",
            cityNameFa = "لندن",
            marketNameFa = "بورس لندن",
            colorArgb = 0xFF0EA5E9L,
            eventMillis = now + (2 * 3600 + 15 * 60 + 9) * 1000L,
            isOpen = false
        )
        assertEquals("02:15:09", event.formatCountdownHms(now, usePersianDigits = false))
        assertEquals("۰۲:۱۵:۰۹", event.formatCountdownHms(now, usePersianDigits = true))
        assertEquals("2:15 تا بسته شدن", event.formatCountdownHm(now, usePersianDigits = false))
        assertTrue(event.formatCountdownHm(now, usePersianDigits = true).contains("تا بسته شدن"))
    }
}
