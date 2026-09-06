import re

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'r') as f:
    content = f.read()

# We need to find `fun register(` and replace it with the new signature
pattern = re.compile(r'    fun register\(.*?\) \{.*?\}\n\n', re.DOTALL)

new_register = """    fun register(
        email: String,
        passwordHash: String,
        name: String,
        role: String,
        specialty: String,
        hospitalName: String,
        targetDoctorEmail: String? = null,
        hospitalType: String? = null,
        registrationNumber: String? = null,
        licenseNumber: String? = null,
        address: String? = null,
        state: String? = null,
        country: String? = null,
        pinCode: String? = null,
        phoneNumber: String? = null,
        website: String? = null,
        adminName: String? = null
    ) {
        viewModelScope.launch {
            _authError.value = null
            _registrationSuccess.value = false
            val exists = checkEmailExists(email)
            if (exists) {
                _authError.value = "An account with this email already exists."
                return@launch
            }
            
            val isPatient = role == "PATIENT"
            val isDoctor = role == "DOCTOR"
            val isHospital = role == "HOSPITAL"
            
            val newUser = User(
                email = email,
                passwordHash = passwordHash,
                name = name,
                role = role,
                specialty = specialty,
                hospitalName = hospitalName,
                patientId = if (isPatient) "PT${System.currentTimeMillis().toString().takeLast(6)}" else "",
                assignedHospitalEmail = if (isDoctor) "" else "", // Need to set assignedHospitalEmail properly if needed
                approved = if (isHospital || isDoctor || isPatient) false else true,
                connectedDoctorEmail = targetDoctorEmail,
                isSuspended = false,
                dailySteps = 0, walkingTimeSeconds = 0, sittingTimeSeconds = 0, standingTimeSeconds = 0, joggingTimeSeconds = 0,
                distanceKm = 0.0, activityCalories = 0,
                weightLogged = 0.0,
                
                hospitalType = hospitalType,
                registrationNumber = registrationNumber,
                licenseNumber = licenseNumber,
                address = address,
                state = state,
                country = country,
                pinCode = pinCode,
                phoneNumber = phoneNumber,
                website = website,
                adminName = adminName
            )
            val success = repository.register(newUser)
            if (success) {
                _lastRegisteredRole.value = role
                _registrationSuccess.value = true
                _currentScreen.value = "LOGIN"
                if (isPatient || isDoctor || isHospital) {
                    _authError.value = "Registration received. Pending approval."
                }
            } else {
                _authError.value = "Registration failed. Try again."
            }
        }
    }

"""

# It's better to replace from `fun register(` to `fun checkEmailExists`
pattern2 = re.compile(r'    fun register\(.*?\}\n    suspend fun checkEmailExists\(', re.DOTALL)
content = pattern2.sub(new_register + "    suspend fun checkEmailExists(", content)

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)
