with open('app/src/main/java/com/example/MainActivity.kt', 'r', encoding='utf-8') as f:
    content = f.read()

# Remove the broken block
start_idx = content.find("    if (showGlobalSettings) {")
if start_idx != -1:
    content = content[:start_idx]

# Inject it correctly inside MainAppScreen at the end of Scaffold box
scaffold_end = content.find("        }\n    }\n}\n\n// 1. LOGIN SCREEN")
if scaffold_end != -1:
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
    content = content[:scaffold_end] + dialog_ui + content[scaffold_end:]

with open('app/src/main/java/com/example/MainActivity.kt', 'w', encoding='utf-8') as f:
    f.write(content)
