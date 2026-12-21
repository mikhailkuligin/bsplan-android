# Матрица проверок BSplan (ранее «Видно») 1.0.0

Дата: 2026-12-21. Все автоматические проверки — локальные (JVM/Robolectric
4.16.1, Robolectric native graphics). `PASS` означает, что тест пройден в
последнем полном прогоне `testDebugUnitTest` (83 теста, 0 сбоев).
`GAP` — проверка не выполнена из-за недоступности устройства/эмулятора;
это не подтверждённое соответствие.

## Функциональные требования

| ID | Требование | Проверка / доказательство | Статус |
|---|---|---|---|
| CAL-01 | Сетка начинается с понедельника; по умолчанию 3 недели, 21 ячейка; диапазон 21 дек — 10 янв | `DateRulesTest.mondayOf…`, `fullWeeks…`, `weekCount…`; `VidnoUiTest.calendarRenders…`; `WidgetRendererTest.calendarDefault…`; [app-calendar.png](../artifacts/qa/app-calendar.png) | PASS |
| CAL-02 | 2/3/4 недели дают 14/21/28 ячеек; листание на выбранное число недель; «Сегодня» возвращает якорь | `DateRulesTest.addWeeks…`; `VidnoViewModelTest.navigation…`; `VidnoUiTest.settingsLive…`, `rangeArrows…`, `horizontalSwipeMovesCalendarRange`, `fourWeekMode…`; `WidgetRendererTest.twoWeeks…`, `switchingRange…`, `fourWeeksRender…` | PASS |
| CAL-03 | «Скрыть выходные»: 5 колонок (пн–пт), сетка всегда с понедельника; повестка не меняется | `DateRulesTest.hiddenWeekends…`; `VidnoViewModelTest.settingsChanges…`; `WidgetRendererTest.hideWeekends…` (15 ячеек); `VidnoUiTest.settingsLive…` | PASS |
| CAL-04 | Если сегодня сб/вс скрыт — плашка «Сегодня … скрыт как выходной · Показать» | `WidgetRendererTest.hideWeekends…`; UI-компонент `WeekendNote` — в `CalendarScreen.kt`; прямого UI-теста плашки нет | PASS (логика/виджет), UI-рендер не отдельным тестом |
| UP-01 | Горизонт `[сейчас; конец (сегодня+6)]`; завершившиеся timed скрыты, all-day сегодня, ongoing и начинающиеся сейчас, события на 7-й день остаются | `DateRulesTest.upcomingHorizon…`, `upcomingKeepsAllDayTodayOngoingEvents…`; `VidnoViewModelTest.readyState…`, `settingsChanges…` | PASS |
| UP-02 | Рейка 7–21 дня с точками (горизонтальная прокрутка); переход по рейке; прокрутка; групповые заголовки; счётчики; конец списка; пустое состояние | `VidnoUiTest.upcomingScrolls…`, `emptyUpcoming…`, `upcomingHorizonChoice…`; `WidgetRendererTest.agendaRenders…`, `agendaEmptyState…`, `agendaFits…`; [app-upcoming.png](../artifacts/qa/app-upcoming.png) | PASS |
| UP-03 | Горизонт «Предстоящих» и виджета-повестки: выбор 1, 2 или 3 недели; диапазон запроса, даты рейки, meta, конец списка и пустое состояние меняются вместе | `DateRulesTest.upcomingHorizonCanBeOneTwoOrThreeWeeks`; `VidnoViewModelTest.setUpcomingWeeks…`; `VidnoUiTest.upcomingHorizonChoice…`; `WidgetRendererTest.agendaUsesTheSelectedUpcomingHorizon`, `agendaEmptyTitleFollows…` | PASS |
| DAY-01 | Шторка дня: заголовок, число событий, пустой день, добавление события | `VidnoViewModelTest.eventFromDay…`; `VidnoUiTest.daySheet…`, `newEvent…` | PASS |
| EV-01 | Шторка события: календарь, дата, время, место, заметка; возврат к дню | `VidnoUiTest.daySheetToEventDetailAndBack`; `VidnoViewModelTest.eventFromDay…` | PASS |
| EV-02 | Повторяющиеся события помечены только для чтения; удаление серии отклоняется | `VidnoViewModelTest.deleteRecurringEvent…`; `GoogleCalendarRepositoryTest.deleteEvent…` | PASS |
| EV-03 | Редактирование одиночного события: форма предзаполнена, изменения уходят в `CalendarContract.Events`, серия и read-only защищены | `VidnoUiTest.eventCanBeEditedFromDetailSheet`; `VidnoViewModelTest.editEventSaves…`, `cancelEditing…`, `moveEventDateRejects…`; `GoogleCalendarRepositoryTest.updateEvent…` | PASS |
| EV-04 | Перенос даты из шторки события сохраняет время и длительность; многодневные all-day сохраняют число дней | `DateRulesTest.moveEventToDate…`; `VidnoViewModelTest.moveEventDatePreservesTimeAndDuration`; кнопка `move-event-date` в `EventSheetContent`; системный диалог даты не автоматизирован | PASS (логика и кнопка), диалог — GAP |
| ADD-01 | Создание события: проверка пустого названия и интервала; запись в `EventDraft`; выбор доступного для записи календаря | `VidnoViewModelTest.addEvent…`, `invalidDraft…`; `VidnoUiTest.newEventValidationThenSave`; `GoogleCalendarRepositoryTest.createEvent…` | PASS |
| ADD-02 | При создании события «Весь день» включено по умолчанию; переключатель времени доступен после выключения | `VidnoUiTest.newEventValidationThenSave` (`assertIsOn`, отсутствие полей времени, запись `allDay=true`) | PASS |
| DEL-01 | Удаление одиночного события только после подтверждения; UI закрывается; сообщение | `VidnoUiTest.deletingAnEventRequiresConfirmation`; `VidnoViewModelTest.delete…`; `GoogleCalendarRepositoryTest.deleteEvent…` | PASS |
| GATE-01 | Без разрешений — экран запроса; после выдачи — загрузка; без Google-календарей — экран объяснения с повтором; ошибка — экран повтора | `VidnoViewModelTest.withoutPermission…`, `withoutGoogle…`, `errorState…`; `VidnoUiTest.permissionGate…`, `noGoogleGate…` | PASS (логика и Compose), системный permission-диалог не проверялся — GAP |
| NAV-01 | Внешние переходы из виджета: шторка дня/события, настройки, новое событие; повторяющаяся серия открывает нужный экземпляр | `VidnoViewModelTest.externalDayOpens…`, `externalEventCanAddressOneOccurrence…`, `openEventFromExternal…`; PendingIntent extras в `WidgetRenderer.kt` | PASS (state), widget click на устройстве — GAP |
| MD-01 | Многодневные all-day и ночные timed-события видны в каждом занимаемом дне (сетка, шторка дня, повестка, виджеты), ongoing не исчезает из «Предстоящих» | `DateRulesTest.multiDay…`, `overnight…`; `WidgetRendererTest.multiDayEvent…`; `UpcomingScreen`/`CalendarScreen`/`Sheets` используют `eventsByDate`/`eventsOnDate`; полный прогон 83/83 | PASS |
| ERR-01 | Отмена предыдущего `reload()` (resume, настройки, observer) не показывает ERROR/toast и не перетирает свежие данные | `VidnoViewModelTest.cancelledReloadDoesNotTurnIntoErrorOrOverwriteNewData` (реальный IO-поток, CountDownLatch); полный прогон 83/83 | PASS |
| TZ-01 | Смена системного часового пояса подхватывается без перезапуска процесса; запросы и создание используют новую зону | `VidnoViewModelTest.timeZoneChangeIsPickedUpOnNextReload`; `GoogleCalendarRepository` без fixedZone читает `DateRules.systemZone()` | PASS (логика), системная смена пояса на устройстве — GAP |
| RO-01 | События read-only календарей не предлагают удаление; прямое удаление отклоняется с понятной причиной | `GoogleCalendarRepositoryTest.instances…` (read-only `editable=false`); `VidnoViewModelTest.readOnlyCalendarEventCannotBeDeleted`; `EventSheetContent` не показывает кнопку | PASS |

