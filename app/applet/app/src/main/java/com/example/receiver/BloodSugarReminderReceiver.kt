package com.example.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.local.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BloodSugarReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val forceTest = intent.getBooleanExtra("FORCE_TEST", false)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getInstance(context)
                val currentUser = db.userDao().getLoggedInUserDirect()

                var shouldNotify = forceTest
                if (!forceTest && currentUser != null) {
                    val logs = db.bloodSugarDao().getLogsForPatientDirect(currentUser.email)
                    val latestLog = logs.maxByOrNull { it.timestamp }
                    
                    val oneWeekMs = 7 * 24 * 60 * 60 * 1000L
                    val timeSinceLastLog = if (latestLog != null) System.currentTimeMillis() - latestLog.timestamp else Long.MAX_VALUE
                    
                    // Notify if patient hasn't submitted a blood sugar reading within the past 7 days
                    if (latestLog == null || timeSinceLastLog >= oneWeekMs) {
                        shouldNotify = true
                    }
                }

                if (shouldNotify) {
                    showNotification(context)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun showNotification(context: Context) {
        try {
            val channelId = "blood_sugar_reminder_channel"
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    channelId,
                    "Weekly Blood Sugar Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Reminds patients to log their weekly blood sugar levels if no test reading was recorded."
                    enableVibration(true)
                }
                notificationManager.createNotificationChannel(channel)
            }

            val mainIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

            val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }

            val pendingIntent = PendingIntent.getActivity(
                context,
                1092,
                mainIntent,
                pendingIntentFlags
            )

            val notification = NotificationCompat.Builder(context, channelId)
                .setContentTitle("Weekly Blood Sugar Reminder 🩸")
                .setContentText("You haven't logged your weekly blood sugar reading. Tap to record your Fasting & Post-meal levels.")
                .setStyle(NotificationCompat.BigTextStyle().bigText("You haven't logged your weekly blood sugar reading. Please take a moment to record your Fasting and Post-meal glucose levels so your connected doctor can monitor your health."))
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            notificationManager.notify(8812, notification)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
