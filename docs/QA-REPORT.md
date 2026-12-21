# QA-отчёт BSplan (ранее «Видно») 1.0.0

Дата: **21.12.2026** (Europe/Moscow). Объект: Android-приложение и домашний
виджет BSplan, package `ru.dsh.vidno`, versionName `1.0.0`, versionCode `1`.
Платформа сборки: JVM 17, Android Gradle Plugin 8.9.1, Kotlin 2.2.10,
compileSdk 36, minSdk 26, targetSdk 35.

## Итог

| Область | Результат |
|---|---|
| Сборка `assembleDebug` | SUCCESS |
| Сборка `assembleRelease` (lintVitalRelease) | SUCCESS |
| Автотесты `testDebugUnitTest` | **83 теста, 0 failures, 0 errors** (7 тест-классов) |
| Release APK | `dist/vidno-calendar-1.0.0.apk`, 8 530 920 байт |
| SHA-256 APK | `1a2eff3ce0bdb91aa91fce7192144e20c6062cd4f6325ab2a160a889fa611265` |
| Подпись | `apksigner verify`: **Verifies**, APK Signature Scheme v2; 1 signer, DN `CN=Vidno, O=Vidno Android, C=RU`, RSA 3072 |
| Выравнивание | `zipalign -c -P 16 -v 4`: Verification successful |
| Манифест | `aapt2`: label **BSplan**, versionName 1.0.0, minSdk 26, targetSdk 35; permissions только `READ_CALENDAR`, `WRITE_CALENDAR` (+ системный dynamic receiver permission); `INTERNET` отсутствует; receiver `VidnoWidgetProvider` с `APPWIDGET_UPDATE` и meta-data, `DateChangeReceiver` с `DATE_CHANGED/TIME_SET/TIMEZONE_CHANGED` присутствуют |
| Независимое QA-ревью | Проведено в два прохода. Выявлены 2 P1 и 7 P2 (плюс 2 P3/hand-off риска). P1/P2 исправлены, на них добавлены регрессионные тесты; release пересобран. Открытых P0/P1/P2 нет. |
| Известные открытые дефекты уровня release-blocker | **нет** по доступным локальным проверкам и повторному прогону (см. журнал дефектов) |
| Проверка на реальном устройстве | **выполнена на Samsung SM-S9110 (Galaxy S23), Android 17**: установка release APK, запуск, чтение реальных Google-календарей, тёмная тема, добавление виджета на главный экран One UI и его отображение. Эмулятор в среде по-прежнему не стартует; подробно ниже |

## Автотесты

Команда: `.\gradlew.bat --no-daemon --console=plain testDebugUnitTest`.
Лог последнего прогона: `build-test.log`. XML-результаты:
`app/build/test-results/testDebugUnitTest/TEST-*.xml`.

