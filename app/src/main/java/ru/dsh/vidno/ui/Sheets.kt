package ru.dsh.vidno.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dsh.vidno.R
import ru.dsh.vidno.data.CalendarEvent
import ru.dsh.vidno.data.EventDraft
import ru.dsh.vidno.data.WidgetForm
import ru.dsh.vidno.data.WidgetSettings
import ru.dsh.vidno.domain.DateRules
import ru.dsh.vidno.ui.components.CircleButtonStyle
import ru.dsh.vidno.ui.components.CircleIconButton
import ru.dsh.vidno.ui.components.GhostButton
import ru.dsh.vidno.ui.components.PrimaryButton
import ru.dsh.vidno.ui.components.SectionLabel
import ru.dsh.vidno.ui.components.SoftDivider
import ru.dsh.vidno.ui.components.eventBaseColor
import ru.dsh.vidno.ui.theme.Onest
import ru.dsh.vidno.ui.theme.VidnoIcon
import ru.dsh.vidno.ui.theme.VidnoShapes
import ru.dsh.vidno.ui.theme.VidnoText
import ru.dsh.vidno.ui.theme.vidnoColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
fun VidnoSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val c = vidnoColors()
    val offset by animateDpAsState(
        targetValue = if (checked) 17.dp else 0.dp,
        animationSpec = tween(180),
        label = "switchThumb",
    )
    Box(
        modifier = modifier
            .width(44.dp)
            .height(27.dp)
            .clip(CircleShape)
            .background(if (checked) c.accent else c.switchOff)
            .padding(3.dp),
    ) {
        Box(
            Modifier
                .offset(x = offset)
                .size(21.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
fun SettingsSheetContent(
    state: VidnoUiState,
    onClose: () -> Unit,
    onForm: (WidgetForm) -> Unit,
    onWeeks: (Int) -> Unit,
    onHideWeekends: (Boolean) -> Unit,
    onUpcomingWeeks: (Int) -> Unit,
    onReset: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = vidnoColors()
    val s = state.settings
    val isCalendar = s.form == WidgetForm.CALENDAR
    val rangeEnd = state.anchor.plusDays(s.weeks * 7L - 1)
    val subtitle = if (isCalendar) "Календарь · ${DateRules.formatRangeTitle(state.anchor, rangeEnd)}"
    else "Список событий · ${s.upcomingWeeks} ${DateRules.weeksWord(s.upcomingWeeks)}"
    val hint = when (s.weeks) {
        2 -> "Крупнее текст и до четырёх строк названия"
        4 -> "Компактно: названия в одну строку"
        else -> "Средний размер, две строки названия"
    } + ". Если событий больше, появится «+N»."
    val resetEnabled = s.form == WidgetForm.CALENDAR &&
        s.weeks == DateRules.DEFAULT_WEEKS && !s.hideWeekends &&
        s.upcomingWeeks == DateRules.UPCOMING_DEFAULT_WEEKS && s.anchorMondayEpochDay == null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 18.dp)
            .testTag("settings-sheet"),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Настройки виджета",
                    style = VidnoText.sheetTitle,
                    color = c.ink,
                    modifier = Modifier.testTag("sheet-title"),
                )
                Text(
                    text = subtitle,
                    style = VidnoText.small,
                    color = c.muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            CircleIconButton(
                icon = R.drawable.ic_close,
                contentDescription = "Закрыть настройки",
                onClick = onClose,
                style = CircleButtonStyle.SOFT,
                buttonSize = 32.dp,
                iconSize = 16.dp,
            )
        }

        SectionLabel("Форма виджета", Modifier.padding(top = 15.dp, start = 2.dp, bottom = 7.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormCard(
                selected = isCalendar,
                icon = R.drawable.ic_calendar,
                title = "Календарь",
                note = "сетка недель",
                onClick = { onForm(WidgetForm.CALENDAR) },
                modifier = Modifier.weight(1f).testTag("form-calendar"),
            )
            FormCard(
                selected = !isCalendar,
                icon = R.drawable.ic_list,
                title = "События",
                note = "список на 1–3 недели",
                onClick = { onForm(WidgetForm.UPCOMING) },
                modifier = Modifier.weight(1f).testTag("form-upcoming"),
            )
        }

        if (isCalendar) {
            SectionLabel("Сетка календаря", Modifier.padding(top = 15.dp, start = 2.dp, bottom = 7.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp).padding(bottom = 6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "Недель на экране",
                    color = c.ink,
                    fontFamily = Onest,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight(650),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${s.weeks * 7} ${DateRules.daysWord(s.weeks * 7)}",
                    style = VidnoText.small.copy(fontSize = 10.5.sp, lineHeight = 15.sp),
                    color = c.muted,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(VidnoShapes.segment)
                    .background(c.controlTrack)
                    .border(1.dp, c.lineSoft, VidnoShapes.segment)
                    .padding(3.dp)
                    .selectableGroup(),
            ) {
                for (n in 2..4) {
                    val selected = s.weeks == n
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .then(if (selected) Modifier.background(c.controlThumb) else Modifier)
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { onWeeks(n) },
                            )
                            .testTag("weeks-$n"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = n.toString(),
                            color = if (selected) c.accentText else c.muted,
                            fontFamily = Onest,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.padding(top = 7.dp, start = 2.dp, end = 2.dp),
                verticalAlignment = Alignment.Top,
            ) {
                VidnoIcon(R.drawable.ic_info, tint = c.accentText, size = 13.dp, modifier = Modifier.padding(top = 1.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = hint,
                    color = c.muted,
                    fontFamily = Onest,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Normal,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .clip(VidnoShapes.form)
                    .background(c.surface)
                    .border(1.dp, c.line, VidnoShapes.form)
                    .toggleable(
                        value = s.hideWeekends,
                        role = Role.Switch,
                        onValueChange = onHideWeekends,
                    )
                    .testTag("hide-weekends")
                    .padding(start = 13.dp, end = 11.dp, top = 10.dp, bottom = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Скрыть выходные",
                            color = c.ink,
                            fontFamily = Onest,
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight(650),
                        )
                        Text(
                            text = "Оставить в сетке только пн–пт",
                            color = c.muted,
                            fontFamily = Onest,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    VidnoSwitch(checked = s.hideWeekends)
                }
            }
        } else {
            SectionLabel("Горизонт списка", Modifier.padding(top = 15.dp, start = 2.dp, bottom = 7.dp))
            Text(
                text = "На сколько недель вперёд показывать события",
                color = c.ink,
                fontFamily = Onest,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight(650),
                modifier = Modifier.padding(start = 2.dp, bottom = 7.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(VidnoShapes.segment)
                    .background(c.controlTrack)
                    .border(1.dp, c.lineSoft, VidnoShapes.segment)
                    .padding(3.dp)
                    .selectableGroup(),
            ) {
                for (n in 1..3) {
                    val selected = s.upcomingWeeks == n
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .then(if (selected) Modifier.background(c.controlThumb) else Modifier)
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { onUpcomingWeeks(n) },
                            )
                            .testTag("upcoming-weeks-$n"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "$n ${DateRules.weeksWord(n)}",
                            color = if (selected) c.accentText else c.muted,
                            fontFamily = Onest,
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.padding(top = 7.dp, start = 2.dp, end = 2.dp),
                verticalAlignment = Alignment.Top,
            ) {
                VidnoIcon(R.drawable.ic_info, tint = c.accentText, size = 13.dp, modifier = Modifier.padding(top = 1.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "С текущего момента до конца выбранного периода. Список в «Предстоящих» и виджет-повестка покажут события за этот срок.",
                    color = c.muted,
                    fontFamily = Onest,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Normal,
                )
            }
            val gridNote = "${s.weeks} ${DateRules.weeksWord(s.weeks)}, ${if (s.hideWeekends) "только будни" else "пн–вс"}"
            Text(
                text = "Настройки сетки календаря сохранены: $gridNote. Они применятся, когда вы вернётесь к форме «Календарь».",
                color = c.muted,
                fontFamily = Onest,
                fontSize = 10.5.sp,
                lineHeight = 15.5.sp,
                modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 12.dp),
            )
        }

        SectionLabel("Синхронизация", Modifier.padding(top = 15.dp, start = 2.dp, bottom = 7.dp))
        SyncCard(state = state, onRefresh = onRefresh)

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            GhostButton(
                text = "Сбросить",
                onClick = onReset,
                enabled = !resetEnabled,
                modifier = Modifier.testTag("reset-settings"),
            )
            PrimaryButton(
                text = "Готово",
                onClick = onClose,
                modifier = Modifier.weight(1f).testTag("settings-done"),
            )
        }
    }
}

@Composable
private fun FormCard(
    selected: Boolean,
    icon: Int,
    title: String,
    note: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = vidnoColors()
    val shape = VidnoShapes.form
    Surface(
        modifier = modifier
            .height(62.dp)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
        shape = shape,
        color = if (selected) c.accentSoft2 else c.surface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) c.accent else c.line),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(start = 9.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (selected) c.accent else c.surface2),
                contentAlignment = Alignment.Center,
            ) {
                VidnoIcon(
                    icon,
                    tint = if (selected) Color.White else c.muted,
                    size = 18.dp,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = c.ink,
                    fontFamily = Onest,
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.19).sp,
                    maxLines = 1,
                )
                Text(
                    text = note,
                    color = c.muted,
                    fontFamily = Onest,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    maxLines = 1,
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier.size(16.dp).background(c.accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    VidnoIcon(R.drawable.ic_check, tint = Color.White, size = 11.dp)
                }
            }
        }
    }
}

@Composable
private fun SyncCard(state: VidnoUiState, onRefresh: () -> Unit) {
    val c = vidnoColors()
    val count = state.calendars.size
    val countLabel = "$count ${DateRules.plural(count, "календарь", "календаря", "календарей")}"
    val updated = state.lastSyncedAtMillis?.let { DateRules.formatSyncTime(it, state.zone) }
    val subtitle = if (state.isRefreshing) "Обновляем…" else "$countLabel · обновлено $updated"
    Surface(
        shape = VidnoShapes.form,
        color = c.surface,
        border = BorderStroke(1.dp, c.line),
        modifier = Modifier.fillMaxWidth().testTag("sync-card"),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 5.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(c.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                VidnoIcon(R.drawable.ic_cloud_sync, tint = c.accentText, size = 19.dp)
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Google Календарь",
                    color = c.ink,
                    fontFamily = Onest,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight(650),
                )
                Text(
                    text = subtitle,
                    color = c.muted,
                    fontFamily = Onest,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state.isRefreshing) {
                Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(17.dp),
                        color = c.accentText,
                        strokeWidth = 2.dp,
                    )
                }
            } else {
                CircleIconButton(
                    icon = R.drawable.ic_refresh,
                    contentDescription = "Обновить из Google Календаря",
                    onClick = onRefresh,
                    style = CircleButtonStyle.SOFT,
                    buttonSize = 32.dp,
                    iconSize = 16.dp,
                )
            }
        }
    }
}

