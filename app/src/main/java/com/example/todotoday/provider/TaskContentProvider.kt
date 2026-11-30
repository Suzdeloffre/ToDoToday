package com.example.todotoday.provider

import android.content.*
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import com.example.todotoday.data.db.AppDatabase
import com.example.todotoday.data.model.Task
import com.example.todotoday.util.DateUtils
import kotlinx.coroutines.runBlocking

class TaskContentProvider : ContentProvider() {

    private lateinit var db: AppDatabase

    override fun onCreate(): Boolean {
        db = AppDatabase.getDatabase(context!!)
        return true
    }

    override fun query(
        uri: Uri, projection: Array<String>?, selection: String?,
        selectionArgs: Array<String>?, sortOrder: String?
    ): Cursor {
        val today = DateUtils.today()
        val tasks: List<Task> = runBlocking {
            db.taskDao().getActiveList(today)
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

        // Notifie les observers si les données changent
        cursor.setNotificationUri(context!!.contentResolver, uri)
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
        val id = runBlocking { db.taskDao().insert(task) }
        context!!.contentResolver.notifyChange(Uri.parse(TodoTaskContract.CONTENT_URI), null)
        return Uri.parse("${TodoTaskContract.CONTENT_URI}/$id")
    }

    override fun update(
        uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?
    ): Int {
        val id = uri.lastPathSegment?.toLongOrNull() ?: return 0
        val task = runBlocking { db.taskDao().getById(id) } ?: return 0

        val isCompleted = values?.getAsInteger(TodoTaskContract.Columns.IS_COMPLETED)
        val updated = if (isCompleted != null) {
            task.copy(
                isCompleted = isCompleted == 1,
                completedDate = if (isCompleted == 1) DateUtils.today() else null
            )
        } else {
            task
        }

        runBlocking { db.taskDao().update(updated) }
        context!!.contentResolver.notifyChange(Uri.parse(TodoTaskContract.CONTENT_URI), null)
        return 1
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = 0
    override fun getType(uri: Uri): String = "vnd.android.cursor.dir/vnd.${TodoTaskContract.AUTHORITY}.tasks"
}
