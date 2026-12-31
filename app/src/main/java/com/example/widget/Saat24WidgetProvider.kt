package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.alarm.AlarmRepository
import com.example.alarm.AlarmScheduler
import com.example.data.ClockPreferencesRepository
import com.example.ui.clock.ClockDialRenderer
import java.util.Calendar

enum class WidgetSize(val label: String) {
    SIZE_4X4("4×4"),
    SIZE_4X2("4×2"),
    SIZE_2X2("2×2"),
    VOICE_MIC("میکروفون")
}

class Saat24WidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
        scheduleNextTick(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        updateWidgets(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleNextTick(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelTickIfNoWidgets(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TICK,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> {
                refreshAllWidgets(context)
                scheduleNextTick(context)
            }
        }
    }

    companion object {
        const val ACTION_TICK = "com.aistudio.saat24.ACTION_TICK"
        private const val REQUEST_CODE_TICK = 2401
        private const val REQUEST_CODE_OPEN_APP = 2402

        fun refreshAllWidgets(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)

                val ids4x4 = manager.getAppWidgetIds(ComponentName(context, Saat24WidgetProvider::class.java))
                if (ids4x4.isNotEmpty()) {
                    updateWidgets(context, manager, ids4x4)
                }

                val ids4x2 = manager.getAppWidgetIds(ComponentName(context, Saat24Widget4x2Provider::class.java))
                if (ids4x2.isNotEmpty()) {
                    update4x2Widgets(context, manager, ids4x2)
                }

                val ids2x2 = manager.getAppWidgetIds(ComponentName(context, Saat24Widget2x2Provider::class.java))
                if (ids2x2.isNotEmpty()) {
                    update2x2Widgets(context, manager, ids2x2)
                }
            }
        }

        private fun hasAnyActiveWidget(context: Context): Boolean = runCatching {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, Saat24WidgetProvider::class.java)).isNotEmpty() ||
                manager.getAppWidgetIds(ComponentName(context, Saat24Widget4x2Provider::class.java)).isNotEmpty() ||
                manager.getAppWidgetIds(ComponentName(context, Saat24Widget2x2Provider::class.java)).isNotEmpty()
        }.getOrDefault(false)

        private fun openAppPendingIntent(context: Context): PendingIntent {
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_APP,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun nextAlarmTimeText(context: Context, now: Long): String? {
            val alarms = AlarmRepository(context).loadSync()
            val nextAlarm = alarms.filter { it.enabled }
                .minByOrNull { AlarmScheduler.nextTriggerMillis(it, now) }
            return nextAlarm?.let {
                "${it.hour.toString().padStart(2, '0')}:${it.minute.toString().padStart(2, '0')}"
            }
        }

        private fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            runCatching {
                val prefs = ClockPreferencesRepository(context).loadSync()
                val now = System.currentTimeMillis()
                val nextAlarmText = nextAlarmTimeText(context, now)
                val openPi = openAppPendingIntent(context)

                // 480x480 ARGB_8888 (~900 KB) stays safely under the 1 MB Binder limit on all Android versions
                val bitmap = ClockDialRenderer.renderWidgetBitmap(
                    context = context,
                    widthPx = 480,
                    heightPx = 480,
                    epochMillis = now,
                    prefs = prefs,
                    nextAlarmText = nextAlarmText
                )

                appWidgetIds.forEach { widgetId ->
                    val views = RemoteViews(context.packageName, R.layout.widget_saat24).apply {
                        setImageViewBitmap(R.id.widget_clock_image, bitmap)
                        setOnClickPendingIntent(R.id.widget_root, openPi)
                    }
                    manager.updateAppWidget(widgetId, views)
                }
            }
        }

        fun update2x2Widgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            runCatching {
                val prefs = ClockPreferencesRepository(context).loadSync()
                val now = System.currentTimeMillis()
                val openPi = openAppPendingIntent(context)

                val bitmap = ClockDialRenderer.renderWidget2x2Bitmap(
                    context = context,
                    sizePx = 360,
                    epochMillis = now,
                    prefs = prefs
                )

                appWidgetIds.forEach { widgetId ->
                    val views = RemoteViews(context.packageName, R.layout.widget_saat24_2x2).apply {
                        setImageViewBitmap(R.id.widget_clock_image_2x2, bitmap)
                        setOnClickPendingIntent(R.id.widget_root_2x2, openPi)
                    }
                    manager.updateAppWidget(widgetId, views)
                }
            }
        }

        fun update4x2Widgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            runCatching {
                val prefs = ClockPreferencesRepository(context).loadSync()
                val now = System.currentTimeMillis()
                val nextAlarmText = nextAlarmTimeText(context, now)
                val openPi = openAppPendingIntent(context)

                val bitmap = ClockDialRenderer.renderWidget4x2Bitmap(
                    context = context,
                    widthPx = 560,
                    heightPx = 280,
                    epochMillis = now,
                    prefs = prefs,
                    nextAlarmText = nextAlarmText
                )

                appWidgetIds.forEach { widgetId ->
                    val views = RemoteViews(context.packageName, R.layout.widget_saat24_4x2).apply {
                        setImageViewBitmap(R.id.widget_clock_image_4x2, bitmap)
                        setOnClickPendingIntent(R.id.widget_root_4x2, openPi)
                    }
                    manager.updateAppWidget(widgetId, views)
                }
            }
        }

        fun scheduleNextTick(context: Context) {
            if (!hasAnyActiveWidget(context)) return

            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val tickIntent = Intent(context, Saat24WidgetProvider::class.java).apply {
                action = ACTION_TICK
            }
            val pi = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_TICK,
                tickIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val cal = Calendar.getInstance().apply {
                add(Calendar.MINUTE, 1)
                set(Calendar.SECOND, 1)
                set(Calendar.MILLISECOND, 0)
            }
            val triggerAt = cal.timeInMillis
            runCatching {
                alarmManager.setWindow(AlarmManager.RTC, triggerAt, 15_000L, pi)
            }
        }

        fun cancelTickIfNoWidgets(context: Context) {
            if (hasAnyActiveWidget(context)) return
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val tickIntent = Intent(context, Saat24WidgetProvider::class.java).apply {
                action = ACTION_TICK
            }
            val pi = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_TICK,
                tickIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            runCatching { alarmManager.cancel(pi) }
        }

        fun requestPinWidget(context: Context, size: WidgetSize = WidgetSize.SIZE_4X4): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            return runCatching {
                val manager = AppWidgetManager.getInstance(context)
                if (!manager.isRequestPinAppWidgetSupported) return false
                val targetClass = when (size) {
                    WidgetSize.SIZE_4X4 -> Saat24WidgetProvider::class.java
                    WidgetSize.SIZE_4X2 -> Saat24Widget4x2Provider::class.java
                    WidgetSize.SIZE_2X2 -> Saat24Widget2x2Provider::class.java
                    WidgetSize.VOICE_MIC -> Saat24VoiceWidgetProvider::class.java
                }
                manager.requestPinAppWidget(ComponentName(context, targetClass), null, null)
            }.getOrDefault(false)
        }
    }
}
