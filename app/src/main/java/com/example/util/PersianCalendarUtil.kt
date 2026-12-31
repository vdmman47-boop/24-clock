package com.example.util

import java.util.Calendar
import java.util.TimeZone

data class PersianDate(
    val year: Int,
    val month: Int,
    val day: Int,
    val dayOfWeekIndex: Int // Calendar.SUNDAY .. Calendar.SATURDAY
) {
    val monthName: String
        get() = PersianCalendarUtil.MONTH_NAMES.getOrElse(month - 1) { "" }

    val weekdayName: String
        get() = PersianCalendarUtil.weekdayName(dayOfWeekIndex)

    fun formatLong(usePersianDigits: Boolean): String {
        val raw = "$weekdayName، $day $monthName $year"
        return PersianCalendarUtil.localizeDigits(raw, usePersianDigits)
    }

    fun formatShort(usePersianDigits: Boolean): String {
        val raw = "$weekdayName $day $monthName"
        return PersianCalendarUtil.localizeDigits(raw, usePersianDigits)
    }

    fun formatNumeric(usePersianDigits: Boolean): String {
        val raw = "$year/${month.toString().padStart(2, '0')}/${day.toString().padStart(2, '0')}"
        return PersianCalendarUtil.localizeDigits(raw, usePersianDigits)
    }
}

object PersianCalendarUtil {
    val MONTH_NAMES = listOf(
        "فروردین",
        "اردیبهشت",
        "خرداد",
        "تیر",
        "مرداد",
        "شهریور",
        "مهر",
        "آبان",
        "آذر",
        "دی",
        "بهمن",
        "اسفند"
    )

    private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun weekdayName(calendarDayOfWeek: Int): String = when (calendarDayOfWeek) {
        Calendar.SATURDAY -> "شنبه"
        Calendar.SUNDAY -> "یکشنبه"
        Calendar.MONDAY -> "دوشنبه"
        Calendar.TUESDAY -> "سه‌شنبه"
        Calendar.WEDNESDAY -> "چهارشنبه"
        Calendar.THURSDAY -> "پنجشنبه"
        Calendar.FRIDAY -> "جمعه"
        else -> ""
    }

