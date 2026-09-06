package com.example.data.repository

import com.example.data.local.CallDao
import com.example.data.local.FoodLogDao
import com.example.data.local.MessageDao
import com.example.data.local.UserDao
import com.example.data.model.CallSession
import com.example.data.model.ChatMessage
import com.example.data.model.FoodLog
import com.example.data.model.BloodSugarLog

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await
import android.util.Log
import com.example.data.model.User
import kotlinx.coroutines.flow.Flow

class AppRepository(
    private val userDao: UserDao,
    private val foodLogDao: FoodLogDao,
    private val messageDao: MessageDao,
    val callDao: CallDao,
    private val adminRequestDao: com.example.data.local.AdminRequestDao,
    private val activitySessionDao: com.example.data.local.ActivitySessionDao,
    val reminderDao: com.example.data.local.ReminderDao,
    private val nutritionDao: com.example.data.local.NutritionDao,
    private val healthMetricDao: com.example.data.local.HealthMetricDao,
    private val bloodSugarDao: com.example.data.local.BloodSugarDao
) {
    private fun getFirebaseDb(): DatabaseReference {
        return try {
            val dbUrl = com.example.BuildConfig.FIREBASE_DB_URL
            if (dbUrl.isNotBlank()) {
                FirebaseDatabase.getInstance(dbUrl).reference
            } else {
                FirebaseDatabase.getInstance("https://nutrimonitor-32e11-default-rtdb.asia-southeast1.firebasedatabase.app").reference
            }
        } catch (e: Exception) {
            try {
                FirebaseDatabase.getInstance().reference
            } catch (ex: Exception) {
                FirebaseDatabase.getInstance("https://nutrimonitor-32e11-default-rtdb.asia-southeast1.firebasedatabase.app").reference
            }
        }
    }
    // AppRepository.kt
    // Nutrition
    fun getAllNutritionItems(): Flow<List<com.example.data.model.NutritionItem>> = nutritionDao.getAllItems()
    suspend fun getNutritionItem(name: String): com.example.data.model.NutritionItem? = nutritionDao.getItemDirect(name)
    suspend fun addNutritionItem(item: com.example.data.model.NutritionItem) { nutritionDao.insertItem(item) }
    // Health Metrics
    fun getHealthMetrics(email: String): Flow<List<com.example.data.model.HealthMetric>> = healthMetricDao.getMetricsForPatient(email)
    suspend fun addHealthMetric(metric: com.example.data.model.HealthMetric) { healthMetricDao.insertMetric(metric) }

    // Blood Sugar Logs
    fun getBloodSugarLogs(email: String): Flow<List<com.example.data.model.BloodSugarLog>> = bloodSugarDao.getLogsForPatient(email)
    fun getAllBloodSugarLogs(): Flow<List<com.example.data.model.BloodSugarLog>> = bloodSugarDao.getAllLogs()
    suspend fun saveBloodSugarLog(log: com.example.data.model.BloodSugarLog) { 
        bloodSugarDao.insertLog(log)
        // Live updates synced via RTDB/WebSocket; Firestore archiving is managed nightly at 11 PM or by Admin
    }

    // Activity Sessions
    fun getActivitySessions(email: String): Flow<List<com.example.data.model.ActivitySession>> = activitySessionDao.getActivitySessionsForPatient(email)
    
    suspend fun saveActivitySession(session: com.example.data.model.ActivitySession) {
        activitySessionDao.insertActivitySession(session)
        com.example.util.WebSocketSyncManager.transmitActivitySync(session)
        // Live updates synced via RTDB/WebSocket; Firestore archiving is managed nightly at 11 PM or by Admin
    }

    // Check/create admin user and test accounts at start
    suspend fun ensureDefaultAdmin() {
        val prefs = com.example.NutriMonitorApp.instance.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
        val defaultAdminEmail = "uditsatija2018@gmail.com"
        
        // Clean up old prefs if they had old admin
        if (prefs.getString("current_admin_email", null)?.lowercase(java.util.Locale.ROOT) == "kthvthvinay@gmail.com") {
            prefs.edit().putString("current_admin_email", defaultAdminEmail).apply()
        }

        // Check cloud Firebase for transferred super admin if not yet known locally
        try {
            val db = getFirebaseDb()
            val adminConfigSnap = db.child("system_config").child("active_super_admin").get().await()
            if (adminConfigSnap.exists()) {
                val cloudAdminEmail = adminConfigSnap.child("email").getValue(String::class.java)?.trim()?.lowercase(java.util.Locale.ROOT)
                if (cloudAdminEmail == null || cloudAdminEmail == "kthvthvinay@gmail.com" || cloudAdminEmail.isBlank()) {
                    // Force replace old admin with new admin in cloud
                    val sanitizedKey = defaultAdminEmail.replace(".", "_")
                    val defaultAdminObj = User(
                        email = defaultAdminEmail,
                        name = "Super Admin",
                        role = "ADMIN",
                        passwordHash = "password",
                        approved = true,
                        isSuspended = false
                    )
                    db.child("admins").child(sanitizedKey).setValue(defaultAdminObj)
                    db.child("system_config").child("active_super_admin").setValue(
                        mapOf(
                            "email" to defaultAdminEmail,
                            "passwordHash" to "password"
                        )
                    )
                    db.child("admins").child("kthvthvinay@gmail_com").removeValue()
                    db.child("admins").child("kthvthvinay_gmail_com").removeValue()
                    prefs.edit()
                        .putBoolean("admin_access_transferred", true)
                        .putString("current_admin_email", defaultAdminEmail)
                        .apply()
                } else {
                    prefs.edit()
                        .putBoolean("admin_access_transferred", true)
                        .putString("current_admin_email", cloudAdminEmail)
                        .apply()
                }
            } else {
                // Initialize default super admin in cloud
                val sanitizedKey = defaultAdminEmail.replace(".", "_")
                val defaultAdminObj = User(
                    email = defaultAdminEmail,
                    name = "Super Admin",
                    role = "ADMIN",
                    passwordHash = "password",
                    approved = true,
                    isSuspended = false
                )
                db.child("admins").child(sanitizedKey).setValue(defaultAdminObj)
                db.child("system_config").child("active_super_admin").setValue(
                    mapOf(
                        "email" to defaultAdminEmail,
                        "passwordHash" to "password"
                    )
                )
                // Clean up old admin in cloud
                db.child("admins").child("kthvthvinay@gmail_com").removeValue()
                db.child("admins").child("kthvthvinay_gmail_com").removeValue()
            }
        } catch (e: Exception) {
            Log.d("AppRepository", "ensureDefaultAdmin cloud check: ${e.message}")
        }

        var currentAdminEmail = prefs.getString("current_admin_email", defaultAdminEmail)?.trim()?.lowercase(java.util.Locale.ROOT) ?: defaultAdminEmail
        if (currentAdminEmail == "kthvthvinay@gmail.com") {
            currentAdminEmail = defaultAdminEmail
            prefs.edit().putString("current_admin_email", defaultAdminEmail).apply()
        }
        
        // Clean up any stale admin accounts (like old admin kthvthvinay@gmail.com)
        val allUsers = userDao.getAllUsersDirect()
        for (u in allUsers) {
            val uEmailLower = u.email.lowercase(java.util.Locale.ROOT)
            if (u.role == "ADMIN" && uEmailLower != currentAdminEmail) {
                userDao.deleteUser(u.email)
            }
            if (uEmailLower == "kthvthvinay@gmail.com") {
                userDao.deleteUser(u.email)
            }
        }
        
        // Ensure the active admin user exists locally
        val existingAdmin = userDao.getUserDirect(currentAdminEmail)
        if (existingAdmin == null) {
            val activeAdmin = User(
                email = currentAdminEmail,
                name = "Super Admin",
                role = "ADMIN",
                passwordHash = "password",
                approved = true,
                isSuspended = false
            )
            userDao.insertUser(activeAdmin)
        }

        // Register default admin in Firebase Auth in background so it appears in Firebase Auth Console
        try {
            val auth = FirebaseAuth.getInstance()
            auth.createUserWithEmailAndPassword(currentAdminEmail, "password")
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Log.d("FirebaseAudit", "Created Super Admin in Firebase Auth: $currentAdminEmail")
                    } else {
                        Log.d("FirebaseAudit", "Firebase Auth note: ${task.exception?.message}")
                    }
                }
        } catch (e: Throwable) {
            Log.w("FirebaseAudit", "Firebase Auth init error: ${e.message}")
        }

        val existingHospital = userDao.getUserDirect("abchospital@gmail.com")
        if (existingHospital == null) {
            val defaultHospital = User(
                email = "abchospital@gmail.com",
                name = "ABC Hospital",
                role = "HOSPITAL",
                passwordHash = "password",
                approved = true,
                isSuspended = false
            )
            userDao.insertUser(defaultHospital)
        }

        val existingDoctor = userDao.getUserDirect("doctor@gmail.com")
        if (existingDoctor == null) {
            val defaultDoctor = User(
                email = "doctor@gmail.com",
                name = "Dr. Sharma",
                role = "DOCTOR",
                passwordHash = "password",
                clinicSpecialty = "General Medicine",
                hospitalName = "ABC Hospital",
                assignedHospitalEmail = "abchospital@gmail.com",
                approved = true,
                isSuspended = false
            )
            userDao.insertUser(defaultDoctor)
        }

        val existingPatient = userDao.getUserDirect("patient@gmail.com")
        if (existingPatient == null) {
            val defaultPatient = User(
                email = "patient@gmail.com",
                name = "Patient A",
                role = "PATIENT",
                passwordHash = "password",
                patientId = "PAT100001",
                bloodGroup = "O+",
                hospitalName = "ABC Hospital",
                assignedHospitalEmail = "abchospital@gmail.com",
                connectedDoctorEmail = "doctor@gmail.com",
                approved = true,
                isSuspended = false,
                heightCm = 170f,
                weightKg = 65f,
                age = 28,
                gender = "Female",
                dailySteps = 0,
                distanceKm = 0.0,
                activityCalories = 0,
                walkingTimeSeconds = 0,
                joggingTimeSeconds = 0,
                sittingTimeSeconds = 0,
                standingTimeSeconds = 0,
                caloriesConsumed = 0,
                waterIntakeMl = 0,
                mealsLoggedCount = 0
            )
            userDao.insertUser(defaultPatient)
        }

        // Seed initial rich food logs if none exist for default patient
        val existingFoods = foodLogDao.getLogsForPatientDirect("patient@gmail.com")
        if (existingFoods.isEmpty()) {
            val now = System.currentTimeMillis()
            val food1 = FoodLog(
                patientEmail = "patient@gmail.com",
                foodName = "Boiled Eggs (2)",
                quantity = 2.0,
                unit = "eggs",
                calories = 155.0,
                protein = 13.0,
                carbs = 1.1,
                fat = 10.6,
                fiber = 0.0,
                mealType = "Breakfast",
                timestamp = now - (6 * 3600 * 1000L)
            )
            val food2 = FoodLog(
                patientEmail = "patient@gmail.com",
                foodName = "Rolled Oatmeal with Almonds",
                quantity = 150.0,
                unit = "grams",
                calories = 340.0,
                protein = 11.5,
                carbs = 54.0,
                fat = 9.2,
                fiber = 7.5,
                mealType = "Breakfast",
                timestamp = now - (5 * 3600 * 1000L)
            )
            val food3 = FoodLog(
                patientEmail = "patient@gmail.com",
                foodName = "Brown Rice & Grilled Chicken Breast",
                quantity = 250.0,
                unit = "grams",
                calories = 520.0,
                protein = 46.0,
                carbs = 58.0,
                fat = 8.5,
                fiber = 4.2,
                mealType = "Lunch",
                timestamp = now - (2 * 3600 * 1000L)
            )
            val food4 = FoodLog(
                patientEmail = "patient@gmail.com",
                foodName = "Greek Yogurt with Mixed Berries",
                quantity = 180.0,
                unit = "grams",
                calories = 185.0,
                protein = 16.0,
                carbs = 18.0,
                fat = 3.5,
                fiber = 3.0,
                mealType = "Snack",
                timestamp = now - (1 * 3600 * 1000L)
            )
            foodLogDao.insertLog(food1)
            foodLogDao.insertLog(food2)
            foodLogDao.insertLog(food3)
            foodLogDao.insertLog(food4)
        }

        // Seed initial blood sugar logs if none exist
        val existingSugar = bloodSugarDao.getLogsForPatientDirect("patient@gmail.com")
        if (existingSugar.isEmpty()) {
            val now = System.currentTimeMillis()
            bloodSugarDao.insertLog(
                BloodSugarLog(
                    patientEmail = "patient@gmail.com",
                    beforeMealMgDl = 95f,
                    afterMealMgDl = 135f,
                    notes = "Fasting & 2hr Post-Breakfast check",
                    timestamp = now - (4 * 3600 * 1000L)
                )
            )
        }
    }

    // Admin Requests (Doctor support queries)
    fun getAllAdminRequests(): Flow<List<com.example.data.model.AdminRequest>> = adminRequestDao.getAllAdminRequests()
    suspend fun addAdminRequest(request: com.example.data.model.AdminRequest) {
        adminRequestDao.insertAdminRequest(request)
        // Note: the request ID might be auto-generated, so we need to sync it. 
        // For simplicity we'll let it sync with default ID or fetch the latest if it's 0.
        com.example.util.WebSocketSyncManager.transmitAdminRequestSync(request)
    }
    suspend fun updateAdminRequestStatus(id: Long, status: String) {
        adminRequestDao.updateRequestStatus(id, status)
        val request = adminRequestDao.getAdminRequestDirect(id)
        if (request != null) {
            com.example.util.WebSocketSyncManager.transmitAdminRequestSync(request)
        }
    }
    suspend fun deleteAdminRequest(id: Long) {
        adminRequestDao.deleteAdminRequest(id)
        com.example.util.WebSocketSyncManager.transmitAdminRequestDelete(id)
    }


    // Auth methods
    suspend fun login(email: String, passwordHash: String): User? {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || passwordHash.isBlank()) {
            return null
        }
        val cleanLower = cleanEmail.lowercase(java.util.Locale.ROOT)
        val prefs = com.example.NutriMonitorApp.instance.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
        var currentAdminEmail = prefs.getString("current_admin_email", "uditsatija2018@gmail.com")?.trim()?.lowercase(java.util.Locale.ROOT) ?: "uditsatija2018@gmail.com"
        if (currentAdminEmail == "kthvthvinay@gmail.com") {
            currentAdminEmail = "uditsatija2018@gmail.com"
            prefs.edit().putString("current_admin_email", "uditsatija2018@gmail.com").apply()
        }

        // STRICT SECURITY: If old revoked admin email is attempted, immediately block, purge from DB, and reject
        if (cleanLower == "kthvthvinay@gmail.com") {
            Log.w("FirebaseAudit", "Revoked admin account kthvthvinay@gmail.com attempted login - strictly blocked.")
            userDao.deleteUser("kthvthvinay@gmail.com")
            return null
        }

        var firebaseUid: String? = null
        try {
            val auth = FirebaseAuth.getInstance()
            try {
                val authResult = auth.signInWithEmailAndPassword(cleanEmail, passwordHash).await()
                firebaseUid = authResult.user?.uid
                Log.d("FirebaseAudit", "Firebase Login Success with UID: $firebaseUid")
            } catch (e: Exception) {
                Log.d("FirebaseAudit", "Firebase Sign-In exception: ${e.message}. Attempting create in Firebase Auth.")
                try {
                    val createResult = auth.createUserWithEmailAndPassword(cleanEmail, passwordHash).await()
                    firebaseUid = createResult.user?.uid
                    Log.d("FirebaseAudit", "Registered in Firebase Auth on login. UID: $firebaseUid")
                } catch (ce: Exception) {
                    Log.d("FirebaseAudit", "Firebase Auth create on login note: ${ce.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("FirebaseAudit", "Firebase Login Failed: ${e.message}", e)
        }
        
        var user = userDao.getUserDirect(cleanLower)
            ?: userDao.getUserDirect(cleanEmail)

        // If this is the active Super Admin and not yet in local database, immediately insert it
        if (user == null && (cleanLower == currentAdminEmail || cleanLower == "uditsatija2018@gmail.com")) {
            val adminUser = User(
                email = cleanLower,
                name = "Super Admin",
                role = "ADMIN",
                passwordHash = passwordHash,
                approved = true,
                isSuspended = false
            )
            userDao.insertUser(adminUser)
            user = adminUser
        }

        // If not found locally on this device, pull the user's profile from Firebase Realtime Database
        if (user == null) {
            try {
                val db = getFirebaseDb()
                
                // Helper lambda to parse user snapshot into User model
                fun parseSnapshotToUser(snapshot: com.google.firebase.database.DataSnapshot?): User? {
                    if (snapshot == null || !snapshot.exists()) return null
                    try {
                        val directUser = snapshot.getValue(User::class.java)
                        if (directUser != null && directUser.email.isNotBlank()) {
                            return directUser
                        }
                    } catch (e: Exception) {
                        Log.d("FirebaseAudit", "Direct User mapping skipped: ${e.message}")
                    }
                    
                    val emailVal = snapshot.child("email").getValue(String::class.java)
                        ?: snapshot.child("email").value?.toString() ?: cleanEmail
                    val nameVal = snapshot.child("name").getValue(String::class.java)
                        ?: snapshot.child("name").value?.toString() ?: ""
                    val roleVal = snapshot.child("role").getValue(String::class.java)
                        ?: snapshot.child("role").value?.toString() ?: "PATIENT"
                    val pwVal = snapshot.child("passwordHash").getValue(String::class.java)
                        ?: snapshot.child("passwordHash").value?.toString() ?: passwordHash
                    val clinicVal = snapshot.child("clinicSpecialty").getValue(String::class.java)
                        ?: snapshot.child("clinicSpecialty").value?.toString() ?: ""
                    val hospVal = snapshot.child("hospitalName").getValue(String::class.java)
                        ?: snapshot.child("hospitalName").value?.toString() ?: ""
                    val approvedVal = snapshot.child("approved").getValue(Boolean::class.java) ?: true
                    val suspendedVal = snapshot.child("isSuspended").getValue(Boolean::class.java) ?: false
                    val connectedDoc = snapshot.child("connectedDoctorEmail").getValue(String::class.java)
                        ?: snapshot.child("connectedDoctorEmail").value?.toString()
                    val langPref = snapshot.child("languagePref").getValue(String::class.java)
                        ?: snapshot.child("languagePref").value?.toString() ?: "en"
                    val patientIdVal = snapshot.child("patientId").getValue(String::class.java)
                        ?: snapshot.child("patientId").value?.toString()
                    val bloodGroupVal = snapshot.child("bloodGroup").getValue(String::class.java)
                        ?: snapshot.child("bloodGroup").value?.toString()
                    val assignedHosp = snapshot.child("assignedHospitalEmail").getValue(String::class.java)
                        ?: snapshot.child("assignedHospitalEmail").value?.toString()
                    val phoneVal = snapshot.child("phoneNumber").getValue(String::class.java)
                        ?: snapshot.child("phoneNumber").value?.toString()
                    val cityVal = snapshot.child("city").getValue(String::class.java)
                        ?: snapshot.child("city").value?.toString()

                    return User(
                        email = emailVal,
                        name = nameVal,
                        role = roleVal,
                        passwordHash = pwVal,
                        clinicSpecialty = clinicVal,
                        hospitalName = hospVal,
                        patientId = patientIdVal,
                        bloodGroup = bloodGroupVal,
                        assignedHospitalEmail = assignedHosp,
                        phoneNumber = phoneVal,
                        languagePref = langPref,
                        approved = approvedVal,
                        isSuspended = suspendedVal,
                        connectedDoctorEmail = connectedDoc,
                        city = cityVal
                    )
                }

                // 1. If we have UID from Firebase Auth, check role nodes first
                if (firebaseUid != null) {
                    val userMetaSnap = db.child("users").child(firebaseUid).get().await()
                    val role = userMetaSnap.child("role").getValue(String::class.java) ?: ""
                    val collectionName = when (role.uppercase(java.util.Locale.ROOT)) {
                        "PATIENT" -> "patients"
                        "DOCTOR" -> "doctors"
                        "HOSPITAL" -> "hospitals"
                        "ADMIN" -> "admins"
                        else -> null
                    }
                    if (collectionName != null) {
                        val roleSnap = db.child(collectionName).child(firebaseUid).get().await()
                        user = parseSnapshotToUser(roleSnap)
                    }
                    if (user == null) {
                        // Try querying each collection by UID
                        for (node in listOf("patients", "doctors", "hospitals", "admins")) {
                            val snap = db.child(node).child(firebaseUid).get().await()
                            if (snap.exists()) {
                                user = parseSnapshotToUser(snap)
                                if (user != null) break
                            }
                        }
                    }
                }

                // 2. Query by sanitized email key
                if (user == null) {
                    val sanitizedEmail = cleanLower.replace(".", "_")
                    for (node in listOf("admins", "patients", "doctors", "hospitals")) {
                        val snap = db.child(node).child(sanitizedEmail).get().await()
                        if (snap.exists()) {
                            user = parseSnapshotToUser(snap)
                            if (user != null) break
                        }
                    }
                }

                // 3. Query by email as fallback across collections
                if (user == null) {
                    for (node in listOf("patients", "doctors", "hospitals", "admins")) {
                        val snap = db.child(node).orderByChild("email").equalTo(cleanLower).get().await()
                        if (snap.exists()) {
                            for (child in snap.children) {
                                user = parseSnapshotToUser(child)
                                if (user != null) break
                            }
                        }
                        if (user != null) break
                    }
                }

                // 4. If fetched from cloud, insert into local Room DB and notify sync manager
                if (user != null) {
                    Log.d("FirebaseAudit", "Successfully fetched user profile from cloud for ${user.email}. Role: ${user.role}")
                    userDao.insertUser(user)
                    com.example.util.WebSocketSyncManager.transmitUserSync(user)
                }
            } catch (e: Exception) {
                Log.e("FirebaseAudit", "Failed to fetch remote user profile on login: ${e.message}", e)
            }
        }

        // Final super admin checks: Ensure only currentAdminEmail has admin role
        if (user?.role == "ADMIN") {
            if (user.email.trim().lowercase(java.util.Locale.ROOT) != currentAdminEmail) {
                Log.w("FirebaseAudit", "Login rejected: Admin account ${user.email} has been revoked.")
                userDao.deleteUser(user.email)
                return null
            }
        }

        // If this is the active super admin logging in and the password matches or is default "password", ensure local record is valid
        if (cleanLower == currentAdminEmail && (user?.passwordHash == passwordHash || user?.passwordHash == "password")) {
            if (user != null && user.passwordHash != passwordHash) {
                val updatedUser = user.copy(passwordHash = passwordHash)
                userDao.insertUser(updatedUser)
                return updatedUser
            }
            return user
        }

        return if (user != null && user.passwordHash == passwordHash) {
            user
        } else {
            null
        }
    }

    suspend fun sendVerificationEmail(email: String, passwordHash: String): Result<Boolean> {
        val cleanEmail = email.trim().lowercase(java.util.Locale.ROOT)
        if (cleanEmail.isBlank() || passwordHash.isBlank()) {
            return Result.failure(IllegalArgumentException("Email and password cannot be empty."))
        }

        // 1. Check if user is ALREADY fully registered in database (i.e. profile was created)
        val existingUser = userDao.getUserDirect(cleanEmail)
        if (existingUser != null) {
            return Result.failure(IllegalStateException("Email is already registered. Please go to the login screen."))
        }

        return try {
            val auth = FirebaseAuth.getInstance()
            var user: FirebaseUser? = null
            
            try {
                // Try creating a new Firebase Auth account for verification
                val result = auth.createUserWithEmailAndPassword(cleanEmail, passwordHash).await()
                user = result.user
            } catch (authException: Exception) {
                val msg = authException.message?.lowercase(java.util.Locale.ROOT) ?: ""
                if (msg.contains("already in use") || msg.contains("already exists")) {
                    // The email was previously pre-authenticated (user clicked send link then navigated back).
                    // Sign in to retrieve user instance and resend verification email.
                    try {
                        val signInResult = auth.signInWithEmailAndPassword(cleanEmail, passwordHash).await()
                        user = signInResult.user
                    } catch (signInEx: Exception) {
                        Log.w("FirebaseAudit", "Sign-in during verification resend failed: ${signInEx.message}")
                        return Result.failure(Exception("Email was previously used with a different password. Please use your previous password or reset it."))
                    }
                } else {
                    throw authException
                }
            }

            if (user != null) {
                user.sendEmailVerification().await()
                Log.d("FirebaseAudit", "Verification email successfully sent/resent to $cleanEmail")
                Result.success(true)
            } else {
                Result.failure(Exception("Failed to initialize verification service for $cleanEmail"))
            }
        } catch (e: Exception) {
            Log.e("FirebaseAudit", "sendVerificationEmail Error: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun checkEmailVerified(email: String, passwordHash: String): Boolean {
        val cleanEmail = email.trim().lowercase(java.util.Locale.ROOT)
        if (cleanEmail.isBlank() || passwordHash.isBlank()) {
            return false
        }
        return try {
            val auth = FirebaseAuth.getInstance()
            var user = auth.currentUser
            if (user == null || user.email?.lowercase(java.util.Locale.ROOT) != cleanEmail) {
                val signInResult = auth.signInWithEmailAndPassword(cleanEmail, passwordHash).await()
                user = signInResult.user
            }
            user?.reload()?.await()
            val isVerified = user?.isEmailVerified ?: false
            Log.d("FirebaseAudit", "Email $cleanEmail verification status: $isVerified")
            isVerified
        } catch (e: Exception) {
            Log.e("FirebaseAudit", "checkEmailVerified Error: ${e.message}", e)
            false
        }
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Boolean> {
        val cleanEmail = email.trim().lowercase(java.util.Locale.ROOT)
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Please enter a valid email address."))
        }
        // Block password reset for Admin account
        val existingUser = userDao.getUserDirect(cleanEmail)
        val prefs = com.example.NutriMonitorApp.instance.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
        val currentAdmin = prefs.getString("current_admin_email", "uditsatija2018@gmail.com")
        if (cleanEmail == currentAdmin || existingUser?.role == "ADMIN") {
            Log.w("SecurityAudit", "Blocked password reset attempt for admin email: $cleanEmail")
            return Result.failure(SecurityException("Admin account password cannot be reset via the public Forgot Password service."))
        }
        return try {
            val auth = FirebaseAuth.getInstance()
            auth.sendPasswordResetEmail(cleanEmail).await()
            Log.d("FirebaseAudit", "Password reset email sent to $cleanEmail")
            Result.success(true)
        } catch (e: Exception) {
            Log.e("FirebaseAudit", "sendPasswordResetEmail Error: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun register(user: User): Boolean {
        val cleanEmail = user.email.trim().lowercase(java.util.Locale.ROOT)
        if (cleanEmail.isBlank() || user.passwordHash.isBlank()) {
            return false
        }
        val prefs = com.example.NutriMonitorApp.instance.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
        val currentAdmin = prefs.getString("current_admin_email", "uditsatija2018@gmail.com")
        // Security check: Block any attempt to register as an ADMIN or overwrite the admin account
        if (user.role.equals("ADMIN", ignoreCase = true) || cleanEmail == currentAdmin || cleanEmail == "kthvthvinay@gmail.com") {
            Log.e("SecurityAudit", "Blocked unauthorized attempt to register Admin account: $cleanEmail")
            return false
        }
        val existingUser = userDao.getUserDirect(cleanEmail)
        if (existingUser != null && existingUser.role == "ADMIN") {
            Log.e("SecurityAudit", "Blocked attempt to overwrite existing Admin account: $cleanEmail")
            return false
        }
        try {
            Log.d("FirebaseAudit", "Registration Started for $cleanEmail")
            
            // 1. Firebase Authentication
            val auth = FirebaseAuth.getInstance()
            var firebaseUser = auth.currentUser
            var uid = if (firebaseUser != null && firebaseUser.email?.lowercase(java.util.Locale.ROOT) == cleanEmail) firebaseUser.uid else null

            if (uid == null) {
                try {
                    val authResult = auth.createUserWithEmailAndPassword(cleanEmail, user.passwordHash).await()
                    firebaseUser = authResult.user
                    uid = firebaseUser?.uid
                } catch (e: Exception) {
                    val signInResult = auth.signInWithEmailAndPassword(cleanEmail, user.passwordHash).await()
                    firebaseUser = signInResult.user
                    uid = firebaseUser?.uid
                }
            }
            
            if (uid != null) {
                Log.d("FirebaseAudit", "Firebase Authentication Success. User UID: $uid")
                
                // 2. Realtime Database Write
                Log.d("FirebaseAudit", "Realtime Database Write Started")
                val db = getFirebaseDb()
                
                // Save to users
                val userRoleData = mapOf("uid" to uid, "role" to user.role)
                db.child("users").child(uid).setValue(userRoleData).await()
                
                // Save to specific role collection
                when (user.role) {
                    "PATIENT" -> {
                        db.child("patients").child(uid).setValue(user).await()
                    }
                    "DOCTOR" -> {
                        db.child("doctors").child(uid).setValue(user).await()
                    }
                    "HOSPITAL" -> {
                        db.child("hospitals").child(uid).setValue(user).await()
                    }
                    "ADMIN" -> {
                        db.child("admins").child(uid).setValue(user).await()
                    }
                }
                Log.d("FirebaseAudit", "Realtime Database Write Success. Profile Created.")
            }
        } catch (e: Exception) {
            Log.e("FirebaseAudit", "Registration DB Write Failed: ${e.message}. Proceeding with local registration.", e)
        }
        
        // Also save locally to preserve all existing functionality cleanly
        val existing = userDao.getUserDirect(user.email)
        if (existing != null) return false
        userDao.insertUser(user)
        com.example.util.WebSocketSyncManager.transmitUserSync(user)
        return true
    }

    suspend fun updateUser(user: User) {
        userDao.updateUser(user)
        com.example.util.WebSocketSyncManager.transmitUserSync(user)
    }

    suspend fun userExists(email: String): Boolean {
        return userDao.getUserDirect(email) != null
    }

    // Admin methods
    fun getAllDoctors(): Flow<List<User>> = userDao.getAllDoctors()
    fun getAllHospitals(): Flow<List<User>> = userDao.getAllHospitals()

    fun getAllPatients(): Flow<List<User>> = userDao.getAllPatients()
    
    suspend fun getAllDoctorsDirect(): List<User> = userDao.getAllDoctorsDirect()
    suspend fun getAllPatientsDirect(): List<User> = userDao.getAllPatientsDirect()
    
    suspend fun updateDoctorStatus(email: String, approved: Boolean, isSuspended: Boolean) {
        val doctor = userDao.getUserDirect(email)
        if (doctor != null) {
            val updated = doctor.copy(approved = approved, isSuspended = isSuspended)
            userDao.insertUser(updated)
            com.example.util.WebSocketSyncManager.transmitUserSync(updated)
        }
    }

    suspend fun deleteUser(email: String) {
        userDao.deleteUser(email)
        com.example.util.WebSocketSyncManager.transmitUserSync(User(email, "Deleted", "UNKNOWN", "", approved=false, isSuspended=true)) // Minimal payload to sync deletion conceptually
    }

    suspend fun removeUser(email: String) {
        userDao.deleteUser(email)
        com.example.util.WebSocketSyncManager.transmitUserDelete(email)
    }

    suspend fun updateUserOnlineStatus(email: String, isOnline: Boolean) {
        userDao.updateOnlineStatus(email, isOnline)
    }
    suspend fun clearAllRegisteredAccounts() {
        userDao.deleteAllNonAdminUsers()
        foodLogDao.deleteAllFoodLogs()
        messageDao.deleteAllChatMessages()
        callDao.deleteAllCallSessions()
        adminRequestDao.deleteAllAdminRequests()
    }

    // Patient connection
    suspend fun connectPatientToDoctor(patientEmail: String, doctorEmail: String) {
        val patient = userDao.getUserDirect(patientEmail)
        if (patient != null) {
            val updated = patient.copy(connectedDoctorEmail = doctorEmail)
            userDao.insertUser(updated)
            com.example.util.WebSocketSyncManager.transmitUserSync(updated)
        }
    }

    // Food logs
    fun getLogsForPatient(email: String): Flow<List<FoodLog>> = foodLogDao.getLogsForPatient(email)
    suspend fun getLogsForPatientDirect(email: String): List<FoodLog> = foodLogDao.getLogsForPatientDirect(email)
    fun getAllLogs(): Flow<List<FoodLog>> = foodLogDao.getAllLogs()

    suspend fun addLog(log: FoodLog): Long {
        val insertedId = foodLogDao.insertLog(log)
        val savedLog = if (log.id == 0L) log.copy(id = insertedId) else log
        com.example.util.WebSocketSyncManager.transmitFoodSync(savedLog)
        return insertedId
    }

    suspend fun syncPendingFoodLogs() {
        val unsynced = foodLogDao.getUnsyncedLogs()
        for (log in unsynced) {
            com.example.util.WebSocketSyncManager.transmitFoodSync(log)
        }
    }

    suspend fun removeLog(id: Long) {
        foodLogDao.deleteLog(id)
        com.example.util.WebSocketSyncManager.transmitFoodDelete(id)
    }

    // Chat
    fun getChatHistory(user1: String, user2: String): Flow<List<ChatMessage>> = messageDao.getChatHistory(user1, user2)
    suspend fun sendMessage(message: ChatMessage) {
        messageDao.insertMessage(message)
    }

    // Calls
    fun getAllCalls(): Flow<List<CallSession>> = callDao.getAllCalls()
    fun getAllActivitySessions(): Flow<List<com.example.data.model.ActivitySession>> = activitySessionDao.getAllActivitySessions()

    fun getCallSessions(email: String): Flow<List<CallSession>> = callDao.getCallSessionsForUser(email)
    suspend fun requestCall(doctorEmail: String, patientEmail: String, requestedBy: String, roomName: String, explicitId: Long = 0L, status: String = "REQUESTED"): Long {
        val session = CallSession(
            id = explicitId,
            doctorEmail = doctorEmail,
            patientEmail = patientEmail,
            status = status,
            requestedBy = requestedBy,
            roomName = roomName
        )
        return callDao.insertCallSession(session)
    }

    // Reminders
    fun getRemindersForPatient(email: String): Flow<List<com.example.data.model.Reminder>> = reminderDao.getRemindersForPatient(email)
    fun getRemindersForDoctor(email: String): Flow<List<com.example.data.model.Reminder>> = reminderDao.getRemindersForDoctor(email)

    suspend fun sendReminder(doctorEmail: String, patientEmail: String, message: String) {
        val reminder = com.example.data.model.Reminder(
            doctorEmail = doctorEmail,
            patientEmail = patientEmail,
            message = message
        )
        val id = reminderDao.insertReminder(reminder)
        val saved = reminder.copy(id = id)
        com.example.util.WebSocketSyncManager.transmitReminder(saved)
    }

    suspend fun getUserDirect(email: String): User? = userDao.getUserDirect(email)

    suspend fun getActiveCallForUserDirect(email: String): CallSession? = callDao.getActiveCallForUserDirect(email)

    suspend fun getPendingCallRequestsForDoctorDirect(docEmail: String, exceptId: Long): List<CallSession> = callDao.getPendingCallRequestsForDoctorDirect(docEmail, exceptId)

    suspend fun updateCallStatus(sessionId: Long, status: String) {
        val session = callDao.getCallSessionDirect(sessionId)
        if (session != null) {
            callDao.insertCallSession(session.copy(status = status))
        }
    }

    // Admin password change helper
    suspend fun updateUserPassword(email: String, newPasswordHash: String): Boolean {
        val user = userDao.getUserDirect(email) ?: return false
        val updated = user.copy(passwordHash = newPasswordHash)
        userDao.insertUser(updated)
        com.example.util.WebSocketSyncManager.transmitUserSync(updated)
        return true
    }

    // Transfer admin access helper
    suspend fun transferAdminAccess(oldEmail: String, newEmail: String, newPasswordHash: String): Boolean {
        val oldMailLower = oldEmail.trim().lowercase(java.util.Locale.ROOT)
        val newMailLower = newEmail.trim().lowercase(java.util.Locale.ROOT)
        
        // Remove old admin account and all prior admin accounts completely
        userDao.deleteUser(oldMailLower)
        userDao.deleteUser(oldEmail.trim())
        userDao.deleteAllAdmins()
        
        com.example.util.WebSocketSyncManager.transmitUserDelete(oldMailLower)
        if (oldEmail.trim() != oldMailLower) {
            com.example.util.WebSocketSyncManager.transmitUserDelete(oldEmail.trim())
        }

        val newAdmin = User(
            email = newMailLower,
            name = "Super Admin",
            role = "ADMIN",
            passwordHash = newPasswordHash,
            approved = true,
            isSuspended = false
        )
        userDao.insertUser(newAdmin)
        com.example.util.WebSocketSyncManager.transmitUserSync(newAdmin)

        // Sync admin change to Firebase Realtime Database and Auth so other devices immediately reflect it
        try {
            val db = getFirebaseDb()
            val adminNode = db.child("admins")
            
            // Delete old admin from Firebase
            adminNode.child(oldMailLower.replace(".", "_")).removeValue()
            if (oldEmail.trim() != oldMailLower) {
                adminNode.child(oldEmail.trim().replace(".", "_")).removeValue()
            }
            
            // Set new active admin in Firebase
            val sanitizedNewKey = newMailLower.replace(".", "_")
            adminNode.child(sanitizedNewKey).setValue(newAdmin)
            
            // Set global active super admin pointer in Firebase
            db.child("system_config").child("active_super_admin").setValue(
                mapOf(
                    "email" to newMailLower,
                    "passwordHash" to newPasswordHash,
                    "transferredAt" to com.google.firebase.Timestamp.now().seconds
                )
            )

            // Register or update in Firebase Auth
            val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
            auth.createUserWithEmailAndPassword(newMailLower, newPasswordHash)
                .addOnFailureListener {
                    // If already exists in Firebase Auth, it's fine
                }
        } catch (e: Throwable) {
            Log.w("AppRepository", "Firebase cloud sync for admin transfer: ${e.message}")
        }

        // Persist admin transfer state locally
        val prefs = com.example.NutriMonitorApp.instance.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("admin_access_transferred", true)
            .putString("current_admin_email", newMailLower)
            .apply()

        return true
    }

    // Flow selector helper
    fun getUserFlow(email: String): Flow<User?> = userDao.getUser(email)

    // Doctor status updates
    suspend fun updateDoctorOnlineStatus(email: String, isOnline: Boolean) {
        val doctor = userDao.getUserDirect(email)
        if (doctor != null) {
            val updated = doctor.copy(isOnline = isOnline)
            userDao.insertUser(updated)
            com.example.util.WebSocketSyncManager.transmitUserSync(updated)
        }
    }
}
