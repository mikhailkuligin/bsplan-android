package ru.dsh.vidno.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import ru.dsh.vidno.MainActivity
import ru.dsh.vidno.R
import ru.dsh.vidno.data.CalendarEvent
import ru.dsh.vidno.data.CalendarInfo
import ru.dsh.vidno.data.CalendarPermissionException
import ru.dsh.vidno.data.GoogleCalendarRepository
import ru.dsh.vidno.data.SettingsStore
import ru.dsh.vidno.data.WidgetForm
import ru.dsh.vidno.data.WidgetSettings
import ru.dsh.vidno.domain.DateRules
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure RemoteViews renderer for both widget forms. It is deliberately
 * independent from Compose and directly testable with Robolectric: pass a
 * context, a widget id and preloaded events to buildCalendarRemoteViews().
 */
object WidgetRenderer {
    private val weekdayIds = intArrayOf(
        R.id.widget_wd_1, R.id.widget_wd_2, R.id.widget_wd_3, R.id.widget_wd_4,
        R.id.widget_wd_5, R.id.widget_wd_6, R.id.widget_wd_7,
    )
    private val weekSlotIds = intArrayOf(
        R.id.widget_week_slot_1, R.id.widget_week_slot_2,
        R.id.widget_week_slot_3, R.id.widget_week_slot_4,
    )
    private val daySlotIds = intArrayOf(
        R.id.widget_day_slot_1, R.id.widget_day_slot_2, R.id.widget_day_slot_3,
        R.id.widget_day_slot_4, R.id.widget_day_slot_5, R.id.widget_day_slot_6,
        R.id.widget_day_slot_7,
    )

    private const val PI_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    /** Entry point used by the provider: checks permissions, reads and renders. */
    fun buildForWidget(
        context: Context,
        widgetId: Int,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = DateRules.systemZone(),
        widgetHeightDp: Int = 700,
        repository: GoogleCalendarRepository = GoogleCalendarRepository(context),
    ): RemoteViews {
        val settings = SettingsStore.read(context)
        if (!repository.hasReadWritePermission()) {
            return buildMessage(
                context, widgetId,
                "Откройте BSplan и разрешите доступ к Google Календарю",
            )
        }
        return try {
            val calendars = repository.loadCalendars()
            if (calendars.isEmpty()) {
                return buildMessage(
                    context, widgetId,
                    "Добавьте Google-аккаунт с календарём в настройках Android",
                )
            }
            when (settings.form) {
                WidgetForm.CALENDAR -> {
                    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
                    val anchor = anchorOf(settings, today)
                    val end = anchor.plusDays(settings.weeks * 7L - 1)
                    val events = repository.loadEvents(
                        DateRules.startOfDayMillis(anchor, zone),
                        DateRules.endOfDayExclusiveMillis(end, zone),
                    )
                    buildCalendarRemoteViews(
                        context = context,
                        widgetId = widgetId,
                        nowMillis = nowMillis,
                        zone = zone,
                        settings = settings,
                        events = events,
                        widgetHeightDp = widgetHeightDp,
                    )
                }
                WidgetForm.UPCOMING -> {
                    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
                    val end = DateRules.upcomingEnd(today, settings.upcomingWeeks)
                    val events = repository.loadEvents(
                        DateRules.startOfDayMillis(today, zone),
                        DateRules.endOfDayExclusiveMillis(end, zone),
                    )
                    buildAgendaRemoteViews(
                        context = context,
                        widgetId = widgetId,
                        nowMillis = nowMillis,
                        zone = zone,
                        settings = settings,
                        events = events,
                        widgetHeightDp = widgetHeightDp,
                    )
                }
            }
        } catch (_: CalendarPermissionException) {
            buildMessage(context, widgetId, "Откройте BSplan и разрешите доступ к Google Календарю")
        } catch (_: SecurityException) {
            buildMessage(context, widgetId, "Откройте BSplan и разрешите доступ к Google Календарю")
        } catch (e: Exception) {
            buildMessage(context, widgetId, "Не удалось обновить календарь. Откройте приложение")
        }
    }

