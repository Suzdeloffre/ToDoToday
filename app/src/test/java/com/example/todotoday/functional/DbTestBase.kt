package com.example.todotoday.functional

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.todotoday.data.db.AppDatabase
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Task
import com.example.todotoday.data.repository.TaskRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import java.time.LocalDate

/** Real Room (in memory) + real repository, on the JVM. */
abstract class DbTestBase {
    protected lateinit var context: Context
    protected lateinit var db: AppDatabase
    protected lateinit var repo: TaskRepository

    protected val today: LocalDate = LocalDate.now()
    protected fun d(offset: Long) = today.plusDays(offset).toString()

    @Before fun openDb() {
        context = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TaskRepository(db.taskDao(), db.categoryDao(), db)
        runBlocking { db.categoryDao().insertAll(Category.defaults()) }
    }

    @After fun closeDb() { db.close() }

    protected fun task(
        title: String = "t",
        categoryId: Long = 1,
        priority: Priority = Priority.OTHER,
        deadline: String? = null,
        startDate: String? = null,
        recurrenceJson: String? = null
    ) = Task(
        title = title, categoryId = categoryId, priority = priority.name,
        basePriority = priority.name, deadline = deadline, startDate = startDate,
        recurrenceJson = recurrenceJson
    )

    /** Inserts through the repository and returns the stored row. */
    protected fun add(t: Task): Task = runBlocking { repo.getTaskById(repo.insertTask(t))!! }

    protected fun get(id: Long): Task = runBlocking { repo.getTaskById(id)!! }
}
