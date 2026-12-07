# VOLT — Adaptive Battery Widget (Android)

Нативное Android-приложение и виджет заряда аккумулятора (**A — PURE**).

## Технологический стек
- **Kotlin** + **Jetpack Compose** (Companion App)
- **Jetpack Glance** (`androidx.glance:glance-appwidget`) — виджеты `1×1`, `2×2`, `3×1`
- **Android BatteryManager / `ACTION_BATTERY_CHANGED`** — достоверные системные показания уровня заряда и статуса
- **WorkManager** — периодическое фоновое обновление с минимальным интервалом 15 минут (`PeriodicWorkRequest`, без Foreground Service и постоянных уведомлений)
- **DataStore Preferences** — хранение настроек оформления и последнего успешного снимка

## Облачная сборка (GitHub Actions)
Workflow: `.github/workflows/build-apk.yml`
- Запуск `gradle testDebugUnitTest`
- Сборка `gradle assembleDebug`
- Загрузка артефакта `volt-debug-apk` (`app/build/outputs/apk/debug/app-debug.apk`)
