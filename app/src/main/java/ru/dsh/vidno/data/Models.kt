package ru.dsh.vidno.data

enum class WidgetForm { CALENDAR, UPCOMING }

data class WidgetSettings(
    val form: WidgetForm = WidgetForm.CALENDAR,
    val weeks: Int = 3,
    val hideWeekends: Boolean = false,
    val upcomingWeeks: Int = 1,
    val anchorMondayEpochDay: Long? = null,
)

data class CalendarInfo(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val colorArgb: Int,
    val isPrimary: Boolean,
    val canWrite: Boolean,
)

data class CalendarEvent(
    val id: Long,
    val calendarId: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val calendarName: String,
    val colorArgb: Int,
    val location: String?,
    val description: String?,
    val rrule: String?,
    val accountName: String,
    val canWrite: Boolean = true,
) {
    val editable: Boolean get() = rrule.isNullOrBlank() && canWrite
}

data class EventDraft(
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val location: String? = null,
    val description: String? = null,
    val calendarId: Long? = null,
)

data class CalendarSnapshot(
    val calendars: List<CalendarInfo>,
    val events: List<CalendarEvent>,
    val loadedAtMillis: Long,
)

class CalendarPermissionException(message: String) : Exception(message)
