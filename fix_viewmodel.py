with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'r') as f:
    content = f.read()

safe_launch_code = """
    private val exceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, exception ->
        android.util.Log.e("NutriMonitorCrashTracker", "ViewModel Crash Prevented: ${exception.message}", exception)
        _authError.value = "An unexpected error occurred. Please try again."
    }

    private fun launchSafe(block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) {
        viewModelScope.launch(exceptionHandler) {
            try {
                block()
            } catch (e: Exception) {
                android.util.Log.e("NutriMonitorCrashTracker", "Safe execution caught: ${e.message}", e)
                _authError.value = "Operation failed. Please try again."
            }
        }
    }
"""

# Insert safe_launch_code after the repository initialization
insert_idx = content.find("private val repository = NutriMonitorApp.repository")
if insert_idx != -1:
    end_of_line = content.find("\n", insert_idx)
    content = content[:end_of_line+1] + safe_launch_code + content[end_of_line+1:]

# Replace all viewModelScope.launch { with launchSafe {
content = content.replace("viewModelScope.launch {", "launchSafe {")

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)
