package app.fittok.mobile

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    fun schedule(context: Context) {
        val manager = WorkManager.getInstance(context)
        listOf("run" to 1L, "chat" to 2L, "calories" to 3L).forEach { (type, hours) ->
            val request = PeriodicWorkRequestBuilder<EncouragementWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(hours, TimeUnit.HOURS)
                .setInputData(androidx.work.workDataOf("type" to type))
                .build()
            manager.enqueueUniquePeriodicWork("fittok-$type-reminder", ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}

class EncouragementWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val type = inputData.getString("type") ?: "run"
        val content = when (type) {
            "chat" -> "Your community is waiting 💬" to "Share a win or encourage a workout partner."
            "calories" -> "Keep your nutrition streak going 🥗" to "Log your next meal in FitTok."
            else -> "A little movement counts today 🏃" to "Start a quick run or workout when you’re ready."
        }
        val channelId = "fittok_encouragements"
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(channelId, "FitTok encouragements", NotificationManager.IMPORTANCE_DEFAULT))
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(content.first)
            .setContentText(content.second)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        manager.notify(type.hashCode(), notification)
        return Result.success()
    }
}
