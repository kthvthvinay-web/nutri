new_code = """// 2. REGISTER SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(viewModel: AppViewModel, authError: String?) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val allDoctors by viewModel.allDoctors.collectAsStateWithLifecycle()
    val allHospitals by viewModel.allHospitals.collectAsStateWithLifecycle()

    var selectedRole by remember { mutableStateOf("PATIENT") }
    var localError by remember { mutableStateOf<String?>(null) }
    
    // Common fields
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    // Patient & Doctor specific
    var selectedHospital by remember { mutableStateOf<com.example.data.model.User?>(null) }
    
    // Patient specific
    var selectedDoctor by remember { mutableStateOf<com.example.data.model.User?>(null) }
    
    // Doctor specific
    var specialty by remember { mutableStateOf("") }
    
    // Hospital specific
    var hospitalType by remember { mutableStateOf("Private") }
    var registrationNumber by remember { mutableStateOf("") }
    var licenseNumber by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var pinCode by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var adminName by remember { mutableStateOf("") }
    var adminPhone by remember { mutableStateOf("") }
    var website by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    
    // Search states
    var hospitalSearchQuery by remember { mutableStateOf("") }
    var doctorSearchQuery by remember { mutableStateOf("") }
    var hospitalDropdownExpanded by remember { mutableStateOf(false) }
    var doctorDropdownExpanded by remember { mutableStateOf(false) }

    val filteredHospitals = remember(allHospitals, hospitalSearchQuery) {
        allHospitals.filter { 
            it.name.contains(hospitalSearchQuery, ignoreCase = true) || 
            (it.city?.contains(hospitalSearchQuery, ignoreCase = true) == true)
        }.sortedBy { it.name }
    }
    
    val availableDoctorsForHospital = remember(allDoctors, selectedHospital, doctorSearchQuery) {
        if (selectedHospital == null) emptyList()
        else allDoctors.filter { 
            it.assignedHospitalEmail == selectedHospital?.email &&
            (it.name.contains(doctorSearchQuery, ignoreCase = true) || it.clinicSpecialty.contains(doctorSearchQuery, ignoreCase = true))
        }.sortedBy { it.name }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate50)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.logout() }) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Slate800)
                }
                Text("Create Account", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Slate900)
            }
            
            // Role Selection
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFE2E8F0))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("PATIENT", "DOCTOR", "HOSPITAL").forEach { role ->
                    val isSelected = selectedRole == role
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) Color.White else Color.Transparent)
                            .clickable { selectedRole = role }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = role.replaceFirstChar { it.titlecase() },
                            color = if (isSelected) Blue600 else Slate600,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))

            val finalError = localError ?: authError
            if (finalError != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RedBg),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, RedBorder),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = "Error", tint = RedText, modifier = Modifier.size(20.dp))
                        Text(finalError, color = RedText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // COMMON FIELDS FOR PATIENT & DOCTOR (Hospital name logic handled differently)
                if (selectedRole != "HOSPITAL") {
                    item {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; localError = null },
                            label = { Text("Full Name") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it; localError = null },
                            label = { Text("Email Address") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; localError = null },
                            label = { Text("Password") },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, contentDescription = "Toggle")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
                
                // PATIENT & DOCTOR HOSPITAL SELECTION
                if (selectedRole == "PATIENT" || selectedRole == "DOCTOR") {
                    item {
                        Text("Hospital Assignment", fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
                    }
                    item {
                        ExposedDropdownMenuBox(
                            expanded = hospitalDropdownExpanded,
                            onExpandedChange = { hospitalDropdownExpanded = !hospitalDropdownExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedHospital?.name ?: hospitalSearchQuery,
                                onValueChange = { 
                                    hospitalSearchQuery = it
                                    if (selectedHospital != null && it != selectedHospital?.name) {
                                        selectedHospital = null // clear selection if typing
                                    }
                                    hospitalDropdownExpanded = true
                                },
                                label = { Text(if (selectedHospital == null) "Search Hospital" else "Selected Hospital") },
                                modifier = Modifier.menuAnchor().fillMaxWidth(),
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = hospitalDropdownExpanded) },
                                shape = RoundedCornerShape(12.dp)
                            )
                            ExposedDropdownMenu(
                                expanded = hospitalDropdownExpanded,
                                onDismissRequest = { hospitalDropdownExpanded = false }
                            ) {
                                filteredHospitals.forEach { hosp ->
                                    DropdownMenuItem(
                                        text = { 
                                            Column {
                                                Text(hosp.name, fontWeight = FontWeight.Bold)
                                                Text(hosp.city ?: "Unknown City", fontSize = 12.sp, color = Slate500)
                                            }
                                        },
                                        onClick = {
                                            selectedHospital = hosp
                                            hospitalSearchQuery = hosp.name
                                            hospitalDropdownExpanded = false
                                            selectedDoctor = null // reset doctor when hospital changes
                                        }
                                    )
                                }
                                if (filteredHospitals.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("No hospitals found") },
                                        onClick = {}
                                    )
                                }
                            }
                        }
                    }
                }

                // PATIENT DOCTOR SELECTION
                if (selectedRole == "PATIENT" && selectedHospital != null) {
                    item {
                        Text("Doctor Selection", fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
                    }
                    item {
                        ExposedDropdownMenuBox(
                            expanded = doctorDropdownExpanded,
                            onExpandedChange = { doctorDropdownExpanded = !doctorDropdownExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedDoctor?.name ?: doctorSearchQuery,
                                onValueChange = { 
                                    doctorSearchQuery = it
                                    if (selectedDoctor != null && it != selectedDoctor?.name) {
                                        selectedDoctor = null
                                    }
                                    doctorDropdownExpanded = true
                                },
                                label = { Text(if (selectedDoctor == null) "Search Doctor" else "Selected Doctor") },
                                modifier = Modifier.menuAnchor().fillMaxWidth(),
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = doctorDropdownExpanded) },
                                shape = RoundedCornerShape(12.dp)
                            )
                            ExposedDropdownMenu(
                                expanded = doctorDropdownExpanded,
                                onDismissRequest = { doctorDropdownExpanded = false }
                            ) {
                                availableDoctorsForHospital.forEach { doc ->
                                    DropdownMenuItem(
                                        text = { 
                                            Column {
                                                Text(doc.name, fontWeight = FontWeight.Bold)
                                                Text(doc.clinicSpecialty, fontSize = 12.sp, color = Slate500)
                                            }
                                        },
                                        onClick = {
                                            selectedDoctor = doc
                                            doctorSearchQuery = doc.name
                                            doctorDropdownExpanded = false
                                        }
                                    )
                                }
                                if (availableDoctorsForHospital.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("No doctors found for this hospital") },
                                        onClick = {}
                                    )
                                }
                            }
                        }
                    }
                }

                // DOCTOR SPECIFIC
                if (selectedRole == "DOCTOR") {
                    item {
                        OutlinedTextField(
                            value = specialty,
                            onValueChange = { specialty = it },
                            label = { Text("Specialization") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                // HOSPITAL SPECIFIC
                if (selectedRole == "HOSPITAL") {
                    item {
                        Text("Hospital Details", fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
                    }
                    item {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; localError = null },
                            label = { Text("Hospital Name") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(modifier = Modifier.weight(1f)) {
                                var typeExpanded by remember { mutableStateOf(false) }
                                ExposedDropdownMenuBox(
                                    expanded = typeExpanded,
                                    onExpandedChange = { typeExpanded = !typeExpanded }
                                ) {
                                    OutlinedTextField(
                                        value = hospitalType,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Hospital Type") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    ExposedDropdownMenu(
                                        expanded = typeExpanded,
                                        onDismissRequest = { typeExpanded = false }
                                    ) {
                                        listOf("Private", "Government", "Clinic", "Trust").forEach { type ->
                                            DropdownMenuItem(
                                                text = { Text(type) },
                                                onClick = { hospitalType = type; typeExpanded = false }
                                            )
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = registrationNumber,
                                onValueChange = { registrationNumber = it },
                                label = { Text("Reg. Number") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = licenseNumber,
                            onValueChange = { licenseNumber = it },
                            label = { Text("Medical License Number") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    
                    item {
                        Text("Contact & Location", fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
                    }
                    item {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it; localError = null },
                            label = { Text("Hospital Email") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it },
                            label = { Text("Hospital Phone Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Address") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = city,
                                onValueChange = { city = it },
                                label = { Text("City") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = state,
                                onValueChange = { state = it },
                                label = { Text("State") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = country,
                                onValueChange = { country = it },
                                label = { Text("Country") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = pinCode,
                                onValueChange = { pinCode = it },
                                label = { Text("PIN Code") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                    
                    item {
                        Text("Administration", fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
                    }
                    item {
                        OutlinedTextField(
                            value = adminName,
                            onValueChange = { adminName = it },
                            label = { Text("Administrator Name") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = adminPhone,
                            onValueChange = { adminPhone = it },
                            label = { Text("Administrator Phone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = website,
                            onValueChange = { website = it },
                            label = { Text("Website (Optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    
                    item {
                        Text("Security", fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
                    }
                    item {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; localError = null },
                            label = { Text("Password") },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, contentDescription = "Toggle")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it; localError = null },
                            label = { Text("Confirm Password") },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                // Register button
                item {
                    Button(
                        onClick = {
                            if (name.isBlank() || email.isBlank() || password.isBlank()) {
                                localError = "Please fill out all required fields."
                                return@Button
                            }
                            if (selectedRole == "HOSPITAL") {
                                if (password != confirmPassword) {
                                    localError = "Passwords do not match."
                                    return@Button
                                }
                                viewModel.register(
                                    name = name.trim(), 
                                    email = email.trim(), 
                                    passwordHash = password.trim(), 
                                    role = selectedRole,
                                    hospitalType = hospitalType,
                                    registrationNumber = registrationNumber.trim(),
                                    licenseNumber = licenseNumber.trim(),
                                    address = address.trim(),
                                    city = city.trim(),
                                    state = state.trim(),
                                    country = country.trim(),
                                    pinCode = pinCode.trim(),
                                    phoneNumber = phoneNumber.trim(),
                                    website = website.trim(),
                                    adminName = adminName.trim(),
                                    adminPhone = adminPhone.trim()
                                )
                            } else if (selectedRole == "DOCTOR") {
                                if (selectedHospital == null) {
                                    localError = "Please select a Hospital."
                                    return@Button
                                }
                                viewModel.register(
                                    name = name.trim(), 
                                    email = email.trim(), 
                                    passwordHash = password.trim(), 
                                    role = selectedRole, 
                                    clinicSpecialty = specialty.trim(),
                                    assignedHospitalEmail = selectedHospital?.email,
                                    hospitalName = selectedHospital?.name ?: ""
                                )
                            } else {
                                // PATIENT
                                if (selectedHospital == null) {
                                    localError = "Please select a Hospital."
                                    return@Button
                                }
                                if (selectedDoctor == null) {
                                    localError = "Please select a Doctor."
                                    return@Button
                                }
                                viewModel.register(
                                    name = name.trim(), 
                                    email = email.trim(), 
                                    passwordHash = password.trim(), 
                                    role = selectedRole,
                                    targetDoctorEmail = selectedDoctor?.email,
                                    assignedHospitalEmail = selectedHospital?.email,
                                    hospitalName = selectedHospital?.name ?: ""
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(bottom = 16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Create ${selectedRole.lowercase().replaceFirstChar { it.titlecase() }} Account", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
"""

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

import re

# Split by the old RegisterScreen and replace it
# First find the exact index of "fun RegisterScreen("
start_idx = content.find("fun RegisterScreen(viewModel: AppViewModel, authError: String?) {")
end_idx = content.find("// 3. PATIENT HOME WINDOW")

if start_idx != -1 and end_idx != -1:
    # Need to go back a bit to grab the // 2. REGISTER SCREEN if it exists, but we can just slice from start_idx
    part1 = content[:start_idx]
    part3 = content[end_idx:]
    
    # We also need to strip any @Composable annotations immediately before start_idx
    # It's easier to just do a regex replace
    
    new_content = part1[:part1.rfind("@Composable") - 43] + new_code + part3
    with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
        f.write(new_content)
else:
    print("Could not find boundaries")
