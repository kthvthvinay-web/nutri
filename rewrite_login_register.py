import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

# Define the new LanguageSelector
language_selector = """
@Composable
fun LanguageSelector(modifier: Modifier = Modifier) {
    val locManager = LocalLocalizationManager.current
    val currentLang by locManager.currentLanguage.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier, contentAlignment = Alignment.TopEnd) {
        Row(
            modifier = Modifier
                .clickable { expanded = true }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = Icons.Default.Language, contentDescription = "Language", tint = Slate600)
            Spacer(modifier = Modifier.width(4.dp))
            Text(if (currentLang == "hi") "हिन्दी ▼" else "English ▼", color = Slate600, fontWeight = FontWeight.Medium)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("English") },
                onClick = { locManager.setLanguage("en"); expanded = false }
            )
            DropdownMenuItem(
                text = { Text("हिन्दी") },
                onClick = { locManager.setLanguage("hi"); expanded = false }
            )
        }
    }
}
"""

if "fun LanguageSelector" not in content:
    content = content.replace("// 1. LOGIN SCREEN", language_selector + "\n// 1. LOGIN SCREEN")

# Next, we need to rewrite LoginScreen
# We can find the LoginScreen function block and replace it.
# Actually, since it's quite long, I'll extract the old LoginScreen and rewrite it.

login_pattern = re.compile(r'// 1\. LOGIN SCREEN.*?// 2\. REGISTRATION SCREEN', re.DOTALL)
new_login = """// 1. LOGIN SCREEN
@Composable
fun LoginScreen(viewModel: AppViewModel, authError: String?, onAdminClick: () -> Unit) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val registrationSuccess by viewModel.registrationSuccess.collectAsStateWithLifecycle()
    val lastRegisteredRole by viewModel.lastRegisteredRole.collectAsStateWithLifecycle()
    
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    
    // PATIENT | DOCTOR | HOSPITAL | ADMIN
    var activeTab by remember { mutableStateOf("PATIENT") }

    LaunchedEffect(registrationSuccess, lastRegisteredRole) {
        if (registrationSuccess) {
            if (lastRegisteredRole == "DOCTOR") {
                activeTab = "DOCTOR"
            } else if (lastRegisteredRole == "PATIENT") {
                activeTab = "PATIENT"
            } else if (lastRegisteredRole == "HOSPITAL") {
                activeTab = "HOSPITAL"
            } else if (lastRegisteredRole == "ADMIN") {
                activeTab = "ADMIN"
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    colors = listOf(Color(0xFFEEF2F6), Color(0xFFE2E8F0), Color(0xFFF8FAFC))
                )
            )
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) {
                focusManager.clearFocus()
            },
        contentAlignment = Alignment.Center
    ) {
        LanguageSelector(modifier = Modifier.align(Alignment.TopEnd))
        
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Elegant Handcrafted Medical Logo Mark
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            colors = listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8))
                        )
                    )
                    .padding(2.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        androidx.compose.ui.graphics.Brush.radialGradient(
                            colors = listOf(Color(0xFFEFF6FF), Color(0xFFDBEAFE))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MedicalServices,
                    contentDescription = null,
                    tint = Color(0xFF1D4ED8),
                    modifier = Modifier.size(28.dp)
                )
            }
            
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.str_nutrimonitor_145),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF1E293B),
                    letterSpacing = 2.sp
                )
                Text(
                    text = when (activeTab) {
                        "PATIENT" -> stringResource(R.string.str_patient_portal_146)
                        "DOCTOR" -> "Practitioner Workspace"
                        "HOSPITAL" -> "Hospital Management"
                        else -> "System Administrator"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = Color(0xFF64748B),
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Four portals in a 2x2 grid
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PortalCard("PATIENT", Icons.Default.Person, "Patient", activeTab, Modifier.weight(1f)) { activeTab = "PATIENT"; email = ""; password = ""; viewModel.resetRegistrationSuccess() }
                    PortalCard("DOCTOR", Icons.Default.MedicalServices, "Doctor", activeTab, Modifier.weight(1f)) { activeTab = "DOCTOR"; email = ""; password = ""; viewModel.resetRegistrationSuccess() }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PortalCard("HOSPITAL", Icons.Default.LocalHospital, "Hospital", activeTab, Modifier.weight(1f)) { activeTab = "HOSPITAL"; email = ""; password = ""; viewModel.resetRegistrationSuccess() }
                    PortalCard("ADMIN", Icons.Default.AdminPanelSettings, "Admin", activeTab, Modifier.weight(1f)) { activeTab = "ADMIN"; email = ""; password = ""; viewModel.resetRegistrationSuccess() }
                }
            }

            // Auth Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (registrationSuccess) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFECFDF5))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.CheckCircle, contentDescription = "Success", tint = Color(0xFF10B981), modifier = Modifier.size(20.dp))
                            Text(stringResource(R.string.str_registration_successful_150), color = Color(0xFF047857), fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        }
                    }

                    if (authError != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFEF2F2))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.ErrorOutline, contentDescription = "Error", tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                            Text(authError, color = Color(0xFFB91C1C), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; viewModel.clearAuthError() },
                        label = { Text(stringResource(R.string.str_email_address_151)) },
                        placeholder = { Text(if (activeTab == "HOSPITAL") "hospital@example.com" else "user@example.com") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().testTag("login_email"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF1E50FF),
                            unfocusedBorderColor = Color(0xFFE2E8F0)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; viewModel.clearAuthError() },
                        label = { Text(stringResource(R.string.str_password_152)) },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            val image = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(imageVector = image, contentDescription = if (passwordVisible) "Hide password" else "Show password")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("login_password"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF1E50FF),
                            unfocusedBorderColor = Color(0xFFE2E8F0)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                    
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(
                            text = "Forgot Password?",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1E50FF),
                            modifier = Modifier.clickable { /* Handle forgot password */ }
                        )
                    }

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            if (activeTab == "ADMIN") {
                                viewModel.loginAdminDialog(email, password, onSuccess = {
                                    email = ""
                                    password = ""
                                }, onFailure = {
                                    // Error will be shown in authError
                                })
                            } else {
                                viewModel.login(email.trim(), password)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E50FF)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("login_submit")
                    ) {
                        Text(stringResource(R.string.str_secure_login_153), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                    }

                    if (activeTab != "ADMIN") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.str_new_to_the_platform__101), color = Color(0xFF64748B), fontSize = 13.sp)
                            TextButton(onClick = { 
                                viewModel.setScreen("REGISTER") 
                                viewModel.clearAuthError()
                            }) {
                                Text(stringResource(R.string.str_create_account_102), color = Color(0xFF1E50FF), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PortalCard(id: String, icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, activeTab: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val isActive = activeTab == id
    val bgColor = if (isActive) Color(0xFF1A56DB) else Color.White
    val contentColor = if (isActive) Color.White else Color(0xFF4B5563)
    val borderColor = if (isActive) Color(0xFF1A56DB) else Color(0xFFE2E8F0)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(imageVector = icon, contentDescription = text, tint = contentColor, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = text, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = contentColor)
        }
    }
}

// 2. REGISTRATION SCREEN"""

content = login_pattern.sub(new_login, content)

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
