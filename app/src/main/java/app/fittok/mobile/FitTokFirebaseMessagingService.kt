package app.fittok.mobile

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.Context
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FitTokFirebaseMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        val session = Session(this)
        val auth = session.token
        if (auth != null) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { ApiClient.service.registerPushToken("Bearer $auth", PushTokenRequest(token)) }
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        if (Session(this).token == null) return
        createChannels(this)
        val channel = when (message.data["type"]) {
            "message" -> "fittok_messages"
            "jog_invite", "workout_invite" -> "fittok_training"
            "upload" -> "fittok_uploads"
            else -> "fittok_activity"
        }
        val conversation = message.data["conversationId"]
        val alertId = (conversation ?: message.messageId ?: channel).hashCode()
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("conversationId", conversation)
        val notification = NotificationCompat.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(message.notification?.title ?: "FitTok")
            .setContentText(if (channel == "fittok_messages") "You have a new message" else
                message.notification?.body ?: "Open FitTok to see your update")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(this, alertId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .build()
        getSystemService(NotificationManager::class.java).notify(alertId, notification)
    }

    companion object {
        fun createChannels(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannels(listOf(
                NotificationChannel("fittok_messages", "Messages", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel("fittok_training", "Training invitations", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel("fittok_uploads", "Video uploads", NotificationManager.IMPORTANCE_LOW),
                NotificationChannel("fittok_activity", "FitTok activity", NotificationManager.IMPORTANCE_LOW)
            ))
        }
    }
}
