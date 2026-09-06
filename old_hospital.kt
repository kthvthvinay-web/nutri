                                }
                            }
                        }
                    } else {
                        items(patients) { pat ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AppWhite),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Slate100),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(YellowBg),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = pat.name.take(2).uppercase(),
                                                    color = YellowBorder,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(pat.name, fontWeight = FontWeight.Bold, color = Slate900, fontSize = 14.sp)
                                                Text(pat.email, fontSize = 11.sp, color = Slate500)
                                            }
                                        }
                                        
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Slate100)
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = if (!pat.connectedDoctorEmail.isNullOrEmpty()) "Doctor: ${pat.connectedDoctorEmail?.split("@")?.firstOrNull()}" else "Unbound",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = Slate600
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                userNameToChangePassword = pat.name
                                                userEmailToChangePassword = pat.email
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Blue50),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1.5f)
                                                .height(36.dp)
                                                .testTag("change_password_pat_${pat.email}")
                                        ) {
                                            Text(stringResource(R.string.str_change_password_116), fontSize = 10.sp, color = Blue800, fontWeight = FontWeight.Bold)
                                        }

                                        Button(
                                            onClick = { viewModel.deleteUser(pat.email) },
                                            colors = ButtonDefaults.buttonColors(containerColor = Slate100),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(36.dp)
                                                .testTag("delete_pat_${pat.email}")
                                        ) {
                                            Text(stringResource(R.string.str_remove_patient_117), fontSize = 10.sp, color = Slate700, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "CONNECTIONS" -> {
                    // Allotted patients mapped to each doctor in real-time
                    if (doctors.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Slate100),
                                colors = CardDefaults.cardColors(containerColor = AppWhite)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.str_no_doctors_enrolled_215),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate500,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(doctors) { doc ->
                            val allotted = patients.filter { it.connectedDoctorEmail == doc.email }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AppWhite),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Slate100),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = doc.name + " (" + (if (doc.approved) "Approved Practitioner" else "Board Pending") + ")",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Slate900
                                    )
                                    Text("Clinic Access Keys: ${doc.email}", fontSize = 11.sp, color = Slate500)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Direct Bound Patients (${allotted.size}):",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Blue600,
                                        letterSpacing = 0.3.sp
