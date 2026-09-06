with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

# Add SnackbarHost to Scaffold
if "val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }" not in content:
    content = content.replace("val focusManager = androidx.compose.ui.platform.LocalFocusManager.current", "val focusManager = androidx.compose.ui.platform.LocalFocusManager.current\n    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }\n    val globalMessage by appViewModel.globalMessage.collectAsStateWithLifecycle()")
    
    content = content.replace("Scaffold(", "Scaffold(\n        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHostState) },")
    
    effect_code = """
    LaunchedEffect(globalMessage) {
        if (globalMessage != null) {
            snackbarHostState.showSnackbar(globalMessage!!)
            appViewModel.clearGlobalMessage()
        }
    }
    """
    content = content.replace("LaunchedEffect(currentScreen) {", effect_code + "\n    LaunchedEffect(currentScreen) {")

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
