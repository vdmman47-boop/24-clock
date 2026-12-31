package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

/**
 * Compact 2x1 home screen microphone shortcut that launches the offline Persian voice assistant
 * directly into listening mode without needing an internet connection.
 */
class Saat24VoiceWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        const val EXTRA_OPEN_VOICE_ASSISTANT = "com.aistudio.saat24.OPEN_VOICE_ASSISTANT"
        private const val REQUEST_CODE_VOICE_WIDGET = 2409

        fun buildOpenVoiceIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_VOICE_ASSISTANT, true)
            }

        fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            runCatching {
                val pi = PendingIntent.getActivity(
                    context,
                    REQUEST_CODE_VOICE_WIDGET,
                    buildOpenVoiceIntent(context),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                appWidgetIds.forEach { widgetId ->
                    val views = RemoteViews(context.packageName, R.layout.widget_saat24_voice).apply {
                        setOnClickPendingIntent(R.id.widget_voice_root, pi)
                    }
                    manager.updateAppWidget(widgetId, views)
                }
            }
        }
    }
}
