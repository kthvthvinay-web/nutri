package com.example.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.receiver.BloodSugarReminderReceiver
import java.util.Calendar

object BloodSugarReminderScheduler {
    const val ACTION_REMINDER = "com.example.ACTION_BLOOD_SUGAR_REMINDER"
    private const val REQUEST_CODE = 9081

    fun scheduleWeeklyReminder(context: Context, dayOfWeek: Int = Calendar.SUNDAY, hourOfDay: Int = 9, minute: Int = 0) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, BloodSugarReminderReceiver::class.java).apply {
                action = ACTION_REMINDER
            }

            val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                pendingIntentFlags
            )

            val calendar = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_WEEK, dayOfWeek)
                set(Calendar.HOUR_OF_DAY, hourOfDay)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                
                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.WEEK_OF_YEAR, 1)
                }
            }

            val intervalMs = AlarmManager.INTERVAL_DAY * 7

            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                intervalMs,
                pendingIntent
            )
            Log.d("BloodSugarScheduler", "Weekly blood sugar reminder scheduled for ${calendar.time}")
        } catch (e: Exception) {
            Log.e("BloodSugarScheduler", "Error scheduling alarm", e)
        }
    }

    fun cancelWeeklyReminder(context: Context) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, BloodSugarReminderReceiver::class.java).apply {
                action = ACTION_REMINDER
            }

            val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                pendingIntentFlags
            )

            alarmManager.cancel(pendingIntent)
        } catch (e: Exception) {
            Log.e("BloodSugarScheduler", "Error cancelling alarm", e)
        }
    }

    fun triggerTestNotificationNow(context: Context) {
        try {
            val intent = Intent(context, BloodSugarReminderReceiver::class.java).apply {
                action = ACTION_REMINDER
                putExtra("FORCE_TEST", true)
            }
            context.sendBroadcast(intent)
        } catch (e: Exception) {
            Log.e("BloodSugarScheduler", "Error triggering test notification", e)
        }
    }
}
