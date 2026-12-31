package com.example

import com.example.util.PersianCalendarUtil
import com.example.util.PersianSeason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianCalendarUtilTest {
    @Test
    fun gregorianToJalali_matchesKnownDates() {
        assertEquals(Triple(1403, 1, 1), PersianCalendarUtil.gregorianToJalali(2024, 3, 20))
        assertEquals(Triple(1404, 1, 1), PersianCalendarUtil.gregorianToJalali(2025, 3, 21))
        assertEquals(Triple(1405, 1, 1), PersianCalendarUtil.gregorianToJalali(2026, 3, 21))
        assertEquals(Triple(1405, 10, 3), PersianCalendarUtil.gregorianToJalali(2026, 12, 24))
    }

    @Test
    fun jalaliToGregorian_roundTripsAccurately() {
        assertEquals(Triple(2024, 3, 20), PersianCalendarUtil.jalaliToGregorian(1403, 1, 1))
        assertEquals(Triple(2025, 3, 21), PersianCalendarUtil.jalaliToGregorian(1404, 1, 1))
        assertEquals(Triple(2026, 3, 21), PersianCalendarUtil.jalaliToGregorian(1405, 1, 1))
        assertEquals(Triple(2026, 12, 24), PersianCalendarUtil.jalaliToGregorian(1405, 10, 3))
    }

    @Test
    fun leapYear_andMonthLengths_areAccurate() {
        assertTrue(PersianCalendarUtil.isJalaliLeapYear(1403))
        assertEquals(30, PersianCalendarUtil.daysInJalaliMonth(1403, 12))
        assertFalse(PersianCalendarUtil.isJalaliLeapYear(1405))
        assertEquals(29, PersianCalendarUtil.daysInJalaliMonth(1405, 12))
        assertEquals(31, PersianCalendarUtil.daysInJalaliMonth(1405, 1))
        assertEquals(30, PersianCalendarUtil.daysInJalaliMonth(1405, 7))
    }

    @Test
    fun seasonsAndHolidays_matchExpected() {
        assertEquals(PersianSeason.SPRING, PersianCalendarUtil.seasonForMonth(1))
        assertEquals(PersianSeason.SUMMER, PersianCalendarUtil.seasonForMonth(5))
        assertEquals(PersianSeason.AUTUMN, PersianCalendarUtil.seasonForMonth(8))
        assertEquals(PersianSeason.WINTER, PersianCalendarUtil.seasonForMonth(10))
        assertNotNull(PersianCalendarUtil.solarHolidayName(1, 1))
        assertNotNull(PersianCalendarUtil.solarHolidayName(1, 13))
        assertNotNull(PersianCalendarUtil.solarHolidayName(11, 22))
    }

    @Test
    fun localizeDigits_convertsToPersian() {
        assertEquals("۱۴۰۵/۱۰/۰۳", PersianCalendarUtil.localizeDigits("1405/10/03", true))
        assertEquals("1405/10/03", PersianCalendarUtil.localizeDigits("1405/10/03", false))
    }
}
