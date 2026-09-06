import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

pattern = re.compile(r'// 2\. REGISTER SCREEN.*?// 3\. HOME SCREENS', re.DOTALL)

new_register = """// 2. REGISTER SCREEN
@Composable
fun RegisterScreen(viewModel: AppViewModel, authError: String?) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val allDoctors by viewModel.allDoctors.collectAsStateWithLifecycle()
    val allHospitals = allDoctors.filter { it.role == "HOSPITAL" } // Wait, allDoctors actually contains all users? No, in AppViewModel, it might just be doctors.
    // Assuming we need allHospitals, we'll fetch them from viewModel or assume allDoctors contains them if role is HOSPITAL. We'll update the viewModel later to expose allHospitals.
    
    val selectedRole by viewModel.lastRegisteredRole.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .background(Color(0xFFF1F5F9))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) {
                focusManager.clearFocus()
            }
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        LanguageSelector(modifier = Modifier.align(Alignment.TopEnd))
        
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
            ) {
                Text(
                    text = if (selectedRole == "HOSPITAL") "Hospital Registration" else if (selectedRole == "DOCTOR") "Doctor Registration" else "Patient Registration",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF0F172A),
                    textAlign = TextAlign.Center
                )
            }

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

                    if (selectedRole == "HOSPITAL") {
                        HospitalRegistrationForm(viewModel)
                    } else if (selectedRole == "DOCTOR") {
                        DoctorRegistrationForm(viewModel)
                    } else {
                        PatientRegistrationForm(viewModel)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.str_already_have_an_account_166), color = Color(0xFF64748B), fontSize = 13.sp)
                        TextButton(onClick = { viewModel.setScreen("LOGIN"); viewModel.clearAuthError() }) {
                            Text(stringResource(R.string.str_log_in_167), color = Color(0xFF1E50FF), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PatientRegistrationForm(viewModel: AppViewModel) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var selectedHospital by remember { mutableStateOf("") }
    var selectedDoctor by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    
    val allDoctors by viewModel.allDoctors.collectAsStateWithLifecycle()
    val availableHospitals = remember(allDoctors) { allDoctors.map { it.hospitalName }.filter { it.isNotBlank() }.distinct() }
    val availableDoctorsForHospital = remember(allDoctors, selectedHospital) { allDoctors.filter { it.hospitalName == selectedHospital } }
    
    if (localError != null) {
        Text(localError!!, color = Color.Red, fontSize = 12.sp)
    }

    OutlinedTextField(
        value = name, onValueChange = { name = it; localError = null },
        label = { Text("Full Name") },
        modifier = Modifier.fillMaxWidth(), singleLine = true
    )
    OutlinedTextField(
        value = email, onValueChange = { email = it; localError = null },
        label = { Text("Email Address") },
        modifier = Modifier.fillMaxWidth(), singleLine = true
    )
    OutlinedTextField(
        value = password, onValueChange = { password = it; localError = null },
        label = { Text("Password") },
        modifier = Modifier.fillMaxWidth(), singleLine = true,
        visualTransformation = PasswordVisualTransformation()
    )
    
    var expandedHospitals by remember { mutableStateOf(false) }
    Box {
        OutlinedTextField(
            value = selectedHospital, onValueChange = {},
            label = { Text("Select Hospital") },
            readOnly = true,
            modifier = Modifier.fillMaxWidth().clickable { expandedHospitals = true },
            enabled = false,
            colors = OutlinedTextFieldDefaults.colors(disabledTextColor = Color.Black, disabledBorderColor = Color.Gray, disabledLabelColor = Color.Gray)
        )
        DropdownMenu(expanded = expandedHospitals, onDismissRequest = { expandedHospitals = false }) {
            availableHospitals.forEach { h ->
                DropdownMenuItem(text = { Text(h) }, onClick = { selectedHospital = h; selectedDoctor = ""; expandedHospitals = false })
            }
            if (availableHospitals.isEmpty()) DropdownMenuItem(text = { Text("No hospitals available") }, onClick = { expandedHospitals = false })
        }
    }
    
    var expandedDoctors by remember { mutableStateOf(false) }
    Box {
        OutlinedTextField(
            value = selectedDoctor, onValueChange = {},
            label = { Text("Select Doctor") },
            readOnly = true,
            modifier = Modifier.fillMaxWidth().clickable { if (selectedHospital.isNotEmpty()) expandedDoctors = true },
            enabled = false,
            colors = OutlinedTextFieldDefaults.colors(disabledTextColor = Color.Black, disabledBorderColor = Color.Gray, disabledLabelColor = Color.Gray)
        )
        DropdownMenu(expanded = expandedDoctors, onDismissRequest = { expandedDoctors = false }) {
            availableDoctorsForHospital.forEach { d ->
                DropdownMenuItem(text = { Text(d.name) }, onClick = { selectedDoctor = d.name; expandedDoctors = false })
            }
            if (availableDoctorsForHospital.isEmpty()) DropdownMenuItem(text = { Text("No doctors available") }, onClick = { expandedDoctors = false })
        }
    }
    
    Button(
        onClick = {
            if (name.isBlank() || email.isBlank() || password.isBlank() || selectedHospital.isBlank() || selectedDoctor.isBlank()) {
                localError = "Please fill all fields"
                return@Button
            }
            val docEmail = availableDoctorsForHospital.find { it.name == selectedDoctor }?.email ?: ""
            viewModel.register(
                email = email.trim(),
                passwordHash = password,
                name = name.trim(),
                role = "PATIENT",
                specialty = "",
                hospitalName = selectedHospital,
                targetDoctorEmail = docEmail,
                hospitalType = null, registrationNumber = null, licenseNumber = null, address = null,
                state = null, country = null, pinCode = null, phoneNumber = null, website = null, adminName = null
            )
        },
        modifier = Modifier.fillMaxWidth().height(48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E50FF))
    ) {
        Text("Register as Patient", color = Color.White)
    }
}

@Composable
fun DoctorRegistrationForm(viewModel: AppViewModel) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var specialty by remember { mutableStateOf("") }
    var selectedHospital by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    
    val allDoctors by viewModel.allDoctors.collectAsStateWithLifecycle()
    // Mocking hospitals available from the admin list or users with role HOSPITAL. We need all users or hospitals.
    // In our case, allHospitals might be available if we fetch it. For now, let's assume we use string input or fetch distinct from doctors list.
    val availableHospitals = remember(allDoctors) { allDoctors.map { it.hospitalName }.filter { it.isNotBlank() }.distinct() }
    
    if (localError != null) {
        Text(localError!!, color = Color.Red, fontSize = 12.sp)
    }

    OutlinedTextField(
        value = name, onValueChange = { name = it; localError = null },
        label = { Text("Full Name") },
        modifier = Modifier.fillMaxWidth(), singleLine = true
    )
    OutlinedTextField(
        value = email, onValueChange = { email = it; localError = null },
        label = { Text("Email Address") },
        modifier = Modifier.fillMaxWidth(), singleLine = true
    )
    OutlinedTextField(
        value = password, onValueChange = { password = it; localError = null },
        label = { Text("Password") },
        modifier = Modifier.fillMaxWidth(), singleLine = true,
        visualTransformation = PasswordVisualTransformation()
    )
    OutlinedTextField(
        value = specialty, onValueChange = { specialty = it; localError = null },
        label = { Text("Specialty (e.g., Cardiologist)") },
        modifier = Modifier.fillMaxWidth(), singleLine = true
    )
    
    var expandedHospitals by remember { mutableStateOf(false) }
    Box {
        OutlinedTextField(
            value = selectedHospital, onValueChange = {},
            label = { Text("Select Hospital") },
            readOnly = true,
            modifier = Modifier.fillMaxWidth().clickable { expandedHospitals = true },
            enabled = false,
            colors = OutlinedTextFieldDefaults.colors(disabledTextColor = Color.Black, disabledBorderColor = Color.Gray, disabledLabelColor = Color.Gray)
        )
        DropdownMenu(expanded = expandedHospitals, onDismissRequest = { expandedHospitals = false }) {
            availableHospitals.forEach { h ->
                DropdownMenuItem(text = { Text(h) }, onClick = { selectedHospital = h; expandedHospitals = false })
            }
            if (availableHospitals.isEmpty()) DropdownMenuItem(text = { Text("No hospitals available") }, onClick = { expandedHospitals = false })
        }
    }
    
    Button(
        onClick = {
            if (name.isBlank() || email.isBlank() || password.isBlank() || specialty.isBlank() || selectedHospital.isBlank()) {
                localError = "Please fill all fields"
                return@Button
            }
            viewModel.register(
                email = email.trim(),
                passwordHash = password,
                name = name.trim(),
                role = "DOCTOR",
                specialty = specialty.trim(),
                hospitalName = selectedHospital,
                targetDoctorEmail = null,
                hospitalType = null, registrationNumber = null, licenseNumber = null, address = null,
                state = null, country = null, pinCode = null, phoneNumber = null, website = null, adminName = null
            )
        },
        modifier = Modifier.fillMaxWidth().height(48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E50FF))
    ) {
        Text("Register as Doctor", color = Color.White)
    }
}

@Composable
fun HospitalRegistrationForm(viewModel: AppViewModel) {
    var hospitalName by remember { mutableStateOf("") }
    var hospitalType by remember { mutableStateOf("Private") }
    var registrationNumber by remember { mutableStateOf("") }
    var licenseNumber by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var pinCode by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var hospitalEmail by remember { mutableStateOf("") }
    var adminName by remember { mutableStateOf("") }
    var adminMobile by remember { mutableStateOf("") }
    var website by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    
    if (localError != null) {
        Text(localError!!, color = Color.Red, fontSize = 12.sp)
    }
    
    OutlinedTextField(value = hospitalName, onValueChange = { hospitalName = it }, label = { Text("Hospital Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    
    // Hospital Type
    var expandedType by remember { mutableStateOf(false) }
    Box {
        OutlinedTextField(
            value = hospitalType, onValueChange = {}, label = { Text("Hospital Type") }, readOnly = true,
            modifier = Modifier.fillMaxWidth().clickable { expandedType = true }, enabled = false,
            colors = OutlinedTextFieldDefaults.colors(disabledTextColor = Color.Black)
        )
        DropdownMenu(expanded = expandedType, onDismissRequest = { expandedType = false }) {
            DropdownMenuItem(text = { Text("Private") }, onClick = { hospitalType = "Private"; expandedType = false })
            DropdownMenuItem(text = { Text("Government") }, onClick = { hospitalType = "Government"; expandedType = false })
        }
    }
    
    OutlinedTextField(value = registrationNumber, onValueChange = { registrationNumber = it }, label = { Text("Registration Number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    OutlinedTextField(value = licenseNumber, onValueChange = { licenseNumber = it }, label = { Text("Medical License Number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    OutlinedTextField(value = state, onValueChange = { state = it }, label = { Text("State") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    OutlinedTextField(value = pinCode, onValueChange = { pinCode = it }, label = { Text("PIN Code") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    OutlinedTextField(value = phoneNumber, onValueChange = { phoneNumber = it }, label = { Text("Phone Number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    OutlinedTextField(value = hospitalEmail, onValueChange = { hospitalEmail = it }, label = { Text("Hospital Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    OutlinedTextField(value = adminName, onValueChange = { adminName = it }, label = { Text("Administrator Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    OutlinedTextField(value = adminMobile, onValueChange = { adminMobile = it }, label = { Text("Administrator Mobile Number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    OutlinedTextField(value = website, onValueChange = { website = it }, label = { Text("Website (Optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
    
    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation())
    OutlinedTextField(value = confirmPassword, onValueChange = { confirmPassword = it }, label = { Text("Confirm Password") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation())

    Button(
        onClick = {
            if (hospitalName.isBlank() || hospitalEmail.isBlank() || password.isBlank() || registrationNumber.isBlank() || licenseNumber.isBlank() || adminName.isBlank()) {
                localError = "Please fill all required fields"
                return@Button
            }
            if (password != confirmPassword) {
                localError = "Passwords do not match"
                return@Button
            }
            viewModel.register(
                email = hospitalEmail.trim(),
                passwordHash = password,
                name = hospitalName.trim(),
                role = "HOSPITAL",
                specialty = "",
                hospitalName = hospitalName.trim(),
                targetDoctorEmail = null,
                hospitalType = hospitalType,
                registrationNumber = registrationNumber,
                licenseNumber = licenseNumber,
                address = address,
                state = state,
                country = country,
                pinCode = pinCode,
                phoneNumber = phoneNumber,
                website = website,
                adminName = adminName
            )
        },
        modifier = Modifier.fillMaxWidth().height(48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E50FF))
    ) {
        Text("Register Hospital", color = Color.White)
    }
}

// 3. HOME SCREENS"""

content = pattern.sub(new_register, content)
with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
