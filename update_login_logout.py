import re

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'r') as f:
    content = f.read()

# Let's add setOnlineStatus function to AppViewModel
if "fun setOnlineStatus" not in content:
    new_func = """    fun logout() {
        viewModelScope.launch {
            _currentUser.value?.let { user ->
                if (user.role == "DOCTOR" || user.role == "HOSPITAL" || user.role == "ADMIN") {
                    repository.updateUserOnlineStatus(user.email, false)
                }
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
    }"""
    content = re.sub(r'    fun logout\(\) \{.*?\n    \}', new_func, content, flags=re.DOTALL)

    # In login:
    login_injection = """                _currentUser.value = user
                
                // Set online status
                if (user.role == "DOCTOR" || user.role == "HOSPITAL" || user.role == "ADMIN") {
                    repository.updateUserOnlineStatus(user.email, true)
                }
"""
    content = content.replace("                _currentUser.value = user\n", login_injection)

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)
