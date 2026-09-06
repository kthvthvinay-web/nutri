import re

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'r') as f:
    content = f.read()

new_hospitals = """    val allDoctors: StateFlow<List<User>> = repository.getAllDoctors()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHospitals: StateFlow<List<User>> = repository.getAllHospitals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
"""

content = re.sub(r'    val allDoctors: StateFlow<List<User>> = repository\.getAllDoctors\(\)\s*\.stateIn\(viewModelScope, SharingStarted\.WhileSubscribed\(5000\), emptyList\(\)\)', new_hospitals, content)

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)
