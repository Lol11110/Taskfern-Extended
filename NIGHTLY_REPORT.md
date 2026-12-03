# Taskfern Extended 2.1.2 · Backdrop Blur

## Реализация

- Панели Today, календаря, задач, покупок, привычек, настроек и вложенных экранов используют скроллируемый список как источник Backdrop. Заголовки и действия рисуются поверх эффектов в исходном разрешении.
- Аппаратный RenderEffect размывает реальный фон. Маска плавно уменьшает вклад размытого слоя в направлении списка. Верхний эффект уходит за границу заголовка на 24 dp, поэтому прокрутка проходит через область заголовка и статус-бара. В доке маска направлена в обратную сторону. Форма, подписи и анимация выбранной вкладки сохранены.
- Штатный fallback использует графитовые поверхности на Android до API 31, при выключенном аппаратном ускорении и в профиле Performance. Профиль Quality сохраняет преломление дока на API 33 и новее. Цвет AMOLED-фона остаётся `#000000`.
- Формат данных, идентификаторы приложения, механизм подписи и логика уведомлений сохранены.

## Исследование

- CherryPick Icons, `2adb268`, GPL-3.0. В `CouiScrollGlass.kt` отдельные RenderNode содержат список и его размытые копии. Маски ослабляют blur и тонирование у края. В `UiLiquidGlass.kt` RenderEffect сочетается с RuntimeShader и маской формы. Использованы архитектурные принципы разделения слоёв. Исходный код и ресурсы CherryPick в Taskfern отсутствуют. [CouiScrollGlass](https://github.com/immorgue/CherryPick-Icons/blob/2adb268/app/src/main/java/com/cosmod/launcherglass/ui/CouiScrollGlass.kt) · [UiLiquidGlass](https://github.com/immorgue/CherryPick-Icons/blob/2adb268/app/src/main/java/com/cosmod/launcherglass/ui/UiLiquidGlass.kt)
- Kyant AndroidLiquidGlass, `e09a0cb`, и подключённый Android AAR Backdrop 1.0.6, Apache-2.0. Изучены `LayerBackdrop.kt`, `DrawBackdropModifier.kt`, `Blur.kt` и пример `LiquidBottomTabs.kt`. Продолжаем использовать проверенный в проекте 1.0.6, его захват через GraphicsLayer и кешируемую цепочку эффектов. [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass/tree/e09a0cb) · [Backdrop 1.0.6](https://central.sonatype.com/artifact/io.github.kyant0/backdrop/1.0.6)
- Haze 2.1.0, Apache-2.0. Изучены `BlurRenderEffect.kt`, Android-реализация и примеры масок. Haze различает переменный радиус свёртки и плавное смешивание размытого слоя с исходным. Для Taskfern выбрано смешивание, позволяющее использовать текущий Backdrop и одну аппаратную свёртку на край экрана. На малой интенсивности перехода остаётся часть исходных деталей. [Примеры Haze](https://chrisbanes.github.io/haze/dev/blur/usage/) · [Производительность Haze](https://chrisbanes.github.io/haze/latest/performance/)
- RenderEffect, AGSL и Compose WindowInsets. Цепочка нативных эффектов ограничена размером панели с запасом для свёртки и обновляется при изменении размеров или параметров. Маска и тонирование входят в граф эффектов. Покадровый захват Bitmap отсутствует. Status Bar и навигационные insets остаются под управлением Scaffold и Material 3. [RenderEffect](https://developer.android.com/reference/android/graphics/RenderEffect) · [AGSL](https://developer.android.com/develop/ui/views/graphics/agsl/using-agsl) · [WindowInsets](https://developer.android.com/develop/ui/compose/system/insets)

## Проверка и APK

- Gradle 9.8.2, Android SDK 37.0. Задачи `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug` и `:app:assembleDebugAndroidTest` завершились успешно. Модульные тесты — 282. Lint — 0 ошибок, 28 предупреждений и 2 подсказки.
- Android 17 x86_64. 57 инструментальных тестов пройдены, один опциональный тест сетевого источника КНИТУ пропущен. Тест рендеринга сравнил пиксели до и после прокрутки, проверил видимость и снижение контраста полос за заголовком, резкость переднего плана и восстановление контраста ниже перехода.
- В настройках проверены живое размытие под заголовком и статус-баром, резкость стрелки «Назад» и плавный переход в список. Скриншот эмулятора — `app/build/outputs/blur-verification/settings-scroll.png`.
- APK — `app/build/outputs/apk/debug/app-debug.apk`. Пакет `com.riyadmondol2006.taskfern.debug`, версия `2.1.2-dev-debug`, код 5. Сертификат подписи совпадает с локальным APK 2.1.1. Установка обновления через `adb install -r` проверена на эмуляторе.
- SHA-256 APK — `1871c20bd6c06f44db9094df80c9015d25f8127748fc23f4ec2d00982fc7b5d3`.

## Производительность

Замер `dumpsys gfxinfo` после восьми одинаковых жестов прокрутки настроек. Эмулятор Android 17 с дисплеем 840 × 1680, 60 Гц и программным GPU SwiftShader. Профиль AMOLED Glass — Balanced.

| Сборка | Кадры | Janky | P50 | P95 |
| --- | ---: | ---: | ---: | ---: |
| 2.1.1, прежняя панель настроек | 254 | 29,53% | 32 мс | 57 мс |
| 2.1.2, размываемая панель настроек | 218 | 43,58% | 46 мс | 81 мс |

Размытие увеличило стоимость прокрутки на программном GPU. Исходные замеры сохранены в `app/build/outputs/blur-verification/`. OnePlus исчез из ADB до проверки этой сборки. Измерений на физическом GPU и при 120 Гц пока нет.
