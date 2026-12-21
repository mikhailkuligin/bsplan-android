package ru.dsh.vidno.data

import android.Manifest
import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CalendarContract
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.dsh.vidno.Fixtures
import java.io.IOException
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GoogleCalendarRepositoryTest {
    private lateinit var repo: GoogleCalendarRepository
    private lateinit var provider: FakeCalendarProvider
    private val application get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Before
    fun setUp() {
        FakeCalendarProvider.reset()
        provider = Robolectric.setupContentProvider(FakeCalendarProvider::class.java, CalendarContract.AUTHORITY)
        shadowOf(application).grantPermissions(
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.WRITE_CALENDAR,
        )
        repo = GoogleCalendarRepository(application, fixedZone = Fixtures.MSK)
    }

    @Test
    fun requiresBothReadAndWriteCalendarPermission() {
        shadowOf(application).denyPermissions(Manifest.permission.WRITE_CALENDAR)
        assertFalse(repo.hasReadWritePermission())
        assertThrows(CalendarPermissionException::class.java) { repo.loadCalendars() }
        assertThrows(CalendarPermissionException::class.java) { repo.loadEvents(0L, Long.MAX_VALUE) }
        shadowOf(application).grantPermissions(Manifest.permission.WRITE_CALENDAR)
        assertTrue(repo.hasReadWritePermission())
    }

    @Test
    fun calendarsUseOnlyVisibleGoogleCalendarsAndMapAccessColorAndPrimary() {
        val result = repo.loadCalendars()
        assertEquals(3, result.size)
        assertEquals("Работа", result[0].displayName)
        assertEquals("demo@gmail.com", result[0].accountName)
        assertEquals(0xFF2E66EB.toInt(), result[0].colorArgb)
        assertTrue(result[0].isPrimary)
        assertTrue(result[0].canWrite)
        assertTrue(result[1].canWrite) // contributor access
        assertFalse(result[2].isPrimary)
        assertEquals(GoogleCalendarRepository.PALETTE[2], result[2].colorArgb) // missing colour -> fallback
        val selection = FakeCalendarProvider.lastCalendarsSelection.orEmpty()
        assertTrue(selection.contains("account_type"))
        assertTrue(selection.contains("visible"))
        assertTrue(FakeCalendarProvider.lastCalendarsArgs?.toList() == listOf("com.google"))
        assertEquals(1, FakeCalendarProvider.calendarQueryCount)
    }

    @Test
    fun instancesAreMappedToEventsAndFilteredByRequestedRange() {
        val readOnlyBegin = Fixtures.events().first { it.title == "Терапевт" }.startMillis
        FakeCalendarProvider.instanceRows = FakeCalendarProvider.instanceRows + mapOf(
            CalendarContract.Instances.EVENT_ID to 104L,
            CalendarContract.Instances.CALENDAR_ID to 3L,
            CalendarContract.Instances.TITLE to "Праздничный выходной",
            CalendarContract.Instances.BEGIN to readOnlyBegin,
            CalendarContract.Instances.END to readOnlyBegin + 60 * 60_000,
            CalendarContract.Instances.ALL_DAY to 0,
            CalendarContract.Instances.DESCRIPTION to null,
            CalendarContract.Instances.EVENT_LOCATION to null,
            CalendarContract.Instances.RRULE to null,
        )
        val result = repo.loadEvents(
            ru.dsh.vidno.domain.DateRules.startOfDayMillis(LocalDate.parse("2026-12-21"), Fixtures.MSK),
            ru.dsh.vidno.domain.DateRules.startOfDayMillis(LocalDate.parse("2026-12-28"), Fixtures.MSK),
        )
        assertEquals(3, result.size)
        val allDay = result.first { it.id == 102L }
        assertEquals("День рождения Ани", allDay.title)
        assertTrue(allDay.allDay)
        assertEquals(2L, allDay.calendarId)
        assertEquals("Встречи", allDay.calendarName)
        assertEquals("Подарки", allDay.description)
        assertNull(allDay.rrule)
        assertEquals("demo@gmail.com", allDay.accountName)

        val timed = result.first { it.id == 101L }
        assertEquals("Английский язык", timed.title)
        assertFalse(timed.allDay)
        assertEquals("Онлайн", timed.location)
        assertEquals("Тема: travelling", timed.description)
        assertEquals("FREQ=WEEKLY", timed.rrule)
        assertFalse(timed.editable)
        assertEquals(1L, timed.calendarId)
        assertTrue(timed.canWrite)
        assertTrue(allDay.editable)

        val readOnly = result.first { it.id == 104L }
        assertEquals("Праздничный выходной", readOnly.title)
        assertFalse(readOnly.canWrite)
        assertFalse(readOnly.editable)

        // Provider returned an out-of-range row too; it is dropped client-side.
        assertFalse(result.any { it.id == 103L })
        // Instance URI contains the requested bounds.
        val uri = FakeCalendarProvider.lastInstancesUri.toString()
        assertTrue(uri.contains("/instances/when/"))
        val expectedBegin = ru.dsh.vidno.domain.DateRules.startOfDayMillis(LocalDate.parse("2026-12-21"), Fixtures.MSK)
        val expectedEnd = ru.dsh.vidno.domain.DateRules.startOfDayMillis(LocalDate.parse("2026-12-28"), Fixtures.MSK)
        assertTrue(uri.endsWith("/$expectedBegin/$expectedEnd"))
        assertTrue(FakeCalendarProvider.lastInstancesSelection?.contains("calendar_id IN") == true)
    }

    @Test
    fun createEventFallsBackFromReadOnlyCalendarToPrimaryWritableAndWritesExpectedValues() {
        val start = Fixtures.nowMillis()
        val draft = EventDraft(
            title = "  Встреча с врачом  ",
            startMillis = start,
            endMillis = start + 45 * 60_000,
            allDay = false,
            location = "  Клиника  ",
            description = "  ",
            calendarId = 3L, // read-only, must fall back
        )
        val id = repo.createEvent(draft)
        assertEquals(777L, id)
        val values = FakeCalendarProvider.lastInsertedValues
        assertNotNull(values)
        assertEquals(1L, values!!.getAsLong(CalendarContract.Events.CALENDAR_ID))
        assertEquals("Встреча с врачом", values.getAsString(CalendarContract.Events.TITLE))
        assertEquals(start, values.getAsLong(CalendarContract.Events.DTSTART))
        assertEquals(start + 45 * 60_000, values.getAsLong(CalendarContract.Events.DTEND))
        assertEquals(0, values.getAsInteger(CalendarContract.Events.ALL_DAY))
        assertEquals("Europe/Moscow", values.getAsString(CalendarContract.Events.EVENT_TIMEZONE))
        assertEquals("Клиника", values.getAsString(CalendarContract.Events.EVENT_LOCATION))
        assertNull(values.getAsString(CalendarContract.Events.DESCRIPTION))
        assertEquals(0, values.getAsInteger(CalendarContract.Events.HAS_ALARM))
        assertEquals(CalendarContract.Events.CONTENT_URI, FakeCalendarProvider.lastInsertUri)
    }

    @Test
    fun createAllDayEventUsesUtcAndExplicitWritableCalendar() {
        val date = LocalDate.parse("2026-12-25")
        val draft = GoogleCalendarRepository.allDayDraft("Отпуск", date, calendarId = 2L)
        repo.createEvent(draft)
        val values = FakeCalendarProvider.lastInsertedValues!!
        assertEquals(2L, values.getAsLong(CalendarContract.Events.CALENDAR_ID))
        assertEquals(1, values.getAsInteger(CalendarContract.Events.ALL_DAY))
        assertEquals("UTC", values.getAsString(CalendarContract.Events.EVENT_TIMEZONE))
        assertEquals(ru.dsh.vidno.domain.DateRules.allDayStartMillis(date), values.getAsLong(CalendarContract.Events.DTSTART))
        assertEquals(ru.dsh.vidno.domain.DateRules.allDayEndExclusiveMillis(date.plusDays(1)), values.getAsLong(CalendarContract.Events.DTEND))
    }

    @Test
    fun createEventRejectsBlankTitleAndInvalidInterval() {
        val start = Fixtures.nowMillis()
        assertThrows(IllegalArgumentException::class.java) {
            repo.createEvent(EventDraft(" ", start, start + 60_000, false))
        }
        assertThrows(IllegalArgumentException::class.java) {
            repo.createEvent(EventDraft("Событие", start, start, false))
        }
        assertNull(FakeCalendarProvider.lastInsertedValues)
    }

    @Test
    fun createEventWithoutWritableCalendarFailsWithClearError() {
        FakeCalendarProvider.calendarRows = FakeCalendarProvider.calendarRows.map { row ->
            row + (CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL to 200)
        }
        val ex = assertThrows(IOException::class.java) {
            repo.createEvent(EventDraft("Событие", Fixtures.nowMillis(), Fixtures.nowMillis() + 60_000, false))
        }
        assertTrue(ex.message?.contains("записи") == true)
        assertNull(FakeCalendarProvider.lastInsertedValues)
    }

    @Test
    fun deleteEventRejectsRecurringInstancesAndDeletesSingleEvents() {
        val ex = assertThrows(IllegalStateException::class.java) { repo.deleteEvent(102L) }
        assertTrue(ex.message?.contains("Повторяющееся") == true)
        assertTrue(FakeCalendarProvider.deletedUris.isEmpty())

        assertTrue(repo.deleteEvent(101L))
        assertEquals(
            listOf(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, 101L)),
            FakeCalendarProvider.deletedUris,
        )
    }

    @Test
    fun updateEventWritesEditableEventFieldsAndReturnsTrue() {
        val start = Fixtures.nowMillis()
        val draft = EventDraft(
            title = "  Встреча с врачом  ",
            startMillis = start,
            endMillis = start + 45 * 60_000,
            allDay = false,
            location = "  Клиника  ",
            description = "  ",
            calendarId = 2L,
        )
        assertTrue(repo.updateEvent(101L, draft))
        val expectedUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, 101L)
        assertEquals(listOf(expectedUri), FakeCalendarProvider.updatedUris)
        val values = FakeCalendarProvider.lastUpdatedValues
        assertNotNull(values)
        assertEquals(2L, values!!.getAsLong(CalendarContract.Events.CALENDAR_ID))
        assertEquals("Встреча с врачом", values.getAsString(CalendarContract.Events.TITLE))
        assertEquals(start, values.getAsLong(CalendarContract.Events.DTSTART))
        assertEquals(start + 45 * 60_000, values.getAsLong(CalendarContract.Events.DTEND))
        assertEquals(0, values.getAsInteger(CalendarContract.Events.ALL_DAY))
        assertEquals("Europe/Moscow", values.getAsString(CalendarContract.Events.EVENT_TIMEZONE))
        assertEquals("Клиника", values.getAsString(CalendarContract.Events.EVENT_LOCATION))
        assertNull(values.getAsString(CalendarContract.Events.DESCRIPTION))
        assertFalse(values.containsKey(CalendarContract.Events.HAS_ALARM))
    }

    @Test
    fun updateEventRejectsRecurringReadOnlyAndMissingEvents() {
        val start = Fixtures.nowMillis()
        val draft = EventDraft("Событие", start, start + 60_000, false, calendarId = 2L)
        val recurring = assertThrows(IllegalStateException::class.java) { repo.updateEvent(102L, draft) }
        assertTrue(recurring.message?.contains("Повторяющееся") == true)
        val readOnly = assertThrows(IOException::class.java) {
            repo.updateEvent(101L, draft.copy(calendarId = 3L))
        }
        assertTrue(readOnly.message?.contains("только для чтения") == true)
        assertTrue(FakeCalendarProvider.updatedUris.isEmpty())
        assertFalse(repo.updateEvent(999L, draft))
        assertTrue(FakeCalendarProvider.updatedUris.isEmpty())
    }
}

