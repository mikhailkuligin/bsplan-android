package ru.dsh.vidno.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dsh.vidno.Fixtures
import ru.dsh.vidno.data.CalendarEvent
import ru.dsh.vidno.data.CalendarInfo
import ru.dsh.vidno.data.CalendarPermissionException
import ru.dsh.vidno.data.CalendarRepository
import ru.dsh.vidno.data.EventDraft
import ru.dsh.vidno.data.SettingsStore
import ru.dsh.vidno.data.WidgetForm
import ru.dsh.vidno.domain.DateRules
import ru.dsh.vidno.domain.AppClock
import ru.dsh.vidno.domain.FixedAppClock
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

class FakeCalendarRepository(
    var permission: Boolean = true,
    var calendars: List<CalendarInfo> = Fixtures.calendars(),
    var events: MutableList<CalendarEvent> = Fixtures.events().toMutableList(),
) : CalendarRepository {
    var failLoad: Throwable? = null
    var lastBegin: Long = -1
    var lastEnd: Long = -1
    var loadCount = 0
    val createdDrafts = mutableListOf<EventDraft>()
    val updatedDrafts = mutableListOf<Pair<Long, EventDraft>>()
    val deletedIds = mutableListOf<Long>()
    private var nextId = 500L
    private var observer: (() -> Unit)? = null

    override fun hasReadWritePermission(): Boolean = permission

    override fun loadCalendars(): List<CalendarInfo> {
        failLoad?.let { throw it }
        return calendars
    }

    override fun loadEvents(beginMillis: Long, endMillis: Long): List<CalendarEvent> {
        failLoad?.let { throw it }
        loadCount++
        lastBegin = beginMillis
        lastEnd = endMillis
        return DateRules.sortEvents(events.filter { it.endMillis > beginMillis && it.startMillis < endMillis })
    }

    override fun createEvent(draft: EventDraft): Long {
        createdDrafts += draft
        val id = nextId++
        events += CalendarEvent(
            id = id,
            calendarId = draft.calendarId ?: 1L,
            title = draft.title,
            startMillis = draft.startMillis,
            endMillis = draft.endMillis,
            allDay = draft.allDay,
            calendarName = "Работа",
            colorArgb = 0xFF2E66EB.toInt(),
            location = draft.location,
            description = draft.description,
            rrule = null,
            accountName = "demo@gmail.com",
        )
        return id
    }

    override fun updateEvent(eventId: Long, draft: EventDraft): Boolean {
        updatedDrafts += eventId to draft
        val index = events.indexOfFirst { it.id == eventId }
        if (index < 0) return false
        val old = events[index]
        val calendar = calendars.firstOrNull { it.id == draft.calendarId }
        events[index] = old.copy(
            calendarId = draft.calendarId ?: old.calendarId,
            title = draft.title,
            startMillis = draft.startMillis,
            endMillis = draft.endMillis,
            allDay = draft.allDay,
            calendarName = calendar?.displayName ?: old.calendarName,
            colorArgb = calendar?.colorArgb ?: old.colorArgb,
            location = draft.location,
            description = draft.description,
        )
        return true
    }

    override fun deleteEvent(eventId: Long): Boolean {
        deletedIds += eventId
        return events.removeAll { it.id == eventId }
    }

    override fun registerChangeObserver(onChanged: () -> Unit): AutoCloseable {
        observer = onChanged
        return AutoCloseable { observer = null }
    }

    fun emitChange() {
        observer?.invoke()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VidnoViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private lateinit var context: Context
    private var dataChangedCount = 0

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        SettingsStore.prefs(context).edit().clear().commit()
        dataChangedCount = 0
    }

    @After
    fun tearDown() {
        SettingsStore.prefs(context).edit().clear().commit()
    }

    private fun newVm(
        repo: CalendarRepository,
        ioDispatcher: CoroutineDispatcher = mainRule.dispatcher,
        clock: AppClock = FixedAppClock(Fixtures.nowMillis(), Fixtures.MSK),
    ): VidnoViewModel = VidnoViewModel(
        repository = repo,
        settingsStore = SettingsStore(context),
        clock = clock,
        ioDispatcher = ioDispatcher,
        autoTick = false,
        onDataChanged = { dataChangedCount++ },
    )

    @Test
    fun withoutPermission_showsPermissionGateWithoutQueries() {
        val repo = FakeCalendarRepository(permission = false)
        val vm = newVm(repo)
        assertEquals(LoadPhase.PERMISSION_REQUIRED, vm.state.value.phase)
        assertEquals(0, repo.loadCount)
        assertTrue(vm.state.value.events.isEmpty())
        assertEquals(0, dataChangedCount)
    }

    @Test
    fun withoutGoogleCalendars_showsNoGoogleGate() {
        val repo = FakeCalendarRepository(calendars = emptyList())
        val vm = newVm(repo)
        assertEquals(LoadPhase.NO_GOOGLE_CALENDAR, vm.state.value.phase)
        assertEquals(0, repo.loadCount) // no events are loaded if there are no calendars
    }

    @Test
    fun readyStateLoadsCalendarsAndEventsForCurrentRange() {
        val repo = FakeCalendarRepository()
        val vm = newVm(repo)
        val state = vm.state.value
        assertEquals(LoadPhase.READY, state.phase)
        assertEquals(2, state.calendars.size)
        assertEquals(19, state.events.size)
        assertEquals(Fixtures.today, state.anchor)
        assertEquals(Fixtures.nowMillis(), state.lastSyncedAtMillis)
        assertEquals(DateRules.startOfDayMillis(LocalDate.parse("2026-12-21"), Fixtures.MSK), repo.lastBegin)
        assertEquals(DateRules.endOfDayExclusiveMillis(LocalDate.parse("2027-01-10"), Fixtures.MSK), repo.lastEnd)
        assertEquals(1, dataChangedCount)
    }

    @Test
    fun settingsChangesPersistAndReloadWithNewRanges() {
        val repo = FakeCalendarRepository()
        val vm = newVm(repo)
        vm.setWeeks(2)
        assertEquals(2, vm.state.value.settings.weeks)
        assertEquals(DateRules.endOfDayExclusiveMillis(LocalDate.parse("2027-01-03"), Fixtures.MSK), repo.lastEnd)

        vm.setHideWeekends(true)
        assertTrue(vm.state.value.settings.hideWeekends)
        assertTrue(vm.state.value.isCalendar)

        vm.setForm(WidgetForm.UPCOMING)
        assertEquals(WidgetForm.UPCOMING, vm.state.value.settings.form)
        assertFalse(vm.state.value.isCalendar)
        assertEquals(DateRules.startOfDayMillis(Fixtures.today, Fixtures.MSK), repo.lastBegin)
        assertEquals(DateRules.endOfDayExclusiveMillis(LocalDate.parse("2026-12-27"), Fixtures.MSK), repo.lastEnd)
        // Grid preferences survive a trip to the upcoming form.
        assertEquals(2, vm.state.value.settings.weeks)
        assertTrue(vm.state.value.settings.hideWeekends)

        vm.setForm(WidgetForm.CALENDAR)
        vm.resetSettings()
        assertEquals(WidgetForm.CALENDAR, vm.state.value.settings.form)
        assertEquals(3, vm.state.value.settings.weeks)
        assertFalse(vm.state.value.settings.hideWeekends)
        assertNull(vm.state.value.settings.anchorMondayEpochDay)
        assertEquals(Fixtures.today, vm.state.value.anchor)
    }

    @Test
    fun setUpcomingWeeksReloadsTheUpcomingRangeAndResets() {
        val repo = FakeCalendarRepository()
        val vm = newVm(repo)
        vm.setForm(WidgetForm.UPCOMING)
        assertEquals(1, vm.state.value.settings.upcomingWeeks)
        assertEquals(DateRules.endOfDayExclusiveMillis(LocalDate.parse("2026-12-27"), Fixtures.MSK), repo.lastEnd)

        vm.setUpcomingWeeks(3)
        assertEquals(3, vm.state.value.settings.upcomingWeeks)
        assertEquals(DateRules.startOfDayMillis(Fixtures.today, Fixtures.MSK), repo.lastBegin)
        assertEquals(DateRules.endOfDayExclusiveMillis(LocalDate.parse("2027-01-10"), Fixtures.MSK), repo.lastEnd)
        assertTrue(vm.state.value.events.any { event ->
            DateRules.eventDate(event, Fixtures.MSK) == LocalDate.parse("2027-01-10")
        })

        vm.setUpcomingWeeks(2)
        assertEquals(2, vm.state.value.settings.upcomingWeeks)
        assertEquals(DateRules.endOfDayExclusiveMillis(LocalDate.parse("2027-01-03"), Fixtures.MSK), repo.lastEnd)
        vm.setUpcomingWeeks(99)
        assertEquals(3, vm.state.value.settings.upcomingWeeks)

        vm.resetSettings()
        assertEquals(1, vm.state.value.settings.upcomingWeeks)
        assertEquals(WidgetForm.CALENDAR, vm.state.value.settings.form)
    }

    @Test
    fun navigationMovesBySelectedNumberOfWeeksAndTodayResets() {
        val repo = FakeCalendarRepository()
        val vm = newVm(repo)
        vm.nextRange()
        assertEquals(LocalDate.parse("2027-01-11"), vm.state.value.anchor)
        assertEquals(DateRules.startOfDayMillis(LocalDate.parse("2027-01-11"), Fixtures.MSK), repo.lastBegin)
        vm.previousRange()
        assertEquals(Fixtures.today, vm.state.value.anchor)
        vm.previousRange()
        assertEquals(LocalDate.parse("2026-11-30"), vm.state.value.anchor)
        vm.goToToday()
        assertNull(vm.state.value.settings.anchorMondayEpochDay)
        assertEquals(Fixtures.today, vm.state.value.anchor)
    }

    @Test
    fun addEventSavesThroughRepositoryClosesSheetAndReloads() {
        val repo = FakeCalendarRepository()
        val vm = newVm(repo)
        val start = LocalDateTime.of(Fixtures.today, LocalTime.of(22, 0)).atZone(Fixtures.MSK).toInstant().toEpochMilli()
        val draft = EventDraft("Позвонить врачу", start, start + 30 * 60_000, false, "Клиника", "Взять полис", 1)
        vm.openNewEvent(Fixtures.today)
        assertTrue(vm.state.value.sheet is AppSheet.NewEvent)
        vm.addEvent(draft)
        assertEquals(1, repo.createdDrafts.size)
        assertEquals("Позвонить врачу", repo.createdDrafts.first().title)
        assertNull(vm.state.value.sheet)
        assertFalse(vm.state.value.isSaving)
        assertEquals("Событие добавлено в Google Календарь", vm.state.value.message)
        assertTrue(vm.state.value.events.any { it.title == "Позвонить врачу" })
        assertTrue(dataChangedCount >= 2)
        vm.clearMessage()
        assertNull(vm.state.value.message)
    }

    @Test
    fun invalidDraftIsRejectedBeforeRepositoryCall() {
        val repo = FakeCalendarRepository()
        val vm = newVm(repo)
        vm.addEvent(
            EventDraft(
                title = " ",
                startMillis = Fixtures.nowMillis(),
                endMillis = Fixtures.nowMillis() + 60_000,
                allDay = false,
            ),
        )
        assertTrue(vm.state.value.operationError?.contains("название") == true)
        assertTrue(repo.createdDrafts.isEmpty())
        vm.clearOperationError()
        vm.addEvent(
            EventDraft(
                title = "Неверный интервал",
                startMillis = Fixtures.nowMillis(),
                endMillis = Fixtures.nowMillis(),
                allDay = false,
            ),
        )
        assertTrue(vm.state.value.operationError?.contains("позже") == true)
        assertTrue(repo.createdDrafts.isEmpty())
    }

    @Test
    fun editEventSavesAndClosesSheet() {
        val repo = FakeCalendarRepository()
        val vm = newVm(repo)
        val original = repo.events.first { it.title == "Ужин с семьёй" }
        vm.openEventFromDay(original.id, original.startMillis, Fixtures.today)
        vm.openEventEditor(original.id, original.startMillis, Fixtures.today)
        assertTrue(vm.state.value.sheet is AppSheet.EditEvent)

        val draft = EventDraft(
            title = "Ужин с друзьями",
            startMillis = original.startMillis,
            endMillis = original.endMillis,
            allDay = false,
            location = "Ресторан",
            description = "Бронь на 19:30",
            calendarId = original.calendarId,
        )
        vm.updateEvent(original.id, original.startMillis, draft)

        assertEquals(listOf(original.id to draft), repo.updatedDrafts)
        assertNull(vm.state.value.sheet)
        assertEquals("Событие изменено в Google Календаре", vm.state.value.message)
        assertTrue(vm.state.value.events.any { it.id == original.id && it.title == "Ужин с друзьями" })
        assertTrue(dataChangedCount >= 2)
    }

    @Test
    fun cancelEditingReturnsToEventThenDay() {
        val repo = FakeCalendarRepository()
        val vm = newVm(repo)
        val event = repo.events.first { it.title == "Ужин с семьёй" }
        vm.openEventFromDay(event.id, event.startMillis, Fixtures.today)
        vm.openEventEditor(event.id, event.startMillis, Fixtures.today)
        vm.dismissSheet()
        val back = vm.state.value.sheet as AppSheet.Event
        assertEquals(event.id, back.eventId)
        assertEquals(Fixtures.today, back.backToDay)
        vm.dismissSheet()
        assertTrue(vm.state.value.sheet is AppSheet.Day)
    }

    @Test
    fun moveEventDatePreservesTimeAndDuration() {
        val repo = FakeCalendarRepository()
        val vm = newVm(repo)
        val original = repo.events.first { it.title == "Ужин с семьёй" }
        vm.openEventFromDay(original.id, original.startMillis, Fixtures.today)
        vm.moveEventDate(original.id, original.startMillis, Fixtures.today)
        assertEquals("Дата не изменилась", vm.state.value.message)
        assertTrue(repo.updatedDrafts.isEmpty())

        val newDate = LocalDate.parse("2027-01-05")
        vm.moveEventDate(original.id, original.startMillis, newDate)
        val (id, draft) = repo.updatedDrafts.single()
        assertEquals(original.id, id)
        assertFalse(draft.allDay)
        assertEquals(
            LocalDateTime.of(newDate, LocalTime.of(19, 30)).atZone(Fixtures.MSK).toInstant().toEpochMilli(),
            draft.startMillis,
        )
        assertEquals(original.endMillis - original.startMillis, draft.endMillis - draft.startMillis)
        assertEquals("Событие перенесено на 5 января", vm.state.value.message)
        assertNull(vm.state.value.sheet)
        assertTrue(repo.events.first { it.id == original.id }.let { DateRules.eventDate(it, Fixtures.MSK) == newDate })
    }

    @Test
    fun moveEventDateRejectsRecurringAndReadOnlyEvents() {
        val repo = FakeCalendarRepository()
        val base = Fixtures.events().first { it.title == "Английский язык" }
        repo.events += base.copy(id = 9201, title = "Еженедельная планёрка", rrule = "FREQ=WEEKLY")
        repo.events += base.copy(id = 9202, title = "Чужое событие", canWrite = false)
        val vm = newVm(repo)
        vm.openEventFromUpcoming(9201, repo.events.first { it.id == 9201L }.startMillis)
        vm.moveEventDate(9201, repo.events.first { it.id == 9201L }.startMillis, Fixtures.today.plusDays(1))
        assertTrue(vm.state.value.operationError?.contains("Повторяющееся") == true)
        val readOnly = repo.events.first { it.id == 9202L }
        vm.openEventFromUpcoming(9202, readOnly.startMillis)
        vm.moveEventDate(9202, readOnly.startMillis, Fixtures.today.plusDays(1))
        assertTrue(vm.state.value.operationError?.contains("только для чтения") == true)
        assertTrue(repo.updatedDrafts.isEmpty())
    }

    @Test
    fun deleteRecurringEventIsRejectedAndNormalDeleteClosesSheet() {
        val repo = FakeCalendarRepository()
        val base = Fixtures.events().first { it.title == "Английский язык" }
        repo.events += base.copy(id = 9001, title = "Еженедельная планёрка", rrule = "FREQ=WEEKLY")
        val vm = newVm(repo)
        vm.openEventFromUpcoming(9001, repo.events.first { it.id == 9001L }.startMillis)
        vm.deleteEvent(9001)
        assertTrue(vm.state.value.operationError?.contains("Повторяющееся") == true)
        assertTrue(repo.deletedIds.isEmpty())
        vm.openEventFromUpcoming(base.id, base.startMillis)
        vm.deleteEvent(base.id)
        assertEquals(listOf(base.id), repo.deletedIds)
        assertNull(vm.state.value.sheet)
        assertEquals("Событие удалено из Google Календаря", vm.state.value.message)
        assertTrue((vm.state.value.sheet as? AppSheet.Event)?.eventId != base.id)
    }

    @Test
    fun eventFromDayReturnsToThatDayWhenSheetIsDismissed() {
        val repo = FakeCalendarRepository()
        val vm = newVm(repo)
        val date = Fixtures.today
        val event = repo.events.first { it.title == "Английский язык" }
        vm.openDay(date)
        assertTrue(vm.state.value.sheet is AppSheet.Day)
        vm.openEventFromDay(event.id, event.startMillis, date)
        val sheet = vm.state.value.sheet as AppSheet.Event
        assertEquals(date, sheet.backToDay)
        vm.dismissSheet()
        assertTrue(vm.state.value.sheet is AppSheet.Day)
        vm.dismissSheet()
        assertNull(vm.state.value.sheet)
    }

    @Test
    fun externalDayOpensAfterPermissionAndDataAreReady() {
        val repo = FakeCalendarRepository(permission = false)
        val vm = newVm(repo)
        val date = LocalDate.parse("2026-12-24")
        vm.openDayFromExternal(date)
        assertNull(vm.state.value.sheet)
        repo.permission = true
        vm.reload()
        assertEquals(AppSheet.Day(date), vm.state.value.sheet)
    }

    @Test
    fun errorStateAllowsRetryAndKeepsDataAfterSoftRefreshError() {
        val repo = FakeCalendarRepository()
        repo.failLoad = IOException("Календарь недоступен")
        val vm = newVm(repo)
        assertEquals(LoadPhase.ERROR, vm.state.value.phase)
        assertTrue(vm.state.value.loadError?.contains("недоступен") == true)
        repo.failLoad = null
        vm.reload()
        assertEquals(LoadPhase.READY, vm.state.value.phase)
        vm.reload()
        // A failing background refresh keeps the previously loaded data and surfaces a message.
        val before = vm.state.value.events.size
        repo.failLoad = IOException("временная ошибка")
        vm.reload()
        assertEquals(LoadPhase.READY, vm.state.value.phase)
        assertEquals(before, vm.state.value.events.size)
        assertNotNull(vm.state.value.message)
    }

    @Test
    fun openEventFromExternalFallsBackToMessageForUnknownId() {
        val vm = newVm(FakeCalendarRepository())
        vm.openEventFromExternal(123456)
        assertNull(vm.state.value.sheet)
        assertEquals("Событие не найдено в текущем диапазоне", vm.state.value.message)
    }

    @Test
    fun externalEventCanAddressOneOccurrenceOfARepeatingSeries() {
        val repo = FakeCalendarRepository()
        val first = Fixtures.events().first { it.title == "Английский язык" }
        val nextWeek = first.copy(
            startMillis = first.startMillis + 7L * 24 * 60 * 60 * 1000,
            endMillis = first.endMillis + 7L * 24 * 60 * 60 * 1000,
            rrule = "FREQ=WEEKLY",
        )
        repo.events += nextWeek
        val vm = newVm(repo)
        vm.openEventFromExternal(first.id, nextWeek.startMillis)
        val sheet = vm.state.value.sheet as AppSheet.Event
        assertEquals(first.id, sheet.eventId)
        assertEquals(nextWeek.startMillis, sheet.startMillis)
        assertNull(sheet.backToDay)
        vm.dismissSheet()
        vm.openEventFromExternal(first.id, first.startMillis + 1234L)
        assertNull(vm.state.value.sheet)
        assertEquals("Событие не найдено в текущем диапазоне", vm.state.value.message)
    }

    @Test
    fun cancelledReloadDoesNotTurnIntoErrorOrOverwriteNewData() {
        val repo = BlockingFirstLoadRepository()
        val vm = newVm(repo, ioDispatcher = Dispatchers.IO)
        assertTrue("first load should start", repo.firstLoadStarted.await(3, TimeUnit.SECONDS))
        // A routine reload (resume, settings change, observer…) cancels the
        // first, still-running request. That must stay invisible to the user.
        vm.reload()
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (vm.state.value.phase != LoadPhase.READY && System.nanoTime() < deadline) {
            Thread.sleep(20)
        }
        assertEquals(LoadPhase.READY, vm.state.value.phase)
        assertEquals(19, vm.state.value.events.size)
        repo.releaseFirstLoad.countDown()
        Thread.sleep(500)
        assertEquals(LoadPhase.READY, vm.state.value.phase)
        assertNull(vm.state.value.message)
        assertNull(vm.state.value.loadError)
        assertFalse(vm.state.value.isRefreshing)
    }

    @Test
    fun timeZoneChangeIsPickedUpOnNextReload() {
        val repo = FakeCalendarRepository()
        val clock = MutableClock(Fixtures.nowMillis(), Fixtures.MSK)
        val vm = newVm(repo, clock = clock)
        assertEquals(Fixtures.MSK, vm.state.value.zone)
        val newZone = ZoneId.of("Asia/Yekaterinburg")
        clock.zone = newZone
        vm.reload()
        assertEquals(newZone, vm.state.value.zone)
        assertEquals(DateRules.startOfDayMillis(Fixtures.today, newZone), repo.lastBegin)
        assertTrue(vm.state.value.events.isNotEmpty())
    }

    @Test
    fun readOnlyCalendarEventCannotBeDeleted() {
        val repo = FakeCalendarRepository()
        val base = Fixtures.events().first { it.title == "Ужин с семьёй" }.copy(id = 9101, canWrite = false)
        repo.events += base
        val vm = newVm(repo)
        vm.openEventFromUpcoming(base.id, base.startMillis)
        assertFalse(vm.state.value.events.first { it.id == base.id }.editable)
        vm.deleteEvent(base.id)
        assertTrue(vm.state.value.operationError?.contains("только для чтения") == true)
        assertTrue(repo.deletedIds.isEmpty())
    }
}

