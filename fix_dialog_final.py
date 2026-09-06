with open('app/src/main/java/com/example/MainActivity.kt', 'r', encoding='utf-8') as f:
    content = f.read()

# Remove the broken block at line 575 (after DoctorIcon)
start_idx = content.find("            if (showGlobalSettings) {")
if start_idx != -1:
    end_idx = content.find("        }\n", content.find("if (showLangDialog) {", start_idx)) + 10 # approximate end
    # Actually, we can just remove from start_idx to the next "}" that closes the block
    # It ends with:
    #                     )
    #                 }
    #             }
    
    # Let's just find the end of the block manually
    pattern = "            if (showGlobalSettings) {"
    sub_str = content[start_idx:start_idx+4000]
    end_idx = start_idx + sub_str.find("                if (showLangDialog) {") + 4000
    # better yet, regex match the exact injected string
    pass

import re

# We injected exactly this earlier:
broken_block = """            if (showGlobalSettings) {
                val locManager = LocalLocalizationManager.current
                val currentLang by locManager.currentLanguage.collectAsStateWithLifecycle()
                var showLangDialog by remember { mutableStateOf(false) }
                
                AlertDialog(
                    onDismissRequest = { showGlobalSettings = false },
                    title = { Text(stringResource(R.string.str_settings), fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
                                    Text(stringResource(R.string.str_language), color = Slate900, fontWeight = FontWeight.Medium)
                                }
                                Text(if (currentLang == "hi") "हिन्दी" else "English", color = Blue600, fontWeight = FontWeight.Medium)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showGlobalSettings = false }) {
                            Text(stringResource(R.string.str_close), color = Blue600)
                        }
                    }
                )
                
                if (showLangDialog) {
                    AlertDialog(
                        onDismissRequest = { showLangDialog = false },
                        title = { Text(stringResource(R.string.str_select_language)) },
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
                                Text(stringResource(R.string.str_cancel), color = Slate500)
                            }
                        }
                    )
                }
            }"""

if broken_block in content:
    content = content.replace(broken_block, "")
else:
    # try replacing with flexible spacing
    idx = content.find("if (showGlobalSettings) {")
    if idx != -1:
        start_idx = content.rfind("            ", 0, idx)
        end_idx = content.find("        }", content.find("if (showLangDialog) {", idx)) + 10
        content = content[:start_idx] + content[end_idx:]
    

# Inject it at line 383
inject_point = content.find("            if (showAdminAuthDialog) {")

ui_to_inject = """
            if (showGlobalSettings) {
                val locManager = LocalLocalizationManager.current
                val currentLang by locManager.currentLanguage.collectAsStateWithLifecycle()
                var showLangDialog by remember { mutableStateOf(false) }
                
                AlertDialog(
                    onDismissRequest = { showGlobalSettings = false },
                    title = { Text(stringResource(R.string.str_settings), fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
                                    Text(stringResource(R.string.str_language), color = Slate900, fontWeight = FontWeight.Medium)
                                }
                                Text(if (currentLang == "hi") "हिन्दी" else "English", color = Blue600, fontWeight = FontWeight.Medium)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showGlobalSettings = false }) {
                            Text(stringResource(R.string.str_close), color = Blue600)
                        }
                    }
                )
                
                if (showLangDialog) {
                    AlertDialog(
                        onDismissRequest = { showLangDialog = false },
                        title = { Text(stringResource(R.string.str_select_language)) },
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
                                Text(stringResource(R.string.str_cancel), color = Slate500)
                            }
                        }
                    )
                }
            }
"""

content = content[:inject_point] + ui_to_inject + content[inject_point:]

with open('app/src/main/java/com/example/MainActivity.kt', 'w', encoding='utf-8') as f:
    f.write(content)
