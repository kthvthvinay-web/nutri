package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.util.NotificationHelper
import com.example.util.WebSocketSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * NutriNotificationSyncService runs in the background (like WhatsApp/Telegram)
 * to maintain live connection to clinic messages, doctor consultation calls,
 * and health reminders even when the app is closed.
 */
class NutriNotificationSyncService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var watchdogJob: Job? = null

    companion object {
        private const val TAG = "NutriNotificationSyncService"
        private const val SERVICE_NOTIFICATION_ID = 88421

        const val ACTION_START = "com.example.service.ACTION_START_SYNC"
        const val ACTION_STOP = "com.example.service.ACTION_STOP_SYNC"

        fun start(context: Context) {
            try {
                val intent = Intent(context, NutriNotificationSyncService::class.java).apply {
                    action = ACTION_START
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                Log.d(TAG, "Requested start of NutriNotificationSyncService")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start NutriNotificationSyncService: ${e.message}", e)
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context, NutriNotificationSyncService::class.java).apply {
                    action = ACTION_STOP
                }
                context.stopService(intent)
                Log.d(TAG, "Requested stop of NutriNotificationSyncService")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to stop NutriNotificationSyncService: ${e.message}", e)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "NutriNotificationSyncService onCreate")
        startForegroundNotification()
        startConnectionWatchdog()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Log.d(TAG, "Received ACTION_STOP, terminating service")
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundNotification()
        ensureConnected()
        return START_STICKY
    }

    private fun startForegroundNotification() {
        try {
            NotificationHelper.createNotificationChannels(this)

            val openIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            )

            val iconRes = try {
                com.example.R.drawable.ic_launcher_foreground
            } catch (t: Throwable) {
                android.R.drawable.stat_notify_sync
            }

            val notification: Notification = NotificationCompat.Builder(this, NotificationHelper.SERVICE_CHANNEL_ID)
                .setSmallIcon(iconRes)
                .setContentTitle("NutriMonitor Sync Active")
                .setContentText("Listening for clinic messages and consultation calls")
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .setOngoing(true)
                .setContentIntent(pendingIntent)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(SERVICE_NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(SERVICE_NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(SERVICE_NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in startForegroundNotification: ${e.message}", e)
        }
    }

    private fun ensureConnected() {
        serviceScope.launch {
            try {
                val prefs = getSharedPreferences("nutrimonitor_prefs", Context.MODE_PRIVATE)
                val email = prefs.getString("logged_in_user_email", null)
                    ?: prefs.getString("current_user_email", null)

                if (!email.isNullOrBlank()) {
                    Log.d(TAG, "Connecting WebSocketSyncManager for background user: $email")
                    WebSocketSyncManager.connectClientForUser(email)
                } else {
                    Log.d(TAG, "No logged in user found in preferences yet.")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error ensuring connection: ${e.message}", e)
            }
        }
    }

    private fun startConnectionWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = serviceScope.launch {
            while (isActive) {
                delay(45000L) // Check every 45 seconds
                try {
                    val prefs = getSharedPreferences("nutrimonitor_prefs", Context.MODE_PRIVATE)
                    val email = prefs.getString("logged_in_user_email", null)
                        ?: prefs.getString("current_user_email", null)

                    if (!email.isNullOrBlank()) {
                        if (!WebSocketSyncManager.clientConnected.value) {
                            Log.d(TAG, "Watchdog: Re-establishing sync connection for $email")
                            WebSocketSyncManager.connectClientForUser(email, forceReconnect = true)
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Watchdog cycle error: ${e.message}")
                }
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        Log.d(TAG, "onTaskRemoved: App swiped away from recents, ensuring sync service persists")
        try {
            val restartIntent = Intent(applicationContext, NutriNotificationSyncService::class.java).apply {
                action = ACTION_START
            }
            val restartPendingIntent = PendingIntent.getService(
                applicationContext,
                991,
                restartIntent,
                PendingIntent.FLAG_ONE_SHOT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            )
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager
            alarmManager?.set(
                android.app.AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + 1000L,
                restartPendingIntent
            )
        } catch (e: Exception) {
            Log.w(TAG, "Could not schedule immediate service restart via alarm: ${e.message}")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "NutriNotificationSyncService onDestroy")
        watchdogJob?.cancel()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
