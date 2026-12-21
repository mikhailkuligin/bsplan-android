package ru.dsh.vidno.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dsh.vidno.R
import ru.dsh.vidno.data.CalendarEvent
import ru.dsh.vidno.domain.DateRules
import ru.dsh.vidno.ui.components.CircleButtonStyle
import ru.dsh.vidno.ui.components.CircleIconButton
import ru.dsh.vidno.ui.components.Topline
import ru.dsh.vidno.ui.components.eventBaseColor
import ru.dsh.vidno.ui.components.eventTint
import ru.dsh.vidno.ui.theme.Onest
import ru.dsh.vidno.ui.theme.VidnoShapes
import ru.dsh.vidno.ui.theme.VidnoText
import ru.dsh.vidno.ui.theme.vidnoColors
import java.time.LocalDate
import java.util.Locale

private enum class GridDensity(val chipGap: Dp, val barWidth: Dp, val dayRadius: Dp) {
    TWO(2.5.dp, 2.5.dp, 14.dp),
    THREE(2.dp, 2.dp, 14.dp),
    FOUR(1.dp, 2.dp, 11.dp);

    companion object {
        fun of(weeks: Int): GridDensity = when (weeks) {
            2 -> TWO
            4 -> FOUR
            else -> THREE
        }
    }
}

