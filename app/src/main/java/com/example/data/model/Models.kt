package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Entity(tableName = "users")
data class User(
    @PrimaryKey val email: String,
    val name: String,
    val role: String, // "ADMIN", "HOSPITAL", "DOCTOR", "PATIENT"
    val passwordHash: String,
    val clinicSpecialty: String = "",
    val hospitalName: String = "",
    val patientId: String? = null, // PATXXXXXX
    val bloodGroup: String? = null, // A+, B-, etc.
    val assignedHospitalEmail: String? = null,
    val registrationDate: Long = System.currentTimeMillis(),
    val hospitalType: String? = null,
    val registrationNumber: String? = null,
    val licenseNumber: String? = null,
    val address: String? = null,
    val state: String? = null,
    val country: String? = null,
    val pinCode: String? = null,
    val phoneNumber: String? = null,
    val website: String? = null,
    val adminName: String? = null,
    val adminPhone: String? = null,
    val languagePref: String = "en",
    val approved: Boolean = false, 
    val isSuspended: Boolean = false, 
    val connectedDoctorEmail: String? = null, 
    val isOnline: Boolean = false, 
    // Activity Information
    val dailySteps: Int = 0,
    val walkingTimeSeconds: Int = 0,
    val sittingTimeSeconds: Int = 0,
    val standingTimeSeconds: Int = 0,
    val joggingTimeSeconds: Int = 0,
    val distanceKm: Double = 0.0,
    val activityCalories: Int = 0,
    // Nutrition Information
    val mealsLoggedCount: Int = 0,
    val caloriesConsumed: Int = 0,
    val waterIntakeMl: Int = 0,
    // Medical Information
    val appointmentsCount: Int = 0,
    val prescriptionsCount: Int = 0,
    val consultationHistoryStr: String = "",
    val heightCm: Float = 0f,
    val weightKg: Float = 0f,
    val lastUpdatedTime: Long = 0L,
    val trackingEnabled: Boolean = false,
    val age: Int = 28,
    val gender: String = "Female",
    val city: String? = null
)

val User.todayMetValue: Double
    get() {
        val activeSecs = walkingTimeSeconds + standingTimeSeconds + joggingTimeSeconds
        val totalSecs = activeSecs + sittingTimeSeconds
        if (dailySteps <= 0 && activeSecs <= 0) {
            return 0.0
        }
        if (totalSecs <= 0) {
            return when {
                dailySteps > 8000 -> 5.0
                dailySteps > 5000 -> 3.8
                dailySteps > 2000 -> 2.8
                dailySteps > 0 -> 1.8
                else -> 0.0
            }
        }
        val weightedSum = (sittingTimeSeconds * 1.3) +
                          (standingTimeSeconds * 1.8) +
                          (walkingTimeSeconds * 3.5) +
                          (joggingTimeSeconds * 7.5)
        val res = weightedSum / totalSecs
        return if (res.isNaN() || res <= 0) 0.0 else res
    }

val User.todayMetMinutes: Double
    get() {
        if (todayMetValue <= 0.0) return 0.0
        val totalSecs = walkingTimeSeconds + sittingTimeSeconds + standingTimeSeconds + joggingTimeSeconds
        val durationMins = if (totalSecs > 0) totalSecs / 60.0 else (dailySteps * 0.012)
        return todayMetValue * durationMins
    }

val User.todayMetCategory: String
    get() = MetCalculator.getIntensityCategory(todayMetValue)

@Entity(tableName = "nutrition_db")
data class NutritionItem(
    @PrimaryKey val name: String, // e.g. "Roti", "Rice"
    val defaultUnit: String, // e.g. "piece", "grams", "bowl"
    val baseQuantity: Double, // e.g. 1.0 or 100.0
    val calories: Double,
    val carbs: Double,
    val protein: Double,
    val fat: Double,
    val fiber: Double
)

@Entity(tableName = "food_logs")
data class FoodLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val patientEmail: String,
    val foodName: String,
    val quantity: Double, // Replacement for weightGrams
    val unit: String = "grams",
    val calories: Double = 0.0,
    val carbs: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis(),
    val mealType: String, // "Breakfast", "Lunch", "Dinner", "Snack"
    val isLate: Boolean = false,
    val isSynced: Boolean = false
) {
    val formattedTime: String
        get() = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestamp))
    val formattedDate: String
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(timestamp))
}

@Entity(tableName = "health_metrics")
data class HealthMetric(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val patientEmail: String,
    val weightKg: Float,
    val wellnessScore: Int,
    val date: Long = System.currentTimeMillis()
)

@Entity(tableName = "blood_sugar_logs")
data class BloodSugarLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val patientEmail: String,
    val beforeMealMgDl: Float, // Fasting / Before Meal
    val afterMealMgDl: Float,  // Postprandial / After Meal
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
) {
    val formattedDate: String
        get() = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(timestamp))
    val formattedTime: String
        get() = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestamp))
    val shortDate: String
        get() = SimpleDateFormat("MM/dd", Locale.getDefault()).format(Date(timestamp))
}

@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val senderEmail: String,
    val receiverEmail: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val attachmentPath: String? = null
) {
    val formattedTime: String
        get() = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestamp))
}

@Entity(tableName = "call_sessions")
data class CallSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val doctorEmail: String,
    val patientEmail: String,
    val status: String, // "REQUESTED", "ACTIVE", "COMPLETED", "REJECTED"
    val requestedBy: String, // "PATIENT", "DOCTOR"
    val roomName: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "admin_requests")
