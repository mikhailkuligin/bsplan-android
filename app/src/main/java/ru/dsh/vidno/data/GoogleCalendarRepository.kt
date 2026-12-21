package ru.dsh.vidno.data

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import ru.dsh.vidno.domain.DateRules
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Google Calendar integration through Android's official CalendarContract
 * provider.
 *
 * - Reads calendars with ACCOUNT_TYPE = "com.google" and their synced instances.
 * - Writes new events to a writable Google calendar; the Google account sync
 *   adapter then uploads them to Google Calendar.
 * - Observes provider changes for live refreshes.
 *
 * No OAuth client secrets or private Google APIs are used. The device needs a
 * Google account with Calendar sync enabled; this is verified by the presence
 * of calendars in the system provider.
 */
class GoogleCalendarRepository(
    context: Context,
    private val allowedAccountTypes: Set<String> = setOf("com.google"),
    private val fixedZone: ZoneId? = null,
) : CalendarRepository {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val zone: ZoneId get() = fixedZone ?: DateRules.systemZone()

    override fun hasReadWritePermission(): Boolean {
        val read = ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CALENDAR)
        val write = ContextCompat.checkSelfPermission(appContext, Manifest.permission.WRITE_CALENDAR)
        return read == PackageManager.PERMISSION_GRANTED && write == PackageManager.PERMISSION_GRANTED
    }

    override fun loadCalendars(): List<CalendarInfo> {
        ensurePermission()
        if (allowedAccountTypes.isEmpty()) return emptyList()
        val placeholders = allowedAccountTypes.joinToString(",") { "?" }
        val selection = "${CalendarContract.Calendars.ACCOUNT_TYPE} IN ($placeholders) " +
            "AND ${CalendarContract.Calendars.VISIBLE} = 1"
        val args = allowedAccountTypes.toTypedArray()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.IS_PRIMARY,
        )
        val result = ArrayList<CalendarInfo>()
        var colorIndex = 0
        resolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            projection,
            selection,
            args,
            "${CalendarContract.Calendars.IS_PRIMARY} DESC, ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
            val nameCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
            val accountCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
            val colorCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_COLOR)
            val accessCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL)
            val primaryCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.IS_PRIMARY)
            while (cursor.moveToNext()) {
                val rawColor = cursor.getInt(colorCol)
                val color = if (rawColor == 0) PALETTE[colorIndex % PALETTE.size]
                else (rawColor or android.graphics.Color.BLACK)
                val access = cursor.getInt(accessCol)
                result.add(
                    CalendarInfo(
                        id = cursor.getLong(idCol),
                        displayName = cursor.getString(nameCol)?.takeIf { it.isNotBlank() } ?: "Google Календарь",
                        accountName = cursor.getString(accountCol).orEmpty(),
                        colorArgb = color,
                        isPrimary = cursor.getInt(primaryCol) == 1,
                        canWrite = access >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR,
                    ),
                )
                colorIndex++
            }
        }
        return result
    }

    override fun loadEvents(beginMillis: Long, endMillis: Long): List<CalendarEvent> {
        ensurePermission()
        val calendars = loadCalendars()
        if (calendars.isEmpty()) return emptyList()
        val byId = calendars.associateBy { it.id }
        val ids = calendars.map { it.id }
        val args = ids.map { it.toString() }.toTypedArray()
        val selection = "${CalendarContract.Instances.CALENDAR_ID} IN (${ids.joinToString(",") { "?" }})"
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(beginMillis.toString())
            .appendPath(endMillis.toString())
            .build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.RRULE,
        )
        val events = ArrayList<CalendarEvent>()
        resolver.query(uri, projection, selection, args, null)?.use { cursor ->
            val eventIdCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
            val calIdCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_ID)
            val titleCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
            val beginCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
            val endCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
            val allDayCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
            val descriptionCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.DESCRIPTION)
            val locationCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)
            val rruleCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.RRULE)
            while (cursor.moveToNext()) {
                val calId = cursor.getLong(calIdCol)
                val cal = byId[calId] ?: continue
                val begin = cursor.getLong(beginCol)
                val end = cursor.getLong(endCol)
                if (end <= beginMillis || begin >= endMillis) continue
                events.add(
                    CalendarEvent(
                        id = cursor.getLong(eventIdCol),
                        calendarId = calId,
                        title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Без названия",
                        startMillis = begin,
                        endMillis = end,
                        allDay = cursor.getInt(allDayCol) == 1,
                        calendarName = cal.displayName,
                        colorArgb = cal.colorArgb,
                        location = cursor.getString(locationCol)?.takeIf { it.isNotBlank() },
                        description = cursor.getString(descriptionCol)?.takeIf { it.isNotBlank() },
                        rrule = cursor.getString(rruleCol)?.takeIf { it.isNotBlank() },
                        accountName = cal.accountName,
                        canWrite = cal.canWrite,
                    ),
                )
            }
        }
        return DateRules.sortEvents(events)
    }

    override fun createEvent(draft: EventDraft): Long {
        ensurePermission()
        val calendars = loadCalendars()
        val target = draft.calendarId?.let { wanted -> calendars.firstOrNull { it.id == wanted && it.canWrite } }
            ?: calendars.firstOrNull { it.isPrimary && it.canWrite }
            ?: calendars.firstOrNull { it.canWrite }
            ?: throw IOException("Нет доступного для записи календаря Google")
        val title = draft.title.trim()
        if (title.isEmpty()) throw IllegalArgumentException("Введите название события")
        if (draft.endMillis <= draft.startMillis) throw IllegalArgumentException("Окончание должно быть позже начала")

        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, target.id)
            put(CalendarContract.Events.TITLE, title)
            put(CalendarContract.Events.DTSTART, draft.startMillis)
            put(CalendarContract.Events.DTEND, draft.endMillis)
            put(CalendarContract.Events.ALL_DAY, if (draft.allDay) 1 else 0)
            put(CalendarContract.Events.EVENT_TIMEZONE, if (draft.allDay) "UTC" else zone.id)
            put(CalendarContract.Events.EVENT_LOCATION, draft.location?.trim()?.takeIf { it.isNotEmpty() })
            put(CalendarContract.Events.DESCRIPTION, draft.description?.trim()?.takeIf { it.isNotEmpty() })
            put(CalendarContract.Events.HAS_ALARM, 0)
        }
        val uri = resolver.insert(CalendarContract.Events.CONTENT_URI, values)
            ?: throw IOException("Календарь Google не принял новое событие")
        return ContentUris.parseId(uri)
    }

    override fun updateEvent(eventId: Long, draft: EventDraft): Boolean {
        ensurePermission()
        val title = draft.title.trim()
        if (title.isEmpty()) throw IllegalArgumentException("Введите название события")
        if (draft.endMillis <= draft.startMillis) throw IllegalArgumentException("Окончание должно быть позже начала")
        val calendars = loadCalendars()
        val target = draft.calendarId?.let { id -> calendars.firstOrNull { it.id == id } }
            ?: throw IOException("Календарь события не найден")
        if (!target.canWrite) throw IOException("Календарь доступен только для чтения")

        val eventUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        var exists = false
        resolver.query(eventUri, arrayOf(CalendarContract.Events.RRULE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                exists = true
                if (!cursor.getString(0).isNullOrBlank()) {
                    throw IllegalStateException("Повторяющееся событие нельзя изменить здесь")
                }
            }
        }
        if (!exists) return false

        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, target.id)
            put(CalendarContract.Events.TITLE, title)
            put(CalendarContract.Events.DTSTART, draft.startMillis)
            put(CalendarContract.Events.DTEND, draft.endMillis)
            put(CalendarContract.Events.ALL_DAY, if (draft.allDay) 1 else 0)
            put(CalendarContract.Events.EVENT_TIMEZONE, if (draft.allDay) "UTC" else zone.id)
            put(CalendarContract.Events.EVENT_LOCATION, draft.location?.trim()?.takeIf { it.isNotEmpty() })
            put(CalendarContract.Events.DESCRIPTION, draft.description?.trim()?.takeIf { it.isNotEmpty() })
        }
        return resolver.update(eventUri, values, null, null) > 0
    }

    override fun deleteEvent(eventId: Long): Boolean {
        ensurePermission()
        val eventUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        resolver.query(eventUri, arrayOf(CalendarContract.Events.RRULE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.getString(0).isNullOrBlank()) {
                throw IllegalStateException("Повторяющееся событие нельзя удалить из виджета")
            }
        }
        return resolver.delete(eventUri, null, null) > 0
    }

    override fun registerChangeObserver(onChanged: () -> Unit): AutoCloseable {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                onChanged()
            }
        }
        resolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        return AutoCloseable { resolver.unregisterContentObserver(observer) }
    }

    private fun ensurePermission() {
        if (!hasReadWritePermission()) {
            throw CalendarPermissionException("Нет разрешения на чтение и запись календаря")
        }
    }

    companion object {
        /** Fallback stripe colours for a Google calendar with no colour set. */
        val PALETTE = intArrayOf(
            0xFF2E66EB.toInt(),
            0xFF5961D9.toInt(),
            0xFFD94A68.toInt(),
            0xFF17936E.toInt(),
            0xFFC9892D.toInt(),
            0xFF765AD9.toInt(),
            0xFF0E9597.toInt(),
        )

        fun allDayDraft(
            title: String,
            date: java.time.LocalDate,
            location: String? = null,
            description: String? = null,
            calendarId: Long? = null,
        ): EventDraft = EventDraft(
            title = title,
            startMillis = DateRules.allDayStartMillis(date),
            endMillis = DateRules.allDayEndExclusiveMillis(date.plusDays(1)),
            allDay = true,
            location = location,
            description = description,
            calendarId = calendarId,
        )
    }
}
