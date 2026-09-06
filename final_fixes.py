import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

# Add imports
imports = """import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
"""
content = imports + content
with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)


with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'r') as f:
    content = f.read()

# Replace register completely
start = content.find("fun register(name: String, email: String")
end = content.find("fun logout()", start)

new_register = """fun register(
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
        viewModelScope.launch {
            _authError.value = null
            _registrationSuccess.value = false
            _lastRegisteredRole.value = null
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
                approved = if (isHospital || isDoctor || isPatient) false else true,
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
            repository.registerUser(newUser)
            _lastRegisteredRole.value = role
            _registrationSuccess.value = true
        }
    }
    
    """
content = content[:start] + new_register + content[end:]
with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)


with open('app/src/main/java/com/example/data/local/DatabaseAndDao.kt', 'r') as f:
    content = f.read()

if "fun getAllActivitySessions(): Flow<List<com.example.data.model.ActivitySession>>" not in content:
    content = content.replace("interface ActivitySessionDao {", "interface ActivitySessionDao {\n    @Query(\"SELECT * FROM activity_sessions\")\n    fun getAllActivitySessions(): kotlinx.coroutines.flow.Flow<List<com.example.data.model.ActivitySession>>")
with open('app/src/main/java/com/example/data/local/DatabaseAndDao.kt', 'w') as f:
    f.write(content)
