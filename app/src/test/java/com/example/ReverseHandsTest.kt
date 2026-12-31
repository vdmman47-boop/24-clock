package com.example

import com.example.ui.clock.ClockDialRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ReverseHandsTest {

    @Test
    fun reverse24hHandsMoveCounterClockwiseAndKeep24AtBottom() {
        val tz = TimeZone.getTimeZone("UTC")
        fun millisAt(hour: Int, minute: Int = 0): Long = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JANUARY, 1, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // 00:00 / 24:00 stays anchored at bottom (+90 deg) in both modes
        assertEquals(90f, ClockDialRenderer.handAngleDegrees(millisAt(0), tz, false, false), 0.01f)
        assertEquals(90f, ClockDialRenderer.handAngleDegrees(millisAt(0), tz, false, true), 0.01f)

        // 06:00 moves left (180 deg) normally, right (0 deg) in reverse
        assertEquals(180f, ClockDialRenderer.handAngleDegrees(millisAt(6), tz, false, false), 0.01f)
        assertEquals(0f, ClockDialRenderer.handAngleDegrees(millisAt(6), tz, false, true), 0.01f)

        // 18:00 moves right (360 deg) normally, left (-180 deg) in reverse
        assertEquals(360f, ClockDialRenderer.handAngleDegrees(millisAt(18), tz, false, false), 0.01f)
        assertEquals(-180f, ClockDialRenderer.handAngleDegrees(millisAt(18), tz, false, true), 0.01f)

        // Progression from 03:00 -> 04:00: CW increases angle, CCW decreases angle
        val norm3 = ClockDialRenderer.handAngleDegrees(millisAt(3), tz, false, false)
        val norm4 = ClockDialRenderer.handAngleDegrees(millisAt(4), tz, false, false)
        val rev3 = ClockDialRenderer.handAngleDegrees(millisAt(3), tz, false, true)
        val rev4 = ClockDialRenderer.handAngleDegrees(millisAt(4), tz, false, true)
        assertTrue(norm4 - norm3 == 15f)
        assertTrue(rev4 - rev3 == -15f)
    }

    @Test
    fun reverse12hHandsMoveCounterClockwiseAndKeep12AtTop() {
        val tz = TimeZone.getTimeZone("UTC")
        fun millisAt(hour: Int): Long = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JANUARY, 1, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // 12:00 stays anchored at top (-90 deg)
        assertEquals(-90f, ClockDialRenderer.handAngleDegrees(millisAt(12), tz, true, false), 0.01f)
        assertEquals(-90f, ClockDialRenderer.handAngleDegrees(millisAt(12), tz, true, true), 0.01f)

        // 03:00: normal right (0 deg), reverse left (-180 deg)
        assertEquals(0f, ClockDialRenderer.handAngleDegrees(millisAt(3), tz, true, false), 0.01f)
        assertEquals(-180f, ClockDialRenderer.handAngleDegrees(millisAt(3), tz, true, true), 0.01f)

        // Progression 03:00 -> 04:00
        assertEquals(30f, ClockDialRenderer.handAngleDegrees(millisAt(4), tz, true, false) - ClockDialRenderer.handAngleDegrees(millisAt(3), tz, true, false), 0.01f)
        assertEquals(-30f, ClockDialRenderer.handAngleDegrees(millisAt(4), tz, true, true) - ClockDialRenderer.handAngleDegrees(millisAt(3), tz, true, true), 0.01f)
    }
}
