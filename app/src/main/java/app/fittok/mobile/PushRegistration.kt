package app.fittok.mobile

import android.content.Context
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object PushRegistration {
    fun register(context: Context, token: String) {
        if (BuildConfig.FIREBASE_API_KEY.isBlank() && com.google.firebase.FirebaseApp.getApps(context).isEmpty()) return
        runCatching { FirebaseMessaging.getInstance().token }
            .onSuccess { task ->
                task.addOnSuccessListener { fcmToken ->
                    CoroutineScope(Dispatchers.IO).launch {
                        runCatching { ApiClient.service.registerPushToken("Bearer $token", PushTokenRequest(fcmToken)) }
                    }
                }
            }
    }
}
