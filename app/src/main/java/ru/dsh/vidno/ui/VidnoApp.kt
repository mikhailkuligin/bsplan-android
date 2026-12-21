package ru.dsh.vidno.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import ru.dsh.vidno.R
import ru.dsh.vidno.data.WidgetForm
import ru.dsh.vidno.ui.components.PrimaryButton
import ru.dsh.vidno.ui.components.SheetHandle
import ru.dsh.vidno.ui.components.eventBaseColor
import ru.dsh.vidno.ui.components.vidnoAmbientBackground
import ru.dsh.vidno.ui.theme.Onest
import ru.dsh.vidno.ui.theme.VidnoIcon
import ru.dsh.vidno.ui.theme.VidnoShapes
import ru.dsh.vidno.ui.theme.VidnoText
import ru.dsh.vidno.ui.theme.VidnoTheme
import ru.dsh.vidno.ui.theme.vidnoColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VidnoApp(viewModel: VidnoViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    VidnoTheme {
        val c = vidnoColors()
        val context = LocalContext.current
        val permissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions(),
        ) { viewModel.onPermissionResult() }

        Box(modifier = Modifier.fillMaxSize().vidnoAmbientBackground(c)) {
            when (state.phase) {
                LoadPhase.LOADING -> LoadingGate()
                LoadPhase.PERMISSION_REQUIRED -> PermissionGate(
                    onRequest = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_CALENDAR,
                                Manifest.permission.WRITE_CALENDAR,
                            ),
                        )
                    },
                    onOpenSettings = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}"),
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                )
                LoadPhase.NO_GOOGLE_CALENDAR -> NoGoogleGate(
                    onRetry = viewModel::reload,
                    onOpenAccounts = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_ADD_ACCOUNT)
                                    .putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                    onOpenSettings = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}"),
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                )
                LoadPhase.ERROR -> ErrorGate(
                    message = state.loadError ?: "Неизвестная ошибка",
                    onRetry = viewModel::reload,
                )
                LoadPhase.READY -> ReadyContent(state, viewModel)
            }

            val message = state.message
            if (message != null) {
                LaunchedEffect(message) {
                    delay(2600)
                    viewModel.clearMessage()
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 24.dp, end = 24.dp, bottom = 22.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(c.toastBg)
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                        .testTag("toast"),
                ) {
                    Text(
                        text = message,
                        color = c.toastInk,
                        fontFamily = Onest,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            val sheet = state.sheet
            if (state.phase == LoadPhase.READY && sheet != null) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = viewModel::dismissSheet,
                    sheetState = sheetState,
                    shape = VidnoShapes.sheet,
                    containerColor = c.sheet,
                    contentColor = c.ink,
                    tonalElevation = 0.dp,
                    scrimColor = c.scrim,
                    dragHandle = { SheetHandle() },
                ) {
                    when (sheet) {
                        AppSheet.Settings -> SettingsSheetContent(
                            state = state,
                            onClose = viewModel::dismissSheet,
                            onForm = viewModel::setForm,
                            onWeeks = viewModel::setWeeks,
                            onHideWeekends = viewModel::setHideWeekends,
                            onUpcomingWeeks = viewModel::setUpcomingWeeks,
                            onReset = viewModel::resetSettings,
                            onRefresh = viewModel::reload,
                        )
                        is AppSheet.Day -> DaySheetContent(
                            state = state,
                            date = sheet.date,
                            onClose = viewModel::dismissSheet,
                            onEvent = { event ->
                                viewModel.openEventFromDay(event.id, event.startMillis, sheet.date)
                            },
                            onAdd = { viewModel.openNewEvent(sheet.date) },
                        )
                        is AppSheet.Event -> EventSheetContent(
                            state = state,
                            sheet = sheet,
                            onClose = viewModel::dismissSheet,
                            onDelete = { event -> viewModel.deleteEvent(event.id) },
                            onEdit = { event ->
                                viewModel.openEventEditor(event.id, event.startMillis, sheet.backToDay)
                            },
                            onMoveDate = { event, date ->
                                viewModel.moveEventDate(event.id, event.startMillis, date)
                            },
                        )
                        is AppSheet.NewEvent -> NewEventSheetContent(
                            state = state,
                            defaultDate = sheet.defaultDate,
                            onClose = viewModel::dismissSheet,
                            onSave = viewModel::addEvent,
                            onClearError = viewModel::clearOperationError,
                        )
                        is AppSheet.EditEvent -> {
                            val editingEvent = state.events.firstOrNull {
                                it.id == sheet.eventId && it.startMillis == sheet.startMillis
                            }
                            if (editingEvent != null) {
                                NewEventSheetContent(
                                    state = state,
                                    defaultDate = null,
                                    onClose = viewModel::dismissSheet,
                                    onSave = { draft ->
                                        viewModel.updateEvent(sheet.eventId, sheet.startMillis, draft)
                                    },
                                    onClearError = viewModel::clearOperationError,
                                    editingEvent = editingEvent,
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(bottom = 18.dp)
                                        .testTag("edit-event-missing"),
                                ) {
                                    Text("Событие не найдено", style = VidnoText.sheetTitle, color = c.ink)
                                    Text(
                                        "Возможно, оно уже удалено или изменено в Google Календаре.",
                                        style = VidnoText.small,
                                        color = c.muted,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                    PrimaryButton(
                                        "Готово",
                                        viewModel::dismissSheet,
                                        Modifier.fillMaxWidth().padding(top = 16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadyContent(state: VidnoUiState, viewModel: VidnoViewModel) {
    Box(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        if (state.settings.form == WidgetForm.CALENDAR) {
            CalendarScreen(
                state = state,
                onPrev = viewModel::previousRange,
                onNext = viewModel::nextRange,
                onToday = viewModel::goToToday,
                onSettings = viewModel::openSettings,
                onAdd = { viewModel.openNewEvent(null) },
                onDay = viewModel::openDay,
                onShowWeekends = viewModel::showWeekends,
            )
        } else {
            UpcomingScreen(
                state = state,
                onSettings = viewModel::openSettings,
                onAdd = { viewModel.openNewEvent(null) },
                onEvent = { event -> viewModel.openEventFromUpcoming(event.id, event.startMillis) },
            )
        }
    }
}

@Composable
private fun GateScaffold(
    kicker: String,
    title: String,
    body: String,
    icon: Int,
    content: @Composable () -> Unit,
) {
    val c = vidnoColors()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 26.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).background(c.accent, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(
                text = kicker.uppercase(),
                style = VidnoText.overline,
                color = c.accentText,
            )
        }
        Spacer(Modifier.height(22.dp))
        Box(
            modifier = Modifier.size(88.dp).clip(RoundedCornerShape(29.dp)).background(c.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .background(c.surface)
                    .border(1.dp, c.line, RoundedCornerShape(21.dp)),
                contentAlignment = Alignment.Center,
            ) {
                VidnoIcon(icon, tint = c.accentText, size = 29.dp)
            }
        }
        Spacer(Modifier.height(23.dp))
        Text(
            text = title,
            color = c.ink,
            fontFamily = Onest,
            fontSize = 27.sp,
            lineHeight = 31.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-.045 * 27).sp,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            color = c.muted,
            fontFamily = Onest,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 13.dp),
        )
        Spacer(Modifier.height(24.dp))
        content()
    }
}

@Composable
private fun PermissionGate(onRequest: () -> Unit, onOpenSettings: () -> Unit) {
    val c = vidnoColors()
    GateScaffold(
        kicker = "Подключение",
        title = "Подключите\nGoogle Календарь",
        body = "BSplan читает события из системного Google Календаря и добавляет новые. Разрешите доступ к календарю — данные обрабатываются только на устройстве.",
        icon = R.drawable.ic_cloud_sync,
    ) {
        PrimaryButton(
            text = "Разрешить доступ к календарю",
            onClick = onRequest,
            modifier = Modifier.fillMaxWidth().testTag("permission-request"),
        )
        Text(
            text = "Настройки приложения",
            color = c.ink2,
            fontFamily = Onest,
            fontSize = 11.5.sp,
            fontWeight = FontWeight(600),
            modifier = Modifier
                .padding(top = 10.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenSettings)
                .padding(horizontal = 12.dp, vertical = 9.dp),
        )
        Text(
            text = "Нужны разрешения на чтение и запись календаря. Приложение не запрашивает доступ к сети.",
            color = c.faint,
            fontFamily = Onest,
            fontSize = 10.5.sp,
            lineHeight = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun NoGoogleGate(
    onRetry: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val c = vidnoColors()
    GateScaffold(
        kicker = "Синхронизация",
        title = "Google Календарь\nне найден",
        body = "Добавьте Google-аккаунт и включите синхронизацию календаря в настройках Android. Как только календарь появится в системе, нажмите «Проверить снова».",
        icon = R.drawable.ic_calendar_range,
    ) {
        PrimaryButton(
            text = "Проверить снова",
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth().testTag("no-google-retry"),
        )
        Text(
            text = "Настройки аккаунтов",
            color = c.ink2,
            fontFamily = Onest,
            fontSize = 11.5.sp,
            fontWeight = FontWeight(600),
            modifier = Modifier
                .padding(top = 9.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenAccounts)
                .padding(horizontal = 12.dp, vertical = 9.dp),
        )
        Text(
            text = "Открыть настройки приложения",
            color = c.muted,
            fontFamily = Onest,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .padding(top = 2.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenSettings)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun ErrorGate(message: String, onRetry: () -> Unit) {
    GateScaffold(
        kicker = "Ошибка",
        title = "Не удалось загрузить\nкалендарь",
        body = "$message\n\nПроверьте разрешения и доступность Google Календаря, затем попробуйте снова.",
        icon = R.drawable.ic_info,
    ) {
        PrimaryButton(
            text = "Повторить",
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth().testTag("error-retry"),
        )
    }
}

@Composable
private fun LoadingGate() {
    val c = vidnoColors()
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Календарь",
            color = c.accentText,
            fontFamily = Onest,
            fontSize = 13.sp,
            fontWeight = FontWeight(650),
        )
        Spacer(Modifier.height(18.dp))
        CircularProgressIndicator(
            color = c.accent,
            strokeWidth = 2.5.dp,
            modifier = Modifier.size(26.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Загружаем Google Календарь…",
            color = c.muted,
            fontFamily = Onest,
            fontSize = 11.5.sp,
        )
    }
}
