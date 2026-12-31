package com.example

import com.example.alarm.HourlyChimeScheduler
import com.example.util.SolarTimesUtil
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class SolarAndChimeTest {

    @Test
    fun tehranSummerDayIsLongerThanWinterDay() {
        val tz = TimeZone.getTimeZone("Asia/Tehran")
        val summerCal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JUNE, 21, 12, 0, 0)
        }
        val winterCal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 21, 12, 0, 0)
        }
        val summer = SolarTimesUtil.computeForDate(summerCal.timeInMillis, tz)
        val winter = SolarTimesUtil.computeForDate(winterCal.timeInMillis, tz)

        val summerLen = summer.sunsetHour - summer.sunriseHour
        val winterLen = winter.sunsetHour - winter.sunriseHour

        assertTrue("Tehran summer daylight (~14.5h) was $summerLen", summerLen in 13.5f..15.5f)
        assertTrue("Tehran winter daylight (~9.8h) was $winterLen", winterLen in 9.0f..11.0f)
        assertTrue("Summer day must be longer than winter day", summerLen > winterLen + 3f)
    }

    @Test
    fun quietHoursOvernightAndDaytimeWindowsWork() {
        // Overnight: 23:00 -> 07:00
        assertTrue(HourlyChimeScheduler.isWithinQuietHours(23, 23, 7))
        assertTrue(HourlyChimeScheduler.isWithinQuietHours(0, 23, 7))
        assertTrue(HourlyChimeScheduler.isWithinQuietHours(6, 23, 7))
        assertFalse(HourlyChimeScheduler.isWithinQuietHours(7, 23, 7))
        assertFalse(HourlyChimeScheduler.isWithinQuietHours(15, 23, 7))
        assertFalse(HourlyChimeScheduler.isWithinQuietHours(22, 23, 7))

        // Daytime: 13:00 -> 16:00
        assertTrue(HourlyChimeScheduler.isWithinQuietHours(13, 13, 16))
        assertTrue(HourlyChimeScheduler.isWithinQuietHours(15, 13, 16))
        assertFalse(HourlyChimeScheduler.isWithinQuietHours(16, 13, 16))
        assertFalse(HourlyChimeScheduler.isWithinQuietHours(12, 13, 16))

        // Equal start/end means disabled
        assertFalse(HourlyChimeScheduler.isWithinQuietHours(12, 8, 8))
    }
}
