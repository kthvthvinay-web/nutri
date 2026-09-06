import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

# Replace HospitalHomeScreen entirely
start_idx = content.find("fun HospitalHomeScreen(viewModel: AppViewModel) {")

if start_idx != -1:
    part1 = content[:start_idx]
    # Remove the @Composable annotation if it's there
    new_hospital_code = """@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HospitalHomeScreen(viewModel: AppViewModel) {
    val allDoctors by viewModel.allDoctors.collectAsStateWithLifecycle()
    val allPatients by viewModel.allPatients.collectAsStateWithLifecycle()
    val allCalls by viewModel.allCalls.collectAsStateWithLifecycle()
    val allLogs by viewModel.allFoodLogs.collectAsStateWithLifecycle()
    
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val hospitalEmail = currentUser?.email ?: ""
    val hospitalName = currentUser?.name ?: ""
    
    // Doctors belonging to this hospital
    val hospitalDoctors = allDoctors.filter { it.assignedHospitalEmail == hospitalEmail || it.hospitalName == hospitalName }
    
    // Patients belonging to this hospital (either assigned to the hospital directly, or assigned to one of its doctors)
    val hospitalPatients = allPatients.filter { pat ->
        pat.assignedHospitalEmail == hospitalEmail || 
        pat.hospitalName == hospitalName || 
        hospitalDoctors.any { doc -> doc.email == pat.connectedDoctorEmail }
    }
    
    var selectedTab by remember { mutableStateOf("OVERVIEW") }
    
    var selectedDoctorForDetails by remember { mutableStateOf<com.example.data.model.User?>(null) }
    var selectedPatientForDetails by remember { mutableStateOf<com.example.data.model.User?>(null) }
    
    if (selectedPatientForDetails != null) {
        PatientDetailsDialog(
            patient = selectedPatientForDetails!!,
            viewModel = viewModel,
            onDismiss = { selectedPatientForDetails = null }
        )
    }

    if (selectedDoctorForDetails != null) {
        HospitalDoctorDetailsDialog(
            doctor = selectedDoctorForDetails!!,
            hospitalPatients = hospitalPatients,
            allCalls = allCalls,
            onDismiss = { selectedDoctorForDetails = null },
            onViewPatient = { selectedPatientForDetails = it }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocalHospital, contentDescription = null, tint = Blue600)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(hospitalName, fontWeight = FontWeight.Bold, color = Slate900)
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.logout() }) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Logout", tint = RedText)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = BackgroundSlate
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            ScrollableTabRow(
                selectedTabIndex = when (selectedTab) {
                    "OVERVIEW" -> 0
                    "DOCTORS" -> 1
                    "PATIENTS" -> 2
                    else -> 0
                },
                containerColor = Color.White,
                contentColor = Blue600,
                edgePadding = 0.dp
            ) {
                Tab(selected = selectedTab == "OVERVIEW", onClick = { selectedTab = "OVERVIEW" }) {
                    Text("Overview", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
                }
                Tab(selected = selectedTab == "DOCTORS", onClick = { selectedTab = "DOCTORS" }) {
                    Text("Doctor Management", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
                }
                Tab(selected = selectedTab == "PATIENTS", onClick = { selectedTab = "PATIENTS" }) {
                    Text("Patient Directory", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
                }
            }
            
            Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                when (selectedTab) {
                    "OVERVIEW" -> HospitalOverviewTab(hospitalDoctors, hospitalPatients, allCalls)
                    "DOCTORS" -> HospitalDoctorsTab(hospitalDoctors, hospitalPatients, allCalls, onDoctorClick = { selectedDoctorForDetails = it }, viewModel = viewModel)
                    "PATIENTS" -> HospitalPatientsTab(hospitalPatients, hospitalDoctors, onPatientClick = { selectedPatientForDetails = it })
                }
            }
        }
    }
}

@Composable
fun HospitalOverviewTab(
    doctors: List<com.example.data.model.User>, 
    patients: List<com.example.data.model.User>,
    calls: List<com.example.data.model.CallSession>
) {
    val doctorsOnline = doctors.count { it.isOnline }
    val doctorsOffline = doctors.size - doctorsOnline
    val pendingDoctors = doctors.count { !it.approved }
    val pendingPatients = patients.count { !it.approved }
    
    val todayCalls = calls.count { 
        val diff = System.currentTimeMillis() - it.timestamp
        diff < 86400000 && it.status == "COMPLETED" && doctors.any { d -> d.email == it.doctorEmail }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Text("Hospital Analytics", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Slate900)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AnalyticsCard(title = "Total Doctors", value = "${doctors.size}", icon = Icons.Default.MedicalServices, color = Blue600, modifier = Modifier.weight(1f))
                AnalyticsCard(title = "Total Patients", value = "${patients.size}", icon = Icons.Default.People, color = GreenBorder, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AnalyticsCard(title = "Doctors Online", value = "$doctorsOnline", icon = Icons.Default.Wifi, color = GreenBorder, modifier = Modifier.weight(1f))
                AnalyticsCard(title = "Doctors Offline", value = "$doctorsOffline", icon = Icons.Default.WifiOff, color = Slate400, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AnalyticsCard(title = "Pending Doctors", value = "$pendingDoctors", icon = Icons.Default.HowToReg, color = YellowBorder, modifier = Modifier.weight(1f))
                AnalyticsCard(title = "Pending Patients", value = "$pendingPatients", icon = Icons.Default.PendingActions, color = YellowBorder, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AnalyticsCard(title = "Video Calls Today", value = "$todayCalls", icon = Icons.Default.VideoCall, color = Purple500, modifier = Modifier.weight(1f))
                AnalyticsCard(title = "Total Consultations", value = "${patients.sumOf { it.appointmentsCount }}", icon = Icons.Default.Event, color = Blue600, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun AnalyticsCard(title: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.height(110.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Text(title, fontSize = 13.sp, color = Slate500, fontWeight = FontWeight.Medium, maxLines = 2, modifier = Modifier.weight(1f))
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            }
            Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Slate900)
        }
    }
}

@Composable
fun HospitalDoctorsTab(
    doctors: List<com.example.data.model.User>,
    patients: List<com.example.data.model.User>,
    calls: List<com.example.data.model.CallSession>,
    onDoctorClick: (com.example.data.model.User) -> Unit,
    viewModel: AppViewModel
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredDoctors = doctors.filter { it.name.contains(searchQuery, ignoreCase = true) || it.clinicSpecialty.contains(searchQuery, ignoreCase = true) }
    
    val pendingDoctors = filteredDoctors.filter { !it.approved }
    val activeDoctors = filteredDoctors.filter { it.approved && !it.isSuspended }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search doctors by name or specialty...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White, 
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = Blue600,
                    unfocusedBorderColor = Slate200
                )
            )
        }
        
        if (pendingDoctors.isNotEmpty()) {
            item {
                Text("Pending Approvals (${pendingDoctors.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = YellowBorder, modifier = Modifier.padding(top = 8.dp))
            }
            items(pendingDoctors) { doc ->
                DoctorManagementCard(doc, patients, calls, onDoctorClick, isPending = true, viewModel = viewModel)
            }
        }
        
        item {
            Text("Active Doctors (${activeDoctors.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Slate900, modifier = Modifier.padding(top = 8.dp))
        }
        items(activeDoctors) { doc ->
            DoctorManagementCard(doc, patients, calls, onDoctorClick, isPending = false, viewModel = viewModel)
        }
        
        if (filteredDoctors.isEmpty()) {
            item {
                Text("No doctors found.", color = Slate500, modifier = Modifier.padding(16.dp))
            }
        }
    }
}

@Composable
fun DoctorManagementCard(
    doc: com.example.data.model.User, 
    allPatients: List<com.example.data.model.User>,
    allCalls: List<com.example.data.model.CallSession>,
    onClick: (com.example.data.model.User) -> Unit,
    isPending: Boolean,
    viewModel: AppViewModel
) {
    val docPatients = allPatients.count { it.connectedDoctorEmail == doc.email }
    val pendingDocPatients = allPatients.count { it.connectedDoctorEmail == doc.email && !it.approved }
    val docCallsToday = allCalls.count { it.doctorEmail == doc.email && it.status == "COMPLETED" && (System.currentTimeMillis() - it.timestamp < 86400000) }

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick(doc) },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Avatar Placeholder
                Box(
                    modifier = Modifier.size(56.dp).clip(CircleShape).background(Blue100),
                    contentAlignment = Alignment.Center
                ) {
                    Text(doc.name.take(1).uppercase(), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Blue600)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(doc.name, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Slate900)
                    Text(doc.clinicSpecialty.ifBlank { "General" }, fontSize = 14.sp, color = Slate500)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (doc.isOnline) GreenBorder else Slate400))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (doc.isOnline) "Online" else "Offline", fontSize = 12.sp, color = if (doc.isOnline) GreenText else Slate500, fontWeight = FontWeight.Medium)
                    }
                }
                if (isPending) {
                    Row {
                        IconButton(onClick = { viewModel.approveDoctor(doc.email) }, modifier = Modifier.background(GreenBg, CircleShape)) {
                            Icon(Icons.Default.Check, contentDescription = "Approve", tint = GreenBorder)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(onClick = { viewModel.deleteUser(doc.email) }, modifier = Modifier.background(RedBg, CircleShape)) {
                            Icon(Icons.Default.Close, contentDescription = "Reject", tint = RedBorder)
                        }
                    }
                }
            }
            if (!isPending) {
                Divider(modifier = Modifier.padding(vertical = 12.dp), color = Slate100)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$docPatients", fontWeight = FontWeight.Bold, color = Slate900)
                        Text("Assigned", fontSize = 11.sp, color = Slate500)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$pendingDocPatients", fontWeight = FontWeight.Bold, color = YellowBorder)
                        Text("Pending", fontSize = 11.sp, color = Slate500)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$docCallsToday", fontWeight = FontWeight.Bold, color = Purple500)
                        Text("Calls Today", fontSize = 11.sp, color = Slate500)
                    }
                }
            }
        }
    }
}

@Composable
fun HospitalPatientsTab(
    patients: List<com.example.data.model.User>,
    doctors: List<com.example.data.model.User>,
    onPatientClick: (com.example.data.model.User) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredPatients = patients.filter { it.name.contains(searchQuery, ignoreCase = true) || it.patientId?.contains(searchQuery, ignoreCase = true) == true }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search patients by name or ID...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White, 
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = Blue600,
                    unfocusedBorderColor = Slate200
                )
            )
        }
        
        items(filteredPatients) { pat ->
            val doc = doctors.find { it.email == pat.connectedDoctorEmail }
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onPatientClick(pat) },
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(Slate100), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = Slate400)
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pat.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Slate900)
                        Text("ID: ${pat.patientId ?: "N/A"}", fontSize = 13.sp, color = Slate500)
                        if (!pat.approved) {
                            Text("Pending Approval", fontSize = 11.sp, color = YellowBorder, fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Assigned To:", fontSize = 11.sp, color = Slate500)
                        Text(doc?.name ?: "Unassigned", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Blue600)
                    }
                }
            }
        }
        
        if (filteredPatients.isEmpty()) {
            item {
                Text("No patients found.", color = Slate500, modifier = Modifier.padding(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HospitalDoctorDetailsDialog(
    doctor: com.example.data.model.User,
    hospitalPatients: List<com.example.data.model.User>,
    allCalls: List<com.example.data.model.CallSession>,
    onDismiss: () -> Unit,
    onViewPatient: (com.example.data.model.User) -> Unit
) {
    val assignedPatients = hospitalPatients.filter { it.connectedDoctorEmail == doctor.email }
    
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = BackgroundSlate
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                TopAppBar(
                    title = { Text("Doctor Details", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
                )
                
                LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(modifier = Modifier.size(80.dp).clip(CircleShape).background(Blue100), contentAlignment = Alignment.Center) {
                                    Text(doctor.name.take(1).uppercase(), fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Blue600)
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(doctor.name, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Slate900)
                                Text(doctor.clinicSpecialty.ifBlank { "General Medicine" }, fontSize = 16.sp, color = Slate500)
                                
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(if (doctor.isOnline) GreenBorder else Slate400))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (doctor.isOnline) "Currently Online" else "Offline", fontWeight = FontWeight.Bold, color = if (doctor.isOnline) GreenText else Slate500)
                                }
                            }
                        }
                    }
                    
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Contact Information", fontWeight = FontWeight.Bold, color = Slate900)
                                Divider(color = Slate100)
                                DetailRow("Email", doctor.email)
                                DetailRow("Phone", doctor.phoneNumber ?: "Not provided")
                                DetailRow("License", doctor.licenseNumber ?: "Not provided")
                            }
                        }
                    }
                    
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Work Statistics", fontWeight = FontWeight.Bold, color = Slate900)
                                Divider(color = Slate100)
                                DetailRow("Total Assigned Patients", "${assignedPatients.size}")
                                DetailRow("Pending Patients", "${assignedPatients.count { !it.approved }}")
                                DetailRow("Total Consultations", "${doctor.appointmentsCount}")
                                DetailRow("Video Calls Today", "${allCalls.count { it.doctorEmail == doctor.email && it.status == "COMPLETED" && (System.currentTimeMillis() - it.timestamp < 86400000) }}")
                            }
                        }
                    }
                    
                    item {
                        Text("Assigned Patients", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Slate900, modifier = Modifier.padding(top = 8.dp))
                    }
                    
                    items(assignedPatients) { pat ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onViewPatient(pat) },
                            colors = CardDefaults.cardColors(containerColor = Color.White)
                        ) {
                            Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = Slate400)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pat.name, fontWeight = FontWeight.Bold, color = Slate900)
                                    Text("ID: ${pat.patientId ?: "N/A"}", fontSize = 12.sp, color = Slate500)
                                }
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "View", tint = Slate300)
                            }
                        }
                    }
                    
                    if (assignedPatients.isEmpty()) {
                        item {
                            Text("No patients assigned to this doctor.", color = Slate500, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }
    }
}
"""
    
    # We strip any @Composable annotations that might precede the function declaration if any
    prefix_to_strip = part1.rfind("@Composable")
    if prefix_to_strip > part1.rfind("}"):
        part1 = part1[:prefix_to_strip]
        
    new_content = part1 + new_hospital_code
    with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
        f.write(new_content)
else:
    print("Could not find HospitalHomeScreen")
