# Журнал дефектов BSplan (ранее «Видно») 1.0.0

Цикл: найти → исправить → перепроверить → прогнать регрессию. Все записи ниже
закрыты по доступным локальным проверкам. Устройство/эмулятор недоступны —
см. внешние пробелы в [QA-REPORT.md](QA-REPORT.md).

| ID | Severity | Где | Симптом и причина | Исправление | Ретест / регрессия | Статус |
|---|---|---|---|---|---|---|
| D-001 | Blocker (сборка) | `ui/CalendarScreen.kt`, `AdaptiveEventColumn` | Первая компиляция UI: `SubcomposeLayout` измерялся как `Measurable`, но `measure()` возвращает `Placeable`; ошибки типов `sumOf`, `Placeable?` | Типы колонки и «+N» заменены на `Placeable` | `compileDebugKotlin`; `VidnoUiTest.calendarRenders…`; полный прогон 57 тестов | Closed |
| D-002 | Major (сборка) | `ui/VidnoApp.kt` | Material3 `ModalBottomSheet` и `rememberModalBottomSheetState` требуют opt-in experimental API | `@OptIn(ExperimentalMaterial3Api::class)` на `VidnoApp` | `compileDebugKotlin`; все 10 Compose UI-тестов, включая шторки | Closed |
| D-003 | Blocker (виджет, runtime) | `res/layout/widget_*.xml` | Robolectric/RemoteViews `InflateException`: `android.widget.Space` и `android.widget.View` запрещены в RemoteViews | Заменены на разрешённые `TextView` с фоном/нулевым размером; все `id` сохранены | `WidgetRendererTest` (9 тестов) после замены: inflate/layout проходят; [widget-calendar.png](../artifacts/qa/widget-calendar.png), [widget-upcoming.png](../artifacts/qa/widget-upcoming.png) | Closed |
| D-004 | Blocker (виджет, runtime) | `res/layout/widget_agenda.xml`, `WidgetRenderer.buildAgendaRemoteViews` | Ещё один `InflateException`: `ScrollView` не разрешён в RemoteViews, значит произвольная прокрутка повестки-виджета невозможна | Заменён на height-budgeted `LinearLayout`: группы и строки добавляются, пока помещаются; иначе подпись «Ещё N событий — откройте приложение». Добавлены тест на обрезку и рендер | `WidgetRendererTest.agendaRenders…` (полная высота), `agendaFitsPhoneHeight…` (720 dp, обрезка), `agendaEmptyState…`; `WidgetScreenshotTest` | Closed |
| D-005 | Major (логика) | `domain/DateRules.upcomingEvents` | Сортировка `sortEvents` (all-day-first) применялась ко всему горизонту: all-day события разных будущих дат выстраивались раньше обычных событий и нарушали хронологию API | Сортировка по дате, затем all-day-first внутри дня, времени и названию; `sortEvents` оставлена для одного дня | `DateRulesTest` 13/13 (добавлены проверки порядка 21–27 декабря); полный прогон | Closed |
| D-006 | Major (данные) | `AppSheet.Event`, `VidnoViewModel.openEventFromExternal`, `MainActivity`, `WidgetRenderer.agendaRow` | Внешний клик по повторяющемуся событию передавал только id и мог открыть первое вхождение вместо выбранного | В event-ссылке появился `startMillis` и `EXTRA_OPEN_EVENT_START`; поиск по id+началу, при несовпадении — честное «не найдено»; из UI дня/повестки передаётся `event.startMillis` | `VidnoViewModelTest.externalEventCanAddressOneOccurrence…` (13/13); полный прогон 57 тестов | Closed |
| D-007 | Blocker (релиз) | `app/build.gradle.kts`, release signing | Release APK не был подписан / не имел release signing config | Добавлены `signingConfigs.release` из локального gitignored `keystore/keystore.properties`; собран подписанный APK; `dist/vidno-calendar-1.0.0.apk` + SHA256SUMS | `assembleRelease` SUCCESS; `apksigner verify --verbose --print-certs`: Verifies (v2); сертификат CN=Vidno; `zipalign -c`: successful | Closed |
| D-008 | Blocker (релиз, lintVital) | `res/values-night/colors.xml`, `res/values/colors.xml` | `lintVitalRelease` падал: `vidno_bg_dark` объявлен только в `values-night` без базового ресурса (`MissingDefaultResource`) | Добавлено базовое объявление `vidno_bg_dark` в `values/colors.xml` | Повторный `assembleRelease` — BUILD SUCCESSFUL; lintVitalRelease прошёл; полный тест-прогон после правки — 57/57 | Closed |
| D-009 | P1 (blocker, логика) | `ui/VidnoViewModel.kt` (`reload`, `addEvent`, `deleteEvent`) | Независимое ревью: `CancellationException` перехватывался общим `catch (Exception)`. Штатный `reload()` отменяет предыдущий; отменённая задача могла записать `ERROR`/toast и перетереть новые данные | `catch (CancellationException) { throw e }` во всех трёх корутинах; после каждого `withContext` проверка `isActive`; добавлена блокирующая регрессия | Новый `VidnoViewModelTest.cancelledReloadDoesNotTurnIntoErrorOrOverwriteNewData` (16/16); полный прогон 66/66 | Closed |
| D-010 | P1 (blocker, данные) | `domain/DateRules.kt`, `CalendarScreen`, `UpcomingScreen`, `Sheets`, `WidgetRenderer` | Независимое ревью: многодневное событие попадало только в день старта; ongoing-событие, начавшееся вчера, исключалось из `upcoming` | Добавлены `eventLastDate`, `eventsOnDate`; `eventsByDate` раскладывает событие по всем занимаемым дням (с границами периода); `upcomingEvents` фильтрует по пересечению с горизонтом; дата в шторке показывает диапазон; повестка/сетка/виджет используют новую раскладку | Новые `DateRulesTest.multiDay…`, `overnight…`, обновлённый ongoing-тест (15/15); `WidgetRendererTest.multiDayEvent…` (12/12); UI 11/11; полный 66/66 | Closed |
| D-011 | P2 (данные) | `ui/VidnoViewModel.kt` (`zone`), `data/GoogleCalendarRepository.kt` | Независимое ревью: зона фиксировалась при создании; после смены пояса приложение показывало/создавало события в старой зоне, виджет — в новой | `zone` стал изменяемым; `syncZone()` вызывается в `reload()` и `refreshClock()`, обновляет `state.zone/today/anchor`; репозиторий без явной fixedZone читает системную зону при вставке | Новый `VidnoViewModelTest.timeZoneChangeIsPickedUpOnNextReload` (16/16); полный 66/66 | Closed |
| D-012 | P2 (данные/UI) | `data/Models.kt`, `GoogleCalendarRepository.loadEvents`, `Sheets.EventSheetContent`, `VidnoViewModel.deleteEvent` | Независимое ревью: `editable` учитывал только `RRULE`; удаление предлагалось для read-only календарей и давало неверную ошибку | В `CalendarEvent` добавлен `canWrite`; `editable = rrule пуст && canWrite`; репозиторий переносит право; шторка не показывает удаление и объясняет причину; ViewModel отдельно блокирует read-only | `GoogleCalendarRepositoryTest.instances…` (+read-only строка), `VidnoViewModelTest.readOnlyCalendarEventCannotBeDeleted`; полный 66/66 | Closed |
| D-013 | P2 (виджет) | `widget/WidgetRenderer.kt` (PendingIntent строк/дней) | Независимое ревью: requestCode — линейный хеш, возможны коллизии; `FLAG_UPDATE_CURRENT` перезаписывал extras, строка могла открыть другое событие | День: requestCode 10/30 + data `vidno://widget/<id>/day/<date>`; событие: requestCode 20 + data `…/event/<id>/<startMillis>`; остальным добавлен уникальный data-URI с widgetId/code | Все 12 widget-тестов (инфляция с новыми URI); доставка клика остаётся GAP (нужен лаунчер) | Closed по коду; runtime-клик — GAP |
| D-014 | P2 (виджет) | `WidgetRenderer.eventCapacity`, календарный виджет | Независимое ревью: capacity принудительно ≥2 даже при `h=240/320`, где 2 чипа не помещаются → переполнение дня | Capacity `0..8`; при 0 — только дата без чипов, при 1 — один «+N»; отрисовка использует `capacity-1` событий + «+N» | `capacityIs…` (0 на 320/3 и 240/4), новый `tinyWidgetWithZeroCapacity…`; полный 66/66 | Closed |
| D-015 | P2 (документация) | `README.md` (Google-ограничения) | Независимое ревью: утверждение «напоминания выключены» опиралось на `HAS_ALARM=0`, но провайдер может вычислять поле; на устройстве не проверено | Формулировка заменена: поле передаётся, но отключение напоминаний не подтверждено; отмечено в GAP | Просмотр README/QA-REPORT | Closed |
| D-016 | P2 (данные/UI) | `ui/Sheets.kt` (EventSheetContent) | Независимое ревью: fallback по одному id мог после исчезновения вхождения серии молча показать другое вхождение | Fallback удалён: поиск только `id + startMillis`; при несовпадении — экран «Событие не найдено» | Регрессия в UI/ViewModel-тестах выбора вхождения; полный 66/66 | Closed |
| D-017 | P3 (навигация) | `MainActivity.onCreate` | Независимое ревью: после закрытия шторки поворот пересоздавал Activity с тем же widget-intent и снова открывал шторку | `handleIntent(intent)` вызывается только при `savedInstanceState == null`; новые клики приходят через `onNewIntent` | Просмотр кода; инструментального теста поворота нет (GAP) | Closed по коду |
| D-018 | P2 (виджет) | `WidgetRenderer.buildAgendaRemoteViews`, футер повестки | Повторное ревью после B-02: `remaining = upcoming.size - shownTotal` смешивало уникальные события с повторяющимися строками многодневных. В примере 7 уникальных событий, 5 строк, из них M дважды, F не показан — футер ошибочно писал «Конец списка» | Ведётся `shownOccurrences: HashSet<Pair<Long,Long>>` (id+startMillis); `remainingTotal = upcoming.count { key !in shownOccurrences }`; учтены recurring instances с общим id | Новый `WidgetRendererTest.agendaFooterCountsUnshownOccurrencesNotRepeatedMultiDayRows` — «Ещё 2 события…»; полный прогон 67/67; release пересобран | Closed |
| D-019 | P1 (реальный лаунчер) | `WidgetRenderer.buildCalendarRemoteViews`, слои недель/дней | На реальном Samsung Galaxy S23 после добавления виджета и повторных обновлений числа дней дублировались: AppWidgetHostView переиспользует View-дерево, а `RemoteViews.addView` в слоты недель дописывал новые копии недель поверх старых (в Robolectric каждый тест применял RemoteViews к новому хосту и не воспроизводил) | Перед `addView` в слоты недели/дня и контейнер событий вызывается `removeAllViews`; новые копии не накапливаются | Новый `WidgetRendererTest.reapplyingCalendarRemoteViewsToSameHostDoesNotDuplicateWeeks` (14 тестов виджета); полный прогон **68/68**; release пересобран и установлен на S23, после refresh виджет без дублей; снимок не публикуется (личные события) | Closed |