@Suppress("DEPRECATION")
class FakeCalendarProvider : ContentProvider() {
    override fun onCreate(): Boolean = true
    override fun getType(uri: Uri): String? = null

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        val cols: Array<String> = if (projection == null) emptyArray()
        else Array(projection.size) { projection[it] as String }
        return when {
            uri == CalendarContract.Calendars.CONTENT_URI -> {
                calendarQueryCount++
                lastCalendarsSelection = selection
                lastCalendarsArgs = selectionArgs
                cursorFor(cols, calendarRows)
            }
            uri.pathSegments.firstOrNull() == "instances" -> {
                instancesQueryCount++
                lastInstancesUri = uri
                lastInstancesSelection = selection
                cursorFor(cols, instanceRows)
            }
            uri.pathSegments.firstOrNull() == "events" -> {
                val id = runCatching { ContentUris.parseId(uri) }.getOrNull()
                cursorFor(cols, listOfNotNull(rruleRows[id]))
            }
            else -> MatrixCursor(cols)
        }
    }

    private fun cursorFor(columns: Array<String>, rows: List<Map<String, Any?>>): Cursor {
        val cursor = MatrixCursor(columns)
        rows.forEach { row -> cursor.addRow(columns.map { row[it] }) }
        return cursor
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        if (uri == CalendarContract.Events.CONTENT_URI) {
            lastInsertedValues = values?.let { ContentValues(it) }
            lastInsertUri = uri
            return ContentUris.withAppendedId(uri, 777L)
        }
        return null
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        if (uri.pathSegments.firstOrNull() == "events") {
            deletedUris += uri
            return 1
        }
        return 0
    }

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int {
        if (uri.pathSegments.firstOrNull() == "events") {
            updatedUris += uri
            lastUpdatedValues = values?.let { ContentValues(it) }
            return 1
        }
        return 0
    }

    companion object {
        var calendarRows: List<Map<String, Any?>> = emptyList()
        var instanceRows: List<Map<String, Any?>> = emptyList()
        val rruleRows: MutableMap<Long, Map<String, Any?>> = mutableMapOf()
        var lastCalendarsSelection: String? = null
        var lastCalendarsArgs: Array<out String>? = null
        var calendarQueryCount = 0
        var instancesQueryCount = 0
        var lastInstancesUri: Uri? = null
        var lastInstancesSelection: String? = null
        var lastInsertedValues: ContentValues? = null
        var lastInsertUri: Uri? = null
        var lastUpdatedValues: ContentValues? = null
        val updatedUris = mutableListOf<Uri>()
        val deletedUris = mutableListOf<Uri>()

        fun reset() {
            calendarRows = listOf(
                mapOf(
                    CalendarContract.Calendars._ID to 1L,
                    CalendarContract.Calendars.CALENDAR_DISPLAY_NAME to "Работа",
                    CalendarContract.Calendars.ACCOUNT_NAME to "demo@gmail.com",
                    CalendarContract.Calendars.CALENDAR_COLOR to 0xFF2E66EB.toInt(),
                    CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL to 700,
                    CalendarContract.Calendars.IS_PRIMARY to 1,
                ),
                mapOf(
                    CalendarContract.Calendars._ID to 2L,
                    CalendarContract.Calendars.CALENDAR_DISPLAY_NAME to "Встречи",
                    CalendarContract.Calendars.ACCOUNT_NAME to "demo@gmail.com",
                    CalendarContract.Calendars.CALENDAR_COLOR to 0xFF765AD9.toInt(),
                    CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL to 500,
                    CalendarContract.Calendars.IS_PRIMARY to 0,
                ),
                mapOf(
                    CalendarContract.Calendars._ID to 3L,
                    CalendarContract.Calendars.CALENDAR_DISPLAY_NAME to "Праздники",
                    CalendarContract.Calendars.ACCOUNT_NAME to "demo@gmail.com",
                    CalendarContract.Calendars.CALENDAR_COLOR to 0,
                    CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL to 200,
                    CalendarContract.Calendars.IS_PRIMARY to 0,
                ),
            )
            val fixture = Fixtures.events()
            val timed = fixture.first { it.title == "Английский язык" }
            val allDay = fixture.first { it.title == "День рождения Ани" }
            instanceRows = listOf(
                mapOf(
                    CalendarContract.Instances.EVENT_ID to 101L,
                    CalendarContract.Instances.CALENDAR_ID to 1L,
                    CalendarContract.Instances.TITLE to "Английский язык",
                    CalendarContract.Instances.BEGIN to timed.startMillis,
                    CalendarContract.Instances.END to timed.endMillis,
                    CalendarContract.Instances.ALL_DAY to 0,
                    CalendarContract.Instances.DESCRIPTION to "Тема: travelling",
                    CalendarContract.Instances.EVENT_LOCATION to "Онлайн",
                    CalendarContract.Instances.RRULE to "FREQ=WEEKLY",
                ),
                mapOf(
                    CalendarContract.Instances.EVENT_ID to 102L,
                    CalendarContract.Instances.CALENDAR_ID to 2L,
                    CalendarContract.Instances.TITLE to "День рождения Ани",
                    CalendarContract.Instances.BEGIN to allDay.startMillis,
                    CalendarContract.Instances.END to allDay.endMillis,
                    CalendarContract.Instances.ALL_DAY to 1,
                    CalendarContract.Instances.DESCRIPTION to "Подарки",
                    CalendarContract.Instances.EVENT_LOCATION to null,
                    CalendarContract.Instances.RRULE to null,
                ),
                mapOf(
                    CalendarContract.Instances.EVENT_ID to 103L,
                    CalendarContract.Instances.CALENDAR_ID to 1L,
                    CalendarContract.Instances.TITLE to "Вне диапазона",
                    CalendarContract.Instances.BEGIN to timed.startMillis + 30L * 24 * 60 * 60 * 1000,
                    CalendarContract.Instances.END to timed.endMillis + 30L * 24 * 60 * 60 * 1000,
                    CalendarContract.Instances.ALL_DAY to 0,
                    CalendarContract.Instances.DESCRIPTION to null,
                    CalendarContract.Instances.EVENT_LOCATION to null,
                    CalendarContract.Instances.RRULE to null,
                ),
            )
            rruleRows.clear()
            rruleRows[101L] = mapOf(CalendarContract.Events.RRULE to null)
            rruleRows[102L] = mapOf(CalendarContract.Events.RRULE to "FREQ=WEEKLY")
            lastCalendarsSelection = null
            lastCalendarsArgs = null
            calendarQueryCount = 0
            instancesQueryCount = 0
            lastInstancesUri = null
            lastInstancesSelection = null
            lastInsertedValues = null
            lastInsertUri = null
            lastUpdatedValues = null
            updatedUris.clear()
            deletedUris.clear()
        }
    }
}
