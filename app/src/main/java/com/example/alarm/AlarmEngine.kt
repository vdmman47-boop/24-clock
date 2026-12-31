package com.example.alarm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.AlarmItem
import com.example.voice.PersianTimeSpeaker
import com.example.voice.VoiceProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

object AlarmPlayer {
    private var activeRingtone: Ringtone? = null
    private var activeVibrator: Vibrator? = null
    private var activeSpeaker: PersianTimeSpeaker? = null
    private var voiceWakeRunnable: Runnable? = null
    private val handler = Handler(Looper.getMainLooper())
    private val autoStopRunnable = Runnable { stop() }

    private val _ringingLabel = MutableStateFlow<String?>(null)
    val ringingLabel: StateFlow<String?> = _ringingLabel.asStateFlow()

    fun start(context: Context, label: String, speakWithVoice: Boolean = false) {
        stop()
        val appContext = context.applicationContext
        _ringingLabel.value = label.ifBlank { "زنگ ساعت 24" }

        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(appContext, uri)
            ringtone?.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone?.isLooping = true
            }
            ringtone?.play()
            activeRingtone = ringtone
        }

        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            val pattern = longArrayOf(0, 600, 400, 600, 400)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(pattern, 0)
            }
            activeVibrator = vib
        }

        val shouldSpeak = speakWithVoice &&
            runCatching { VoiceProfileRepository(appContext).isAssistantEnabled() }.getOrDefault(false)
        if (shouldSpeak) {
            val speaker = PersianTimeSpeaker(appContext)
            activeSpeaker = speaker
            val runnable = object : Runnable {
                override fun run() {
                    if (activeSpeaker !== speaker) return
                    setRingtoneVolume(0.22f)
                    speaker.speakWakeAlarm(
                        onComplete = {
                            if (activeSpeaker === speaker) {
                                setRingtoneVolume(1.0f)
                                handler.postDelayed(this, 14_000L)
                            }
                        }
                    )
                }
            }
            voiceWakeRunnable = runnable
            handler.postDelayed(runnable, 2_200L)
        }

        handler.removeCallbacks(autoStopRunnable)
        handler.postDelayed(autoStopRunnable, 60_000L)
    }

    private fun setRingtoneVolume(volume: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { activeRingtone?.volume = volume.coerceIn(0f, 1f) }
        }
    }

    fun stop() {
        handler.removeCallbacks(autoStopRunnable)
        voiceWakeRunnable?.let { handler.removeCallbacks(it) }
        voiceWakeRunnable = null
        val speaker = activeSpeaker
        activeSpeaker = null
        runCatching { speaker?.release() }
        runCatching { activeRingtone?.stop() }
        activeRingtone = null
        runCatching { activeVibrator?.cancel() }
        activeVibrator = null
        _ringingLabel.value = null
    }
}

object AlarmScheduler {
    const val CHANNEL_ID = "saat24_alarms"
    const val ACTION_ALARM_RING = "com.aistudio.saat24.ACTION_ALARM_RING"
    const val ACTION_ALARM_DISMISS = "com.aistudio.saat24.ACTION_ALARM_DISMISS"
    const val EXTRA_ALARM_ID = "alarm_id"
    const val EXTRA_ALARM_LABEL = "alarm_label"
    const val EXTRA_ALARM_VOICE_WAKE = "alarm_voice_wake"
    const val NOTIFICATION_ID = 2424

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "زنگ ساعت 24",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "اعلان‌های زنگ ساعت"
                    enableVibration(true)
                    setSound(null, null) // Audio is handled cleanly by AlarmPlayer so stop works instantly
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun nextTriggerMillis(alarm: AlarmItem, nowMillis: Long = System.currentTimeMillis()): Long {
        val base = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, alarm.hour)
            set(Calendar.MINUTE, alarm.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (alarm.repeatDays.isEmpty()) {
            if (base.timeInMillis <= nowMillis) {
                base.add(Calendar.DAY_OF_YEAR, 1)
            }
            return base.timeInMillis
        }
        for (offset in 0..7) {
            val candidate = (base.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dow = candidate.get(Calendar.DAY_OF_WEEK)
            if (dow in alarm.repeatDays && candidate.timeInMillis > nowMillis) {
                return candidate.timeInMillis
            }
        }
        base.add(Calendar.DAY_OF_YEAR, 1)
        return base.timeInMillis
    }

    fun schedule(context: Context, alarm: AlarmItem) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancel(context, alarm.id)
        if (!alarm.enabled) return

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM_RING
            putExtra(EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_ALARM_LABEL, alarm.label)
            putExtra(EXTRA_ALARM_VOICE_WAKE, alarm.speakWithVoiceProfile)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alarm.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAt = nextTriggerMillis(alarm)
        runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun cancel(context: Context, alarmId: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM_RING
            putExtra(EXTRA_ALARM_ID, alarmId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alarmId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching { am.cancel(pi) }
    }

    fun dismissNotification(context: Context) {
        AlarmPlayer.stop()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.cancel(NOTIFICATION_ID)
    }

    fun rescheduleAll(context: Context, alarms: List<AlarmItem>) {
        alarms.forEach { alarm ->
            if (alarm.enabled) schedule(context, alarm) else cancel(context, alarm.id)
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            AlarmScheduler.ACTION_ALARM_DISMISS -> {
                AlarmScheduler.dismissNotification(context)
            }

            Intent.ACTION_BOOT_COMPLETED -> {
                val repo = AlarmRepository(context)
                AlarmScheduler.rescheduleAll(context, repo.loadSync())
            }

            AlarmScheduler.ACTION_ALARM_RING -> {
                val alarmId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID).orEmpty()
                val rawLabel = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL).orEmpty()
                val label = rawLabel.ifBlank { "زنگ ساعت 24" }

                val repo = AlarmRepository(context)
                val matched = repo.loadSync().firstOrNull { it.id == alarmId }
                val speakWithVoice = matched?.speakWithVoiceProfile
                    ?: intent.getBooleanExtra(AlarmScheduler.EXTRA_ALARM_VOICE_WAKE, false)
                if (matched != null) {
                    if (matched.repeatDays.isEmpty()) {
                        repo.setEnabled(matched.id, false)
                    } else {
                        AlarmScheduler.schedule(context, matched)
                    }
                }

                AlarmScheduler.ensureChannel(context)
                AlarmPlayer.start(context, label, speakWithVoice = speakWithVoice)

                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val openPi = PendingIntent.getActivity(
                    context,
                    2410,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val dismissIntent = Intent(context, AlarmReceiver::class.java).apply {
                    action = AlarmScheduler.ACTION_ALARM_DISMISS
                }
                val dismissPi = PendingIntent.getBroadcast(
                    context,
                    2411,
                    dismissIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notification = NotificationCompat.Builder(context, AlarmScheduler.CHANNEL_ID)
                    .setSmallIcon(R.drawable.img_launcher_logo)
                    .setContentTitle("زنگ ساعت 24")
                    .setContentText(label)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .setAutoCancel(true)
                    .setOngoing(true)
                    .setContentIntent(openPi)
                    .addAction(0, "توقف زنگ", dismissPi)
                    .setDeleteIntent(dismissPi)
                    .build()

                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                runCatching { nm?.notify(AlarmScheduler.NOTIFICATION_ID, notification) }
            }
        }
    }
}
