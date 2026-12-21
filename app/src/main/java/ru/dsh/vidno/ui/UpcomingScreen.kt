package ru.dsh.vidno.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import ru.dsh.vidno.R
import ru.dsh.vidno.data.CalendarEvent
import ru.dsh.vidno.domain.DateRules
import ru.dsh.vidno.ui.components.SoftDivider
import ru.dsh.vidno.ui.components.Topline
import ru.dsh.vidno.ui.components.eventBaseColor
import ru.dsh.vidno.ui.components.eventInk
import ru.dsh.vidno.ui.theme.Onest
import ru.dsh.vidno.ui.theme.VidnoIcon
import ru.dsh.vidno.ui.theme.VidnoShapes
import ru.dsh.vidno.ui.theme.VidnoText
import ru.dsh.vidno.ui.theme.vidnoColors
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

private data class UpcomingDay(val date: LocalDate, val events: List<CalendarEvent>)

@Composable
fun UpcomingScreen(
    state: VidnoUiState,
    onSettings: () -> Unit,
    onAdd: () -> Unit,
    onEvent: (CalendarEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = vidnoColors()
    val today = state.today
    val upcomingWeeks = DateRules.normalizeUpcomingWeeks(state.settings.upcomingWeeks)
    val horizonEnd = DateRules.upcomingEnd(today, upcomingWeeks)
    val upcoming = remember(state.events, state.today, state.nowMillis, state.zone, upcomingWeeks) {
        DateRules.upcomingEvents(state.events, state.today, state.nowMillis, state.zone, upcomingWeeks)
    }
    val byDate = remember(upcoming, state.today, state.zone) {
        DateRules.eventsByDate(upcoming, state.zone, state.today, horizonEnd)
    }
    val horizonDates = remember(today, upcomingWeeks) {
        (0 until upcomingWeeks * 7).map { today.plusDays(it.toLong()) }
    }
    val dayGroups = remember(byDate, today) {
        horizonDates.map { date -> UpcomingDay(date, byDate[date].orEmpty()) }
            .filter { it.events.isNotEmpty() }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var currentRailDate by remember(today, state.settings.form, upcomingWeeks) {
        mutableStateOf(dayGroups.firstOrNull()?.date ?: today)
    }

    LaunchedEffect(listState, dayGroups) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { index ->
                dayGroups.getOrNull(index)?.date?.let { currentRailDate = it }
            }
    }

    Column(modifier = modifier.fillMaxSize().testTag("upcoming-screen")) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 2.dp)) {
            Topline(
                showSettingsDot = state.settings.weeks != DateRules.DEFAULT_WEEKS ||
                    state.settings.hideWeekends ||
                    state.settings.upcomingWeeks != DateRules.UPCOMING_DEFAULT_WEEKS,
                onSettings = onSettings,
                onAdd = onAdd,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = DateRules.upcomingOverline(upcomingWeeks),
                style = VidnoText.overline,
                color = c.accentText,
            )
            Text(
                text = "Предстоящие",
                style = VidnoText.titleUpcoming,
                color = c.ink,
                modifier = Modifier.testTag("up-title"),
            )
            Text(
                text = DateRules.formatUpcomingMeta(today, upcoming.size, upcomingWeeks),
                style = VidnoText.meta,
                color = c.muted,
                modifier = Modifier.padding(top = 3.dp).testTag("upcoming-meta"),
            )
        }

        Spacer(Modifier.height(8.dp))
        DayRail(
            dates = horizonDates,
            today = today,
            current = currentRailDate,
            byDate = byDate,
            onSelect = { date ->
                currentRailDate = date
                val index = dayGroups.indexOfFirst { it.date == date }
                if (index >= 0) scope.launch { listState.animateScrollToItem(index) }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(56.dp),
        )

        if (dayGroups.isEmpty()) {
            EmptyUpcoming(
                today = today,
                weeks = upcomingWeeks,
                onAdd = onAdd,
                modifier = Modifier.fillMaxWidth().weight(1f).testTag("empty-upcoming"),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f).testTag("agenda-list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                itemsIndexed(dayGroups, key = { _, day -> day.date.toString() }) { _, day ->
                    DayGroup(day, today, state.zone, onEvent)
                }
                item(key = "horizon-end") {
                    HorizonEnd(horizonEnd)
                }
            }
        }
    }
}

