with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'r') as f:
    content = f.read()

# Fix return labels
content = content.replace("return@launch", "return@launchSafe")

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)


with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

# Undo the globalMessage injection in non-MainAppScreen places
# First, remove it completely
content = content.replace("val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }\n    val globalMessage by appViewModel.globalMessage.collectAsStateWithLifecycle()", "")
content = content.replace("Scaffold(\n        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHostState) },", "Scaffold(")
content = content.replace("    LaunchedEffect(globalMessage) {\n        if (globalMessage != null) {\n            snackbarHostState.showSnackbar(globalMessage!!)\n            appViewModel.clearGlobalMessage()\n        }\n    }\n", "")

# Now strictly inject it ONLY into MainAppScreen
# MainAppScreen definition
# fun MainAppScreen(appViewModel: AppViewModel = viewModel()) {
#     val currentScreen by appViewModel.currentScreen.collectAsStateWithLifecycle()
main_app_start = content.find("fun MainAppScreen(appViewModel: AppViewModel = viewModel()) {")
insert_idx = content.find("val focusManager", main_app_start)
end_of_line = content.find("\n", insert_idx)
code_to_inject = "\n    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }\n    val globalMessage by appViewModel.globalMessage.collectAsStateWithLifecycle()"
content = content[:end_of_line] + code_to_inject + content[end_of_line:]

scaffold_idx = content.find("Scaffold(", main_app_start)
content = content[:scaffold_idx] + "Scaffold(\n        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHostState) }," + content[scaffold_idx + 9:]

effect_idx = content.find("LaunchedEffect(currentScreen) {", main_app_start)
effect_code = """
    LaunchedEffect(globalMessage) {
        if (globalMessage != null) {
            snackbarHostState.showSnackbar(globalMessage!!)
            appViewModel.clearGlobalMessage()
        }
    }
"""
content = content[:effect_idx] + effect_code + content[effect_idx:]

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
