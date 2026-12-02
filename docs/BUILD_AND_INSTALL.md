# Сборка и установка

Используйте JDK 21 (как в CI), Android SDK Platform 37 и Gradle Wrapper из репозитория. Укажите Android SDK в ANDROID_HOME или в локальном local.properties.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:connectedDebugAndroidTest
```

Debug-пакет com.riyadmondol2006.taskfern.debug устанавливается рядом с релизным com.riyadmondol2006.taskfern. Android допускает обновление установленного пакета только при совместимой подписи. При ошибке INSTALL_FAILED_UPDATE_INCOMPATIBLE сохраните установленное приложение и его данные. Для локальных сборок используйте отдельный debug-пакет.

После установки откройте «Настройки → Расписание университета → Сохранить и обновить» для первичной загрузки. Включите автоматическую синхронизацию, чтобы получать обновления с интервалом 24 часа. Затем разрешите уведомления приложения и настройте утреннюю сводку. Для JSON используйте [инструкцию импорта](CHATGPT_WORKFLOW.md).
