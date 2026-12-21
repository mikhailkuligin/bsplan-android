package ru.dsh.vidno.data

interface CalendarRepository {
    fun hasReadWritePermission(): Boolean
    fun loadCalendars(): List<CalendarInfo>
    fun loadEvents(beginMillis: Long, endMillis: Long): List<CalendarEvent>
    fun createEvent(draft: EventDraft): Long
    fun updateEvent(eventId: Long, draft: EventDraft): Boolean
    fun deleteEvent(eventId: Long): Boolean
    fun registerChangeObserver(onChanged: () -> Unit): AutoCloseable
}