data class AdminRequest(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val doctorEmail: String,
    val doctorName: String,
    val requestType: String, // "CALLBACK" or "EMAIL"
    val description: String,
    val status: String = "PENDING", // "PENDING", "RESOLVED"
    val timestamp: Long = System.currentTimeMillis()
)

object MetCalculator {
    fun getTodayMetValue(user: User): Double {
        val activeSecs = user.walkingTimeSeconds + user.standingTimeSeconds + user.joggingTimeSeconds
        val totalSecs = activeSecs + user.sittingTimeSeconds
        if (user.dailySteps <= 0 && activeSecs <= 0) {
            return 0.0
        }
        if (totalSecs <= 0) {
            return when {
                user.dailySteps > 8000 -> 5.0
                user.dailySteps > 5000 -> 3.8
                user.dailySteps > 2000 -> 2.8
                user.dailySteps > 0 -> 1.8
                else -> 0.0
            }
        }
        val weightedSum = (user.sittingTimeSeconds * 1.3) +
                          (user.standingTimeSeconds * 1.8) +
                          (user.walkingTimeSeconds * 3.5) +
                          (user.joggingTimeSeconds * 7.5)
        val res = weightedSum / totalSecs
        return if (res.isNaN() || res <= 0) 0.0 else res
    }

    fun getTodayMetMinutes(user: User): Double {
        val metVal = getTodayMetValue(user)
        if (metVal <= 0.0) return 0.0
        val totalSecs = user.walkingTimeSeconds + user.sittingTimeSeconds + user.standingTimeSeconds + user.joggingTimeSeconds
        val durationMins = if (totalSecs > 0) totalSecs / 60.0 else (user.dailySteps * 0.012)
        return metVal * durationMins
    }

    fun getTodayMetCategory(user: User): String = getIntensityCategory(getTodayMetValue(user))

    fun getMetForIntensity(intensity: String): Double {
        return when (intensity.lowercase().trim()) {
            "sedentary", "resting" -> 1.3
            "light" -> 2.5
            "moderate" -> 4.0
            "vigorous" -> 7.5
            "very vigorous", "intense" -> 10.0
            else -> 3.5
        }
    }

    fun getMetForActivity(activityType: String, intensity: String = "Moderate"): Double {
        return when (activityType.lowercase().trim()) {
            "sitting", "resting" -> 1.3
            "standing", "light chores" -> 1.8
            "walking", "strolling" -> 3.5
            "brisk walking" -> 4.5
            "jogging" -> 7.0
            "running", "sprinting" -> 9.5
            "cycling" -> 6.5
            "swimming" -> 7.0
            "gym workout" -> 5.5
            "yoga / stretching" -> 2.5
            "aerobics" -> 6.5
            else -> getMetForIntensity(intensity)
        }
    }

    fun calculateCalories(met: Double, weightKg: Double, durationMinutes: Double): Int {
        val validWeight = if (weightKg <= 0.0) 65.0 else weightKg
        return (met * validWeight * (durationMinutes / 60.0)).toInt()
    }

    fun calculateMetMinutes(met: Double, durationMinutes: Double): Double {
        return met * durationMinutes
    }

    fun getIntensityCategory(met: Double): String {
        return when {
            met <= 0.0 -> "Rest / Inactive"
            met < 1.6 -> "Sedentary"
            met < 3.0 -> "Light"
            met < 6.0 -> "Moderate"
            met < 9.0 -> "Vigorous"
            else -> "Very Vigorous"
        }
    }
}

@Entity(tableName = "activity_sessions")
data class ActivitySession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val patientEmail: String,
    val steps: Int,
    val walkingTimeSeconds: Int,
    val sittingTimeSeconds: Int,
    val standingTimeSeconds: Int,
    val joggingTimeSeconds: Int,
    val distanceKm: Double,
    val caloriesBurned: Int,
    val timestamp: Long = System.currentTimeMillis()
) {
    val formattedDate: String
        get() = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(timestamp))
    val formattedTime: String
        get() = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestamp))

    val averageMet: Double
        get() {
            val totalSecs = walkingTimeSeconds + sittingTimeSeconds + standingTimeSeconds + joggingTimeSeconds
            if (totalSecs <= 0) {
                return if (steps > 5000) 4.5 else if (steps > 1000) 3.5 else if (steps > 0) 2.0 else 0.0
            }
            val activeSecs = walkingTimeSeconds + standingTimeSeconds + joggingTimeSeconds
            if (steps <= 0 && activeSecs <= 0) {
                return 0.0
            }
            val weightedSum = (sittingTimeSeconds * 1.3) +
                              (standingTimeSeconds * 1.8) +
                              (walkingTimeSeconds * 3.5) +
                              (joggingTimeSeconds * 7.5)
            val res = weightedSum / totalSecs
            return if (res.isNaN() || res <= 0) 0.0 else res
        }

    val totalDurationMinutes: Double
        get() {
            val secs = walkingTimeSeconds + sittingTimeSeconds + standingTimeSeconds + joggingTimeSeconds
            return if (secs > 0) secs / 60.0 else (steps * 0.012)
        }

    val metMinutes: Double
        get() = averageMet * totalDurationMinutes

    val intensityCategory: String
        get() = MetCalculator.getIntensityCategory(averageMet)
}

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val doctorEmail: String,
    val patientEmail: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    val formattedTime: String
        get() = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestamp))
    val formattedDate: String
        get() = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(timestamp))
}


