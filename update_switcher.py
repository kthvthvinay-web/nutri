import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

content = content.replace('var isDoctor by remember { mutableStateOf(false) }', 'var selectedRole by remember { mutableStateOf("PATIENT") }')

pattern = re.compile(r'// Elegant Switcher for Patient / Doctor.*?// Elegant Card Container', re.DOTALL)
new_switcher = """// Role Selection Dropdown
            var expandedRole by remember { mutableStateOf(false) }
            @OptIn(ExperimentalMaterial3Api::class)
            ExposedDropdownMenuBox(
                expanded = expandedRole,
                onExpandedChange = { expandedRole = !expandedRole }
            ) {
                OutlinedTextField(
                    value = selectedRole,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Registration Type") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedRole) },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                ExposedDropdownMenu(
                    expanded = expandedRole,
                    onDismissRequest = { expandedRole = false }
                ) {
                    listOf("PATIENT", "DOCTOR", "HOSPITAL").forEach { role ->
                        DropdownMenuItem(
                            text = { Text(role) },
                            onClick = {
                                selectedRole = role
                                expandedRole = false
                            }
                        )
                    }
                }
            }
            
            // Elegant Card Container"""

if pattern.search(content):
    content = pattern.sub(new_switcher, content)
else:
    print("Pattern not found")
    
# also replace all !isDoctor with selectedRole == "PATIENT"
# wait, there are places where !isDoctor is used.
content = content.replace('if (!isDoctor) ', 'if (selectedRole == "PATIENT") ')
content = content.replace('if (isDoctor)', 'if (selectedRole == "DOCTOR")')
content = content.replace('if (isDoctor) ', 'if (selectedRole == "DOCTOR") ')
content = content.replace('!isDoctor', 'selectedRole == "PATIENT"')
content = content.replace('isDoctor', 'selectedRole == "DOCTOR"')


with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