@Composable
private fun DayRail(
    dates: List<LocalDate>,
    today: LocalDate,
    current: LocalDate,
    byDate: Map<LocalDate, List<CalendarEvent>>,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = vidnoColors()
    BoxWithConstraints(modifier = modifier) {
        val cellWidth = maxWidth / 7
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .horizontalScroll(rememberScrollState())
                .testTag("day-rail"),
        ) {
            dates.forEach { date ->
            val isToday = date == today
            val isViewing = date == current
            val isWeekend = date.dayOfWeek.value >= 6
            val hasEvents = !byDate[date].isNullOrEmpty()
            val bg = when {
                isToday -> c.accent
                isViewing -> c.accentSoft
                else -> Color.Transparent
            }
            val weekdayColor = when {
                isToday -> Color.White.copy(alpha = .92f)
                isWeekend -> c.weekend
                isViewing -> c.accentText
                else -> c.muted
            }
            val numberColor = when {
                isToday -> Color.White
                isWeekend -> c.weekend
                isViewing -> c.accentText
                else -> c.ink
            }
            val count = byDate[date].orEmpty().size
            val countPart = if (count > 0) DateRules.eventsCountLabel(count) else "событий нет"
            Box(
                modifier = Modifier
                    .width(cellWidth)
                    .fillMaxHeight()
                    .clip(VidnoShapes.rail)
                    .background(bg)
                    .clickable(role = Role.Button) { onSelect(date) }
                    .semantics {
                        contentDescription = "${DateRules.weekdayFull(date.dayOfWeek)}, " +
                            "${DateRules.formatDateLong(date)}, $countPart. Перейти к дню."
                    }
                    .testTag("rail-$date"),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = DateRules.weekdayShort(date.dayOfWeek),
                        color = weekdayColor,
                        fontFamily = Onest,
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = date.dayOfMonth.toString(),
                        color = numberColor,
                        fontFamily = Onest,
                        fontSize = 15.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.39).sp,
                    )
                    Box(
                        Modifier
                            .padding(top = 2.dp)
                            .size(3.5.dp)
                            .background(
                                when {
                                    isToday && hasEvents -> Color.White.copy(alpha = .92f)
                                    hasEvents -> c.accent
                                    else -> Color.Transparent
                                },
                                CircleShape,
                            ),
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun DayGroup(
    day: UpcomingDay,
    today: LocalDate,
    zone: ZoneId,
    onEvent: (CalendarEvent) -> Unit,
) {
    val c = vidnoColors()
    val isToday = day.date == today
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(bottom = 6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = DateRules.relativeDayTitle(day.date, today),
                style = VidnoText.groupTitle,
                color = if (isToday) c.accentText else c.ink,
                maxLines = 1,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = DateRules.formatUpcomingGroupDate(day.date, today),
                color = c.muted,
                fontFamily = Onest,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = DateRules.eventsCountLabel(day.events.size),
                color = c.faint,
                fontFamily = Onest,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = VidnoShapes.card,
            color = c.surface,
            border = BorderStroke(1.dp, c.line),
            shadowElevation = if (c.isDark) 0.dp else 1.dp,
        ) {
            Column {
                day.events.forEachIndexed { index, event ->
                    AgendaEventRow(
                        event = event,
                        zone = zone,
                        onClick = { onEvent(event) },
                    )
                    if (index != day.events.lastIndex) {
                        SoftDivider()
                    }
                }
            }
        }
    }
}

@Composable
fun AgendaEventRow(
    event: CalendarEvent,
    zone: ZoneId,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = vidnoColors()
    val base = eventBaseColor(event, c)
    val ink = eventInk(event, c)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("agenda-row-${event.id}-${event.startMillis}")
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.width(46.dp), contentAlignment = Alignment.CenterEnd) {
            Text(
                text = if (event.allDay) "Весь день" else DateRules.formatTime(event.startMillis, zone),
                color = ink,
                fontFamily = Onest,
                fontSize = if (event.allDay) 9.sp else 11.5.sp,
                lineHeight = if (event.allDay) 12.sp else 18.sp,
                fontWeight = FontWeight(650),
                letterSpacing = (-0.1).sp,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(base, RoundedCornerShape(100)),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = event.title,
                style = VidnoText.rowTitle,
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = DateRules.eventSubtitle(event, zone),
                style = VidnoText.rowSub,
                color = c.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun HorizonEnd(end: LocalDate) {
    val c = vidnoColors()
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(Modifier.weight(1f), color = c.line)
        Text(
            text = "Конец списка · ${DateRules.weekdayShort(end.dayOfWeek)}, ${DateRules.formatDateLong(end)}",
            color = c.faint,
            fontFamily = Onest,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp),
        )
        HorizontalDivider(Modifier.weight(1f), color = c.line)
    }
}

@Composable
private fun EmptyUpcoming(
    today: LocalDate,
    weeks: Int,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = vidnoColors()
    val end = DateRules.upcomingEnd(today, weeks)
    Column(
        modifier = modifier.padding(horizontal = 26.dp).padding(bottom = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.size(100.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(82.dp)
                    .rotate(-9f)
                    .background(c.art, RoundedCornerShape(29.dp)),
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 2.dp)
                    .size(width = 42.dp, height = 12.dp)
                    .rotate(24f)
                    .background(c.accent.copy(alpha = .27f), RoundedCornerShape(100)),
            )
            Box(
                Modifier
                    .size(64.dp)
                    .rotate(3f)
                    .background(c.surface, RoundedCornerShape(21.dp))
                    .border(1.dp, c.line, RoundedCornerShape(21.dp)),
                contentAlignment = Alignment.Center,
            ) {
                VidnoIcon(R.drawable.ic_calendar, tint = c.accentText, size = 29.dp)
            }
        }
        Spacer(Modifier.height(17.dp))
        Text(
            text = DateRules.upcomingEmptyTitle(weeks),
            color = c.ink,
            fontFamily = Onest,
            fontSize = 22.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.77).sp,
        )
        Text(
            text = "На ${DateRules.formatRangeShort(today, end)} событий нет.\nХорошее время, чтобы отдохнуть или добавить планы.",
            color = c.muted,
            fontFamily = Onest,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .height(44.dp)
                .clip(RoundedCornerShape(100))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(100))
                .clickable(role = Role.Button, onClick = onAdd)
                .padding(start = 12.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            VidnoIcon(R.drawable.ic_plus, tint = c.accentText, size = 14.dp)
            Text(
                text = "Добавить событие",
                color = c.ink,
                fontFamily = Onest,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight(650),
            )
        }
    }
}