## Виджеты

| ID | Требование | Проверка / доказательство | Статус |
|---|---|---|---|
| WID-01 | Календарный RemoteViews: 2–4 недели, шапка, перелистывание, 7/5 колонок, today-подсветка, будни/выходные, «+N», безопасный 0-capacity на минимальной высоте, отсутствие дублей при повторном reapply | `WidgetRendererTest` (14 тестов, включая `fourWeeksRender…`, `tinyWidget…`, `multiDay…`, `reapplyingCalendarRemoteViews…`), [widget-calendar.png](../artifacts/qa/widget-calendar.png); снимок на S23 не публикуется (личные события) | PASS (Robolectric + реальный S23) |
| WID-02 | Повестка-виджет: рейка, группы, строки событий, пустота, честное «Ещё N событий — откройте приложение» без ScrollView; N считает не показанные occurrences, а не строки (многодневные события) | `WidgetRendererTest.agendaRenders…`, `agendaFitsPhoneHeight…`, `agendaEmptyState…`, `agendaFooterCountsUnshownOccurrences…`; [widget-upcoming.png](../artifacts/qa/widget-upcoming.png) | PASS (Robolectric) |
| WID-03 | Fallback-сообщения виджета без прав/календаря; ограничение числа строк по высоте | `WidgetRendererTest.messageWidget…`, `capacityIs…`, `tinyWidgetWithZeroCapacity…`; `WidgetRenderer.buildMessage`/`eventCapacity` | PASS |
| WID-04 | Кнопки prev/next/сегодня/показать выходные, клики по дням/событиям через PendingIntent; уникальные data URI против коллизий requestCode | Код `VidnoWidgetProvider.onReceive`, `WidgetRenderer.*PendingIntent` (data `vidno://widget/...`); на устройстве/лаунчере не нажимались | GAP (доставка), PASS по коду уникальности |
| WID-05 | Обновление после изменения данных/полуночи/часового пояса; перерисовка после ресайза | Код `onDataChanged`, `DateChangeReceiver`, `onAppWidgetOptionsChanged`; системные события на устройстве не проверялись | GAP |

