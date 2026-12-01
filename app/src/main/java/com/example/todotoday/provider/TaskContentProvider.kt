package com.example.todotoday.provider

import android.content.*
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import com.example.todotoday.TodoApplication
import com.example.todotoday.data.db.AppDatabase
import com.example.todotoday.data.repository.TaskRepository
import com.example.todotoday.data.model.Task
import com.example.todotoday.util.DateUtils
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

class TaskContentProvider : ContentProvider() {

    private lateinit var db: AppDatabase

    /** Same repository as the app: ticking from Retrofutur follows the recurrence rules. */
    private val repository: TaskRepository
        get() = (context!!.applicationContext as TodoApplication).repository

    override fun onCreate(): Boolean {
        db = AppDatabase.getDatabase(context!!)
        return true
    }

    override fun query(
        uri: Uri, projection: Array<String>?, selection: String?,
        selectionArgs: Array<String>?, sortOrder: String?
    ): Cursor {
        // ?scope=deadlines → overdue / upcoming deadlines; no parameter → today's list (default)
        val deadlinesScope = TaskQueries.isDeadlinesScope(uri.getQueryParameter(TodoTaskContract.PARAM_SCOPE))
        val tasks: List<Task> = runBlocking {
            if (deadlinesScope) {
                TaskQueries.upcomingDeadlines(
                    db.taskDao().getTasksWithDeadline(),
                    LocalDate.now(),
                    TodoTaskContract.DEADLINES_DAYS_AHEAD
                )
            } else {
                db.taskDao().getActiveList(DateUtils.today())
            }
        }

        val columns = arrayOf(
            TodoTaskContract.Columns.ID,
            TodoTaskContract.Columns.TITLE,
            TodoTaskContract.Columns.IS_COMPLETED,
            TodoTaskContract.Columns.PRIORITY,
            TodoTaskContract.Columns.DEADLINE,
            TodoTaskContract.Columns.CATEGORY_ID,
            TodoTaskContract.Columns.SORT_INDEX,
            TodoTaskContract.Columns.CREATED_AT,
        )
        val cursor = MatrixCursor(columns)

        tasks.forEach { task ->
            cursor.addRow(arrayOf(
                task.id,
                task.title,
                if (task.isCompleted) 1 else 0,
                task.priority,
                task.deadline ?: "",
                task.categoryId,
                task.sortIndex,
                task.createdAt,
            ))
        }

        // Notifie les observers si les données changent (TodoApplication notifies CONTENT_URI on every
        // change of the tasks table; observers registered with notifyForDescendants also get it)
        cursor.setNotificationUri(context!!.contentResolver, Uri.parse(TodoTaskContract.CONTENT_URI))
        return cursor
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        val title = values?.getAsString(TodoTaskContract.Columns.TITLE)
            ?.takeIf { it.isNotBlank() } ?: return null

        val task = Task(
            title = title,
            categoryId = values.getAsLong(TodoTaskContract.Columns.CATEGORY_ID) ?: 1L,
            priority = values.getAsString(TodoTaskContract.Columns.PRIORITY) ?: "OTHER",
            createdAt = System.currentTimeMillis(),
        )
        val id = runBlocking { repository.insertTask(task) }
        context!!.contentResolver.notifyChange(Uri.parse(TodoTaskContract.CONTENT_URI), null)
        return Uri.parse("${TodoTaskContract.CONTENT_URI}/$id")
    }

    override fun update(
        uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?
    ): Int {
        val id = uri.lastPathSegment?.toLongOrNull() ?: return 0
        val isCompleted = values?.getAsInteger(TodoTaskContract.Columns.IS_COMPLETED) ?: return 0
        val found = runBlocking { repository.setTaskCompleted(id, isCompleted == 1) }
        if (!found) return 0
        context!!.contentResolver.notifyChange(Uri.parse(TodoTaskContract.CONTENT_URI), null)
        return 1
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = 0
    override fun getType(uri: Uri): String = "vnd.android.cursor.dir/vnd.${TodoTaskContract.AUTHORITY}.tasks"
}