@Composable
fun DaySheetContent(
    state: VidnoUiState,
    date: LocalDate,
    onClose: () -> Unit,
    onEvent: (CalendarEvent) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = vidnoColors()
    val events = remember(state.events, state.zone, date) {
        DateRules.eventsOnDate(state.events, date, state.zone)
    }
    val countText = if (events.isEmpty()) "Свободный день · ${date.year}"
    else "${DateRules.eventsCountLabel(events.size)} · ${date.year}"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 18.dp)
            .testTag("day-sheet"),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = DateRules.weekdayFull(date.dayOfWeek).uppercase(Locale("ru")),
                    style = VidnoText.overline,
                    color = c.accentText,
                )
                Text(
                    text = DateRules.formatDateLong(date),
                    style = VidnoText.sheetTitleDay,
                    color = c.ink,
                    modifier = Modifier.padding(top = 4.dp).testTag("day-sheet-title"),
                )
                Text(
                    text = countText,
                    style = VidnoText.small,
                    color = c.muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            CircleIconButton(
                icon = R.drawable.ic_close,
                contentDescription = "Закрыть день",
                onClick = onClose,
                style = CircleButtonStyle.SOFT,
                buttonSize = 32.dp,
                iconSize = 16.dp,
            )
        }

        if (events.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "В этот день ничего не запланировано",
                    color = c.ink,
                    fontFamily = Onest,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight(650),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Можно добавить событие или просто оставить день свободным.",
                    color = c.muted,
                    fontFamily = Onest,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 5.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GhostButton("Закрыть", onClose)
                PrimaryButton("Добавить событие", onAdd, Modifier.weight(1f))
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                shape = VidnoShapes.card,
                color = c.surface,
                border = BorderStroke(1.dp, c.line),
                shadowElevation = if (c.isDark) 0.dp else 1.dp,
            ) {
                Column {
                    events.forEachIndexed { index, event ->
                        AgendaEventRow(
                            event = event,
                            zone = state.zone,
                            onClick = { onEvent(event) },
                        )
                        if (index != events.lastIndex) SoftDivider()
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                text = "Готово",
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().testTag("day-done"),
            )
        }
    }
}

