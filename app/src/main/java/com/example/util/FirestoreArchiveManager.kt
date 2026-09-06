package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.example.NutriMonitorApp
import com.example.data.model.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * FirestoreArchiveManager handles:
 * 1. Strict 3-Tier Hierarchy Storage:
 *    hospitals/{hospital_id}/doctors/{doctor_id}/patients/{patient_id}/daily_records/{date}
 *    plus patient profile fields, meals, and blood sugar subcollections.
 * 2. Automatic scheduled synchronization (11:00 PM nightly batching + on-launch sync)
 * 3. Super Admin Date-Range ZIP / CSV export & download engine
 */
object FirestoreArchiveManager {
    private const val TAG = "FirestoreArchiveManager"
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance()
    }

    /**
     * Sanitizes Firestore document IDs. In Firestore, valid document IDs can contain
     * standard characters like @, ., -, _, but forward slash '/' is not allowed as it is a path delimiter.
     */
    fun safeDocId(key: String?): String {
        if (key.isNullOrBlank()) return "general"
        return key.trim().replace("/", "_")
    }

    /**
     * Start the daily background sync loop that automatically commits
     * the day's total summary at 23:00 (11:00 PM) each night.
     */
    fun initDailySyncSchedule(context: Context) {
        scope.launch {
            // Launch-time sync has been removed to conserve Firestore quotas and avoid burning limits.
            // Live data is synchronized via RTDB/WebSockets throughout the day.
            // Automated Firestore archiving runs strictly at 23:00 (11:00 PM).
            Log.d(TAG, "Daily sync schedule initialized. Live updates routed via RTDB; nightly archive scheduled for 23:00 (11:00 PM).")

            // Loop checking for 23:00 (11:00 PM) trigger
            while (isActive) {
                try {
                    val calendar = Calendar.getInstance()
                    val hour = calendar.get(Calendar.HOUR_OF_DAY)
                    val minute = calendar.get(Calendar.MINUTE)

                    // At 23:00 (11:00 PM) trigger the full hierarchy daily summary write
                    if (hour == 23 && minute in 0..5) {
                        Log.d(TAG, "Triggering scheduled 23:00 nightly Firestore archive...")
                        syncFullHierarchy(null, null, callerRole = "SYSTEM")
                        // Sleep 6 minutes to avoid re-triggering during the 23:00-23:05 window
                        delay(6 * 60 * 1000L)
                    } else {
                        // Check every 60 seconds
                        delay(60 * 1000L)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error in scheduled sync loop: ${e.message}")
                    delay(60 * 1000L)
                }
            }
        }
    }

    fun getTodayDateString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    fun getYesterdayDateString(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(cal.time)
    }

    /**
     * Purges old flat/un-nested top-level collections ("patients" and "doctors")
     * from Cloud Firestore along with their subcollections so only the proper
     * 3-tier hierarchy "hospitals/{hospId}/doctors/{docId}/patients/{patId}" remains.
     */
    suspend fun cleanupLegacyTopLevelCollections(onProgress: ((String) -> Unit)? = null) {
        try {
            withContext(Dispatchers.Main) { onProgress?.invoke("Purging legacy flat collections from Firestore...") }
            
            // 1. Delete legacy root-level patients collection and its subcollections
            val rootPatientsSnap = firestore.collection("patients").get().await()
            for (patDoc in rootPatientsSnap.documents) {
                try {
                    for (subColName in listOf("daily_records", "meals", "blood_sugar", "activities")) {
                        val subSnap = patDoc.reference.collection(subColName).get().await()
                        for (subDoc in subSnap.documents) {
                            subDoc.reference.delete().await()
                        }
                    }
                    patDoc.reference.delete().await()
                } catch (e: Exception) {
                    Log.w(TAG, "Failed deleting legacy patient document ${patDoc.id}: ${e.message}")
                }
            }

            // 2. Delete legacy root-level doctors collection
            val rootDoctorsSnap = firestore.collection("doctors").get().await()
            for (docDoc in rootDoctorsSnap.documents) {
                try {
                    docDoc.reference.delete().await()
                } catch (e: Exception) {
                    Log.w(TAG, "Failed deleting legacy doctor document ${docDoc.id}: ${e.message}")
                }
            }
            Log.d(TAG, "Legacy root collections cleaned up successfully.")
        } catch (e: Exception) {
            Log.w(TAG, "Note: cleanupLegacyTopLevelCollections: ${e.message}")
        }
    }

    /**
     * Synchronizes the complete Hospital -> Doctor -> Connected Patients hierarchy into Cloud Firestore.
     * Path:
     * - hospitals/{hospital_id}
     *   - doctors/{doctor_id}
     *     - patients/{patient_id}
     *       - daily_records/{YYYY-MM-DD}
     *       - meals/{log_id}
     *       - activities/{YYYY-MM-DD}
     *       - blood_sugar/{log_id}
     */
    fun syncFullHierarchy(
        onProgress: ((String) -> Unit)? = null,
        onComplete: ((Boolean, String) -> Unit)? = null,
        callerRole: String = "ADMIN"
    ) {
        scope.launch {
            try {
                // Strict Role Security: Only Administrator or automated 11 PM System scheduler can write to Firestore
                if (!callerRole.equals("ADMIN", ignoreCase = true) && !callerRole.equals("SYSTEM", ignoreCase = true)) {
                    withContext(Dispatchers.Main) {
                        onComplete?.invoke(false, "Access Denied: Only Super Admin is authorized to sync to Cloud Firestore.")
                    }
                    return@launch
                }

                // Step 0: Remove old legacy top-level collections so Firestore shows ONLY the 3-tier hierarchy
                cleanupLegacyTopLevelCollections(onProgress)

                withContext(Dispatchers.Main) { onProgress?.invoke("Loading database users and records...") }
                val db = NutriMonitorApp.database
                val allUsers: List<User> = db.userDao().getAllUsersDirect()
                
                val hospitalUsers = allUsers.filter { it.role.equals("HOSPITAL", ignoreCase = true) }
                val doctorUsers = allUsers.filter { it.role.equals("DOCTOR", ignoreCase = true) }
                val patientUsers = allUsers.filter { it.role.equals("PATIENT", ignoreCase = true) }

                // Gather all distinct hospital identifiers (from registered hospitals or patient/doctor references)
                val hospitalKeys = mutableSetOf<String>()
                hospitalUsers.forEach { hospitalKeys.add(it.email) }
                doctorUsers.forEach { d ->
                    if (!d.assignedHospitalEmail.isNullOrBlank()) hospitalKeys.add(d.assignedHospitalEmail)
                }
                patientUsers.forEach { p ->
                    if (!p.assignedHospitalEmail.isNullOrBlank()) hospitalKeys.add(p.assignedHospitalEmail)
                }
                if (hospitalKeys.isEmpty()) hospitalKeys.add("general_hospital")

                withContext(Dispatchers.Main) { onProgress?.invoke("Syncing ${hospitalKeys.size} hospitals, ${doctorUsers.size} doctors, ${patientUsers.size} patients...") }

                // 1. Sync Hospitals
                for (hospKey in hospitalKeys) {
                    val hospDocId = safeDocId(hospKey)
                    val hospUser = hospitalUsers.find { it.email.equals(hospKey, ignoreCase = true) }
                    val docsForHosp = doctorUsers.filter { (it.assignedHospitalEmail ?: "general_hospital").equals(hospKey, ignoreCase = true) }
                    val patsForHosp = patientUsers.filter { (it.assignedHospitalEmail ?: "general_hospital").equals(hospKey, ignoreCase = true) }

                    val hospitalDocData = hashMapOf<String, Any>(
                        "hospitalEmail" to hospKey,
                        "hospitalName" to (hospUser?.hospitalName?.ifBlank { null } ?: hospUser?.name?.ifBlank { null } ?: "Main Health Network"),
                        "hospitalType" to (hospUser?.hospitalType ?: "Multi-Specialty"),
                        "address" to (hospUser?.address ?: ""),
                        "state" to (hospUser?.state ?: ""),
                        "country" to (hospUser?.country ?: ""),
                        "pinCode" to (hospUser?.pinCode ?: ""),
                        "phoneNumber" to (hospUser?.phoneNumber ?: ""),
                        "registrationNumber" to (hospUser?.registrationNumber ?: ""),
                        "totalDoctorsCount" to docsForHosp.size,
                        "totalPatientsCount" to patsForHosp.size,
                        "approved" to (hospUser?.approved ?: true),
                        "lastActive" to System.currentTimeMillis()
                    )

                    firestore.collection("hospitals").document(hospDocId).set(hospitalDocData, SetOptions.merge()).await()

                    // 2. Sync Doctors under this Hospital
                    // Include assigned doctors or general doctor bucket if patients exist
                    val doctorsToSync = if (docsForHosp.isNotEmpty()) docsForHosp else listOf(
                        User(
                            email = "general_doctor@hospital.com",
                            name = "General Care Team",
                            role = "DOCTOR",
                            passwordHash = "",
                            clinicSpecialty = "General Medicine",
                            hospitalName = hospitalDocData["hospitalName"].toString(),
                            assignedHospitalEmail = hospKey,
                            approved = true
                        )
                    )

                    for (doc in doctorsToSync) {
                        val docDocId = safeDocId(doc.email)
                        val patientsForDoc = patientUsers.filter {
                            val assignedHosp = it.assignedHospitalEmail ?: "general_hospital"
                            val assignedDoc = it.connectedDoctorEmail ?: "general_doctor@hospital.com"
                            assignedHosp.equals(hospKey, ignoreCase = true) &&
                            (assignedDoc.equals(doc.email, ignoreCase = true) || (docsForHosp.size <= 1 && it.connectedDoctorEmail.isNullOrBlank()))
                        }

                        val doctorDocData = hashMapOf<String, Any>(
                            "doctorEmail" to doc.email,
                            "doctorName" to doc.name,
                            "clinicSpecialty" to doc.clinicSpecialty.ifEmpty { "General Physician" },
                            "hospitalEmail" to hospKey,
                            "hospitalName" to hospitalDocData["hospitalName"].toString(),
                            "phoneNumber" to (doc.phoneNumber ?: ""),
                            "licenseNumber" to (doc.licenseNumber ?: ""),
                            "connectedPatientsCount" to patientsForDoc.size,
                            "approved" to doc.approved,
                            "lastActive" to System.currentTimeMillis()
                        )

                        // Set doctor exclusively in Hospital subcollection
                        firestore.collection("hospitals").document(hospDocId)
                            .collection("doctors").document(docDocId)
                            .set(doctorDocData, SetOptions.merge()).await()

                        // 3. Sync Patients under this Doctor & Hospital
                        for (patient in patientsForDoc) {
                            val patDocId = safeDocId(patient.email)
                            val allFoodLogs: List<FoodLog> = db.foodLogDao().getLogsForPatientDirect(patient.email)
                            val allBloodSugar: List<BloodSugarLog> = db.bloodSugarDao().getLogsForPatientDirect(patient.email)
                            val allActivitySessions: List<ActivitySession> = db.activitySessionDao().getActivitySessionsForPatientDirect(patient.email)

                            val walkMins = patient.walkingTimeSeconds / 60.0
                            val runMins = patient.joggingTimeSeconds / 60.0
                            val sitMins = patient.sittingTimeSeconds / 60.0
                            val standMins = patient.standingTimeSeconds / 60.0
                            val totalActiveMins = walkMins + runMins + standMins

                            val patientDocData = hashMapOf<String, Any>(
                                "patientEmail" to patient.email,
                                "patientName" to patient.name,
                                "patientId" to (patient.patientId ?: "PAT-${patient.email.take(6).uppercase(Locale.ROOT)}"),
                                "age" to patient.age,
                                "gender" to patient.gender,
                                "bloodGroup" to (patient.bloodGroup ?: "N/A"),
                                "heightCm" to patient.heightCm,
                                "weightKg" to patient.weightKg,
                                "hospitalEmail" to hospKey,
                                "hospitalName" to hospitalDocData["hospitalName"].toString(),
                                "doctorEmail" to doc.email,
                                "doctorName" to doc.name,
                                "dailySteps" to patient.dailySteps,
                                "distanceKm" to patient.distanceKm,
                                "activityCalories" to patient.activityCalories,
                                "walkingMinutes" to walkMins,
                                "walkingSeconds" to patient.walkingTimeSeconds,
                                "runningMinutes" to runMins,
                                "runningSeconds" to patient.joggingTimeSeconds,
                                "sittingMinutes" to sitMins,
                                "sittingSeconds" to patient.sittingTimeSeconds,
                                "standingMinutes" to standMins,
                                "standingSeconds" to patient.standingTimeSeconds,
                                "totalActiveMinutes" to totalActiveMins,
                                "todayMetValue" to patient.todayMetValue,
                                "todayMetMinutes" to patient.todayMetMinutes,
                                "todayMetCategory" to patient.todayMetCategory,
                                "waterIntakeMl" to patient.waterIntakeMl,
                                "caloriesConsumed" to patient.caloriesConsumed,
                                "mealsLoggedCount" to allFoodLogs.size,
                                "approved" to patient.approved,
                                "lastSyncedAt" to System.currentTimeMillis()
                            )

                            // Document reference strictly under Hospital -> Doctor -> Patient hierarchy
                            val hierarchicalPatientRef = firestore.collection("hospitals").document(hospDocId)
                                .collection("doctors").document(docDocId)
                                .collection("patients").document(patDocId)

                            hierarchicalPatientRef.set(patientDocData, SetOptions.merge()).await()

                            // Collect all distinct dates from food logs, blood sugar logs, activity sessions, and today/yesterday
                            val dates = mutableSetOf<String>()
                            dates.add(getTodayDateString())
                            dates.add(getYesterdayDateString())
                            allFoodLogs.forEach { if (it.formattedDate.isNotBlank()) dates.add(it.formattedDate) }
                            allBloodSugar.forEach {
                                val d = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(it.timestamp))
                                dates.add(d)
                            }
                            allActivitySessions.forEach {
                                val d = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(it.timestamp))
                                dates.add(d)
                            }

                            // Write daily_records subcollections
                            for (dateStr in dates) {
                                val isToday = (dateStr == getTodayDateString())
                                val dayFood = allFoodLogs.filter { it.formattedDate == dateStr }
                                val dayBlood = allBloodSugar.filter {
                                    val d = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(it.timestamp))
                                    d == dateStr
                                }
                                val daySessions = allActivitySessions.filter {
                                    val d = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(it.timestamp))
                                    d == dateStr
                                }

                                val cal = dayFood.sumOf { it.calories }
                                val protein = dayFood.sumOf { it.protein }
                                val carbs = dayFood.sumOf { it.carbs }
                                val fat = dayFood.sumOf { it.fat }
                                val fiber = dayFood.sumOf { it.fiber }

                                val daySteps: Int
                                val dayDistance: Double
                                val dayActiveCalories: Int
                                val dayAverageMet: Double
                                val dayMetMinutes: Double
                                val dayIntensity: String
                                val dayWater: Int

                                if (daySessions.isNotEmpty()) {
                                    daySteps = daySessions.sumOf { it.steps }
                                    dayDistance = daySessions.sumOf { it.distanceKm }
                                    dayActiveCalories = daySessions.sumOf { it.caloriesBurned }
                                    val validMets = daySessions.map { it.averageMet }.filter { it > 0.0 }
                                    dayAverageMet = if (validMets.isNotEmpty()) validMets.average() else 0.0
                                    dayMetMinutes = daySessions.sumOf { it.metMinutes }
                                    dayIntensity = MetCalculator.getIntensityCategory(dayAverageMet)
                                    dayWater = if (isToday) patient.waterIntakeMl else 0
                                } else if (isToday) {
                                    daySteps = patient.dailySteps
                                    dayDistance = patient.distanceKm
                                    dayActiveCalories = patient.activityCalories
                                    dayAverageMet = patient.todayMetValue
                                    dayMetMinutes = patient.todayMetMinutes
                                    dayIntensity = patient.todayMetCategory
                                    dayWater = patient.waterIntakeMl
                                } else {
                                    daySteps = 0
                                    dayDistance = 0.0
                                    dayActiveCalories = 0
                                    dayAverageMet = 0.0
                                    dayMetMinutes = 0.0
                                    dayIntensity = "Rest / Inactive"
                                    dayWater = 0
                                }

                                val dailyRecord = hashMapOf<String, Any>(
                                    "date" to dateStr,
                                    "patientEmail" to patient.email,
                                    "patientName" to patient.name,
                                    "patientId" to (patient.patientId ?: "PAT-${patient.email.take(6).uppercase(Locale.ROOT)}"),
                                    "hospitalEmail" to hospKey,
                                    "hospitalName" to hospitalDocData["hospitalName"].toString(),
                                    "doctorEmail" to doc.email,
                                    "doctorName" to doc.name,
                                    "bloodGroup" to (patient.bloodGroup ?: "N/A"),
                                    "gender" to patient.gender,
                                    "age" to patient.age,
                                    "nutrition_summary" to hashMapOf<String, Any>(
                                        "totalCalories" to cal,
                                        "totalProteinGrams" to protein,
                                        "totalCarbsGrams" to carbs,
                                        "totalFatGrams" to fat,
                                        "totalFiberGrams" to fiber,
                                        "mealsCount" to dayFood.size,
                                        "waterIntakeMl" to dayWater,
                                        "allMeals" to dayFood.map { log ->
                                            hashMapOf<String, Any>(
                                                "mealType" to log.mealType,
                                                "foodName" to log.foodName,
                                                "quantity" to log.quantity,
                                                "unit" to log.unit,
                                                "portionDescription" to "${log.quantity} ${log.unit}",
                                                "calories" to log.calories,
                                                "proteinGrams" to log.protein,
                                                "carbsGrams" to log.carbs,
                                                "fatGrams" to log.fat,
                                                "fiberGrams" to log.fiber,
                                                "time" to log.formattedTime,
                                                "formattedDate" to log.formattedDate,
                                                "timestamp" to log.timestamp
                                            )
                                        }
                                    ),
                                    "activity_summary" to hashMapOf<String, Any>(
                                        "totalSteps" to daySteps,
                                        "walkingMinutes" to walkMins,
                                        "walkingSeconds" to patient.walkingTimeSeconds,
                                        "runningMinutes" to runMins,
                                        "runningSeconds" to patient.joggingTimeSeconds,
                                        "sittingMinutes" to sitMins,
                                        "sittingSeconds" to patient.sittingTimeSeconds,
                                        "standingMinutes" to standMins,
                                        "standingSeconds" to patient.standingTimeSeconds,
                                        "totalActiveMinutes" to totalActiveMins,
                                        "distanceKm" to dayDistance,
                                        "activityCaloriesBurned" to dayActiveCalories,
                                        "averageMETs" to dayAverageMet,
                                        "metMinutes" to dayMetMinutes,
                                        "intensityCategory" to dayIntensity,
                                        "postureBreakdown" to "Sitting: ${String.format(Locale.US, "%.1f", sitMins)}m | Standing: ${String.format(Locale.US, "%.1f", standMins)}m | Walking: ${String.format(Locale.US, "%.1f", walkMins)}m | Running: ${String.format(Locale.US, "%.1f", runMins)}m"
                                    ),
                                    "biomarkers" to hashMapOf<String, Any>(
                                        "bloodSugarReadings" to dayBlood.map { b ->
                                            hashMapOf<String, Any>(
                                                "beforeMealMgDl" to b.beforeMealMgDl,
                                                "afterMealMgDl" to b.afterMealMgDl,
                                                "notes" to b.notes,
                                                "time" to b.formattedTime,
                                                "timestamp" to b.timestamp
                                            )
                                        },
                                        "heightCm" to patient.heightCm,
                                        "weightKg" to patient.weightKg
                                    ),
                                    "syncedAt" to System.currentTimeMillis()
                                )

                                // Hierarchical daily_records subcollection write
                                hierarchicalPatientRef.collection("daily_records").document(dateStr)
                                    .set(dailyRecord, SetOptions.merge()).await()

                                // Hierarchical activities subcollection write
                                val activityData = hashMapOf<String, Any>(
                                    "date" to dateStr,
                                    "walkingMinutes" to walkMins,
                                    "walkingSeconds" to patient.walkingTimeSeconds,
                                    "runningMinutes" to runMins,
                                    "runningSeconds" to patient.joggingTimeSeconds,
                                    "sittingMinutes" to sitMins,
                                    "sittingSeconds" to patient.sittingTimeSeconds,
                                    "standingMinutes" to standMins,
                                    "standingSeconds" to patient.standingTimeSeconds,
                                    "totalActiveMinutes" to totalActiveMins,
                                    "totalSteps" to patient.dailySteps,
                                    "distanceKm" to patient.distanceKm,
                                    "activityCaloriesBurned" to patient.activityCalories,
                                    "averageMETs" to patient.todayMetValue,
                                    "metMinutes" to patient.todayMetMinutes,
                                    "intensityCategory" to patient.todayMetCategory,
                                    "timestamp" to System.currentTimeMillis()
                                )
                                hierarchicalPatientRef.collection("activities").document(dateStr)
                                    .set(activityData, SetOptions.merge()).await()
                            }

                            // Write individual meals subcollection
                            for (log in allFoodLogs) {
                                val mealData = hashMapOf<String, Any>(
                                    "id" to log.id,
                                    "foodName" to log.foodName,
                                    "mealType" to log.mealType,
                                    "calories" to log.calories,
                                    "proteinGrams" to log.protein,
                                    "carbsGrams" to log.carbs,
                                    "fatGrams" to log.fat,
                                    "fiberGrams" to log.fiber,
                                    "quantity" to log.quantity,
                                    "unit" to log.unit,
                                    "portionDescription" to "${log.quantity} ${log.unit}",
                                    "formattedDate" to log.formattedDate,
                                    "formattedTime" to log.formattedTime,
                                    "timestamp" to log.timestamp
                                )
                                val logDocId = "meal_${log.id}"
                                hierarchicalPatientRef.collection("meals").document(logDocId).set(mealData, SetOptions.merge()).await()
                            }

                            // Write individual blood sugar subcollection
                            for (sugar in allBloodSugar) {
                                val sugarData = hashMapOf<String, Any>(
                                    "id" to sugar.id,
                                    "beforeMealMgDl" to sugar.beforeMealMgDl,
                                    "afterMealMgDl" to sugar.afterMealMgDl,
                                    "notes" to sugar.notes,
                                    "formattedTime" to sugar.formattedTime,
                                    "timestamp" to sugar.timestamp
                                )
                                val sugarDocId = "sugar_${sugar.id}"
                                hierarchicalPatientRef.collection("blood_sugar").document(sugarDocId).set(sugarData, SetOptions.merge()).await()
                            }
                        }
                    }
                }

                Log.d(TAG, "Full hierarchy successfully synced to Firestore!")
                withContext(Dispatchers.Main) {
                    onProgress?.invoke("Sync complete!")
                    onComplete?.invoke(true, "Successfully synchronized Hospital -> Doctor -> Patient hierarchy and all data to Cloud Firestore!")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error syncing full hierarchy to Firestore: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    onComplete?.invoke(false, "Firestore sync failed: ${e.message}")
                }
            }
        }
    }

    /**
     * Uploads the entire day's nutrition, METs, steps, and blood sugar for a single patient into Firestore hierarchy.
     */
    fun uploadDailySummaryForPatient(
        patientEmail: String,
        dateStr: String = getTodayDateString(),
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        scope.launch {
            try {
                val db = NutriMonitorApp.database
                val user: User? = db.userDao().getUserDirect(patientEmail)
                if (user == null) {
                    withContext(Dispatchers.Main) {
                        onComplete?.invoke(false, "User not found locally")
                    }
                    return@launch
                }

                val allFoodLogs: List<FoodLog> = db.foodLogDao().getLogsForPatientDirect(patientEmail)
                val foodLogs: List<FoodLog> = allFoodLogs.filter { it.formattedDate == dateStr }

                val allBloodSugar: List<BloodSugarLog> = db.bloodSugarDao().getLogsForPatientDirect(patientEmail)
                val bloodSugarLogs: List<BloodSugarLog> = allBloodSugar.filter {
                    val logDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(it.timestamp))
                    logDate == dateStr
                }

                val totalCalories = foodLogs.sumOf { it.calories }
                val totalProtein = foodLogs.sumOf { it.protein }
                val totalCarbs = foodLogs.sumOf { it.carbs }
                val totalFat = foodLogs.sumOf { it.fat }
                val totalFiber = foodLogs.sumOf { it.fiber }

                val walkMins = user.walkingTimeSeconds / 60.0
                val runMins = user.joggingTimeSeconds / 60.0
                val sitMins = user.sittingTimeSeconds / 60.0
                val standMins = user.standingTimeSeconds / 60.0
                val totalActiveMins = walkMins + runMins + standMins

                val hospitalEmail = user.assignedHospitalEmail?.ifBlank { "general_hospital" } ?: "general_hospital"
                val doctorEmail = user.connectedDoctorEmail?.ifBlank { "general_doctor@hospital.com" } ?: "general_doctor@hospital.com"

                val safeHosp = safeDocId(hospitalEmail)
                val safeDoc = safeDocId(doctorEmail)
                val safePat = safeDocId(patientEmail)

                // 1. Build Single Daily Summary Record
                val dailyRecord = hashMapOf<String, Any>(
                    "date" to dateStr,
                    "patientEmail" to patientEmail,
                    "patientName" to user.name,
                    "patientId" to (user.patientId ?: "PAT-${user.email.take(6).uppercase(Locale.ROOT)}"),
                    "hospitalEmail" to hospitalEmail,
                    "hospitalName" to (if (user.hospitalName.isNotEmpty()) user.hospitalName else "Main Health Network"),
                    "doctorEmail" to doctorEmail,
                    "bloodGroup" to (user.bloodGroup ?: "N/A"),
                    "gender" to user.gender,
                    "age" to user.age,
                    "nutrition_summary" to hashMapOf<String, Any>(
                        "totalCalories" to totalCalories,
                        "totalProteinGrams" to totalProtein,
                        "totalCarbsGrams" to totalCarbs,
                        "totalFatGrams" to totalFat,
                        "totalFiberGrams" to totalFiber,
                        "mealsCount" to foodLogs.size,
                        "waterIntakeMl" to user.waterIntakeMl,
                        "allMeals" to foodLogs.map { log ->
                            hashMapOf<String, Any>(
                                "mealType" to log.mealType,
                                "foodName" to log.foodName,
                                "quantity" to log.quantity,
                                "unit" to log.unit,
                                "portionDescription" to "${log.quantity} ${log.unit}",
                                "calories" to log.calories,
                                "proteinGrams" to log.protein,
                                "carbsGrams" to log.carbs,
                                "fatGrams" to log.fat,
                                "fiberGrams" to log.fiber,
                                "time" to log.formattedTime,
                                "formattedDate" to log.formattedDate,
                                "timestamp" to log.timestamp
                            )
                        }
                    ),
                    "activity_summary" to hashMapOf<String, Any>(
                        "totalSteps" to user.dailySteps,
                        "walkingMinutes" to walkMins,
                        "walkingSeconds" to user.walkingTimeSeconds,
                        "runningMinutes" to runMins,
                        "runningSeconds" to user.joggingTimeSeconds,
                        "sittingMinutes" to sitMins,
                        "sittingSeconds" to user.sittingTimeSeconds,
                        "standingMinutes" to standMins,
                        "standingSeconds" to user.standingTimeSeconds,
                        "totalActiveMinutes" to totalActiveMins,
                        "distanceKm" to user.distanceKm,
                        "activityCaloriesBurned" to user.activityCalories,
                        "averageMETs" to user.todayMetValue,
                        "metMinutes" to user.todayMetMinutes,
                        "intensityCategory" to user.todayMetCategory,
                        "postureBreakdown" to "Sitting: ${String.format(Locale.US, "%.1f", sitMins)}m | Standing: ${String.format(Locale.US, "%.1f", standMins)}m | Walking: ${String.format(Locale.US, "%.1f", walkMins)}m | Running: ${String.format(Locale.US, "%.1f", runMins)}m"
                    ),
                    "biomarkers" to hashMapOf<String, Any>(
                        "bloodSugarReadings" to bloodSugarLogs.map { b ->
                            hashMapOf<String, Any>(
                                "beforeMealMgDl" to b.beforeMealMgDl,
                                "afterMealMgDl" to b.afterMealMgDl,
                                "notes" to b.notes,
                                "time" to b.formattedTime,
                                "timestamp" to b.timestamp
                            )
                        },
                        "heightCm" to user.heightCm,
                        "weightKg" to user.weightKg
                    ),
                    "syncedAt" to System.currentTimeMillis(),
                    "syncVersion" to "2.0"
                )

                // 2. Upload strictly into Hospital -> Doctor -> Patient hierarchy
                val hierarchicalPatientRef = firestore.collection("hospitals")
                    .document(safeHosp)
                    .collection("doctors")
                    .document(safeDoc)
                    .collection("patients")
                    .document(safePat)

                hierarchicalPatientRef
                    .collection("daily_records")
                    .document(dateStr)
                    .set(dailyRecord, SetOptions.merge())
                    .await()

                // Also sync activity record
                val activityData = hashMapOf<String, Any>(
                    "date" to dateStr,
                    "walkingMinutes" to walkMins,
                    "walkingSeconds" to user.walkingTimeSeconds,
                    "runningMinutes" to runMins,
                    "runningSeconds" to user.joggingTimeSeconds,
                    "sittingMinutes" to sitMins,
                    "sittingSeconds" to user.sittingTimeSeconds,
                    "standingMinutes" to standMins,
                    "standingSeconds" to user.standingTimeSeconds,
                    "totalActiveMinutes" to totalActiveMins,
                    "totalSteps" to user.dailySteps,
                    "distanceKm" to user.distanceKm,
                    "activityCaloriesBurned" to user.activityCalories,
                    "averageMETs" to user.todayMetValue,
                    "metMinutes" to user.todayMetMinutes,
                    "intensityCategory" to user.todayMetCategory,
                    "timestamp" to System.currentTimeMillis()
                )
                hierarchicalPatientRef.collection("activities").document(dateStr)
                    .set(activityData, SetOptions.merge()).await()

                // Also sync individual meals to subcollection under hierarchy
                for (log in foodLogs) {
                    val mealData = hashMapOf<String, Any>(
                        "id" to log.id,
                        "foodName" to log.foodName,
                        "mealType" to log.mealType,
                        "calories" to log.calories,
                        "proteinGrams" to log.protein,
                        "carbsGrams" to log.carbs,
                        "fatGrams" to log.fat,
                        "fiberGrams" to log.fiber,
                        "quantity" to log.quantity,
                        "unit" to log.unit,
                        "portionDescription" to "${log.quantity} ${log.unit}",
                        "formattedDate" to log.formattedDate,
                        "formattedTime" to log.formattedTime,
                        "timestamp" to log.timestamp
                    )
                    hierarchicalPatientRef.collection("meals").document("meal_${log.id}")
                        .set(mealData, SetOptions.merge()).await()
                }

                // Also sync individual blood sugar logs to subcollection under hierarchy
                for (sugar in bloodSugarLogs) {
                    val sugarData = hashMapOf<String, Any>(
                        "id" to sugar.id,
                        "beforeMealMgDl" to sugar.beforeMealMgDl,
                        "afterMealMgDl" to sugar.afterMealMgDl,
                        "notes" to sugar.notes,
                        "formattedTime" to sugar.formattedTime,
                        "timestamp" to sugar.timestamp
                    )
                    hierarchicalPatientRef.collection("blood_sugar").document("sugar_${sugar.id}")
                        .set(sugarData, SetOptions.merge()).await()
                }

                val hospitalMeta = hashMapOf<String, Any>(
                    "hospitalEmail" to hospitalEmail,
                    "hospitalName" to (if (user.hospitalName.isNotEmpty()) user.hospitalName else "Main Health Network"),
                    "lastActive" to System.currentTimeMillis()
                )
                firestore.collection("hospitals").document(safeHosp).set(hospitalMeta, SetOptions.merge()).await()

                val doctorMeta = hashMapOf<String, Any>(
                    "doctorEmail" to doctorEmail,
                    "hospitalEmail" to hospitalEmail,
                    "lastActive" to System.currentTimeMillis()
                )
                firestore.collection("hospitals").document(safeHosp)
                    .collection("doctors").document(safeDoc).set(doctorMeta, SetOptions.merge()).await()

                val patientMeta = hashMapOf<String, Any>(
                    "patientEmail" to patientEmail,
                    "patientName" to user.name,
                    "patientId" to (user.patientId ?: "PAT-${user.email.take(6).uppercase(Locale.ROOT)}"),
                    "doctorEmail" to doctorEmail,
                    "hospitalEmail" to hospitalEmail,
                    "dailySteps" to user.dailySteps,
                    "distanceKm" to user.distanceKm,
                    "activityCalories" to user.activityCalories,
                    "walkingMinutes" to walkMins,
                    "walkingSeconds" to user.walkingTimeSeconds,
                    "runningMinutes" to runMins,
                    "runningSeconds" to user.joggingTimeSeconds,
                    "sittingMinutes" to sitMins,
                    "sittingSeconds" to user.sittingTimeSeconds,
                    "standingMinutes" to standMins,
                    "standingSeconds" to user.standingTimeSeconds,
                    "totalActiveMinutes" to totalActiveMins,
                    "todayMetValue" to user.todayMetValue,
                    "todayMetMinutes" to user.todayMetMinutes,
                    "todayMetCategory" to user.todayMetCategory,
                    "waterIntakeMl" to user.waterIntakeMl,
                    "caloriesConsumed" to user.caloriesConsumed,
                    "mealsLoggedCount" to foodLogs.size,
                    "lastActive" to System.currentTimeMillis()
                )
                hierarchicalPatientRef.set(patientMeta, SetOptions.merge()).await()

                Log.d(TAG, "Successfully written single daily summary to Firestore for $patientEmail on $dateStr")
                withContext(Dispatchers.Main) {
                    onComplete?.invoke(true, "Daily summary written successfully for $dateStr")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error writing daily summary to Firestore: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    onComplete?.invoke(false, e.message ?: "Firestore error")
                }
            }
        }
    }

    /**
     * SUPER ADMIN: Fetches date range records, creates a complete ZIP archive with:
     * - Summary_All_Days.csv
     * - daily_details/ (JSON files)
     * - Patient_Doctor_Info.txt
     */
    fun exportDateRangeZip(
        context: Context,
        hospitalEmail: String?,
        doctorEmail: String?,
        patientEmail: String?,
        startDate: String,
        endDate: String,
        onProgress: (String) -> Unit,
        onComplete: (File?, String?) -> Unit
    ) {
        scope.launch {
            try {
                withContext(Dispatchers.Main) { onProgress("Fetching date-range records from database...") }

                val db = NutriMonitorApp.database
                val allUsers: List<User> = db.userDao().getAllUsersDirect()
                val targetPatients: List<User> = if (!patientEmail.isNullOrBlank() && patientEmail != "ALL") {
                    allUsers.filter { it.email.equals(patientEmail, ignoreCase = true) }
                } else if (!doctorEmail.isNullOrBlank() && doctorEmail != "ALL") {
                    allUsers.filter { it.role == "PATIENT" && (it.connectedDoctorEmail?.equals(doctorEmail, ignoreCase = true) == true) }
                } else if (!hospitalEmail.isNullOrBlank() && hospitalEmail != "ALL") {
                    allUsers.filter { it.role == "PATIENT" && (it.assignedHospitalEmail?.equals(hospitalEmail, ignoreCase = true) == true) }
                } else {
                    allUsers.filter { it.role == "PATIENT" }
                }

                if (targetPatients.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        onComplete(null, "No matching patients found for the specified filters.")
                    }
                    return@launch
                }

                withContext(Dispatchers.Main) { onProgress("Aggregating ${targetPatients.size} patients from $startDate to $endDate...") }

                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val exportSubDir = File(exportDir, "NutriMonitor_Export_${System.currentTimeMillis()}").apply { mkdirs() }
                val jsonDetailsDir = File(exportSubDir, "daily_details").apply { mkdirs() }

                val csvFile = File(exportSubDir, "Summary_All_Days.csv")
                val csvWriter = BufferedWriter(FileWriter(csvFile))
                
                csvWriter.write("Date,Patient Name,Patient Email,Patient ID,Blood Group,Hospital,Doctor,Total Calories (kcal),Protein (g),Carbs (g),Fats (g),Fiber (g),Water (ml),Total Steps,Distance (km),Active Calories (kcal),Average METs,MET Minutes,Intensity,Fasting Blood Sugar (mg/dL),Post-Meal Blood Sugar (mg/dL),Weight (kg),Height (cm),Meals Count\n")

                val datesList = getDatesBetween(startDate, endDate)
                var totalRecordsExported = 0

                val todayDateString = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

                for (patient in targetPatients) {
                    val allFoodLogs: List<FoodLog> = db.foodLogDao().getLogsForPatientDirect(patient.email)
                    val allBloodSugar: List<BloodSugarLog> = db.bloodSugarDao().getLogsForPatientDirect(patient.email)
                    val allActivitySessions: List<ActivitySession> = db.activitySessionDao().getActivitySessionsForPatientDirect(patient.email)

                    for (dateStr in datesList) {
                        val isToday = (dateStr == todayDateString)

                        val dayFood = allFoodLogs.filter { it.formattedDate == dateStr }
                        val dayBlood = allBloodSugar.filter {
                            val d = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(it.timestamp))
                            d == dateStr
                        }
                        val daySessions = allActivitySessions.filter {
                            val d = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(it.timestamp))
                            d == dateStr
                        }

                        val cal = dayFood.sumOf { it.calories }
                        val protein = dayFood.sumOf { it.protein }
                        val carbs = dayFood.sumOf { it.carbs }
                        val fat = dayFood.sumOf { it.fat }
                        val fiber = dayFood.sumOf { it.fiber }

                        val fastingSugar = dayBlood.firstOrNull { it.beforeMealMgDl > 0 }?.beforeMealMgDl?.toString() ?: "N/A"
                        val postSugar = dayBlood.firstOrNull { it.afterMealMgDl > 0 }?.afterMealMgDl?.toString() ?: "N/A"

                        val hospDisplay = if (patient.hospitalName.isNotEmpty()) patient.hospitalName else (patient.assignedHospitalEmail ?: "Main Health Network")

                        // Date-isolated activity and MET calculations
                        val daySteps: Int
                        val dayDistance: Double
                        val dayActiveCalories: Int
                        val dayAverageMet: Double
                        val dayMetMinutes: Double
                        val dayIntensity: String
                        val dayWater: Int

                        if (daySessions.isNotEmpty()) {
                            daySteps = daySessions.sumOf { it.steps }
                            dayDistance = daySessions.sumOf { it.distanceKm }
                            dayActiveCalories = daySessions.sumOf { it.caloriesBurned }
                            val validMets = daySessions.map { it.averageMet }.filter { it > 0.0 }
                            dayAverageMet = if (validMets.isNotEmpty()) validMets.average() else 0.0
                            dayMetMinutes = daySessions.sumOf { it.metMinutes }
                            dayIntensity = MetCalculator.getIntensityCategory(dayAverageMet)
                            dayWater = if (isToday) patient.waterIntakeMl else 0
                        } else if (isToday) {
                            // If today, use live recorded activity on the user object
                            daySteps = patient.dailySteps
                            dayDistance = patient.distanceKm
                            dayActiveCalories = patient.activityCalories
                            dayAverageMet = patient.todayMetValue
                            dayMetMinutes = patient.todayMetMinutes
                            dayIntensity = patient.todayMetCategory
                            dayWater = patient.waterIntakeMl
                        } else {
                            // Past/future dates with no sessions recorded must strictly be 0.
                            // Never leak today's counters onto other dates!
                            daySteps = 0
                            dayDistance = 0.0
                            dayActiveCalories = 0
                            dayAverageMet = 0.0
                            dayMetMinutes = 0.0
                            dayIntensity = "Rest / Inactive"
                            dayWater = 0
                        }

                        val line = listOf(
                            escapeCsv(dateStr),
                            escapeCsv(patient.name),
                            escapeCsv(patient.email),
                            escapeCsv(patient.patientId ?: "PAT-${patient.email.take(6).uppercase(Locale.ROOT)}"),
                            escapeCsv(patient.bloodGroup ?: "N/A"),
                            escapeCsv(hospDisplay),
                            escapeCsv(patient.connectedDoctorEmail ?: "Unassigned"),
                            String.format(Locale.US, "%.1f", cal),
                            String.format(Locale.US, "%.1f", protein),
                            String.format(Locale.US, "%.1f", carbs),
                            String.format(Locale.US, "%.1f", fat),
                            String.format(Locale.US, "%.1f", fiber),
                            dayWater.toString(),
                            daySteps.toString(),
                            String.format(Locale.US, "%.2f", dayDistance),
                            dayActiveCalories.toString(),
                            String.format(Locale.US, "%.2f", dayAverageMet),
                            String.format(Locale.US, "%.1f", dayMetMinutes),
                            escapeCsv(dayIntensity),
                            escapeCsv(fastingSugar),
                            escapeCsv(postSugar),
                            patient.weightKg.toString(),
                            patient.heightCm.toString(),
                            dayFood.size.toString()
                        ).joinToString(",")

                        csvWriter.write(line + "\n")
                        totalRecordsExported++

                        val dayJson = JSONObject().apply {
                            put("date", dateStr)
                            put("patientEmail", patient.email)
                            put("patientName", patient.name)
                            put("patientId", patient.patientId ?: "PAT-${patient.email.take(6).uppercase(Locale.ROOT)}")
                            put("hospital", patient.assignedHospitalEmail ?: "N/A")
                            put("doctor", patient.connectedDoctorEmail ?: "N/A")
                            put("totalCalories", cal)
                            put("proteinGrams", protein)
                            put("carbsGrams", carbs)
                            put("fatsGrams", fat)
                            put("fiberGrams", fiber)
                            put("waterMl", dayWater)
                            put("dailySteps", daySteps)
                            put("distanceKm", dayDistance)
                            put("activityCalories", dayActiveCalories)
                            put("averageMETs", dayAverageMet)
                            put("metMinutes", dayMetMinutes)
                            put("metCategory", dayIntensity)

                            val mealsArray = JSONArray()
                            dayFood.forEach { f ->
                                val mealObj = JSONObject().apply {
                                    put("mealType", f.mealType)
                                    put("foodName", f.foodName)
                                    put("quantity", f.quantity)
                                    put("unit", f.unit)
                                    put("calories", f.calories)
                                    put("protein", f.protein)
                                    put("carbs", f.carbs)
                                    put("fat", f.fat)
                                    put("fiber", f.fiber)
                                    put("time", f.formattedTime)
                                }
                                mealsArray.put(mealObj)
                            }
                            put("meals", mealsArray)

                            val bloodArray = JSONArray()
                            dayBlood.forEach { b ->
                                val bObj = JSONObject().apply {
                                    put("beforeMealMgDl", b.beforeMealMgDl.toDouble())
                                    put("afterMealMgDl", b.afterMealMgDl.toDouble())
                                    put("notes", b.notes)
                                    put("time", b.formattedTime)
                                }
                                bloodArray.put(bObj)
                            }
                            put("bloodSugarLogs", bloodArray)
                        }

                        val safeEmailPrefix = safeDocId(patient.email).take(15)
                        val jsonFile = File(jsonDetailsDir, "${dateStr}_${safeEmailPrefix}.json")
                        jsonFile.writeText(dayJson.toString(2))
                    }
                }

                csvWriter.flush()
                csvWriter.close()

                val infoFile = File(exportSubDir, "Patient_Doctor_Info.txt")
                val infoText = StringBuilder().apply {
                    appendLine("=================================================================")
                    appendLine("       NUTRIMONITOR ENTERPRISE HEALTHCARE AUDIT ARCHIVE          ")
                    appendLine("=================================================================")
                    appendLine("Export Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}")
                    appendLine("Date Filter Range: $startDate to $endDate")
                    appendLine("Hospital Filter: ${hospitalEmail ?: "ALL"}")
                    appendLine("Doctor Filter: ${doctorEmail ?: "ALL"}")
                    appendLine("Patient Filter: ${patientEmail ?: "ALL"}")
                    appendLine("Total Patients Included: ${targetPatients.size}")
                    appendLine("Total Daily Records: $totalRecordsExported")
                    appendLine("-----------------------------------------------------------------")
                    appendLine("PATIENT DETAILS:")
                    targetPatients.forEachIndexed { i, p ->
                        appendLine("${i + 1}. ${p.name} (${p.email}) | Doctor: ${p.connectedDoctorEmail ?: "N/A"} | Hospital: ${p.assignedHospitalEmail ?: "N/A"}")
                    }
                    appendLine("=================================================================")
                }.toString()
                infoFile.writeText(infoText)

                withContext(Dispatchers.Main) { onProgress("Compressing files into ZIP archive...") }

                val zipFileName = "NutriMonitor_Export_${startDate}_to_${endDate}.zip"
                val zipFile = File(exportDir, zipFileName)
                if (zipFile.exists()) zipFile.delete()

                ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                    zipFolderRecursive(exportSubDir, exportSubDir, zos)
                }

                exportSubDir.deleteRecursively()

                withContext(Dispatchers.Main) {
                    onProgress("Export completed!")
                    onComplete(zipFile, null)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generating ZIP export: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    onComplete(null, e.message ?: "Failed to generate ZIP archive")
                }
            }
        }
    }

    private fun zipFolderRecursive(rootDir: File, currentFile: File, zos: ZipOutputStream) {
        val files = currentFile.listFiles() ?: return
        val buffer = ByteArray(4096)
        for (file in files) {
            if (file.isDirectory) {
                zipFolderRecursive(rootDir, file, zos)
            } else {
                val relativePath = rootDir.toURI().relativize(file.toURI()).path
                val entry = ZipEntry(relativePath)
                zos.putNextEntry(entry)
                FileInputStream(file).use { fis ->
                    var bytesRead: Int
                    while (fis.read(buffer).also { bytesRead = it } != -1) {
                        zos.write(buffer, 0, bytesRead)
                    }
                }
                zos.closeEntry()
            }
        }
    }

    private fun getDatesBetween(startDateStr: String, endDateStr: String): List<String> {
        val dates = mutableListOf<String>()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        try {
            val start = sdf.parse(startDateStr) ?: return listOf(startDateStr)
            val end = sdf.parse(endDateStr) ?: return listOf(startDateStr)

            val cal = Calendar.getInstance().apply { time = start }
            val endCal = Calendar.getInstance().apply { time = end }

            while (!cal.after(endCal)) {
                dates.add(sdf.format(cal.time))
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
        } catch (e: Exception) {
            dates.add(startDateStr)
        }
        return if (dates.isEmpty()) listOf(startDateStr) else dates
    }

    private fun escapeCsv(text: String): String {
        return if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            "\"" + text.replace("\"", "\"\"") + "\""
        } else {
            text
        }
    }

    /**
     * Share ZIP archive directly using Android system share intent
     */
    fun shareZipFile(context: Context, zipFile: File) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                zipFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "NutriMonitor Health Data Export (${zipFile.name})")
                putExtra(Intent.EXTRA_TEXT, "Attached is the comprehensive NutriMonitor health, nutrition, METs, and activity export archive.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(Intent.createChooser(shareIntent, "Save or Share ZIP Archive").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (e: Exception) {
            Log.e(TAG, "Error sharing ZIP file: ${e.message}", e)
        }
    }
}