    fun localizeDigits(input: String, usePersianDigits: Boolean): String {
        if (!usePersianDigits) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(PERSIAN_DIGITS[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatTime(
        epochMillis: Long,
        timeZone: TimeZone,
        includeSeconds: Boolean,
        usePersianDigits: Boolean
    ): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val h = cal.get(Calendar.HOUR_OF_DAY).toString().padStart(2, '0')
        val m = cal.get(Calendar.MINUTE).toString().padStart(2, '0')
        val s = cal.get(Calendar.SECOND).toString().padStart(2, '0')
        val raw = if (includeSeconds) "$h:$m:$s" else "$h:$m"
        return localizeDigits(raw, usePersianDigits)
    }

    fun formatUtcOffset(epochMillis: Long, timeZone: TimeZone, usePersianDigits: Boolean): String {
        val offsetMinutes = timeZone.getOffset(epochMillis) / 60_000
        if (offsetMinutes == 0) return "UTC"
        val sign = if (offsetMinutes >= 0) "+" else "-"
        val abs = kotlin.math.abs(offsetMinutes)
        val hours = abs / 60
        val mins = abs % 60
        val raw = if (mins == 0) {
            "UTC$sign$hours"
        } else {
            "UTC$sign$hours:${mins.toString().padStart(2, '0')}"
        }
        return localizeDigits(raw, usePersianDigits)
    }

    fun formatRelativeOffsetFromLocal(
        epochMillis: Long,
        zone: TimeZone,
        localZone: TimeZone = TimeZone.getDefault(),
        usePersianDigits: Boolean
    ): String {
        val diffMin = (zone.getOffset(epochMillis) - localZone.getOffset(epochMillis)) / 60_000
        if (diffMin == 0) return "هم‌زمان"
        val abs = kotlin.math.abs(diffMin)
        val h = abs / 60
        val m = abs % 60
        val duration = when {
            m == 0 -> "$h ساعت"
            h == 0 -> "$m دقیقه"
            else -> "$h:${m.toString().padStart(2, '0')} ساعت"
        }
        val suffix = if (diffMin > 0) "جلوتر" else "عقب‌تر"
        return localizeDigits("$duration $suffix", usePersianDigits)
    }

    fun toPersianDate(epochMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): PersianDate {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val gy = cal.get(Calendar.YEAR)
        val gm = cal.get(Calendar.MONTH) + 1
        val gd = cal.get(Calendar.DAY_OF_MONTH)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val (jy, jm, jd) = gregorianToJalali(gy, gm, gd)
        return PersianDate(year = jy, month = jm, day = jd, dayOfWeekIndex = dow)
    }

    /**
     * Exact Gregorian to Solar Hijri (Jalali) conversion algorithm (Kazimierz M. Borkowski / FarsiWeb standard).
     */
    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return Triple(jy, jm, jd)
    }

    /**
     * Exact Solar Hijri (Jalali) to Gregorian conversion algorithm (FarsiWeb / Borkowski standard).
     */
    fun jalaliToGregorian(jyInput: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val jy = jyInput + 1595
        var days = -355668 + (365 * jy) + ((jy / 33) * 8) + (((jy % 33) + 3) / 4) + jd +
            if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val isGregorianLeap = (gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)
        val salA = intArrayOf(0, 31, if (isGregorianLeap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 0
        while (gm < 13 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }

    fun isJalaliLeapYear(jy: Int): Boolean {
        val (gy, gm, gd) = jalaliToGregorian(jy, 12, 30)
        val (rjY, rjM, rjD) = gregorianToJalali(gy, gm, gd)
        return rjY == jy && rjM == 12 && rjD == 30
    }

    fun daysInJalaliMonth(jy: Int, jm: Int): Int = when (jm) {
        in 1..6 -> 31
        in 7..11 -> 30
        12 -> if (isJalaliLeapYear(jy)) 30 else 29
        else -> 30
    }

    /**
     * Returns Java Calendar.DAY_OF_WEEK (SUNDAY=1 .. SATURDAY=7) for any Jalali date.
     */
    fun dayOfWeekForJalali(jy: Int, jm: Int, jd: Int): Int {
        val (gy, gm, gd) = jalaliToGregorian(jy, jm, jd)
        val cal = Calendar.getInstance().apply {
            clear()
            set(gy, gm - 1, gd, 12, 0, 0)
        }
        return cal.get(Calendar.DAY_OF_WEEK)
    }

    /**
     * Returns index 0..6 in Persian week order (0 = Saturday / شنبه, 6 = Friday / جمعه).
     */
    fun persianWeekIndex(calendarDayOfWeek: Int): Int = when (calendarDayOfWeek) {
        Calendar.SATURDAY -> 0
        Calendar.SUNDAY -> 1
        Calendar.MONDAY -> 2
        Calendar.TUESDAY -> 3
        Calendar.WEDNESDAY -> 4
        Calendar.THURSDAY -> 5
        Calendar.FRIDAY -> 6
        else -> 0
    }

    fun gregorianMonthName(gm: Int): String = when (gm) {
        1 -> "January"
        2 -> "February"
        3 -> "March"
        4 -> "April"
        5 -> "May"
        6 -> "June"
        7 -> "July"
        8 -> "August"
        9 -> "September"
        10 -> "October"
        11 -> "November"
        12 -> "December"
        else -> ""
    }

    fun formatGregorianForJalali(jy: Int, jm: Int, jd: Int, usePersianDigits: Boolean): String {
        val (gy, gm, gd) = jalaliToGregorian(jy, jm, jd)
        return localizeDigits("$gd ${gregorianMonthName(gm)} $gy", usePersianDigits)
    }

    fun seasonForMonth(jm: Int): PersianSeason = when (jm) {
        in 1..3 -> PersianSeason.SPRING
        in 4..6 -> PersianSeason.SUMMER
        in 7..9 -> PersianSeason.AUTUMN
        else -> PersianSeason.WINTER
    }

    /**
     * Official fixed Iranian Solar Hijri (Shamsi) public holidays.
     */
    fun solarHolidayName(jm: Int, jd: Int): String? = when (jm to jd) {
        1 to 1 -> "جشن نوروز"
        1 to 2 -> "عید نوروز"
        1 to 3 -> "عید نوروز"
        1 to 4 -> "عید نوروز"
        1 to 12 -> "روز جمهوری اسلامی"
        1 to 13 -> "روز طبیعت (سیزده‌بدر)"
        3 to 14 -> "رحلت امام خمینی"
        3 to 15 -> "قیام 15 خرداد"
        11 to 22 -> "پیروزی انقلاب اسلامی"
        12 to 29 -> "روز ملی شدن صنعت نفت"
        else -> null
    }

    fun isHoliday(jm: Int, jd: Int, calendarDayOfWeek: Int): Boolean {
        return calendarDayOfWeek == Calendar.FRIDAY || solarHolidayName(jm, jd) != null
    }
}

enum class PersianSeason(val titleFa: String, val months: List<Int>) {
    SPRING("بهار", listOf(1, 2, 3)),
    SUMMER("تابستان", listOf(4, 5, 6)),
    AUTUMN("پاییز", listOf(7, 8, 9)),
    WINTER("زمستان", listOf(10, 11, 12))
}

