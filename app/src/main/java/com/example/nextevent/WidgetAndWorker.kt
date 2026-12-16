package com.example.nextevent

import android.app.NotificationChannel
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

private val WIDGET_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM")
private val NOTIFY_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private const val WORK_NAME = "daily_event_check"
private const val CHANNEL_ID = "events"

private data class WidgetRow(val date: String, val name: String)
private data class WidgetData(val first: WidgetRow, val second: WidgetRow)

private suspend fun nearestWidgetData(context: Context): WidgetData {
    val events = EventRepository(AppDb.get(context).eventDao()).nearestTwo(LocalDate.now())
    if (events.isEmpty()) {
        return WidgetData(WidgetRow("--", "Нет событий"), WidgetRow("", ""))
    }

    val rows = events.map { event ->
        WidgetRow(
            date = LocalDate.ofEpochDay(event.dateEpochDay).format(WIDGET_DATE_FMT),
            name = event.name
        )
    }.toMutableList()

    while (rows.size < 2) rows += WidgetRow("", "")
    return WidgetData(rows[0], rows[1])
}

private fun applyWidgetData(views: RemoteViews, data: WidgetData) {
    views.setTextViewText(R.id.widgetDate1, data.first.date)
    views.setTextViewText(R.id.widgetName1, data.first.name)
    views.setTextViewText(R.id.widgetDate2, data.second.date)
    views.setTextViewText(R.id.widgetName2, data.second.name)
}

suspend fun updateWidgetNow(context: Context) {
    val data = nearestWidgetData(context)
    val mgr = AppWidgetManager.getInstance(context)
    val ids = mgr.getAppWidgetIds(ComponentName(context, NextEventWidget::class.java))
    val views = RemoteViews(context.packageName, R.layout.next_event_widget)
    applyWidgetData(views, data)
    ids.forEach { mgr.updateAppWidget(it, views) }
}

fun scheduleDaily(context: Context) {
    val request = PeriodicWorkRequestBuilder<DailyWorker>(1, TimeUnit.DAYS).build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        WORK_NAME,
        ExistingPeriodicWorkPolicy.KEEP,
        request
    )
}

class NextEventWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val data = nearestWidgetData(context)
                val views = RemoteViews(context.packageName, R.layout.next_event_widget)
                applyWidgetData(views, data)
                appWidgetIds.forEach { appWidgetManager.updateAppWidget(it, views) }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        scheduleDaily(context)
    }
}

class DailyWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = EventRepository(AppDb.get(applicationContext).eventDao())
        val today = LocalDate.now()
        val event = repo.nearest(today)

        // Обновляем виджет раз в сутки
        updateWidgetNow(applicationContext)

        // Уведомление, если ближайшее событие сегодня или завтра
        if (event != null) {
            val date = LocalDate.ofEpochDay(event.dateEpochDay)
            if (date == today || date == today.plusDays(1)) {
                showNotification(
                    context = applicationContext,
                    title = "Скоро событие",
                    text = "${date.format(NOTIFY_DATE_FMT)} — ${event.name}"
                )
            }
        }
        return Result.success()
    }

    private fun showNotification(context: Context, title: String, text: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "События", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        nm.notify(1001, notification)
    }
}
