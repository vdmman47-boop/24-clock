package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.AlarmReceiver
import com.example.alarm.AlarmScheduler
import com.example.alarm.HourlyChimeReceiver
import com.example.alarm.HourlyChimeScheduler
import com.example.data.ClockPreferencesRepository
import com.example.model.ClockPreferences
import com.example.model.DialBackground
import com.example.ui.clock.ClockDialRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppHealthSmokeTest {

    @Test
    fun `MainActivity launches cleanly without crash`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity)
                assertEquals("ساعت ۲۴", activity.getString(R.string.app_name))
            }
        }
    }

    @Test
    fun `ClockPreferencesRepository persists and reloads all settings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ClockPreferencesRepository(context)
        repo.update {
            it.copy(
                isDarkTheme = false,
                is12HourMode = true,
                isReverseHands = true,
                bezelColorArgb = 0xFFC0C7D1L,
                showSunArc = true,
                hourlyChimeEnabled = true,
                quietHoursEnabled = true,
                quietStartHour = 22,
                quietEndHour = 6,
                isNightstandMode = true,
                widgetGlassBackground = true,
                showPersianDigits = true,
                background = DialBackground.FARAVAHAR
            )
        }
        val reloaded = repo.reloadFromDisk()
        assertEquals(false, reloaded.isDarkTheme)
        assertEquals(true, reloaded.is12HourMode)
        assertEquals(true, reloaded.isReverseHands)
        assertEquals(0xFFC0C7D1L, reloaded.bezelColorArgb)
        assertEquals(true, reloaded.hourlyChimeEnabled)
        assertEquals(true, reloaded.quietHoursEnabled)
        assertEquals(22, reloaded.quietStartHour)
        assertEquals(6, reloaded.quietEndHour)
        assertEquals(true, reloaded.isNightstandMode)
        assertEquals(true, reloaded.widgetGlassBackground)
        assertEquals(true, reloaded.showPersianDigits)
        assertEquals(DialBackground.FARAVAHAR, reloaded.background)
    }

    @Test
    fun `All three widget bitmaps render safely under 1MB Binder limit`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val now = 1_766_600_000_000L
        val prefs = ClockPreferences(
            isDarkTheme = true,
            is12HourMode = false,
            isReverseHands = true,
            showSunArc = true,
            widgetGlassBackground = true
        )
        val b4x4 = ClockDialRenderer.renderWidgetBitmap(context, 480, 480, now, prefs, "07:30")
        val b4x2 = ClockDialRenderer.renderWidget4x2Bitmap(context, 560, 280, now, prefs, "07:30")
        val b2x2 = ClockDialRenderer.renderWidget2x2Bitmap(context, 360, now, prefs)

        assertTrue("4x4 bitmap must be < 1MB, was ${b4x4.byteCount}", b4x4.byteCount < 1_000_000)
        assertTrue("4x2 bitmap must be < 1MB, was ${b4x2.byteCount}", b4x2.byteCount < 1_000_000)
        assertTrue("2x2 bitmap must be < 1MB, was ${b2x2.byteCount}", b2x2.byteCount < 1_000_000)
    }

    @Test
    fun `AlarmReceiver and HourlyChimeReceiver handle broadcasts safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val alarmReceiver = AlarmReceiver()
        alarmReceiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        alarmReceiver.onReceive(context, Intent(AlarmScheduler.ACTION_ALARM_DISMISS))

        val chimeReceiver = HourlyChimeReceiver()
        chimeReceiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        chimeReceiver.onReceive(context, Intent(Intent.ACTION_TIME_CHANGED))
        chimeReceiver.onReceive(context, Intent(Intent.ACTION_TIMEZONE_CHANGED))
        chimeReceiver.onReceive(context, Intent(HourlyChimeScheduler.ACTION_HOURLY_CHIME))
    }
}
