package ru.dsh.vidno.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.dsh.vidno.data.SettingsStore
import ru.dsh.vidno.domain.DateRules
import java.time.Instant
import java.time.LocalDate

/**
 * One widget provider, two forms (calendar / upcoming). Settings are shared
 * with the app and apply to every placed instance of the widget.
 */
class VidnoWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgetsAsync(context, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle,
    ) {
        updateWidgetsAsync(context, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PREV -> {
                shiftAnchor(context, -1)
                updateAllAsync(context)
            }
            ACTION_NEXT -> {
                shiftAnchor(context, 1)
                updateAllAsync(context)
            }
            ACTION_TODAY -> {
                SettingsStore.edit(context) { it.copy(anchorMondayEpochDay = null) }
                updateAllAsync(context)
            }
            ACTION_SHOW_WEEKENDS -> {
                SettingsStore.edit(context) { it.copy(hideWeekends = false) }
                updateAllAsync(context)
            }
            ACTION_REFRESH -> updateAllAsync(context)
        }
    }

    private fun shiftAnchor(context: Context, direction: Int) {
        val zone = DateRules.systemZone()
        val today = Instant.now().atZone(zone).toLocalDate()
        val settings = SettingsStore.read(context)
        val current = settings.anchorMondayEpochDay?.let { DateRules.mondayOf(LocalDate.ofEpochDay(it)) }
            ?: DateRules.mondayOf(today)
        val target = DateRules.addWeeks(current, direction, settings.weeks)
        SettingsStore.edit(context) { it.copy(anchorMondayEpochDay = target.toEpochDay()) }
    }

    private fun updateAllAsync(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, VidnoWidgetProvider::class.java))
        if (ids.isNotEmpty()) updateWidgetsAsync(context, ids)
    }

    private fun updateWidgetsAsync(context: Context, ids: IntArray) {
        if (ids.isEmpty()) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val manager = AppWidgetManager.getInstance(context)
                for (id in ids) {
                    val rv = try {
                        val options = manager.getAppWidgetOptions(id)
                        val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
                            .takeIf { it > 0 } ?: 700
                        WidgetRenderer.buildForWidget(
                            context = context,
                            widgetId = id,
                            widgetHeightDp = heightDp,
                        )
                    } catch (_: Throwable) {
                        WidgetRenderer.buildMessage(
                            context, id,
                            "Не удалось обновить календарь. Откройте приложение",
                        )
                    }
                    manager.updateAppWidget(id, rv)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_PREV = "ru.dsh.vidno.widget.ACTION_PREV"
        const val ACTION_NEXT = "ru.dsh.vidno.widget.ACTION_NEXT"
        const val ACTION_TODAY = "ru.dsh.vidno.widget.ACTION_TODAY"
        const val ACTION_SHOW_WEEKENDS = "ru.dsh.vidno.widget.ACTION_SHOW_WEEKENDS"
        const val ACTION_REFRESH = "ru.dsh.vidno.widget.ACTION_REFRESH"

        fun requestRefresh(context: Context) {
            context.sendBroadcast(Intent(context, VidnoWidgetProvider::class.java).setAction(ACTION_REFRESH))
        }
    }
}
