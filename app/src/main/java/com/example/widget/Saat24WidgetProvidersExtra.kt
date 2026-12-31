package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * Compact 2x2 analog clock home screen widget (supports transparent/glass mode).
 */
class Saat24Widget2x2Provider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        Saat24WidgetProvider.update2x2Widgets(context, appWidgetManager, appWidgetIds)
        Saat24WidgetProvider.scheduleNextTick(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        Saat24WidgetProvider.update2x2Widgets(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        Saat24WidgetProvider.scheduleNextTick(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        Saat24WidgetProvider.cancelTickIfNoWidgets(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Saat24WidgetProvider.ACTION_TICK,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> {
                Saat24WidgetProvider.refreshAllWidgets(context)
                Saat24WidgetProvider.scheduleNextTick(context)
            }
        }
    }
}

/**
 * Wide 4x2 horizontal clock widget showing dial + Jalali date + sunrise/sunset + alarm + 3 zones.
 */
class Saat24Widget4x2Provider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        Saat24WidgetProvider.update4x2Widgets(context, appWidgetManager, appWidgetIds)
        Saat24WidgetProvider.scheduleNextTick(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        Saat24WidgetProvider.update4x2Widgets(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        Saat24WidgetProvider.scheduleNextTick(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        Saat24WidgetProvider.cancelTickIfNoWidgets(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Saat24WidgetProvider.ACTION_TICK,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> {
                Saat24WidgetProvider.refreshAllWidgets(context)
                Saat24WidgetProvider.scheduleNextTick(context)
            }
        }
    }
}
