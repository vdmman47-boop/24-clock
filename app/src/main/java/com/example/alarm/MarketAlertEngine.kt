package com.example.alarm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ClockPreferencesRepository
import com.example.util.ForexMarketUtil
import java.util.Calendar

object MarketAlertScheduler {
    const val CHANNEL_ID = "saat24_market_alerts"
    const val ACTION_MARKET_ALERT = "com.aistudio.saat24.ACTION_MARKET_ALERT"
    const val EXTRA_MARKET_NAME = "market_name"
    const val EXTRA_CITY_NAME = "city_name"
    const val EXTRA_IS_OPEN = "is_open"
    const val EXTRA_EVENT_MILLIS = "event_millis"
    private const val REQUEST_CODE_MARKET = 2590
    private const val NOTIFICATION_ID_BASE = 2600
    private const val PREFS_NAME = "saat24_market_alert_state"
    private const val KEY_LAST_EVENT = "last_fired_event_key"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "هشدار بازارهای بورس",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "اعلان باز و بسته شدن بازارهای بورس شهرهای فعال"
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun scheduleNext(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val prefs = ClockPreferencesRepository(context).loadSync()
        if (!prefs.marketAlertsEnabled) {
            cancel(context)
            return
        }
        val next = ForexMarketUtil.nextMarketEvent(nowMillis + 1_000L, prefs.zones)
        if (next == null) {
            cancel(context)
            return
        }
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(
            context = context,
            marketName = next.marketNameFa,
            cityName = next.cityNameFa,
            isOpen = next.isOpen,
            eventMillis = next.eventMillis
        )
        runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.eventMillis, pi)
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { am.cancel(buildPendingIntent(context, "", "", true, 0L)) }
    }

    fun postAlertIfDue(
        context: Context,
        marketName: String,
        cityName: String,
        isOpen: Boolean,
        eventMillis: Long,
        onComplete: (() -> Unit)? = null
    ): Boolean {
        val key = "$marketName-$isOpen-$eventMillis"
        val statePrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (statePrefs.getString(KEY_LAST_EVENT, null) == key) {
            onComplete?.invoke()
            return false
        }
        statePrefs.edit().putString(KEY_LAST_EVENT, key).commit()

        val clockPrefs = ClockPreferencesRepository(context).loadSync()
        val inQuietHours = if (clockPrefs.quietHoursEnabled) {
            val h = Calendar.getInstance().apply { timeInMillis = System.currentTimeMillis() }.get(Calendar.HOUR_OF_DAY)
            HourlyChimeScheduler.isWithinQuietHours(h, clockPrefs.quietStartHour, clockPrefs.quietEndHour)
        } else {
            false
        }

        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            REQUEST_CODE_MARKET + 1,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isOpen) "باز شدن $marketName" else "بسته شدن $marketName"
        val body = if (isOpen) {
            "معاملات بازار $cityName آغاز شد."
        } else {
            "ساعت کاری امروز بازار $cityName به پایان رسید."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .setSilent(inQuietHours)
            .build()

        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.notify(NOTIFICATION_ID_BASE + (marketName.hashCode() and 0xFF), notification)
        }

        if (!inQuietHours) {
            SeikoChimePlayer.playBeepAsync(onComplete = onComplete)
        } else {
            onComplete?.invoke()
        }
        return true
    }

    private fun buildPendingIntent(
        context: Context,
        marketName: String,
        cityName: String,
        isOpen: Boolean,
        eventMillis: Long
    ): PendingIntent {
        val intent = Intent(context, MarketAlertReceiver::class.java).apply {
            action = ACTION_MARKET_ALERT
            putExtra(EXTRA_MARKET_NAME, marketName)
            putExtra(EXTRA_CITY_NAME, cityName)
            putExtra(EXTRA_IS_OPEN, isOpen)
            putExtra(EXTRA_EVENT_MILLIS, eventMillis)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_MARKET,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class MarketAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = ClockPreferencesRepository(context).loadSync()
        when (intent.action) {
            MarketAlertScheduler.ACTION_MARKET_ALERT -> {
                if (prefs.marketAlertsEnabled) {
                    val marketName = intent.getStringExtra(MarketAlertScheduler.EXTRA_MARKET_NAME).orEmpty()
                    val cityName = intent.getStringExtra(MarketAlertScheduler.EXTRA_CITY_NAME).orEmpty()
                    val isOpen = intent.getBooleanExtra(MarketAlertScheduler.EXTRA_IS_OPEN, true)
                    val eventMillis = intent.getLongExtra(MarketAlertScheduler.EXTRA_EVENT_MILLIS, System.currentTimeMillis())

                    val pendingResult = goAsync()
                    MarketAlertScheduler.scheduleNext(context, eventMillis + 2_000L)
                    if (marketName.isNotEmpty()) {
                        MarketAlertScheduler.postAlertIfDue(
                            context = context,
                            marketName = marketName,
                            cityName = cityName,
                            isOpen = isOpen,
                            eventMillis = eventMillis
                        ) {
                            runCatching { pendingResult.finish() }
                        }
                    } else {
                        runCatching { pendingResult.finish() }
                    }
                } else {
                    MarketAlertScheduler.cancel(context)
                }
            }

            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                if (prefs.marketAlertsEnabled) {
                    MarketAlertScheduler.scheduleNext(context)
                } else {
                    MarketAlertScheduler.cancel(context)
                }
            }
        }
    }
}
