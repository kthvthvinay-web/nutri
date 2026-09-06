@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.NutriMonitorApp
import com.example.data.model.CallSession
import com.example.data.model.ChatMessage
import com.example.data.model.FoodLog
import com.example.data.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import java.util.Calendar

class AppViewModel : ViewModel() {
    private val repository = NutriMonitorApp.repository

    private val exceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, exception ->
        android.util.Log.e("NutriMonitorCrashTracker", "ViewModel Crash Prevented: ${exception.message}", exception)
        showMessage("An unexpected error occurred: ${exception.message}")
    }

    private fun launchSafe(block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) {
        viewModelScope.launch(exceptionHandler) {
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("NutriMonitorCrashTracker", "Safe execution caught: ${e.message}", e)
                showMessage("Operation failed: ${e.message}")
            }
        }
    }

    // Local authentication & simulation states
    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    
    private val _globalMessage = MutableStateFlow<String?>(null)
    val globalMessage = _globalMessage.asStateFlow()
    fun clearGlobalMessage() { _globalMessage.value = null }
    fun showMessage(msg: String) { _globalMessage.value = msg }

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _registrationSuccess = MutableStateFlow(false)
    val registrationSuccess: StateFlow<Boolean> = _registrationSuccess.asStateFlow()

    private val _lastRegisteredRole = MutableStateFlow<String?>(null)
    val lastRegisteredRole: StateFlow<String?> = _lastRegisteredRole.asStateFlow()

    private val _jitsiServerUrl = MutableStateFlow(
        com.example.NutriMonitorApp.instance.getSharedPreferences("nutrimonitor_prefs", android.content.Context.MODE_PRIVATE)
            .getString("jitsi_server_url", "https://jitsi.riot.im") ?: "https://jitsi.riot.im"
    )
    val jitsiServerUrl: StateFlow<String> = _jitsiServerUrl.asStateFlow()

    fun updateJitsiServerUrl(url: String) {
        val finalUrl = if (url.trim().isEmpty()) "https://jitsi.riot.im" else url.trim()
        com.example.NutriMonitorApp.instance.getSharedPreferences("nutrimonitor_prefs", android.content.Context.MODE_PRIVATE)
            .edit().putString("jitsi_server_url", finalUrl).apply()
        _jitsiServerUrl.value = finalUrl
    }

    // Admin dashboard flows
    val allDoctors: StateFlow<List<User>> = repository.getAllDoctors()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHospitals: StateFlow<List<User>> = repository.getAllHospitals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())


    val allPatients: StateFlow<List<User>> = repository.getAllPatients()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFoodLogs: StateFlow<List<FoodLog>> = repository.getAllLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCalls: StateFlow<List<CallSession>> = repository.getAllCalls()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allActivitySessions: StateFlow<List<com.example.data.model.ActivitySession>> = repository.getAllActivitySessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())


    // User configurable alert times for meals
    private val _breakfastAlertTime = MutableStateFlow(Pair(10, 0))
    val breakfastAlertTime: StateFlow<Pair<Int, Int>> = _breakfastAlertTime.asStateFlow()

    private val _lunchAlertTime = MutableStateFlow(Pair(14, 0))
    val lunchAlertTime: StateFlow<Pair<Int, Int>> = _lunchAlertTime.asStateFlow()

    private val _dinnerAlertTime = MutableStateFlow(Pair(21, 30))
    val dinnerAlertTime: StateFlow<Pair<Int, Int>> = _dinnerAlertTime.asStateFlow()

    fun updateBreakfastTime(hour: Int, min: Int) { _breakfastAlertTime.value = Pair(hour, min) }
    fun updateLunchTime(hour: Int, min: Int) { _lunchAlertTime.value = Pair(hour, min) }
    fun updateDinnerTime(hour: Int, min: Int) { _dinnerAlertTime.value = Pair(hour, min) }

    // Active screen state (simulated navigation for smooth app-wide role switching/testing)
    private val isLangSetInitial = com.example.NutriMonitorApp.instance
        .getSharedPreferences("localization_prefs", android.content.Context.MODE_PRIVATE)
        .getBoolean("is_language_set", false)

    private val _currentScreen = MutableStateFlow(if (isLangSetInitial) "LOGIN" else "LANGUAGE_SELECTION")
    val currentScreen: StateFlow<String> = _currentScreen.asStateFlow()

    // For Patients
    private val _selectedDoctorEmail = MutableStateFlow<String?>(null)
    val selectedDoctorEmail: StateFlow<String?> = _selectedDoctorEmail.asStateFlow()

    // Live logs of the active view patient (for Doctor review or Patient's own tracking)
    private val _activePatientEmailForLogs = MutableStateFlow<String?>(null)
    val activePatientEmailForLogs: StateFlow<String?> = _activePatientEmailForLogs.asStateFlow()

    val patientFoodLogs: StateFlow<List<FoodLog>> = combine(_currentUser, _activePatientEmailForLogs) { user, activeEmail ->
        activeEmail ?: user?.email ?: ""
    }.flatMapLatest { email ->
        if (email.isNotEmpty()) repository.getLogsForPatient(email) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Chat partner state
    private val _activeChatPartnerEmail = MutableStateFlow<String?>(null)
    val activeChatPartnerEmail: StateFlow<String?> = _activeChatPartnerEmail.asStateFlow()

    val currentChatHistory: StateFlow<List<ChatMessage>> = combine(_currentUser, _activeChatPartnerEmail) { user, partner ->
        Pair(user?.email ?: "", partner ?: "")
    }.flatMapLatest { (userEmail, partnerEmail) ->
        if (userEmail.isNotEmpty() && partnerEmail.isNotEmpty()) {
            repository.getChatHistory(userEmail, partnerEmail)
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Consultation call sessions (Video Call)
    val callSessions: StateFlow<List<CallSession>> = _currentUser.flatMapLatest { user ->
        if (user != null) repository.getCallSessions(user.email) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncConnectionError: StateFlow<String?> = com.example.util.WebSocketSyncManager.connectionError

    // Admin Requests from doctors
    val adminRequests: StateFlow<List<com.example.data.model.AdminRequest>> = repository.getAllAdminRequests()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val patientActivitySessions: StateFlow<List<com.example.data.model.ActivitySession>> = _currentUser.flatMapLatest { user ->
        if (user != null && user.role == "PATIENT") {
            repository.getActivitySessions(user.email)
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activePatientActivityHistory: StateFlow<List<com.example.data.model.ActivitySession>> = combine(_currentUser, _activePatientEmailForLogs) { user, activeEmail ->
        activeEmail ?: user?.email ?: ""
    }.flatMapLatest { email ->
        if (email.isNotEmpty()) repository.getActivitySessions(email) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBloodSugarLogs: StateFlow<List<com.example.data.model.BloodSugarLog>> = repository.getAllBloodSugarLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val patientBloodSugarLogs: StateFlow<List<com.example.data.model.BloodSugarLog>> = _currentUser.flatMapLatest { user ->
        if (user != null) repository.getBloodSugarLogs(user.email) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activePatientBloodSugarLogs: StateFlow<List<com.example.data.model.BloodSugarLog>> = combine(_currentUser, _activePatientEmailForLogs) { user, activeEmail ->
        activeEmail ?: user?.email ?: ""
    }.flatMapLatest { email ->
        if (email.isNotEmpty()) repository.getBloodSugarLogs(email) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Stream the connected doctor to patient for real-time online status monitoring
    val connectedDoctor: StateFlow<User?> = _currentUser.flatMapLatest { user ->
        val docEmail = user?.connectedDoctorEmail
        if (!docEmail.isNullOrEmpty()) {
            repository.getUserFlow(docEmail)
        } else {
            flowOf(null)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val patientReminders: StateFlow<List<com.example.data.model.Reminder>> = _currentUser.flatMapLatest { user ->
        if (user != null) {
            if (user.role == "PATIENT") repository.getRemindersForPatient(user.email) else repository.getRemindersForDoctor(user.email)
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activePatientReminders: StateFlow<List<com.example.data.model.Reminder>> = combine(_currentUser, _activePatientEmailForLogs) { user, activeEmail ->
        activeEmail ?: user?.email ?: ""
    }.flatMapLatest { email ->
        if (email.isNotEmpty()) repository.getRemindersForPatient(email) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Live Incoming / Active Video Call Overlay State
    private val _activeCallSession = MutableStateFlow<CallSession?>(null)
    val activeCallSession: StateFlow<CallSession?> = _activeCallSession.asStateFlow()

    init {
        // Auto-restore persistent user session on app launch
        launchSafe {
            val prefs = com.example.NutriMonitorApp.instance
                .getSharedPreferences("nutrimonitor_prefs", android.content.Context.MODE_PRIVATE)
            val savedEmail = prefs.getString("logged_in_user_email", null)
                ?: prefs.getString("current_user_email", null)
            if (!savedEmail.isNullOrBlank()) {
                val user = repository.getUserDirect(savedEmail)
                if (user != null && !user.isSuspended) {
                    if (user.role == "PATIENT" || user.approved) {
                        _currentUser.value = user
                        val targetScreen = when (user.role.uppercase(java.util.Locale.ROOT)) {
                            "ADMIN" -> "ADMIN_HOME"
                            "HOSPITAL" -> "HOSPITAL_HOME"
                            "DOCTOR" -> {
                                repository.updateDoctorOnlineStatus(user.email, true)
                                "DOCTOR_HOME"
                            }
                            "PATIENT" -> "PATIENT_HOME"
                            else -> "LOGIN"
                        }
                        _currentScreen.value = targetScreen
                        if (user.role == "DOCTOR" || user.role == "HOSPITAL" || user.role == "ADMIN") {
                            repository.updateUserOnlineStatus(user.email, true)
                        }
                    }
                }
            }
        }

        // Automatically check call sessions and prompt overlays if role matches requested call
        launchSafe {
            callSessions.collect { sessions ->
                val curUser = _currentUser.value ?: return@collect
                val active = sessions.find { it.status == "ACTIVE" }
                    ?: sessions.find { it.status == "REQUESTED" }
                    ?: sessions.find { it.status == "BUSY" }
                if (active != null) {
                    _activeCallSession.value = active
                } else {
                    _activeCallSession.value = null
                }
            }
        }

        // Observe currentUser to connect/disconnect live WebSocket synchronization
        launchSafe {
            currentUser.collect { user ->
                if (user != null) {
                    com.example.util.WebSocketSyncManager.connectClientForUser(user.email)
                    com.example.service.NutriNotificationSyncService.start(com.example.NutriMonitorApp.instance)
                } else {
                    val anonEmail = "anonymous@system.local" // Static so we don't reconnect constantly
                    com.example.util.WebSocketSyncManager.connectClientForUser(anonEmail)
                }
            }
        }

        // Dynamically monitor current logged-in user changes in database for multi-device sync
        launchSafe {
            currentUser
                .filterNotNull()
                .flatMapLatest { crUser ->
                    repository.getUserFlow(crUser.email)
                }
                .collect { dbUser ->
                    if (dbUser != null) {
                        val crUser = _currentUser.value ?: return@collect
                        // If admin suspended this user dynamically, log them out automatically
                        if (dbUser.role == "DOCTOR" && dbUser.isSuspended) {
                            logout()
                            _authError.value = "Your access has been suspended by the administrator."
                        } else if (dbUser != crUser) { // relies on data class equals()
                            _currentUser.value = dbUser
                        }
                    } else {
                        // User was deleted in database (e.g. by delete action)
                        logout()
                    }
                }
        }
    }

    // Auth functions
    fun saveActivitySession(session: com.example.data.model.ActivitySession) {
        launchSafe {
            repository.saveActivitySession(session)
        }
    }

    fun saveBloodSugarLog(log: com.example.data.model.BloodSugarLog) {
        launchSafe {
            repository.saveBloodSugarLog(log)
        }
    }

    fun updateUser(user: User) {
        launchSafe {
            repository.updateUser(user)
            if (_currentUser.value?.email == user.email) {
                _currentUser.value = user
                
                // Set online status
                if (user.role == "DOCTOR" || user.role == "HOSPITAL" || user.role == "ADMIN") {
                    repository.updateUserOnlineStatus(user.email, true)
                }
            }
        }
    }
    
    fun login(email: String, passwordHash: String) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || passwordHash.isBlank()) {
            _authError.value = "Please enter both email and password."
            return
        }
        launchSafe {
            _authError.value = null
            _registrationSuccess.value = false
            val user = repository.login(cleanEmail, passwordHash)
            if (user != null) {
                if (user.role == "HOSPITAL" && !user.approved) {
                    _authError.value = "Registration pending Super Admin approval. Please wait for authorization."
                    return@launchSafe
                }
                if (user.role == "DOCTOR" && !user.approved) {
                    _authError.value = "Registration pending Hospital approval. Please wait for authorization."
                    return@launchSafe
                }
                if (user.role == "PATIENT" && !user.approved) {
                    repository.updateUser(user.copy(approved = true))
                }
                if (user.isSuspended) {
                    _authError.value = "Your account has been suspended by the administrator."
                    return@launchSafe
                }
                
                _currentUser.value = user
                
                // Persist user session across app restarts
                val prefs = com.example.NutriMonitorApp.instance
                    .getSharedPreferences("nutrimonitor_prefs", android.content.Context.MODE_PRIVATE)
                prefs.edit()
                    .putString("logged_in_user_email", user.email)
                    .putString("current_user_email", user.email)
                    .apply()

                // Set online status
                if (user.role == "DOCTOR" || user.role == "HOSPITAL" || user.role == "ADMIN") {
                    repository.updateUserOnlineStatus(user.email, true)
                }
                when (user.role) {
                    "ADMIN" -> _currentScreen.value = "ADMIN_HOME"
                    "HOSPITAL" -> _currentScreen.value = "HOSPITAL_HOME"
                    "DOCTOR" -> {
                        _currentScreen.value = "DOCTOR_HOME"
                        repository.updateDoctorOnlineStatus(user.email, true)
                    }
                    "PATIENT" -> _currentScreen.value = "PATIENT_HOME"
                }
            } else {
                _authError.value = "Invalid credentials. Please verify your email and password."
            }
        }
    }
    suspend fun sendVerificationEmail(email: String, passwordHash: String): Result<Boolean> {
        return repository.sendVerificationEmail(email.trim().lowercase(), passwordHash)
    }

    suspend fun checkEmailVerified(email: String, passwordHash: String): Boolean {
        return repository.checkEmailVerified(email.trim().lowercase(), passwordHash)
    }

    suspend fun checkEmailExists(email: String): Boolean {
        return repository.userExists(email.trim().lowercase())
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Boolean> {
        return repository.sendPasswordResetEmail(email.trim().lowercase())
    }

    fun register(
        name: String, email: String, passwordHash: String, role: String, 
        clinicSpecialty: String = "", hospitalName: String = "", 
        targetDoctorEmail: String? = null, bloodGroup: String? = null, 
        assignedHospitalEmail: String? = null,
        hospitalType: String? = null, registrationNumber: String? = null,
        licenseNumber: String? = null, address: String? = null,
        city: String? = null, state: String? = null, country: String? = null,
        pinCode: String? = null, phoneNumber: String? = null,
        website: String? = null, adminName: String? = null, adminPhone: String? = null
    ) {
        launchSafe {
            _authError.value = null
            _registrationSuccess.value = false
            _lastRegisteredRole.value = null
            val emailLower = email.trim().lowercase(java.util.Locale.ROOT)
            if (role.equals("ADMIN", ignoreCase = true) || emailLower == "uditsatija2018@gmail.com" || emailLower == "kthvthvinay@gmail.com") {
                _authError.value = "Administrator accounts cannot be registered publicly."
                return@launchSafe
            }
            val isHospital = role == "HOSPITAL"
            val isDoctor = role == "DOCTOR"
            val isPatient = role == "PATIENT"
            val newUser = User(
                email = email,
                name = name,
                role = role,
                passwordHash = passwordHash,
                clinicSpecialty = clinicSpecialty,
                hospitalName = hospitalName,
                bloodGroup = bloodGroup,
                assignedHospitalEmail = assignedHospitalEmail,
                patientId = if (isPatient) "PAT${String.format("%06d", (0..999999).random())}" else null,
                approved = if (isHospital || isDoctor) false else true,
                connectedDoctorEmail = targetDoctorEmail,
                isSuspended = false,
                isOnline = false,
                hospitalType = hospitalType,
                registrationNumber = registrationNumber,
                licenseNumber = licenseNumber,
                address = address,
                city = city,
                state = state,
                country = country,
                pinCode = pinCode,
                phoneNumber = phoneNumber,
                website = website,
                adminName = adminName,
                adminPhone = adminPhone
            )
            val success = repository.register(newUser)
            if (success) {
                _lastRegisteredRole.value = role
                _registrationSuccess.value = true
                _currentScreen.value = "LOGIN"
            } else {
                _authError.value = "Registration failed. Email might already be registered or network error."
            }
        }
    }
    
    fun logout() {
        launchSafe {
            _currentUser.value?.let { user ->
                if (user.role == "DOCTOR" || user.role == "HOSPITAL" || user.role == "ADMIN") {
                    repository.updateUserOnlineStatus(user.email, false)
                }
            }
            
            // Clear persistent session so login is required on next open
            val prefs = com.example.NutriMonitorApp.instance
                .getSharedPreferences("nutrimonitor_prefs", android.content.Context.MODE_PRIVATE)
            prefs.edit()
                .remove("logged_in_user_email")
                .remove("current_user_email")
                .apply()

            // Stop background notification sync service upon logout
            com.example.service.NutriNotificationSyncService.stop(com.example.NutriMonitorApp.instance)

            try {
                com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
            } catch (e: Exception) {
                android.util.Log.e("NutriMonitor", "Firebase sign out error: ${e.message}")
            }

            _currentUser.value = null
            _activePatientEmailForLogs.value = null
            _activeChatPartnerEmail.value = null
            _selectedDoctorEmail.value = null
            _activeCallSession.value = null
            _currentScreen.value = "LOGIN"
            _registrationSuccess.value = false
            _lastRegisteredRole.value = null
            _authError.value = null
        }
    }

    fun resetRegistrationSuccess() {
        _registrationSuccess.value = false
        _lastRegisteredRole.value = null
    }

    fun setRegisterRole(role: String) {
        _lastRegisteredRole.value = role
    }

    fun setScreen(screen: String) {
        _currentScreen.value = screen
        _authError.value = null
        if (screen != "LOGIN") {
            _registrationSuccess.value = false
            _lastRegisteredRole.value = null
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    // Doctor Controls
    fun approvePatient(email: String) {
        launchSafe {
            repository.updateDoctorStatus(email, approved = true, isSuspended = false) // same logic works since it updates User
        }
    }

    fun rejectPatient(email: String) {
        launchSafe {
            repository.deleteUser(email)
        }
    }

    // Admin Controls
    fun approveDoctor(email: String) {
        launchSafe {
            repository.updateDoctorStatus(email, approved = true, isSuspended = false)
        }
    }

    fun suspendDoctor(email: String) {
        launchSafe {
            repository.updateDoctorStatus(email, approved = true, isSuspended = true)
        }
    }

    fun resumeDoctor(email: String) {
        launchSafe {
            repository.updateDoctorStatus(email, approved = true, isSuspended = false)
        }
    }

    fun deleteUser(email: String) {
        launchSafe {
            repository.removeUser(email)
        }
    }

    fun clearAllRegisteredAccounts(onComplete: () -> Unit = {}) {
        launchSafe {
            repository.clearAllRegisteredAccounts()
            com.example.util.WebSocketSyncManager.transmitWipeDatabase()
            onComplete()
        }
    }

    fun changeSelfPassword(newPasswordHash: String, onComplete: () -> Unit = {}) {
        val email = _currentUser.value?.email ?: return
        launchSafe {
            repository.updateUserPassword(email, newPasswordHash)
            val cur = _currentUser.value
            if (cur != null) {
                _currentUser.value = cur.copy(passwordHash = newPasswordHash)
            }
            onComplete()
        }
    }

    // Secure custom admin dialog authentication
    fun loginAdminDialog(email: String, passwordHash: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val cleanEmail = email.trim().lowercase(java.util.Locale.ROOT)
        if (cleanEmail.isBlank() || passwordHash.isBlank()) {
            _authError.value = "Please enter both email and password."
            onFailure("Please enter both email and password.")
            return
        }
        launchSafe {
            _authError.value = null
            val admin = repository.login(cleanEmail, passwordHash)
            if (admin != null && admin.role == "ADMIN") {
                _currentUser.value = admin
                _currentScreen.value = "ADMIN_HOME"
                _authError.value = null
                
                // Persist admin session across app restarts
                val prefs = com.example.NutriMonitorApp.instance
                    .getSharedPreferences("nutrimonitor_prefs", android.content.Context.MODE_PRIVATE)
                prefs.edit()
                    .putString("logged_in_user_email", admin.email)
                    .putString("current_user_email", admin.email)
                    .apply()

                onSuccess()
            } else {
                val errorMsg = "Incorrect admin email or password."
                _authError.value = errorMsg
                onFailure(errorMsg)
            }
        }
    }

    // Change user password by admin
    fun changeUserPassword(email: String, newPasswordHash: String, onComplete: () -> Unit = {}) {
        launchSafe {
            repository.updateUserPassword(email, newPasswordHash)
            onComplete()
        }
    }

    // Transfer super admin access
    fun transferAdminAccess(newEmail: String, newPasswordHash: String, onComplete: () -> Unit = {}) {
        launchSafe {
            val oldMail = _currentUser.value?.email ?: "uditsatija2018@gmail.com"
            repository.transferAdminAccess(oldMail, newEmail, newPasswordHash)
            logout()
            onComplete()
        }
    }

    // Patient Actions


    fun addFoodLog(foodName: String, quantity: Double, unit: String, mealType: String) {
        launchSafe {
            val user = _currentUser.value ?: return@launchSafe
            val nutritionItem = repository.getNutritionItem(foodName)
            val estimated = com.example.util.FoodNutritionEstimator.estimateNutrition(foodName, quantity, unit)
            
            val cal: Double
            val carb: Double
            val prot: Double
            val ft: Double
            val fib: Double
            
            if (nutritionItem != null) {
                val ratio = quantity / nutritionItem.baseQuantity
                cal = nutritionItem.calories * ratio
                carb = if (nutritionItem.carbs > 0) nutritionItem.carbs * ratio else estimated.carbs
                prot = if (nutritionItem.protein > 0) nutritionItem.protein * ratio else estimated.protein
                ft = if (nutritionItem.fat > 0) nutritionItem.fat * ratio else estimated.fat
                fib = if (nutritionItem.fiber > 0) nutritionItem.fiber * ratio else estimated.fiber
            } else {
                cal = estimated.calories
                carb = estimated.carbs
                prot = estimated.protein
                ft = estimated.fat
                fib = estimated.fiber
            }
            
            val log = FoodLog(
                patientEmail = user.email,
                foodName = foodName,
                quantity = quantity,
                unit = unit,
                calories = cal,
                carbs = carb,
                protein = prot,
                fat = ft,
                fiber = fib,
                mealType = mealType
            )
            repository.addLog(log)
            
            val updatedUser = user.copy(
                mealsLoggedCount = user.mealsLoggedCount + 1,
                caloriesConsumed = user.caloriesConsumed + cal.toInt()
            )
            updateUser(updatedUser)
        }
    }

    fun deleteFoodLog(id: Long) {
        launchSafe {
            repository.removeLog(id)
        }
    }

    fun connectToDoctor(doctorEmail: String) {
        launchSafe {
            val patientEmail = _currentUser.value?.email ?: return@launchSafe
            repository.connectPatientToDoctor(patientEmail, doctorEmail)
            // Update current user state local reference
            val cur = _currentUser.value
            if (cur != null) {
                _currentUser.value = cur.copy(connectedDoctorEmail = doctorEmail)
            }
        }
    }

    // Chat Actions
    fun setChatPartner(email: String?) {
        _activeChatPartnerEmail.value = email
    }

    fun sendChatMessage(messageStr: String, attachmentPath: String? = null) {
        launchSafe {
            val sender = _currentUser.value?.email ?: return@launchSafe
            val receiver = _activeChatPartnerEmail.value ?: return@launchSafe
            if (messageStr.trim().isEmpty()) return@launchSafe
            val msg = ChatMessage(
                senderEmail = sender,
                receiverEmail = receiver,
                message = messageStr,
                attachmentPath = attachmentPath
            )
            repository.sendMessage(msg)

            // Instantly transmit through live WebSocket
            com.example.util.WebSocketSyncManager.transmitChatMessage(msg)
        }
    }

    fun sendTypingStatus(receiverEmail: String, isTyping: Boolean) {
        val sender = _currentUser.value?.email ?: return
        com.example.util.WebSocketSyncManager.transmitTypingStatus(sender, receiverEmail, isTyping)
    }

    // Video Call Consultations
    fun requestVideoConsultation(doctorEmail: String) {
        launchSafe {
            val patientEmail = _currentUser.value?.email ?: return@launchSafe
            val roomName = "call_" + java.util.UUID.randomUUID().toString().replace("-", "")
            
            // Check if doctor is online
            val doctor = repository.getUserDirect(doctorEmail)
            val isOnline = doctor?.isOnline == true

            // Check if doctor is currently in an active consultation
            val activeCall = repository.getActiveCallForUserDirect(doctorEmail)
            if (activeCall != null) {
                val busySessionId = repository.requestCall(doctorEmail, patientEmail, "PATIENT", roomName = roomName, status = "BUSY")
                val busySession = CallSession(
                    id = busySessionId,
                    doctorEmail = doctorEmail,
                    patientEmail = patientEmail,
                    status = "BUSY",
                    requestedBy = "PATIENT",
                    roomName = roomName
                )
                _activeCallSession.value = busySession
                return@launchSafe
            }
            
            val initialStatus = if (isOnline) "REQUESTED" else "MISSED"
            
            val sessionId = repository.requestCall(doctorEmail, patientEmail, "PATIENT", roomName = roomName, status = initialStatus)

            // Instantly transmit CALL request through WebSocket
            val session = CallSession(
                id = sessionId,
                doctorEmail = doctorEmail,
                patientEmail = patientEmail,
                status = initialStatus,
                requestedBy = "PATIENT",
                roomName = roomName
            )
            _activeCallSession.value = session
            com.example.util.WebSocketSyncManager.transmitCallSession(session, "REQUEST")
        }
    }

    fun resolveMissedCall(sessionId: Long) {
        launchSafe {
            repository.updateCallStatus(sessionId, "COMPLETED")
        }
    }

    fun sendReminder(patientEmail: String, messageStr: String) {
        val doctorEmail = _currentUser.value?.email ?: return
        launchSafe {
            repository.sendReminder(doctorEmail, patientEmail, messageStr)
        }
    }

    fun scheduleAppointment(patientEmail: String, date: String, time: String, reason: String) {
        val doctorUser = _currentUser.value ?: return
        launchSafe {
            val patient = repository.getUserDirect(patientEmail) ?: return@launchSafe
            val updatedPatient = patient.copy(appointmentsCount = patient.appointmentsCount + 1)
            repository.updateUser(updatedPatient)
            
            val message = "New appointment scheduled with Dr. ${doctorUser.name} on $date at $time for $reason."
            repository.sendReminder(doctorUser.email, patientEmail, message)
        }
    }

    fun startDoctorCall(patientEmail: String) {
        launchSafe {
            val doctorEmail = _currentUser.value?.email ?: return@launchSafe
            val roomName = "call_" + java.util.UUID.randomUUID().toString().replace("-", "")

            // Check if patient is currently in an active call
            val activeCall = repository.getActiveCallForUserDirect(patientEmail)
            if (activeCall != null) {
                val busySessionId = repository.requestCall(doctorEmail, patientEmail, "DOCTOR", roomName = roomName, status = "BUSY")
                val busySession = CallSession(
                    id = busySessionId,
                    doctorEmail = doctorEmail,
                    patientEmail = patientEmail,
                    status = "BUSY",
                    requestedBy = "DOCTOR",
                    roomName = roomName
                )
                _activeCallSession.value = busySession
                return@launchSafe
            }

            // Leave it as REQUESTED first to allow patient to Reject/Accept
            val sessionId = repository.requestCall(doctorEmail, patientEmail, "DOCTOR", roomName = roomName)

            // Instantly transmit CALL REQUEST
            val session = CallSession(
                id = sessionId,
                doctorEmail = doctorEmail,
                patientEmail = patientEmail,
                status = "REQUESTED",
                requestedBy = "DOCTOR",
                roomName = roomName
            )
            _activeCallSession.value = session
            com.example.util.WebSocketSyncManager.transmitCallSession(session, "REQUEST")
        }
    }

    fun acceptIncomingCall() {
        val session = _activeCallSession.value ?: return
        launchSafe {
            repository.updateCallStatus(session.id, "ACTIVE")
            _activeCallSession.value = session.copy(status = "ACTIVE")
            
            // Instantly transmit ACCEPT through WebSocket
            com.example.util.WebSocketSyncManager.transmitCallSession(session.copy(status = "ACTIVE"), "ACCEPT")

            // Automatically notify any other concurrent pending callers that doctor is now in another consultation
            val doctorEmail = session.doctorEmail
            val otherPendingCalls = repository.getPendingCallRequestsForDoctorDirect(doctorEmail, session.id)
            for (pending in otherPendingCalls) {
                repository.updateCallStatus(pending.id, "BUSY")
                com.example.util.WebSocketSyncManager.transmitCallSession(pending.copy(status = "BUSY"), "BUSY")
            }
        }
    }

    fun declineOrEndCall() {
        val session = _activeCallSession.value ?: return
        launchSafe {
            repository.updateCallStatus(session.id, "COMPLETED")
            _activeCallSession.value = null

            // Instantly transmit TERMINATE status through WebSocket
            com.example.util.WebSocketSyncManager.transmitCallSession(session.copy(status = "COMPLETED"), "COMPLETED")
        }
    }

    fun selectPatientForLogs(email: String?) {
        _activePatientEmailForLogs.value = email
    }

    fun toggleDoctorOnlineStatus() {
        val cur = _currentUser.value ?: return
        if (cur.role != "DOCTOR") return
        launchSafe {
            val isOnlineNow = !cur.isOnline
            repository.updateDoctorOnlineStatus(cur.email, isOnlineNow)
            _currentUser.value = cur.copy(isOnline = isOnlineNow)
        }
    }

    fun submitAdminRequest(type: String, description: String, onComplete: () -> Unit = {}) {
        val doctor = _currentUser.value ?: return
        launchSafe {
            val request = com.example.data.model.AdminRequest(
                doctorEmail = doctor.email,
                doctorName = doctor.name,
                requestType = type,
                description = description
            )
            repository.addAdminRequest(request)
            onComplete()
        }
    }

    fun resolveAdminRequest(id: Long) {
        launchSafe {
            repository.updateAdminRequestStatus(id, "RESOLVED")
        }
    }

    fun deleteAdminRequest(id: Long) {
        launchSafe {
            repository.deleteAdminRequest(id)
        }
    }
}
