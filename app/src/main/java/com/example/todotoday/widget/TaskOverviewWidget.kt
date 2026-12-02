package com.example.todotoday.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.example.todotoday.MainActivity
import com.example.todotoday.R
import com.example.todotoday.TodoApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TaskOverviewWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        updateAll(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        updateAll(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH_WIDGET -> updateAll(context)
            ACTION_ITEM_CLICK -> handleItemClick(context, intent)
        }
    }

    private fun handleItemClick(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (id < 0) return
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                (appContext as TodoApplication).repository.setTaskCompleted(id, true)
                updateAll(appContext)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.example.todotoday.widget.ACTION_REFRESH_WIDGET"
        const val ACTION_ITEM_CLICK = "com.example.todotoday.widget.ACTION_ITEM_CLICK"
        const val EXTRA_TASK_ID = "extra_task_id"

        fun requestRefresh(context: Context) {
            context.sendBroadcast(Intent(context, TaskOverviewWidget::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            })
        }

        /** Rebuilds the widget frames and tells the list to reload its data. */
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, TaskOverviewWidget::class.java)
            val widgetIds = manager.getAppWidgetIds(component)
            if (widgetIds.isEmpty()) return

            val repository = (context.applicationContext as TodoApplication).repository
            val count = try {
                kotlinx.coroutines.runBlocking(Dispatchers.IO) { repository.getActiveTasks().first().size }
            } catch (_: Exception) {
                0
            }

            val openApp = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            // Template must be mutable so the fill-in intent can add the task id
            val template = PendingIntent.getBroadcast(
                context, 1,
                Intent(context, TaskOverviewWidget::class.java).apply { action = ACTION_ITEM_CLICK },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )

            widgetIds.forEach { widgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_task_overview)
                val serviceIntent = Intent(context, TaskWidgetService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                }
                views.setRemoteAdapter(R.id.widget_list, serviceIntent)
                views.setEmptyView(R.id.widget_list, R.id.widget_empty)
                views.setPendingIntentTemplate(R.id.widget_list, template)
                views.setTextViewText(R.id.widget_count, if (count > 1) "$count tâches" else "$count tâche")
                views.setOnClickPendingIntent(R.id.widget_header, openApp)
                views.setOnClickPendingIntent(R.id.widget_empty, openApp)
                manager.updateAppWidget(widgetId, views)
            }
            manager.notifyAppWidgetViewDataChanged(widgetIds, R.id.widget_list)
        }
    }
}
