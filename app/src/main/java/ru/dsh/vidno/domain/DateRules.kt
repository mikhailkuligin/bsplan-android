package ru.dsh.vidno.domain

import ru.dsh.vidno.data.CalendarEvent
import ru.dsh.vidno.data.EventDraft
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.TimeZone

/**
 * Pure date/time and Russian copy rules. No Android dependencies, so this is
 * directly covered by JVM unit tests.
 */
object DateRules {
    private val MONTHS_NOM = arrayOf(
        "январь", "февраль", "март", "апрель", "май", "июнь",
        "июль", "август", "сентябрь", "октябрь", "ноябрь", "декабрь",
    )
    private val MONTHS_GEN = arrayOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря",
    )
    private val MONTHS_SHORT = arrayOf(
        "янв", "фев", "мар", "апр", "мая", "июн",
        "июл", "авг", "сен", "окт", "ноя", "дек",
    )
    private val WEEKDAYS_SHORT = arrayOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")
    private val WEEKDAYS_FULL = arrayOf(
        "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье",
    )
    private val WEEKDAYS_FULL_LOW = arrayOf(
        "понедельник", "вторник", "среда", "четверг", "пятница", "суббота", "воскресенье",
    )

    const val DEFAULT_WEEKS = 3
    const val MIN_WEEKS = 2
    const val MAX_WEEKS = 4
    const val UPCOMING_DEFAULT_WEEKS = 1
    const val UPCOMING_MIN_WEEKS = 1
    const val UPCOMING_MAX_WEEKS = 3
    const val HORIZON_DAYS = 7L

    fun normalizeWeeks(value: Int): Int = value.coerceIn(MIN_WEEKS, MAX_WEEKS)
    fun normalizeUpcomingWeeks(value: Int): Int = value.coerceIn(UPCOMING_MIN_WEEKS, UPCOMING_MAX_WEEKS)

    fun mondayOf(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun weekColumnDays(hideWeekends: Boolean): List<DayOfWeek> =
        DayOfWeek.entries.take(if (hideWeekends) 5 else 7)

    /**
     * A list of week rows, each containing exactly 5 or 7 dates. The first
     * column is always Monday, even when the caller passes a non-Monday anchor.
     */
    fun weeksFor(anchor: LocalDate, weeks: Int, hideWeekends: Boolean): List<List<LocalDate>> {
        val monday = mondayOf(anchor)
        val count = normalizeWeeks(weeks)
        return (0 until count).map { week ->
            weekColumnDays(hideWeekends).map { day ->
                monday.plusWeeks(week.toLong()).plusDays((day.value - 1).toLong())
            }
        }
    }

    fun addWeeks(anchor: LocalDate, deltaWeeks: Int, weeks: Int): LocalDate {
        val step = normalizeWeeks(weeks)
        return mondayOf(anchor).plusWeeks(deltaWeeks.toLong() * step)
    }

    fun plural(n: Int, one: String, few: String, many: String): String {
        val m10 = n % 10
        val m100 = n % 100
        return when {
            m10 == 1 && m100 != 11 -> one
            m10 in 2..4 && (m100 < 12 || m100 > 14) -> few
            else -> many
        }
    }

    fun weeksWord(n: Int): String = plural(n, "неделя", "недели", "недель")
    fun eventsWord(n: Int): String = plural(n, "событие", "события", "событий")
    fun daysWord(n: Int): String = plural(n, "день", "дня", "дней")
    fun eventsCountLabel(n: Int): String = "$n ${eventsWord(n)}"

    fun monthNominal(month: Int): String = MONTHS_NOM[month - 1]
    fun monthGenitive(month: Int): String = MONTHS_GEN[month - 1]
    fun monthShort(month: Int): String = MONTHS_SHORT[month - 1]
    fun weekdayShort(day: DayOfWeek): String = WEEKDAYS_SHORT[day.value - 1]
    fun weekdayFull(day: DayOfWeek): String = WEEKDAYS_FULL[day.value - 1]
    fun weekdayFullLower(day: DayOfWeek): String = WEEKDAYS_FULL_LOW[day.value - 1]

    fun formatRangeOverline(start: LocalDate, end: LocalDate): String {
        val y1 = start.year
        val y2 = end.year
        val m1 = start.monthValue
        val m2 = end.monthValue
        return when {
            y1 == y2 && m1 == m2 -> "${MONTHS_NOM[m1 - 1]} $y1"
            y1 == y2 -> "${MONTHS_NOM[m1 - 1]} — ${MONTHS_NOM[m2 - 1]} $y1"
            else -> "${MONTHS_NOM[m1 - 1]} $y1 — ${MONTHS_NOM[m2 - 1]} $y2"
        }
    }

    fun formatRangeTitle(start: LocalDate, end: LocalDate): String {
        return if (start.year == end.year && start.month == end.month) {
            if (start == end) "${start.dayOfMonth} ${MONTHS_GEN[start.monthValue - 1]}"
            else "${start.dayOfMonth}–${end.dayOfMonth} ${MONTHS_GEN[start.monthValue - 1]}"
        } else {
            "${start.dayOfMonth} ${MONTHS_SHORT[start.monthValue - 1]} — " +
                "${end.dayOfMonth} ${MONTHS_SHORT[end.monthValue - 1]}"
        }
    }

    fun formatRangeShort(start: LocalDate, end: LocalDate): String {
        return if (start.year == end.year && start.month == end.month) {
            "${start.dayOfMonth}–${end.dayOfMonth} ${MONTHS_GEN[start.monthValue - 1]}"
        } else {
            "${start.dayOfMonth} ${MONTHS_SHORT[start.monthValue - 1]} — " +
                "${end.dayOfMonth} ${MONTHS_SHORT[end.monthValue - 1]}"
        }
    }

    fun formatDateLong(date: LocalDate): String =
        "${date.dayOfMonth} ${MONTHS_GEN[date.monthValue - 1]}"

    fun formatDateWithWeekday(date: LocalDate): String =
        "${weekdayShort(date.dayOfWeek)}, ${formatDateLong(date)}"

    fun formatDateWithWeekdayFull(date: LocalDate): String =
        "${weekdayFull(date.dayOfWeek)}, ${formatDateLong(date)}"

    fun formatUpcomingGroupDate(date: LocalDate, today: LocalDate): String =
        if (date == today || date == today.plusDays(1)) formatDateWithWeekday(date)
        else formatDateLong(date)

    fun relativeDayTitle(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Сегодня"
        today.plusDays(1) -> "Завтра"
        else -> weekdayFull(date.dayOfWeek)
    }

    fun formatUpcomingMeta(today: LocalDate, count: Int, weeks: Int = UPCOMING_DEFAULT_WEEKS): String =
        "${formatRangeShort(today, upcomingEnd(today, weeks))} · ${eventsCountLabel(count)}"

    fun upcomingOverline(weeks: Int = UPCOMING_DEFAULT_WEEKS): String =
        when (normalizeUpcomingWeeks(weeks)) {
            1 -> "БЛИЖАЙШАЯ НЕДЕЛЯ"
            2 -> "БЛИЖАЙШИЕ 2 НЕДЕЛИ"
            else -> "БЛИЖАЙШИЕ 3 НЕДЕЛИ"
        }

    fun upcomingEmptyTitle(weeks: Int = UPCOMING_DEFAULT_WEEKS): String =
        when (normalizeUpcomingWeeks(weeks)) {
            1 -> "Неделя свободна"
            2 -> "Две недели свободны"
            else -> "Три недели свободны"
        }

    fun dayAriaLabel(date: LocalDate, eventCount: Int): String {
        val countText = if (eventCount == 0) "событий нет" else eventsCountLabel(eventCount)
        return "${weekdayFull(date.dayOfWeek)}, ${formatDateLong(date)}. $countText. " +
            "Открыть список дел на день."
    }

    fun upcomingEnd(today: LocalDate, weeks: Int = UPCOMING_DEFAULT_WEEKS): LocalDate =
        today.plusDays(normalizeUpcomingWeeks(weeks) * 7L - 1)

    /**
     * All-day events are stored at UTC midnight by CalendarContract. Timed
     * events use the device's current zone.
     */
    fun eventDate(event: CalendarEvent, zone: ZoneId): LocalDate =
        if (event.allDay) Instant.ofEpochMilli(event.startMillis).atZone(ZoneOffset.UTC).toLocalDate()
        else Instant.ofEpochMilli(event.startMillis).atZone(zone).toLocalDate()

    /**
     * Last local day the event occupies. CalendarProvider stores events as a
     * half-open interval, so the inclusive end is the date of endMillis - 1.
     * Multi-day all-day events use UTC dates, timed events use the given zone.
     */
    fun eventLastDate(event: CalendarEvent, zone: ZoneId): LocalDate {
        val start = eventDate(event, zone)
        if (event.endMillis <= event.startMillis) return start
        val last = if (event.allDay) {
            Instant.ofEpochMilli(event.endMillis - 1).atZone(ZoneOffset.UTC).toLocalDate()
        } else {
            Instant.ofEpochMilli(event.endMillis - 1).atZone(zone).toLocalDate()
        }
        return if (last.isBefore(start)) start else last
    }

    fun sortEvents(events: List<CalendarEvent>): List<CalendarEvent> {
        val comparator = compareBy<CalendarEvent> { if (it.allDay) 0 else 1 }
            .thenBy { it.startMillis }
            .thenBy { it.title.lowercase(Locale("ru")) }
        return events.sortedWith(comparator)
    }

    /**
     * Every event is repeated on every day it occupies (including both ends of
     * a multi-day event). Bounds keep the expansion small for calendar widgets.
     */
    fun eventsByDate(
        events: List<CalendarEvent>,
        zone: ZoneId,
        from: LocalDate? = null,
        to: LocalDate? = null,
    ): Map<LocalDate, List<CalendarEvent>> {
        if (events.isEmpty()) return emptyMap()
        val firstBound = from ?: events.minOf { eventDate(it, zone) }
        val lastBound = to ?: events.maxOf { eventLastDate(it, zone) }
        if (lastBound.isBefore(firstBound)) return emptyMap()
        val result = HashMap<LocalDate, MutableList<CalendarEvent>>()
        for (event in events) {
            val firstDay = maxOf(firstBound, eventDate(event, zone))
            val lastDay = minOf(lastBound, eventLastDate(event, zone))
            if (lastDay.isBefore(firstDay)) continue
            var day = firstDay
            while (!day.isAfter(lastDay)) {
                result.getOrPut(day) { mutableListOf() }.add(event)
                day = day.plusDays(1)
            }
        }
        return result.mapValues { sortEvents(it.value) }
    }

    /** Events occupying the given day, including multi-day events started earlier. */
    fun eventsOnDate(events: List<CalendarEvent>, date: LocalDate, zone: ZoneId): List<CalendarEvent> =
        sortEvents(
            events.filter { event ->
                !eventLastDate(event, zone).isBefore(date) && !eventDate(event, zone).isAfter(date)
            },
        )

    fun calendarWeekRange(anchor: LocalDate, weeks: Int): Pair<LocalDate, LocalDate> {
        val start = mondayOf(anchor)
        return start to start.plusDays(normalizeWeeks(weeks) * 7L - 1)
    }

    /**
     * Horizon: [now; end of (today + 6)]. Timed events are kept while they
     * still overlap the horizon (so an ongoing overnight event remains
     * visible), all-day events by their occupying calendar dates.
     */
    fun upcomingEvents(
        events: List<CalendarEvent>,
        today: LocalDate,
        nowMillis: Long,
        zone: ZoneId,
        weeks: Int = UPCOMING_DEFAULT_WEEKS,
    ): List<CalendarEvent> {
        val end = upcomingEnd(today, weeks)
        val horizonEndExclusive = endOfDayExclusiveMillis(end, zone)
        val filtered = events.filter { event ->
            if (event.allDay) {
                !eventLastDate(event, zone).isBefore(today) && !eventDate(event, zone).isAfter(end)
            } else {
                event.endMillis > nowMillis && event.startMillis < horizonEndExclusive
            }
        }
        return filtered.sortedWith(
            compareBy<CalendarEvent> {
                val start = eventDate(it, zone)
                if (start.isBefore(today)) today else start
            }
                .thenBy { if (it.allDay) 0 else 1 }
                .thenBy { it.startMillis }
                .thenBy { it.title.lowercase(Locale("ru")) },
        )
    }

    fun startOfDayMillis(date: LocalDate, zone: ZoneId): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    fun endOfDayExclusiveMillis(date: LocalDate, zone: ZoneId): Long =
        date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    fun allDayStartMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    fun allDayEndExclusiveMillis(dateExclusive: LocalDate): Long =
        dateExclusive.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    fun formatTime(millis: Long, zone: ZoneId): String {
        val dt = Instant.ofEpochMilli(millis).atZone(zone)
        return "%02d:%02d".format(dt.hour, dt.minute)
    }

    fun formatEventTimeRange(event: CalendarEvent, zone: ZoneId): String {
        if (event.allDay) return "Весь день"
        val start = Instant.ofEpochMilli(event.startMillis).atZone(zone)
        val end = Instant.ofEpochMilli(event.endMillis).atZone(zone)
        val duration = Duration.between(start, end).toMinutes().coerceAtLeast(0)
        val base = "%02d:%02d–%02d:%02d · %s".format(
            start.hour, start.minute, end.hour, end.minute, durationLabel(duration),
        )
        val last = eventLastDate(event, zone)
        return if (last == eventDate(event, zone)) base else "$base · до ${formatDateLong(last)}"
    }

    /** Date line for the event detail sheet; shows the full range for multi-day events. */
    fun formatEventDateRange(event: CalendarEvent, zone: ZoneId): String {
        val start = eventDate(event, zone)
        val last = eventLastDate(event, zone)
        return if (start == last) formatDateWithWeekdayFull(start)
        else "${formatDateWithWeekdayFull(start)} — ${formatDateWithWeekdayFull(last)}"
    }

    /**
     * Move an event to another calendar day while keeping its time of day and
     * duration. All-day multi-day events keep their number of days, timed
     * events keep their exact duration.
     */
    fun moveEventToDate(event: CalendarEvent, newDate: LocalDate, zone: ZoneId): EventDraft {
        if (event.allDay) {
            val spanDays = ChronoUnit.DAYS.between(eventDate(event, zone), eventLastDate(event, zone))
                .coerceAtLeast(0) + 1
            return EventDraft(
                title = event.title,
                startMillis = allDayStartMillis(newDate),
                endMillis = allDayEndExclusiveMillis(newDate.plusDays(spanDays)),
                allDay = true,
                location = event.location,
                description = event.description,
                calendarId = event.calendarId,
            )
        }
        val startTime = Instant.ofEpochMilli(event.startMillis).atZone(zone).toLocalTime()
        val newStart = LocalDateTime.of(newDate, startTime).atZone(zone).toInstant().toEpochMilli()
        return EventDraft(
            title = event.title,
            startMillis = newStart,
            endMillis = newStart + (event.endMillis - event.startMillis),
            allDay = false,
            location = event.location,
            description = event.description,
            calendarId = event.calendarId,
        )
    }

    /** The one-line subtitle for agenda rows: place plus duration, or note/calendar. */
    fun eventSubtitle(event: CalendarEvent, zone: ZoneId): String {
        val loc = event.location?.trim().orEmpty()
        val minutes = Duration.between(
            Instant.ofEpochMilli(event.startMillis),
            Instant.ofEpochMilli(event.endMillis),
        ).toMinutes().coerceAtLeast(0)
        val dur = if (event.allDay) "" else durationLabel(minutes)
        return when {
            loc.isNotEmpty() -> if (dur.isNotEmpty()) "$loc · $dur" else loc
            !event.description.isNullOrBlank() ->
                event.description.lineSequence().firstOrNull()?.trim().orEmpty().ifEmpty { event.calendarName }
            else -> event.calendarName
        }
    }

    fun durationLabel(minutes: Long): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0L -> "$m мин"
            m == 0L -> "$h ч"
            else -> "$h ч $m мин"
        }
    }

    fun formatSyncTime(millis: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(millis).atZone(zone).let { "%02d:%02d".format(it.hour, it.minute) }

    /** The device time zone with a defensive fallback if it is unavailable. */
    fun systemZone(): ZoneId = try {
        TimeZone.getDefault().toZoneId()
    } catch (_: Exception) {
        ZoneId.systemDefault()
    }
}