## Наблюдения по тестам (не дефекты продукта)

- Первые версии тестовых ожиданий для плюрализации (`21 день`, а не `21 дней`) и
  для смещения `addWeeks` были исправлены в тестах; это ошибки ожиданий, не
  поведения продукта.
- В тестовом фейковом `CalendarContract`-провайдере исправлены имена колонок
  (`account_type`, `calendar_id`), id экземпляра `101` и право записи второго
  календаря. После этого все 8 тестов репозитория прошли.
- Промежуточные падения Compose-теста из-за трёх совпадающих узлов
  «Английский язык» (сетка на фоне + шторка дня) не стали изменением продукта:
  селектор теста ограничен шторкой дня (`hasAnyAncestor(hasTestTag("day-sheet"))`).
- Robolectric `captureToImage()` не отдаёт кадр в этом окружении (таймаут
  PixelCopy). Для QA-рендеров используется `decorView.draw(Canvas(bitmap))`
  после `waitForIdle()`; это тестовый инструмент, не изменение продукта.
- После независимого ревью добавлены тесты, закрывающие замечания к отчёту:
  4-недельный Compose-экран и 4-недельный виджет (28 дней, 4 слота),
  прямой хронологический порядок `upcomingEvents`, capacity нулевой высоты.
- В записях D-001…D-008 числа тестов на момент того цикла исторические (57);
итоговый прогон после раунда D-009…D-019 — **68 тестов, 0 сбоев**.

## Принятые остаточные риски

- **P3:** exported-провайдер виджета помимо системного `APPWIDGET_UPDATE`
  принимает custom actions `PREV/NEXT/TODAY/SHOW_WEEKENDS/REFRESH` без
  permission. Любое приложение может сдвинуть страницы/вызвать refresh;
  календарные данные не раскрываются. Вынос действий в неэкспортированный
  receiver — технический долг.
- **Hand-off:** `keystore/vidno-release.jks` и `keystore/keystore.properties`
  локально лежат в рабочем дереве и только перечислены в `.gitignore`; `.git`
  в проекте нет. Не архивировать корень проекта целиком без исключения
  `keystore/`; для распространения — только `dist/vidno-calendar-1.0.0.apk`,
  `dist/SHA256SUMS.txt` и документация. Ключ в APK не входит.
