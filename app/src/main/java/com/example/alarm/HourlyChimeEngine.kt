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
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin

/**
 * Synthesizes an authentic vintage Seiko quartz wristwatch hourly piezo double-beep ("bip-bip!")
 * using zero external audio assets and zero extra permissions.
 */
object SeikoChimePlayer {
    private const val SAMPLE_RATE = 44100
    private const val FREQ_HZ = 3840.0
    private const val BEEP_MS = 65
    private const val GAP_MS = 65
    private const val FADE_MS = 4

    fun playBeepAsync(onComplete: (() -> Unit)? = null) {
        Thread {
            try {
                runCatching { playBeepBlocking() }
            } finally {
                onComplete?.invoke()
            }
        }.start()
    }

    private fun playBeepBlocking() {
        val beepSamples = (SAMPLE_RATE * BEEP_MS) / 1000
        val gapSamples = (SAMPLE_RATE * GAP_MS) / 1000
        val fadeSamples = (SAMPLE_RATE * FADE_MS) / 1000
        val totalSamples = beepSamples * 2 + gapSamples
        val pcm = ShortArray(totalSamples)

        fun writePulse(offset: Int) {
            for (i in 0 until beepSamples) {
                val env = when {
                    i < fadeSamples -> i.toDouble() / fadeSamples
                    i > beepSamples - fadeSamples -> (beepSamples - i).toDouble() / fadeSamples
                    else -> 1.0
                }
                val t = i.toDouble() / SAMPLE_RATE
                // Pure high piezo fundamental with a delicate sub-harmonic for metallic wristwatch clarity
                val sample = 0.85 * sin(2.0 * PI * FREQ_HZ * t) +
                    0.15 * sin(2.0 * PI * (FREQ_HZ * 0.5) * t)
                pcm[offset + i] = (sample * env * 22000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }

        writePulse(0)
        writePulse(beepSamples + gapSamples)

        val byteBufferSize = pcm.size * 2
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
            .setBufferSizeInBytes(byteBufferSize)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            // Wait for playback to complete before releasing track
            Thread.sleep((BEEP_MS * 2 + GAP_MS + 140).toLong())
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}

object HourlyChimeScheduler {
    const val ACTION_HOURLY_CHIME = "com.aistudio.saat24.ACTION_HOURLY_CHIME"
    private const val REQUEST_CODE_CHIME = 2499
    private const val PREFS_NAME = "saat24_chime"
    private const val KEY_LAST_HOUR = "last_chimed_hour_key"

    fun nextTopOfHourMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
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
     * Triggers the Seiko beep only once per hour and skips playback inside quiet hours.
     */
    fun triggerIfDue(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
        onComplete: (() -> Unit)? = null
    ): Boolean {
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
        SeikoChimePlayer.playBeepAsync(onComplete = onComplete)
        return true
    }

    fun scheduleNext(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context)
        val triggerAt = nextTopOfHourMillis(nowMillis)
        runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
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
                    HourlyChimeScheduler.scheduleNext(context)
                    HourlyChimeScheduler.triggerIfDue(context) {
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
