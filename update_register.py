import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

# Replace the variables
content = content.replace('var isDoctor by remember { mutableStateOf(false) }', 'var selectedRole by remember { mutableStateOf("PATIENT") }')

# The elegant switcher for Patient / Doctor
# Let's find the Row with the switcher and replace it
switcher_regex = re.compile(r'// Elegant Switcher for Patient / Doctor\s*Row\(\s*modifier = Modifier\s*\.fillMaxWidth\(\)\s*\.height\(48\.dp\).*?// Role-specific fields', re.DOTALL)

new_switcher = """// Role Selection Dropdown or Radio Group
            var expandedRole by remember { mutableStateOf(false) }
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
            
            // Role-specific fields"""

if switcher_regex.search(content):
    content = switcher_regex.sub(new_switcher, content)
else:
    print("Switcher regex not found")

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
