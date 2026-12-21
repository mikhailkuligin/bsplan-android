package ru.dsh.vidno.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dsh.vidno.Fixtures
import ru.dsh.vidno.data.SettingsStore
import ru.dsh.vidno.data.WidgetForm
import ru.dsh.vidno.data.WidgetSettings
import ru.dsh.vidno.domain.DateRules
import ru.dsh.vidno.domain.FixedAppClock
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VidnoUiTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context

    @Before
    fun clearPrefs() {
        context = ApplicationProvider.getApplicationContext()
        SettingsStore.prefs(context).edit().clear().commit()
    }

    private fun newVm(repo: FakeCalendarRepository, now: Long = Fixtures.nowMillis()): VidnoViewModel =
        VidnoViewModel(
            repository = repo,
            settingsStore = SettingsStore(context),
            clock = FixedAppClock(now, Fixtures.MSK),
            ioDispatcher = Dispatchers.Unconfined,
            autoTick = false,
            onDataChanged = {},
        )

    private fun launch(repo: FakeCalendarRepository = FakeCalendarRepository()): VidnoViewModel {
        val vm = newVm(repo)
        rule.setContent { VidnoApp(vm) }
        rule.waitForIdle()
        return vm
    }

    private fun waitTag(tag: String) {
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitText(text: String) {
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun assertNoTag(tag: String) {
        assertEquals(0, rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun calendarRendersThreeWeekGridWithRangeAndToday() {
        val vm = launch()
        waitTag("calendar-screen")
        rule.onNodeWithTag("calendar-screen").assertIsDisplayed()
        rule.onNodeWithTag("range-title").assertIsDisplayed()
        rule.onNodeWithText("21 дек — 10 янв").assertIsDisplayed()
        rule.onNodeWithText("3 недели · пн–вс").assertIsDisplayed()
        rule.onNodeWithTag("day-2026-12-21").assertIsDisplayed()
        rule.onNodeWithTag("day-2027-01-10").assertExists()
        assertNoTag("day-2026-12-20")
        assertNoTag("day-2027-01-11")
        rule.onNodeWithTag("weekday-row").assertExists()
        assertTrue(vm.state.value.phase == LoadPhase.READY)
    }

    @Test
    fun settingsLiveChangesThenUpcomingAndResetFromSheet() {
        val vm = launch()
        waitTag("calendar-screen")
        rule.onNodeWithContentDescription("Настройки виджета").performClick()
        waitTag("settings-sheet")
        rule.onNodeWithTag("weeks-2").performClick()
        rule.waitForIdle()
        assertEquals(2, vm.state.value.settings.weeks)
        rule.onNodeWithTag("hide-weekends").performClick()
        rule.waitForIdle()
        assertTrue(vm.state.value.settings.hideWeekends)

        rule.onNodeWithTag("form-upcoming").performClick()
        waitTag("upcoming-screen")
        assertEquals(WidgetForm.UPCOMING, vm.state.value.settings.form)
        rule.onNodeWithTag("settings-done").performClick()
        rule.waitUntil(8_000) { vm.state.value.sheet == null }
        rule.waitForIdle()
        waitText("21–27 декабря · 12 событий")
        rule.onNodeWithText("Предстоящие").assertIsDisplayed()

        rule.onNodeWithContentDescription("Настройки виджета").performClick()
        waitTag("settings-sheet")
        rule.onNodeWithTag("form-calendar").performClick()
        rule.waitForIdle()
        assertEquals(WidgetForm.CALENDAR, vm.state.value.settings.form)
        awaitState { vm.state.value.settings.weeks == 2 && vm.state.value.settings.hideWeekends }
        rule.onNodeWithTag("reset-settings").performClick()
        awaitState { vm.state.value.settings == WidgetSettings() }
        rule.onNodeWithTag("settings-done").performClick()
        rule.waitUntil(8_000) { vm.state.value.sheet == null }
        rule.waitForIdle()
        waitTag("calendar-screen")
        waitText("3 недели · пн–вс")
        rule.onNodeWithTag("day-2026-12-27").assertExists()
    }

    @Test
    fun upcomingHorizonChoiceChangesListAndRail() {
        val vm = launch()
        waitTag("calendar-screen")
        rule.onNodeWithContentDescription("Настройки виджета").performClick()
        waitTag("settings-sheet")
        rule.onNodeWithTag("form-upcoming").performClick()
        awaitState { vm.state.value.settings.form == WidgetForm.UPCOMING }

        rule.onNodeWithTag("upcoming-weeks-2").performScrollTo().performClick()
        awaitState { vm.state.value.settings.upcomingWeeks == 2 }
        rule.onNodeWithTag("upcoming-meta").assertTextEquals("21 дек — 3 янв · 13 событий")

        rule.onNodeWithTag("upcoming-weeks-3").performScrollTo().performClick()
        awaitState { vm.state.value.settings.upcomingWeeks == 3 }
        rule.onNodeWithTag("upcoming-meta").assertTextEquals("21 дек — 10 янв · 16 событий")

        rule.onNodeWithTag("settings-done").performScrollTo().performClick()
        rule.waitUntil(8_000) { vm.state.value.sheet == null }
        rule.waitForIdle()
        waitTag("upcoming-screen")
        rule.onNodeWithTag("upcoming-meta").assertTextEquals("21 дек — 10 янв · 16 событий")
        rule.onNodeWithTag("rail-2027-01-10").assertExists()

        rule.onNodeWithContentDescription("Настройки виджета").performClick()
        waitTag("settings-sheet")
        rule.onNodeWithTag("upcoming-weeks-1").performScrollTo().performClick()
        awaitState { vm.state.value.settings.upcomingWeeks == 1 }
        rule.onNodeWithTag("settings-done").performScrollTo().performClick()
        rule.waitUntil(8_000) { vm.state.value.sheet == null }
        rule.waitForIdle()
        waitText("21–27 декабря · 12 событий")
    }

    @Test
    fun daySheetToEventDetailAndBack() {
        val vm = launch()
        waitTag("day-2026-12-21")
        rule.onNodeWithTag("day-2026-12-21").performClick()
        waitTag("day-sheet")
        rule.onNodeWithTag("day-sheet-title").assertTextEquals("21 декабря")
        rule.onNode(
            hasText("Английский язык") and hasClickAction() and hasAnyAncestor(hasTestTag("day-sheet")),
        ).performClick()
        waitTag("event-sheet")
        rule.onNodeWithTag("event-detail-title").assertTextEquals("Английский язык")
        rule.onNodeWithText("17:00–18:00 · 1 ч").assertIsDisplayed()
        rule.onNodeWithContentDescription("Назад к дню").performClick()
        waitTag("day-sheet")
        assertTrue(vm.state.value.sheet is AppSheet.Day)
        rule.onNodeWithTag("day-done").performClick()
        rule.waitUntil(8_000) { vm.state.value.sheet == null }
        rule.waitForIdle()
        waitTag("calendar-screen")
        assertNoTag("day-sheet")
    }

    @Test
    fun newEventValidationThenSave() {
        val repo = FakeCalendarRepository()
        val vm = launch(repo)
        waitTag("calendar-screen")
        rule.onNodeWithContentDescription("Новое событие").performClick()
        waitTag("new-event-sheet")
        rule.onNodeWithTag("new-event-allday").assertIsOn()
        assertNoTag("new-event-start")
        assertNoTag("new-event-end")
        rule.onNodeWithTag("new-event-save").performClick()
        waitTag("new-event-error")
        rule.onNodeWithText("Введите название события").assertIsDisplayed()
        assertEquals(0, repo.createdDrafts.size)

        rule.onNodeWithTag("new-event-title").performTextInput("Позвонить врачу")
        rule.waitForIdle()
        rule.onNodeWithTag("new-event-allday").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("new-event-start").assertExists()
        rule.onNodeWithTag("new-event-end").assertExists()
        rule.onNodeWithTag("new-event-allday").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("new-event-save").performClick()
        rule.waitUntil(8_000) { vm.state.value.sheet == null }
        rule.waitForIdle()
        assertEquals(1, repo.createdDrafts.size)
        assertEquals("Позвонить врачу", repo.createdDrafts.single().title)
        assertTrue(repo.createdDrafts.single().allDay)
        assertEquals(DateRules.allDayStartMillis(Fixtures.today), repo.createdDrafts.single().startMillis)
        assertEquals(
            DateRules.allDayEndExclusiveMillis(Fixtures.today.plusDays(1)),
            repo.createdDrafts.single().endMillis,
        )
        assertTrue(repo.createdDrafts.single().endMillis > repo.createdDrafts.single().startMillis)
        assertEquals(1L, repo.createdDrafts.single().calendarId)
        assertTrue(vm.state.value.events.any { it.title == "Позвонить врачу" })
        waitTag("calendar-screen")
    }

    @Test
    fun eventCanBeEditedFromDetailSheet() {
        val repo = FakeCalendarRepository()
        val vm = launch(repo)
        waitTag("day-2026-12-21")
        rule.onNodeWithTag("day-2026-12-21").performClick()
        waitTag("day-sheet")
        rule.onNode(
            hasText("Ужин с семьёй") and hasClickAction() and hasAnyAncestor(hasTestTag("day-sheet")),
        ).performClick()
        waitTag("event-sheet")
        val original = repo.events.first { it.title == "Ужин с семьёй" }
        assertTrue(rule.onAllNodesWithTag("move-event-date", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())

        rule.onNodeWithTag("edit-event").performClick()
        waitTag("edit-event-sheet")
        rule.onNodeWithTag("new-event-title").assertTextContains("Ужин с семьёй")
        rule.onNodeWithContentDescription("Закрыть редактирование события").performClick()
        waitTag("event-sheet")
        assertTrue(vm.state.value.sheet is AppSheet.Event)

        rule.onNodeWithTag("edit-event").performClick()
        waitTag("edit-event-sheet")
        rule.onNodeWithTag("new-event-title").performTextReplacement("Ужин с друзьями")
        rule.waitForIdle()
        rule.onNodeWithTag("new-event-save").performClick()
        rule.waitUntil(8_000) { vm.state.value.sheet == null }
        rule.waitForIdle()
        assertEquals(1, repo.updatedDrafts.size)
        val (updatedId, draft) = repo.updatedDrafts.single()
        assertEquals(original.id, updatedId)
        assertEquals("Ужин с друзьями", draft.title)
        assertEquals(original.startMillis, draft.startMillis)
        assertEquals(original.endMillis, draft.endMillis)
        assertFalse(draft.allDay)
        assertEquals("Событие изменено в Google Календаре", vm.state.value.message)
        assertTrue(vm.state.value.events.any { it.id == original.id && it.title == "Ужин с друзьями" })
    }

    @Test
    fun deletingAnEventRequiresConfirmation() {
        val repo = FakeCalendarRepository()
        val vm = launch(repo)
        waitTag("calendar-screen")
        val target = repo.events.first { it.title == "Ужин с семьёй" }
        rule.onNodeWithTag("day-2026-12-21").performClick()
        waitTag("day-sheet")
        rule.onNode(
            hasText("Ужин с семьёй") and hasClickAction() and hasAnyAncestor(hasTestTag("day-sheet")),
        ).performClick()
        waitTag("event-sheet")
        rule.onNodeWithTag("delete-event").performClick()
        waitTag("confirm-delete")
        rule.onNodeWithTag("confirm-delete").performClick()
        rule.waitUntil(8_000) { vm.state.value.sheet == null }
        rule.waitForIdle()
        assertEquals(listOf(target.id), repo.deletedIds)
        assertEquals("Событие удалено из Google Календаря", vm.state.value.message)
        assertFalse(repo.events.any { it.id == target.id })
        waitTag("calendar-screen")
    }

    @Test
    fun upcomingScrollsToCinemaEventAndOpensDetails() {
        SettingsStore.edit(context) { it.copy(form = WidgetForm.UPCOMING) }
        val vm = launch()
        waitTag("upcoming-screen")
        waitText("21–27 декабря · 12 событий")
        rule.onNodeWithTag("rail-2026-12-21").assertIsDisplayed()
        rule.onNodeWithTag("agenda-list").performScrollToNode(hasText("Кино с Леной"))
        rule.waitForIdle()
        rule.onNode(hasText("Кино с Леной") and hasClickAction()).performClick()
        waitTag("event-sheet")
        rule.onNodeWithTag("event-detail-title").assertTextEquals("Кино с Леной")
        rule.onNodeWithText("19:00–21:10 · 2 ч 10 мин").assertIsDisplayed()
        rule.onNodeWithContentDescription("Закрыть событие").performClick()
        rule.waitUntil(8_000) { vm.state.value.sheet == null }
        rule.waitForIdle()
        waitTag("upcoming-screen")
    }

    @Test
    fun emptyUpcomingOffersAddingEvent() {
        SettingsStore.edit(context) { it.copy(form = WidgetForm.UPCOMING) }
        val repo = FakeCalendarRepository(events = mutableListOf())
        val vm = launch(repo)
        waitTag("empty-upcoming")
        rule.onNodeWithText("Неделя свободна").assertIsDisplayed()
        waitText("0 событий")
        rule.onNode(hasText("Добавить событие") and hasClickAction()).performClick()
        waitTag("new-event-sheet")
        assertNotNull(vm.state.value.sheet)
    }

    @Test
    fun permissionGateToCalendarAfterGrant() {
        val repo = FakeCalendarRepository(permission = false)
        val vm = launch(repo)
        waitTag("permission-request")
        rule.onNodeWithTag("permission-request").assertIsDisplayed()
        waitText("Google Календарь")
        assertTrue(vm.state.value.phase == LoadPhase.PERMISSION_REQUIRED)
        repo.permission = true
        rule.runOnIdle { vm.reload() }
        waitTag("calendar-screen")
        assertEquals(LoadPhase.READY, vm.state.value.phase)
    }

    @Test
    fun noGoogleGateRetryLoadsAfterAccountCalendarAppears() {
        val repo = FakeCalendarRepository(calendars = emptyList())
        val vm = launch(repo)
        waitTag("no-google-retry")
        rule.onNodeWithTag("no-google-retry").assertIsDisplayed()
        assertEquals(LoadPhase.NO_GOOGLE_CALENDAR, vm.state.value.phase)
        repo.calendars = Fixtures.calendars()
        rule.onNodeWithTag("no-google-retry").performClick()
        waitTag("calendar-screen")
        assertEquals(LoadPhase.READY, vm.state.value.phase)
    }

    @Test
    fun rangeArrowsMoveWeeksAndTodayReturns() {
        val vm = launch()
        waitTag("calendar-screen")
        rule.onNodeWithContentDescription("Следующие 3 недели").performClick()
        rule.waitForIdle()
        assertEquals(java.time.LocalDate.parse("2027-01-11"), vm.state.value.anchor)
        rule.onNodeWithContentDescription("Предыдущие 3 недели").performClick()
        rule.waitForIdle()
        assertEquals(Fixtures.today, vm.state.value.anchor)
        rule.onNodeWithContentDescription("Следующие 3 недели").performClick()
        waitTag("today-link")
        rule.onNodeWithTag("today-link").performClick()
        rule.waitForIdle()
        assertEquals(Fixtures.today, vm.state.value.anchor)
        assertNull(vm.state.value.settings.anchorMondayEpochDay)
    }

    @Test
    fun horizontalSwipeMovesCalendarRange() {
        val vm = launch()
        waitTag("calendar-screen")
        rule.onNodeWithTag("calendar-screen").performTouchInput { swipeLeft() }
        awaitState { vm.state.value.anchor == LocalDate.parse("2027-01-11") }
        rule.onNodeWithTag("calendar-screen").performTouchInput { swipeRight() }
        awaitState { vm.state.value.anchor == Fixtures.today }
    }

    @Test
    fun fourWeekModeRendersTwentyEightDays() {
        val vm = launch()
        waitTag("calendar-screen")
        rule.onNodeWithContentDescription("Настройки виджета").performClick()
        waitTag("settings-sheet")
        rule.onNodeWithTag("weeks-4").performClick()
        rule.waitForIdle()
        assertEquals(4, vm.state.value.settings.weeks)
        rule.onNodeWithTag("settings-done").performClick()
        rule.waitUntil(8_000) { vm.state.value.sheet == null }
        rule.waitForIdle()
        waitText("4 недели · пн–вс")
        rule.onNodeWithTag("day-2027-01-17").assertExists()
        assertNoTag("day-2027-01-18")
    }

    private fun awaitState(predicate: () -> Boolean) {
        rule.waitUntil(timeoutMillis = 8_000) { predicate() }
        rule.waitForIdle()
    }
}
