package com.example.todotoday.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.todotoday.MainActivity
import com.example.todotoday.R
import com.example.todotoday.TodoApplication
import com.example.todotoday.data.model.Priority
import com.example.todotoday.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.firstOrNull

class TaskOverviewWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        refreshAsync(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        refreshAsync(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGET) {
            refreshAsync(context)
        }
    }

    private fun refreshAsync(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            updateAll(context)
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.example.todotoday.widget.ACTION_REFRESH_WIDGET"

        fun requestRefresh(context: Context) {
            context.sendBroadcast(Intent(context, TaskOverviewWidget::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            })
        }

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, TaskOverviewWidget::class.java)
            val widgetIds = manager.getAppWidgetIds(component)
            if (widgetIds.isEmpty()) return

            val repository = (context.applicationContext as TodoApplication).repository
            val activeTasks = runBlocking(Dispatchers.IO) {
                repository.getActiveTasks().firstOrNull().orEmpty()
            }
            val today = DateUtils.today()
            val widgetTasks = activeTasks
                .filter { task ->
                    val deadline = task.deadline ?: return@filter false
                    deadline <= today
                }
                .map { task ->
                    TaskItemData(
                        title = task.title,
                        priority = task.getPriority(),
                        deadline = task.deadline.orEmpty(),
                        isOverdue = (task.deadline ?: today) < today
                    )
                }
                .sortedWith(
                    compareBy<TaskItemData> { it.isOverdue }
                        .thenBy { it.priority.sortOrder }
                        .thenBy { it.deadline }
                )

            val summaryText = if (widgetTasks.isEmpty()) {
                "Aucune tâche urgente aujourd'hui"
            } else {
                widgetTasks.take(4).joinToString(separator = "\n") { item ->
                    val prefix = if (item.isOverdue) "⚠️" else "•"
                    "$prefix ${item.title} (${item.priority.displayName})"
                }
            }

            widgetIds.forEach { widgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_task_overview)
                views.setTextViewText(R.id.widget_title, "ToDoToday")
                views.setTextViewText(
                    R.id.widget_summary,
                    summaryText
                )
                views.setTextViewText(
                    R.id.widget_count,
                    "${widgetTasks.size} tâche(s) à suivre"
                )

                val openIntent = Intent(context, MainActivity::class.java)
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

                manager.updateAppWidget(widgetId, views)
            }
        }

        private data class TaskItemData(
            val title: String,
            val priority: Priority,
            val deadline: String,
            val isOverdue: Boolean
        )
    }
}
