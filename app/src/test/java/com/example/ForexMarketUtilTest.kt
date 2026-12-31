package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.ClockPreferences
import com.example.model.WorldZone
import com.example.ui.clock.ClockDialRenderer
import com.example.util.ForexMarketUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ForexMarketUtilTest {

    private fun utcMillis(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(year, monthZeroBased, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `London and New York are closed all day on Saturday and Sunday`() {
        val sat = utcMillis(2026, Calendar.DECEMBER, 26, 12, 0)
        val sun = utcMillis(2026, Calendar.DECEMBER, 27, 15, 0)
        val utc = TimeZone.getTimeZone("UTC")
        val zones = ClockPreferences.DefaultZones

        val satStatus = ForexMarketUtil.getStatus(sat, utc, zones)
        assertTrue(satStatus.isClosedAllDay)
        assertFalse(satStatus.hasAnySessionToday)
        assertTrue(satStatus.sessions.none { it.drawsHaloToday })

        val sunStatus = ForexMarketUtil.getStatus(sun, utc, zones)
        assertTrue(sunStatus.isClosedAllDay)
        assertFalse(sunStatus.hasAnySessionToday)
        assertTrue(sunStatus.sessions.none { it.drawsHaloToday })
    }

    @Test
    fun `Weekday morning before open returns UPCOMING_TODAY and enables halos`() {
        val monMorning = utcMillis(2026, Calendar.DECEMBER, 28, 6, 0) // Monday 06:00 UTC
        val utc = TimeZone.getTimeZone("UTC")
        val status = ForexMarketUtil.getStatus(monMorning, utc, ClockPreferences.DefaultZones)

        assertFalse(status.isClosedAllDay)
        assertTrue(status.hasAnySessionToday)
        assertEquals(ForexMarketUtil.SessionState.UPCOMING_TODAY, status.sessions[0].state)
        assertEquals(ForexMarketUtil.SessionState.UPCOMING_TODAY, status.sessions[1].state)
        assertTrue(status.sessions.all { it.drawsHaloToday })
    }

    @Test
    fun `Weekday overlap shows both London and New York as OPEN_NOW`() {
        val monOverlap = utcMillis(2026, Calendar.DECEMBER, 28, 15, 0) // Monday 15:00 UTC (15:00 LDN, 10:00 NYC)
        val utc = TimeZone.getTimeZone("UTC")
        val status = ForexMarketUtil.getStatus(monOverlap, utc, ClockPreferences.DefaultZones)

        assertTrue(status.isLondonOpen)
        assertTrue(status.isNewYorkOpen)
        assertEquals(ForexMarketUtil.SessionState.OPEN_NOW, status.sessions[0].state)
        assertEquals(ForexMarketUtil.SessionState.OPEN_NOW, status.sessions[1].state)
    }

    @Test
    fun `Tehran trades on Saturday and is closed on Friday`() {
        val tehranTz = TimeZone.getTimeZone("Asia/Tehran")
        val tehranZone = listOf(
            WorldZone("thr", "Asia/Tehran", "تهران", "THR", 0xFF10B981, isVisible = true)
        )
        // Saturday 2026-12-26 10:00 Tehran = 06:30 UTC
        val satOpen = utcMillis(2026, Calendar.DECEMBER, 26, 6, 30)
        val satStatus = ForexMarketUtil.getStatus(satOpen, tehranTz, tehranZone)
        assertFalse(satStatus.isClosedAllDay)
        assertEquals(ForexMarketUtil.SessionState.OPEN_NOW, satStatus.sessions.single().state)
        assertEquals(0xFF10B981, satStatus.sessions.single().colorArgb)

        // Friday 2026-12-25 10:00 Tehran = 06:30 UTC
        val friClosed = utcMillis(2026, Calendar.DECEMBER, 25, 6, 30)
        val friStatus = ForexMarketUtil.getStatus(friClosed, tehranTz, tehranZone)
        assertTrue(friStatus.isClosedAllDay)
        assertEquals(ForexMarketUtil.SessionState.CLOSED_TODAY, friStatus.sessions.single().state)
    }

    @Test
    fun `Only visible zones produce market sessions with matching hand colors`() {
        val mon = utcMillis(2026, Calendar.DECEMBER, 28, 10, 0)
        val zones = listOf(
            WorldZone("ldn", "Europe/London", "لندن", "LDN", 0xFF0EA5E9, isVisible = true),
            WorldZone("nyc", "America/New_York", "نیویورک", "NYC", 0xFFF59E0B, isVisible = false),
            WorldZone("tyo", "Asia/Tokyo", "توکیو", "TYO", 0xFFEC4899, isVisible = true)
        )
        val sessions = ForexMarketUtil.getSessionsForZones(mon, zones, TimeZone.getTimeZone("UTC"))
        assertEquals(2, sessions.size)
        assertEquals("ldn", sessions[0].zoneId)
        assertEquals(0xFF0EA5E9, sessions[0].colorArgb)
        assertEquals("tyo", sessions[1].zoneId)
        assertEquals(0xFFEC4899, sessions[1].colorArgb)
    }

    @Test
    fun `Each city stock exchange halo aligns with that city own hand timezone`() {
        val mon = utcMillis(2026, Calendar.DECEMBER, 28, 12, 0)
        val zones = listOf(
            WorldZone("tyo", "Asia/Tokyo", "توکیو", "TYO", 0xFFEC4899, isVisible = true),
            WorldZone("ldn", "Europe/London", "لندن", "LDN", 0xFF0EA5E9, isVisible = true),
            WorldZone("nyc", "America/New_York", "نیویورک", "NYC", 0xFFF59E0B, isVisible = true),
            WorldZone("lax", "America/Los_Angeles", "لس‌آنجلس", "LAX", 0xFF06B6D4, isVisible = true)
        )
        // Even when device timezone is Tehran, each city halo follows its own hand!
        val tehranTz = TimeZone.getTimeZone("Asia/Tehran")
        val sessions = ForexMarketUtil.getSessionsForZones(mon, zones, tehranTz)

        val tokyo = sessions.first { it.zoneId == "tyo" }
        assertEquals(9f, tokyo.startHourLocal, 0.01f)
        assertEquals(15.5f, tokyo.endHourLocal, 0.01f)
        assertEquals("09:00–15:30", tokyo.formatLocalRange(false))

        val london = sessions.first { it.zoneId == "ldn" }
        assertEquals(8f, london.startHourLocal, 0.01f)
        assertEquals(16.5f, london.endHourLocal, 0.01f)

        val newYork = sessions.first { it.zoneId == "nyc" }
        assertEquals(9.5f, newYork.startHourLocal, 0.01f)
        assertEquals(16f, newYork.endHourLocal, 0.01f)

        val losAngeles = sessions.first { it.zoneId == "lax" }
        assertEquals(6.5f, losAngeles.startHourLocal, 0.01f)
        assertEquals(13f, losAngeles.endHourLocal, 0.01f)
    }

    @Test
    fun `No halos are returned when no city hand is enabled`() {
        val mon = utcMillis(2026, Calendar.DECEMBER, 28, 14, 0)
        val hiddenZones = listOf(
            WorldZone("ldn", "Europe/London", "لندن", "LDN", 0xFF0EA5E9, isVisible = false),
            WorldZone("nyc", "America/New_York", "نیویورک", "NYC", 0xFFF59E0B, isVisible = false)
        )
        assertTrue(ForexMarketUtil.getSessionsForZones(mon, emptyList()).isEmpty())
        assertTrue(ForexMarketUtil.getSessionsForZones(mon, hiddenZones).isEmpty())

        val status = ForexMarketUtil.getStatus(mon, TimeZone.getTimeZone("UTC"), hiddenZones)
        assertTrue(status.noZonesSelected)
        assertFalse(status.hasAnySessionToday)
    }

    @Test
    fun `Official annual holidays close exchanges and return Persian reason`() {
        // Christmas Day 2026-12-25 (Friday)
        val christmas = utcMillis(2026, Calendar.DECEMBER, 25, 15, 0)
        val utc = TimeZone.getTimeZone("UTC")
        val statusXmas = ForexMarketUtil.getStatus(christmas, utc, ClockPreferences.DefaultZones)
        assertTrue(statusXmas.isClosedAllDay)
        assertEquals("کریسمس", statusXmas.sessions[0].holidayNameFa)
        assertEquals("کریسمس", statusXmas.sessions[1].holidayNameFa)

        // Good Friday 2026-04-03 (Easter Sunday 2026 is April 5)
        assertEquals(4 to 5, ForexMarketUtil.easterSunday(2026))
        val goodFriday = utcMillis(2026, Calendar.APRIL, 3, 14, 0)
        val statusGf = ForexMarketUtil.getStatus(goodFriday, utc, ClockPreferences.DefaultZones)
        assertTrue(statusGf.isClosedAllDay)
        assertEquals("آدینه نیک", statusGf.sessions[0].holidayNameFa)

        // Japan New Year Jan 2
        val jpNewYear = utcMillis(2026, Calendar.JANUARY, 2, 2, 0)
        val tyoZone = listOf(WorldZone("tyo", "Asia/Tokyo", "توکیو", "TYO", 0xFFEC4899, true))
        val statusJp = ForexMarketUtil.getStatus(jpNewYear, utc, tyoZone)
        assertTrue(statusJp.isClosedAllDay)
        assertEquals("تعطیلات سال نو ژاپن", statusJp.sessions.single().holidayNameFa)

        // Nowruz (1 Farvardin 1405 = 2026-03-21, Saturday)
        val nowruz = utcMillis(2026, Calendar.MARCH, 21, 7, 0)
        val thrZone = listOf(WorldZone("thr", "Asia/Tehran", "تهران", "THR", 0xFF10B981, true))
        val statusThr = ForexMarketUtil.getStatus(nowruz, TimeZone.getTimeZone("Asia/Tehran"), thrZone)
        assertTrue(statusThr.isClosedAllDay)
        assertTrue(statusThr.sessions.single().holidayNameFa != null)
    }

    @Test
    fun `London and New York overlap window and countdown are calculated accurately`() {
        // Monday 2026-12-28 15:00 UTC -> London 15:00 (08:00-16:30), NY 10:00 (09:30-16:00)
        // Overlap = 14:30-16:30 UTC -> 14:30-16:30 LDN, 09:30-11:30 NYC
        val monOverlap = utcMillis(2026, Calendar.DECEMBER, 28, 15, 0)
        val utc = TimeZone.getTimeZone("UTC")
        val status = ForexMarketUtil.getStatus(monOverlap, utc, ClockPreferences.DefaultZones)
        val overlap = status.overlap
        assertTrue(overlap != null)
        assertTrue(overlap!!.isLiveNow)
        assertEquals(14.5f, overlap.londonStartHour, 0.01f)
        assertEquals(16.5f, overlap.londonEndHour, 0.01f)
        assertEquals(9.5f, overlap.nyStartHour, 0.01f)
        assertEquals(11.5f, overlap.nyEndHour, 0.01f)

        val ldnCountdown = status.sessions[0].formatCountdown(monOverlap, false)
        assertTrue("Expected countdown to close, got: $ldnCountdown", ldnCountdown.contains("1 ساعت و 30 دقیقه تا بسته شدن"))
    }

    @Test
    fun `Dial renders cleanly with 5 concurrent enabled market halos`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val mon = utcMillis(2026, Calendar.DECEMBER, 28, 14, 0)
        val fiveZones = listOf(
            WorldZone("thr", "Asia/Tehran", "تهران", "THR", 0xFF10B981, true),
            WorldZone("ldn", "Europe/London", "لندن", "LDN", 0xFF0EA5E9, true),
            WorldZone("nyc", "America/New_York", "نیویورک", "NYC", 0xFFF59E0B, true),
            WorldZone("par", "Europe/Paris", "پاریس", "PAR", 0xFF8B5CF6, true),
            WorldZone("tyo", "Asia/Tokyo", "توکیو", "TYO", 0xFFEC4899, true)
        )
        val prefs = ClockPreferences(
            is12HourMode = false,
            showSunArc = true,
            showForexHalos = true,
            zones = fiveZones
        )
        val bitmap = ClockDialRenderer.renderWidgetBitmap(context, 480, 480, mon, prefs, "07:30")
        assertTrue("Dial bitmap must be < 1MB, was ${bitmap.byteCount}", bitmap.byteCount < 1_000_000)
    }
}
