package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.AlarmRepository
import com.example.alarm.HourlyChimeScheduler
import com.example.data.ClockPreferencesRepository
import com.example.model.AlarmItem
import com.example.model.ClockPreferences
import com.example.model.HourlyChimeStyle
import com.example.widget.Saat24VoiceWidgetProvider
import com.example.widget.WidgetSize
import com.example.voice.PersianTimeSpeaker
import com.example.voice.VoiceAssistantListener
import com.example.voice.VoiceClipKey
import com.example.voice.VoiceProfile
import com.example.voice.VoiceProfileRepository
import com.example.voice.VoiceQueryIntent
import com.example.voice.VoiceQueryRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoiceAndChimeTest {

    @Test
    fun buildTokens_midnightExact() {
        val tokens = PersianTimeSpeaker.buildTokens(hour24 = 0, minute = 0)
        assertEquals(
            listOf(
                VoiceClipKey.INTRO,
                VoiceClipKey.N_12,
                VoiceClipKey.EXACT,
                VoiceClipKey.PERIOD_NIGHT
            ),
            tokens
        )
        assertEquals("الان ساعت دوازده دقیق شب", PersianTimeSpeaker.formatPersianSentence(0, 0))
    }

    @Test
    fun buildTokens_noonHalfAndAfternoonQuarter() {
        assertEquals("الان ساعت دوازده و نیم ظهر", PersianTimeSpeaker.formatPersianSentence(12, 30))
        assertEquals("الان ساعت سه و یک ربع بعدازظهر", PersianTimeSpeaker.formatPersianSentence(15, 15))
    }

    @Test
    fun buildTokens_compoundMinutesAndEveningNight() {
        assertEquals(
            "الان ساعت دو و سی و پنج دقیقه بعدازظهر",
            PersianTimeSpeaker.formatPersianSentence(14, 35)
        )
        assertEquals(
            "الان ساعت شش و ده دقیقه عصر",
            PersianTimeSpeaker.formatPersianSentence(18, 10)
        )
        assertEquals(
            "الان ساعت نه و چهار دقیقه شب",
            PersianTimeSpeaker.formatPersianSentence(21, 4)
        )
        assertEquals(
            "الان ساعت هفت و بیست دقیقه صبح",
            PersianTimeSpeaker.formatPersianSentence(7, 20)
        )
        assertEquals(
            "الان ساعت یازده و پنجاه و نه دقیقه شب",
            PersianTimeSpeaker.formatPersianSentence(23, 59)
        )
    }

    @Test
    fun wakeTrigger_matchesPersianAndNormalizedArabicChars() {
        assertTrue(VoiceAssistantListener.isWakeTrigger("ساعت چنده"))
        assertTrue(VoiceAssistantListener.isWakeTrigger("الان ساعت چنده؟"))
        assertTrue(VoiceAssistantListener.isWakeTrigger("دستیار وقت چیه"))
        // Arabic Yeh (ي) and Kaf (ك) should normalize properly
        assertTrue(VoiceAssistantListener.isWakeTrigger("چه ساعتي هست"))
        assertFalse(VoiceAssistantListener.isWakeTrigger("هوا امروز خوبه"))
        assertFalse(VoiceAssistantListener.isWakeTrigger("   "))
    }

    @Test
    fun queryRouter_classifiesDateMarketAndTimeAndRespectsToggle() {
        assertEquals(VoiceQueryIntent.DATE, VoiceQueryRouter.classify("امروز چندمه؟"))
        assertEquals(VoiceQueryIntent.MARKET, VoiceQueryRouter.classify("بازار لندن بازه؟"))
        assertEquals(VoiceQueryIntent.TIME, VoiceQueryRouter.classify("ساعت چنده؟"))
        assertNull(VoiceQueryRouter.classify("امروز چندمه؟", smartQueriesEnabled = false))
        assertNull(VoiceQueryRouter.classify("بازار لندن بازه؟", smartQueriesEnabled = false))
        assertEquals(VoiceQueryIntent.TIME, VoiceQueryRouter.classify("ساعت چنده؟", smartQueriesEnabled = false))

        val dateReply = VoiceQueryRouter.buildDateAnswer(1_766_600_000_000L)
        assertTrue(dateReply.startsWith("امروز"))
        val marketReply = VoiceQueryRouter.buildMarketAnswer("بازار لندن بازه؟", 1_766_600_000_000L, ClockPreferences.DefaultZones)
        assertTrue(marketReply.contains("لندن"))
    }

    @Test
    fun voiceProfiles_jsonRoundTrip() {
        val sample = listOf(
            VoiceProfile(id = "default_me", name = "خودم", createdAtMillis = 1000L),
            VoiceProfile(id = "vp_mom", name = "مادر", createdAtMillis = 2000L)
        )
        val encoded = VoiceProfileRepository.encodeProfilesJson(sample)
        val decoded = VoiceProfileRepository.parseProfilesJson(encoded)
        assertEquals(sample, decoded)
    }

    @Test
    fun hourlyChimeStyle_persistsInRepository() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ClockPreferencesRepository(context)
        repo.update { it.copy(hourlyChimeStyle = HourlyChimeStyle.WOOD_CHIME) }
        assertEquals(HourlyChimeStyle.WOOD_CHIME, repo.reloadFromDisk().hourlyChimeStyle)
        repo.update { it.copy(hourlyChimeStyle = HourlyChimeStyle.WALL_CLOCK) }
        assertEquals(HourlyChimeStyle.WALL_CLOCK, repo.reloadFromDisk().hourlyChimeStyle)
        assertEquals(HourlyChimeStyle.SEIKO, HourlyChimeStyle.fromKey("unknown_key"))
    }

    @Test
    fun voiceProfile_zipExportAndImportRoundTrip_andBlocksInvalidEntries() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = VoiceProfileRepository(context)
        val original = repo.createProfile("مادر")
        assertNotNull(original)
        val clipBytes = ByteArray(512) { (it % 127).toByte() }
        repo.clipFile(original!!.id, VoiceClipKey.INTRO).writeBytes(clipBytes)
        repo.clipFile(original.id, VoiceClipKey.PERIOD_MORNING).writeBytes(clipBytes)

        val zipOut = ByteArrayOutputStream()
        val exportedCount = repo.exportProfileToZip(original.id, zipOut).getOrThrow()
        assertEquals(2, exportedCount)

        val imported = repo.importProfileFromZip(ByteArrayInputStream(zipOut.toByteArray())).getOrThrow()
        assertEquals("مادر", imported.name)
        assertTrue(repo.hasClip(imported.id, VoiceClipKey.INTRO))
        assertTrue(repo.hasClip(imported.id, VoiceClipKey.PERIOD_MORNING))

        // Zip with only disallowed traversal entry must fail cleanly
        val badZip = ByteArrayOutputStream()
        ZipOutputStream(badZip).use { zos ->
            zos.putNextEntry(ZipEntry("../../evil.sh"))
            zos.write("echo hi".toByteArray())
            zos.closeEntry()
        }
        assertTrue(repo.importProfileFromZip(ByteArrayInputStream(badZip.toByteArray())).isFailure)
    }

    @Test
    fun hourlyChime_topOfHourAlignmentIsExact() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 14, 59, 45)
            set(Calendar.MILLISECOND, 250)
        }
        val now = cal.timeInMillis
        val next = HourlyChimeScheduler.nextTopOfHourMillis(now)
        val nextCal = Calendar.getInstance().apply { timeInMillis = next }
        assertEquals(15, nextCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, nextCal.get(Calendar.MINUTE))
        assertEquals(0, nextCal.get(Calendar.SECOND))
        assertEquals(0, nextCal.get(Calendar.MILLISECOND))
        assertEquals(14_750L, HourlyChimeScheduler.msUntilNextTopOfHour(now))
        assertTrue(HourlyChimeScheduler.isNearTopOfHour(next))
        assertTrue(HourlyChimeScheduler.isNearTopOfHour(next + 5_000L))
        assertFalse(HourlyChimeScheduler.isNearTopOfHour(now))
    }

    @Test
    fun assistantMasterToggle_andSmartQueryTogglePersist() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = VoiceProfileRepository(context)
        repo.setAssistantEnabled(false)
        repo.setSmartQueriesEnabled(false)
        assertFalse(repo.isAssistantEnabled())
        assertFalse(repo.isSmartQueriesEnabled())
        repo.setAssistantEnabled(true)
        repo.setSmartQueriesEnabled(true)
        assertTrue(repo.isAssistantEnabled())
        assertTrue(repo.isSmartQueriesEnabled())
    }

    @Test
    fun independentVolumes_persistAndClampSafely() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clockRepo = ClockPreferencesRepository(context)
        val voiceRepo = VoiceProfileRepository(context)

        clockRepo.update { it.copy(hourlyChimeVolume = 0.42f) }
        assertEquals(0.42f, clockRepo.reloadFromDisk().hourlyChimeVolume, 0.001f)
        clockRepo.update { it.copy(hourlyChimeVolume = 2.5f) }
        assertEquals(1.0f, clockRepo.reloadFromDisk().hourlyChimeVolume, 0.001f)
        clockRepo.update { it.copy(hourlyChimeVolume = -1.0f) }
        assertEquals(0.05f, clockRepo.reloadFromDisk().hourlyChimeVolume, 0.001f)

        voiceRepo.setAssistantVolume(0.65f)
        assertEquals(0.65f, voiceRepo.getAssistantVolume(), 0.001f)
        voiceRepo.setAssistantVolume(9.0f)
        assertEquals(1.0f, voiceRepo.getAssistantVolume(), 0.001f)
        voiceRepo.setAssistantVolume(0.0f)
        assertEquals(0.1f, voiceRepo.getAssistantVolume(), 0.001f)
    }

    @Test
    fun voiceWakeAlarm_tokensSentenceAndRepositoryRoundTrip() {
        val tokens = PersianTimeSpeaker.buildWakeAlarmTokens(hour24 = 7, minute = 30)
        assertEquals(VoiceClipKey.WAKE_GREETING, tokens.first())
        assertEquals("صبح بخیر الان ساعت هفت و نیم صبح", PersianTimeSpeaker.formatWakeAlarmSentence(7, 30))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val alarmRepo = AlarmRepository(context)
        val alarm = AlarmItem(
            id = "test_wake_voice",
            hour = 6,
            minute = 45,
            label = "بیدارباش",
            enabled = true,
            repeatDays = emptySet(),
            speakWithVoiceProfile = true
        )
        alarmRepo.upsert(alarm)
        val loaded = alarmRepo.loadSync().firstOrNull { it.id == "test_wake_voice" }
        assertNotNull(loaded)
        assertTrue(loaded!!.speakWithVoiceProfile)
        alarmRepo.delete("test_wake_voice")
    }

    @Test
    fun voiceMicWidget_intentTargetsAssistant() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = Saat24VoiceWidgetProvider.buildOpenVoiceIntent(context)
        assertTrue(intent.getBooleanExtra(Saat24VoiceWidgetProvider.EXTRA_OPEN_VOICE_ASSISTANT, false))
        assertEquals("میکروفون", WidgetSize.VOICE_MIC.label)
    }
}
