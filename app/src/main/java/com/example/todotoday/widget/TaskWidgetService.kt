package com.example.todotoday.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.compose.ui.graphics.toArgb
import com.example.todotoday.R
import com.example.todotoday.TodoApplication
import com.example.todotoday.data.model.Task
import com.example.todotoday.util.DateUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Provides the scrollable task list of the widget. */
class TaskWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        TaskWidgetFactory(applicationContext)
}

private class TaskWidgetFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    private var tasks: List<Task> = emptyList()
    private var today: String = DateUtils.today()

    override fun onCreate() {}

    // Called on a binder thread: blocking is fine here
    override fun onDataSetChanged() {
        today = DateUtils.today()
        val repository = (context.applicationContext as TodoApplication).repository
        tasks = runBlocking { repository.getActiveTasks().first() }
            .sortedWith(
                compareBy<Task> { !isOverdue(it) } // overdue first
                    .thenBy { it.getPriority().sortOrder }
                    .thenBy { it.deadline ?: "9999-12-31" }
            )
    }

    private fun isOverdue(task: Task): Boolean = task.deadline?.let { it < today } == true

    override fun onDestroy() { tasks = emptyList() }

    override fun getCount(): Int = tasks.size

    override fun getViewAt(position: Int): RemoteViews {
        val task = tasks.getOrNull(position)
            ?: return RemoteViews(context.packageName, R.layout.widget_task_item)
        val views = RemoteViews(context.packageName, R.layout.widget_task_item)
        views.setTextViewText(R.id.widget_item_title, task.title)
        views.setInt(R.id.widget_item_bar, "setColorFilter", task.getPriority().color.toArgb())

        val overdue = isOverdue(task)
        val deadline = task.deadline
        val due = when {
            deadline == null -> task.getPriority().displayName
            overdue -> "en retard · ${DateUtils.format(deadline)}"
            deadline == today -> "aujourd'hui"
            else -> DateUtils.format(deadline)
        }
        views.setTextViewText(R.id.widget_item_due, due)
        views.setTextColor(R.id.widget_item_due, if (overdue) 0xFFE5484D.toInt() else 0xFF8E7A87.toInt())

        views.setOnClickFillInIntent(R.id.widget_item_check, Intent().apply {
            putExtra(TaskOverviewWidget.EXTRA_TASK_ID, task.id)
        })
        return views
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = tasks.getOrNull(position)?.id ?: position.toLong()
    override fun hasStableIds(): Boolean = true
}
