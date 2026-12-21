package ru.dsh.vidno.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dsh.vidno.data.CalendarEvent
import ru.dsh.vidno.data.CalendarInfo
import ru.dsh.vidno.data.CalendarPermissionException
import ru.dsh.vidno.data.CalendarRepository
import ru.dsh.vidno.data.EventDraft
import ru.dsh.vidno.data.GoogleCalendarRepository
import ru.dsh.vidno.data.SettingsStore
import ru.dsh.vidno.data.WidgetForm
import ru.dsh.vidno.data.WidgetSettings
import ru.dsh.vidno.domain.AppClock
import ru.dsh.vidno.domain.DateRules
import ru.dsh.vidno.domain.SystemAppClock
import ru.dsh.vidno.widget.VidnoWidgetProvider
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class LoadPhase { LOADING, PERMISSION_REQUIRED, NO_GOOGLE_CALENDAR, READY, ERROR }

sealed interface AppSheet {
    data object Settings : AppSheet
    data class Day(val date: LocalDate) : AppSheet
    data class Event(
        val eventId: Long,
        val startMillis: Long? = null,
        val backToDay: LocalDate? = null,
    ) : AppSheet
    data class NewEvent(val defaultDate: LocalDate? = null) : AppSheet
    data class EditEvent(
        val eventId: Long,
        val startMillis: Long,
        val backToDay: LocalDate? = null,
    ) : AppSheet
}

data class VidnoUiState(
    val settings: WidgetSettings = WidgetSettings(),
    val today: LocalDate = LocalDate.now(),
    val nowMillis: Long = 0L,
    val zone: ZoneId = DateRules.systemZone(),
    val anchor: LocalDate = DateRules.mondayOf(LocalDate.now()),
    val phase: LoadPhase = LoadPhase.LOADING,
    val calendars: List<CalendarInfo> = emptyList(),
    val events: List<CalendarEvent> = emptyList(),
    val lastSyncedAtMillis: Long? = null,
    val isRefreshing: Boolean = false,
    val sheet: AppSheet? = null,
    val isSaving: Boolean = false,
    val operationError: String? = null,
    val message: String? = null,
    val loadError: String? = null,
) {
    val rangeStart: LocalDate get() = anchor
    val rangeEnd: LocalDate get() = anchor.plusDays(settings.weeks * 7L - 1)
    val isCalendar: Boolean get() = settings.form == WidgetForm.CALENDAR
}

private sealed interface PendingExternal {
    data class Day(val date: LocalDate) : PendingExternal
    data class Event(val id: Long, val startMillis: Long? = null) : PendingExternal
}

/**
 * App state machine. All repository access happens off the main thread; all
 * date math is delegated to DateRules so it is unit-testable without Android.
 */
