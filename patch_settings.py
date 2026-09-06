with open('app/src/main/java/com/example/MainActivity.kt', 'r', encoding='utf-8') as f:
    content = f.read()

# Add state for Global Settings Dialog
state_code = "var showGlobalSettings by remember { mutableStateOf(false) }"
if state_code not in content:
    idx = content.find("val snackbarHostState = remember {")
    content = content[:idx] + state_code + "\n    " + content[idx:]

# Add Settings Icon to TopAppBar
settings_icon = """
                            IconButton(
                                onClick = { showGlobalSettings = true },
                                modifier = Modifier.testTag("settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    tint = Slate600
                                )
                            }
"""
if "settings_button" not in content:
    logout_idx = content.find("IconButton(\n                                onClick = { appViewModel.logout() },")
    content = content[:logout_idx] + settings_icon + content[logout_idx:]

# Add the Dialog UI
dialog_ui = """
    if (showGlobalSettings) {
        val locManager = LocalLocalizationManager.current
        val currentLang by locManager.currentLanguage.collectAsStateWithLifecycle()
        var showLangDialog by remember { mutableStateOf(false) }
        
        AlertDialog(
            onDismissRequest = { showGlobalSettings = false },
            title = { Text("Settings", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Language Option
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showLangDialog = true }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = Slate600)
                            Spacer(Modifier.width(12.dp))
                            Text("Language", color = Slate900, fontWeight = FontWeight.Medium)
                        }
                        Text(if (currentLang == "hi") "हिन्दी" else "English", color = Blue600, fontWeight = FontWeight.Medium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showGlobalSettings = false }) {
                    Text("Close", color = Blue600)
                }
            }
        )
        
        if (showLangDialog) {
            AlertDialog(
                onDismissRequest = { showLangDialog = false },
                title = { Text("Select Language") },
                text = {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { 
                                    locManager.setLanguage("en")
                                    showLangDialog = false 
                                }
                                .padding(16.dp)
                        ) {
                            Text("English")
                        }
                        HorizontalDivider(color = Slate200)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { 
                                    locManager.setLanguage("hi")
                                    showLangDialog = false 
                                }
                                .padding(16.dp)
                        ) {
                            Text("हिन्दी")
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showLangDialog = false }) {
                        Text("Cancel", color = Slate500)
                    }
                }
            )
        }
    }
"""

if "showGlobalSettings = false" not in content:
    end_scaffold = content.rfind("    // Helper to calculate age")
    content = content[:end_scaffold] + dialog_ui + "\n" + content[end_scaffold:]

with open('app/src/main/java/com/example/MainActivity.kt', 'w', encoding='utf-8') as f:
    f.write(content)