private class BlockingFirstLoadRepository : CalendarRepository {
    private val delegate = FakeCalendarRepository()
    private val loadCall = AtomicInteger(0)
    val firstLoadStarted = CountDownLatch(1)
    val releaseFirstLoad = CountDownLatch(1)

    override fun hasReadWritePermission(): Boolean = true

    override fun loadCalendars(): List<CalendarInfo> {
        if (loadCall.getAndIncrement() == 0) {
            firstLoadStarted.countDown()
            releaseFirstLoad.await(5, TimeUnit.SECONDS)
        }
        return delegate.calendars
    }

    override fun loadEvents(beginMillis: Long, endMillis: Long): List<CalendarEvent> =
        delegate.loadEvents(beginMillis, endMillis)

    override fun createEvent(draft: EventDraft): Long = delegate.createEvent(draft)
    override fun updateEvent(eventId: Long, draft: EventDraft): Boolean = delegate.updateEvent(eventId, draft)
    override fun deleteEvent(eventId: Long): Boolean = delegate.deleteEvent(eventId)
    override fun registerChangeObserver(onChanged: () -> Unit): AutoCloseable =
        delegate.registerChangeObserver(onChanged)
}

private class MutableClock(var now: Long, var zone: ZoneId) : AppClock {
    override fun nowMillis(): Long = now
    override fun zone(): ZoneId = zone
}
