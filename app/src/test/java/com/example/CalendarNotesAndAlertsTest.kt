package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.MarketAlertReceiver
import com.example.alarm.MarketAlertScheduler
import com.example.data.CalendarNotesRepository
import com.example.data.ClockPreferencesRepository
import com.example.model.ClockPreferences
import com.example.util.ForexMarketUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CalendarNotesAndAlertsTest {

    @Test
    fun `CalendarNotesRepository persists, filters, and deletes Jalali notes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = CalendarNotesRepository(context)

        val added = repo.addNote(1405, 10, 6, "جلسه بررسی بازار بورس")
        assertNotNull(added)
        assertEquals(1, repo.notesForDate(1405, 10, 6).size)
        assertEquals(0, repo.notesForDate(1405, 10, 7).size)

        val reloaded = repo.reloadFromDisk()
        assertTrue(reloaded.any { it.text == "جلسه بررسی بازار بورس" && it.year == 1405 && it.month == 10 && it.day == 6 })

        repo.deleteNote(added!!.id)
        assertEquals(0, repo.notesForDate(1405, 10, 6).size)
    }

    @Test
    fun `MarketAlerts preference persists and MarketAlertReceiver handles intents safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = ClockPreferencesRepository(context)
        prefsRepo.update { it.copy(marketAlertsEnabled = true) }
        assertTrue(prefsRepo.reloadFromDisk().marketAlertsEnabled)

        val monMorning = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 28, 6, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val next = ForexMarketUtil.nextMarketEvent(monMorning, ClockPreferences.DefaultZones)
        assertNotNull(next)
        assertTrue(next!!.isOpen)
        assertEquals("بورس لندن", next.marketNameFa)

        val receiver = MarketAlertReceiver()
        receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        receiver.onReceive(context, Intent(Intent.ACTION_TIME_CHANGED))
        receiver.onReceive(context, Intent(Intent.ACTION_TIMEZONE_CHANGED))
        receiver.onReceive(
            context,
            Intent(MarketAlertScheduler.ACTION_MARKET_ALERT).apply {
                putExtra(MarketAlertScheduler.EXTRA_MARKET_NAME, "بورس لندن")
                putExtra(MarketAlertScheduler.EXTRA_CITY_NAME, "لندن")
                putExtra(MarketAlertScheduler.EXTRA_IS_OPEN, true)
                putExtra(MarketAlertScheduler.EXTRA_EVENT_MILLIS, monMorning)
            }
        )
    }
}
