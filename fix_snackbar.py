with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'r') as f:
    content = f.read()

# Add globalMessage state
msg_code = """
    private val _globalMessage = MutableStateFlow<String?>(null)
    val globalMessage = _globalMessage.asStateFlow()
    fun clearGlobalMessage() { _globalMessage.value = null }
    fun showMessage(msg: String) { _globalMessage.value = msg }
"""
content = content.replace("private val _authError = MutableStateFlow<String?>(null)", msg_code + "\n    private val _authError = MutableStateFlow<String?>(null)")

# Update launchSafe to use showMessage
content = content.replace('_authError.value = "An unexpected error occurred. Please try again."', 'showMessage("An unexpected error occurred: ${exception.message}")')
content = content.replace('_authError.value = "Operation failed. Please try again."', 'showMessage("Operation failed: ${e.message}")')

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)
