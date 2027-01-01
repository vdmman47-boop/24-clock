package com.example.voice

import com.example.model.WorldZone
import com.example.util.ForexMarketUtil
import com.example.util.PersianCalendarUtil
import java.util.TimeZone

enum class VoiceQueryIntent {
    TIME,
    DATE,
    MARKET
}

/**
 * 100% offline Persian voice intent classifier and answer builder using
 * on-device Jalali calendar and Forex/Stock session schedules.
 */
object VoiceQueryRouter {
    private val DATE_KEYWORDS = listOf(
        "تاریخ",
        "چندمه",
        "چندم",
        "چه روزی",
        "امروز چند",
        "امروز چه",
        "چند شنبه",
        "چندشنبه",
        "تقویم"
    )

    private val MARKET_KEYWORDS = listOf(
        "بازار",
        "بورس",
        "فارکس",
        "لندن",
        "نیویورک",
        "توکیو",
        "سیدنی",
        "فرانکفورت",
        "شانگهای",
        "سشن",
        "معامله",
        "همپوشانی"
    )

    private val TIME_KEYWORDS = listOf(
        "ساعت",
        "چنده",
        "چه ساعتی",
        "الان",
        "وقت",
        "زمان",
        "saat",
        "time",
        "clock"
    )

    private val DIACRITICS_REGEX = Regex("[\\u0640\\u064B-\\u065F\\u0670]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    fun normalizePersian(raw: String): String = raw
        .trim()
        .lowercase()
        .replace('\u064A', '\u06CC') // Arabic Yeh -> Persian Yeh
        .replace('\u0643', '\u06A9') // Arabic Kaf -> Persian Kaf
        .replace('\u200C', ' ')      // ZWNJ -> space
        .replace(DIACRITICS_REGEX, "")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()

    fun classify(rawTranscript: String, smartQueriesEnabled: Boolean = true): VoiceQueryIntent? {
        val text = normalizePersian(rawTranscript)
        if (text.isEmpty()) return null

        if (smartQueriesEnabled) {
            if (MARKET_KEYWORDS.any { text.contains(it) }) return VoiceQueryIntent.MARKET
            if (DATE_KEYWORDS.any { text.contains(it) }) return VoiceQueryIntent.DATE
        }
        if (TIME_KEYWORDS.any { text.contains(it) }) return VoiceQueryIntent.TIME
        return null
    }

    fun isAnyTrigger(rawTranscript: String, smartQueriesEnabled: Boolean = true): Boolean =
        classify(rawTranscript, smartQueriesEnabled) != null

    fun buildDateAnswer(epochMillis: Long = System.currentTimeMillis()): String {
        val date = PersianCalendarUtil.toPersianDate(epochMillis, TimeZone.getDefault())
        val holiday = PersianCalendarUtil.solarHolidayName(date.month, date.day)
        val base = "امروز ${date.weekdayName}، ${date.day} ${date.monthName} سال ${date.year} است."
        return if (holiday != null) "$base مناسبت امروز: $holiday." else base
    }

    fun buildMarketAnswer(
        rawTranscript: String,
        epochMillis: Long = System.currentTimeMillis(),
        zones: List<WorldZone> = emptyList()
    ): String {
        val query = normalizePersian(rawTranscript)
        val status = ForexMarketUtil.getStatus(epochMillis, zones = zones)
        val allSessions = status.sessions

        // Try matching a specific city/market mentioned by the user first
        val matchedSession = allSessions.firstOrNull { session ->
            val city = normalizePersian(session.cityNameFa)
            val mName = normalizePersian(session.marketNameFa)
            (city.isNotEmpty() && query.contains(city)) ||
                (mName.isNotEmpty() && query.contains(mName))
        }

        if (matchedSession != null) {
            return formatSingleSessionSentence(matchedSession, epochMillis)
        }

        if (query.contains("لندن")) {
            val s = allSessions.firstOrNull { it.cityTimeZoneId == "Europe/London" }
            if (s != null) return formatSingleSessionSentence(s, epochMillis)
            return if (status.isLondonOpen) "بازار لندن الان باز است." else "بازار لندن الان بسته است."
        }
        if (query.contains("نیویورک") || query.contains("نیو یورک")) {
            val s = allSessions.firstOrNull { it.cityTimeZoneId == "America/New_York" }
            if (s != null) return formatSingleSessionSentence(s, epochMillis)
            return if (status.isNewYorkOpen) "بازار نیویورک الان باز است." else "بازار نیویورک الان بسته است."
        }

        if (status.noZonesSelected) {
            return "هنوز بازاری در مناطق انتخاب نشده است. در تب مناطق شهرهایی مثل لندن یا نیویورک را اضافه کنید."
        }
        if (status.isClosedAllDay) {
            return "امروز بازارهای انتخاب‌شده تعطیل هستند."
        }

        val openNames = allSessions
            .filter { it.state == ForexMarketUtil.SessionState.OPEN_NOW }
            .map { it.cityNameFa }
        return if (openNames.isNotEmpty()) {
            val joined = openNames.joinToString(" و ")
            val overlapNote = if (status.overlap?.isLiveNow == true) " الان زمان همپوشانی لندن و نیویورک است." else ""
            "الان بازار $joined باز است.$overlapNote"
        } else {
            val next = ForexMarketUtil.nextMarketEvent(epochMillis, zones)
            if (next != null) {
                val countdown = next.formatCountdownHm(epochMillis, usePersianDigits = true)
                "الان هیچ بازاری باز نیست. رویداد بعدی: ${next.marketNameFa} تا $countdown."
            } else {
                "الان بازارهای انتخاب‌شده بسته هستند."
            }
        }
    }

    private fun formatSingleSessionSentence(
        session: ForexMarketUtil.ZoneMarketSession,
        epochMillis: Long
    ): String {
        val countdown = session.formatCountdown(epochMillis, usePersianDigits = true)
        return when (session.state) {
            ForexMarketUtil.SessionState.OPEN_NOW ->
                "بازار ${session.cityNameFa} الان باز است. $countdown."
            ForexMarketUtil.SessionState.UPCOMING_TODAY ->
                "بازار ${session.cityNameFa} هنوز باز نشده. $countdown."
            ForexMarketUtil.SessionState.ENDED_TODAY ->
                "معاملات امروز بازار ${session.cityNameFa} تمام شده است. $countdown."
            ForexMarketUtil.SessionState.CLOSED_TODAY -> {
                val holiday = session.holidayNameFa?.let { " به دلیل $it" } ?: ""
                "بازار ${session.cityNameFa} امروز تعطیل است$holiday."
            }
        }
    }
}
