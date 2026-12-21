package ru.dsh.vidno

import ru.dsh.vidno.data.CalendarEvent
import ru.dsh.vidno.domain.DateRules
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object Fixtures {
    val MSK: ZoneId = ZoneId.of("Europe/Moscow")
    const val TODAY_TEXT = "2026-12-21"
    const val NOW_HOUR = 14
    const val NOW_MINUTE = 41

    val today: LocalDate = LocalDate.parse(TODAY_TEXT)

    fun nowMillis(zone: ZoneId = MSK): Long =
        LocalDateTime.of(today, LocalTime.of(NOW_HOUR, NOW_MINUTE)).atZone(zone).toInstant().toEpochMilli()

    private var nextId = 1L

    private fun timed(
        date: String,
        start: String,
        end: String,
        title: String,
        calendarId: Long = 1L,
        color: Int = 0xFF2E66EB.toInt(),
        calendarName: String = "Работа",
        location: String? = null,
        description: String? = null,
        rrule: String? = null,
        zone: ZoneId = MSK,
    ): CalendarEvent {
        val d = LocalDate.parse(date)
        val s = LocalTime.parse(start)
        val e = LocalTime.parse(end)
        return CalendarEvent(
            id = nextId++,
            calendarId = calendarId,
            title = title,
            startMillis = LocalDateTime.of(d, s).atZone(zone).toInstant().toEpochMilli(),
            endMillis = LocalDateTime.of(d, e).atZone(zone).toInstant().toEpochMilli(),
            allDay = false,
            calendarName = calendarName,
            colorArgb = color,
            location = location,
            description = description,
            rrule = rrule,
            accountName = "demo@gmail.com",
        )
    }

    private fun allDay(
        date: String,
        title: String,
        calendarId: Long = 2L,
        color: Int = 0xFF765AD9.toInt(),
        calendarName: String = "Встречи",
        description: String? = null,
    ): CalendarEvent = CalendarEvent(
        id = nextId++,
        calendarId = calendarId,
        title = title,
        startMillis = DateRules.allDayStartMillis(LocalDate.parse(date)),
        endMillis = DateRules.allDayEndExclusiveMillis(LocalDate.parse(date).plusDays(1)),
        allDay = true,
        calendarName = calendarName,
        colorArgb = color,
        location = null,
        description = description,
        rrule = null,
        accountName = "demo@gmail.com",
    )

    fun events(): List<CalendarEvent> {
        nextId = 1L
        return listOf(
            timed("2026-12-21", "08:00", "08:30", "Зарядка", 4, 0xFF17936E.toInt(), "Спорт", "Дом"),
            timed("2026-12-21", "09:00", "09:45", "Планирование недели", 1, 0xFF2E66EB.toInt(), "Работа", "Дом"),
            timed("2026-12-21", "12:30", "13:30", "Обед с командой", 2, 0xFF765AD9.toInt(), "Встречи", "Кафе «Вокруг света»"),
            timed("2026-12-21", "17:00", "18:00", "Английский язык", 3, 0xFF5961D9.toInt(), "Учёба", "Онлайн", "Тема: travelling"),
            timed("2026-12-21", "19:30", "21:00", "Ужин с семьёй", 5, 0xFFC9892D.toInt(), "Личное", "Дом"),
            timed("2026-12-22", "08:30", "09:15", "Терапевт", 6, 0xFFD94A68.toInt(), "Здоровье", "Поликлиника №4, каб. 212"),
            timed("2026-12-22", "18:30", "19:45", "Силовая тренировка", 4, 0xFF17936E.toInt(), "Спорт", "Зал «Форма»"),
            allDay("2026-12-23", "День рождения Ани"),
            timed("2026-12-23", "12:30", "13:00", "Созвон с клиентом", 1, 0xFF2E66EB.toInt(), "Работа", "Zoom"),
            timed("2026-12-24", "10:00", "10:45", "Созвон по проекту", 1, 0xFF2E66EB.toInt(), "Работа", "Google Meet"),
            timed("2026-12-24", "19:00", "21:10", "Кино с Леной", 2, 0xFF765AD9.toInt(), "Встречи", "Кинотеатр «Октябрь», зал 3"),
            allDay("2026-12-25", "Отпуск!", 7, 0xFF0E9597.toInt(), "Праздники"),
            timed("2026-12-26", "10:00", "11:00", "Йога", 4, 0xFF17936E.toInt(), "Спорт", "Студия «Поток»"),
            timed("2026-12-26", "15:00", "17:00", "Выставка «Модерн»", 5, 0xFFC9892D.toInt(), "Личное", "Галерея"),
            timed("2026-12-27", "13:00", "15:00", "Обед у родителей", 5, 0xFFC9892D.toInt(), "Личное", "За городом"),
            timed("2026-12-28", "09:00", "09:45", "Планирование недели", 1, 0xFF2E66EB.toInt(), "Работа"),
            timed("2027-01-04", "09:00", "09:45", "Планирование недели", 1, 0xFF2E66EB.toInt(), "Работа"),
            timed("2027-01-04", "19:00", "20:00", "Английский язык", 3, 0xFF5961D9.toInt(), "Учёба"),
            timed("2027-01-10", "13:00", "15:00", "Обед у родителей", 5, 0xFFC9892D.toInt(), "Личное"),
        )
    }

    fun upcomingEvents(zone: ZoneId = MSK): List<CalendarEvent> =
        DateRules.upcomingEvents(events(), today, nowMillis(zone), zone)

    fun calendars(): List<ru.dsh.vidno.data.CalendarInfo> = listOf(
        ru.dsh.vidno.data.CalendarInfo(1, "Работа", "demo@gmail.com", 0xFF2E66EB.toInt(), true, true),
        ru.dsh.vidno.data.CalendarInfo(2, "Встречи", "demo@gmail.com", 0xFF765AD9.toInt(), false, true),
    )
}