@Composable
fun EventSheetContent(
    state: VidnoUiState,
    sheet: AppSheet.Event,
    onClose: () -> Unit,
    onDelete: (CalendarEvent) -> Unit,
    onEdit: (CalendarEvent) -> Unit,
    onMoveDate: (CalendarEvent, LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = vidnoColors()
    val context = LocalContext.current
    val event = state.events.firstOrNull {
        it.id == sheet.eventId &&
            (sheet.startMillis == null || it.startMillis == sheet.startMillis)
    }
    var confirmDelete by remember(sheet.eventId, sheet.startMillis) { mutableStateOf(false) }

    if (event == null) {
        Column(
            modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 18.dp),
        ) {
            Text("Событие не найдено", style = VidnoText.sheetTitle, color = c.ink)
            Text(
                "Возможно, оно было удалено или перенесено в Google Календаре. Обновите экран.",
                style = VidnoText.small,
                color = c.muted,
                modifier = Modifier.padding(top = 8.dp),
            )
            PrimaryButton("Готово", onClose, Modifier.fillMaxWidth().padding(top = 16.dp))
        }
        return
    }

    val base = eventBaseColor(event, c)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 18.dp)
            .testTag("event-sheet"),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).background(base, CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = event.calendarName,
                        color = c.ink2,
                        fontFamily = Onest,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight(650),
                    )
                }
                Text(
                    text = event.title,
                    style = VidnoText.eventTitleDetail,
                    color = c.ink,
                    modifier = Modifier.padding(top = 7.dp).testTag("event-detail-title"),
                )
            }
            CircleIconButton(
                icon = if (sheet.backToDay != null) R.drawable.ic_back else R.drawable.ic_close,
                contentDescription = if (sheet.backToDay != null) "Назад к дню" else "Закрыть событие",
                onClick = onClose,
                style = CircleButtonStyle.SOFT,
                buttonSize = 32.dp,
                iconSize = 17.dp,
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 13.dp),
            shape = VidnoShapes.form,
            color = c.surface,
            border = BorderStroke(1.dp, c.line),
            shadowElevation = if (c.isDark) 0.dp else 1.dp,
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                DetailRow(R.drawable.ic_calendar, DateRules.formatEventDateRange(event, state.zone))
                HorizontalDivider(color = c.lineSoft)
                DetailRow(R.drawable.ic_clock, DateRules.formatEventTimeRange(event, state.zone))
                if (!event.location.isNullOrBlank()) {
                    HorizontalDivider(color = c.lineSoft)
                    DetailRow(R.drawable.ic_pin, event.location.orEmpty())
                }
            }
        }
        if (!event.description.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                shape = RoundedCornerShape(15.dp),
                color = c.accentSoft2,
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Text(
                        text = "ЗАМЕТКА",
                        color = c.muted,
                        fontFamily = Onest,
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.0.sp,
                    )
                    Text(
                        text = event.description.orEmpty(),
                        color = c.ink2,
                        fontFamily = Onest,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }
        if (!event.editable) {
            Text(
                text = if (!event.rrule.isNullOrBlank()) {
                    "Повторяющееся событие — редактирование в Google Календаре."
                } else {
                    "Календарь доступен только для чтения — изменение и удаление недоступны."
                },
                color = c.muted,
                fontFamily = Onest,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(top = 10.dp, start = 2.dp, end = 2.dp),
            )
        }
        if (state.operationError != null) {
            Text(
                text = state.operationError,
                color = c.error,
                fontFamily = Onest,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 10.dp, start = 2.dp, end = 2.dp).testTag("event-error"),
            )
        }
        if (event.editable) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                GhostButton(
                    text = "Перенести дату",
                    onClick = {
                        val current = DateRules.eventDate(event, state.zone)
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                onMoveDate(event, LocalDate.of(year, month + 1, day))
                            },
                            current.year,
                            current.monthValue - 1,
                            current.dayOfMonth,
                        ).show()
                    },
                    enabled = !state.isSaving,
                    modifier = Modifier.testTag("move-event-date"),
                )
                PrimaryButton(
                    text = "Редактировать",
                    onClick = { onEdit(event) },
                    enabled = !state.isSaving,
                    modifier = Modifier.weight(1f).testTag("edit-event"),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                GhostButton(
                    text = "Удалить",
                    onClick = { confirmDelete = true },
                    enabled = !state.isSaving,
                    color = c.error,
                    modifier = Modifier.testTag("delete-event"),
                )
                PrimaryButton(
                    text = if (state.isSaving) "Сохраняем…" else "Готово",
                    onClick = onClose,
                    enabled = !state.isSaving,
                    modifier = Modifier.weight(1f).testTag("event-done"),
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                PrimaryButton(
                    text = if (state.isSaving) "Сохраняем…" else "Готово",
                    onClick = onClose,
                    enabled = !state.isSaving,
                    modifier = Modifier.weight(1f).testTag("event-done"),
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { if (!state.isSaving) confirmDelete = false },
            title = { Text("Удалить событие?", fontFamily = Onest, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Событие будет удалено из Google Календаря. Изменение синхронизируется с вашим аккаунтом.",
                    fontFamily = Onest,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { confirmDelete = false; onDelete(event) },
                    enabled = !state.isSaving,
                    modifier = Modifier.testTag("confirm-delete"),
                ) { Text("Удалить", color = c.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }, enabled = !state.isSaving) {
                    Text("Отмена", color = c.muted)
                }
            },
            shape = RoundedCornerShape(26.dp),
            containerColor = c.sheet,
            titleContentColor = c.ink,
            textContentColor = c.muted,
        )
    }
}

