package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.service.ActivityTrackingService
import com.example.service.NutriNotificationSyncService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = context.getSharedPreferences("nutrimonitor_prefs", Context.MODE_PRIVATE)
            val currentUserEmail = prefs.getString("logged_in_user_email", null)
                ?: prefs.getString("current_user_email", null)

            // Start background notification sync service immediately so alerts/messages arrive when phone boots
            if (!currentUserEmail.isNullOrBlank()) {
                NutriNotificationSyncService.start(context)
            }

            val trackingEnabled = prefs.getBoolean("bg_step_tracking_enabled", false)
            if (trackingEnabled && currentUserEmail != null) {
                val serviceIntent = Intent(context, ActivityTrackingService::class.java).apply {
                    action = ActivityTrackingService.ACTION_START
                    putExtra("PATIENT_EMAIL", currentUserEmail)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
            }
        }
    }
}
