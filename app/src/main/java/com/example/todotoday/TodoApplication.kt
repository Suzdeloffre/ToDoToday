package com.example.todotoday

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.todotoday.data.db.AppDatabase
import com.example.todotoday.data.repository.TaskRepository
import com.example.todotoday.worker.TaskNotificationWorker
import java.util.concurrent.TimeUnit

class TodoApplication : Application() {

    val database: AppDatabase by lazy {
        AppDatabase.getDatabase(this)
    }

    val repository: TaskRepository by lazy {
        TaskRepository(database.taskDao(), database.categoryDao(), database)
    }

    override fun onCreate() {
        super.onCreate()
        scheduleNotifications()
    }
    
    private fun scheduleNotifications() {
        val workRequest = PeriodicWorkRequestBuilder<TaskNotificationWorker>(24, TimeUnit.HOURS)
            .build()
            
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "TaskNotificationWork",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }
}
