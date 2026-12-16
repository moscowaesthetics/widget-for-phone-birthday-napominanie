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
private const val BALLOON = "\uD83C\uDF88"

private data class WidgetData(val line1: String, val line2: String)

private fun lineFor(event: Event?, today: LocalDate): String {
    if (event == null) return ""
    val date = LocalDate.ofEpochDay(event.dateEpochDay)
    val dateText = date.format(WIDGET_DATE_FMT)
    val prefix = if (date == today) "$BALLOON " else ""
    return "$prefix$dateText ${event.name}"
}

private suspend fun nearestWidgetData(context: Context): WidgetData {
    val today = LocalDate.now()
    val events = EventRepository(AppDb.get(context).eventDao()).nearestTwo(today)
    if (events.isEmpty()) {
        return WidgetData("Нет событий", "")
    }
    return WidgetData(
        line1 = lineFor(events.getOrNull(0), today),
        line2 = lineFor(events.getOrNull(1), today)
    )
}

private fun applyWidgetData(views: RemoteViews, data: WidgetData) {
    views.setTextViewText(R.id.widgetLine1, data.line1)
    views.setTextViewText(R.id.widgetLine2, data.line2)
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

        updateWidgetNow(applicationContext)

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
