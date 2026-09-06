import re

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'r') as f:
    content = f.read()

# Add allHospitals state flow
if "val allHospitals:" not in content:
    old_code = """    private val _allDoctors = MutableStateFlow<List<User>>(emptyList())
    val allDoctors = _allDoctors.asStateFlow()"""
    
    new_code = """    private val _allDoctors = MutableStateFlow<List<User>>(emptyList())
    val allDoctors = _allDoctors.asStateFlow()
    
    private val _allHospitals = MutableStateFlow<List<User>>(emptyList())
    val allHospitals = _allHospitals.asStateFlow()"""
    
    content = content.replace(old_code, new_code)
    
# Update loadAdminData or whenever it loads users
if "val doctors = users.filter { it.role == \"DOCTOR\" }" in content:
    content = content.replace("val doctors = users.filter { it.role == \"DOCTOR\" }", "val doctors = users.filter { it.role == \"DOCTOR\" }\n                val hospitals = users.filter { it.role == \"HOSPITAL\" }")
    content = content.replace("_allDoctors.value = doctors", "_allDoctors.value = doctors\n                _allHospitals.value = hospitals")

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)