class VidnoViewModel(
    private val repository: CalendarRepository,
    private val settingsStore: SettingsStore,
    private val clock: AppClock = SystemAppClock(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val autoTick: Boolean = true,
    private val onDataChanged: () -> Unit = {},
) : ViewModel() {

    private var zone: ZoneId = clock.zone()
    private val initialNow = clock.nowMillis()
    private val initialToday = Instant.ofEpochMilli(initialNow).atZone(zone).toLocalDate()
    private val initialSettings = settingsStore.settings.value
    private val _state = MutableStateFlow(
        VidnoUiState(
            settings = initialSettings,
            today = initialToday,
            nowMillis = initialNow,
            zone = zone,
            anchor = anchorFor(initialSettings, initialToday),
        ),
    )
    val state: StateFlow<VidnoUiState> = _state.asStateFlow()

    private var reloadJob: Job? = null
    private var observer: AutoCloseable? = null
    private var pendingExternal: PendingExternal? = null

    init {
        viewModelScope.launch {
            settingsStore.settings.collect { incoming ->
                val prev = _state.value
                val nextAnchor = anchorFor(incoming, prev.today)
                val changed = incoming != prev.settings || nextAnchor != prev.anchor
                _state.update { it.copy(settings = incoming, anchor = nextAnchor) }
                if (changed || prev.phase == LoadPhase.LOADING) reload()
            }
        }
        runCatching {
            observer = repository.registerChangeObserver {
                viewModelScope.launch {
                    delay(120)
                    reload()
                }
            }
        }
        if (autoTick) {
            viewModelScope.launch {
                while (isActive) {
                    delay(30_000)
                    refreshClock()
                }
            }
        }
    }

    private fun anchorFor(settings: WidgetSettings, today: LocalDate): LocalDate =
        settings.anchorMondayEpochDay?.let { DateRules.mondayOf(LocalDate.ofEpochDay(it)) }
            ?: DateRules.mondayOf(today)

    private fun queryBounds(s: VidnoUiState): Pair<Long, Long> {
        val start: LocalDate
        val endInclusive: LocalDate
        if (s.settings.form == WidgetForm.CALENDAR) {
            start = s.anchor
            endInclusive = s.anchor.plusDays(s.settings.weeks * 7L - 1)
        } else {
            start = s.today
            endInclusive = DateRules.upcomingEnd(s.today, s.settings.upcomingWeeks)
        }
        return DateRules.startOfDayMillis(start, s.zone) to
            DateRules.endOfDayExclusiveMillis(endInclusive, s.zone)
    }

    fun reload() {
        reloadJob?.cancel()
        reloadJob = viewModelScope.launch {
            syncZone()
            val snapshot = _state.value
            if (!repository.hasReadWritePermission()) {
                _state.update {
                    it.copy(
                        phase = LoadPhase.PERMISSION_REQUIRED,
                        calendars = emptyList(),
                        events = emptyList(),
                        isRefreshing = false,
                        loadError = null,
                    )
                }
                return@launch
            }
            _state.update {
                it.copy(
                    isRefreshing = true,
                    loadError = null,
                    phase = if (it.phase == LoadPhase.READY) LoadPhase.READY else LoadPhase.LOADING,
                )
            }
            try {
                val calendars = withContext(ioDispatcher) { repository.loadCalendars() }
                if (!isActive) return@launch
                if (calendars.isEmpty()) {
                    _state.update {
                        it.copy(
                            phase = LoadPhase.NO_GOOGLE_CALENDAR,
                            calendars = emptyList(),
                            events = emptyList(),
                            isRefreshing = false,
                        )
                    }
                    return@launch
                }
                val current = _state.value
                val (begin, end) = queryBounds(current)
                val events = withContext(ioDispatcher) { repository.loadEvents(begin, end) }
                if (!isActive) return@launch
                _state.update {
                    it.copy(
                        phase = LoadPhase.READY,
                        calendars = calendars,
                        events = events,
                        lastSyncedAtMillis = clock.nowMillis(),
                        isRefreshing = false,
                        loadError = null,
                    )
                }
                applyPendingExternal()
                runCatching { onDataChanged() }
            } catch (e: CancellationException) {
                // A newer reload() cancelled this one: it must not overwrite
                // fresh state or turn a routine cancellation into an error.
                throw e
            } catch (_: CalendarPermissionException) {
                _state.update { it.copy(phase = LoadPhase.PERMISSION_REQUIRED, isRefreshing = false) }
            } catch (_: SecurityException) {
                _state.update { it.copy(phase = LoadPhase.PERMISSION_REQUIRED, isRefreshing = false) }
            } catch (e: Exception) {
                val message = humanError(e)
                val prev = _state.value
                if (prev.phase == LoadPhase.READY) {
                    _state.update { it.copy(isRefreshing = false, message = "Не удалось обновить: $message") }
                } else {
                    _state.update { it.copy(phase = LoadPhase.ERROR, isRefreshing = false, loadError = message) }
                }
            }
        }
    }

    /** Called by the UI after the system permission dialog closes. */
    fun onPermissionResult() {
        reload()
    }

    private fun refreshClock() {
        val zoneChanged = syncZone()
        val now = clock.nowMillis()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val prev = _state.value
        val newAnchor = anchorFor(prev.settings, today)
        if (today != prev.today || zoneChanged) {
            _state.update { it.copy(nowMillis = now, today = today, anchor = newAnchor) }
            reload()
        } else {
            _state.update { it.copy(nowMillis = now) }
        }
    }

    /** Picks up a system time-zone change until the next process restart. */
    private fun syncZone(): Boolean {
        val current = clock.zone()
        if (current == zone) return false
        zone = current
        val now = clock.nowMillis()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        _state.update {
            it.copy(zone = zone, nowMillis = now, today = today, anchor = anchorFor(it.settings, today))
        }
        return true
    }

    // ---- sheet navigation -------------------------------------------------

    fun openSettings() {
        _state.update { it.copy(sheet = AppSheet.Settings, operationError = null) }
    }

    fun openNewEvent(defaultDate: LocalDate? = null) {
        _state.update {
            it.copy(sheet = AppSheet.NewEvent(defaultDate ?: it.today), operationError = null)
        }
    }

    fun openEventEditor(eventId: Long, startMillis: Long, backToDay: LocalDate? = null) {
        val event = _state.value.events.firstOrNull { it.id == eventId && it.startMillis == startMillis }
        if (event == null) {
            _state.update { it.copy(operationError = "Событие не найдено в Google Календаре") }
            return
        }
        val problem = editableBlockReason(event, "изменить")
        if (problem != null) {
            _state.update { it.copy(operationError = problem) }
            return
        }
        _state.update {
            it.copy(sheet = AppSheet.EditEvent(eventId, startMillis, backToDay), operationError = null)
        }
    }

    fun openDay(date: LocalDate) {
        _state.update { it.copy(sheet = AppSheet.Day(date), operationError = null) }
    }

    fun openEventFromUpcoming(eventId: Long, startMillis: Long) {
        _state.update { it.copy(sheet = AppSheet.Event(eventId, startMillis, null), operationError = null) }
    }

    fun openEventFromDay(eventId: Long, startMillis: Long, date: LocalDate) {
        _state.update { it.copy(sheet = AppSheet.Event(eventId, startMillis, date), operationError = null) }
    }

    fun dismissSheet() {
        _state.update { current ->
            val sheet = current.sheet
            val next = when (sheet) {
                is AppSheet.Event -> sheet.backToDay?.let { AppSheet.Day(it) }
                is AppSheet.EditEvent -> AppSheet.Event(sheet.eventId, sheet.startMillis, sheet.backToDay)
                else -> null
            }
            current.copy(sheet = next, operationError = null)
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    fun clearOperationError() {
        _state.update { it.copy(operationError = null) }
    }

    // ---- settings ---------------------------------------------------------

    fun setForm(form: WidgetForm) {
        settingsStore.update { it.copy(form = form) }
    }

    fun setWeeks(weeks: Int) {
        val normalized = DateRules.normalizeWeeks(weeks)
        settingsStore.update { it.copy(weeks = normalized) }
    }

    fun setHideWeekends(hide: Boolean) {
        settingsStore.update { it.copy(hideWeekends = hide) }
    }

    fun showWeekends() {
        settingsStore.update { it.copy(hideWeekends = false) }
    }

    fun setUpcomingWeeks(weeks: Int) {
        settingsStore.update { it.copy(upcomingWeeks = DateRules.normalizeUpcomingWeeks(weeks)) }
    }

    fun resetSettings() {
        settingsStore.reset()
    }

    fun previousRange() {
        val s = _state.value
        val target = DateRules.addWeeks(s.anchor, -1, s.settings.weeks)
        settingsStore.update { it.copy(anchorMondayEpochDay = target.toEpochDay()) }
    }

    fun nextRange() {
        val s = _state.value
        val target = DateRules.addWeeks(s.anchor, 1, s.settings.weeks)
        settingsStore.update { it.copy(anchorMondayEpochDay = target.toEpochDay()) }
    }

    fun goToToday() {
        settingsStore.update { it.copy(anchorMondayEpochDay = null) }
    }

    // ---- create / delete --------------------------------------------------

    fun addEvent(draft: EventDraft) {
        if (_state.value.isSaving) return
        if (draft.title.isBlank()) {
            _state.update { it.copy(operationError = "Введите название события") }
            return
        }
        if (draft.endMillis <= draft.startMillis) {
            _state.update { it.copy(operationError = "Окончание должно быть позже начала") }
            return
        }
        _state.update { it.copy(isSaving = true, operationError = null) }
        viewModelScope.launch {
            try {
                withContext(ioDispatcher) { repository.createEvent(draft) }
                _state.update {
                    it.copy(
                        isSaving = false,
                        sheet = null,
                        operationError = null,
                        message = "Событие добавлено в Google Календарь",
                    )
                }
                reload()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(isSaving = false, operationError = humanError(e)) }
            }
        }
    }

    fun updateEvent(eventId: Long, originalStartMillis: Long, draft: EventDraft) {
        val s = _state.value
        if (s.isSaving) return
        val event = s.events.firstOrNull { it.id == eventId && it.startMillis == originalStartMillis }
        if (event == null) {
            _state.update { it.copy(operationError = "Событие не найдено в Google Календаре") }
            return
        }
        val problem = editableBlockReason(event, "изменить")
        if (problem != null) {
            _state.update { it.copy(operationError = problem) }
            return
        }
        if (draft.title.isBlank()) {
            _state.update { it.copy(operationError = "Введите название события") }
            return
        }
        if (draft.endMillis <= draft.startMillis) {
            _state.update { it.copy(operationError = "Окончание должно быть позже начала") }
            return
        }
        commitEventUpdate(
            eventId = eventId,
            draft = draft,
            successMessage = "Событие изменено в Google Календаре",
        )
    }

    fun moveEventDate(eventId: Long, originalStartMillis: Long, newDate: LocalDate) {
        val s = _state.value
        if (s.isSaving) return
        val event = s.events.firstOrNull { it.id == eventId && it.startMillis == originalStartMillis }
        if (event == null) {
            _state.update { it.copy(operationError = "Событие не найдено в Google Календаре") }
            return
        }
        val problem = editableBlockReason(event, "перенести")
        if (problem != null) {
            _state.update { it.copy(operationError = problem) }
            return
        }
        if (DateRules.eventDate(event, s.zone) == newDate) {
            _state.update { it.copy(operationError = null, message = "Дата не изменилась") }
            return
        }
        commitEventUpdate(
            eventId = eventId,
            draft = DateRules.moveEventToDate(event, newDate, s.zone),
            successMessage = "Событие перенесено на ${DateRules.formatDateLong(newDate)}",
        )
    }

    private fun commitEventUpdate(
        eventId: Long,
        draft: EventDraft,
        successMessage: String,
    ) {
        _state.update { it.copy(isSaving = true, operationError = null) }
        viewModelScope.launch {
            try {
                val updated = withContext(ioDispatcher) { repository.updateEvent(eventId, draft) }
                if (!updated) {
                    _state.update { it.copy(isSaving = false, operationError = "Событие уже удалено") }
                    return@launch
                }
                _state.update {
                    it.copy(isSaving = false, sheet = null, operationError = null, message = successMessage)
                }
                reload()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(isSaving = false, operationError = humanError(e)) }
            }
        }
    }

    private fun editableBlockReason(event: CalendarEvent, action: String): String? = when {
        !event.rrule.isNullOrBlank() -> "Повторяющееся событие нельзя $action здесь"
        !event.canWrite -> "Календарь доступен только для чтения — $action недоступно"
        else -> null
    }

    fun deleteEvent(eventId: Long) {
        val event = _state.value.events.firstOrNull { it.id == eventId }
        if (event != null && !event.editable) {
            val problem = editableBlockReason(event, "удалить")!!
            _state.update { it.copy(operationError = problem) }
            return
        }
        if (_state.value.isSaving) return
        _state.update { it.copy(isSaving = true, operationError = null) }
        viewModelScope.launch {
            try {
                val deleted = withContext(ioDispatcher) { repository.deleteEvent(eventId) }
                if (!deleted) {
                    _state.update { it.copy(isSaving = false, operationError = "Событие уже удалено") }
                    return@launch
                }
                _state.update {
                    it.copy(isSaving = false, sheet = null, message = "Событие удалено из Google Календаря")
                }
                reload()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(isSaving = false, operationError = humanError(e)) }
            }
        }
    }

    // ---- widget deep links ------------------------------------------------

    fun openDayFromExternal(date: LocalDate) {
        if (_state.value.phase == LoadPhase.READY) openDay(date)
        else pendingExternal = PendingExternal.Day(date)
    }

    fun openEventFromExternal(eventId: Long, startMillis: Long? = null) {
        if (_state.value.phase == LoadPhase.READY) {
            val found = _state.value.events.firstOrNull {
                it.id == eventId && (startMillis == null || it.startMillis == startMillis)
            }
            if (found != null) {
                _state.update {
                    it.copy(
                        sheet = AppSheet.Event(eventId, found.startMillis, null),
                        operationError = null,
                    )
                }
            } else {
                _state.update { it.copy(message = "Событие не найдено в текущем диапазоне") }
            }
        } else {
            pendingExternal = PendingExternal.Event(eventId, startMillis)
        }
    }

    private fun applyPendingExternal() {
        val pending = pendingExternal ?: return
        val s = _state.value
        if (s.phase != LoadPhase.READY) return
        pendingExternal = null
        when (pending) {
            is PendingExternal.Day -> openDay(pending.date)
            is PendingExternal.Event -> {
                val found = s.events.firstOrNull {
                    it.id == pending.id && (pending.startMillis == null || it.startMillis == pending.startMillis)
                }
                if (found != null) {
                    _state.update {
                        it.copy(
                            sheet = AppSheet.Event(pending.id, found.startMillis, null),
                            operationError = null,
                        )
                    }
                } else {
                    _state.update { it.copy(message = "Событие не найдено в текущем диапазоне") }
                }
            }
        }
    }

    private fun humanError(error: Throwable): String = when (error) {
        is CalendarPermissionException, is SecurityException -> "Нет разрешения на доступ к календарю"
        is IllegalArgumentException, is IOException -> error.message ?: "Ошибка операции"
        is IllegalStateException -> error.message ?: "Операция недоступна"
        else -> "Не удалось выполнить операцию: ${error.message ?: "неизвестная ошибка"}"
    }

    override fun onCleared() {
        runCatching { observer?.close() }
        observer = null
        reloadJob?.cancel()
        settingsStore.close()
        super.onCleared()
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val repo = GoogleCalendarRepository(appContext)
                    val store = SettingsStore(appContext)
                    return VidnoViewModel(
                        repository = repo,
                        settingsStore = store,
                        onDataChanged = { VidnoWidgetProvider.requestRefresh(appContext) },
                    ) as T
                }
            }
        }
    }
}
