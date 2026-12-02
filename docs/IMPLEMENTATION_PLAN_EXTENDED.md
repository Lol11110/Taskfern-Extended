# Taskfern Extended

Базовая ревизия 5843097. Единственный модуль `:app`, minSdk 26, compileSdk и targetSdk 37, Gradle 9.8.2, AGP 9.4.1. В репозитории нет AGENTS.md. CI использует JDK 21. Debug уже имеет суффикс .debug.

Room v2 хранит задачи, списки, напоминания и подзадачи. TaskRepository сообщает DataEvents об изменениях после транзакции. AppContainer перепланирует будильники и обновляет Glance. Экран Backup использует SAF, собственную версионируемую модель и поддерживает ICS. DailyAgendaWorker уже планируется через WorkManager. Настройки времени хранятся в DataStore. FocusController использует один будильник.

1. Ввести отдельный контракт обмена, строгий декодер и ограниченное чтение. Ввести внешний ключ задачи с уникальным индексом, хранить интервал отдельно от дедлайна. На экране импорта сравнивать снимки, повторно проверять выбранные обновления внутри транзакции, сохранять статус и локальные поля. Экспортировать только выбранный диапазон. Проверить повторный импорт, гонки, возврат из резервной копии и миграции.
2. Объединить задачи и события дня в хронологическую модель для Today и DailyAgendaWorker. В DataStore хранить разделы, приватность и дату доставки. При смене часового пояса пересчитывать ближайший запуск с учётом DST.
3. Для КНИТУ разрешать группу через официальный каталог, разбирать датированные недели до конца семестра, проверять группу и полноту каждой страницы. Применять изменения в Room только после проверки всего снимка. Планировать уникальную периодическую работу и будильники только для будущих занятий. Протестировать повреждённую неделю и отсутствие сети с заполненным кешем.
4. Связать задачи с каталогом предметов, добавить фильтры и экран предмета. Собирать этапы подготовки только по запросу пользователя через публичный JSON.
5. Расширить модель активного таймера. Использовать системный chronometer и уведомление с действиями. Проверить возможность продвижения через публичные API и визуально на OnePlus 13.
6. Прогнать unit, lint, сборку, миграции и подключённые тесты, проверить темы и локали, собрать debug APK. Для каждой стадии отдельно фиксировать фактические результаты.

## Проверено на 2 декабря 2026 года

Базовая ревизия прошла 268 JVM-тестов, lint и assembleDebug. На OnePlus CPH2653, API 37 прошли 54 инструментальных теста сборки с Taskfern Plan и утренней сводкой. Реальный источник КНИТУ обработан за 21 неделю, получено 276 занятий. При испытании на телефоне соединение с www.kstu.ru закрывалось на этапе TLS handshake. Повтор с TLS 1.2 при EOF и стандартной проверкой сертификата и имени хоста позволил загрузить семестр из приложения. Проверен отдельный Android-тест officialSemester.

Дальнейшая приёмка включает Live Updates и диагностику, визуальную проверку OxygenOS, виджеты университетских занятий и проверку восстановления уведомлений. Для отделения пользовательских данных на телефоне используется debug-пакет.

## Сборка с отложенным этапом 5

Live Updates отложены по запросу пользователя. Прототип находится в ветке feature/taskfern-live-alerts (1354e05). Текущий APK содержит импорт и экспорт JSON, утреннюю сводку, расписание КНИТУ, каталог и типы учебных задач. Занятия входят в Today, календарь, виджет Agenda и JSON. Уведомления о занятиях используют отдельный будильник, а утренняя сводка применяет настроенный часовой пояс устройства к локальному кешу.

Для первичной загрузки сохраните настройки университета. Включение периодической синхронизации отправляет в официальный источник запросы выбранной группы с интервалом 24 часа по умолчанию. Сетевой повтор на телефоне после успешного прогона выявил прерывание TLS на этом подключении, включая прямой запрос curl с телефона. Проверки с сохранёнными HTML-снимками и проверка сохранения кеша не зависят от доступности сайта.

## Итоговые проверки APK

- Gradle testDebugUnitTest, lintDebug, assembleDebug, assembleDebugAndroidTest и verifyOfflineManifestDebug завершились успешно. JVM — 274 теста. Lint — 0 ошибок, 27 предупреждений и 1 подсказка.
- Инструментальный набор на OnePlus CPH2653 (API 37) — 55 пройденных проверок и 1 опциональная сетевая проверка, отключённая в обычном прогоне. При отдельном повторе HTTPS-соединение с сайтом КНИТУ прервалось на этапе TLS. Ранее этот тест прошёл на том же телефоне.
- Подпись debug APK проверена apksigner. APK установлен рядом с пользовательским релизным пакетом.
- Физическая перезагрузка, смена системного часового пояса и отдельная визуальная проверка режима AMOLED в итоговом прогоне не выполнялись.

