import re

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'r') as f:
    content = f.read()

content = content.replace(
    'fun register(name: String, email: String, passwordHash: String, role: String, clinicSpecialty: String = "", hospitalName: String = "", targetDoctorEmail: String? = null) {',
    'fun register(name: String, email: String, passwordHash: String, role: String, clinicSpecialty: String = "", hospitalName: String = "", targetDoctorEmail: String? = null, bloodGroup: String? = null, assignedHospitalEmail: String? = null) {'
)

content = content.replace(
    'val isDoctor = role == "DOCTOR"\n            val isPatient = role == "PATIENT"',
    'val isHospital = role == "HOSPITAL"\n            val isDoctor = role == "DOCTOR"\n            val isPatient = role == "PATIENT"'
)

content = content.replace(
    'approved = if (isDoctor) false else if (isPatient) false else true, // Doctor starts unapproved, patient needs doctor approval, Admin automatically true',
    'approved = if (isHospital || isDoctor || isPatient) false else true,'
)

content = content.replace(
    'hospitalName = hospitalName,',
    'hospitalName = hospitalName,\n                bloodGroup = bloodGroup,\n                assignedHospitalEmail = assignedHospitalEmail,\n                patientId = if (isPatient) "PAT${String.format(\"%06d\", (0..999999).random())}" else null,'
)

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)
