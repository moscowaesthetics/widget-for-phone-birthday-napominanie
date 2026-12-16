# Next Event Widget (Android)

Минимальный прототип Android-виджета, который показывает **одно ближайшее предстоящее событие** (дата + название) в одну строку.

## Возможности

- Виджет: только ближайшее событие, компактно (1 строка).
- Хранение неограниченного количества событий (дни рождения, праздники и т. п.) в Room.
- Простой экран добавления: название + дата.
- Обновление виджета при добавлении события и раз в сутки.
- Уведомление через WorkManager (раз в день): если ближайшее событие сегодня или завтра.

## Стек

- Kotlin
- Jetpack Compose (минимальный UI)
- Room
- AppWidgetProvider
- WorkManager

## Структура

- `app/src/main/java/com/example/nextevent/Data.kt` — Entity/DAO/Database/Repository
- `app/src/main/java/com/example/nextevent/MainViewModel.kt` — ViewModel
- `app/src/main/java/com/example/nextevent/MainActivity.kt` — Compose-экран добавления
- `app/src/main/java/com/example/nextevent/WidgetAndWorker.kt` — виджет + Worker + планирование

## Как собрать

1. Откройте папку `NextEventWidget` в **Android Studio** (File → Open).
2. Дождитесь Gradle Sync (Android Studio при необходимости предложит установить/скачать нужный Gradle).
3. Запустите приложение на устройстве/эмуляторе с Android 8.0+ (API 26+), разрешите уведомления (Android 13+).
4. Добавьте событие в приложении, затем добавьте виджет на рабочий стол: **Виджеты → Next Event**.

## Формат даты

Введите дату в формате `ГГГГ-ММ-ДД`, например: `2026-12-31`.
