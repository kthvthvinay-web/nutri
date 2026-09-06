package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import java.util.concurrent.ConcurrentHashMap

object NotificationHelper {
    const val CHANNEL_ID = "nutrimonitor_channel_id"
    const val CHANNEL_NAME = "NutriMonitor Alerts"

    const val CALL_CHANNEL_ID = "nutrimonitor_call_channel_id"
    const val CALL_CHANNEL_NAME = "NutriMonitor Consultation Calls"

    const val SERVICE_CHANNEL_ID = "nutrimonitor_sync_service_channel"
    const val SERVICE_CHANNEL_NAME = "NutriMonitor Background Service"

    private const val TAG = "NotificationHelper"
    private val recentDispatched = ConcurrentHashMap<String, Long>()

    fun createNotificationChannels(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

                val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val callSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

                val audioAttributes = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .build()

                val callAudioAttributes = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .build()

                // 1. High Priority Messages & Clinic Alerts Channel (like WhatsApp chats)
                val messageChannel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Instant clinic chat messages, doctor prescriptions, and dietary alerts"
                    enableLights(true)
                    lightColor = android.graphics.Color.GREEN
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 250, 200, 250)
                    setSound(defaultSoundUri, audioAttributes)
                    setShowBadge(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(messageChannel)

                // 2. High Priority Incoming Consultation Calls Channel (like WhatsApp calls)
                val callChannel = NotificationChannel(
                    CALL_CHANNEL_ID,
                    CALL_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Incoming doctor consultation video and voice calls"
                    enableLights(true)
                    lightColor = android.graphics.Color.BLUE
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 500, 250, 500, 250, 500)
                    setSound(callSoundUri, callAudioAttributes)
                    setShowBadge(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(callChannel)

                // 3. Low-priority Background Service Channel
                val serviceChannel = NotificationChannel(
                    SERVICE_CHANNEL_ID,
                    SERVICE_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps real-time sync active when app is closed"
                    setShowBadge(false)
                    enableLights(false)
                    enableVibration(false)
                }
                manager.createNotificationChannel(serviceChannel)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create notification channels: ${e.message}", e)
        }
    }

    fun showNotification(context: Context, title: String, body: String) {
        try {
            // Anti-duplication check: discard exact same notification if dispatched within last 5 seconds
            val now = System.currentTimeMillis()
            val dedupeKey = "$title:$body"
            val lastSent = recentDispatched[dedupeKey]
            if (lastSent != null && (now - lastSent) < 5000L) {
                Log.d(TAG, "Duplicate notification suppressed: $dedupeKey")
                return
            }
            recentDispatched[dedupeKey] = now

            // Clean up old dedupe entries
            if (recentDispatched.size > 50) {
                val cutoff = now - 60000L
                recentDispatched.entries.removeIf { it.value < cutoff }
            }

            // Ensure channels are active
            createNotificationChannels(context)

            // Check if user has granted notification permission
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                Log.w(TAG, "Notifications are disabled in system settings. Skipping dispatch.")
                return
            }

            val isCall = title.contains("Call", ignoreCase = true) ||
                    title.contains("Consultation", ignoreCase = true) ||
                    body.contains("calling", ignoreCase = true)

            val channelToUse = if (isCall) CALL_CHANNEL_ID else CHANNEL_ID

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (isCall) {
                    putExtra("OPEN_SCREEN", "CALL")
                } else if (title.contains("Message", ignoreCase = true) || title.contains("Chat", ignoreCase = true)) {
                    putExtra("OPEN_SCREEN", "COMMUNICATION")
                }
            }

            val pendingIntent = PendingIntent.getActivity(
                context,
                (System.currentTimeMillis() and 0xFFFF).toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            )

            val iconRes = try {
                com.example.R.drawable.ic_launcher_foreground
            } catch (ignored: Throwable) {
                try {
                    android.R.drawable.stat_notify_chat
                } catch (ignored2: Throwable) {
                    android.R.drawable.ic_dialog_info
                }
            }

            val translatedTitle = com.example.AppTranslations.translate(title)
            val translatedBody = com.example.AppTranslations.translate(body)

            val builder = NotificationCompat.Builder(context, channelToUse)
                .setSmallIcon(iconRes)
                .setContentTitle(translatedTitle)
                .setContentText(translatedBody)
                .setStyle(NotificationCompat.BigTextStyle().bigText(translatedBody))
                .setPriority(if (isCall) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
                .setCategory(if (isCall) NotificationCompat.CATEGORY_CALL else NotificationCompat.CATEGORY_MESSAGE)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)

            if (isCall) {
                builder.setVibrate(longArrayOf(0, 500, 250, 500, 250, 500))
            } else {
                builder.setVibrate(longArrayOf(0, 250, 200, 250))
            }

            val notifId = (System.currentTimeMillis() and 0x7FFFFFFF).toInt()
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(notifId, builder.build())
            Log.d(TAG, "Notification dispatched successfully [ID: $notifId, Channel: $channelToUse]: $translatedTitle")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to dispatch notification: ${e.message}", e)
        }
    }
}
