package ru.dsh.vidno.widget

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dsh.vidno.Fixtures
import ru.dsh.vidno.R
import ru.dsh.vidno.data.WidgetSettings
import ru.dsh.vidno.domain.DateRules
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetRendererTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val default = WidgetSettings()
    private val events = Fixtures.events()

    private fun apply(rv: android.widget.RemoteViews): View =
        rv.apply(context, FrameLayout(context))

    private fun allViews(root: View): List<View> = buildList {
        add(root)
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) addAll(allViews(root.getChildAt(i)))
        }
    }

    private fun View.byId(id: Int): View? = allViews(this).firstOrNull { it.id == id }
    private fun View.byIdOrThrow(id: Int): View = allViews(this).firstOrNull { it.id == id }!!
    private fun View.allTexts(): List<String> =
        allViews(this).filterIsInstance<TextView>().mapNotNull { it.text?.toString() }

    @Test
    fun calendarDefaultRendersThreeWeeksAndRange() {
        val rv = WidgetRenderer.buildCalendarRemoteViews(
            context, 1, Fixtures.nowMillis(), Fixtures.MSK, default, events, 720,
        )
        val root = apply(rv)
        assertEquals("21 дек — 10 янв", root.byIdOrThrow(R.id.widget_range).let { (it as TextView).text.toString() })
        assertEquals("3 недели · пн–вс", (root.byIdOrThrow(R.id.widget_meta) as TextView).text.toString())
        assertTrue((root.byIdOrThrow(R.id.widget_overline) as TextView).text.toString().contains("ДЕКАБРЬ"))
        assertEquals("Календарь", (root.byIdOrThrow(R.id.widget_wordmark) as TextView).text.toString())

        val weekSlots = listOf(
            R.id.widget_week_slot_1, R.id.widget_week_slot_2,
            R.id.widget_week_slot_3, R.id.widget_week_slot_4,
        ).map { root.byIdOrThrow(it) }
        assertEquals(View.VISIBLE, weekSlots[0].visibility)
        assertEquals(View.VISIBLE, weekSlots[1].visibility)
        assertEquals(View.VISIBLE, weekSlots[2].visibility)
        assertEquals(View.GONE, weekSlots[3].visibility)

        val dayNumbers = allViews(root).filter { it.id == R.id.widget_day_num }
            .map { (it as TextView).text.toString() }
        assertEquals(21, dayNumbers.size)
        assertEquals("21", dayNumbers.first())
        assertEquals("10", dayNumbers.last())
        assertTrue("28" in dayNumbers && "4" in dayNumbers)
        assertEquals(21, allViews(root).count { it.id == R.id.widget_day_root })

        // Today is highlighted, and the "+N" chip replaces overflow chips.
        val capacity = WidgetRenderer.eventCapacity(720, 3)
        val plus = allViews(root).filterIsInstance<TextView>().mapNotNull { it.text?.toString() }
            .filter { it.startsWith("+") }
        if (capacity < 5) assertEquals(listOf("+${5 - (capacity - 1)}"), plus) else assertTrue(plus.isEmpty())

        // Weekday header uses the Monday-first order.
        val weekdays = (1..7).map {
            root.byIdOrThrow(
                context.resources.getIdentifier("widget_wd_$it", "id", context.packageName),
            ).let { v -> (v as TextView).text.toString() }
        }
        assertEquals(listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс"), weekdays)
    }

    @Test
    fun hideWeekendsRemovesWeekendColumnsAndShowsTodayHiddenNote() {
        val saturday = LocalDateTime.of(LocalDate.parse("2026-12-26"), LocalTime.of(11, 0))
            .atZone(Fixtures.MSK).toInstant().toEpochMilli()
        val rv = WidgetRenderer.buildCalendarRemoteViews(
            context, 1, saturday, Fixtures.MSK, default.copy(hideWeekends = true), events, 720,
        )
        val root = apply(rv)
        assertEquals(15, allViews(root).count { it.id == R.id.widget_day_root })
        assertEquals(
            "3 недели · пн–пт",
            (root.byIdOrThrow(R.id.widget_meta) as TextView).text.toString(),
        )
        // Weekend day numbers are 26 and 27 in this range; they must not be in the grid.
        val numbers = allViews(root).filter { it.id == R.id.widget_day_num }
            .map { (it as TextView).text.toString() }
        assertFalse("26" in numbers)
        assertFalse("27" in numbers)
        assertEquals(View.GONE, root.byIdOrThrow(R.id.widget_wd_6).visibility)
        assertEquals(View.GONE, root.byIdOrThrow(R.id.widget_wd_7).visibility)
        val note = root.byIdOrThrow(R.id.widget_weekend_note) as TextView
        assertEquals(View.VISIBLE, note.visibility)
        assertTrue(note.text.contains("скрыт как выходной"))
        assertTrue(note.text.contains("Показать"))
    }

    @Test
    fun twoWeeksUseFourteenDaysAndHideRemainingWeekSlots() {
        val rv = WidgetRenderer.buildCalendarRemoteViews(
            context, 1, Fixtures.nowMillis(), Fixtures.MSK, default.copy(weeks = 2), events, 720,
        )
        val root = apply(rv)
        assertEquals(14, allViews(root).count { it.id == R.id.widget_day_root })
        assertEquals(View.GONE, root.byIdOrThrow(R.id.widget_week_slot_3).visibility)
        assertEquals(View.GONE, root.byIdOrThrow(R.id.widget_week_slot_4).visibility)
        assertEquals("2 недели · пн–вс", (root.byIdOrThrow(R.id.widget_meta) as TextView).text.toString())
        assertEquals("21 дек — 3 янв", (root.byIdOrThrow(R.id.widget_range) as TextView).text.toString())
    }

    @Test
    fun switchingRangeShowsTodayPillAndDoesNotLoseWeekdays() {
        val anchor = LocalDate.parse("2027-01-11")
        val rv = WidgetRenderer.buildCalendarRemoteViews(
            context, 1, Fixtures.nowMillis(), Fixtures.MSK,
            default.copy(anchorMondayEpochDay = anchor.toEpochDay()), events, 720,
        )
        val root = apply(rv)
        assertEquals(View.VISIBLE, root.byIdOrThrow(R.id.widget_today).visibility)
        assertEquals(21, allViews(root).count { it.id == R.id.widget_day_root })
        assertEquals("11–31 января", (root.byIdOrThrow(R.id.widget_range) as TextView).text.toString())
        // No events fall into this future range; also no crash from an empty grid.
        assertTrue(allViews(root).none { it.id == R.id.widget_chip_title })
    }

    @Test
    fun agendaRendersSevenDayRailGroupsRowsAndEndMarker() {
        val rv = WidgetRenderer.buildAgendaRemoteViews(
            context, 1, Fixtures.nowMillis(), Fixtures.MSK, default.copy(form = WidgetFormForTest.UPCOMING), events,
            widgetHeightDp = 3000,
        )
        val root = apply(rv)
        assertEquals("21–27 декабря · 12 событий", (root.byIdOrThrow(R.id.widget_agenda_meta) as TextView).text.toString())
        assertEquals(7, (root.byIdOrThrow(R.id.widget_rail) as ViewGroup).childCount)
        assertNotNull(root.byId(R.id.widget_agenda_list))
        val list = root.byIdOrThrow(R.id.widget_agenda_list) as ViewGroup
        assertTrue(list.childCount >= 8) // seven day groups (including today) + footer
        val texts = root.allTexts()
        assertTrue("Английский язык" in texts)
        assertTrue("Сегодня · пн, 21 декабря" in texts)
        assertTrue("Конец списка · вс, 27 декабря" in texts)
        assertTrue("Онлайн · 1 ч" in texts)
        // Today's rail item is highlighted.
        val rail = root.byIdOrThrow(R.id.widget_rail) as ViewGroup
        val todayRail = rail.getChildAt(0)
        assertNotNull(todayRail.background)
    }

    @Test
    fun agendaFitsPhoneHeightAndHonestlyCountsWhatDidNotFit() {
        val rv = WidgetRenderer.buildAgendaRemoteViews(
            context, 1, Fixtures.nowMillis(), Fixtures.MSK, default.copy(form = WidgetFormForTest.UPCOMING),
            events, widgetHeightDp = 720,
        )
        val root = apply(rv)
        val list = root.byIdOrThrow(R.id.widget_agenda_list) as ViewGroup
        assertTrue("expected a height-limited list, had ${list.childCount} children", list.childCount in 2 until 8)
        val texts = root.allTexts()
        assertTrue("Английский язык" in texts)
        assertTrue(texts.any { it.startsWith("Ещё ") && it.contains("откройте приложение") })
        assertFalse("Конец списка · вс, 27 декабря" in texts)
    }

    @Test
    fun agendaEmptyStateIsInformative() {
        val rv = WidgetRenderer.buildAgendaRemoteViews(
            context, 1, Fixtures.nowMillis(), Fixtures.MSK, default.copy(form = WidgetFormForTest.UPCOMING), emptyList(),
        )
        val root = apply(rv)
        val texts = root.allTexts()
        assertTrue("Неделя свободна" in texts)
        assertEquals("21–27 декабря · 0 событий", (root.byIdOrThrow(R.id.widget_agenda_meta) as TextView).text.toString())
        assertTrue(texts.any { it.contains("событий нет") })
        assertEquals(1, (root.byIdOrThrow(R.id.widget_agenda_list) as ViewGroup).childCount)
    }

    @Test
    fun agendaUsesTheSelectedUpcomingHorizon() {
        val twoWeeks = apply(
            WidgetRenderer.buildAgendaRemoteViews(
                context, 1, Fixtures.nowMillis(), Fixtures.MSK,
                default.copy(form = WidgetFormForTest.UPCOMING, upcomingWeeks = 2), events,
                widgetHeightDp = 3000,
            ),
        )
        assertEquals(
            "21 дек — 3 янв · 13 событий",
            (twoWeeks.byIdOrThrow(R.id.widget_agenda_meta) as TextView).text.toString(),
        )
        assertEquals("БЛИЖАЙШИЕ 2 НЕДЕЛИ", (twoWeeks.byIdOrThrow(R.id.widget_overline) as TextView).text.toString())
        assertTrue("Конец списка · вс, 3 января" in twoWeeks.allTexts())
        assertEquals(7, (twoWeeks.byIdOrThrow(R.id.widget_rail) as ViewGroup).childCount)

        val threeWeeks = apply(
            WidgetRenderer.buildAgendaRemoteViews(
                context, 1, Fixtures.nowMillis(), Fixtures.MSK,
                default.copy(form = WidgetFormForTest.UPCOMING, upcomingWeeks = 3), events,
                widgetHeightDp = 3000,
            ),
        )
        assertEquals(
            "21 дек — 10 янв · 16 событий",
            (threeWeeks.byIdOrThrow(R.id.widget_agenda_meta) as TextView).text.toString(),
        )
        assertTrue("Конец списка · вс, 10 января" in threeWeeks.allTexts())
        assertTrue("10 января" in threeWeeks.allTexts().joinToString(" "))
    }

    @Test
    fun agendaEmptyTitleFollowsTheSelectedHorizon() {
        val root = apply(
            WidgetRenderer.buildAgendaRemoteViews(
                context, 1, Fixtures.nowMillis(), Fixtures.MSK,
                default.copy(form = WidgetFormForTest.UPCOMING, upcomingWeeks = 2), emptyList(),
            ),
        )
        assertEquals("Две недели свободны", (root.byIdOrThrow(R.id.widget_empty_title) as TextView).text.toString())
        assertTrue(root.allTexts().any { it.contains("21 дек — 3 янв") })
    }

    @Test
    fun messageWidgetExplainsHowToRestoreTheWidget() {
        val rv = WidgetRenderer.buildMessage(context, 1, "Откройте BSplan и разрешите доступ к Google Календарю")
        val root = apply(rv)
        assertEquals(
            "Откройте BSplan и разрешите доступ к Google Календарю",
            (root.byIdOrThrow(R.id.widget_message_text) as TextView).text.toString(),
        )
        assertEquals("Открыть приложение", (root.byIdOrThrow(R.id.widget_message_button) as TextView).text.toString())
    }

    @Test
    fun capacityIsConservativeAndWithinDesignLimits() {
        assertEquals(4, WidgetRenderer.eventCapacity(720, 3))
        assertEquals(0, WidgetRenderer.eventCapacity(320, 3))
        assertEquals(0, WidgetRenderer.eventCapacity(240, 4))
        for (weeks in 2..4) {
            for (h in listOf(240, 320, 420, 720, 1000)) {
                val cap = WidgetRenderer.eventCapacity(h, weeks)
                assertTrue("capacity=$cap at h=$h,w=$weeks", cap in 0..8)
            }
        }
        assertTrue(WidgetRenderer.eventCapacity(720, 2) >= WidgetRenderer.eventCapacity(720, 4))
        assertTrue(WidgetRenderer.eventCapacity(1000, 3) >= WidgetRenderer.eventCapacity(720, 3))
    }

    @Test
    fun fourWeeksRenderTwentyEightDaysInFourSlots() {
        val rv = WidgetRenderer.buildCalendarRemoteViews(
            context, 1, Fixtures.nowMillis(), Fixtures.MSK, default.copy(weeks = 4), events, 720,
        )
        val root = apply(rv)
        assertEquals(28, allViews(root).count { it.id == R.id.widget_day_root })
        assertEquals(View.VISIBLE, root.byIdOrThrow(R.id.widget_week_slot_4).visibility)
        assertEquals("4 недели · пн–вс", (root.byIdOrThrow(R.id.widget_meta) as TextView).text.toString())
        assertEquals("21 дек — 17 янв", (root.byIdOrThrow(R.id.widget_range) as TextView).text.toString())
        val numbers = allViews(root).filter { it.id == R.id.widget_day_num }
            .map { (it as TextView).text.toString() }
        assertEquals("21", numbers.first())
        assertEquals("17", numbers.last())
    }

    @Test
    fun tinyWidgetWithZeroCapacityRendersNoOverflowingChips() {
        val rv = WidgetRenderer.buildCalendarRemoteViews(
            context, 1, Fixtures.nowMillis(), Fixtures.MSK, default, events, 320,
        )
        val root = apply(rv)
        assertEquals(0, WidgetRenderer.eventCapacity(320, 3))
        assertEquals(21, allViews(root).count { it.id == R.id.widget_day_root })
        assertEquals(0, allViews(root).count { it.id == R.id.widget_chip_title })
        assertTrue(root.allTexts().none { it.startsWith("+") })
    }

    @Test
    fun multiDayEventIsRepeatedInEveryOccupiedDayCell() {
        val firstDay = LocalDate.parse("2026-12-23")
        val base = events.first { it.title == "Английский язык" }
        val conference = base.copy(
            id = 7777L,
            title = "Конференция",
            startMillis = ru.dsh.vidno.domain.DateRules.allDayStartMillis(firstDay),
            endMillis = ru.dsh.vidno.domain.DateRules.allDayEndExclusiveMillis(firstDay.plusDays(3)),
            allDay = true,
            rrule = null,
        )
        val rv = WidgetRenderer.buildCalendarRemoteViews(
            context, 1, Fixtures.nowMillis(), Fixtures.MSK, default, events + conference, 720,
        )
        val root = apply(rv)
        assertEquals(
            3,
            allViews(root).count { it.id == R.id.widget_chip_title && (it as TextView).text.toString() == "Конференция" },
        )
    }

    @Test
    fun agendaFooterCountsUnshownOccurrencesNotRepeatedMultiDayRows() {
        val base = events.first { it.title == "Английский язык" }
        fun timed(id: Long, title: String, date: LocalDate, hour: Int): ru.dsh.vidno.data.CalendarEvent {
            val start = date.atTime(hour, 0).atZone(Fixtures.MSK).toInstant().toEpochMilli()
            return base.copy(
                id = id, title = title, allDay = false,
                startMillis = start, endMillis = start + 60 * 60_000,
                location = null, description = null, rrule = null,
            )
        }
        val marathon = base.copy(
            id = 900L, title = "Марафон", allDay = true,
            startMillis = DateRules.allDayStartMillis(LocalDate.parse("2026-12-21")),
            endMillis = DateRules.allDayEndExclusiveMillis(LocalDate.parse("2026-12-23")),
            location = null, description = null, rrule = null,
        )
        val custom = listOf(
            marathon,
            timed(901L, "A", LocalDate.parse("2026-12-22"), 9),
            timed(902L, "B", LocalDate.parse("2026-12-22"), 10),
            timed(903L, "C", LocalDate.parse("2026-12-23"), 9),
            timed(904L, "D", LocalDate.parse("2026-12-23"), 10),
            timed(905L, "E", LocalDate.parse("2026-12-24"), 9),
            timed(906L, "F", LocalDate.parse("2026-12-25"), 9),
            timed(907L, "G", LocalDate.parse("2026-12-26"), 9),
        )
        val rv = WidgetRenderer.buildAgendaRemoteViews(
            context, 1, Fixtures.nowMillis(), Fixtures.MSK, default, custom, widgetHeightDp = 720,
        )
        val root = apply(rv)
        val texts = root.allTexts()
        // Марафон занимает два дня и даёт две строки, но это одна и та же
        // occurrence. Показано 6 разных occurrences, F и G не поместились.
        assertTrue("footer in $texts", "Ещё 2 события — откройте приложение" in texts)
        assertTrue(texts.any { it == "Марафон" })
    }

    @Test
    fun reapplyingCalendarRemoteViewsToSameHostDoesNotDuplicateWeeks() {
        val host = FrameLayout(context)
        val first = WidgetRenderer.buildCalendarRemoteViews(
            context, 1, Fixtures.nowMillis(), Fixtures.MSK, default, events, 720,
        ).apply(context, host)
        host.addView(first)
        assertEquals(21, allViews(first).count { it.id == R.id.widget_day_root })

        // AppWidgetHostView re-applies new RemoteViews to the same view tree on
        // every refresh; addView alone appends and duplicated the whole grid on
        // the real S23 launcher.
        WidgetRenderer.buildCalendarRemoteViews(
            context, 1, Fixtures.nowMillis(), Fixtures.MSK, default, events, 720,
        ).reapply(context, first)
        assertEquals(21, allViews(first).count { it.id == R.id.widget_day_root })
        assertEquals(21, allViews(first).count { it.id == R.id.widget_day_num })
        assertEquals(1, allViews(first).count { it.id == R.id.widget_range })
    }
}

/** Small indirection to keep the import list short in this test. */
private object WidgetFormForTest {
    val UPCOMING = ru.dsh.vidno.data.WidgetForm.UPCOMING
}
