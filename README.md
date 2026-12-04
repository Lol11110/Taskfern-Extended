# Taskfern Extended

Taskfern Extended — форк [Taskfern](https://github.com/riyadmondol2006/Taskfern) от riyadmondol2006. Оригинал — офлайн-планировщик для Android с задачами и подзадачами, напоминаниями, календарём, покупками, привычками и виджетами.

[Скачать APK 2.1.6](https://github.com/Lol11110/Taskfern-Extended/releases/download/taskfern-extended-2.1.6/Taskfern-Extended-2.1.6-debug.apk) · [Релиз и SHA-256](https://github.com/Lol11110/Taskfern-Extended/releases/tag/taskfern-extended-2.1.6)

## Что добавили в Extended

- **Taskfern Plan.** Импорт и экспорт JSON для обмена планами с ChatGPT и другими инструментами. Перед импортом можно выбрать задачи и проверить пересечения.
- **Расписание КНИТУ.** Синхронизация с официальным сайтом, офлайн-кеш, настройка группы и подгруппы, напоминания перед парами. Личные задачи можно привязать к предметам.
- **Утренняя сводка.** Настраиваемое уведомление с задачами, занятиями, сроками и свободными промежутками.
- **Live Updates.** Таймеры задач и пар с обратным отсчётом. Для пар можно включить автозапуск. [Совместимость и проверка на OnePlus](docs/LIVE_ALERTS.md)
- **AMOLED Glass.** Чёрная тема, компактные карточки расписания, плавающая навигация и плавное размытие фона под панелями.
- **Оптимизация.** Календарь переиспользует сетку месяца, а напоминания загружаются пакетно. Тяжёлые расчёты списков вынесены с UI-потока. [Замеры на OnePlus 13](docs/PERFORMANCE_2_1_4.md)

## Скриншоты

| Сегодня | Календарь | Настройки AMOLED Glass |
| :---: | :---: | :---: |
| <img src="docs/screenshots/extended/today.png" width="240" alt="Расписание, текущая пара и личные задачи"> | <img src="docs/screenshots/extended/calendar.png" width="240" alt="Неделя в календаре с занятиями и задачами выбранного дня"> | <img src="docs/screenshots/extended/glass-settings.png" width="240" alt="Настройки качества и интенсивности стеклянных эффектов"> |

**Live Alert на OnePlus 13** показывает обратный отсчёт до конца пары.

<img src="docs/screenshots/extended/oneplus-live-alert.png" width="640" alt="Таймер пары рядом с фронтальной камерой OnePlus 13">

## Установка

APK 2.1.6 — отладочная сборка для Android 8 и новее. Она устанавливается рядом с оригинальным Taskfern и отображается как **Taskfern Extended**. Обновление поверх существующей отладочной сборки требует совпадения подписи. [Сборка из исходников и установка через ADB](docs/BUILD_AND_INSTALL.md)

[Хронология версий](CHANGELOG_EXTENDED.md) · [Формат Taskfern Plan](docs/PLAN_FORMAT.md) · [Лицензия MIT](LICENSE)