| Тест-класс | Тестов | Сбой | Что покрывает |
|---|---:|---:|---|
| `ru.dsh.vidno.domain.DateRulesTest` | 18 | 0 | Пн-первый, 2–4 недели, скрытие выходных, шаг якорей, плюрализация, заголовки, горизонт `сейчас…+6`/1–3 недели, UTC-даты all-day, хронологический порядок, интервалы/длительности; многодневные all-day и ночные timed-события, наложение на день, ongoing-события; перенос timed- и многодневных all-day-событий |
| `ru.dsh.vidno.ui.VidnoViewModelTest` | 21 | 0 | Фазы LOADING/PERMISSION/NO_GOOGLE/ERROR/READY; запросы диапазонов; настройки/сброс/якорь; add/edit/delete; перенос даты; горизонт «Предстоящих» 1–3 недели и перезагрузка диапазона; ошибки; возврат из события/редактора к дню; внешние day/event-ссылки; выбор вхождения серии; отмена устаревшего `reload()` не показывает ошибку; смена часового пояса; read-only и повторяющиеся события защищены |
| `ru.dsh.vidno.data.GoogleCalendarRepositoryTest` | 10 | 0 | `Calendars` (фильтр, маппинг, fallback цвета), `Instances` (границы, маппинг, read-only `editable=false`), `createEvent` (поля, выбор календаря, UTC для all-day, ошибки), `updateEvent` (поля, RRULE, read-only, отсутствие события), `deleteEvent` (RRULE/одиночное) на фейковом `ContentProvider` |
| `ru.dsh.vidno.ui.VidnoUiTest` | 14 | 0 | Реальный Compose-экран через Robolectric: календарь, настройки→«События»→сброс, выбор горизонта 1/2/3 недели, шторка дня→событие→назад, создание события с валидацией и «Весь день» по умолчанию, редактирование события, удаление с подтверждением, прокрутка повестки, пустое состояние, permission/no-google переходы, стрелки и свайпы диапазона/сегодня, 4-недельный режим (28 дней) |
| `ru.dsh.vidno.widget.WidgetRendererTest` | 16 | 0 | RemoteViews-инфляция календаря (3/2/4 недели, выходные, today-пилюля), повестка (полная/пустая/обрезанная по высоте, горизонт 1–3 недели), fallback-сообщение, capacity на минимальной высоте (0 чипов), многодневное событие в нескольких днях, корректный счётчик «Ещё N», повторное применение RemoteViews к тому же View без дублей недель |
| `ru.dsh.vidno.ui.VidnoScreenshotTest` | 2 | 0 | Native-graphics рендер [app-calendar.png](../artifacts/qa/app-calendar.png), [app-upcoming.png](../artifacts/qa/app-upcoming.png) |
| `ru.dsh.vidno.widget.WidgetScreenshotTest` | 2 | 0 | Native-graphics рендер [widget-calendar.png](../artifacts/qa/widget-calendar.png), [widget-upcoming.png](../artifacts/qa/widget-upcoming.png) |
| **Итого** | **83** | **0** | |

Все тесты локальные (JVM + Robolectric 4.16.1; Compose UI-test-junit4;
Robolectric @GraphicsMode(NATIVE)). Суммы получены из XML-отчётов, не из
ручного счёта.

### Покрытие ключевых требований

- Проверены очищенные доменные правила, фазы ViewModel и конкурентные
  `reload()`, реальные Compose-взаимодействия и реальная инфляция/отрисовка
  RemoteViews-виджетов.
- Проверены реальные параметры `ContentResolver`-запросов и `ContentValues`
  на фейковом `CalendarContract`-провайдере, а не только «чистые» модели.
- Проверены оба вида виджета и их рендеры; UI-скриншоты приложения — из
  реального UI-кода на демо-данных, 720×1560 px (360×780 dp, xhdpi).
- Отрисовка виджетов в тесте: ширина 720 px (360 dp), высота 1440 px (720 dp).
- В `TEST-MATRIX.md` приведено соответствие требований тестам и отдельно
  отмечены непроверенные пункты.

## Независимое ревью и повторный цикл

Независимый QA-ревьюер (read-only) проверил исходники, тесты, отчёты, APK и
скриншоты. Артефактные заявления (57 тестов до цикла, SHA/подпись, размер
APK) подтвердились. Дополнительно найдены:

- **P1:** отменённый `reload()` ловил `CancellationException` общим `catch` и
  мог показать ошибку/toast; **P1:** многодневные события показывались только
  в день старта и терялись в следующие дни/виджете.
- **P2:** смена часового пояса не подхватывалась без перезапуска; кнопка
  удаления показывалась для read-only календарей; коллизии requestCode
  PendingIntent у строк повестки; capacity=2 на минимальной высоте виджета;
  обещание про `HAS_ALARM=0`; fallback в шторке события мог открыть не то
  вхождение серии.
- **P3/hand-off:** повторное применение deep link после поворота; exported
  receiver принимает custom actions без permission; keystore лежит локально
  в дереве проекта (см. «Остаточные риски»).
- Замечания к отчёту (4-недельный UI/виджет, прямой тест сортировки) закрыты
  добавленными тестами.

Повторный проход ревьюера подтвердил закрытие B-01…B-08, но нашёл новый
**P2** в следствии B-02: футер «Ещё N событий» виджета-повестки вычитал из
числа событий количество строк, а многодневное событие даёт несколько строк.
Исправлено: считаются уникальные occurrences (`id + startMillis`), которым не
досталось строки; добавлена регрессия `agendaFooterCountsUnshownOccurrences…`.

После обоих циклов и доработок: **83 теста, 0 failures/errors**, release пересобран и
перепроверен. Записи — в [DEFECT-LOG.md](DEFECT-LOG.md) (D-009…D-018 и
принятые риски).