    fun buildMessage(context: Context, widgetId: Int, message: String): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_message)
        rv.setTextViewText(R.id.widget_message_text, message)
        rv.setOnClickPendingIntent(
            R.id.widget_message_button,
            openAppPendingIntent(context, widgetId, 901) {},
        )
        rv.setOnClickPendingIntent(
            R.id.widget_message_root,
            openAppPendingIntent(context, widgetId, 900) {},
        )
        return rv
    }

    // ------------------------------------------------------------------------
    // Calendar form
    // ------------------------------------------------------------------------

    fun buildCalendarRemoteViews(
        context: Context,
        widgetId: Int,
        nowMillis: Long,
        zone: ZoneId,
        settings: WidgetSettings,
        events: List<CalendarEvent>,
        widgetHeightDp: Int = 700,
    ): RemoteViews {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val weeks = DateRules.normalizeWeeks(settings.weeks)
        val hideWeekends = settings.hideWeekends
        val anchor = anchorOf(settings, today)
        val end = anchor.plusDays(weeks * 7L - 1)
        val byDate = DateRules.eventsByDate(events, zone, anchor, end)
        val colors = WidgetColors(context)
        val rv = RemoteViews(context.packageName, R.layout.widget_calendar)

        rv.setTextViewText(R.id.widget_overline, DateRules.formatRangeOverline(anchor, end).uppercase(Locale("ru")))
        rv.setTextViewText(R.id.widget_range, DateRules.formatRangeTitle(anchor, end))
        rv.setTextViewText(
            R.id.widget_meta,
            "$weeks ${DateRules.weeksWord(weeks)} · ${if (hideWeekends) "пн–пт" else "пн–вс"}",
        )
        val shifted = anchor != DateRules.mondayOf(today)
        rv.setViewVisibility(R.id.widget_today, if (shifted) View.VISIBLE else View.GONE)

        rv.setOnClickPendingIntent(R.id.widget_settings, openAppPendingIntent(context, widgetId, 1) {
            putExtra(MainActivity.EXTRA_OPEN_SETTINGS, true)
        })
        rv.setOnClickPendingIntent(R.id.widget_add, openAppPendingIntent(context, widgetId, 2) {
            putExtra(MainActivity.EXTRA_NEW_EVENT_DATE, today.toString())
        })
        rv.setOnClickPendingIntent(R.id.widget_prev, broadcastPendingIntent(context, widgetId, 3, VidnoWidgetProvider.ACTION_PREV))
        rv.setOnClickPendingIntent(R.id.widget_next, broadcastPendingIntent(context, widgetId, 4, VidnoWidgetProvider.ACTION_NEXT))
        rv.setOnClickPendingIntent(R.id.widget_today, broadcastPendingIntent(context, widgetId, 5, VidnoWidgetProvider.ACTION_TODAY))

        val todayHiddenByWeekend = hideWeekends && today.dayOfWeek.value >= 6
        if (todayHiddenByWeekend) {
            rv.setViewVisibility(R.id.widget_weekend_note, View.VISIBLE)
            rv.setTextViewText(
                R.id.widget_weekend_note,
                "Сегодня, ${DateRules.weekdayShort(today.dayOfWeek)} ${DateRules.formatDateLong(today)}, " +
                    "скрыт как выходной · Показать",
            )
            rv.setOnClickPendingIntent(
                R.id.widget_weekend_note,
                broadcastPendingIntent(context, widgetId, 6, VidnoWidgetProvider.ACTION_SHOW_WEEKENDS),
            )
        } else {
            rv.setViewVisibility(R.id.widget_weekend_note, View.GONE)
        }

        for (index in 0..6) {
            val viewId = weekdayIds[index]
            val date = anchor.plusDays(index.toLong())
            val hidden = hideWeekends && index >= 5
            if (hidden) {
                rv.setViewVisibility(viewId, View.GONE)
            } else {
                rv.setViewVisibility(viewId, View.VISIBLE)
                rv.setTextViewText(viewId, DateRules.weekdayShort(date.dayOfWeek))
                val color = when {
                    date == today -> colors.accentText
                    index >= 5 -> colors.weekend
                    else -> colors.muted
                }
                rv.setTextColor(viewId, color)
            }
        }

        val capacity = eventCapacity(widgetHeightDp - if (todayHiddenByWeekend) 28 else 0, weeks)
        for (weekIndex in 0..3) {
            val slotId = weekSlotIds[weekIndex]
            if (weekIndex >= weeks) {
                rv.setViewVisibility(slotId, View.GONE)
                continue
            }
            rv.setViewVisibility(slotId, View.VISIBLE)
            // A host re-applies RemoteViews to the EXISTING view tree. addView
            // appends, so clear the slot first or every refresh stacks another
            // copy of the week (visible as duplicated day numbers on One UI).
            rv.removeAllViews(slotId)
            val weekRV = RemoteViews(context.packageName, R.layout.widget_week)
            for (column in 0..6) {
                val daySlotId = daySlotIds[column]
                if (hideWeekends && column >= 5) {
                    weekRV.setViewVisibility(daySlotId, View.GONE)
                    continue
                }
                weekRV.setViewVisibility(daySlotId, View.VISIBLE)
                weekRV.removeAllViews(daySlotId)
                val date = anchor.plusDays(weekIndex * 7L + column)
                val dayRV = RemoteViews(context.packageName, R.layout.widget_day)
                dayRV.setTextViewText(R.id.widget_day_num, date.dayOfMonth.toString())
                val isToday = date == today
                val isWeekend = column >= 5
                dayRV.setTextColor(
                    R.id.widget_day_num,
                    when {
                        isToday -> Color.WHITE
                        isWeekend -> colors.weekend
                        else -> colors.ink
                    },
                )
                if (isToday) {
                    dayRV.setInt(R.id.widget_day_root, "setBackgroundResource", R.drawable.widget_day_today)
                    dayRV.setInt(R.id.widget_day_num, "setBackgroundResource", R.drawable.widget_daynum_today)
                }
                dayRV.removeAllViews(R.id.widget_day_events)
                val dayEvents = byDate[date].orEmpty()
                if (dayEvents.isNotEmpty() && capacity >= 1) {
                    val show = if (dayEvents.size > capacity) {
                        dayEvents.take(capacity - 1)
                    } else dayEvents
                    val hiddenCount = dayEvents.size - show.size
                    show.forEach { event ->
                        dayRV.addView(
                            R.id.widget_day_events,
                            eventChip(context, event, weeks, colors),
                        )
                    }
                    if (hiddenCount > 0) {
                        val more = RemoteViews(context.packageName, R.layout.widget_event_more)
                        more.setTextViewText(R.id.widget_more_text, "+$hiddenCount")
                        dayRV.addView(R.id.widget_day_events, more)
                    }
                }
                dayRV.setOnClickPendingIntent(
                    R.id.widget_day_root,
                    openAppPendingIntent(context, widgetId, 10) {
                        data = Uri.parse("vidno://widget/$widgetId/day/$date")
                        putExtra(MainActivity.EXTRA_OPEN_DAY, date.toString())
                    },
                )
                weekRV.addView(daySlotId, dayRV)
            }
            rv.addView(slotId, weekRV)
        }
        return rv
    }

    private fun eventChip(
        context: Context,
        event: CalendarEvent,
        weeks: Int,
        colors: WidgetColors,
    ): RemoteViews {
        val layoutId = when (weeks) {
            2 -> R.layout.widget_event_chip_2
            4 -> R.layout.widget_event_chip_4
            else -> R.layout.widget_event_chip_3
        }
        val chip = RemoteViews(context.packageName, layoutId)
        chip.setTextViewText(R.id.widget_chip_title, event.title)
        chip.setTextColor(R.id.widget_chip_title, colors.ink)
        chip.setInt(R.id.widget_chip_bar, "setBackgroundColor", eventBarColor(context, event))
        return chip
    }

    /**
     * Conservative capacity estimate for a day cell. Chips have a bounded line
     * count per density, so the estimate can never hide an overflowing cell.
     * Zero means the widget is too short to show any event text safely.
     */
    fun eventCapacity(widgetHeightDp: Int, weeks: Int): Int {
        val w = DateRules.normalizeWeeks(weeks)
        val h = widgetHeightDp.coerceIn(240, 1400)
        // Status strip, top bar, range, meta, weekdays, paddings and 6dp gaps.
        val fixed = 132f + w * 6f
        val weekHeight = (h - fixed) / w
        val dayOverhead = when (w) { 2 -> 44f; 3 -> 41f; else -> 37f }
        val eventsHeight = (weekHeight - dayOverhead).coerceAtLeast(0f)
        val chipHeight = when (w) { 2 -> 32.5f; 3 -> 29.8f; else -> 16.0f }
        val gap = when (w) { 2 -> 2.5f; 3 -> 2.0f; else -> 1.3f }
        return ((eventsHeight + gap) / (chipHeight + gap)).toInt().coerceIn(0, 8)
    }

    // ------------------------------------------------------------------------
    // Upcoming form
    // ------------------------------------------------------------------------

    fun buildAgendaRemoteViews(
        context: Context,
        widgetId: Int,
        nowMillis: Long,
        zone: ZoneId,
        settings: WidgetSettings,
        events: List<CalendarEvent>,
        widgetHeightDp: Int = 700,
    ): RemoteViews {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val upcomingWeeks = DateRules.normalizeUpcomingWeeks(settings.upcomingWeeks)
        val end = DateRules.upcomingEnd(today, upcomingWeeks)
        val upcoming = DateRules.upcomingEvents(events, today, nowMillis, zone, upcomingWeeks)
        val byDate = DateRules.eventsByDate(upcoming, zone, today, end)
        val colors = WidgetColors(context)
        val rv = RemoteViews(context.packageName, R.layout.widget_agenda)

        rv.setTextViewText(R.id.widget_overline, DateRules.upcomingOverline(upcomingWeeks))
        rv.setTextViewText(R.id.widget_agenda_meta, DateRules.formatUpcomingMeta(today, upcoming.size, upcomingWeeks))
        rv.setOnClickPendingIntent(R.id.widget_settings, openAppPendingIntent(context, widgetId, 1) {
            putExtra(MainActivity.EXTRA_OPEN_SETTINGS, true)
        })
        rv.setOnClickPendingIntent(R.id.widget_add, openAppPendingIntent(context, widgetId, 2) {
            putExtra(MainActivity.EXTRA_NEW_EVENT_DATE, today.toString())
        })

        rv.removeAllViews(R.id.widget_rail)
        for (offset in 0..6) {
            val date = today.plusDays(offset.toLong())
            val rail = RemoteViews(context.packageName, R.layout.widget_rail_day)
            val isToday = date == today
            val isWeekend = date.dayOfWeek.value >= 6
            val hasEvents = !byDate[date].isNullOrEmpty()
            rail.setTextViewText(R.id.widget_rail_wd, DateRules.weekdayShort(date.dayOfWeek))
            rail.setTextViewText(R.id.widget_rail_num, date.dayOfMonth.toString())
            rail.setTextColor(
                R.id.widget_rail_wd,
                if (isToday) Color.WHITE else if (isWeekend) colors.weekend else colors.muted,
            )
            rail.setTextColor(
                R.id.widget_rail_num,
                if (isToday) Color.WHITE else if (isWeekend) colors.weekend else colors.ink,
            )
            if (isToday) {
                rail.setInt(R.id.widget_rail_root, "setBackgroundResource", R.drawable.widget_rail_today)
            }
            if (hasEvents) {
                rail.setViewVisibility(R.id.widget_rail_dot, View.VISIBLE)
                if (isToday) {
                    rail.setInt(R.id.widget_rail_dot, "setBackgroundResource", R.drawable.widget_dot_white)
                }
            } else {
                rail.setViewVisibility(R.id.widget_rail_dot, View.INVISIBLE)
            }
            rail.setOnClickPendingIntent(
                R.id.widget_rail_root,
                openAppPendingIntent(context, widgetId, 30) {
                    data = Uri.parse("vidno://widget/$widgetId/day/$date")
                    putExtra(MainActivity.EXTRA_OPEN_DAY, date.toString())
                },
            )
            rv.addView(R.id.widget_rail, rail)
        }

        rv.removeAllViews(R.id.widget_agenda_list)
        if (upcoming.isEmpty()) {
            val empty = RemoteViews(context.packageName, R.layout.widget_agenda_empty)
            empty.setTextViewText(R.id.widget_empty_title, DateRules.upcomingEmptyTitle(upcomingWeeks))
            empty.setTextViewText(
                R.id.widget_empty_text,
                "На ${DateRules.formatRangeShort(today, end)} событий нет.\nХорошее время, чтобы отдохнуть или добавить планы.",
            )
            rv.addView(R.id.widget_agenda_list, empty)
            return rv
        }

        // RemoteViews has no scrollable container. Fit as many day groups as the
        // host height allows and be explicit about what did not fit.
        val listHeight = (widgetHeightDp - 178f).coerceAtLeast(80f)
        val eventBudget = (listHeight - 26f).coerceAtLeast(54f)
        var used = 0f
        val shownOccurrences = HashSet<Pair<Long, Long>>()
        for (offset in 0 until upcomingWeeks * 7) {
            val date = today.plusDays(offset.toLong())
            val dayEvents = byDate[date].orEmpty()
            if (dayEvents.isEmpty()) continue
            if (used + 32f > eventBudget) break
            val cap = 6
            var rowsInGroup = 0
            val group = RemoteViews(context.packageName, R.layout.widget_agenda_group)
            val header = buildString {
                append(DateRules.relativeDayTitle(date, today))
                append(" · ")
                append(DateRules.formatUpcomingGroupDate(date, today))
            }
            group.setTextViewText(R.id.widget_group_header, header)
            group.setTextColor(R.id.widget_group_header, if (date == today) colors.accentText else colors.ink)
            for (event in dayEvents.take(cap)) {
                if (used + 32f + (rowsInGroup + 1) * 48f > eventBudget) break
                group.addView(R.id.widget_group_card, agendaRow(context, widgetId, event, zone, colors))
                shownOccurrences += event.id to event.startMillis
                rowsInGroup++
            }
            if (rowsInGroup == 0) break
            var groupMore = false
            if (rowsInGroup < dayEvents.size) {
                groupMore = true
                val remainingInDay = dayEvents.size - rowsInGroup
                val more = RemoteViews(context.packageName, R.layout.widget_group_more)
                more.setTextViewText(
                    R.id.widget_group_more_text,
                    "и ещё $remainingInDay ${DateRules.eventsWord(remainingInDay)}",
                )
                group.addView(R.id.widget_group_card, more)
            }
            used += 32f + rowsInGroup * 48f + if (groupMore) 24f else 0f
            rv.addView(R.id.widget_agenda_list, group)
            if (groupMore) break
            if (used + 32f > eventBudget) break
        }
        // A multi-day event is repeated on every occupied day, so count
        // distinct occurrences that never got a row (not raw rows and not
        // unique event ids, because recurring instances share an id).
        val remainingTotal = upcoming.count { (it.id to it.startMillis) !in shownOccurrences }
        val footer = RemoteViews(context.packageName, R.layout.widget_horizon_footer)
        if (remainingTotal > 0) {
            footer.setTextViewText(
                R.id.widget_horizon_text,
                "Ещё $remainingTotal ${DateRules.eventsWord(remainingTotal)} — откройте приложение",
            )
            footer.setTextColor(R.id.widget_horizon_text, colors.accentText)
        } else {
            footer.setTextViewText(
                R.id.widget_horizon_text,
                "Конец списка · ${DateRules.weekdayShort(end.dayOfWeek)}, ${DateRules.formatDateLong(end)}",
            )
        }
        rv.addView(R.id.widget_agenda_list, footer)
        return rv
    }

    private fun agendaRow(
        context: Context,
        widgetId: Int,
        event: CalendarEvent,
        zone: ZoneId,
        colors: WidgetColors,
    ): RemoteViews {
        val row = RemoteViews(context.packageName, R.layout.widget_agenda_row)
        val allDay = event.allDay
        row.setTextViewText(R.id.widget_row_time, if (allDay) "Весь день" else DateRules.formatTime(event.startMillis, zone))
        if (allDay) {
            row.setTextViewTextSize(R.id.widget_row_time, TypedValue.COMPLEX_UNIT_SP, 8.5f)
        }
        row.setTextColor(R.id.widget_row_time, eventInkColor(context, event))
        row.setTextViewText(R.id.widget_row_title, event.title)
        row.setTextColor(R.id.widget_row_title, colors.ink)
        row.setTextViewText(R.id.widget_row_sub, DateRules.eventSubtitle(event, zone))
        row.setTextColor(R.id.widget_row_sub, colors.muted)
        row.setInt(R.id.widget_row_bar, "setBackgroundColor", eventBarColor(context, event))
        row.setOnClickPendingIntent(
            R.id.widget_agenda_row_root,
            openAppPendingIntent(context, widgetId, 20) {
                data = Uri.parse("vidno://widget/$widgetId/event/${event.id}/${event.startMillis}")
                putExtra(MainActivity.EXTRA_OPEN_EVENT_ID, event.id)
                putExtra(MainActivity.EXTRA_OPEN_EVENT_START, event.startMillis)
            },
        )
        return row
    }

    // ------------------------------------------------------------------------
    // Colors / pending intents / helpers
    // ------------------------------------------------------------------------

    private fun anchorOf(settings: WidgetSettings, today: LocalDate): LocalDate =
        settings.anchorMondayEpochDay?.let { DateRules.mondayOf(LocalDate.ofEpochDay(it)) }
            ?: DateRules.mondayOf(today)

    private fun eventBarColor(context: Context, event: CalendarEvent): Int {
        val raw = event.colorArgb
        val safe = if (raw == 0) ContextCompat.getColor(context, R.color.widget_accent) else raw
        return if (isNight(context)) lighten(safe, .12f) else safe
    }

    private fun eventInkColor(context: Context, event: CalendarEvent): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(eventBarColor(context, event), hsl)
        if (isNight(context)) {
            hsl[1] = (hsl[1] * .72f).coerceIn(0f, .75f)
            hsl[2] = hsl[2].coerceAtLeast(.72f)
        } else {
            hsl[2] = hsl[2].coerceAtMost(.43f)
        }
        return ColorUtils.HSLToColor(hsl)
    }

    private fun isNight(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    private fun lighten(color: Int, amount: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * amount).roundToInt()
        val g = (Color.green(color) + (255 - Color.green(color)) * amount).roundToInt()
        val b = (Color.blue(color) + (255 - Color.blue(color)) * amount).roundToInt()
        return Color.rgb(r, g, b)
    }

    private fun openAppPendingIntent(
        context: Context,
        widgetId: Int,
        requestCode: Int,
        configure: Intent.() -> Unit,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            configure()
            if (data == null) data = Uri.parse("vidno://widget/$widgetId/code/$requestCode")
        }
        return PendingIntent.getActivity(
            context,
            widgetId * 10000 + requestCode,
            intent,
            PI_FLAGS,
        )
    }

    private fun broadcastPendingIntent(
        context: Context,
        widgetId: Int,
        requestCode: Int,
        action: String,
    ): PendingIntent {
        val intent = Intent(context, VidnoWidgetProvider::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            context,
            widgetId * 100 + requestCode,
            intent,
            PI_FLAGS,
        )
    }

    private class WidgetColors(context: Context) {
        private val res = context.resources
        val ink: Int = ContextCompat.getColor(context, R.color.widget_ink)
        val muted: Int = ContextCompat.getColor(context, R.color.widget_muted)
        val accent: Int = ContextCompat.getColor(context, R.color.widget_accent)
        val accentText: Int = ContextCompat.getColor(context, R.color.widget_accent_text)
        val weekend: Int = ContextCompat.getColor(context, R.color.widget_weekend)
    }
}
