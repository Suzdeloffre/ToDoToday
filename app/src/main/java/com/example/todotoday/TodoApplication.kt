package com.example.todotoday

import android.app.Application
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.room.InvalidationTracker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.todotoday.data.db.AppDatabase
import com.example.todotoday.data.repository.TaskRepository
import com.example.todotoday.provider.TodoTaskContract
import com.example.todotoday.worker.TaskNotificationWorker
import com.example.todotoday.data.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

class TodoApplication : Application() {

    val database: AppDatabase by lazy {
        AppDatabase.getDatabase(this)
    }

    val repository: TaskRepository by lazy {
        TaskRepository(database.taskDao(), database.categoryDao(), database)
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        scheduleNotifications()
        notifyProviderOnTaskChanges()
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val notifyTasksChanged = Runnable {
        contentResolver.notifyChange(Uri.parse(TodoTaskContract.CONTENT_URI), null)
    }

    /**
     * Any change of the tasks table (made in the app through Room, by the widget or through the
     * provider) notifies the provider URI, so Retrofutur refreshes live. Debounced: a burst of
     * writes (completing a recurring task, reordering…) sends a single notification.
     */
    private fun notifyProviderOnTaskChanges() {
        database.invalidationTracker.addObserver(object : InvalidationTracker.Observer("tasks") {
            override fun onInvalidated(tables: Set<String>) {
                mainHandler.removeCallbacks(notifyTasksChanged)
                mainHandler.postDelayed(notifyTasksChanged, 300)
            }
        })
    }
    
    /**
     * (Re)schedules the daily reminder at the hour chosen in the settings. UPDATE replaces the
     * previous schedule, so a changed hour applies; called at startup and when coming back home.
     */
    fun scheduleNotifications() {
        appScope.launch {
            val hour = AppSettings.morningHour(this@TodoApplication)
            val now = LocalDateTime.now()
            var next = now.toLocalDate().atTime(hour, 0)
            if (!next.isAfter(now)) next = next.plusDays(1)
            val delayMs = Duration.between(now, next).toMillis()

            val workRequest = PeriodicWorkRequestBuilder<TaskNotificationWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()

            WorkManager.getInstance(this@TodoApplication).enqueueUniquePeriodicWork(
                "TaskNotificationWork",
                ExistingPeriodicWorkPolicy.UPDATE,
                workRequest
            )
        }
    }
}