## Проверка на реальном Samsung Galaxy S23

Устройство: **Samsung SM-S9110 (Galaxy S23)**, Android 17, One UI Home,
подключение USB/ADB. Установлен release
`vidno-calendar-1.0.0.apk` (SHA-256 `1a2eff3c…11265`): `adb install -r` —
`Success`, `versionName=1.0.0`, `versionCode=1`. Разрешения
`READ_CALENDAR`/`WRITE_CALENDAR` выданы через `adb pm grant` (системный
диалог при этом не проверялся).

- Приложение запущено; загружены реальные данные Google Календаря
  (**6 календарей**, события и русские подписи отображаются), видна тёмная
  тема. Снимок содержит личные события и в публичный репозиторий не входит.
- Виджет **«BSplan · Календарь»** добавлен на главный экран One UI через меню
  «Виджеты» (выбрана форма 4×6). В настройках на устройстве были выбраны
  «2 недели» и «пн–пт»; виджет показывает реальные события и текущий диапазон.
  Итоговый экран Samsung не публикуется: на нём личные события.
- На реальном лаунчере найден **D-019**: при повторном применении RemoteViews
  (`reapply`) к тому же View `addView` дописывал следующую сетку поверх старой
  и дублировал числа дней. Исправлено вызовом `removeAllViews` перед
  `addView`; добавлена регрессия `reapplyingCalendarRemoteViews…`. Release
  пересобран, установлен на S23 повторно; после обновления и refresh виджет
  отрисован без дублей (скриншот выше).
- Брендинг: приложение переименовано в **BSplan** (label в APK проверен
  `aapt2`: `application-label:'BSplan'`); новая адаптивная иконка (белый
  календарь с синей шапкой и янтарной галочкой) перерисована и проверена
  рендером Robolectric: [bsplan-icon.png](../artifacts/qa/bsplan-icon.png);
  полный логотип — [bsplan-logo.png](../artifacts/qa/bsplan-logo.png). Release
  пересобран и установлен на S23; package/versionCode сохранены.

**Осталось не проверено на S23:** нажатия на кнопки/дни виджета и дни недели,
создание/удаление события, ресайз виджета, системный permission-диалог,
ландшафт, TalkBack, большой объём событий.

## Что НЕ проверено (внешние пробелы)

| Пробел | Причина / что это значит |
|---|---|
| Android Emulator в среде агента | Android Emulator 37.4.4 (API 35, google_apis, x86_64, AVD `vidno_s23` 1080×2340) не дошёл до ADB. При WHPX (`emulator-check accel`: «WHPX installed and usable») процесс выходил после строки «Windows Hypervisor Platform accelerator is operational» с кодом `-36863` (`0xFFFF7001`, Crashpad no-dump). Попытки `-verbose`, `-accel off` и принудительный TCG (`ANDROID_I_WANT_MY_TCG=yes`) также завершались этим кодом. На физическом S23 установка и виджет проверены — см. раздел выше. |
| Создание/удаление события и полная синхронизация с Google | На S23 подтверждено чтение реального Google-провайдера и отображение событий. Запись нового события, удаление, задержка синхронизации с Google, а также фактическое поведение `HAS_ALARM`/напоминаний на устройстве не проверялись; обещание «напоминания выключены» из документации убрано. |
| Нажатия на кнопки/дни виджета, ресайз | Размещение, отображение и refresh виджета на реальном One UI проверены. Доставка PendingIntent нажатием, перелистывание, «Сегодня» и ресайз виджета не проверялись; уникальность PendingIntent исправлена через data URI, но запуском на устройстве не подтверждена. |
| Системный permission-диалог Android, `Settings.ACTION_ADD_ACCOUNT` | Проверены экраны и вызовы намерений в Compose-тестах; реальный системный UI не открывался. |
| Ландшафт, TalkBack, большой шрифт | Тёмная тема подтверждена на S23; светлая — Robolectric-скриншотами. Ландшафт, TalkBack и увеличенный шрифт не проверялись. |
| Производительность на большом числе событий | Тестовые данные — 19 событий (12 в горизонте); лимиты виджета проверены, бенчмарки не снимались. |
| Play Store / подпись ключом владельца | Не публиковалось. Release подписан локальным самоподписанным ключом `CN=Vidno`, созданным для этого артефакта. |