@Composable
private fun DetailRow(icon: Int, text: String) {
    val c = vidnoColors()
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        VidnoIcon(icon, tint = c.accentText, size = 16.dp, modifier = Modifier.padding(top = 1.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            color = c.ink2,
            fontFamily = Onest,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun NewEventSheetContent(
    state: VidnoUiState,
    defaultDate: LocalDate?,
    onClose: () -> Unit,
    onSave: (EventDraft) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
    editingEvent: CalendarEvent? = null,
) {
    val c = vidnoColors()
    val context = LocalContext.current
    val zone = state.zone
    val isEditing = editingEvent != null
    val initialDate = editingEvent?.let { DateRules.eventDate(it, zone) } ?: defaultDate ?: state.today
    var title by remember { mutableStateOf(editingEvent?.title.orEmpty()) }
    var date by remember { mutableStateOf(initialDate) }
    val defaultStart = remember {
        if (initialDate == state.today) {
            val hour = Instant.ofEpochMilli(state.nowMillis).atZone(zone).hour
            LocalTime.of((hour + 1).coerceAtMost(22), 0)
        } else LocalTime.of(10, 0)
    }
    val originalStartTime = editingEvent?.takeIf { !it.allDay }
        ?.let { Instant.ofEpochMilli(it.startMillis).atZone(zone).toLocalTime() }
    val originalEndTime = editingEvent?.takeIf { !it.allDay }
        ?.let { Instant.ofEpochMilli(it.endMillis).atZone(zone).toLocalTime() }
    var startTime by remember { mutableStateOf(originalStartTime ?: defaultStart) }
    var endTime by remember { mutableStateOf(originalEndTime ?: defaultStart.plusHours(1)) }
    var allDay by remember { mutableStateOf(editingEvent?.allDay ?: true) }
    var location by remember { mutableStateOf(editingEvent?.location.orEmpty()) }
    var description by remember { mutableStateOf(editingEvent?.description.orEmpty()) }
    val writable = remember(state.calendars) { state.calendars.filter { it.canWrite } }
    val initialCalendar = remember(writable, editingEvent?.calendarId) {
        editingEvent?.calendarId?.takeIf { id -> writable.any { it.id == id } }
            ?: writable.firstOrNull { it.isPrimary }?.id
            ?: writable.firstOrNull()?.id
    }
    var calendarId by remember(writable, editingEvent?.calendarId) { mutableStateOf(initialCalendar) }
    var localError by remember { mutableStateOf<String?>(null) }
    val allDaySpanDays = remember(editingEvent?.id, editingEvent?.startMillis) {
        editingEvent?.takeIf { it.allDay }?.let { event ->
            ChronoUnit.DAYS.between(
                DateRules.eventDate(event, zone),
                DateRules.eventLastDate(event, zone),
            ).coerceAtLeast(0) + 1
        } ?: 1L
    }
    val timedEndDayOffset = remember(editingEvent?.id, editingEvent?.startMillis) {
        editingEvent?.takeIf { !it.allDay }?.let { event ->
            val endDate = Instant.ofEpochMilli(event.endMillis).atZone(zone).toLocalDate()
            ChronoUnit.DAYS.between(DateRules.eventDate(event, zone), endDate).coerceAtLeast(0)
        } ?: 0L
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 18.dp)
            .testTag(if (isEditing) "edit-event-sheet" else "new-event-sheet"),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (isEditing) "Редактировать событие" else "Новое событие",
                    style = VidnoText.sheetTitle,
                    color = c.ink,
                )
                Text(
                    if (isEditing) "Изменения сохранятся в Google Календаре."
                    else "Событие появится в Google Календаре и синхронизируется с аккаунтом.",
                    style = VidnoText.small,
                    color = c.muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            CircleIconButton(
                icon = R.drawable.ic_close,
                contentDescription = if (isEditing) "Закрыть редактирование события" else "Закрыть создание события",
                onClick = onClose,
                style = CircleButtonStyle.SOFT,
                buttonSize = 32.dp,
                iconSize = 16.dp,
            )
        }

        FieldLabel("Название")
        VidnoTextField(
            value = title,
            onValueChange = { title = it; localError = null; onClearError() },
            placeholder = "Например, «Терапевт»",
            modifier = Modifier.fillMaxWidth().testTag("new-event-title"),
            singleLine = true,
        )

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PickerField(
                label = "Дата",
                value = DateRules.formatDateWithWeekdayFull(date),
                modifier = Modifier.weight(1.35f).testTag("new-event-date"),
                onClick = {
                    onClearError()
                    DatePickerDialog(
                        context,
                        { _, y, m, d ->
                            date = LocalDate.of(y, m + 1, d)
                        },
                        date.year,
                        date.monthValue - 1,
                        date.dayOfMonth,
                    ).show()
                },
            )
            Box(
                modifier = Modifier
                    .weight(.8f)
                    .padding(top = 22.dp)
                    .height(48.dp)
                    .clip(VidnoShapes.field)
                    .background(c.surface)
                    .border(1.dp, c.line, VidnoShapes.field)
                    .toggleable(
                        value = allDay,
                        role = Role.Switch,
                        onValueChange = { allDay = it; localError = null; onClearError() },
                    )
                    .testTag("new-event-allday")
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Весь день",
                        color = c.ink,
                        fontFamily = Onest,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight(600),
                        modifier = Modifier.weight(1f),
                    )
                    VidnoSwitch(checked = allDay, modifier = Modifier.scaleSwitch())
                }
            }
        }

        if (!allDay) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PickerField(
                    label = "Начало",
                    value = "%02d:%02d".format(startTime.hour, startTime.minute),
                    modifier = Modifier.weight(1f).testTag("new-event-start"),
                    onClick = {
                        onClearError()
                        TimePickerDialog(
                            context,
                            { _, h, m -> startTime = LocalTime.of(h, m) },
                            startTime.hour,
                            startTime.minute,
                            true,
                        ).show()
                    },
                )
                PickerField(
                    label = "Окончание",
                    value = "%02d:%02d".format(endTime.hour, endTime.minute),
                    modifier = Modifier.weight(1f).testTag("new-event-end"),
                    onClick = {
                        onClearError()
                        TimePickerDialog(
                            context,
                            { _, h, m -> endTime = LocalTime.of(h, m) },
                            endTime.hour,
                            endTime.minute,
                            true,
                        ).show()
                    },
                )
            }
        }

        FieldLabel("Где")
        VidnoTextField(
            value = location,
            onValueChange = { location = it; onClearError() },
            placeholder = "Место или ссылка на встречу",
            modifier = Modifier.fillMaxWidth().testTag("new-event-location"),
            singleLine = true,
        )
        FieldLabel("Заметка")
        VidnoTextField(
            value = description,
            onValueChange = { description = it; onClearError() },
            placeholder = "Что важно не забыть",
            modifier = Modifier.fillMaxWidth().heightIn(min = 92.dp).testTag("new-event-note"),
            singleLine = false,
            minLines = 2,
        )

        FieldLabel("Календарь")
        if (writable.isEmpty()) {
            Text(
                "Нет доступного для записи календаря Google. Выберите другой аккаунт или проверьте разрешения.",
                color = c.error,
                fontFamily = Onest,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                writable.forEach { cal ->
                    val selected = calendarId == cal.id
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100))
                            .background(if (selected) c.accentSoft else c.surface)
                            .border(1.dp, if (selected) c.accent else c.line, RoundedCornerShape(100))
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { calendarId = cal.id; onClearError() },
                            )
                            .testTag("calendar-${cal.id}")
                            .padding(horizontal = 11.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).background(Color(cal.colorArgb), CircleShape))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = cal.displayName,
                                color = if (selected) c.accentText else c.ink2,
                                fontFamily = Onest,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight(600),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        val error = localError ?: state.operationError
        if (error != null) {
            Text(
                text = error,
                color = c.error,
                fontFamily = Onest,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 10.dp, start = 2.dp, end = 2.dp).testTag("new-event-error"),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            GhostButton("Отмена", onClose, enabled = !state.isSaving)
            PrimaryButton(
                text = if (state.isSaving) "Сохраняем…" else "Сохранить",
                onClick = {
                    localError = null
                    onClearError()
                    val trimmed = title.trim()
                    if (trimmed.isEmpty()) {
                        localError = "Введите название события"
                        return@PrimaryButton
                    }
                    if (writable.isEmpty() || calendarId == null) {
                        localError = "Нет доступного для записи календаря Google"
                        return@PrimaryButton
                    }
                    val draft = if (allDay) {
                        EventDraft(
                            title = trimmed,
                            startMillis = DateRules.allDayStartMillis(date),
                            endMillis = DateRules.allDayEndExclusiveMillis(date.plusDays(allDaySpanDays)),
                            allDay = true,
                            location = location.trim().ifEmpty { null },
                            description = description.trim().ifEmpty { null },
                            calendarId = calendarId,
                        )
                    } else {
                        val start = LocalDateTime.of(date, startTime).atZone(zone).toInstant().toEpochMilli()
                        val end = LocalDateTime.of(date.plusDays(timedEndDayOffset), endTime)
                            .atZone(zone).toInstant().toEpochMilli()
                        if (end <= start) {
                            localError = "Окончание должно быть позже начала"
                            return@PrimaryButton
                        }
                        EventDraft(
                            title = trimmed,
                            startMillis = start,
                            endMillis = end,
                            allDay = false,
                            location = location.trim().ifEmpty { null },
                            description = description.trim().ifEmpty { null },
                            calendarId = calendarId,
                        )
                    }
                    onSave(draft)
                },
                enabled = !state.isSaving && writable.isNotEmpty(),
                modifier = Modifier.weight(1f).testTag("new-event-save"),
            )
        }
    }
}

