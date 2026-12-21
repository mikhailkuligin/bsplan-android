package ru.dsh.vidno.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dsh.vidno.Fixtures
import ru.dsh.vidno.data.CalendarEvent
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class DateRulesTest {

    @Test
    fun mondayOfAlwaysReturnsMonday() {
        assertEquals(LocalDate.parse("2026-12-21"), DateRules.mondayOf(LocalDate.parse("2026-12-21")))
        assertEquals(LocalDate.parse("2026-12-21"), DateRules.mondayOf(LocalDate.parse("2026-12-24")))
        assertEquals(LocalDate.parse("2026-12-21"), DateRules.mondayOf(LocalDate.parse("2026-12-26")))
        assertEquals(LocalDate.parse("2026-12-21"), DateRules.mondayOf(LocalDate.parse("2026-12-27")))
        assertEquals(LocalDate.parse("2026-12-28"), DateRules.mondayOf(LocalDate.parse("2026-12-28")))
        assertEquals(DayOfWeek.MONDAY, DateRules.mondayOf(LocalDate.parse("2027-01-07")).dayOfWeek)
    }

    @Test
    fun fullWeeksStartOnMondayAndEndOnSunday() {
        val weeks = DateRules.weeksFor(LocalDate.parse("2026-12-24"), 3, false)
        assertEquals(3, weeks.size)
        assertTrue(weeks.all { it.size == 7 && it.first().dayOfWeek == DayOfWeek.MONDAY && it.last().dayOfWeek == DayOfWeek.SUNDAY })
        assertEquals(LocalDate.parse("2026-12-21"), weeks.first().first())
        assertEquals(LocalDate.parse("2027-01-10"), weeks.last().last())
        assertEquals(LocalDate.parse("2026-12-28"), weeks[1].first())
        assertEquals(LocalDate.parse("2027-01-04"), weeks[2].first())
    }

    @Test
    fun weekCountIsTwoThreeOrFourAndClamped() {
        val anchor = Fixtures.today
        assertEquals(listOf(14, 21, 28), listOf(2, 3, 4).map { DateRules.weeksFor(anchor, it, false).sumOf { w -> w.size } })
        assertEquals(14, DateRules.weeksFor(anchor, 0, false).sumOf { it.size })
        assertEquals(28, DateRules.weeksFor(anchor, 99, false).sumOf { it.size })
    }

    @Test
    fun hiddenWeekendsProduceFiveColumnsPerWeek() {
        val weeks = DateRules.weeksFor(Fixtures.today, 4, true)
        assertEquals(4, weeks.size)
        assertTrue(weeks.all { it.size == 5 })
        assertEquals(DayOfWeek.MONDAY, weeks.first().first().dayOfWeek)
        assertEquals(DayOfWeek.FRIDAY, weeks.first().last().dayOfWeek)
        assertTrue(weeks.flatten().none { it.dayOfWeek == DayOfWeek.SATURDAY || it.dayOfWeek == DayOfWeek.SUNDAY })
    }

    @Test
    fun addWeeksMovesBySelectedWeekCountAndKeepsMonday() {
        val anchor = Fixtures.today
        assertEquals(LocalDate.parse("2027-01-11"), DateRules.addWeeks(anchor, 1, 3))
        assertEquals(LocalDate.parse("2026-11-30"), DateRules.addWeeks(anchor, -1, 3))
        assertEquals(LocalDate.parse("2027-01-04"), DateRules.addWeeks(anchor, 1, 2))
        assertEquals(LocalDate.parse("2027-01-18"), DateRules.addWeeks(anchor, 1, 4))
        assertEquals(DayOfWeek.MONDAY, DateRules.addWeeks(anchor, 7, 2).dayOfWeek)
    }

    @Test
    fun russianRangeTitles() {
        assertEquals(
            "декабрь 2026 — январь 2027",
            DateRules.formatRangeOverline(LocalDate.parse("2026-12-21"), LocalDate.parse("2027-01-10")),
        )
        assertEquals(
            "декабрь 2026",
            DateRules.formatRangeOverline(LocalDate.parse("2026-12-07"), LocalDate.parse("2026-12-27")),
        )
        assertEquals(
            "21 дек — 10 янв",
            DateRules.formatRangeTitle(LocalDate.parse("2026-12-21"), LocalDate.parse("2027-01-10")),
        )
        assertEquals(
            "21–27 декабря",
            DateRules.formatRangeTitle(LocalDate.parse("2026-12-21"), LocalDate.parse("2026-12-27")),
        )
        assertEquals(
            "21–27 декабря",
            DateRules.formatRangeShort(LocalDate.parse("2026-12-21"), LocalDate.parse("2026-12-27")),
        )
    }

    @Test
    fun pluralRulesForRussianCounts() {
        assertEquals("1 событие", DateRules.eventsCountLabel(1))
        assertEquals("2 события", DateRules.eventsCountLabel(2))
        assertEquals("5 событий", DateRules.eventsCountLabel(5))
        assertEquals("11 событий", DateRules.eventsCountLabel(11))
        assertEquals("12 событий", DateRules.eventsCountLabel(12))
        assertEquals("21 событие", DateRules.eventsCountLabel(21))
        assertEquals("неделя", DateRules.weeksWord(1))
        assertEquals("недели", DateRules.weeksWord(2))
        assertEquals("недель", DateRules.weeksWord(5))
        assertEquals("день", DateRules.daysWord(21))
        assertEquals("21 день", "${21} ${DateRules.daysWord(21)}")
        assertEquals("дня", DateRules.daysWord(22))
        assertEquals("дней", DateRules.daysWord(25))
        assertEquals("14 дней", "${14} ${DateRules.daysWord(14)}")
    }

    @Test
    fun upcomingHorizonUsesNowAndEndsOnSeventhDay() {
        val events = Fixtures.events()
        val upcoming = DateRules.upcomingEvents(events, Fixtures.today, Fixtures.nowMillis(), Fixtures.MSK)
        assertEquals(12, upcoming.size)
        assertFalse(upcoming.any { it.title == "Зарядка" }) // 08:00 already passed
        assertFalse(upcoming.any { it.title == "Планирование недели" && it.startMillis < Fixtures.nowMillis() })
        assertTrue(upcoming.any { it.title == "Английский язык" }) // starts at 17:00
        assertTrue(upcoming.any { it.title == "Обед у родителей" })
        assertFalse(upcoming.any { it.title == "Планирование недели" && DateRules.eventDate(it, Fixtures.MSK) == LocalDate.parse("2026-12-28") })
        val day23 = upcoming.filter { DateRules.eventDate(it, Fixtures.MSK) == LocalDate.parse("2026-12-23") }
        assertTrue(day23.first().allDay) // all-day events lead their own day
        assertEquals(LocalDate.parse("2026-12-21"), DateRules.eventDate(upcoming.first(), Fixtures.MSK))
        assertEquals(
            upcoming.map { DateRules.eventDate(it, Fixtures.MSK) },
            upcoming.map { DateRules.eventDate(it, Fixtures.MSK) }.sorted(),
        )
        assertEquals(LocalDate.parse("2026-12-27"), DateRules.upcomingEnd(Fixtures.today))
        assertEquals("21–27 декабря · 12 событий", DateRules.formatUpcomingMeta(Fixtures.today, upcoming.size))
    }

    @Test
    fun upcomingKeepsAllDayTodayOngoingEventsAndStartingNowButExcludesEndedOnes() {
        val allDayToday = CalendarEvent(
            1, 1, "Сегодня весь день", DateRules.allDayStartMillis(Fixtures.today),
            DateRules.allDayEndExclusiveMillis(Fixtures.today.plusDays(1)), true, "Работа", 0xFF2E66EB.toInt(),
            null, null, null, "demo@gmail.com",
        )
        val ended = CalendarEvent(
            2, 1, "Уже прошло", Fixtures.nowMillis() - 61_000, Fixtures.nowMillis() - 1_000, false, "Работа",
            0xFF2E66EB.toInt(), null, null, null, "demo@gmail.com",
        )
        val ongoing = ended.copy(id = 3, title = "Идёт сейчас", endMillis = Fixtures.nowMillis() + 60_000)
        val startNow = ended.copy(
            id = 4, title = "Начинается сейчас",
            startMillis = Fixtures.nowMillis(), endMillis = Fixtures.nowMillis() + 60_000,
        )
        val out = DateRules.upcomingEvents(
            listOf(ended, startNow, ongoing, allDayToday), Fixtures.today, Fixtures.nowMillis(), Fixtures.MSK,
        )
        assertEquals(listOf("Сегодня весь день", "Идёт сейчас", "Начинается сейчас"), out.map { it.title })
    }

    @Test
    fun allDayDateIsTakenInUtcEvenForNegativeOffsets() {
        val event = Fixtures.events().first { it.allDay }
        assertEquals(LocalDate.parse("2026-12-23"), DateRules.eventDate(event, ZoneOffset.ofHours(-10)))
        assertEquals(LocalDate.parse("2026-12-23"), DateRules.eventDate(event, Fixtures.MSK))
    }

    @Test
    fun timedDateUsesRequestedZone() {
        val event = Fixtures.events().first { it.title == "Английский язык" } // 17:00 MSK on Dec 21
        assertEquals(LocalDate.parse("2026-12-21"), DateRules.eventDate(event, Fixtures.MSK))
        assertEquals(LocalDate.parse("2026-12-21"), DateRules.eventDate(event, ZoneOffset.ofHours(-1)))
    }

    @Test
    fun rangeBoundariesAndPluralDays() {
        val (start, end) = DateRules.calendarWeekRange(Fixtures.today, 3)
        assertEquals(LocalDate.parse("2026-12-21"), start)
        assertEquals(LocalDate.parse("2027-01-10"), end)
        assertEquals("21 декабря", DateRules.formatDateLong(Fixtures.today))
        assertEquals("пн, 21 декабря", DateRules.formatDateWithWeekday(Fixtures.today))
        assertEquals("Понедельник, 21 декабря", DateRules.formatDateWithWeekdayFull(Fixtures.today))
        assertEquals("Сегодня", DateRules.relativeDayTitle(Fixtures.today, Fixtures.today))
        assertEquals("Завтра", DateRules.relativeDayTitle(Fixtures.today.plusDays(1), Fixtures.today))
        assertEquals("Среда", DateRules.relativeDayTitle(Fixtures.today.plusDays(2), Fixtures.today))
    }

    @Test
    fun eventTimeAndDurationLabels() {
        val ev = Fixtures.events().first { it.title == "Английский язык" }
        assertEquals("17:00–18:00 · 1 ч", DateRules.formatEventTimeRange(ev, Fixtures.MSK))
        assertEquals("Онлайн · 1 ч", DateRules.eventSubtitle(ev, Fixtures.MSK))
        assertEquals("Весь день", DateRules.formatEventTimeRange(Fixtures.events().first { it.allDay }, Fixtures.MSK))
        assertEquals("30 мин", DateRules.durationLabel(30))
        assertEquals("1 ч 15 мин", DateRules.durationLabel(75))
    }

    @Test
    fun multiDayAllDayEventOccupiesEveryDayAndAppearsInUpcoming() {
        val first = LocalDate.parse("2026-12-23")
        val endExclusive = LocalDate.parse("2026-12-26")
        val trip = CalendarEvent(
            id = 700, calendarId = 1, title = "Конференция",
            startMillis = DateRules.allDayStartMillis(first),
            endMillis = DateRules.allDayEndExclusiveMillis(endExclusive),
            allDay = true, calendarName = "Работа", colorArgb = 0xFF2E66EB.toInt(),
            location = null, description = null, rrule = null, accountName = "demo@gmail.com",
        )
        assertEquals(LocalDate.parse("2026-12-25"), DateRules.eventLastDate(trip, Fixtures.MSK))
        val map = DateRules.eventsByDate(
            listOf(trip), Fixtures.MSK,
            LocalDate.parse("2026-12-21"), LocalDate.parse("2026-12-27"),
        )
        assertEquals(listOf(23, 24, 25), map.keys.sorted().map { it.dayOfMonth })
        assertTrue(map.values.all { it == listOf(trip) })
        assertEquals(listOf(trip), DateRules.eventsOnDate(listOf(trip), LocalDate.parse("2026-12-24"), Fixtures.MSK))
        assertTrue(DateRules.eventsOnDate(listOf(trip), LocalDate.parse("2026-12-26"), Fixtures.MSK).isEmpty())

        val clipped = DateRules.eventsByDate(
            listOf(trip), Fixtures.MSK,
            LocalDate.parse("2026-12-24"), LocalDate.parse("2026-12-27"),
        )
        assertEquals(listOf(24, 25), clipped.keys.sorted().map { it.dayOfMonth })
        assertEquals(
            listOf(trip),
            DateRules.upcomingEvents(listOf(trip), LocalDate.parse("2026-12-24"), Fixtures.nowMillis(), Fixtures.MSK),
        )
    }

    @Test
    fun overnightTimedEventIsVisibleOnBothDaysAndWhileOngoing() {
        val start = LocalDate.parse("2026-12-24").atTime(23, 0).atZone(Fixtures.MSK).toInstant().toEpochMilli()
        val end = LocalDate.parse("2026-12-25").atTime(1, 30).atZone(Fixtures.MSK).toInstant().toEpochMilli()
        val overnight = CalendarEvent(
            id = 701, calendarId = 1, title = "Ночной перелёт",
            startMillis = start, endMillis = end, allDay = false,
            calendarName = "Работа", colorArgb = 0xFF2E66EB.toInt(),
            location = "Аэропорт", description = null, rrule = null, accountName = "demo@gmail.com",
        )
        assertEquals(LocalDate.parse("2026-12-24"), DateRules.eventDate(overnight, Fixtures.MSK))
        assertEquals(LocalDate.parse("2026-12-25"), DateRules.eventLastDate(overnight, Fixtures.MSK))
        assertTrue(DateRules.eventsOnDate(listOf(overnight), LocalDate.parse("2026-12-24"), Fixtures.MSK).contains(overnight))
        assertTrue(DateRules.eventsOnDate(listOf(overnight), LocalDate.parse("2026-12-25"), Fixtures.MSK).contains(overnight))
        assertTrue(DateRules.eventsOnDate(listOf(overnight), LocalDate.parse("2026-12-26"), Fixtures.MSK).isEmpty())

        // An overnight event is still upcoming during its second day.
        assertTrue(
            DateRules.upcomingEvents(
                listOf(overnight), LocalDate.parse("2026-12-24"), start + 30 * 60_000, Fixtures.MSK,
            ).contains(overnight),
        )
        assertTrue(
            DateRules.upcomingEvents(
                listOf(overnight), LocalDate.parse("2026-12-25"), end - 60_000, Fixtures.MSK,
            ).contains(overnight),
        )
        assertTrue(
            DateRules.upcomingEvents(
                listOf(overnight), LocalDate.parse("2026-12-25"), end + 1, Fixtures.MSK,
            ).isEmpty(),
        )
        assertEquals("23:00–01:30 · 2 ч 30 мин · до 25 декабря", DateRules.formatEventTimeRange(overnight, Fixtures.MSK))
        assertTrue(DateRules.formatEventDateRange(overnight, Fixtures.MSK).contains("24 декабря"))
        assertTrue(DateRules.formatEventDateRange(overnight, Fixtures.MSK).contains("25 декабря"))
    }

    @Test
    fun moveEventToDateKeepsTimedEventsTimeAndDuration() {
        val original = Fixtures.events().first { it.title == "Английский язык" }
        val draft = DateRules.moveEventToDate(original, LocalDate.parse("2027-01-05"), Fixtures.MSK)
        assertFalse(draft.allDay)
        assertEquals(3L, draft.calendarId)
        assertEquals(original.title, draft.title)
        assertEquals(original.location, draft.location)
        assertEquals(original.description, draft.description)
        assertEquals(
            LocalDateTime.of(2027, 1, 5, 17, 0),
            Instant.ofEpochMilli(draft.startMillis).atZone(Fixtures.MSK).toLocalDateTime(),
        )
        assertEquals(60 * 60_000L, draft.endMillis - draft.startMillis)
    }

    @Test
    fun moveEventToDateKeepsMultiDayAllDaySpan() {
        val first = LocalDate.parse("2026-12-23")
        val trip = CalendarEvent(
            id = 710, calendarId = 1, title = "Конференция",
            startMillis = DateRules.allDayStartMillis(first),
            endMillis = DateRules.allDayEndExclusiveMillis(first.plusDays(3)),
            allDay = true, calendarName = "Работа", colorArgb = 0xFF2E66EB.toInt(),
            location = "Отель", description = "Билеты в почте", rrule = null, accountName = "demo@gmail.com",
        )
        val target = LocalDate.parse("2027-01-11")
        val draft = DateRules.moveEventToDate(trip, target, Fixtures.MSK)
        assertTrue(draft.allDay)
        assertEquals(DateRules.allDayStartMillis(target), draft.startMillis)
        assertEquals(DateRules.allDayEndExclusiveMillis(target.plusDays(3)), draft.endMillis)
        assertEquals(trip.location, draft.location)
        assertEquals(trip.description, draft.description)
    }

    @Test
    fun upcomingHorizonCanBeOneTwoOrThreeWeeks() {
        val events = Fixtures.events()
        assertEquals(LocalDate.parse("2026-12-27"), DateRules.upcomingEnd(Fixtures.today, 1))
        assertEquals(LocalDate.parse("2027-01-03"), DateRules.upcomingEnd(Fixtures.today, 2))
        assertEquals(LocalDate.parse("2027-01-10"), DateRules.upcomingEnd(Fixtures.today, 3))
        assertEquals(12, DateRules.upcomingEvents(events, Fixtures.today, Fixtures.nowMillis(), Fixtures.MSK, 1).size)
        assertEquals(13, DateRules.upcomingEvents(events, Fixtures.today, Fixtures.nowMillis(), Fixtures.MSK, 2).size)
        assertEquals(16, DateRules.upcomingEvents(events, Fixtures.today, Fixtures.nowMillis(), Fixtures.MSK, 3).size)
        assertEquals("21–27 декабря · 12 событий", DateRules.formatUpcomingMeta(Fixtures.today, 12, 1))
        assertEquals("21 дек — 3 янв · 13 событий", DateRules.formatUpcomingMeta(Fixtures.today, 13, 2))
        assertEquals("21 дек — 10 янв · 16 событий", DateRules.formatUpcomingMeta(Fixtures.today, 16, 3))
        assertEquals("БЛИЖАЙШИЕ 2 НЕДЕЛИ", DateRules.upcomingOverline(2))
        assertEquals("Две недели свободны", DateRules.upcomingEmptyTitle(2))
        assertEquals("Три недели свободны", DateRules.upcomingEmptyTitle(3))
        assertTrue(
            DateRules.upcomingEvents(events, Fixtures.today, Fixtures.nowMillis(), Fixtures.MSK, 3)
                .any { DateRules.eventDate(it, Fixtures.MSK) == LocalDate.parse("2027-01-10") },
        )
    }
}
