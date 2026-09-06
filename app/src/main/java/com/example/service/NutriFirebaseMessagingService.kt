package com.example.service

import android.util.Log
import com.example.util.NotificationHelper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class NutriFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "Refreshed FCM registration token: $token")
        saveTokenToFirestore(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d(TAG, "FCM message received from: ${remoteMessage.from}")

        var title = remoteMessage.notification?.title
        var body = remoteMessage.notification?.body

        // If payload is data-only or custom data fields are sent
        if (remoteMessage.data.isNotEmpty()) {
            Log.d(TAG, "Message data payload: ${remoteMessage.data}")
            if (title.isNullOrEmpty()) {
                title = remoteMessage.data["title"] ?: "NutriMonitor Health Alert"
            }
            if (body.isNullOrEmpty()) {
                body = remoteMessage.data["body"] ?: remoteMessage.data["message"] ?: "You have a new clinic update."
            }
        }

        if (!title.isNullOrEmpty() || !body.isNullOrEmpty()) {
            NotificationHelper.showNotification(
                context = applicationContext,
                title = title ?: "NutriMonitor Alert",
                body = body ?: "New health update received."
            )
        }
    }

    companion object {
        private const val TAG = "NutriFCMService"

        fun saveTokenToFirestore(token: String) {
            try {
                val user = FirebaseAuth.getInstance().currentUser
                val email = user?.email?.lowercase()?.trim()
                    ?: com.example.NutriMonitorApp.instance.getSharedPreferences("nutrimonitor_prefs", android.content.Context.MODE_PRIVATE)
                        .getString("logged_in_user_email", null)?.lowercase()?.trim()
                    ?: com.example.NutriMonitorApp.instance.getSharedPreferences("nutrimonitor_prefs", android.content.Context.MODE_PRIVATE)
                        .getString("current_user_email", null)?.lowercase()?.trim()

                if (!email.isNullOrEmpty()) {
                    val db = FirebaseFirestore.getInstance()
                    val tokenData = mapOf(
                        "fcmToken" to token,
                        "tokenUpdatedAt" to com.google.firebase.Timestamp.now(),
                        "platform" to "android"
                    )

                    // Save token under user profile in Firestore
                    db.collection("fcm_tokens").document(email)
                        .set(tokenData, SetOptions.merge())
                        .addOnSuccessListener {
                            Log.d(TAG, "FCM token synced to Firestore for: $email")
                        }
                        .addOnFailureListener { e ->
                            Log.w(TAG, "Failed to sync FCM token: ${e.message}")
                        }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error saving FCM token: ${e.message}", e)
            }
        }
    }
}
