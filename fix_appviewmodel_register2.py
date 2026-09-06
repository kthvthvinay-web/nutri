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

# Find the start and end of newUser creation
start = content.find("fun register(name: String, email: String")
end = content.find("repository.registerUser(newUser)", start)

if start != -1 and end != -1:
    old_part = content[start:end]
    # Replace the old part with new_register + "repository.registerUser(newUser)\n"
    content = content[:start] + new_register + "\n            repository.registerUser(newUser)\n" + content[end+32:]

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)
