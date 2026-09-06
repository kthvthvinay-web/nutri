import re

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'r') as f:
    content = f.read()

new_register = """    fun register(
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
            )"""

content = re.sub(r'    fun register\(name: String, email: String, passwordHash: String, role: String, clinicSpecialty: String = "", hospitalName: String = "", targetDoctorEmail: String\? = null, bloodGroup: String\? = null, assignedHospitalEmail: String\? = null\) \{\s*viewModelScope\.launch \{\s*_authError\.value = null\s*_registrationSuccess\.value = false\s*_lastRegisteredRole\.value = null\s*val isHospital = role == "HOSPITAL"\s*val isDoctor = role == "DOCTOR"\s*val isPatient = role == "PATIENT"\s*val newUser = User\(\s*email = email,\s*name = name,\s*role = role,\s*passwordHash = passwordHash,\s*clinicSpecialty = clinicSpecialty,\s*hospitalName = hospitalName,\s*bloodGroup = bloodGroup,\s*assignedHospitalEmail = assignedHospitalEmail,\s*patientId = if \(isPatient\) "PAT\$\{String\.format\("%06d", \(0\.\.999999\)\.random\(\)\)\}" else null,\s*approved = if \(isHospital \|\| isDoctor \|\| isPatient\) false else true,\s*connectedDoctorEmail = targetDoctorEmail,\s*isSuspended = false,\s*isOnline = false\s*\)', new_register, content)

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)
