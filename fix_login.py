import re

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'r') as f:
    content = f.read()

old_login = """    fun login(email: String, passwordHash: String) {
        viewModelScope.launch {
            _authError.value = null
            _registrationSuccess.value = false
            val user = repository.login(email, passwordHash)
            if (user != null) {
                if (user.role == "DOCTOR" && !user.approved) {
                    _authError.value = "Registration pending Super Admin approval. Please wait for authorization."
                    return@launch
                }
                if (user.role == "PATIENT" && !user.approved) {
                    _authError.value = "Registration pending Doctor review. Please wait for your clinician to authorize access."
                    return@launch
                }
                if (user.isSuspended) {
                    _authError.value = "Your account has been suspended by the administrator."
                    return@launch
                }
                
                _currentUser.value = user
                when (user.role) {
                    "ADMIN" -> _currentScreen.value = "ADMIN_HOME"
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
    }"""

new_login = """    fun login(email: String, passwordHash: String) {
        viewModelScope.launch {
            _authError.value = null
            _registrationSuccess.value = false
            val user = repository.login(email, passwordHash)
            if (user != null) {
                if (user.role == "HOSPITAL" && !user.approved) {
                    _authError.value = "Registration pending Super Admin approval. Please wait for authorization."
                    return@launch
                }
                if (user.role == "DOCTOR" && !user.approved) {
                    _authError.value = "Registration pending Hospital approval. Please wait for authorization."
                    return@launch
                }
                if (user.role == "PATIENT" && !user.approved) {
                    _authError.value = "Registration pending Doctor review. Please wait for your clinician to authorize access."
                    return@launch
                }
                if (user.isSuspended) {
                    _authError.value = "Your account has been suspended by the administrator."
                    return@launch
                }
                
                _currentUser.value = user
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
    }"""

if old_login in content:
    content = content.replace(old_login, new_login)
else:
    print("Old login not found verbatim, using regex.")
    pattern = re.compile(r'    fun login\(email: String, passwordHash: String\) \{.*?    \}', re.DOTALL)
    content = pattern.sub(new_login, content)

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)
