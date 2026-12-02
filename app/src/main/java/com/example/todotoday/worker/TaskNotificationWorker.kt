package com.example.todotoday.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.todotoday.MainActivity
import com.example.todotoday.TodoApplication
import com.example.todotoday.data.settings.AppSettings
import com.example.todotoday.util.DateUtils
import com.example.todotoday.widget.TaskOverviewWidget
import kotlinx.coroutines.flow.firstOrNull

class TaskNotificationWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val repository = (applicationContext as TodoApplication).repository

        // Daily escalation first, so the widget and the list are up to date
        repository.runAutoEscalation(AppSettings.thresholdDays(applicationContext))
        TaskOverviewWidget.requestRefresh(applicationContext)
        
        // Obtenir toutes les tâches actives
        val activeTasks = repository.getActiveTasks().firstOrNull() ?: return Result.success()
        
        val today = DateUtils.today()
        val dueTasks = activeTasks.filter { it.deadline != null && it.deadline <= today }
        
        if (dueTasks.isNotEmpty()) {
            showNotification(dueTasks.size)
        }
        
        return Result.success()
    }

    private fun showNotification(taskCount: Int) {
        val channelId = "todotoday_notifications"
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Rappels de tâches"
            val descriptionText = "Notifications pour les tâches arrivant à échéance"
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(channelId, name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent: PendingIntent = PendingIntent.getActivity(
            applicationContext, 0, intent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val title = "Tâches à faire"
        val text = if (taskCount == 1) {
            "Vous avez 1 tâche arrivant à échéance aujourd'hui."
        } else {
            "Vous avez $taskCount tâches arrivant à échéance."
        }

        val builder = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        with(NotificationManagerCompat.from(applicationContext)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(
                        applicationContext,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    return
                }
            }
            notify(1, builder.build())
        }
    }
}
