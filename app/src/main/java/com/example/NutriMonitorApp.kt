package com.example

import android.app.Application
import androidx.room.Room
import com.example.data.local.AppDatabase
import com.example.data.repository.AppRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NutriMonitorApp : Application() {
    companion object {
        lateinit var instance: NutriMonitorApp
            private set
        lateinit var database: AppDatabase
            private set
        lateinit var repository: AppRepository
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Setup robust application-wide uncaught exception logging to capture any crash root causes
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            android.util.Log.e("NutriMonitorCrashTracker", "💥 CRITICAL UNCAUGHT EXCEPTION in thread [${thread?.name}]: ${throwable?.message}", throwable)
            defaultHandler?.uncaughtException(thread, throwable)
        }
        
        database = AppDatabase.getInstance(this)

        repository = AppRepository(
            userDao = database.userDao(),
            foodLogDao = database.foodLogDao(),
            messageDao = database.messageDao(),
            callDao = database.callDao(),
            adminRequestDao = database.adminRequestDao(),
            activitySessionDao = database.activitySessionDao(),
            reminderDao = database.reminderDao(),
            nutritionDao = database.nutritionDao(),
            healthMetricDao = database.healthMetricDao(),
            bloodSugarDao = database.bloodSugarDao()
        )

        // Initialize Notification Channels immediately
        com.example.util.NotificationHelper.createNotificationChannels(this)

        // Clear all legacy seeded database records once to ensure it works purely on logged-in users
        val prefs = getSharedPreferences("nutrimonitor_prefs", android.content.Context.MODE_PRIVATE)
        val appPrefs = getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
        if (appPrefs.getString("current_admin_email", null)?.lowercase(java.util.Locale.ROOT) == "kthvthvinay@gmail.com") {
            appPrefs.edit().putString("current_admin_email", "uditsatija2018@gmail.com").apply()
        }
        if (prefs.getString("logged_in_user_email", null)?.lowercase(java.util.Locale.ROOT) == "kthvthvinay@gmail.com" ||
            prefs.getString("current_user_email", null)?.lowercase(java.util.Locale.ROOT) == "kthvthvinay@gmail.com") {
            prefs.edit().remove("logged_in_user_email").remove("current_user_email").apply()
        }

        // Start background notification sync service if a user is logged in
        val activeEmail = prefs.getString("logged_in_user_email", null) ?: prefs.getString("current_user_email", null)
        if (!activeEmail.isNullOrBlank()) {
            com.example.service.NutriNotificationSyncService.start(this)
            com.example.util.WebSocketSyncManager.connectClientForUser(activeEmail)
        }
        val hasClearedLegacy = prefs.getBoolean("cleared_legacy_v3", false)
        CoroutineScope(Dispatchers.IO).launch {
            try {

                if (!hasClearedLegacy) {
                    try {
                        repository.clearAllRegisteredAccounts()
                        prefs.edit().putBoolean("cleared_legacy_v3", true).apply()
                    } catch (e: Exception) {
                        android.util.Log.e("NutriMonitorApp", "Wipe error: ${e.message}")
                    }
                }
                
                // Seed Nutrition Database
                val items = listOf(
                    com.example.data.model.NutritionItem("Roti", "piece", 1.0, 100.0, 15.0, 3.0, 3.0, 2.0),
                    com.example.data.model.NutritionItem("Rice", "grams", 100.0, 130.0, 28.0, 2.7, 0.3, 0.4),
                    com.example.data.model.NutritionItem("Dal", "bowl", 1.0, 150.0, 20.0, 9.0, 4.0, 8.0),
                    com.example.data.model.NutritionItem("Milk", "ml", 100.0, 42.0, 5.0, 3.4, 1.0, 0.0),
                    com.example.data.model.NutritionItem("Egg", "piece", 1.0, 78.0, 0.6, 6.0, 5.0, 0.0),
                    com.example.data.model.NutritionItem("Banana", "piece", 1.0, 105.0, 27.0, 1.3, 0.3, 3.1),
                    com.example.data.model.NutritionItem("Apple", "piece", 1.0, 95.0, 25.0, 0.5, 0.3, 4.4),
                    com.example.data.model.NutritionItem("Paneer", "grams", 100.0, 265.0, 1.2, 11.0, 20.0, 0.0),
                    com.example.data.model.NutritionItem("Chicken", "grams", 100.0, 165.0, 0.0, 31.0, 3.6, 0.0)
                )
                items.forEach { repository.addNutritionItem(it) }

                // Pre-warm translation dictionary in background thread to ensure zero UI frame drops
                val dictSize = com.example.AppTranslations.ALL.size
                android.util.Log.d("NutriMonitorApp", "Pre-warmed $dictSize translation dictionary entries successfully.")

                repository.ensureDefaultAdmin()

                // Initialize Firestore 11:00 PM nightly summary scheduler and catch-up sync
                com.example.util.FirestoreArchiveManager.initDailySyncSchedule(this@NutriMonitorApp)
            } catch (t: Throwable) {
                android.util.Log.e("NutriMonitorApp", "Background initialization/database seeding failed: ${t.message}", t)
            }
        }
    }
}