## Изменённые файлы

- `CHANGELOG_EXTENDED.md`
- `PRIVACY.md`
- `app/build.gradle.kts`
- `app/lint.xml`
- `app/schemas/com.riyadmondol2006.taskfern.data.db.TaskfernDatabase/3.json`
- `app/schemas/com.riyadmondol2006.taskfern.data.db.TaskfernDatabase/4.json`
- `app/src/androidTest/java/com/riyadmondol2006/taskfern/plan/PlanRepositoryTest.kt`
- `app/src/androidTest/java/com/riyadmondol2006/taskfern/university/UniversityScheduleTest.kt`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/riyadmondol2006/taskfern/AppContainer.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/TaskfernApp.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/backup/BackupMapper.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/backup/BackupModel.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/backup/BackupValidator.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/backup/MergePlanner.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/data/db/Entities.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/data/db/TaskDao.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/data/db/TaskfernDatabase.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/data/prefs/SettingsRepository.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/data/repo/TaskRepository.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/plan/PlanActivity.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/plan/PlanCodec.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/plan/PlanRepository.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/reminders/DailyWork.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/reminders/DayBriefing.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/reminders/Notifications.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/reminders/Receivers.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/reminders/ReminderScheduler.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/ui/calendar/CalendarScreen.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/ui/editor/TaskEditorScreen.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/ui/editor/TaskEditorViewModel.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/ui/quickadd/QuickAdd.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/ui/settings/BackupScreen.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/ui/settings/SettingsScreen.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/ui/today/TodayScreen.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/ui/today/TodayViewModel.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/university/KnrtuScheduleProvider.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/university/SubjectFields.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/university/UniversityDao.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/university/UniversitySchedule.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/university/UniversitySettings.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/widget/AgendaWidget.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/widget/WidgetData.kt`
- `app/src/main/java/com/riyadmondol2006/taskfern/widget/WidgetModels.kt`
- `app/src/main/res/values-ru/strings_academic.xml`
- `app/src/main/res/values-ru/strings_brief.xml`
- `app/src/main/res/values-ru/strings_plan.xml`
- `app/src/main/res/values-ru/strings_university.xml`
- `app/src/main/res/values/strings_academic.xml`
- `app/src/main/res/values/strings_brief.xml`
- `app/src/main/res/values/strings_plan.xml`
- `app/src/main/res/values/strings_university.xml`
- `app/src/main/res/xml/locales_config.xml`
- `app/src/test/java/com/riyadmondol2006/taskfern/plan/PlanCodecTest.kt`
- `app/src/test/java/com/riyadmondol2006/taskfern/reminders/DayBriefingTest.kt`
- `app/src/test/java/com/riyadmondol2006/taskfern/university/KnrtuHtmlTest.kt`
- `app/src/test/resources/knrtu/861-912-2026-09-01.html`
- `app/src/test/resources/knrtu/861-912-2026-12-02.html`
- `docs/BUILD_AND_INSTALL.md`
- `docs/CHATGPT_WORKFLOW.md`
- `docs/IMPLEMENTATION_PLAN_EXTENDED.md`
- `docs/KNOWN_LIMITATIONS.md`
- `docs/LIVE_ALERTS.md`
- `docs/PLAN_FORMAT.md`
- `docs/UNIVERSITY_PROVIDER.md`
- `docs/taskfern-plan.schema.json`
- `examples/university-plan.json`
- `examples/weekly-plan.json`

## Проверка Taskfern Extended v2

- APK 2.0.0-dev-debug, код версии 2. Gradle завершил testDebugUnitTest, lintDebug, assembleDebug, assembleDebugAndroidTest и verifyOfflineManifestDebug. 280 JVM-тестов прошли. Lint сообщил 0 ошибок, 27 предупреждений и 2 подсказки.
- На OnePlus 13 CPH2653 с Android 17 APK установлен через adb install -r поверх v1 с тем же сертификатом. До и после обновления база имела схему 4, 276 кешированных занятий, три задачи по физике и 34 подзадачи. Для v2 миграция Room не потребовалась.
- На телефоне прошли 56 инструментальных тестов. Опциональная сетевая проверка КНИТУ не входила в прогон. Проверены публикация таймера с системным обратным отсчётом и обычный режим уведомления.
- На устройстве проверены светлая, тёмная и AMOLED-темы, английские и русские подписи расписания, переключение дня и возврат на текущую дату. Исходные тема и локаль восстановлены после проверки.
- На OxygenOS 17 тестовое уведомление появилось в шторке без FLAG_PROMOTED_ONGOING. Индикатор возле камеры для Taskfern визуально не наблюдался.
