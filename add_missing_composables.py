import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

missing_composables = """

@Composable
fun AlarmSettingRow(label: String, time: Pair<Int, Int>, icon: String, onTimeUpdate: (Int, Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 24.sp)
            Spacer(modifier = Modifier.width(12.dp))
            Text(label, fontWeight = FontWeight.Bold, color = Slate800)
        }
        Text(
            text = String.format("%02d:%02d", time.first, time.second),
            fontWeight = FontWeight.Bold,
            color = Blue600,
            modifier = Modifier
                .background(Slate100, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clickable {
                    // For simplicity, just increment hour in this mock
                    val nextHour = (time.first + 1) % 24
                    onTimeUpdate(nextHour, time.second)
                }
        )
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Slate500, fontSize = 14.sp)
        Text(value, fontWeight = FontWeight.Bold, color = Slate900, fontSize = 14.sp, modifier = Modifier.weight(1f, fill = false), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatientDetailsDialog(
    patient: com.example.data.model.User,
    viewModel: AppViewModel,
    onDismiss: () -> Unit
) {
    val allLogs by viewModel.allFoodLogs.collectAsStateWithLifecycle()
    val patientLogs = allLogs.filter { it.patientEmail == patient.email }
    
    val allActivity by viewModel.allActivitySessions.collectAsStateWithLifecycle()
    val patientActivity = allActivity.filter { it.patientEmail == patient.email }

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
                    title = { Text("Patient Overview", fontWeight = FontWeight.Bold) },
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
                                    Icon(Icons.Default.Person, contentDescription = null, tint = Blue600, modifier = Modifier.size(40.dp))
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(patient.name, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Slate900)
                                Text("ID: ${patient.patientId ?: "N/A"}", fontSize = 16.sp, color = Slate500)
                            }
                        }
                    }
                    
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Health Profile", fontWeight = FontWeight.Bold, color = Slate900)
                                Divider(color = Slate100)
                                DetailRow("Blood Group", patient.bloodGroup ?: "N/A")
                                DetailRow("Height", "${patient.heightCm} cm")
                                DetailRow("Weight", "${patient.weightKg} kg")
                            }
                        }
                    }
                    
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Recent Nutrition", fontWeight = FontWeight.Bold, color = Slate900)
                                Divider(color = Slate100)
                                if (patientLogs.isEmpty()) {
                                    Text("No food logs available.", color = Slate500, fontSize = 14.sp)
                                } else {
                                    patientLogs.take(3).forEach { log ->
                                        DetailRow(log.formattedTime, "${log.foodName} (${log.calories.toInt()} kcal)")
                                    }
                                }
                            }
                        }
                    }
                    
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Recent Activity", fontWeight = FontWeight.Bold, color = Slate900)
                                Divider(color = Slate100)
                                if (patientActivity.isEmpty()) {
                                    Text("No activity sessions available.", color = Slate500, fontSize = 14.sp)
                                } else {
                                    patientActivity.take(3).forEach { act ->
                                        DetailRow(act.formattedDate, "${act.steps} steps (${act.caloriesBurned} kcal)")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
"""

content = content + missing_composables

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
