import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

# We will replace fun HospitalHomeScreen
pattern = re.compile(r'@OptIn\(ExperimentalMaterial3Api::class\)\s*@Composable\s*fun HospitalHomeScreen\(viewModel: AppViewModel\).*?EOF', re.DOTALL)
# Wait, EOF was just the string I used to create it, not in the code itself!

pattern = re.compile(r'@OptIn\(ExperimentalMaterial3Api::class\)\s*@Composable\s*fun HospitalHomeScreen\(viewModel: AppViewModel\) \{.*?\}\n', re.DOTALL)

new_hospital_dashboard = """@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HospitalHomeScreen(viewModel: AppViewModel) {
    val allDoctors by viewModel.allDoctors.collectAsStateWithLifecycle()
    val allPatients by viewModel.allPatients.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()

    val hospitalName = currentUser?.name ?: ""
    val hospitalDoctors = allDoctors.filter { it.hospitalName == hospitalName }
    val hospitalPatients = allPatients.filter { it.hospitalName == hospitalName || hospitalDoctors.any { doc -> doc.email == it.connectedDoctorEmail } }
    
    var selectedTab by remember { mutableStateOf("DOCTORS") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hospital Dashboard - $hospitalName", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { viewModel.logout() }) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Logout")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = if (selectedTab == "DOCTORS") 0 else 1) {
                Tab(selected = selectedTab == "DOCTORS", onClick = { selectedTab = "DOCTORS" }, text = { Text("Manage Doctors") })
                Tab(selected = selectedTab == "PATIENTS", onClick = { selectedTab = "PATIENTS" }, text = { Text("View Patients") })
            }
            
            LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                if (selectedTab == "DOCTORS") {
                    val pendingDoctors = hospitalDoctors.filter { !it.approved }
                    val activeDoctors = hospitalDoctors.filter { it.approved && !it.isSuspended }
                    val suspendedDoctors = hospitalDoctors.filter { it.isSuspended }

                    if (pendingDoctors.isNotEmpty()) {
                        item { Text("Pending Approvals", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(vertical = 8.dp)) }
                        items(pendingDoctors) { doc ->
                            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text(doc.name, fontWeight = FontWeight.Bold)
                                        Text(doc.email, fontSize = 12.sp, color = Color.Gray)
                                    }
                                    Row {
                                        Button(onClick = { viewModel.approveDoctor(doc.email) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))) {
                                            Text("Approve")
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(onClick = { viewModel.deleteUser(doc.email) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))) {
                                            Text("Reject")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Text("Active Doctors", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(vertical = 8.dp)) }
                    items(activeDoctors) { doc ->
                        Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(doc.name, fontWeight = FontWeight.Bold)
                                    Text(doc.email, fontSize = 12.sp, color = Color.Gray)
                                }
                                Button(onClick = { viewModel.suspendDoctor(doc.email) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))) {
                                    Text("Suspend")
                                }
                            }
                        }
                    }
                    
                    if (suspendedDoctors.isNotEmpty()) {
                        item { Text("Suspended Doctors", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(vertical = 8.dp)) }
                        items(suspendedDoctors) { doc ->
                            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text(doc.name, fontWeight = FontWeight.Bold)
                                        Text(doc.email, fontSize = 12.sp, color = Color.Gray)
                                    }
                                    Button(onClick = { viewModel.resumeDoctor(doc.email) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))) {
                                        Text("Resume")
                                    }
                                }
                            }
                        }
                    }

                } else {
                    item { Text("Registered Patients", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(vertical = 8.dp)) }
                    items(hospitalPatients) { pat ->
                        Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(pat.name, fontWeight = FontWeight.Bold)
                                Text("Patient ID: ${pat.patientId}", fontSize = 12.sp, color = Color.Gray)
                                Text("Doctor: ${allDoctors.find { it.email == pat.connectedDoctorEmail }?.name ?: "None"}", fontSize = 12.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            }
        }
    }
}
"""

content = pattern.sub(new_hospital_dashboard, content)
with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
