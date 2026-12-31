package com.example.util

import com.example.model.WorldZone
import java.util.Calendar
import java.util.TimeZone

object ForexMarketUtil {

    enum class SessionState {
        /** Market is actively trading right now. */
        OPEN_NOW,
        /** Market trades today and will open later in the day. */
        UPCOMING_TODAY,
        /** Market traded earlier today and has already closed for the day. */
        ENDED_TODAY,
        /** Market is completely closed all day today (weekend or official holiday). */
        CLOSED_TODAY
    }

    data class MarketSchedule(
        val marketNameFa: String,
        val exchangeTimeZoneId: String,
        val openHour: Int,
        val openMinute: Int,
        val closeHour: Int,
        val closeMinute: Int,
        val tradingDays: Set<Int>,
        val holidayRegion: HolidayRegion
    )

    enum class HolidayRegion {
        IRAN,
        UK,
        US,
        CANADA,
        EUROPE,
        JAPAN,
        CHINA_HK,
        KOREA,
        AUSTRALIA_NZ,
        LATAM,
        MIDDLE_EAST,
        SOUTH_ASIA,
        SOUTHEAST_ASIA,
        SOUTH_AFRICA,
        RUSSIA,
        TURKEY
    }

    data class MarketEvent(
        val zoneId: String,
        val cityNameFa: String,
        val marketNameFa: String,
        val colorArgb: Long,
        val eventMillis: Long,
        val isOpen: Boolean
    ) {
        fun formatCountdownHms(nowMillis: Long, usePersianDigits: Boolean): String {
            val totalSec = ((eventMillis - nowMillis) / 1000L).coerceAtLeast(0L)
            val days = totalSec / 86_400L
            val remSec = totalSec % 86_400L
            val h = remSec / 3_600L
            val m = (remSec % 3_600L) / 60L
            val s = remSec % 60L
            val timer = if (days > 0L) {
                "${days}ر ${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
            } else {
                "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
            }
            return PersianCalendarUtil.localizeDigits(timer, usePersianDigits)
        }

        fun formatCountdownHm(nowMillis: Long, usePersianDigits: Boolean): String {
            val totalMin = ((eventMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
            val days = totalMin / (24L * 60L)
            val remMin = totalMin % (24L * 60L)
            val h = remMin / 60L
            val m = remMin % 60L
            val action = if (isOpen) "تا بازگشایی" else "تا بسته شدن"
            val raw = when {
                days > 0L -> "$days روز و $h ساعت $action"
                h > 0L -> "$h:${m.toString().padStart(2, '0')} $action"
                m > 0L -> "$m دقیقه $action"
                else -> "کمتر از ۱ دقیقه $action"
            }
            return PersianCalendarUtil.localizeDigits(raw, usePersianDigits)
        }
    }

    data class OverlapWindow(
        val londonStartHour: Float,
        val londonEndHour: Float,
        val nyStartHour: Float,
        val nyEndHour: Float,
        val startUtcMillis: Long,
        val endUtcMillis: Long,
        val isLiveNow: Boolean
    ) {
        fun formatLondonRange(usePersianDigits: Boolean): String =
            formatRangeFromMillis(startUtcMillis, endUtcMillis, TimeZone.getTimeZone("Europe/London"), usePersianDigits)

        fun formatNyRange(usePersianDigits: Boolean): String =
            formatRangeFromMillis(startUtcMillis, endUtcMillis, TimeZone.getTimeZone("America/New_York"), usePersianDigits)

        fun formatLocalRange(localTz: TimeZone, usePersianDigits: Boolean): String =
            formatRangeFromMillis(startUtcMillis, endUtcMillis, localTz, usePersianDigits)
    }

    data class ZoneMarketSession(
        val zoneId: String,
        val cityNameFa: String,
        val cityTimeZoneId: String,
        val marketNameFa: String,
        val colorArgb: Long,
        val state: SessionState,
        val holidayNameFa: String? = null,
        val startHourLocal: Float,
        val endHourLocal: Float,
        val openHourLocalInt: Int,
        val openMinuteLocalInt: Int,
        val closeHourLocalInt: Int,
        val closeMinuteLocalInt: Int,
        val openInstantMillis: Long,
        val closeInstantMillis: Long,
        val nextEventMillis: Long,
        val nextEventIsOpen: Boolean
    ) {
        val drawsHaloToday: Boolean
            get() = state != SessionState.CLOSED_TODAY

        fun formatLocalRange(usePersianDigits: Boolean): String {
            val start = "${openHourLocalInt.toString().padStart(2, '0')}:${openMinuteLocalInt.toString().padStart(2, '0')}"
            val end = "${closeHourLocalInt.toString().padStart(2, '0')}:${closeMinuteLocalInt.toString().padStart(2, '0')}"
            return PersianCalendarUtil.localizeDigits("$start–$end", usePersianDigits)
        }

        fun formatDeviceLocalRange(localTz: TimeZone, usePersianDigits: Boolean): String =
            formatRangeFromMillis(openInstantMillis, closeInstantMillis, localTz, usePersianDigits)

        fun formatCountdown(nowMillis: Long, usePersianDigits: Boolean): String {
            val diffMin = ((nextEventMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
            val action = if (nextEventIsOpen) "تا بازگشایی" else "تا بسته شدن"
            val text = when {
                diffMin <= 0L -> "کمتر از ۱ دقیقه $action"
                diffMin < 60L -> "$diffMin دقیقه $action"
                diffMin < 24 * 60L -> {
                    val h = diffMin / 60L
                    val m = diffMin % 60L
                    if (m == 0L) "$h ساعت $action" else "$h ساعت و $m دقیقه $action"
                }
                else -> {
                    val d = diffMin / (24 * 60L)
                    val h = (diffMin % (24 * 60L)) / 60L
                    if (h == 0L) "$d روز $action" else "$d روز و $h ساعت $action"
                }
            }
            return PersianCalendarUtil.localizeDigits(text, usePersianDigits)
        }
    }

    data class MarketStatus(
        val isLondonOpen: Boolean,
        val isNewYorkOpen: Boolean,
        val noZonesSelected: Boolean,
        val isClosedAllDay: Boolean,
        val hasAnySessionToday: Boolean,
        val sessions: List<ZoneMarketSession>,
        val overlap: OverlapWindow?,
        val summaryText: String,
        val londonStartHourLocal: Float,
        val londonEndHourLocal: Float,
        val nyStartHourLocal: Float,
        val nyEndHourLocal: Float
    )

    private val MON_TO_FRI = setOf(
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.FRIDAY
    )

    private val SUN_TO_THU = setOf(
        Calendar.SUNDAY,
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY
    )

    private val SAT_TO_WED = setOf(
        Calendar.SATURDAY,
        Calendar.SUNDAY,
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY
    )

    private val ExchangeSchedules: Map<String, MarketSchedule> = mapOf(
        // Middle East
        "Asia/Tehran" to MarketSchedule("بورس تهران", "Asia/Tehran", 9, 0, 12, 30, SAT_TO_WED, HolidayRegion.IRAN),
        "Asia/Dubai" to MarketSchedule("بورس دبی", "Asia/Dubai", 10, 0, 15, 0, MON_TO_FRI, HolidayRegion.MIDDLE_EAST),
        "Asia/Qatar" to MarketSchedule("بورس قطر", "Asia/Qatar", 9, 30, 13, 15, SUN_TO_THU, HolidayRegion.MIDDLE_EAST),
        "Africa/Cairo" to MarketSchedule("بورس مصر", "Africa/Cairo", 10, 0, 14, 30, SUN_TO_THU, HolidayRegion.MIDDLE_EAST),
        "Europe/Istanbul" to MarketSchedule("بورس استانبول", "Europe/Istanbul", 10, 0, 18, 0, MON_TO_FRI, HolidayRegion.TURKEY),

        // Europe
        "Europe/London" to MarketSchedule("بورس لندن", "Europe/London", 8, 0, 16, 30, MON_TO_FRI, HolidayRegion.UK),
        "Europe/Paris" to MarketSchedule("یورونکست پاریس", "Europe/Paris", 9, 0, 17, 30, MON_TO_FRI, HolidayRegion.EUROPE),
        "Europe/Berlin" to MarketSchedule("بورس فرانکفورت", "Europe/Berlin", 9, 0, 17, 30, MON_TO_FRI, HolidayRegion.EUROPE),
        "Europe/Amsterdam" to MarketSchedule("یورونکست آمستردام", "Europe/Amsterdam", 9, 0, 17, 30, MON_TO_FRI, HolidayRegion.EUROPE),
        "Europe/Brussels" to MarketSchedule("یورونکست بروکسل", "Europe/Brussels", 9, 0, 17, 30, MON_TO_FRI, HolidayRegion.EUROPE),
        "Europe/Madrid" to MarketSchedule("بورس مادرید", "Europe/Madrid", 9, 0, 17, 30, MON_TO_FRI, HolidayRegion.EUROPE),
        "Europe/Rome" to MarketSchedule("بورس میلان", "Europe/Rome", 9, 0, 17, 30, MON_TO_FRI, HolidayRegion.EUROPE),
        "Europe/Zurich" to MarketSchedule("بورس سوئیس", "Europe/Zurich", 9, 0, 17, 30, MON_TO_FRI, HolidayRegion.EUROPE),
        "Europe/Vienna" to MarketSchedule("بورس وین", "Europe/Vienna", 9, 0, 17, 30, MON_TO_FRI, HolidayRegion.EUROPE),
        "Europe/Stockholm" to MarketSchedule("نزدک استکهلم", "Europe/Stockholm", 9, 0, 17, 30, MON_TO_FRI, HolidayRegion.EUROPE),
        "Europe/Oslo" to MarketSchedule("بورس اسلو", "Europe/Oslo", 9, 0, 16, 20, MON_TO_FRI, HolidayRegion.EUROPE),
        "Europe/Athens" to MarketSchedule("بورس آتن", "Europe/Athens", 10, 30, 17, 20, MON_TO_FRI, HolidayRegion.EUROPE),
        "Europe/Moscow" to MarketSchedule("بورس مسکو", "Europe/Moscow", 10, 0, 18, 50, MON_TO_FRI, HolidayRegion.RUSSIA),

        // Americas
        "America/New_York" to MarketSchedule("بورس نیویورک", "America/New_York", 9, 30, 16, 0, MON_TO_FRI, HolidayRegion.US),
        "America/Chicago" to MarketSchedule("بورس شیکاگو", "America/Chicago", 8, 30, 15, 0, MON_TO_FRI, HolidayRegion.US),
        "America/Los_Angeles" to MarketSchedule("بورس آمریکا (لس‌آنجلس)", "America/New_York", 9, 30, 16, 0, MON_TO_FRI, HolidayRegion.US),
        "America/Toronto" to MarketSchedule("بورس تورنتو", "America/Toronto", 9, 30, 16, 0, MON_TO_FRI, HolidayRegion.CANADA),
        "America/Vancouver" to MarketSchedule("بورس تورنتو (ونکوور)", "America/Toronto", 9, 30, 16, 0, MON_TO_FRI, HolidayRegion.CANADA),
        "America/Sao_Paulo" to MarketSchedule("بورس برزیل", "America/Sao_Paulo", 10, 0, 17, 0, MON_TO_FRI, HolidayRegion.LATAM),
        "America/Mexico_City" to MarketSchedule("بورس مکزیک", "America/Mexico_City", 8, 30, 15, 0, MON_TO_FRI, HolidayRegion.LATAM),
        "America/Buenos_Aires" to MarketSchedule("بورس بوئنوس‌آیرس", "America/Buenos_Aires", 11, 0, 17, 0, MON_TO_FRI, HolidayRegion.LATAM),

        // Asia-Pacific & Africa
        "Asia/Karachi" to MarketSchedule("بورس پاکستان", "Asia/Karachi", 9, 30, 15, 30, MON_TO_FRI, HolidayRegion.SOUTH_ASIA),
        "Asia/Kolkata" to MarketSchedule("بورس هند", "Asia/Kolkata", 9, 15, 15, 30, MON_TO_FRI, HolidayRegion.SOUTH_ASIA),
        "Asia/Bangkok" to MarketSchedule("بورس تایلند", "Asia/Bangkok", 10, 0, 16, 30, MON_TO_FRI, HolidayRegion.SOUTHEAST_ASIA),
        "Asia/Singapore" to MarketSchedule("بورس سنگاپور", "Asia/Singapore", 9, 0, 17, 0, MON_TO_FRI, HolidayRegion.SOUTHEAST_ASIA),
        "Asia/Kuala_Lumpur" to MarketSchedule("بورس مالزی", "Asia/Kuala_Lumpur", 9, 0, 17, 0, MON_TO_FRI, HolidayRegion.SOUTHEAST_ASIA),
        "Asia/Shanghai" to MarketSchedule("بورس شانگهای", "Asia/Shanghai", 9, 30, 15, 0, MON_TO_FRI, HolidayRegion.CHINA_HK),
        "Asia/Hong_Kong" to MarketSchedule("بورس هنگ‌کنگ", "Asia/Hong_Kong", 9, 30, 16, 0, MON_TO_FRI, HolidayRegion.CHINA_HK),
        "Asia/Seoul" to MarketSchedule("بورس کره جنوبی", "Asia/Seoul", 9, 0, 15, 30, MON_TO_FRI, HolidayRegion.KOREA),
        "Asia/Tokyo" to MarketSchedule("بورس توکیو", "Asia/Tokyo", 9, 0, 15, 30, MON_TO_FRI, HolidayRegion.JAPAN),
        "Australia/Sydney" to MarketSchedule("بورس استرالیا", "Australia/Sydney", 10, 0, 16, 0, MON_TO_FRI, HolidayRegion.AUSTRALIA_NZ),
        "Australia/Melbourne" to MarketSchedule("بورس استرالیا", "Australia/Sydney", 10, 0, 16, 0, MON_TO_FRI, HolidayRegion.AUSTRALIA_NZ),
        "Pacific/Auckland" to MarketSchedule("بورس نیوزیلند", "Pacific/Auckland", 10, 0, 16, 45, MON_TO_FRI, HolidayRegion.AUSTRALIA_NZ),
        "Africa/Johannesburg" to MarketSchedule("بورس ژوهانسبورگ", "Africa/Johannesburg", 9, 0, 17, 0, MON_TO_FRI, HolidayRegion.SOUTH_AFRICA)
    )

    fun scheduleForTimeZone(timeZoneId: String): MarketSchedule? = ExchangeSchedules[timeZoneId]

    private fun formatRangeFromMillis(
        startMillis: Long,
        endMillis: Long,
        tz: TimeZone,
        usePersianDigits: Boolean
    ): String {
        val sc = Calendar.getInstance(tz).apply { timeInMillis = startMillis }
        val ec = Calendar.getInstance(tz).apply { timeInMillis = endMillis }
        val start = "${sc.get(Calendar.HOUR_OF_DAY).toString().padStart(2, '0')}:${sc.get(Calendar.MINUTE).toString().padStart(2, '0')}"
        val end = "${ec.get(Calendar.HOUR_OF_DAY).toString().padStart(2, '0')}:${ec.get(Calendar.MINUTE).toString().padStart(2, '0')}"
        return PersianCalendarUtil.localizeDigits("$start–$end", usePersianDigits)
    }

    /**
     * Anonymous Gregorian algorithm returning Pair(month1to12, day1to31) for Easter Sunday.
     */
    internal fun easterSunday(year: Int): Pair<Int, Int> {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return month to day
    }

    private fun shiftDate(year: Int, month1to12: Int, day: Int, offsetDays: Int): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(year, month1to12 - 1, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, offsetDays)
        }
        return Triple(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    private fun isNthWeekdayOfMonth(year: Int, month1to12: Int, day: Int, targetDow: Int, n: Int): Boolean {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(year, month1to12 - 1, day, 12, 0, 0)
        }
        return cal.get(Calendar.DAY_OF_WEEK) == targetDow && ((day - 1) / 7) + 1 == n
    }

    private fun isLastWeekdayOfMonth(year: Int, month1to12: Int, day: Int, targetDow: Int): Boolean {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(year, month1to12 - 1, day, 12, 0, 0)
        }
        if (cal.get(Calendar.DAY_OF_WEEK) != targetDow) return false
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return day + 7 > maxDay
    }

    /**
     * Returns the Persian holiday name if the exchange's local date at [exchangeCal] is a major annual holiday.
     */
    fun officialHolidayNameFa(schedule: MarketSchedule, exchangeCal: Calendar): String? {
        val year = exchangeCal.get(Calendar.YEAR)
        val month = exchangeCal.get(Calendar.MONTH) + 1
        val day = exchangeCal.get(Calendar.DAY_OF_MONTH)

        if (schedule.holidayRegion == HolidayRegion.IRAN) {
            val pd = PersianCalendarUtil.toPersianDate(exchangeCal.timeInMillis)
            return PersianCalendarUtil.solarHolidayName(pd.month, pd.day)
        }

        val (easterM, easterD) = easterSunday(year)
        val goodFriday = shiftDate(year, easterM, easterD, -2)
        val easterMonday = shiftDate(year, easterM, easterD, +1)
        val isGoodFriday = year == goodFriday.first && month == goodFriday.second && day == goodFriday.third
        val isEasterMonday = year == easterMonday.first && month == easterMonday.second && day == easterMonday.third

        return when (schedule.holidayRegion) {
            HolidayRegion.US -> when {
                month == 1 && day == 1 -> "سال نو میلادی"
                isNthWeekdayOfMonth(year, month, day, Calendar.MONDAY, 3) && month == 1 -> "روز مارتین لوتر کینگ"
                isNthWeekdayOfMonth(year, month, day, Calendar.MONDAY, 3) && month == 2 -> "روز رؤسای جمهور"
                isGoodFriday -> "آدینه نیک"
                isLastWeekdayOfMonth(year, month, day, Calendar.MONDAY) && month == 5 -> "روز یادبود آمریکا"
                month == 6 && day == 19 -> "روز جونتینت"
                month == 7 && day == 4 -> "روز استقلال آمریکا"
                isNthWeekdayOfMonth(year, month, day, Calendar.MONDAY, 1) && month == 9 -> "روز کارگر آمریکا"
                isNthWeekdayOfMonth(year, month, day, Calendar.THURSDAY, 4) && month == 11 -> "روز شکرگزاری"
                month == 12 && day == 25 -> "کریسمس"
                else -> null
            }

            HolidayRegion.UK -> when {
                month == 1 && day == 1 -> "سال نو میلادی"
                isGoodFriday -> "آدینه نیک"
                isEasterMonday -> "دوشنبه عید پاک"
                month == 12 && day == 25 -> "کریسمس"
                month == 12 && day == 26 -> "روز باکسینگ"
                else -> null
            }

            HolidayRegion.EUROPE -> when {
                month == 1 && day == 1 -> "سال نو میلادی"
                isGoodFriday -> "آدینه نیک"
                isEasterMonday -> "دوشنبه عید پاک"
                month == 5 && day == 1 -> "روز جهانی کارگر"
                month == 12 && day == 25 -> "کریسمس"
                month == 12 && day == 26 -> "روز باکسینگ"
                else -> null
            }

            HolidayRegion.CANADA -> when {
                month == 1 && day == 1 -> "سال نو میلادی"
                isGoodFriday -> "آدینه نیک"
                month == 7 && day == 1 -> "روز کانادا"
                month == 12 && day == 25 -> "کریسمس"
                month == 12 && day == 26 -> "روز باکسینگ"
                else -> null
            }

            HolidayRegion.JAPAN -> when {
                month == 1 && day in 1..3 -> "تعطیلات سال نو ژاپن"
                month == 2 && day == 23 -> "زادروز امپراتور ژاپن"
                month == 4 && day == 29 -> "روز شووا"
                month == 5 && day == 3 -> "روز قانون اساسی ژاپن"
                month == 5 && day == 4 -> "روز سرسبزی ژاپن"
                month == 5 && day == 5 -> "روز کودک ژاپن"
                month == 11 && day == 3 -> "روز فرهنگ ژاپن"
                month == 11 && day == 23 -> "روز شکرگزاری کار ژاپن"
                else -> null
            }

            HolidayRegion.AUSTRALIA_NZ -> when {
                month == 1 && day == 1 -> "سال نو میلادی"
                month == 1 && day == 26 && schedule.exchangeTimeZoneId.startsWith("Australia") -> "روز استرالیا"
                isGoodFriday -> "آدینه نیک"
                isEasterMonday -> "دوشنبه عید پاک"
                month == 12 && day == 25 -> "کریسمس"
                month == 12 && day == 26 -> "روز باکسینگ"
                else -> null
            }

            HolidayRegion.CHINA_HK -> when {
                month == 1 && day == 1 -> "سال نو میلادی"
                month == 5 && day == 1 -> "روز جهانی کارگر"
                month == 10 && day == 1 -> "روز ملی چین"
                month == 12 && day == 25 && schedule.exchangeTimeZoneId == "Asia/Hong_Kong" -> "کریسمس"
                else -> null
            }

            HolidayRegion.KOREA -> when {
                month == 1 && day == 1 -> "سال نو میلادی"
                month == 3 && day == 1 -> "روز استقلال کره"
                month == 5 && day == 5 -> "روز کودک کره"
                month == 8 && day == 15 -> "روز آزادی کره"
                month == 10 && day == 3 -> "روز تأسیس ملی کره"
                month == 12 && day == 25 -> "کریسمس"
                else -> null
            }

            HolidayRegion.SOUTH_AFRICA -> when {
                month == 1 && day == 1 -> "سال نو میلادی"
                isGoodFriday -> "آدینه نیک"
                isEasterMonday -> "روز خانواده"
                month == 12 && day == 25 -> "کریسمس"
                month == 12 && day == 26 -> "روز حسن‌نیت"
                else -> null
            }

            HolidayRegion.LATAM -> when {
                month == 1 && day == 1 -> "سال نو میلادی"
                isGoodFriday -> "آدینه نیک"
                month == 5 && day == 1 -> "روز جهانی کارگر"
                month == 12 && day == 25 -> "کریسمس"
                else -> null
            }

            HolidayRegion.RUSSIA -> when {
                month == 1 && day in 1..2 -> "تعطیلات سال نو"
                month == 1 && day == 7 -> "کریسمس ارتدوکس"
                month == 5 && day == 1 -> "روز کارگر"
                month == 5 && day == 9 -> "روز پیروزی"
                else -> null
            }

            HolidayRegion.TURKEY -> when {
                month == 1 && day == 1 -> "سال نو میلادی"
                month == 4 && day == 23 -> "روز حاکمیت ملی ترکیه"
                month == 5 && day == 1 -> "روز کارگر"
                month == 10 && day == 29 -> "روز جمهوری ترکیه"
                else -> null
            }

            HolidayRegion.SOUTH_ASIA,
            HolidayRegion.SOUTHEAST_ASIA,
            HolidayRegion.MIDDLE_EAST -> when {
                month == 1 && day == 1 -> "سال نو میلادی"
                month == 5 && day == 1 && schedule.holidayRegion != HolidayRegion.MIDDLE_EAST -> "روز کارگر"
                else -> null
            }

            HolidayRegion.IRAN -> null
        }
    }

    private fun findNextEvent(
        schedule: MarketSchedule,
        epochMillis: Long,
        currentState: SessionState,
        todayOpenInstant: Long,
        todayCloseInstant: Long
    ): Pair<Long, Boolean> {
        if (currentState == SessionState.OPEN_NOW) {
            return todayCloseInstant to false
        }
        if (currentState == SessionState.UPCOMING_TODAY) {
            return todayOpenInstant to true
        }
        val exchangeTz = TimeZone.getTimeZone(schedule.exchangeTimeZoneId)
        for (dayOffset in 1..14) {
            val probe = Calendar.getInstance(exchangeTz).apply {
                timeInMillis = epochMillis
                add(Calendar.DAY_OF_MONTH, dayOffset)
                set(Calendar.HOUR_OF_DAY, schedule.openHour)
                set(Calendar.MINUTE, schedule.openMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dow = probe.get(Calendar.DAY_OF_WEEK)
            if (dow in schedule.tradingDays && officialHolidayNameFa(schedule, probe) == null) {
                return probe.timeInMillis to true
            }
        }
        return todayOpenInstant + 24 * 60 * 60 * 1000L to true
    }

    fun computeSession(
        zoneId: String,
        cityNameFa: String,
        colorArgb: Long,
        schedule: MarketSchedule,
        epochMillis: Long,
        localTz: TimeZone = TimeZone.getDefault(),
        cityTimeZoneId: String = schedule.exchangeTimeZoneId
    ): ZoneMarketSession {
        val exchangeTz = TimeZone.getTimeZone(schedule.exchangeTimeZoneId)
        val exchangeCal = Calendar.getInstance(exchangeTz).apply { timeInMillis = epochMillis }
        val dow = exchangeCal.get(Calendar.DAY_OF_WEEK)
        val currentMin = exchangeCal.get(Calendar.HOUR_OF_DAY) * 60 + exchangeCal.get(Calendar.MINUTE)
        val openMin = schedule.openHour * 60 + schedule.openMinute
        val closeMin = schedule.closeHour * 60 + schedule.closeMinute

        val openInstant = Calendar.getInstance(exchangeTz).apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, schedule.openHour)
            set(Calendar.MINUTE, schedule.openMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val closeInstant = Calendar.getInstance(exchangeTz).apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, schedule.closeHour)
            set(Calendar.MINUTE, schedule.closeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val openLocal = Calendar.getInstance(localTz).apply { timeInMillis = openInstant }
        val closeLocal = Calendar.getInstance(localTz).apply { timeInMillis = closeInstant }

        val openH = openLocal.get(Calendar.HOUR_OF_DAY)
        val openM = openLocal.get(Calendar.MINUTE)
        val closeH = closeLocal.get(Calendar.HOUR_OF_DAY)
        val closeM = closeLocal.get(Calendar.MINUTE)

        val holidayName = officialHolidayNameFa(schedule, exchangeCal)
        val isTradingDay = dow in schedule.tradingDays && holidayName == null

        val state = when {
            !isTradingDay -> SessionState.CLOSED_TODAY
            currentMin in openMin until closeMin -> SessionState.OPEN_NOW
            currentMin < openMin -> SessionState.UPCOMING_TODAY
            else -> SessionState.ENDED_TODAY
        }

        val (nextEventMillis, nextEventIsOpen) = findNextEvent(
            schedule = schedule,
            epochMillis = epochMillis,
            currentState = state,
            todayOpenInstant = openInstant,
            todayCloseInstant = closeInstant
        )

        return ZoneMarketSession(
            zoneId = zoneId,
            cityNameFa = cityNameFa,
            cityTimeZoneId = cityTimeZoneId,
            marketNameFa = schedule.marketNameFa,
            colorArgb = colorArgb,
            state = state,
            holidayNameFa = holidayName,
            startHourLocal = openH + openM / 60f,
            endHourLocal = closeH + closeM / 60f,
            openHourLocalInt = openH,
            openMinuteLocalInt = openM,
            closeHourLocalInt = closeH,
            closeMinuteLocalInt = closeM,
            openInstantMillis = openInstant,
            closeInstantMillis = closeInstant,
            nextEventMillis = nextEventMillis,
            nextEventIsOpen = nextEventIsOpen
        )
    }

    /**
     * Returns market sessions ONLY for currently visible [WorldZone] entries that have a stock exchange.
     * When no city hands are selected/visible, returns an empty list so no halos are drawn.
     */
    fun getSessionsForZones(
        epochMillis: Long,
        zones: List<WorldZone>,
        localTz: TimeZone = TimeZone.getDefault()
    ): List<ZoneMarketSession> {
        return zones
            .filter { it.isVisible }
            .mapNotNull { zone ->
                val schedule = scheduleForTimeZone(zone.timeZoneId) ?: return@mapNotNull null
                val zoneTz = runCatching { TimeZone.getTimeZone(zone.timeZoneId) }.getOrDefault(localTz)
                computeSession(
                    zoneId = zone.id,
                    cityNameFa = zone.cityNameFa,
                    colorArgb = zone.colorArgb,
                    schedule = schedule,
                    epochMillis = epochMillis,
                    localTz = zoneTz,
                    cityTimeZoneId = zone.timeZoneId
                )
            }
    }

    /**
     * Computes the exact overlap window when BOTH London and New York hands are visible and trading today.
     */
    fun computeLondonNewYorkOverlap(
        sessions: List<ZoneMarketSession>,
        epochMillis: Long
    ): OverlapWindow? {
        val london = sessions.firstOrNull { it.cityTimeZoneId == "Europe/London" && it.drawsHaloToday } ?: return null
        val ny = sessions.firstOrNull { it.cityTimeZoneId == "America/New_York" && it.drawsHaloToday } ?: return null

        val startUtc = maxOf(london.openInstantMillis, ny.openInstantMillis)
        val endUtc = minOf(london.closeInstantMillis, ny.closeInstantMillis)
        if (endUtc <= startUtc) return null

        val ldnTz = TimeZone.getTimeZone("Europe/London")
        val nyTz = TimeZone.getTimeZone("America/New_York")

        fun hourInTz(millis: Long, tz: TimeZone): Float {
            val c = Calendar.getInstance(tz).apply { timeInMillis = millis }
            return c.get(Calendar.HOUR_OF_DAY) + c.get(Calendar.MINUTE) / 60f
        }

        return OverlapWindow(
            londonStartHour = hourInTz(startUtc, ldnTz),
            londonEndHour = hourInTz(endUtc, ldnTz),
            nyStartHour = hourInTz(startUtc, nyTz),
            nyEndHour = hourInTz(endUtc, nyTz),
            startUtcMillis = startUtc,
            endUtcMillis = endUtc,
            isLiveNow = epochMillis in startUtc until endUtc
        )
    }

    /**
     * Finds the single earliest upcoming market open or close across all visible enabled zones.
     */
    fun nextMarketEvent(epochMillis: Long, zones: List<WorldZone>): MarketEvent? {
        return getSessionsForZones(epochMillis, zones)
            .minByOrNull { it.nextEventMillis }
            ?.let { s ->
                MarketEvent(
                    zoneId = s.zoneId,
                    cityNameFa = s.cityNameFa,
                    marketNameFa = s.marketNameFa,
                    colorArgb = s.colorArgb,
                    eventMillis = s.nextEventMillis,
                    isOpen = s.nextEventIsOpen
                )
            }
    }

    fun getStatus(
        epochMillis: Long,
        localTz: TimeZone = TimeZone.getDefault(),
        zones: List<WorldZone> = emptyList()
    ): MarketStatus {
        val londonSession = computeSession(
            zoneId = "status_london",
            cityNameFa = "لندن",
            colorArgb = 0xFF0EA5E9,
            schedule = ExchangeSchedules.getValue("Europe/London"),
            epochMillis = epochMillis,
            localTz = localTz
        )
        val nySession = computeSession(
            zoneId = "status_ny",
            cityNameFa = "نیویورک",
            colorArgb = 0xFFF59E0B,
            schedule = ExchangeSchedules.getValue("America/New_York"),
            epochMillis = epochMillis,
            localTz = localTz
        )

        val sessions = getSessionsForZones(epochMillis, zones, localTz)
        val noZonesSelected = sessions.isEmpty()
        val hasAnySessionToday = sessions.any { it.drawsHaloToday }
        val isClosedAllDay = !noZonesSelected && !hasAnySessionToday
        val overlap = computeLondonNewYorkOverlap(sessions, epochMillis)

        val openNow = sessions.filter { it.state == SessionState.OPEN_NOW }
        val upcomingToday = sessions.filter { it.state == SessionState.UPCOMING_TODAY }
        val endedToday = sessions.filter { it.state == SessionState.ENDED_TODAY }
        val holidayReason = sessions.firstNotNullOfOrNull { it.holidayNameFa }

        val summary = when {
            noZonesSelected -> "ابتدا حداقل یک شهر دارای بازار بورس را فعال کنید."
            isClosedAllDay && holidayReason != null -> "بازارهای انتخاب‌شده امروز تعطیل هستند ($holidayReason)."
            isClosedAllDay -> "بازارهای بورس امروز تعطیل هستند."
            overlap != null && overlap.isLiveNow -> "همپوشانی طلایی لندن و نیویورک فعال است!"
            openNow.isNotEmpty() -> {
                val names = openNow.joinToString("، ") { "${it.cityNameFa} (${it.formatLocalRange(true)})" }
                "بازار باز: $names"
            }
            upcomingToday.isNotEmpty() -> {
                val names = upcomingToday.joinToString("، ") { "${it.cityNameFa} (${it.formatLocalRange(true)})" }
                "امروز باز می‌شود: $names"
            }
            endedToday.isNotEmpty() -> {
                val names = endedToday.joinToString("، ") { "${it.cityNameFa} (${it.formatLocalRange(true)})" }
                "ساعات امروز پایان یافته: $names"
            }
            else -> "بازارهای بورس امروز تعطیل هستند."
        }

        return MarketStatus(
            isLondonOpen = londonSession.state == SessionState.OPEN_NOW,
            isNewYorkOpen = nySession.state == SessionState.OPEN_NOW,
            noZonesSelected = noZonesSelected,
            isClosedAllDay = isClosedAllDay,
            hasAnySessionToday = hasAnySessionToday,
            sessions = sessions,
            overlap = overlap,
            summaryText = summary,
            londonStartHourLocal = londonSession.startHourLocal,
            londonEndHourLocal = londonSession.endHourLocal,
            nyStartHourLocal = nySession.startHourLocal,
            nyEndHourLocal = nySession.endHourLocal
        )
    }
}
