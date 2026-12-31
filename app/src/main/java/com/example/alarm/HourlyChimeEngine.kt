package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import com.example.data.ClockPreferencesRepository
import com.example.model.HourlyChimeStyle
import com.example.voice.PersianTimeSpeaker
import com.example.voice.VoiceProfileRepository
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes three authentic offline hourly chime sounds with zero external audio files:
 *  - SEIKO: vintage quartz piezo double-beep ("bip-bip!")
 *  - WOOD_CHIME: warm damped marimba/wooden resonator chime
 *  - WALL_CLOCK: calm soft mechanical wall-clock tick & low harmonic bell
 */
object SeikoChimePlayer {
    private const val SAMPLE_RATE = 44100

    fun playBeepAsync(
        style: HourlyChimeStyle = HourlyChimeStyle.SEIKO,
        volume: Float = 0.85f,
        onComplete: (() -> Unit)? = null
    ) {
        val safeVol = volume.coerceIn(0.05f, 1.0f)
        Thread {
            try {
                runCatching { playBlocking(style, safeVol) }
            } finally {
                onComplete?.invoke()
            }
        }.start()
    }

    private fun scalePcm(pcm: ShortArray, volume: Float): ShortArray {
        val gain = volume.coerceIn(0.05f, 1.0f)
        if (gain >= 0.999f) return pcm
        return ShortArray(pcm.size) { i ->
            (pcm[i] * gain).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    private fun playBlocking(style: HourlyChimeStyle, volume: Float) {
        val (rawPcm, waitMs) = when (style) {
            HourlyChimeStyle.SEIKO -> buildSeikoDoubleBeep()
            HourlyChimeStyle.WOOD_CHIME -> buildWoodChime()
            HourlyChimeStyle.WALL_CLOCK -> buildWallClockTickChime()
        }
        val pcm = scalePcm(rawPcm, volume)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(waitMs)
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    private fun buildSeikoDoubleBeep(): Pair<ShortArray, Long> {
        val freqHz = 3840.0
        val beepMs = 65
        val gapMs = 65
        val fadeMs = 4
        val beepSamples = (SAMPLE_RATE * beepMs) / 1000
        val gapSamples = (SAMPLE_RATE * gapMs) / 1000
        val fadeSamples = (SAMPLE_RATE * fadeMs) / 1000
        val pcm = ShortArray(beepSamples * 2 + gapSamples)

        fun writePulse(offset: Int) {
            for (i in 0 until beepSamples) {
                val env = when {
                    i < fadeSamples -> i.toDouble() / fadeSamples
                    i > beepSamples - fadeSamples -> (beepSamples - i).toDouble() / fadeSamples
                    else -> 1.0
                }
                val t = i.toDouble() / SAMPLE_RATE
                val sample = 0.85 * sin(2.0 * PI * freqHz * t) +
                    0.15 * sin(2.0 * PI * (freqHz * 0.5) * t)
                pcm[offset + i] = (sample * env * 22000.0).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        writePulse(0)
        writePulse(beepSamples + gapSamples)
        return pcm to (beepMs * 2 + gapMs + 90).toLong()
    }

    private fun buildWoodChime(): Pair<ShortArray, Long> {
        val durationMs = 560
        val totalSamples = (SAMPLE_RATE * durationMs) / 1000
        val pcm = ShortArray(totalSamples)
        val attackSamples = (SAMPLE_RATE * 6) / 1000
        val baseFreq = 587.33 // D5 warm wood resonator
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val decay = exp(-t * 6.8)
            val overtoneDecay = exp(-t * 16.0)
            val sample = 0.72 * sin(2.0 * PI * baseFreq * t) * decay +
                0.20 * sin(2.0 * PI * (baseFreq * 2.0) * t) * overtoneDecay +
                0.08 * sin(2.0 * PI * (baseFreq * 3.0) * t) * exp(-t * 22.0)
            pcm[i] = (sample * attack * 24000.0).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return pcm to (durationMs + 80).toLong()
    }

    private fun buildWallClockTickChime(): Pair<ShortArray, Long> {
        val durationMs = 460
        val totalSamples = (SAMPLE_RATE * durationMs) / 1000
        val pcm = ShortArray(totalSamples)
        val tickSamples = (SAMPLE_RATE * 32) / 1000
        val bellOffset = (SAMPLE_RATE * 95) / 1000
        for (i in 0 until tickSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 140.0)
            val sample = 0.65 * sin(2.0 * PI * 1480.0 * t) + 0.35 * sin(2.0 * PI * 620.0 * t)
            pcm[i] = (sample * env * 18000.0).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        for (i in bellOffset until totalSamples) {
            val local = i - bellOffset
            val t = local.toDouble() / SAMPLE_RATE
            val attack = if (local < 220) local / 220.0 else 1.0
            val env = exp(-t * 7.5)
            val bell = 0.68 * sin(2.0 * PI * 440.0 * t) +
                0.24 * sin(2.0 * PI * 880.0 * t) * exp(-t * 13.0) +
                0.08 * sin(2.0 * PI * 1320.0 * t) * exp(-t * 20.0)
            val mixed = pcm[i] + (bell * attack * env * 19000.0).toInt()
            pcm[i] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return pcm to (durationMs + 80).toLong()
    }
}

object HourlyChimeScheduler {
    const val ACTION_HOURLY_CHIME = "com.aistudio.saat24.ACTION_HOURLY_CHIME"
    private const val REQUEST_CODE_CHIME = 2499
    private const val PREFS_NAME = "saat24_chime"
    private const val KEY_LAST_HOUR = "last_chimed_hour_key"
    private const val MAX_LATE_DRIFT_SECONDS = 90

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun nextTopOfHourMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun msUntilNextTopOfHour(nowMillis: Long = System.currentTimeMillis()): Long =
        (nextTopOfHourMillis(nowMillis) - nowMillis).coerceAtLeast(1L)

    fun isNearTopOfHour(nowMillis: Long, maxSecondsAfter: Int = MAX_LATE_DRIFT_SECONDS): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val secondsIntoHour = cal.get(Calendar.MINUTE) * 60 + cal.get(Calendar.SECOND)
        return secondsIntoHour in 0..maxSecondsAfter
    }

    private fun hourKey(nowMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}-${cal.get(Calendar.HOUR_OF_DAY)}"
    }

    fun isWithinQuietHours(hourOfDay: Int, startHour: Int, endHour: Int): Boolean {
        val h = ((hourOfDay % 24) + 24) % 24
        val s = ((startHour % 24) + 24) % 24
        val e = ((endHour % 24) + 24) % 24
        return when {
            s == e -> false
            s > e -> h >= s || h < e // Overnight range e.g. 23 -> 7
            else -> h in s until e // Daytime range e.g. 13 -> 16
        }
    }

    /**
     * Triggers the Seiko double-beep (and optional Persian recorded-voice time announcement)
     * strictly once per hour, synced to the phone wall clock, and skips inside quiet hours.
     */
    fun triggerIfDue(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
        enforceWindow: Boolean = true,
        onComplete: (() -> Unit)? = null
    ): Boolean {
        if (enforceWindow && !isNearTopOfHour(nowMillis)) {
            onComplete?.invoke()
            return false
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = hourKey(nowMillis)
        if (prefs.getString(KEY_LAST_HOUR, null) == key) {
            onComplete?.invoke()
            return false
        }
        val clockPrefs = ClockPreferencesRepository(context).loadSync()
        if (clockPrefs.quietHoursEnabled) {
            val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
            if (isWithinQuietHours(hour, clockPrefs.quietStartHour, clockPrefs.quietEndHour)) {
                prefs.edit().putString(KEY_LAST_HOUR, key).commit()
                onComplete?.invoke()
                return false
            }
        }
        prefs.edit().putString(KEY_LAST_HOUR, key).commit()

        val voiceRepo = runCatching { VoiceProfileRepository(context) }.getOrNull()
        val speakTimeOnHour = voiceRepo != null &&
            voiceRepo.isAssistantEnabled() &&
            voiceRepo.isSpeakOnHourEnabled()
        SeikoChimePlayer.playBeepAsync(
            style = clockPrefs.hourlyChimeStyle,
            volume = clockPrefs.hourlyChimeVolume
        ) {
            if (speakTimeOnHour) {
                val speaker = PersianTimeSpeaker(context.applicationContext)
                speaker.speakCurrentTime(
                    nowMillis = nowMillis,
                    onComplete = {
                        speaker.release()
                        onComplete?.invoke()
                    }
                )
            } else {
                onComplete?.invoke()
            }
        }
        return true
    }

    fun scheduleNext(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context)
        val triggerAt = nextTopOfHourMillis(nowMillis)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }.onFailure {
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi) }
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { am.cancel(buildPendingIntent(context)) }
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, HourlyChimeReceiver::class.java).apply {
            action = ACTION_HOURLY_CHIME
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_CHIME,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class HourlyChimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = ClockPreferencesRepository(context).loadSync()
        when (intent.action) {
            HourlyChimeScheduler.ACTION_HOURLY_CHIME -> {
                if (prefs.hourlyChimeEnabled) {
                    val pendingResult = goAsync()
                    val now = System.currentTimeMillis()
                    HourlyChimeScheduler.scheduleNext(context, now)
                    HourlyChimeScheduler.triggerIfDue(context, nowMillis = now) {
                        runCatching { pendingResult.finish() }
                    }
                } else {
                    HourlyChimeScheduler.cancel(context)
                }
            }

            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                if (prefs.hourlyChimeEnabled) {
                    HourlyChimeScheduler.scheduleNext(context)
                } else {
                    HourlyChimeScheduler.cancel(context)
                }
            }
        }
    }
}
