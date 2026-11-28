package app.fittok.mobile

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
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
        val channelId = "fittok_calls"
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(channelId, "FitTok calls", NotificationManager.IMPORTANCE_HIGH))
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setContentTitle(message.notification?.title ?: "FitTok call")
            .setContentText(message.notification?.body ?: "Incoming call")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(this, 21, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .build()
        getSystemService(NotificationManager::class.java).notify(9002, notification)
    }
}