@Composable
fun CalendarScreen(
    state: VidnoUiState,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onSettings: () -> Unit,
    onAdd: () -> Unit,
    onDay: (LocalDate) -> Unit,
    onShowWeekends: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = vidnoColors()
    val weeks = state.settings.weeks
    val hideWeekends = state.settings.hideWeekends
    val start = state.anchor
    val end = state.anchor.plusDays(weeks * 7L - 1)
    val weekColumns = remember(hideWeekends) { DateRules.weekColumnDays(hideWeekends) }
    val weeksRows = remember(start, weeks, hideWeekends) {
        DateRules.weeksFor(start, weeks, hideWeekends)
    }
    val eventsByDate = remember(state.events, state.zone) {
        DateRules.eventsByDate(state.events, state.zone, state.rangeStart, state.rangeEnd)
    }
    val shifted = start != DateRules.mondayOf(state.today)
    val todayHiddenByWeekend = hideWeekends && state.today.dayOfWeek.value >= 6
    val weeksWord = DateRules.weeksWord(weeks)
    val meta = "$weeks $weeksWord · ${if (hideWeekends) "пн–пт" else "пн–вс"}"
    val currentOnPrev = rememberUpdatedState(onPrev)
    val currentOnNext = rememberUpdatedState(onNext)

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("calendar-screen")
            .pointerInput(Unit) {
                val threshold = 64.dp.toPx()
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onDragEnd = {
                        if (totalDrag <= -threshold) currentOnNext.value()
                        else if (totalDrag >= threshold) currentOnPrev.value()
                        totalDrag = 0f
                    },
                    onDragCancel = { totalDrag = 0f },
                ) { change, dragAmount ->
                    totalDrag += dragAmount
                    change.consume()
                }
            },
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 2.dp)) {
            Topline(
                showSettingsDot = weeks != DateRules.DEFAULT_WEEKS || hideWeekends,
                onSettings = onSettings,
                onAdd = onAdd,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = DateRules.formatRangeOverline(start, end).uppercase(Locale("ru")),
                        style = VidnoText.overline,
                        color = c.accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = DateRules.formatRangeTitle(start, end),
                        style = VidnoText.titleRange,
                        color = c.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("range-title"),
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    CircleIconButton(
                        icon = R.drawable.ic_chevron_left,
                        contentDescription = "Предыдущие $weeks $weeksWord",
                        onClick = onPrev,
                    )
                    CircleIconButton(
                        icon = R.drawable.ic_chevron_right,
                        contentDescription = "Следующие $weeks $weeksWord",
                        onClick = onNext,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(5.dp).background(c.accent.copy(alpha = .75f), CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(text = meta, style = VidnoText.meta, color = c.muted)
                Spacer(Modifier.weight(1f))
                if (shifted) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100))
                            .background(c.accentSoft)
                            .clickable(role = Role.Button, onClick = onToday)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("today-link"),
                    ) {
                        Text(
                            text = "Сегодня",
                            color = c.accentText,
                            fontFamily = Onest,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight(650),
                        )
                    }
                }
            }
            if (todayHiddenByWeekend) {
                WeekendNote(
                    date = state.today,
                    onClick = onShowWeekends,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
                .padding(top = 8.dp)
                .height(18.dp)
                .testTag("weekday-row"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            weekColumns.forEachIndexed { index, day ->
                val date = start.plusDays(index.toLong())
                val isToday = date == state.today
                val isWeekend = day.value >= 6
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = DateRules.weekdayShort(day),
                        color = when {
                            isWeekend -> c.weekend
                            isToday -> c.accentText
                            else -> c.muted
                        },
                        fontFamily = Onest,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 6.dp)
                .padding(top = 4.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(if (weeks == 4) 6.dp else 8.dp),
        ) {
            weeksRows.forEach { rowDates ->
                WeekCard(
                    dates = rowDates,
                    today = state.today,
                    weeks = weeks,
                    eventsByDate = eventsByDate,
                    onDay = onDay,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun WeekendNote(date: LocalDate, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = vidnoColors()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(c.weekendSoft)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag("weekend-note"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        vidnoIcon(
            id = R.drawable.ic_info,
            tint = c.weekend,
            size = 14.dp,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "Сегодня, ${DateRules.weekdayShort(date.dayOfWeek)} ${DateRules.formatDateLong(date)}, скрыт как выходной",
            color = c.ink2,
            fontFamily = Onest,
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "Показать",
            color = c.weekend,
            fontFamily = Onest,
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight(650),
        )
    }
}

@Composable
private fun vidnoIcon(id: Int, tint: Color, size: Dp) {
    androidx.compose.material3.Icon(
        painter = androidx.compose.ui.res.painterResource(id),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(size),
    )
}

@Composable
private fun WeekCard(
    dates: List<LocalDate>,
    today: LocalDate,
    weeks: Int,
    eventsByDate: Map<LocalDate, List<CalendarEvent>>,
    onDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = vidnoColors()
    val shape = when (weeks) {
        2 -> VidnoShapes.week2
        4 -> VidnoShapes.week4
        else -> VidnoShapes.week
    }
    val topPad = when (weeks) { 2 -> 5.dp; 4 -> 3.dp; else -> 4.dp }
    val bottomPad = when (weeks) { 2 -> 6.dp; 4 -> 3.dp; else -> 5.dp }
    Surface(
        modifier = modifier,
        shape = shape,
        color = c.surface,
        border = BorderStroke(1.dp, c.line),
        shadowElevation = if (c.isDark) 0.dp else 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp)
                .padding(top = topPad, bottom = bottomPad),
        ) {
            dates.forEachIndexed { index, date ->
                DayCell(
                    date = date,
                    today = today,
                    weeks = weeks,
                    events = eventsByDate[date].orEmpty(),
                    showDivider = index > 0,
                    onDay = onDay,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    today: LocalDate,
    weeks: Int,
    events: List<CalendarEvent>,
    showDivider: Boolean,
    onDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = vidnoColors()
    val density = GridDensity.of(weeks)
    val isToday = date == today
    val isWeekend = date.dayOfWeek.value >= 6
    val corner = RoundedCornerShape(density.dayRadius)
    val numHeight = when (weeks) { 2 -> 25.dp; 4 -> 20.dp; else -> 23.dp }
    val numWidth = numHeight
    val numSize = when (weeks) { 2 -> 13.sp; 4 -> 11.5.sp; else -> 12.5.sp }
    val dayTopPad = when (weeks) { 2 -> 4.dp; 4 -> 2.dp; else -> 3.dp }
    val dayBottomPad = dayTopPad
    val eventsTopPad = when (weeks) { 2 -> 3.dp; 4 -> 1.dp; else -> 2.dp }
    val label = DateRules.dayAriaLabel(date, events.size)

    Box(
        modifier = modifier
            .then(
                if (showDivider) Modifier.drawBehind {
                    val inset = 6.dp.toPx()
                    drawLine(
                        color = c.lineSoft,
                        start = Offset(0f, inset),
                        end = Offset(0f, size.height - inset),
                        strokeWidth = 1.dp.toPx(),
                    )
                } else Modifier
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(corner)
                .then(
                    if (isToday) Modifier
                        .background(c.todayBg)
                        .border(1.dp, c.todayBorder, corner)
                    else Modifier
                )
                .clickable(role = Role.Button, onClick = { onDay(date) })
                .semantics { contentDescription = label }
                .testTag("day-$date")
                .padding(horizontal = .5.dp)
                .padding(top = dayTopPad, bottom = dayBottomPad),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .height(numHeight)
                    .widthIn(min = numWidth)
                    .clip(CircleShape)
                    .then(if (isToday) Modifier.background(c.accent) else Modifier)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = date.dayOfMonth.toString(),
                    color = when {
                        isToday -> Color.White
                        isWeekend -> c.weekend
                        else -> c.ink
                    },
                    fontFamily = Onest,
                    fontSize = numSize,
                    lineHeight = numSize,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight(650),
                    letterSpacing = (-0.02 * numSize.value).sp,
                )
            }
            AdaptiveEventColumn(
                events = events,
                weeks = weeks,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = eventsTopPad),
            )
        }
    }
}

/**
 * Measures real chips and reveals the largest prefix that fits. When not all
 * chips fit, a "+N" chip is shown instead of the tail. This is the Compose
 * counterpart of the auto-fit algorithm from the design prototype.
 */
@Composable
fun AdaptiveEventColumn(
    events: List<CalendarEvent>,
    weeks: Int,
    modifier: Modifier = Modifier,
) {
    if (events.isEmpty()) {
        Box(modifier)
        return
    }
    val density = GridDensity.of(weeks)
    SubcomposeLayout(modifier = modifier) { constraints ->
        val maxW = constraints.maxWidth
        val maxH = constraints.maxHeight
        if (maxW <= 0 || maxH <= 0) {
            return@SubcomposeLayout layout(maxW, if (constraints.hasBoundedHeight) maxH else 0) {}
        }
        val chipConstraints = Constraints(maxWidth = maxW)
        val chips: List<Placeable> = events.mapIndexed { index, event ->
            subcompose("grid-chip-$index") { GridEventChip(event, density) }
                .first().measure(chipConstraints)
        }
        val gapPx = density.chipGap.roundToPx()
        var visible = chips.size
        var chosenMore: Placeable? = null
        var chosenMoreText = ""
        var chosenHeight = 0
        while (visible >= 0) {
            val hidden = chips.size - visible
            val more = if (hidden > 0) {
                subcompose("grid-more-$hidden") { GridMoreChip("+$hidden", density) }
                    .first().measure(chipConstraints)
            } else null
            val contentHeight = chips.take(visible).sumOf { it.height } +
                gapPx * (visible - 1).coerceAtLeast(0) +
                if (more != null) gapPx + more.height else 0
            if (contentHeight <= maxH || visible == 0) {
                chosenMore = more
                chosenMoreText = if (hidden > 0) "+$hidden" else ""
                chosenHeight = contentHeight
                break
            }
            visible -= 1
        }
        val bounded = constraints.hasBoundedHeight
        val layoutH = if (bounded) maxH else chosenHeight
        layout(maxW, layoutH) {
            var y = 0
            for (index in 0 until visible) {
                val m = chips[index]
                m.placeRelative(0, y)
                y += m.height + gapPx
            }
            if (chosenMore != null) {
                if (visible > 0) y -= gapPx
                chosenMore.placeRelative(0, y)
            }
        }
    }
}

@Composable
private fun GridEventChip(event: CalendarEvent, density: GridDensity) {
    val c = vidnoColors()
    val base = eventBaseColor(event, c)
    val shape = when (density) {
        GridDensity.TWO -> VidnoShapes.chip2
        GridDensity.THREE -> VidnoShapes.chip
        GridDensity.FOUR -> VidnoShapes.chip4
    }
    val padStart = when (density) { GridDensity.TWO -> 4.5.dp; GridDensity.FOUR -> 3.5.dp; else -> 3.5.dp }
    val padEnd = when (density) { GridDensity.TWO -> 1.5.dp; else -> 1.5.dp }
    val padTop = when (density) { GridDensity.TWO -> 3.5.dp; GridDensity.FOUR -> 2.dp; else -> 3.dp }
    val padBottom = when (density) { GridDensity.TWO -> 4.dp; GridDensity.FOUR -> 2.dp; else -> 4.dp }
    val fontSize = when (density) { GridDensity.TWO -> 10.4.sp; GridDensity.FOUR -> 9.1.sp; else -> 9.4.sp }
    val lineHeight = when (density) { GridDensity.TWO -> 12.4.sp; GridDensity.FOUR -> 10.7.sp; else -> 11.4.sp }
    val maxLines = when (density) { GridDensity.TWO -> 4; GridDensity.FOUR -> 1; else -> 2 }
    val letterSpacing = when (density) {
        GridDensity.TWO -> (-0.03 * 10.4).sp
        GridDensity.FOUR -> (-0.022 * 9.1).sp
        else -> (-0.02 * 9.4).sp
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(eventTint(event, c))
            .drawBehind {
                val stroke = density.barWidth.toPx()
                drawLine(
                    color = base,
                    start = Offset(stroke / 2f, 0f),
                    end = Offset(stroke / 2f, size.height),
                    strokeWidth = stroke,
                )
            }
            .padding(start = padStart, end = padEnd, top = padTop, bottom = padBottom),
    ) {
        Text(
            text = event.title,
            color = c.ink,
            fontFamily = Onest,
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = letterSpacing,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            softWrap = density != GridDensity.FOUR,
        )
    }
}

@Composable
private fun GridMoreChip(text: String, density: GridDensity) {
    val c = vidnoColors()
    val shape = when (density) {
        GridDensity.TWO -> VidnoShapes.chip2
        GridDensity.THREE -> VidnoShapes.chip
        GridDensity.FOUR -> VidnoShapes.chip4
    }
    val padV = when (density) { GridDensity.TWO -> 3.dp; GridDensity.FOUR -> 1.dp; else -> 2.dp }
    val font = when (density) { GridDensity.TWO -> 9.5.sp; GridDensity.FOUR -> 8.sp; else -> 8.5.sp }
    val line = when (density) { GridDensity.TWO -> 13.sp; GridDensity.FOUR -> 10.sp; else -> 11.sp }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.accentSoft)
            .padding(vertical = padV),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = c.accentText,
            fontFamily = Onest,
            fontSize = font,
            lineHeight = line,
            fontWeight = FontWeight.Bold,
            letterSpacing = .1.sp,
            textAlign = TextAlign.Center,
        )
    }
}