## Дефекты и цикл

Найдено и исправлено **19 дефектов (D-001…D-019)** в трёх проходах: первичная
разработка/приёмка и независимое ревью. P1-дефекты: проглатывание отмены
загрузки и потеря многодневных событий вне стартового дня. Оба исправлены и
покрыты тестами (`cancelledReload…`, `multiDay…`, `overnight…`). P2:
часовой пояс, read-only удаление, коллизии PendingIntent, capacity на
минимальной высоте, `HAS_ALARM` в документации, неоднозначный fallback
события, а также счётчик футера повестки при многодневных событиях.
Девятнадцатый дефект найден уже на реальном S23: при повторном
`RemoteViews.reapply` `addView` дописывал ещё одну сетку поверх старой и
дублировал числа дней. Исправлено: перед `addView` слота недели/дня и
контейнера событий вызывается `removeAllViews`; добавлена регрессия
`reapplyingCalendarRemoteViewsToSameHostDoesNotDuplicateWeeks`.
Подробности — в [DEFECT-LOG.md](DEFECT-LOG.md).

## Остаточные риски и hand-off

- **P3, принято:** `VidnoWidgetProvider` exported (нужен системе для
  `APPWIDGET_UPDATE`) и обрабатывает custom actions `PREV/NEXT/TODAY/
  SHOW_WEEKENDS/REFRESH` без отдельного permission. Любое приложение может
  сдвинуть страницы/вызвать refresh; данные календаря не раскрываются.
  Исправление — отдельный неэкспортированный receiver для действий — не
  входило в обязательный цикл; отметить как технический долг.
- **Hand-off:** `keystore/vidno-release.jks` и `keystore/keystore.properties`
  физически лежат в рабочем дереве проекта и только перечислены в
  `.gitignore`; `.git` в проекте нет. **Не архивировать и не передавать корень
  проекта целиком без исключения `keystore/`**; для распространения годится
  только `dist/vidno-calendar-1.0.0.apk` + `dist/SHA256SUMS.txt` и
  документация. Ключ не входит в APK; его содержимое не выводилось.
- **Остаточные GAP:** на реальном S23 не проверялись нажатия на все элементы
  виджета, создание/удаление события, системный permission-диалог, ресайз
  виджета, ландшафт/TalkBack. Эмулятор в среде не стартует. Повторное
  независимое ревью именно финальной версии после правок не проводилось;
  окончательная приёмка — ручной smoke по чек-листу
  [TEST-MATRIX.md](TEST-MATRIX.md). Реальные скриншоты Samsung не публикуются:
  на них личные события.

## Ограничения и вывод

**После циклов исправлений и регрессии 83/83 открытых блокирующих
дефектов нет; release candidate готов по доступным автоматическим проверкам.**
Однако это не заменяет smoke на устройстве: ключевые внешние сценарии
(реальный Google Календарь, системный permission-диалог, лаунчер/виджет,
установка APK) остались непроверенными. До публикации нужно пройти ручной
чек-лист из [TEST-MATRIX.md](TEST-MATRIX.md); при обнаружении расхождения с
реальным провайдером или лаунчером вернуть задачу в цикл «дефект → исправление
→ ретест».

## Воспроизведение проверок

```powershell
. .\scripts\env.ps1
.\gradlew.bat --no-daemon --console=plain testDebugUnitTest
.\gradlew.bat --no-daemon --console=plain assembleDebug assembleRelease
# проверить подпись (после env.ps1, чтобы был JAVA_HOME):
$bt = Get-ChildItem "$env:ANDROID_HOME\build-tools" -Directory | Sort-Object Name -Descending | Select-Object -First 1
& "$($bt.FullName)\apksigner.bat" verify --verbose --print-certs .\dist\vidno-calendar-1.0.0.apk
```

Артефакты: `dist/vidno-calendar-1.0.0.apk`, `dist/SHA256SUMS.txt`,
`artifacts/qa/*.png`, `app/build/reports/tests/testDebugUnitTest/index.html`,
`app/build/test-results/testDebugUnitTest/*.xml`, `build-test.log`,
`build-release.log`.