## Данные Google Календаря (через `CalendarContract`)

| ID | Требование | Проверка / доказательство | Статус |
|---|---|---|---|
| GC-01 | Только видимые календари `com.google`; маппинг имени, аккаунта, цвета, primary, прав записи | `GoogleCalendarRepositoryTest.calendarsUseOnly…` (fakeprovider, проверка selection/args) | PASS (эмуляция провайдера) |
| GC-02 | `Instances` → `CalendarEvent`: title, begin/end, all-day, description, location, RRULE, `canWrite/editable`; фильтр по границам | `GoogleCalendarRepositoryTest.instancesAreMapped…` (включая read-only событие) | PASS (эмуляция) |
| GC-03 | `createEvent`: выбор основного доступного календаря, fallback с read-only; поля `CALENDAR_ID/TITLE/DTSTART/DTEND/ALL_DAY/EVENT_TIMEZONE/HAS_ALARM`; UTC для all-day | `GoogleCalendarRepositoryTest.createEvent…`, `createAllDayEvent…`, `createEventWithoutWritable…` | PASS (эмуляция) |
| GC-04 | `updateEvent` и `deleteEvent`: проверка `RRULE` и read-only, обновление полей одиночного события, удаление одиночного | `GoogleCalendarRepositoryTest.updateEvent…`, `deleteEvent…` | PASS (эмуляция) |
| GC-05 | Живая синхронизация с реальным Google-аккаунтом и системным sync-адаптером | На устройстве не выполнялась; на эмуляторе нет аккаунта и сам эмулятор не запускается | GAP |

## Сборка, релиз, качество

| ID | Требование | Проверка / доказательство | Статус |
|---|---|---|---|
| REL-01 | `assembleDebug` и `assembleRelease` проходят; release подписан; lintVitalRelease проходит | Gradle: BUILD SUCCESSFUL; `apksigner verify` — Verifies (v2), signer CN=Vidno; SHA-256 в `dist/SHA256SUMS.txt` | PASS |
| REL-02 | Манифест: только `READ_CALENDAR`, `WRITE_CALENDAR` (+ системный dynamic receiver permission), нет `INTERNET`; receiver виджета зарегистрирован; label BSplan | `aapt2 dump badging` и `aapt2 dump xmltree`: label BSplan, versionName 1.0.0, minSdk 26, targetSdk 35; receiver и APPWIDGET_UPDATE присутствуют; иконка [bsplan-icon.png](../artifacts/qa/bsplan-icon.png) | PASS |
| REL-03 | APK устанавливается и запускается на реальном Samsung Galaxy S23, читает реальный Google Календарь | S23 SM-S9110, Android 17: `adb install -r` Success, version 1.0.0, запуск, 6 реальных календарей, тёмная тема; см. QA-REPORT раздел «Проверка на реальном Samsung Galaxy S23» | PASS (частично: чтение) |
| REL-04 | Тёмная тема подтверждена; ландшафт, TalkBack, крупный шрифт | Тёмная тема — реальный S23; ландшафт/TalkBack/крупный шрифт не проверялись | PARTIAL / GAP |
| REL-05 | Виджет размещён на главном экране One UI, отрисовывается реальными данными | S23, One UI Home: меню «Виджеты» → BSplan → «Добавить»; после D-019 и переустановки — без дублей; снимок не публикуется (личные события) | PASS (размещение/рендер); нажатия и ресайз — GAP |
| REL-06 | Нет известных открытых дефектов уровня release-blocker | Журнал [DEFECT-LOG.md](DEFECT-LOG.md): 19 записей D-001…D-019 закрыты, P1/P2 из двух проходов независимого ревью и P1 с реального лаунчера исправлены, полный прогон 83/83; GAP и принятые P3 описаны в QA-REPORT | PASS (по доступному объёму проверок) |

## Ручной smoke перед публикацией (обязателен)

1. Установить `dist/vidno-calendar-1.0.0.apk` на телефон с Google-аккаунтом и
   включённой синхронизацией календаря; пройти запрос `READ/WRITE_CALENDAR`.
2. Проверить реальный календарь: сетка, «Предстоящие», создание события из
   приложения и из виджета, появление в Google Календаре, удаление одиночного
   события, повторяющаяся серия только для чтения.
3. Добавить оба виджета на домашний экран; проверить размеры/ресайз, клики по
   дням и событиям, кнопки перелистывания/сегодня/показать выходные; перезагрузку.
4. Проверить смену темы, ландшафт, крупный шрифт, TalkBack.