private fun Modifier.scaleSwitch(): Modifier = this.then(Modifier)

@Composable
private fun FieldLabel(text: String) {
    val c = vidnoColors()
    Text(
        text = text,
        color = c.muted,
        fontFamily = Onest,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 2.dp, top = 11.dp, bottom = 5.dp),
    )
}

@Composable
private fun VidnoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
) {
    val c = vidnoColors()
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                placeholder,
                color = c.muted.copy(alpha = .72f),
                fontFamily = Onest,
                fontSize = 12.5.sp,
            )
        },
        singleLine = singleLine,
        minLines = minLines,
        shape = VidnoShapes.field,
        textStyle = VidnoText.small.copy(fontSize = 13.sp, lineHeight = 18.sp, color = c.ink),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.line,
            focusedContainerColor = c.surface,
            unfocusedContainerColor = c.surface,
            cursorColor = c.accent,
            focusedTextColor = c.ink,
            unfocusedTextColor = c.ink,
        ),
        modifier = modifier,
    )
}

@Composable
private fun PickerField(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = vidnoColors()
    Column(modifier = modifier) {
        FieldLabel(label)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(VidnoShapes.field)
                .background(c.surface)
                .border(1.dp, c.line, VidnoShapes.field)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = value,
                color = c.ink,
                fontFamily = Onest,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
