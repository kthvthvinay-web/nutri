package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.tr
import com.example.translate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ActivityTrackingService : Service() {

    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private var stepDetector: Sensor? = null
    private var sensorListener: SensorEventListener? = null
    private var stepListener: SensorEventListener? = null
    
    private var timerJob: Job? = null
    private val serviceScope = CoroutineScope(Dispatchers.Default)

    companion object {
        const val ACTION_START = "ACTION_START"
        const val ACTION_PAUSE = "ACTION_PAUSE"
        const val ACTION_RESUME = "ACTION_RESUME"
        const val ACTION_STOP = "ACTION_STOP"
        
        const val NOTIFICATION_ID = 918237
        const val CHANNEL_ID = "tracking_channel_id"
        const val CHANNEL_NAME = "Live Activity Tracking"

        // Singletons holding current tracking state (observed by UI)
        val isActive = MutableStateFlow(false)
        val isPaused = MutableStateFlow(false)
        val patientEmail = MutableStateFlow<String?>(null)
        
        val currentActivity = MutableStateFlow("Sitting")
        val sessionSteps = MutableStateFlow(0)
        val sittingSeconds = MutableStateFlow(0)
        val standingSeconds = MutableStateFlow(0)
        val walkingSeconds = MutableStateFlow(0)
        val joggingSeconds = MutableStateFlow(0)
        val runningCalories = MutableStateFlow(0)
        var accumulatedCalories: Float = 0f
    }

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        stepDetector = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val email = intent?.getStringExtra("PATIENT_EMAIL")
        if (email != null) {
            patientEmail.value = email
        }
        
        when (action) {
            ACTION_START -> {
                startTracking()
            }
            ACTION_PAUSE -> {
                pauseTracking()
            }
            ACTION_RESUME -> {
                resumeTracking()
            }
            ACTION_STOP -> {
                stopTracking()
            }
        }
        return START_STICKY
    }

    private fun startTracking() {
        isActive.value = true
        isPaused.value = false
        sessionSteps.value = 0
        sittingSeconds.value = 0
        standingSeconds.value = 0
        walkingSeconds.value = 0
        joggingSeconds.value = 0
        runningCalories.value = 0
        currentActivity.value = "Sitting"
        
        startForegroundNotification()
        registerSensor()
        startTimer()
    }

    private fun pauseTracking() {
        isPaused.value = true
        updateNotification()
    }

    private fun resumeTracking() {
        isPaused.value = false
        updateNotification()
    }

    private fun stopTracking() {
        isActive.value = false
        isPaused.value = false
        
        unregisterSensor()
        stopTimer()
        stopForeground(true)
        stopSelf()
    }

    private fun registerSensor() {
        if (accelerometer == null) return
        var lastUpdate = 0L
        var lastStepTime = 0L
        
        sensorListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (isPaused.value || !isActive.value) return
                
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                
                val magnitude = Math.sqrt((x * x + y * y + z * z).toDouble()).toFloat()
                val currentTime = System.currentTimeMillis()
                
                if (currentTime - lastUpdate > 500) {
                    var stepsDelta = 0
                    var caloriesDelta = 0
                    
                    if (magnitude > 15f) {
                        currentActivity.value = "Jogging/Jumping"
                    } else if (magnitude > 11.5f) {
                        currentActivity.value = "Walking"
                    } else if (Math.abs(z) > 8f) {
                        currentActivity.value = "Sitting"
                    } else {
                        currentActivity.value = "Standing"
                    }
                    
                    lastUpdate = currentTime
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensorManager.registerListener(sensorListener, accelerometer, SensorManager.SENSOR_DELAY_NORMAL)

        if (stepDetector != null) {
            stepListener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (isPaused.value || !isActive.value) return
                    if (event.values[0] == 1.0f) {
                        sessionSteps.value++
                        if (currentActivity.value == "Jogging/Jumping") {
                            runningCalories.value += 2
                        } else {
                            runningCalories.value += 1
                        }
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sensorManager.registerListener(stepListener, stepDetector, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun unregisterSensor() {
        sensorListener?.let {
            sensorManager.unregisterListener(it)
        }
        stepListener?.let {
            sensorManager.unregisterListener(it)
        }
        sensorListener = null
        stepListener = null
    }

    private val dbMutex = kotlinx.coroutines.sync.Mutex()

    private fun updateDbProgress(stepsDelta: Int, walkingDelta: Int, sittingDelta: Int, standingDelta: Int, joggingDelta: Int, isJogging: Boolean = false) {
        val email = patientEmail.value
        if (email.isNullOrEmpty()) return
        serviceScope.launch(Dispatchers.IO) {
            dbMutex.withLock {
                try {
                    val db = com.example.NutriMonitorApp.database
                    val user = db.userDao().getUserDirect(email)
                    if (user != null) {
                        val heightMeters = if (user.heightCm > 0f) user.heightCm / 100f else 1.70f
                        val weightKg = if (user.weightKg > 0f) user.weightKg else 70f
                        
                        // standard multiplier estimate for stride length relative to height (for both males/females approx 0.415)
                        val strideLengthMeters = heightMeters * 0.415f
                        val distanceKmDelta = (stepsDelta * strideLengthMeters) / 1000.0
                        
                        // Calorie calculation: Distance(km) * Weight(kg) * multiplier
                        val calMultiplier = if (isJogging || currentActivity.value == "Jogging/Jumping") 1.0f else 0.75f
                        val caloriesDeltaFloat = (distanceKmDelta * weightKg * calMultiplier).toFloat()
                        
                        accumulatedCalories += caloriesDeltaFloat
                        var flushedCalories = 0
                        if (accumulatedCalories >= 1.0f) {
                            flushedCalories = accumulatedCalories.toInt()
                            accumulatedCalories -= flushedCalories
                        }
                        
                        val updated = user.copy(
                            dailySteps = user.dailySteps + stepsDelta,
                            walkingTimeSeconds = user.walkingTimeSeconds + walkingDelta,
                            sittingTimeSeconds = user.sittingTimeSeconds + sittingDelta,
                            standingTimeSeconds = user.standingTimeSeconds + standingDelta,
                            joggingTimeSeconds = user.joggingTimeSeconds + joggingDelta,
                            distanceKm = user.distanceKm + distanceKmDelta,
                            activityCalories = user.activityCalories + flushedCalories,
                            lastUpdatedTime = System.currentTimeMillis()
                        )
                        db.userDao().updateUser(updated)
                        com.example.util.WebSocketSyncManager.transmitUserSync(updated)
                    }
                } catch (e: Exception) {
                    android.util.Log.e("ActivityTrackingService", "Error automatically saving real-time progress: ${e.message}")
                }
            }
        }
    }

    private var lastNotifUpdateSec = 0
    private var lastNotifActivity = ""

    private fun startTimer() {
        stopTimer()
        timerJob = serviceScope.launch {
            var loopCounter = 0
            while (isActive.value) {
                delay(1000)
                if (!isPaused.value) {
                    loopCounter++
                    when (currentActivity.value) {
                        "Sitting" -> sittingSeconds.value++
                        "Standing" -> standingSeconds.value++
                        "Walking" -> walkingSeconds.value++
                        "Jogging/Jumping" -> joggingSeconds.value++
                    }
                    val actChanged = currentActivity.value != lastNotifActivity
                    if (loopCounter % 5 == 0 || actChanged) {
                        lastNotifActivity = currentActivity.value
                        updateNotification()
                    }
                }
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun startForegroundNotification() {
        createNotificationChannel()
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            try {
                startForeground(NOTIFICATION_ID, notification)
            } catch (e2: Exception) {
                android.util.Log.e("ActivityTrackingService", "Failed to start foreground service", e2)
            }
        }
    }

    private fun updateNotification() {
        try {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.notify(NOTIFICATION_ID, buildNotification())
        } catch (e: Throwable) {
            android.util.Log.e("ActivityTrackingService", "Failed to update notification: ${e.message}")
        }
    }

    private fun buildNotification(): android.app.Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val statusText = if (isPaused.value) com.example.AppTranslations.translate("Paused") else "${com.example.AppTranslations.translate("Tracking")}: ${com.example.AppTranslations.translate(currentActivity.value)}"
        val text = "${com.example.AppTranslations.translate("Steps")}: ${sessionSteps.value} | ${com.example.AppTranslations.translate("Activity")}: $statusText"

        val iconRes = try {
            com.example.R.drawable.ic_launcher_foreground
        } catch (ignored: Throwable) {
            try {
                android.R.drawable.ic_dialog_info
            } catch (ignored2: Throwable) {
                android.R.drawable.stat_notify_chat
            }
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(iconRes)
            .setContentTitle(com.example.AppTranslations.translate("NutriMonitor Activity Tracking"))
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live progress of your active workout tracking session"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        stopTimer()
        unregisterSensor()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
