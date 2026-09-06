package com.example
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures

import androidx.compose.ui.res.stringResource
import com.example.R

import android.os.Bundle
import android.content.Intent
import android.content.Context
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.Manifest
import com.example.ui.components.CameraPreviewWidget
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.CallSession
import com.example.data.model.ChatMessage
import com.example.data.model.FoodLog
import com.example.data.model.User
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppViewModel
import com.example.util.NotificationHelper
import java.util.Calendar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext

val LocalLocalizationManager = androidx.compose.runtime.staticCompositionLocalOf<LocalizationManager> {
    error("No LocalizationManager provided")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        setContent {
            val localizationManager = androidx.compose.runtime.remember { LocalizationManager(this) }
            val currentLanguage by localizationManager.currentLanguage.collectAsStateWithLifecycle()
            
            LocaleProvider(currentLanguage) {
                androidx.compose.runtime.CompositionLocalProvider(LocalLocalizationManager provides localizationManager) {
                    MyApplicationTheme {
                        MainAppScreen()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)

@Composable
fun LocaleProvider(language: String, content: @Composable () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val locale = java.util.Locale(language)
    java.util.Locale.setDefault(locale)
    
    val configuration = android.content.res.Configuration(context.resources.configuration)
    configuration.setLocale(locale)
    configuration.setLayoutDirection(locale)
    
    val localizedContext = context.createConfigurationContext(configuration)
    
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalContext provides localizedContext,
        androidx.compose.ui.platform.LocalConfiguration provides configuration,
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(appViewModel: AppViewModel = viewModel()) {
    val currentScreen by appViewModel.currentScreen.collectAsStateWithLifecycle()
    val currentUser by appViewModel.currentUser.collectAsStateWithLifecycle()
    val authError by appViewModel.authError.collectAsStateWithLifecycle()
    val activeCallSession by appViewModel.activeCallSession.collectAsStateWithLifecycle()

    var showSimulatorControl by remember { mutableStateOf(true) }
    var showAdminAuthDialog by remember { mutableStateOf(false) }
    var adminAuthLocalError by remember { mutableStateOf<String?>(null) }

    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val globalMessage by appViewModel.globalMessage.collectAsStateWithLifecycle()
    
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val context = androidx.compose.ui.platform.LocalContext.current

    // Request permissions safely after the startup screen renders and settles down
    LaunchedEffect(Unit) {
        delay(600)
        try {
            val activity = context as? android.app.Activity
            if (activity != null) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    activity.requestPermissions(
                        arrayOf(
                            "android.permission.POST_NOTIFICATIONS",
                            "android.permission.CAMERA",
                            "android.permission.RECORD_AUDIO",
                            "android.permission.ACTIVITY_RECOGNITION"
                        ),
                        101
                    )
                } else {
                    activity.requestPermissions(
                        arrayOf(
                            "android.permission.CAMERA",
                            "android.permission.RECORD_AUDIO",
                            "android.permission.ACTIVITY_RECOGNITION"
                        ),
                        101
                    )
                }
            }
        } catch (e: Throwable) {
            android.util.Log.e("MainActivity", "Graceful permissions request failed: ${e.message}", e)
        }
    }

    
    
    
    LaunchedEffect(globalMessage) {
        if (globalMessage != null) {
            snackbarHostState.showSnackbar(globalMessage!!)
            appViewModel.clearGlobalMessage()
        }
    }
LaunchedEffect(currentScreen) {
        delay(100)
        try {
            focusManager.clearFocus()
        } catch (e: Exception) {
            android.util.Log.w("MainActivity", "Safe focus clearing: ${e.message}")
        }
        try {
            keyboardController?.hide()
        } catch (e: Exception) {
            android.util.Log.w("MainActivity", "Safe keyboard hiding: ${e.message}")
        }
    }

    androidx.activity.compose.BackHandler(enabled = currentScreen != "LOGIN") {
        try {
            if (currentScreen == "PATIENT_HOME" || currentScreen == "DOCTOR_HOME" || currentScreen == "ADMIN_HOME") {
                // Minimize application
                val intent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
            } else {
                // Return to appropriate home screen
                val cur = appViewModel.currentUser.value
                if (cur != null) {
                    when (cur.role) {
                        "PATIENT" -> appViewModel.setScreen("PATIENT_HOME")
                        "DOCTOR" -> appViewModel.setScreen("DOCTOR_HOME")
                        "ADMIN" -> appViewModel.setScreen("ADMIN_HOME")
                        "HOSPITAL" -> appViewModel.setScreen("HOSPITAL_HOME")
                        else -> appViewModel.setScreen("LOGIN")
                    }
                } else {
                    appViewModel.setScreen("LOGIN")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Graceful back handler failure", e)
        }
    }

    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                // Customized Status Toolbar
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (currentUser != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val initials = remember(currentUser) {
                                        val names = currentUser?.name?.split(" ") ?: listOf()
                                        if (names.size >= 2) {
                                            "${names[0].take(1)}${names[1].take(1)}".uppercase()
                                        } else {
                                            currentUser?.name?.take(2)?.uppercase() ?: "PT"
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Blue100),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = initials,
                                            color = Blue600,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(verticalArrangement = Arrangement.Center) {
                                        Text(
                                            text = stringResource(R.string.str_welcome_currentuser_name_split) ")?.firstOrNull() ?: ""}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Slate900
                                        )
                                        val idHash = remember(currentUser?.email) {
                                            kotlin.math.abs(currentUser?.email?.hashCode() ?: 0) % 10000
                                        }
                                        Text(
                                            text = if (currentUser?.role == "DOCTOR") "PHYSICIAN ID: #$idHash" else "PATIENT ID: #$idHash",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Slate500,
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Restaurant,
                                        contentDescription = "App Icon",
                                        tint = Blue600,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        stringResource(R.string.str_nutrimonitor_1),
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Slate900
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Slate100
                    ),
                    actions = {
                        if (currentUser != null) {
                            IconButton(
                                onClick = { appViewModel.logout() },
                                modifier = Modifier.testTag("logout_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Logout",
                                    tint = RedBorder
                                )
                            }
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Screen router
            Crossfade(
                targetState = currentScreen,
                animationSpec = tween(400),
                label = "ScreenTransition"
            ) { screen ->
                when (screen) {
                    "LOGIN" -> LoginScreen(appViewModel, authError, onAdminClick = { showAdminAuthDialog = true })
                    "REGISTER" -> RegisterScreen(appViewModel, authError)
                    "PATIENT_HOME" -> PatientHomeScreen(appViewModel)
                    "DOCTOR_HOME" -> DoctorHomeScreen(appViewModel)
                    "ADMIN_HOME" -> AdminHomeScreen(appViewModel)
                    "HOSPITAL_HOME" -> HospitalHomeScreen(appViewModel)
                }
            }

            // High Fidelity Animated Video Call Session Overlay
            val currentCall = activeCallSession
            AnimatedVisibility(
                visible = currentCall != null,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                if (currentCall != null) {
                    VideoCallScreen(
                        session = currentCall,
                        role = currentUser?.role ?: "PATIENT",
                        viewModel = appViewModel,
                        onDecline = { appViewModel.declineOrEndCall() },
                        onAccept = { appViewModel.acceptIncomingCall() }
                    )
                }
            }

            if (showAdminAuthDialog) {
                AdminAuthDialog(
                    onDismiss = { showAdminAuthDialog = false },
                    onAuthenticate = { email, password ->
                        appViewModel.loginAdminDialog(email, password, onSuccess = {
                            showAdminAuthDialog = false
                            adminAuthLocalError = null
                        }, onFailure = { errorMsg ->
                            adminAuthLocalError = errorMsg
                        })
                    },
                    errorMessage = adminAuthLocalError,
                    onClearError = { adminAuthLocalError = null }
                )
            }
        }
    }
}

// ==========================================================
// 🔐 SECURE ADMINISTRATOR VERIFICATION DIALOG
// ==========================================================
@Composable
fun AdminAuthDialog(
    onDismiss: () -> Unit,
    onAuthenticate: (String, String) -> Unit,
    errorMessage: String?,
    onClearError: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = {
            onClearError()
            onDismiss()
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = RedBorder
                )
                Text(
                    text = stringResource(R.string.str_admin_authentication_143),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Slate900
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.str_please_enter_your_ad_144),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Slate600
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(stringResource(R.string.str_admin_email_address_2)) },
                    placeholder = { Text(stringResource(R.string.str_admin_gmail_com_3)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_auth_email"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RedBorder,
                        unfocusedBorderColor = Slate200
                    )
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.str_admin_password_4)) },
                    placeholder = { Text(stringResource(R.string.str__5)) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password"
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_auth_password"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RedBorder,
                        unfocusedBorderColor = Slate200
                    )
                )

                if (errorMessage != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = RedBg),
                        border = BorderStroke(1.dp, RedBorder)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Error,
                                contentDescription = "Verification Error",
                                tint = RedBorder,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = errorMessage,
                                color = RedText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAuthenticate(email, password)
                },
                modifier = Modifier.testTag("admin_auth_confirm"),
                colors = ButtonDefaults.buttonColors(containerColor = RedBorder)
            ) {
                Text(stringResource(R.string.str_confirm___log_in_6), color = AppWhite)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onClearError()
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.str_cancel_7), color = Slate500)
            }
        }
    )
}

// ==========================================================
@Composable
fun PractitionerIcon(
    tint: Color,
    size: androidx.compose.ui.unit.Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(size * 1.4f),
        contentAlignment = Alignment.BottomEnd
    ) {
        Icon(
            imageVector = Icons.Default.Person,
            contentDescription = "Clinician",
            tint = tint,
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(size)
        )
        // Miniature overlay badge representing stethoscope/healthcare services
        Box(
            modifier = Modifier
                .size(size * 0.7f)
                .clip(CircleShape)
                .background(if (tint == AppWhite) AppWhite else Blue600)
                .padding(0.8.dp)
                .clip(CircleShape)
                .background(if (tint == AppWhite) AppWhite else Blue600),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MedicalServices,
                contentDescription = null,
                tint = if (tint == AppWhite) Blue600 else AppWhite,
                modifier = Modifier.fillMaxSize().padding(1.dp)
            )
        }
    }
}


@Composable
fun LanguageSelector(modifier: Modifier = Modifier) {
    val locManager = LocalLocalizationManager.current
    val currentLang by locManager.currentLanguage.collectAsStateWithLifecycle()

    Box(modifier = modifier, contentAlignment = Alignment.TopEnd) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.str_english), color = if (currentLang == "en") Slate900 else Slate400, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = currentLang == "hi",
                onCheckedChange = { isChecked ->
                    locManager.setLanguage(if (isChecked) "hi" else "en")
                },
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedThumbColor = AppWhite,
                    checkedTrackColor = Blue600,
                    uncheckedThumbColor = AppWhite,
                    uncheckedTrackColor = Slate400
                )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.str), color = if (currentLang == "hi") Slate900 else Slate400, fontWeight = FontWeight.Medium)
        }
    }
}

// 1. LOGIN SCREEN
@OptIn(ExperimentalMaterial3Api::class)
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
                    colors = listOf(Slate100, Slate200, Slate50)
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
                            colors = listOf(Blue500, Blue700)
                        )
                    )
                    .padding(2.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(AppWhite)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        androidx.compose.ui.graphics.Brush.radialGradient(
                            colors = listOf(Blue50, Blue100)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MedicalServices,
                    contentDescription = null,
                    tint = Blue700,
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
                    color = Slate800,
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
                    color = Slate500,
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
                colors = CardDefaults.cardColors(containerColor = AppWhite),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, Slate200)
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
                                .background(GreenBg)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.CheckCircle, contentDescription = "Success", tint = GreenBorder, modifier = Modifier.size(20.dp))
                            Text(stringResource(R.string.str_registration_successful_waiting_for_approval_if_required), color = GreenText, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        }
                    }

                    if (authError != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(RedBg)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.ErrorOutline, contentDescription = "Error", tint = RedBorder, modifier = Modifier.size(20.dp))
                            Text(authError, color = RedText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; viewModel.clearAuthError() },
                        label = { Text(stringResource(R.string.str_email_address)) },
                        placeholder = { Text(if (activeTab == "HOSPITAL") "hospital@example.com" else "user@example.com") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().testTag("login_email"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Blue600,
                            unfocusedBorderColor = Slate200
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; viewModel.clearAuthError() },
                        label = { Text(stringResource(R.string.str_password)) },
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
                            focusedBorderColor = Blue600,
                            unfocusedBorderColor = Slate200
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                    
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(
                            text = stringResource(R.string.str_forgot_password),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Blue600,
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
                        colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("login_submit")
                    ) {
                        Text(stringResource(R.string.str_secure_login), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AppWhite)
                    }

                    if (activeTab != "ADMIN") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.str_new_to_the_platform), color = Slate500, fontSize = 13.sp)
                            TextButton(onClick = { 
                                viewModel.setRegisterRole(activeTab)
                                viewModel.setScreen("REGISTER") 
                                viewModel.clearAuthError()
                            }) {
                                Text(if (activeTab == "HOSPITAL") "Register Hospital" else "Register", color = Blue600, fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
    val bgColor = if (isActive) Blue600 else AppWhite
    val contentColor = if (isActive) AppWhite else Slate600
    val borderColor = if (isActive) Blue600 else Slate200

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

// 2. REGISTER SCRE// 2. REGISTER SCREEN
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
                Text(stringResource(R.string.str_create_account), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Slate900)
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
                            label = { Text(stringResource(R.string.str_full_name)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it; localError = null },
                            label = { Text(stringResource(R.string.str_email_address)) },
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
                            label = { Text(stringResource(R.string.str_password)) },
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
                        Text(stringResource(R.string.str_hospital_assignment), fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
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
                                        text = { Text(stringResource(R.string.str_no_hospitals_found)) },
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
                        Text(stringResource(R.string.str_doctor_selection), fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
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
                                        text = { Text(stringResource(R.string.str_no_doctors_found_for_this_hospital)) },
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
                            label = { Text(stringResource(R.string.str_specialization)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                // HOSPITAL SPECIFIC
                if (selectedRole == "HOSPITAL") {
                    item {
                        Text(stringResource(R.string.str_hospital_details), fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
                    }
                    item {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; localError = null },
                            label = { Text(stringResource(R.string.str_hospital_name)) },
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
                                        label = { Text(stringResource(R.string.str_hospital_type)) },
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
                                label = { Text(stringResource(R.string.str_reg_number)) },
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
                            label = { Text(stringResource(R.string.str_medical_license_number)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    
                    item {
                        Text(stringResource(R.string.str_contact_location), fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
                    }
                    item {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it; localError = null },
                            label = { Text(stringResource(R.string.str_hospital_email)) },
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
                            label = { Text(stringResource(R.string.str_hospital_phone_number)) },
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
                            label = { Text(stringResource(R.string.str_address)) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = city,
                                onValueChange = { city = it },
                                label = { Text(stringResource(R.string.str_city)) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = state,
                                onValueChange = { state = it },
                                label = { Text(stringResource(R.string.str_state)) },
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
                                label = { Text(stringResource(R.string.str_country)) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = pinCode,
                                onValueChange = { pinCode = it },
                                label = { Text(stringResource(R.string.str_pin_code)) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                    
                    item {
                        Text(stringResource(R.string.str_administration), fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
                    }
                    item {
                        OutlinedTextField(
                            value = adminName,
                            onValueChange = { adminName = it },
                            label = { Text(stringResource(R.string.str_administrator_name)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = adminPhone,
                            onValueChange = { adminPhone = it },
                            label = { Text(stringResource(R.string.str_administrator_phone)) },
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
                            label = { Text(stringResource(R.string.str_website_optional)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    
                    item {
                        Text(stringResource(R.string.str_security), fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
                    }
                    item {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; localError = null },
                            label = { Text(stringResource(R.string.str_password)) },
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
                            label = { Text(stringResource(R.string.str_confirm_password)) },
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
                        Text(stringResource(R.string.str_create_selectedrole_lowercase_replacefirstchar_it_titlecase_account), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
// 3. PATIENT HOME WINDOW
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatientHomeScreen(viewModel: AppViewModel) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val logs by viewModel.patientFoodLogs.collectAsStateWithLifecycle()
    val docList by viewModel.allDoctors.collectAsStateWithLifecycle()
    val connectedDoctor by viewModel.connectedDoctor.collectAsStateWithLifecycle()
    val reminders by viewModel.patientReminders.collectAsStateWithLifecycle()

    val breakfastAlert by viewModel.breakfastAlertTime.collectAsStateWithLifecycle()
    val lunchAlert by viewModel.lunchAlertTime.collectAsStateWithLifecycle()
    val dinnerAlert by viewModel.dinnerAlertTime.collectAsStateWithLifecycle()

    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60000L) // Update every minute
            currentTimeMillis = System.currentTimeMillis()
        }
    }

    val currentCal = remember(currentTimeMillis) {
        Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
    }
    val currentHour = currentCal.get(Calendar.HOUR_OF_DAY)
    val currentMinute = currentCal.get(Calendar.MINUTE)

    var foodName by remember { mutableStateOf("") }
    var foodWeight by remember { mutableStateOf("") }
    var selectedMealType by remember { mutableStateOf("Breakfast") }
    var showChatDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }

    var showSettingsPanel by remember { mutableStateOf(false) }

    // Computations around adherence colors and score
    val loggedMealTypes = remember(logs) {
        logs.filter { log ->
            val logCal = Calendar.getInstance().apply { timeInMillis = log.timestamp }
            val nowCal = Calendar.getInstance()
            logCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR) &&
                    logCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
        }.map { it.mealType }.toSet()
    }

    // Checking of alerts triggered based on actual time
    val alertList = remember(currentHour, currentMinute, loggedMealTypes, breakfastAlert, lunchAlert, dinnerAlert) {
        val list = mutableListOf<String>()
        val breakfastSec = breakfastAlert.first * 60 + breakfastAlert.second
        val lunchSec = lunchAlert.first * 60 + lunchAlert.second
        val dinnerSec = dinnerAlert.first * 60 + dinnerAlert.second
        val currentSec = currentHour * 60 + currentMinute

        if (currentSec >= breakfastSec && !loggedMealTypes.contains("Breakfast")) {
            list.add("You missed entering Breakfast (Deadline: ${formatTime(breakfastAlert.first, breakfastAlert.second)})")
        }
        if (currentSec >= lunchSec && !loggedMealTypes.contains("Lunch")) {
            list.add("You missed entering Lunch (Deadline: ${formatTime(lunchAlert.first, lunchAlert.second)})")
        }
        if (currentSec >= dinnerSec && !loggedMealTypes.contains("Dinner")) {
            list.add("You missed entering Dinner (Deadline: ${formatTime(dinnerAlert.first, dinnerAlert.second)})")
        }
        list
    }

    // Real System Notifications dispatch with anti-duplication tracking
    val context = androidx.compose.ui.platform.LocalContext.current
    var dispatchedMealAlertsToday by remember { mutableStateOf(setOf<String>()) }
    val todayDateKey = remember {
        val now = Calendar.getInstance()
        "${now.get(Calendar.DAY_OF_YEAR)}_${now.get(Calendar.YEAR)}"
    }

    LaunchedEffect(todayDateKey) {
        dispatchedMealAlertsToday = emptySet()
    }

    LaunchedEffect(alertList) {
        alertList.forEach { alert ->
            val meal = when {
                alert.contains("Breakfast") -> "Breakfast"
                alert.contains("Lunch") -> "Lunch"
                alert.contains("Dinner") -> "Dinner"
                else -> ""
            }
            if (meal.isNotEmpty() && !dispatchedMealAlertsToday.contains(meal)) {
                dispatchedMealAlertsToday = dispatchedMealAlertsToday + meal
                val message = when (meal) {
                    "Breakfast" -> "NutriMonitor Alert: Breakfast deadline (10:00 AM) has passed and no meal has been entered yet. Please log your entry!"
                    "Lunch" -> "NutriMonitor Alert: Lunch deadline (2:00 PM) has passed. Keep your oncology tracking active by logging lunch!"
                    else -> "NutriMonitor Alert: Dinner deadline (9:30 PM) has passed. Please complete your clinical meal log now!"
                }
                com.example.util.NotificationHelper.showNotification(
                    context,
                    "Missed $meal Alert",
                    message
                )
            }
        }
    }


    val greenBorder = GreenBorder
    val yellowBorder = YellowBorder
    val redBorder = RedBorder
    // Accuracy calculations based on actual time
    val (adherenceColor, accuracyLabel, progressPercentage) = remember(currentHour, currentMinute, loggedMealTypes, breakfastAlert, lunchAlert, dinnerAlert, greenBorder, yellowBorder, redBorder) {

        val breakfastSec = breakfastAlert.first * 60 + breakfastAlert.second
        val lunchSec = lunchAlert.first * 60 + lunchAlert.second
        val dinnerSec = dinnerAlert.first * 60 + dinnerAlert.second
        val currentSec = currentHour * 60 + currentMinute

        val expectedCount = when {
            currentSec >= dinnerSec -> 3
            currentSec >= lunchSec -> 2
            currentSec >= breakfastSec -> 1
            else -> 0
        }
        val count = loggedMealTypes.intersect(setOf("Breakfast", "Lunch", "Dinner")).size
        val score = if (expectedCount == 0) 100 else (count * 100) / expectedCount
        
        val color = when {
            expectedCount == 0 && count > 0 -> greenBorder
            score >= 90 -> greenBorder
            score > 0 -> yellowBorder
            else -> redBorder
        }
        
        val label = when {
            score >= 90 -> "ON TRACK"
            score > 0 -> "OMISSION"
            else -> "DEFICIT"
        }
        Triple(color, label, score)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundSlate)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) {
                focusManager.clearFocus()
            }
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
    ) {
        // ⚙️ Modern Alarm Settings UI
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppWhite),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Slate200),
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
                                    .background(Blue50),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    tint = Blue500,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.str_reminder_settings_168),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Slate800
                                )
                                Text(
                                    text = stringResource(R.string.str_configure_your_meal_169),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate500
                                )
                            }
                        }
                        IconButton(
                            onClick = { showSettingsPanel = !showSettingsPanel },
                            modifier = Modifier.size(32.dp)
                                .background(Slate50, CircleShape)
                        ) {
                            Icon(
                                imageVector = if (showSettingsPanel) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = "Toggle controls",
                                tint = Slate600
                            )
                        }
                    }

                    AnimatedVisibility(visible = showSettingsPanel) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.padding(top = 16.dp)
                        ) {
                            HorizontalDivider(color = Slate100)

                            AlarmSettingRow("Breakfast Alert", breakfastAlert, "🍳") { h, m -> viewModel.updateBreakfastTime(h, m) }
                            AlarmSettingRow("Lunch Alert", lunchAlert, "🥪") { h, m -> viewModel.updateLunchTime(h, m) }
                            AlarmSettingRow("Dinner Alert", dinnerAlert, "🍛") { h, m -> viewModel.updateDinnerTime(h, m) }
                            
                            val context = LocalContext.current
                            val prefs = remember { context.getSharedPreferences("nutrimonitor_prefs", Context.MODE_PRIVATE) }
                            var bgTrackingEnabled by remember { mutableStateOf(prefs.getBoolean("bg_step_tracking_enabled", false)) }
                            
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(stringResource(R.string.str_background_step_trac_19), fontWeight = FontWeight.Bold, color = Slate900)
                                    Text(stringResource(R.string.str_count_steps_when_app_20), fontSize = 11.sp, color = Slate500)
                                }
                                androidx.compose.material3.Switch(
                                    checked = bgTrackingEnabled,
                                    onCheckedChange = { checked ->
                                        bgTrackingEnabled = checked
                                        prefs.edit().putBoolean("bg_step_tracking_enabled", checked).apply()
                                        
                                        user?.let {
                                            viewModel.updateUser(it.copy(trackingEnabled = checked))
                                        }
                                        
                                        if (checked) {
                                            prefs.edit().putString("current_user_email", user?.email).apply()
                                            val serviceIntent = Intent(context, com.example.service.ActivityTrackingService::class.java).apply {
                                                action = com.example.service.ActivityTrackingService.ACTION_START
                                                putExtra("PATIENT_EMAIL", user?.email)
                                            }
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                context.startForegroundService(serviceIntent)
                                            } else {
                                                context.startService(serviceIntent)
                                            }
                                        } else {
                                            val serviceIntent = Intent(context, com.example.service.ActivityTrackingService::class.java).apply {
                                                action = com.example.service.ActivityTrackingService.ACTION_STOP
                                            }
                                            context.startService(serviceIntent)
                                        }
                                    },
                                    colors = androidx.compose.material3.SwitchDefaults.colors(checkedThumbColor = Blue600, checkedTrackColor = Blue100)
                                )
                            }
                            
                            Box(modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GreenBg)
                                .padding(12.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.str_your_connected_docto_170),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GreenBorder
                                )
                            }
                        }
                    }
                }
            }
        }

        // Clinical Compliance Index & Adherence Summary combined card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppWhite),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Slate100),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.str_nutrition_accuracy_171),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Slate500,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = stringResource(R.string.str_progresspercentage),
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Black,
                                color = Slate900
                            )
                            Text(
                                text = stringResource(R.string.str__172),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate400,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        
                        // Active Pill indicator
                        val pillBg = when (accuracyLabel) {
                            "ON TRACK" -> GreenBg
                            "OMISSION" -> YellowBg
                            else -> RedBg
                        }
                        val pillText = when (accuracyLabel) {
                            "ON TRACK" -> GreenText
                            "OMISSION" -> YellowText
                            else -> RedText
                        }
                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(pillBg)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = accuracyLabel,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = pillText,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }

                    // Handdrawn vector progress ring (SVG simulation)
                    val slate100 = Slate100
                    Box(
                        modifier = Modifier.size(84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = slate100,
                                radius = size.minDimension / 2 - 8.dp.toPx(),
                                style = Stroke(width = 7.dp.toPx())
                            )
                            drawArc(
                                color = adherenceColor,
                                startAngle = -90f,
                                sweepAngle = (progressPercentage / 100f) * 360f,
                                useCenter = false,
                                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.str_progresspercentage_1),
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Slate900
                            )
                            Text(
                                text = stringResource(R.string.str_score_173),
                                fontSize = 9.sp,
                                color = Slate400,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Live remind alert system
        if (alertList.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    alertList.forEach { alert ->
                        val alertColor = if (alert.contains("Breakfast")) YellowBorder else RedBorder
                        val alertBg = if (alert.contains("Breakfast")) YellowBg else RedBg
                        val alertTxt = if (alert.contains("Breakfast")) YellowText else RedText
                        
                        Card(
                            colors = CardDefaults.cardColors(containerColor = AppWhite),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Slate100),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { 
                                selectedMealType = if (alert.contains("Breakfast")) "Breakfast" else if (alert.contains("Lunch")) "Lunch" else "Dinner" 
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(5.dp)
                                        .fillMaxHeight()
                                        .background(alertColor)
                                )
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(alertBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Notifications,
                                            contentDescription = "Notification alert",
                                            tint = alertColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.str_adherence_alert_174),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = alertColor,
                                            letterSpacing = 0.5.sp
                                        )
                                        Text(
                                            text = alert,
                                            color = Slate900,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            user?.let { u ->
                val context = LocalContext.current
                LaunchedEffect(u.email) {
                    val prefs = context.getSharedPreferences("nutrimonitor_prefs", android.content.Context.MODE_PRIVATE)
                    val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                    val lastDate = prefs.getString("last_tracked_date_${u.email}", "")
                    
                    if (lastDate.isNullOrEmpty()) {
                        prefs.edit().putString("last_tracked_date_${u.email}", today).apply()
                    } else if (lastDate != today) {
                        if (u.dailySteps > 0 || u.walkingTimeSeconds > 0 || u.sittingTimeSeconds > 0 || u.standingTimeSeconds > 0 || u.joggingTimeSeconds > 0) {
                            val session = com.example.data.model.ActivitySession(
                                patientEmail = u.email,
                                steps = u.dailySteps,
                                walkingTimeSeconds = u.walkingTimeSeconds,
                                sittingTimeSeconds = u.sittingTimeSeconds,
                                standingTimeSeconds = u.standingTimeSeconds,
                                joggingTimeSeconds = u.joggingTimeSeconds,
                                distanceKm = u.distanceKm,
                                caloriesBurned = u.activityCalories,
                                timestamp = System.currentTimeMillis()
                            )
                            viewModel.saveActivitySession(session)
                        }
                        
                        val resetUser = u.copy(
                            dailySteps = 0,
                            walkingTimeSeconds = 0,
                            sittingTimeSeconds = 0,
                            standingTimeSeconds = 0,
                            joggingTimeSeconds = 0,
                            distanceKm = 0.0,
                            activityCalories = 0,
                            mealsLoggedCount = 0,
                            caloriesConsumed = 0,
                            waterIntakeMl = 0
                        )
                        viewModel.updateUser(resetUser)
                        prefs.edit().putString("last_tracked_date_${u.email}", today).apply()
                    }
                }
            }
        }

        item {
            user?.let { PatientActivityTracker(it, viewModel) }
        }

        item {
            user?.let { PatientProfileView(it, viewModel = viewModel, canEdit = true) }
        }

        item {
            user?.let { ResetDailyProgressCard(it, viewModel) }
        }

        item {
            val sessions by viewModel.patientActivitySessions.collectAsStateWithLifecycle()
            PatientActivityHistoryView(sessions)
        }

        // Reminders from Connected Doctor Section
        if (reminders.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.str_clinical_reminders_175),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = Slate900,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            items(reminders) { reminder ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = YellowBg),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, YellowBorder),
                    modifier = Modifier.fillMaxWidth().testTag("reminder_item_${reminder.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Alert",
                            tint = YellowBorder,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = reminder.message,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = YellowText
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.str_received_on_reminder_formatteddate_at_reminder_formattedtime),
                                fontSize = 9.sp,
                                color = YellowText,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Connected Doctor Section
        item {
            val connectedDocEmail = user?.connectedDoctorEmail
            if (connectedDocEmail == null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AppWhite),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, Slate100),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.SupervisorAccount,
                                contentDescription = "Doctor required icon",
                                tint = Blue600,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                stringResource(R.string.str_clinician_connection_21),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = Slate900
                            )
                        }
                        
                        Text(
                            text = stringResource(R.string.str_connect_to_an_approv_176),
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500,
                            modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)
                        )

                        val approvedDoctors = docList.filter { it.approved && !it.isSuspended }
                        if (approvedDoctors.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RedBg)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    stringResource(R.string.str_no_medical_clinician_22),
                                    fontSize = 11.sp,
                                    color = RedText,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            Text(
                                stringResource(R.string.str_available_medical_di_23),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Slate600,
                                letterSpacing = 0.3.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            approvedDoctors.forEach { doc ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    colors = CardDefaults.cardColors(containerColor = Slate50),
                                    border = BorderStroke(1.dp, Slate100),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(Blue100),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = doc.name.take(2).uppercase(),
                                                    color = Blue600,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    text = doc.name,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Slate900,
                                                    fontSize = 13.sp
                                                )
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = doc.clinicSpecialty,
                                                        fontSize = 11.sp,
                                                        color = Slate600
                                                    )
                                                }
                                            }
                                        }
                                        Button(
                                            onClick = { viewModel.connectToDoctor(doc.email) },
                                            colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.testTag("connect_${doc.email}")
                                        ) {
                                            Text(stringResource(R.string.str_connect_24), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val currentDoc = connectedDoctor ?: docList.find { it.email == connectedDocEmail }
                val isDocOnline = currentDoc?.isOnline == true
                Card(
                    colors = CardDefaults.cardColors(containerColor = Slate900),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Avatar bubble with dynamic initials and green/red online status dot
                            Box(modifier = Modifier.size(48.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(Blue500, Blue600)))
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = currentDoc?.name?.split(" ")?.mapNotNull { it.firstOrNull() }?.take(2)?.joinToString("")?.uppercase() ?: "DR",
                                            color = AppWhite,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                                // Small dynamic online/offline dot
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(if (isDocOnline) GreenBorder else RedBorder)
                                        .border(1.5.dp, Slate900, CircleShape)
                                        .testTag("doctor_online_status_dot")
                                )
                            }
                            
                            Spacer(modifier = Modifier.width(12.dp))
                            
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.str_connected_clinician_177),
                                    fontSize = 9.sp,
                                    color = Blue500,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
                                Text(
                                    text = currentDoc?.name ?: connectedDocEmail,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AppWhite
                                )
                                Text(
                                    text = currentDoc?.clinicSpecialty ?: "Nutritional Oncologist",
                                    fontSize = 11.sp,
                                    color = Slate400
                                )
                            } // closes Column
                            
                            IconButton(
                                onClick = {
                                    if (isDocOnline) {
                                        viewModel.setChatPartner(connectedDocEmail)
                                        showChatDialog = true
                                    }
                                },
                                enabled = isDocOnline,
                                modifier = Modifier
                                    .testTag("chat_icon_btn")
                                    .size(40.dp)
                                    .background(if (isDocOnline) Slate800 else Slate800.copy(alpha = 0.4f), CircleShape)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Open Chat Room", tint = if (isDocOnline) AppWhite else AppWhite.copy(alpha = 0.4f), modifier = Modifier.size(18.dp))
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(14.dp))
                        
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { viewModel.requestVideoConsultation(connectedDocEmail) },
                                enabled = isDocOnline,
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(40.dp)
                                    .testTag("request_consultation_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Blue600,
                                    disabledContainerColor = Slate700
                                ),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Icon(Icons.Default.Videocam, contentDescription = "Video", modifier = Modifier.size(16.dp), tint = if (isDocOnline) AppWhite else AppWhite.copy(alpha = 0.4f))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isDocOnline) "Call Consultation" else "Doctor Offline",
                                    fontSize = 11.sp,
                                    color = if (isDocOnline) AppWhite else AppWhite.copy(alpha = 0.4f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            
                            Button(
                                onClick = { 
                                    viewModel.setChatPartner(connectedDocEmail)
                                    showChatDialog = true
                                },
                                enabled = isDocOnline,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("patient_chat_room_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Slate800,
                                    disabledContainerColor = Slate800
                                ),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.str_chat_room_178),
                                    fontSize = 11.sp,
                                    color = if (isDocOnline) AppWhite else AppWhite.copy(alpha = 0.4f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Log input form
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppWhite),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Slate100),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.str_daily_nutritional_lo_179),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = Slate900
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Pill style selection selector matching HTML custom buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Breakfast", "Lunch", "Dinner", "Snack").forEach { meal ->
                            val isSelected = selectedMealType == meal
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) Blue600 else Slate50)
                                    .clickable { selectedMealType = meal }
                                    .border(1.dp, if (isSelected) Blue600 else Slate200, RoundedCornerShape(12.dp))
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = meal,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) AppWhite else Slate600
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = foodName,
                        onValueChange = { foodName = it },
                        label = { Text(stringResource(R.string.str_what_did_you_eat_25)) },
                        placeholder = { Text(stringResource(R.string.str_e_g__avocado_toast_w_26)) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("food_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Blue600,
                            unfocusedBorderColor = Slate200,
                            focusedLabelColor = Blue600,
                            unfocusedLabelColor = Slate500
                        )
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = foodWeight,
                        onValueChange = { foodWeight = it },
                        label = { Text(stringResource(R.string.str_weight__grams_27)) },
                        placeholder = { Text(stringResource(R.string.str_e_g__200_28)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("food_weight_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Blue600,
                            unfocusedBorderColor = Slate200,
                            focusedLabelColor = Blue600,
                            unfocusedLabelColor = Slate500
                        )
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            val w = foodWeight.toDoubleOrNull() ?: 100.0
                            if (foodName.isNotEmpty()) {
                                viewModel.addFoodLog(foodName, w, "grams", selectedMealType)
                                foodName = ""
                                foodWeight = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("save_log_button")
                    ) {
                        Text(stringResource(R.string.str_save_to_nutritional_29), fontWeight = FontWeight.Bold, color = AppWhite)
                    }
                }
            }
        }

                    item {                     Spacer(modifier = Modifier.height(16.dp))
                    Text(stringResource(R.string.str_6_month_progress_analytics_meal_compliance_85_avg_cal_1800_carbs_200g_protein_120g_steps_8k_weight_65kg_wellness_good), color = Color.Gray, fontWeight = FontWeight.Bold) }
        // Diary headers and lists
        item {
            Text(
                text = stringResource(R.string.str_nutritional_diary_lo_180),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = Slate900,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (logs.isEmpty()) {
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
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Restaurant, contentDescription = null, tint = Slate400, modifier = Modifier.size(32.dp))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.str_your_nutritional_log_181),
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        } else {
            items(logs) { log ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = AppWhite),
                    border = BorderStroke(1.dp, Slate100),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        // Left colorful alert bar stripe based on log compliance
                        val stripeColor = when(log.mealType) {
                            "Breakfast" -> GreenBorder
                            "Lunch" -> YellowBorder
                            "Dinner" -> RedBorder
                            else -> Blue500
                        }
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .fillMaxHeight()
                                .background(stripeColor)
                        )
                        
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val itemBg = when(log.mealType) {
                                    "Breakfast" -> GreenBg
                                    "Lunch" -> YellowBg
                                    "Dinner" -> RedBg
                                    else -> Blue50
                                }
                                val iconTint = when(log.mealType) {
                                    "Breakfast" -> GreenText
                                    "Lunch" -> YellowText
                                    "Dinner" -> RedText
                                    else -> Blue600
                                }
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(itemBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Restaurant,
                                        contentDescription = "Meal graphic icon",
                                        tint = iconTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = log.foodName,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Slate900
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = log.mealType.uppercase(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = iconTint,
                                            letterSpacing = 0.3.sp
                                        )
                                        Text(
                                            text = stringResource(R.string.str__182),
                                            fontSize = 9.sp,
                                            color = Slate400
                                        )
                                        Text(
                                            text = stringResource(R.string.str_log_quantity_toint_g_total),
                                            fontSize = 10.sp,
                                            color = Slate500,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = log.formattedTime,
                                    fontSize = 10.sp,
                                    color = Slate400,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(onClick = { viewModel.deleteFoodLog(log.id) }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete entry",
                                        tint = RedBorder,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Patient Account Settings Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppWhite),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Slate100),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Security Settings",
                                tint = Blue600,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                stringResource(R.string.str_account_security_30),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = Slate900
                            )
                        }
                        IconButton(
                            onClick = { showPasswordDialog = true },
                            modifier = Modifier
                                .testTag("patient_change_password_trigger")
                                .background(Blue100.copy(alpha = 0.5f), CircleShape)
                        ) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit Password", tint = Blue600, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = stringResource(R.string.str_need_to_refresh_your_183),
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate500,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }

    if (showPasswordDialog) {
        var passwordVal by remember { mutableStateOf("") }
        var passwordVisible by remember { mutableStateOf(false) }
        var statusText by remember { mutableStateOf("") }
        var isError by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            title = {
                Text(stringResource(R.string.str_update_password_31), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.str_provide_your_new_cli_32), fontSize = 13.sp, color = Slate600)
                    OutlinedTextField(
                        value = passwordVal,
                        onValueChange = { passwordVal = it },
                        label = { Text(stringResource(R.string.str_new_password_33)) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("patient_new_password_input")
                    )
                    if (statusText.isNotEmpty()) {
                        Text(
                            text = statusText,
                            fontSize = 11.sp,
                            color = if (isError) RedBorder else GreenBorder,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (passwordVal.trim().isEmpty()) {
                            isError = true
                            statusText = "Password cannot be empty"
                        } else {
                            viewModel.changeSelfPassword(passwordVal.trim()) {
                                isError = false
                                statusText = "Password changed successfully!"
                                passwordVal = ""
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                    modifier = Modifier.testTag("patient_save_password")
                ) {
                    Text(stringResource(R.string.str_save_34))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasswordDialog = false }) {
                    Text(stringResource(R.string.str_cancel_35), color = Slate500)
                }
            }
        )
    }

    // Interactive Real-Time Chat Room Dialog overlay
    val curUser = user
    if (showChatDialog && curUser?.connectedDoctorEmail != null) {
        ChatWindowDialog(
            viewModel = viewModel,
            clientEmail = curUser.email,
            partnerEmail = curUser.connectedDoctorEmail,
            partnerName = "Doctor's Consultation Panel",
            onDismiss = { showChatDialog = false }
        )
    }
}

// 4. DOCTOR HOME SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoctorHomeScreen(viewModel: AppViewModel) {
    val doctorUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val patients by viewModel.allPatients.collectAsStateWithLifecycle()
    val allLogs by viewModel.patientFoodLogs.collectAsStateWithLifecycle()
    val callRequests by viewModel.callSessions.collectAsStateWithLifecycle()
    val activePartner by viewModel.activeChatPartnerEmail.collectAsStateWithLifecycle()
    val reviewedPatientHistory by viewModel.activePatientActivityHistory.collectAsStateWithLifecycle()

    var selectedPatientForReview by remember { mutableStateOf<User?>(null) }
    var showChatScreen by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var selectedPatientForReminder by remember { mutableStateOf<User?>(null) }
    var showPatientDirectory by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var callingPatient by remember { mutableStateOf<User?>(null) }
    var schedulingPatient by remember { mutableStateOf<User?>(null) }

    val activeDoctorPatients = remember(patients, doctorUser) {
        patients.filter { it.connectedDoctorEmail == doctorUser?.email }
    }

    // Safely compute pending video calls at top level instead of inside LazyColumnScope DSL
    val pendingCalls = remember(callRequests) {
        callRequests.filter { it.status == "REQUESTED" && it.requestedBy == "PATIENT" }
    }

    // Safely compute nutritional compliance at top-level instead of inside LazyColumnScope DSL
    val loggedMealTypes = remember(allLogs, selectedPatientForReview) {
        val activeEmail = selectedPatientForReview?.email ?: ""
        allLogs.filter { log ->
            log.patientEmail == activeEmail
        }.map { it.mealType }.toSet()
    }

    val greenBorder = GreenBorder
    val yellowBorder = YellowBorder
    val redBorder = RedBorder
    val (themeColor, labelText, calculatedPercent) = remember(loggedMealTypes, greenBorder, yellowBorder, redBorder) {
        val hasB = loggedMealTypes.contains("Breakfast")
        val hasL = loggedMealTypes.contains("Lunch")
        val hasD = loggedMealTypes.contains("Dinner")
        val loggedCount = listOf(hasB, hasL, hasD).filter { it }.size
        val score = (loggedCount * 100) / 3
        val color = when {
            score >= 90 -> greenBorder
            score > 10 -> yellowBorder
            else -> redBorder
        }
        val label = when {
            score >= 90 -> "SUFFICIENT COMPLIANCE"
            score > 10 -> "PARTIAL OMISSION"
            else -> "DEFICIT ADHERENCE"
        }
        Triple(color, label, score)
    }

    // Dialog overlays for Call and Appointment Scheduling
    if (callingPatient != null) {
        val pt = callingPatient!!
        var callDurationSeconds by remember { mutableStateOf(0) }
        var isCallConnected by remember { mutableStateOf(false) }
        
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(1500)
            isCallConnected = true
            while (true) {
                kotlinx.coroutines.delay(1000)
                callDurationSeconds++
            }
        }
        
        AlertDialog(
            onDismissRequest = { callingPatient = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        tint = if (isCallConnected) GreenBorder else YellowBorder,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isCallConnected) "Active Consultation Call" else "Outgoing Audio Call",
                        fontWeight = FontWeight.Bold,
                        color = Slate900
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(Blue50, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = pt.name.take(2).uppercase(),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Blue600
                        )
                    }
                    Text(pt.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Slate800)
                    Text(pt.email, fontSize = 12.sp, color = Slate500)
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    if (isCallConnected) {
                        Text(
                            text = stringResource(R.string.str_connected_string_format_java_util_locale_us)%02d:%02d", callDurationSeconds / 60, callDurationSeconds % 60)}",
                            fontSize = 14.sp,
                            color = GreenBorder,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(stringResource(R.string.str_ringing_36), fontSize = 14.sp, color = YellowBorder, fontWeight = FontWeight.Medium)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                Button(
                    onClick = { callingPatient = null },
                    colors = ButtonDefaults.buttonColors(containerColor = RedBorder),
                    modifier = Modifier.fillMaxWidth().testTag("end_simulated_call")
                ) {
                    Text(stringResource(R.string.str_end_call_37), fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (schedulingPatient != null) {
        val pt = schedulingPatient!!
        var dateText by remember { mutableStateOf("Tomorrow") }
        var timeText by remember { mutableStateOf("10:00 AM") }
        var reasonText by remember { mutableStateOf("Routine Diet Follow-up") }
        
        AlertDialog(
            onDismissRequest = { schedulingPatient = null },
            title = {
                Text(
                    text = stringResource(R.string.str_schedule_clinical_ap_184),
                    fontWeight = FontWeight.Bold,
                    color = Slate900
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.str_create_an_appointment_for_pt_name_this_will_increment_their_appointment_counter_and_notify_them_automatically),
                        fontSize = 12.sp,
                        color = Slate600
                    )
                    
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text(stringResource(R.string.str_date_38)) },
                        modifier = Modifier.fillMaxWidth().testTag("apt_date_input")
                    )
                    
                    OutlinedTextField(
                        value = timeText,
                        onValueChange = { timeText = it },
                        label = { Text(stringResource(R.string.str_time_39)) },
                        modifier = Modifier.fillMaxWidth().testTag("apt_time_input")
                    )
                    
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text(stringResource(R.string.str_reason___notes_40)) },
                        modifier = Modifier.fillMaxWidth().testTag("apt_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.scheduleAppointment(pt.email, dateText, timeText, reasonText)
                        schedulingPatient = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                    enabled = dateText.isNotEmpty() && timeText.isNotEmpty() && reasonText.isNotEmpty(),
                    modifier = Modifier.testTag("apt_schedule_confirm")
                ) {
                    Text(stringResource(R.string.str_schedule_41))
                }
            },
            dismissButton = {
                TextButton(onClick = { schedulingPatient = null }) {
                    Text(stringResource(R.string.str_cancel_42), color = Slate500)
                }
            }
        )
    }

    if (selectedPatientForReview != null) {
        val reviewedPatient = activeDoctorPatients.find { it.email == selectedPatientForReview!!.email } ?: selectedPatientForReview!!
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundSlate)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selectedPatientForReview = null }) {
                    Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.str_patient_details_43), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Slate900)
            }

            // Clinical Consultation Actions Row
            Card(
                colors = CardDefaults.cardColors(containerColor = AppWhite),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Slate100),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.str_clinical_actions_185),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Slate900
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Call Patient
                        Button(
                            onClick = { callingPatient = reviewedPatient },
                            colors = ButtonDefaults.buttonColors(containerColor = GreenBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("profile_call_btn"),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.str_call_44), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        // Video Call
                        Button(
                            onClick = { viewModel.startDoctorCall(reviewedPatient.email) },
                            colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("profile_video_btn"),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.str_video_45), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        // Chat
                        Button(
                            onClick = {
                                viewModel.setChatPartner(reviewedPatient.email)
                                showChatScreen = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Slate700),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("profile_chat_btn"),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.str_chat_46), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Reminder
                        Button(
                            onClick = { selectedPatientForReminder = reviewedPatient },
                            colors = ButtonDefaults.buttonColors(containerColor = YellowBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("profile_reminder_btn"),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.str_reminder_47), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        // Schedule Appointment
                        Button(
                            onClick = { schedulingPatient = reviewedPatient },
                            colors = ButtonDefaults.buttonColors(containerColor = Purple500),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("profile_appointment_btn"),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Event, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.str_appointment_48), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            
            PatientProfileView(reviewedPatient, viewModel = viewModel, canEdit = false)
            
            PatientActivityHistoryView(reviewedPatientHistory)

            val activePatientReminders by viewModel.activePatientReminders.collectAsStateWithLifecycle()
            
            Text(
                text = stringResource(R.string.str_clinical_reminders_h_186),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = Slate900
            )
            
            if (activePatientReminders.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AppWhite),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Slate100),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.str_no_reminders_sent_to_49), fontSize = 12.sp, color = Slate500)
                    }
                }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AppWhite),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Slate100),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        activePatientReminders.forEach { r ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(r.message, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate800)
                                    Text(stringResource(R.string.str_sent_r_formatteddate_r_formattedtime), fontSize = 9.sp, color = Slate400)
                                }
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Delivered",
                                    tint = GreenBorder,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (activePatientReminders.last() != r) {
                                HorizontalDivider(color = Slate100)
                            }
                        }
                    }
                }
            }
            
            Text(
                text = stringResource(R.string.str_nutritional_review_reviewedpatient_name),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = Slate900
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = AppWhite),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Slate100),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(stringResource(R.string.str_dietary_compliance_50), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Slate500, letterSpacing = 0.5.sp)
                        Text(labelText, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColor)
                    }
                    Text(
                        text = stringResource(R.string.str_calculatedpercent),
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = themeColor
                    )
                }
            }

            PatientNutritionReview(
                logs = allLogs,
                patientEmail = reviewedPatient.email
            )
            
            Spacer(modifier = Modifier.height(16.dp))
        }
    } else if (showPatientDirectory) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundSlate)
                .padding(16.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                IconButton(onClick = { showPatientDirectory = false }) {
                    Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.str_patient_directory_187),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Slate900
                )
            }

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.str_search_patient_51), fontSize = 13.sp) },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = "Search", tint = Slate400, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Clear", tint = Slate500, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = AppWhite,
                    unfocusedContainerColor = AppWhite,
                    focusedBorderColor = Blue600,
                    unfocusedBorderColor = Slate200
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .testTag("patient_search_input"),
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp)
            )

            // Filter Patients List
            val filteredPatients = remember(activeDoctorPatients, searchQuery) {
                if (searchQuery.trim().isEmpty()) {
                    activeDoctorPatients
                } else {
                    val query = searchQuery.trim()
                    activeDoctorPatients.filter { patient ->
                        patient.name.contains(query, ignoreCase = true) ||
                        patient.email.contains(query, ignoreCase = true)
                    }
                }
            }

            if (filteredPatients.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.People,
                            contentDescription = null,
                            tint = Slate400,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.str_no_matching_patients_188),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate700
                        )
                        Text(
                            text = stringResource(R.string.str_try_refining_your_se_189),
                            fontSize = 11.sp,
                            color = Slate500
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filteredPatients) { patient ->
                        val steps = patient.dailySteps
                        val (statusText, statusBg, statusTextClr) = when {
                            steps >= 4000 -> Triple("Healthy Activity", GreenBg, GreenText)
                            steps > 0 -> Triple("Low Activity", YellowBg, YellowText)
                            else -> Triple("No Activity Recorded", RedBg, RedText)
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = AppWhite),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, Slate100),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("patient_card_${patient.email}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Initials Avatar
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(Blue50),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = patient.name.take(2).uppercase(),
                                            color = Blue600,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = patient.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Slate900
                                        )
                                        Text(
                                            text = stringResource(R.string.str_age_patient_age_gender_patient_gender),
                                            fontSize = 11.sp,
                                            color = Slate500
                                        )
                                        
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(top = 2.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(if (patient.isOnline) GreenBorder else Slate400)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (patient.isOnline) "Online" else "Offline",
                                                fontSize = 10.sp,
                                                color = if (patient.isOnline) GreenBorder else Slate400,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                    
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(statusBg)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = statusText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = statusTextClr
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = Slate50)
                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(stringResource(R.string.str_today_s_steps_52), fontSize = 8.sp, color = Slate400, fontWeight = FontWeight.Bold)
                                        Text(stringResource(R.string.str_patient_dailysteps_steps), fontSize = 12.sp, color = Slate800, fontWeight = FontWeight.SemiBold)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(stringResource(R.string.str_last_active_53), fontSize = 8.sp, color = Slate400, fontWeight = FontWeight.Bold)
                                        val formattedLastActive = remember(patient.lastUpdatedTime) {
                                            if (patient.lastUpdatedTime == 0L) "Never"
                                            else {
                                                val diffMs = System.currentTimeMillis() - patient.lastUpdatedTime
                                                val diffMins = diffMs / (60 * 1000)
                                                when {
                                                    diffMins < 1 -> "Just now"
                                                    diffMins < 60 -> "$diffMins mins ago"
                                                    diffMins < 1440 -> "${diffMins / 60} hours ago"
                                                    else -> "${diffMins / 1440} days ago"
                                                }
                                            }
                                        }
                                        Text(formattedLastActive, fontSize = 12.sp, color = Slate800, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            selectedPatientForReview = patient
                                            viewModel.selectPatientForLogs(patient.email)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Blue50, contentColor = Blue600),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .height(28.dp)
                                            .testTag("view_profile_${patient.email}")
                                    ) {
                                        Text(stringResource(R.string.str_view_profile_54), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        // 📞 Audio Call
                                        IconButton(
                                            onClick = { callingPatient = patient },
                                            modifier = Modifier
                                                .size(28.dp)
                                                .background(GreenBg, CircleShape)
                                                .testTag("call_${patient.email}")
                                        ) {
                                            Icon(Icons.Default.Call, "Audio Call", tint = GreenBorder, modifier = Modifier.size(14.dp))
                                        }

                                        // 💬 Chat
                                        IconButton(
                                            onClick = {
                                                viewModel.setChatPartner(patient.email)
                                                showChatScreen = true
                                            },
                                            modifier = Modifier
                                                .size(28.dp)
                                                .background(Slate100, CircleShape)
                                                .testTag("chat_to_${patient.email}")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Chat, "Chat", tint = Slate700, modifier = Modifier.size(13.dp))
                                        }

                                        // 🎥 Video Call
                                        IconButton(
                                            onClick = { viewModel.startDoctorCall(patient.email) },
                                            modifier = Modifier
                                                .size(28.dp)
                                                .background(Blue50, CircleShape)
                                                .testTag("videocall_to_${patient.email}")
                                        ) {
                                            Icon(Icons.Default.Videocam, "Video Call", tint = Blue600, modifier = Modifier.size(14.dp))
                                        }

                                        // 🔔 Send Reminder
                                        IconButton(
                                            onClick = { selectedPatientForReminder = patient },
                                            modifier = Modifier
                                                .size(28.dp)
                                                .background(YellowBg, CircleShape)
                                                .testTag("reminder_to_${patient.email}")
                                        ) {
                                            Icon(Icons.Default.NotificationsActive, "Send Reminder", tint = YellowBorder, modifier = Modifier.size(14.dp))
                                        }

                                        // 📅 Schedule Appointment
                                        IconButton(
                                            onClick = { schedulingPatient = patient },
                                            modifier = Modifier
                                                .size(28.dp)
                                                .background(Purple50, CircleShape)
                                                .testTag("btn_schedule_apt_${patient.email}")
                                        ) {
                                            Icon(Icons.Default.Event, "Schedule Appointment", tint = Purple600, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundSlate)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
        ) {

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Slate900),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.str_clinical_practitione_190),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Blue500,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = doctorUser?.name ?: "Doctor",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = AppWhite
                        )
                        Text(
                            text = doctorUser?.clinicSpecialty ?: "Oncology Specialist",
                            fontSize = 11.sp,
                            color = Slate400
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Blue600),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.str_activedoctorpatients_size),
                                fontWeight = FontWeight.Bold,
                                color = AppWhite,
                                fontSize = 16.sp
                            )
                            Text(
                                text = stringResource(R.string.str_patients_191),
                                fontSize = 7.sp,
                                color = AppWhite.copy(alpha = 0.8f),
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Blue50),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Blue100),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showPatientDirectory = true }
                    .testTag("btn_view_patients")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(Blue600, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.People,
                            contentDescription = "View Patients",
                            tint = AppWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.str_view_patients_direct_192),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate900
                        )
                        Text(
                            text = stringResource(R.string.str_search_assigned_pati_193),
                            fontSize = 11.sp,
                            color = Slate500
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ArrowForward,
                        contentDescription = "Go",
                        tint = Slate400,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppWhite),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Slate100),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (doctorUser?.isOnline == true) GreenBorder else RedBorder)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.str_consultation_status_194),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate500,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = if (doctorUser?.isOnline == true) "Online & Accepting Calls" else "Offline (Do Not Disturb)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                        }
                    }
                    Switch(
                        checked = doctorUser?.isOnline == true,
                        onCheckedChange = {
                            viewModel.toggleDoctorOnlineStatus()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AppWhite,
                            checkedTrackColor = GreenBorder,
                            uncheckedThumbColor = AppWhite,
                            uncheckedTrackColor = RedBorder
                        ),
                        modifier = Modifier.testTag("doctor_online_switch")
                    )
                }
            }
        }

        // Missed Call Notification list
        val missedCalls = callRequests.filter { it.status == "MISSED" }
        if (missedCalls.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RedBg),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, RedBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.PhoneMissed,
                                contentDescription = "Missed Calls",
                                tint = RedBorder
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.str_missed_consultation_requests_missedcalls_size),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = RedText
                            )
                        }
                        
                        Text(
                            text = stringResource(R.string.str_patients_attempted_t_195),
                            fontSize = 11.sp,
                            color = RedText
                        )
                        
                        missedCalls.forEach { session ->
                            val patientName = patients.find { it.email == session.patientEmail }?.name ?: session.patientEmail
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(AppWhite, RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(patientName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate900)
                                    Text(stringResource(R.string.str_missed_consultation_55), fontSize = 10.sp, color = Slate500)
                                }
                                TextButton(
                                    onClick = {
                                        viewModel.resolveMissedCall(session.id)
                                    },
                                    modifier = Modifier.testTag("dismiss_missed_call_${session.id}")
                                ) {
                                    Text(stringResource(R.string.str_clear_56), color = RedBorder, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Call Requests Waiting Notification Box with horizontal emergency accent
        if (pendingCalls.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pendingCalls.forEach { session ->
                        val pt = patients.find { it.email == session.patientEmail }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = AppWhite),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Slate100),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(5.dp)
                                        .fillMaxHeight()
                                        .background(RedBorder)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(RedBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Notifications,
                                                contentDescription = null,
                                                tint = RedBorder,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = stringResource(R.string.str_incoming_video_reque_196),
                                                fontSize = 9.sp,
                                                color = RedBorder,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.5.sp
                                            )
                                            Text(
                                                text = stringResource(R.string.str_pt_name_session_patientemail_wants_to_consult),
                                                color = Slate900,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    
                                    Button(
                                        onClick = { viewModel.startDoctorCall(session.patientEmail) },
                                        colors = ButtonDefaults.buttonColors(containerColor = RedBorder),
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .height(30.dp)
                                            .testTag("incoming_call_${session.patientEmail}")
                                    ) {
                                        Text(stringResource(R.string.str_accept_call_57), fontSize = 10.sp, color = AppWhite, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val pendingPatients = activeDoctorPatients.filter { !it.approved }
        val approvedPatients = activeDoctorPatients.filter { it.approved }
        
        if (pendingPatients.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.str_pending_approvals_197),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = Slate900,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(pendingPatients) { patient ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, YellowBorder),
                    colors = CardDefaults.cardColors(containerColor = YellowBg)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(YellowBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = patient.name.take(2).uppercase(),
                                    color = YellowBorder,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = patient.name,
                                    fontWeight = FontWeight.Bold,
                                    color = Slate900,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = patient.email,
                                    fontSize = 11.sp,
                                    color = Slate500
                                )
                            }
                        }
                        
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(
                                onClick = { viewModel.rejectPatient(patient.email) },
                                modifier = Modifier.size(36.dp).background(RedBg, CircleShape)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Reject", tint = RedBorder, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { viewModel.approvePatient(patient.email) },
                                modifier = Modifier.size(36.dp).background(GreenBg, CircleShape)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = "Approve", tint = GreenBorder, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        item {
            Text(
                text = stringResource(R.string.str_bound_directory_pati_198),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = Slate900,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (approvedPatients.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AppWhite),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Slate100),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.str_no_approved_patients_199),
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(approvedPatients) { patient ->
                val isSelected = selectedPatientForReview?.email == patient.email
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedPatientForReview = patient
                            viewModel.selectPatientForLogs(patient.email)
                        },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (isSelected) Blue600 else Slate100),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) Blue50 else AppWhite
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) Blue100 else Slate100),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = patient.name.take(2).uppercase(),
                                    color = if (isSelected) Blue600 else Slate600,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = patient.name,
                                    fontWeight = FontWeight.Bold,
                                    color = Slate900,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = patient.email,
                                    fontSize = 11.sp,
                                    color = Slate500
                                )
                                
                                if (!patient.trackingEnabled) {
                                    Text(
                                        text = stringResource(R.string.str_status__no_activity_200),
                                        fontSize = 11.sp,
                                        color = Slate600,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.str_steps__0___distance_201),
                                        fontSize = 11.sp,
                                        color = Slate500,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                } else {
                                    Text(
                                        text = stringResource(R.string.str_status__activity_rec_202),
                                        fontSize = 11.sp,
                                        color = Slate600,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.str_steps_patient_dailysteps_distance_string_format_java_util_locale_us)%.0f", patient.distanceKm * 1000.0)} • Calories: ${patient.activityCalories}",
                                        fontSize = 11.sp,
                                        color = Slate500,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    viewModel.setChatPartner(patient.email)
                                    showChatScreen = true
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(Slate100, CircleShape)
                                    .testTag("chat_to_${patient.email}")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = "Message Log",
                                    tint = Slate700,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    viewModel.startDoctorCall(patient.email)
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(Blue100, CircleShape)
                                    .testTag("videocall_to_${patient.email}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = "Direct Call stream",
                                    tint = Blue600,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    selectedPatientForReminder = patient
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(YellowBg, CircleShape)
                                    .testTag("reminder_to_${patient.email}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = "Send Direct Reminder",
                                    tint = YellowBorder,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Support & Admin Consultation Desk
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppWhite),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Slate100),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
            ) {
                val adminRequests by viewModel.adminRequests.collectAsStateWithLifecycle()
                val doctorUser by viewModel.currentUser.collectAsStateWithLifecycle()
                var showRequestDialog by remember { mutableStateOf(false) }
                var selectedRequestType by remember { mutableStateOf("CALLBACK") } // CALLBACK or EMAIL
                
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = "Contact Admin Desk",
                            tint = Blue600,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.str_help_desk___admin_su_58),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = Slate900
                        )
                    }
                    
                    Text(
                        text = stringResource(R.string.str_secure_direct_commun_203),
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate500,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Option 1: Callback Card Action
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Blue50),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    selectedRequestType = "CALLBACK"
                                    showRequestDialog = true
                                }
                                .testTag("doctor_request_callback_btn")
                        ) {
                            Column(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(imageVector = Icons.Default.Call, contentDescription = null, tint = Blue600, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(stringResource(R.string.str_request_callback_59), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Blue600)
                            }
                        }
                        
                        // Option 2: Email-back Card Action
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Slate100),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    selectedRequestType = "EMAIL"
                                    showRequestDialog = true
                                }
                                .testTag("doctor_request_emailback_btn")
                        ) {
                            Column(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(imageVector = Icons.Default.Email, contentDescription = null, tint = Slate700, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(stringResource(R.string.str_request_email_back_60), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate700)
                            }
                        }
                    }

                    // Log history list of physician's support submissions
                    val selfRequests = remember(adminRequests, doctorUser) {
                        adminRequests.filter { it.doctorEmail == doctorUser?.email }
                    }
                    if (selfRequests.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(stringResource(R.string.str_active_requests_61), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate600)
                        Spacer(modifier = Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            selfRequests.forEach { req ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Slate50, RoundedCornerShape(8.dp))
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (req.requestType == "CALLBACK") Icons.Default.Call else Icons.Default.Email,
                                            contentDescription = null,
                                            tint = if (req.requestType == "CALLBACK") Blue600 else Slate600,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column {
                                            Text(
                                                text = if (req.requestType == "CALLBACK") "TELEPHONE CALLBACK" else "EMAIL CORRESPONDENCE",
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Slate400
                                            )
                                            Text(
                                                text = req.description,
                                                fontSize = 11.sp,
                                                color = Slate900,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    
                                    val isPending = req.status == "PENDING"
                                    val statusColor = if (isPending) YellowBorder else GreenBorder
                                    val statusBg = if (isPending) YellowBg else GreenBg
                                    Text(
                                        text = req.status,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor,
                                        modifier = Modifier
                                            .background(statusBg, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                
                if (showRequestDialog) {
                    var noteText by remember { mutableStateOf("") }
                    var submitErrorText by remember { mutableStateOf("") }
                    
                    AlertDialog(
                        onDismissRequest = { showRequestDialog = false },
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    imageVector = if (selectedRequestType == "CALLBACK") Icons.Default.Call else Icons.Default.Email,
                                    contentDescription = null,
                                    tint = Blue600
                                )
                                Text(
                                    text = if (selectedRequestType == "CALLBACK") "Request Callback" else "Request Email-back",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Slate900
                                )
                            }
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.str_briefly_describe_you_204),
                                    fontSize = 12.sp,
                                    color = Slate600
                                )
                                OutlinedTextField(
                                    value = noteText,
                                    onValueChange = { 
                                        noteText = it
                                        submitErrorText = ""
                                    },
                                    label = { Text(stringResource(R.string.str_consultation_help_no_62)) },
                                    placeholder = { Text(stringResource(R.string.str_e_g__need_assistance_63)) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(100.dp)
                                        .testTag("admin_request_note_input")
                                )
                                if (submitErrorText.isNotEmpty()) {
                                    Text(submitErrorText, color = Color.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    if (noteText.trim().isEmpty()) {
                                        submitErrorText = "Please enter some details about your request."
                                    } else {
                                        viewModel.submitAdminRequest(selectedRequestType, noteText.trim()) {
                                            showRequestDialog = false
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                                modifier = Modifier.testTag("doctor_submit_request_confirm")
                            ) {
                                Text(stringResource(R.string.str_submit_64), color = AppWhite)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showRequestDialog = false }) {
                                Text(stringResource(R.string.str_cancel_65), color = Slate500)
                            }
                        }
                    )
                }
            }
        }

        // Doctor Account Settings Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppWhite),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Slate100),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Security Settings",
                                tint = Blue600,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                stringResource(R.string.str_account_security_66),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = Slate900
                            )
                        }
                        IconButton(
                            onClick = { showPasswordDialog = true },
                            modifier = Modifier
                                .testTag("doctor_change_password_trigger")
                                .background(Blue100.copy(alpha = 0.5f), CircleShape)
                        ) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit Password", tint = Blue600, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = stringResource(R.string.str_refresh_your_clinici_205),
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate500,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
        }
    }

    if (showPasswordDialog) {
        var passwordVal by remember { mutableStateOf("") }
        var passwordVisible by remember { mutableStateOf(false) }
        var statusText by remember { mutableStateOf("") }
        var isError by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            title = {
                Text(stringResource(R.string.str_update_password_67), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.str_provide_your_new_cli_68), fontSize = 13.sp, color = Slate600)
                    OutlinedTextField(
                        value = passwordVal,
                        onValueChange = { passwordVal = it },
                        label = { Text(stringResource(R.string.str_new_password_69)) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("doctor_new_password_input")
                    )
                    if (statusText.isNotEmpty()) {
                        Text(
                            text = statusText,
                            fontSize = 11.sp,
                            color = if (isError) RedBorder else GreenBorder,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (passwordVal.trim().isEmpty()) {
                            isError = true
                            statusText = "Password cannot be empty"
                        } else {
                            viewModel.changeSelfPassword(passwordVal.trim()) {
                                isError = false
                                statusText = "Password changed successfully!"
                                passwordVal = ""
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                    modifier = Modifier.testTag("doctor_save_password")
                ) {
                    Text(stringResource(R.string.str_save_70))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasswordDialog = false }) {
                    Text(stringResource(R.string.str_cancel_71), color = Slate500)
                }
            }
        )
    }

    val partner = activePartner
    val curDoc = doctorUser
    if (showChatScreen && curDoc != null && partner != null) {
        ChatWindowDialog(
            viewModel = viewModel,
            clientEmail = curDoc.email,
            partnerEmail = partner,
            partnerName = "Patient Chat: $partner",
            onDismiss = { showChatScreen = false }
        )
    }

    if (selectedPatientForReminder != null) {
        val targetPatient = selectedPatientForReminder!!
        var customReminderText by remember { mutableStateOf("") }
        val predefinedReminders = listOf(
            "Please update your daily activity steps tracker.",
            "Please log all meals, water intake, and calories.",
            "Please complete your health metrics survey.",
            "Please review the prescribed clinical diet plan."
        )
        AlertDialog(
            onDismissRequest = { selectedPatientForReminder = null },
            title = { Text(stringResource(R.string.str_send_direct_reminder_to_targetpatient_name), fontWeight = FontWeight.Bold, color = Slate900) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.str_select_a_clinical_re_72), fontSize = 12.sp, color = Slate600)
                    predefinedReminders.forEach { template ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Slate100),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    customReminderText = template
                                }
                        ) {
                            Text(
                                text = template,
                                modifier = Modifier.padding(10.dp),
                                fontSize = 12.sp,
                                color = Slate800,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = customReminderText,
                        onValueChange = { customReminderText = it },
                        placeholder = { Text(stringResource(R.string.str_or_enter_custom_remi_73), fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth().testTag("custom_reminder_input"),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (customReminderText.isNotEmpty()) {
                            viewModel.sendReminder(targetPatient.email, customReminderText)
                            selectedPatientForReminder = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                    enabled = customReminderText.isNotEmpty(),
                    modifier = Modifier.testTag("send_reminder_confirm")
                ) {
                    Text(stringResource(R.string.str_send_reminder_74))
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedPatientForReminder = null }) {
                    Text(stringResource(R.string.str_cancel_75), color = Slate500)
                }
            }
        )
    }
}

// 5. SUPER ADMIN WORKBENCH SCREEN
@Composable
fun AdminHomeScreen(viewModel: AppViewModel) {
    val doctors by viewModel.allDoctors.collectAsStateWithLifecycle()
    val patients by viewModel.allPatients.collectAsStateWithLifecycle()
    val adminRequests by viewModel.adminRequests.collectAsStateWithLifecycle()
    val pendingRequestsCount = remember(adminRequests) {
        adminRequests.filter { it.status == "PENDING" }.size
    }

    var activeTab by remember { mutableStateOf("PENDING") } // PENDING, CLINICIANS, PATIENTS, CONNECTIONS

    var showTransferAccessDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var userEmailToChangePassword by remember { mutableStateOf<String?>(null) }
    var userNameToChangePassword by remember { mutableStateOf("") }

    // Dialog: Change Password for Doctor or Patient
    if (userEmailToChangePassword != null) {
        var newPass by remember { mutableStateOf("") }
        var passError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { userEmailToChangePassword = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = Blue600)
                    Text(stringResource(R.string.str_change_password_76), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.str_reset_credentials_for_n_usernametochangepassword_useremailtochangepassword),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Slate600
                    )

                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { 
                            newPass = it
                            passError = null
                        },
                        label = { Text(stringResource(R.string.str_new_password_77)) },
                        placeholder = { Text(stringResource(R.string.str_enter_secure_passwor_78)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_password_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Blue600,
                            unfocusedBorderColor = Slate300
                        )
                    )

                    if (passError != null) {
                        Text(passError!!, color = Color.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPass.trim().isEmpty()) {
                            passError = "Password cannot be empty"
                        } else {
                            viewModel.changeUserPassword(userEmailToChangePassword!!, newPass.trim()) {
                                userEmailToChangePassword = null
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                    modifier = Modifier.testTag("submit_password_change")
                ) {
                    Text(stringResource(R.string.str_update_password_79), color = AppWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { userEmailToChangePassword = null }) {
                    Text(stringResource(R.string.str_cancel_80), color = Slate500)
                }
            }
        )
    }

    // Dialog: System Settings
    if (showSettingsDialog) {
        var tempJitsiUrl by remember { mutableStateOf(viewModel.jitsiServerUrl.value) }
        var saveStatus by remember { mutableStateOf("") }
        
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.Settings, contentDescription = null, tint = Slate600)
                    Text(stringResource(R.string.str_system_settings_81), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.str_video_consultation_s_206),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate700
                    )
                    Text(
                        text = stringResource(R.string.str_specify_the_custom_j_207),
                        fontSize = 11.sp,
                        color = Slate500
                    )
                    
                    OutlinedTextField(
                        value = tempJitsiUrl,
                        onValueChange = { 
                            tempJitsiUrl = it
                            saveStatus = ""
                        },
                        placeholder = { Text(stringResource(R.string.str_https___your_jitsi_s_82)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("jitsi_server_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Blue600,
                            unfocusedBorderColor = Slate300
                        )
                    )
                    
                    if (saveStatus.isNotEmpty()) {
                        Text(saveStatus, color = GreenBorder, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateJitsiServerUrl(tempJitsiUrl)
                        saveStatus = "Saved Successfully!"
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                    modifier = Modifier.testTag("save_jitsi_server")
                ) {
                    Text(stringResource(R.string.str_save_83), color = AppWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text(stringResource(R.string.str_close_84), color = Slate500)
                }
            }
        )
    }

    // Dialog: Transfer Super Admin Access to another account
    if (showTransferAccessDialog) {
        var newAdminEmail by remember { mutableStateOf("") }
        var newAdminPassword by remember { mutableStateOf("") }
        var passwordVisible by remember { mutableStateOf(false) }
        var transferError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showTransferAccessDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.SwapHoriz, contentDescription = null, tint = YellowBorder)
                    Text(stringResource(R.string.str_transfer_super_admin_85), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.str_this_action_transfer_208),
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate600
                    )

                    OutlinedTextField(
                        value = newAdminEmail,
                        onValueChange = { 
                            newAdminEmail = it
                            transferError = null
                        },
                        label = { Text(stringResource(R.string.str_new_admin_email_86)) },
                        placeholder = { Text(stringResource(R.string.str_admin_new_nutrimonit_87)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("transfer_admin_email"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = YellowBorder,
                            unfocusedBorderColor = Slate300
                        )
                    )

                    OutlinedTextField(
                        value = newAdminPassword,
                        onValueChange = { 
                            newAdminPassword = it
                            transferError = null
                        },
                        label = { Text(stringResource(R.string.str_new_admin_password_88)) },
                        placeholder = { Text(stringResource(R.string.str__89)) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("transfer_admin_password"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = YellowBorder,
                            unfocusedBorderColor = Slate300
                        )
                    )

                    if (transferError != null) {
                        Text(transferError!!, color = Color.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val emailTrimmed = newAdminEmail.trim()
                        val passTrimmed = newAdminPassword.trim()
                        if (emailTrimmed.isEmpty() || !emailTrimmed.contains("@")) {
                            transferError = "Please enter a valid transferee email address"
                        } else if (passTrimmed.length < 4) {
                            transferError = "Password must be at least 4 characters long"
                        } else {
                            viewModel.transferAdminAccess(emailTrimmed, passTrimmed) {
                                showTransferAccessDialog = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = YellowBorder),
                    modifier = Modifier.testTag("submit_transfer_access")
                ) {
                    Text(stringResource(R.string.str_transfer_access_now_90), color = AppWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTransferAccessDialog = false }) {
                    Text(stringResource(R.string.str_cancel_91), color = Slate500)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundSlate)
            .padding(16.dp)
    ) {
        // Top row with title and beautiful transfer access action button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.str_super_admin_workbenc_209),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Slate900
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showSettingsDialog = true }) {
                    Icon(imageVector = Icons.Default.Settings, contentDescription = "Settings", tint = Slate500)
                }
                Button(
                    onClick = { showTransferAccessDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = YellowBg),
                    border = BorderStroke(1.dp, YellowBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("transfer_access_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = null,
                        tint = YellowBorder,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.str_transfer_access_92), color = YellowText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Stats boxes
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(84.dp),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Slate100),
                colors = CardDefaults.cardColors(containerColor = AppWhite)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.str_total_clinicians_210),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate500,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.str_doctors_size),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = Slate900
                    )
                }
            }
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(84.dp),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Slate100),
                colors = CardDefaults.cardColors(containerColor = AppWhite)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.str_active_patients_211),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate500,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.str_patients_size),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = Slate900
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Quick Action Row for Administrative Settings
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            var showAdminPasswordChangeDialog by remember { mutableStateOf(false) }
            var showWipeAccountsDialog by remember { mutableStateOf(false) }

            // Button 1: Change Admin Password
            Button(
                onClick = { showAdminPasswordChangeDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = Blue50),
                border = BorderStroke(1.dp, Blue200),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(36.dp).testTag("admin_change_password_btn")
            ) {
                Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = Blue600, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.str_change_password_93), color = Blue800, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }

            // Button 2: Remove All Accounts
            Button(
                onClick = { showWipeAccountsDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = RedBg),
                border = BorderStroke(1.dp, RedBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1.2f).height(36.dp).testTag("admin_remove_all_accounts_btn")
            ) {
                Icon(imageVector = Icons.Default.Delete, contentDescription = null, tint = RedBorder, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.str_remove_all_accounts_94), color = RedText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }

            // Dialog: Change Admin Password
            if (showAdminPasswordChangeDialog) {
                var newAdminPass by remember { mutableStateOf("") }
                var passwordVisible by remember { mutableStateOf(false) }
                var adminPassError by remember { mutableStateOf<String?>(null) }
                var successText by remember { mutableStateOf("") }

                AlertDialog(
                    onDismissRequest = { showAdminPasswordChangeDialog = false },
                    title = {
                        Text(stringResource(R.string.str_change_admin_passwor_95), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.str_enter_a_new_password_96), fontSize = 13.sp, color = Slate600)
                            OutlinedTextField(
                                value = newAdminPass,
                                onValueChange = { 
                                    newAdminPass = it
                                    adminPassError = null
                                    successText = ""
                                },
                                label = { Text(stringResource(R.string.str_new_admin_password_97)) },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("new_admin_password_input")
                            )
                            if (adminPassError != null) {
                                Text(adminPassError!!, color = Color.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            if (successText.isNotEmpty()) {
                                Text(successText, color = GreenBorder, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (newAdminPass.trim().isEmpty()) {
                                    adminPassError = "Password cannot be empty"
                                } else {
                                    viewModel.changeSelfPassword(newAdminPass.trim()) {
                                        successText = "Your password has been changed successfully!"
                                        newAdminPass = ""
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                            modifier = Modifier.testTag("admin_verify_password_change_btn")
                        ) {
                            Text(stringResource(R.string.str_update_98))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAdminPasswordChangeDialog = false }) {
                            Text(stringResource(R.string.str_cancel_99), color = Slate500)
                        }
                    }
                )
            }

            // Dialog: Remove All Registered Accounts
            if (showWipeAccountsDialog) {
                var verificationPassword by remember { mutableStateOf("") }
                var passwordVisible by remember { mutableStateOf(false) }
                var verificationError by remember { mutableStateOf<String?>(null) }
                var successText by remember { mutableStateOf("") }

                AlertDialog(
                    onDismissRequest = { showWipeAccountsDialog = false },
                    title = {
                        Text(stringResource(R.string.str_confirm_mass_reset_100), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = RedBorder)
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                stringResource(R.string.str_this_will_permanentl_101),
                                fontSize = 12.sp,
                                color = Slate600
                            )
                            Text(
                                stringResource(R.string.str_please_verify_your_s_102),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                            OutlinedTextField(
                                value = verificationPassword,
                                onValueChange = { 
                                    verificationPassword = it
                                    verificationError = null
                                    successText = ""
                                },
                                label = { Text(stringResource(R.string.str_verify_admin_passwor_103)) },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("admin_verification_password_input")
                            )
                            if (verificationError != null) {
                                Text(verificationError!!, color = Color.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            if (successText.isNotEmpty()) {
                                Text(successText, color = GreenBorder, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val currentAdmin = viewModel.currentUser.value
                                if (currentAdmin == null) {
                                    verificationError = "No logged in admin session found"
                                    return@Button
                                }
                                if (verificationPassword != currentAdmin.passwordHash) {
                                    verificationError = "Incorrect admin password"
                                } else {
                                    viewModel.clearAllRegisteredAccounts {
                                        successText = "All registered accounts removed successfully."
                                        verificationPassword = ""
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RedBorder),
                            modifier = Modifier.testTag("admin_wipe_confirm_btn")
                        ) {
                            Text(stringResource(R.string.str_wipe_database_104), color = AppWhite)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showWipeAccountsDialog = false }) {
                            Text(stringResource(R.string.str_cancel_105), color = Slate500)
                        }
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Tab Row with clean, custom styling
        TabRow(
            selectedTabIndex = when (activeTab) {
                "PENDING" -> 0
                "CLINICIANS" -> 1
                "PATIENTS" -> 2
                "CONNECTIONS" -> 3
                else -> 4
            },
            containerColor = AppWhite,
            contentColor = Blue600,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, Slate100, RoundedCornerShape(12.dp))
        ) {
            Tab(
                selected = activeTab == "PENDING",
                onClick = { activeTab = "PENDING" },
                text = { Text(stringResource(R.string.str_approvals_doctors_filter_it_approved_size), fontSize = 9.sp, fontWeight = FontWeight.Bold) },
                selectedContentColor = Blue600,
                unselectedContentColor = Slate500
            )
            Tab(
                selected = activeTab == "CLINICIANS",
                onClick = { activeTab = "CLINICIANS" },
                text = { Text(stringResource(R.string.str_doctors_106), fontSize = 9.sp, fontWeight = FontWeight.Bold) },
                selectedContentColor = Blue600,
                unselectedContentColor = Slate500
            )
            Tab(
                selected = activeTab == "PATIENTS",
                onClick = { activeTab = "PATIENTS" },
                text = { Text(stringResource(R.string.str_patients_107), fontSize = 9.sp, fontWeight = FontWeight.Bold) },
                selectedContentColor = Blue600,
                unselectedContentColor = Slate500
            )
            Tab(
                selected = activeTab == "CONNECTIONS",
                onClick = { activeTab = "CONNECTIONS" },
                text = { Text(stringResource(R.string.str_staff_map_108), fontSize = 9.sp, fontWeight = FontWeight.Bold) },
                selectedContentColor = Blue600,
                unselectedContentColor = Slate500
            )
            Tab(
                selected = activeTab == "SUPPORT",
                onClick = { activeTab = "SUPPORT" },
                text = { Text(stringResource(R.string.str_support_pendingrequestscount), fontSize = 9.sp, fontWeight = FontWeight.Bold) },
                selectedContentColor = Blue600,
                unselectedContentColor = Slate500
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                "PENDING" -> {
                    val pendingDocs = doctors.filter { !it.approved }
                    if (pendingDocs.isEmpty()) {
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
                                        text = stringResource(R.string.str_no_clinical_doctor_r_212),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate500,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(pendingDocs) { doc ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AppWhite),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Slate100),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(5.dp)
                                            .fillMaxHeight()
                                            .background(Blue600)
                                    )
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            text = stringResource(R.string.str_pending_credential_r_213),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Blue600,
                                            letterSpacing = 0.5.sp
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(doc.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
                                        Text(stringResource(R.string.str_credential_email_doc_email), fontSize = 11.sp, color = Slate500)
                                        Text(stringResource(R.string.str_professional_role_specialty_doc_clinicspecialty), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate600)
                                        
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Button(
                                                onClick = { viewModel.approveDoctor(doc.email) },
                                                modifier = Modifier
                                                    .weight(1.2f)
                                                    .testTag("approve_${doc.email}"),
                                                colors = ButtonDefaults.buttonColors(containerColor = GreenBorder),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text(stringResource(R.string.str_approve_account_109), fontSize = 11.sp, color = AppWhite, fontWeight = FontWeight.Bold)
                                            }
                                            Button(
                                                onClick = { viewModel.deleteUser(doc.email) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("reject_${doc.email}"),
                                                colors = ButtonDefaults.buttonColors(containerColor = Slate100),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text(stringResource(R.string.str_reject_deny_110), fontSize = 11.sp, color = Slate700, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "CLINICIANS" -> {
                    val approvedDocs = doctors.filter { it.approved }
                    if (approvedDocs.isEmpty()) {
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
                                        stringResource(R.string.str_no_authorized_clinic_111),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate500,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(approvedDocs) { doc ->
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
                                                    .background(Blue100),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = doc.name.take(2).uppercase(),
                                                    color = Blue600,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(doc.name, fontWeight = FontWeight.Bold, color = Slate900, fontSize = 14.sp)
                                                Text(doc.clinicSpecialty, fontSize = 11.sp, color = Slate500)
                                            }
                                        }
                                        val filterAllotments = patients.filter { it.connectedDoctorEmail == doc.email }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Slate100)
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.str_filterallotments_size_patients_bound),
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
                                        if (doc.isSuspended) {
                                            Button(
                                                onClick = { viewModel.resumeDoctor(doc.email) },
                                                colors = ButtonDefaults.buttonColors(containerColor = GreenBorder),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1.5f)
                                                    .height(36.dp)
                                                    .testTag("resume_${doc.email}")
                                            ) {
                                                Text(stringResource(R.string.str_resume_service_112), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AppWhite)
                                             }
                                         } else {
                                             Button(
                                                 onClick = { viewModel.suspendDoctor(doc.email) },
                                                 colors = ButtonDefaults.buttonColors(containerColor = RedBorder),
                                                 shape = RoundedCornerShape(10.dp),
                                                 modifier = Modifier
                                                     .weight(1.5f)
                                                     .height(36.dp)
                                                     .testTag("suspend_${doc.email}")
                                             ) {
                                                 Text(stringResource(R.string.str_stop_license_113), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AppWhite)
                                             }
                                         }

                                        Button(
                                            onClick = {
                                                userNameToChangePassword = doc.name
                                                userEmailToChangePassword = doc.email
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Blue50),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1.5f)
                                                .height(36.dp)
                                                .testTag("change_password_doc_${doc.email}")
                                        ) {
                                            Text(stringResource(R.string.str_change_pw_114), fontSize = 10.sp, color = Blue800, fontWeight = FontWeight.Bold)
                                        }

                                        Button(
                                            onClick = { viewModel.deleteUser(doc.email) },
                                            colors = ButtonDefaults.buttonColors(containerColor = Slate100),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(36.dp)
                                                .testTag("delete_${doc.email}")
                                        ) {
                                            Text(stringResource(R.string.str_remove_115), fontSize = 10.sp, color = Slate700, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "PATIENTS" -> {
                    if (patients.isEmpty()) {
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
                                        text = stringResource(R.string.str_no_clinic_patients_r_214),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate500,
                                        textAlign = TextAlign.Center
                                    )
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
                                    Text(stringResource(R.string.str_clinic_access_keys_doc_email), fontSize = 11.sp, color = Slate500)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.str_direct_bound_patients_allotted_size),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Blue600,
                                        letterSpacing = 0.3.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    allotted.forEach { patient ->
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            color = Slate50,
                                            border = BorderStroke(1.dp, Slate100)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(patient.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate900)
                                                Text(patient.email, fontSize = 10.sp, color = Slate500)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "SUPPORT" -> {
                    if (adminRequests.isEmpty()) {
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
                                        text = stringResource(R.string.str_no_callback_or_email_216),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate500,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(adminRequests) { req ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AppWhite),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Slate100),
                                modifier = Modifier.fillMaxWidth().testTag("support_request_${req.id}")
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = if (req.requestType == "CALLBACK") Icons.Default.Call else Icons.Default.Email,
                                                    contentDescription = null,
                                                    tint = if (req.requestType == "CALLBACK") Blue600 else Slate700,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (req.requestType == "CALLBACK") "TELEPHONE CALLBACK" else "EMAIL CORRESPONDENCE",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (req.requestType == "CALLBACK") Blue600 else Slate700,
                                                    letterSpacing = 0.5.sp
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = req.doctorName,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Slate900
                                            )
                                            Text(
                                                text = stringResource(R.string.str_clinician_req_doctoremail),
                                                fontSize = 11.sp,
                                                color = Slate500
                                            )
                                        }
                                        
                                        val isPending = req.status == "PENDING"
                                        val statusColor = if (isPending) YellowBorder else GreenBorder
                                        val statusBg = if (isPending) YellowBg else GreenBg
                                        Text(
                                            text = req.status,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = statusColor,
                                            modifier = Modifier
                                                .background(statusBg, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.str_request_description_217),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Slate500
                                    )
                                    Text(
                                        text = req.description,
                                        fontSize = 12.sp,
                                        color = Slate800,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                    
                                    if (req.status == "PENDING") {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = { viewModel.resolveAdminRequest(req.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = GreenBorder),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(36.dp)
                                                    .testTag("resolve_support_${req.id}")
                                            ) {
                                                Text(stringResource(R.string.str_mark_resolved_118), fontSize = 10.sp, color = AppWhite, fontWeight = FontWeight.Bold)
                                            }
                                            
                                            Button(
                                                onClick = { viewModel.deleteAdminRequest(req.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Slate100),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .height(36.dp)
                                                    .testTag("delete_support_${req.id}")
                                            ) {
                                                Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = Slate500, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Button(
                                            onClick = { viewModel.deleteAdminRequest(req.id) },
                                            colors = ButtonDefaults.buttonColors(containerColor = Slate100),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(36.dp)
                                                .testTag("delete_support_${req.id}")
                                        ) {
                                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = Slate500, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(stringResource(R.string.str_remove_call_email_re_119), fontSize = 10.sp, color = Slate700, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // SETTINGS removed from here
            }
        }
    }
}

// 6. REAL-TIME CHAT COMPACT SCREEN OVERLAY DIAGRAM
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatWindowDialog(
    viewModel: AppViewModel,
    clientEmail: String,
    partnerEmail: String,
    partnerName: String,
    onDismiss: () -> Unit
) {
    val messages by viewModel.currentChatHistory.collectAsStateWithLifecycle()
    var inputMsg by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss, 
                modifier = Modifier.testTag("close_chat_btn"),
                colors = ButtonDefaults.textButtonColors(contentColor = Slate500)
            ) {
                Text(stringResource(R.string.str_close_chat_room_120), fontWeight = FontWeight.SemiBold)
            }
        },
        shape = RoundedCornerShape(16.dp),
        containerColor = AppWhite,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Pulsing green live active-consultation dot
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(GreenBorder) // Active Emerald
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = partnerName, 
                            fontWeight = FontWeight.Bold, 
                            fontSize = 16.sp,
                            color = Slate800
                        )
                        Text(
                            text = stringResource(R.string.str_secure_consultation_218), 
                            fontSize = 10.sp, 
                            color = Slate400,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                
                IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close, 
                        contentDescription = "Close", 
                        tint = Slate400,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(350.dp)
            ) {
                HorizontalDivider(color = Slate100, modifier = Modifier.padding(bottom = 12.dp))
                
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Forum,
                                        contentDescription = null,
                                        tint = Slate300,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Text(
                                        stringResource(R.string.str_no_messages_yet_nsend_a_message_to_start_counseling),
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        color = Slate400,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    } else {
                        items(messages) { msg ->
                            val isMe = msg.senderEmail == clientEmail
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
                            ) {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isMe) Blue600 else Slate100
                                    ),
                                    shape = RoundedCornerShape(
                                        topStart = 14.dp,
                                        topEnd = 14.dp,
                                        bottomStart = if (isMe) 14.dp else 4.dp,
                                        bottomEnd = if (isMe) 4.dp else 14.dp
                                    ),
                                    modifier = Modifier.widthIn(max = 240.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = msg.message,
                                            color = if (isMe) AppWhite else Slate800,
                                            fontSize = 13.sp,
                                            lineHeight = 18.sp
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = msg.formattedTime,
                                            color = if (isMe) AppWhite.copy(alpha = 0.7f) else Slate400,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.align(Alignment.End)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputMsg,
                        onValueChange = { inputMsg = it },
                        placeholder = { Text(stringResource(R.string.str_type_message_121), fontSize = 13.sp, color = Slate400) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("chat_input_field"),
                        shape = RoundedCornerShape(25.dp), // Fully rounded modern medicine pill layout
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Blue600,
                            unfocusedBorderColor = Slate200,
                            focusedContainerColor = Slate100.copy(alpha = 0.5f),
                            unfocusedContainerColor = Slate100.copy(alpha = 0.5f),
                            focusedTextColor = Slate800,
                            unfocusedTextColor = Slate800
                        ),
                        singleLine = true
                    )
                    IconButton(
                        onClick = {
                            if (inputMsg.trim().isNotEmpty()) {
                                viewModel.sendChatMessage(inputMsg)
                                inputMsg = ""
                            }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Blue600)
                            .testTag("send_chat_msg_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send, // Elegant paper plane icon
                            contentDescription = "Send Message", 
                            tint = AppWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    )
}

// 7. SECURE LIVE TELEMEDICINE CONSULT WORKSPACE
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun VideoCallScreen(
    session: CallSession,
    role: String,
    viewModel: AppViewModel,
    onDecline: () -> Unit,
    onAccept: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var jitsiLaunched by remember { mutableStateOf(false) }

    // Register broadcast receiver for call termination
    DisposableEffect(session.id) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: android.content.Context?, intent: android.content.Intent?) {
                if (intent?.action == "org.jitsi.meet.CONFERENCE_TERMINATED") {
                    // Call ended from Jitsi UI
                    onDecline()
                }
            }
        }
        val filter = android.content.IntentFilter("org.jitsi.meet.CONFERENCE_TERMINATED")
        androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(context).registerReceiver(receiver, filter)
        
        onDispose {
            androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(context).unregisterReceiver(receiver)
        }
    }

    LaunchedEffect(session.status) {
        if (session.status == "ACTIVE" && !jitsiLaunched) {
            jitsiLaunched = true
            try {
                val currentServerUrl = viewModel.jitsiServerUrl.value
                val serverURL = java.net.URL(currentServerUrl)
                
                val userInfo = org.jitsi.meet.sdk.JitsiMeetUserInfo()
                userInfo.displayName = if (role == "DOCTOR") "Doctor" else "Patient"

                val options = org.jitsi.meet.sdk.JitsiMeetConferenceOptions.Builder()
                    .setServerURL(serverURL)
                    .setRoom(session.roomName)
                    .setUserInfo(userInfo)
                    .setFeatureFlag("welcomepage.enabled", false)
                    .setFeatureFlag("lobby-mode.enabled", false)
                    .setFeatureFlag("prejoinpage.enabled", false)
                    .setFeatureFlag("chat.enabled", true)
                    .setFeatureFlag("raise-hand.enabled", false)
                    .setFeatureFlag("invite.enabled", false)
                    .setFeatureFlag("meeting-name.enabled", false)
                    .setFeatureFlag("meeting-password.enabled", false)
                    .setFeatureFlag("recording.enabled", false)
                    .setFeatureFlag("live-streaming.enabled", false)
                    .setFeatureFlag("closed-captions.enabled", false)
                    .setFeatureFlag("help.enabled", false)
                    .setFeatureFlag("security-options.enabled", false)
                    .setFeatureFlag("reactions.enabled", false)
                    .setAudioMuted(false)
                    .setVideoMuted(false)
                    .build()
                org.jitsi.meet.sdk.JitsiMeetActivity.launch(context, options)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate900), // Deep Slate background for video call
        contentAlignment = Alignment.Center
    ) {
        if (session.status == "ACTIVE") {
            // Jitsi Meet Activity is handling it
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.str_active_session_122), color = AppWhite, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(stringResource(R.string.str_video_workspace_is_r_123), color = Slate400, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(48.dp))
                Button(
                    onClick = onDecline,
                    colors = ButtonDefaults.buttonColors(containerColor = RedBorder),
                    modifier = Modifier.size(76.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    elevation = ButtonDefaults.buttonElevation(8.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "End Session", tint = AppWhite, modifier = Modifier.size(36.dp))
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(stringResource(R.string.str_end_session_124), color = AppWhite, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        } else {
            // Incoming Call / Ringing Screen
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                val infiniteTransition = rememberInfiniteTransition()
                val scale by infiniteTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 1.5f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1500),
                        repeatMode = RepeatMode.Restart
                    )
                )
                val alpha by infiniteTransition.animateFloat(
                    initialValue = 0.5f,
                    targetValue = 0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1500),
                        repeatMode = RepeatMode.Restart
                    )
                )

                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(140.dp * scale)
                            .clip(CircleShape)
                            .background(Blue500.copy(alpha = alpha))
                    )
                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .clip(CircleShape)
                            .background(Slate800),
                        contentAlignment = Alignment.Center
                    ) {
                        val initial = if (role == "DOCTOR") session.patientEmail.firstOrNull()?.uppercase() ?: "P" else session.doctorEmail.firstOrNull()?.uppercase() ?: "D"
                        Text(initial, fontSize = 56.sp, color = Blue300, fontWeight = FontWeight.Light)
                    }
                }
                Spacer(modifier = Modifier.height(40.dp))
                
                val callTitle = if (role == session.requestedBy) "Calling..." else "Incoming Video Call"
                Text(
                    text = callTitle,
                    fontSize = 32.sp,
                    color = AppWhite,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                val targetEmail = if (role == "DOCTOR") session.patientEmail else session.doctorEmail
                Text(
                    text = targetEmail,
                    fontSize = 18.sp,
                    color = Slate400,
                    modifier = Modifier.padding(top = 12.dp)
                )
                
                Spacer(modifier = Modifier.height(100.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (role != session.requestedBy) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier
                                        .size(76.dp * scale)
                                        .clip(CircleShape)
                                        .background(GreenBorder.copy(alpha = alpha))
                                )
                                Button(
                                    onClick = onAccept,
                                    colors = ButtonDefaults.buttonColors(containerColor = GreenBorder),
                                    modifier = Modifier.size(76.dp),
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(0.dp),
                                    elevation = ButtonDefaults.buttonElevation(8.dp)
                                ) {
                                    Icon(Icons.Default.Videocam, "Accept Video Call", tint = AppWhite, modifier = Modifier.size(36.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(stringResource(R.string.str_accept_125), color = AppWhite, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp * scale)
                                    .clip(CircleShape)
                                    .background(RedBorder.copy(alpha = alpha * 0.5f))
                            )
                            Button(
                                onClick = onDecline,
                                colors = ButtonDefaults.buttonColors(containerColor = RedBorder),
                                modifier = Modifier.size(76.dp),
                                shape = CircleShape,
                                contentPadding = PaddingValues(0.dp),
                                elevation = ButtonDefaults.buttonElevation(8.dp)
                            ) {
                                Icon(Icons.Default.Close, "Decline Call", tint = AppWhite, modifier = Modifier.size(36.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(if (role == session.requestedBy) "Cancel" else "Decline", color = AppWhite, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

fun formatTime(hour: Int, minute: Int): String {
    val h = if (hour == 0) 12 else if (hour > 12) hour - 12 else hour
    val suffix = if (hour >= 12) "PM" else "AM"
    val m = if (minute < 10) "0$minute" else minute.toString()
    return "$h:$m $suffix"
}

@Composable
fun formatSecsToString(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return if (m > 0) {
        "$m mins $s secs"
    } else {
        "$s secs"
    }
}

@Composable
fun PatientProfileView(patient: User, viewModel: AppViewModel, canEdit: Boolean) {
    var showEditDialog by remember { mutableStateOf(false) }

    val bmi = if (patient.heightCm > 0f) {
        val heightM = patient.heightCm / 100f
        patient.weightKg / (heightM * heightM)
    } else 0f

    val (bmiCategory, dietAdvice) = when {
        bmi == 0f -> "Not Set" to "Please update height and weight to receive dietary advice."
        bmi < 18.5f -> "Underweight" to "Calories: 2250 kcal\nProtein: 90 gm\nCarbohydrates: 331 gm\nFat: 62.5 gm"
        bmi <= 24.5f -> "Normal BMI" to "Calories: 2000 kcal\nProtein: 78 gm\nCarbohydrates: 250-275 gm\nFat: 55-65 gm"
        bmi <= 29.9f -> "Overweight" to "Calories: 1800 kcal\nProtein: 75 gm\nCarbohydrates: 247 gm\nFat: 56 gm"
        else -> "Obese" to "Calories: 1600 kcal\nProtein: 70 gm\nCarbohydrates: 220 gm\nFat: 50 gm"
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AppWhite),
        border = BorderStroke(1.dp, Slate100)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.str_patient_profile_deta_219),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Slate900
                )
                if (canEdit) {
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit Profile", tint = Blue600)
                    }
                }
            }

            // Basic Information
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.str_basic_information_126), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Blue600)
                ProfileItemRow(Icons.Default.Person, "Name", patient.name)
                ProfileItemRow(Icons.Default.Cake, "Age", "${patient.age} years")
                ProfileItemRow(Icons.Default.Wc, "Gender", patient.gender)
                ProfileItemRow(Icons.Default.LocationOn, "City", patient.city ?: "Not Set")
                ProfileItemRow(Icons.Default.Email, "Contact Information", patient.email)
            }
            HorizontalDivider(color = Slate100)

            // Body Metrics Information
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.str_body_metrics_127), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Blue600)
                ProfileItemRow(Icons.Default.Height, "Height", if (patient.heightCm > 0f) "${patient.heightCm} cm" else "Not Set")
                ProfileItemRow(Icons.Default.MonitorWeight, "Weight", if (patient.weightKg > 0f) "${patient.weightKg} kg" else "Not Set")
                ProfileItemRow(Icons.Default.Calculate, "BMI", if (bmi > 0f) String.format(java.util.Locale.US, "%.1f (%s)", bmi, bmiCategory) else "Not Set")
            }
            HorizontalDivider(color = Slate100)

            // Dietary Advice based on BMI
            if (bmi > 0f) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.str_dietary_advice__pre_128), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = GreenText)
                    Text(text = dietAdvice, style = MaterialTheme.typography.bodySmall, color = Slate600)
                }
                HorizontalDivider(color = Slate100)
            }

            // Activity Information
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.str_activity_information_129), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Blue600)
                
                if (!patient.trackingEnabled) {
                    ProfileItemRow(Icons.Default.DirectionsWalk, "Total Steps", "0 steps")
                    ProfileItemRow(Icons.Default.Map, "Total Distance", "0 meters")
                    ProfileItemRow(Icons.Default.LocalFireDepartment, "Total Calories Burned", "0 kcal")
                    
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = Slate50),
                        border = BorderStroke(1.dp, Slate100)
                    ) {
                        Text(
                            text = stringResource(R.string.str_no_activity_recorded_yet_nenable_activity_tracking_to_begin),
                            fontSize = 13.sp,
                            color = Slate600,
                            modifier = Modifier.padding(12.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    ProfileItemRow(Icons.Default.DirectionsWalk, "Total Steps", "${patient.dailySteps} steps")
                    ProfileItemRow(Icons.Default.Schedule, "Total Active Time", formatSecsToString(patient.walkingTimeSeconds + patient.joggingTimeSeconds))
                    ProfileItemRow(Icons.Default.Timer, "Walking Time", formatSecsToString(patient.walkingTimeSeconds))
                    ProfileItemRow(Icons.Default.EventSeat, "Sitting Time", formatSecsToString(patient.sittingTimeSeconds))
                    ProfileItemRow(Icons.Default.Accessibility, "Standing Time", formatSecsToString(patient.standingTimeSeconds))
                    ProfileItemRow(Icons.Default.DirectionsRun, "Jogging Time", formatSecsToString(patient.joggingTimeSeconds))
                    ProfileItemRow(Icons.Default.Map, "Total Distance", "${String.format(java.util.Locale.US, "%.0f", patient.distanceKm * 1000.0)} meters")
                    ProfileItemRow(Icons.Default.LocalFireDepartment, "Total Calories Burned", "${patient.activityCalories} kcal")
                    
                    ActivityPieChart(
                        walkingSeconds = patient.walkingTimeSeconds,
                        sittingSeconds = patient.sittingTimeSeconds,
                        standingSeconds = patient.standingTimeSeconds,
                        joggingSeconds = patient.joggingTimeSeconds
                    )
                }
            }
            HorizontalDivider(color = Slate100)
            
            // Nutrition Information
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.str_nutrition_informatio_130), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = GreenText)
                ProfileItemRow(Icons.Default.Restaurant, "Total Meals Logged", "${patient.mealsLoggedCount} meals")
                ProfileItemRow(Icons.Default.Fastfood, "Total Calories Consumed", "${patient.caloriesConsumed} kcal")
                ProfileItemRow(Icons.Default.LocalDrink, "Total Water Intake", "${patient.waterIntakeMl} ml")
            }
            HorizontalDivider(color = Slate100)

            // Medical Information
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.str_medical_information_131), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RedText)
                ProfileItemRow(Icons.Default.Event, "Appointments", "${patient.appointmentsCount}")
                ProfileItemRow(Icons.Default.Medication, "Prescriptions", "${patient.prescriptionsCount}")
                ProfileItemRow(Icons.Default.History, "Consultation History", patient.consultationHistoryStr.ifEmpty { "None" })
            }
        }
    }

    if (showEditDialog) {
        var inputHeight by remember { mutableStateOf(if (patient.heightCm > 0f) patient.heightCm.toString() else "") }
        var inputWeight by remember { mutableStateOf(if (patient.weightKg > 0f) patient.weightKg.toString() else "") }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(stringResource(R.string.str_edit_body_metrics_132), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = inputHeight,
                        onValueChange = { inputHeight = it },
                        label = { Text(stringResource(R.string.str_height__cm_133)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = inputWeight,
                        onValueChange = { inputWeight = it },
                        label = { Text(stringResource(R.string.str_weight__kg_134)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val h = inputHeight.toFloatOrNull() ?: patient.heightCm
                        val w = inputWeight.toFloatOrNull() ?: patient.weightKg
                        val updatedUser = patient.copy(heightCm = h, weightKg = w)
                        viewModel.updateUser(updatedUser)
                        showEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Blue600)
                ) {
                    Text(stringResource(R.string.str_save_135))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(stringResource(R.string.str_cancel_136), color = Slate500)
                }
            }
        )
    }
}

@Composable
fun ProfileItemRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = label, tint = Slate500, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = label, fontSize = 12.sp, color = Slate600)
        }
        Text(text = value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate900)
    }
}

@Composable
fun PatientActivityTracker(user: User, viewModel: AppViewModel) {
    val context = LocalContext.current
    
    val isActive by com.example.service.ActivityTrackingService.isActive.collectAsState()
    val isPaused by com.example.service.ActivityTrackingService.isPaused.collectAsState()
    
    val currentActivity by com.example.service.ActivityTrackingService.currentActivity.collectAsState()
    val sessionSteps by com.example.service.ActivityTrackingService.sessionSteps.collectAsState()
    val sittingSeconds by com.example.service.ActivityTrackingService.sittingSeconds.collectAsState()
    val standingSeconds by com.example.service.ActivityTrackingService.standingSeconds.collectAsState()
    val walkingSeconds by com.example.service.ActivityTrackingService.walkingSeconds.collectAsState()
    val joggingSeconds by com.example.service.ActivityTrackingService.joggingSeconds.collectAsState()
    val runningCalories by com.example.service.ActivityTrackingService.runningCalories.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val intent = android.content.Intent(context, com.example.service.ActivityTrackingService::class.java).apply {
                action = com.example.service.ActivityTrackingService.ACTION_START
                putExtra("PATIENT_EMAIL", user.email)
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AppWhite),
        border = BorderStroke(1.dp, Slate100)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                 Icon(imageVector = Icons.Default.DirectionsRun, contentDescription = null, tint = AccentTeal, modifier = Modifier.size(24.dp))
                 Spacer(modifier = Modifier.width(8.dp))
                 Text(
                    text = stringResource(R.string.str_live_activity_tracki_220),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Slate900
                )
            }
            
            if (isActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(stringResource(R.string.str_status_currentactivity), color = AccentTeal, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.str_steps_sessionsteps), fontSize = 14.sp)
                        Text(stringResource(R.string.str_walking_formatsecstostring_walkingseconds_jogging_formatsecstostring_joggingseconds), fontSize = 12.sp, color = Slate600)
                        Text(stringResource(R.string.str_sitting_formatsecstostring_sittingseconds_standing_formatsecstostring_standingseconds), fontSize = 12.sp, color = Slate600)
                    }
                    if (isPaused) {
                        Button(onClick = { 
                            val intent = android.content.Intent(context, com.example.service.ActivityTrackingService::class.java).apply {
                                action = com.example.service.ActivityTrackingService.ACTION_RESUME
                            }
                            context.startService(intent)
                        }, colors = ButtonDefaults.buttonColors(containerColor = GreenText)) { Text(stringResource(R.string.str_resume_137)) }
                    } else {
                        Button(onClick = { 
                            val intent = android.content.Intent(context, com.example.service.ActivityTrackingService::class.java).apply {
                                action = com.example.service.ActivityTrackingService.ACTION_PAUSE
                            }
                            context.startService(intent)
                        }, colors = ButtonDefaults.buttonColors(containerColor = YellowBorder)) { Text(stringResource(R.string.str_pause_138)) }
                    }
                }
                Button(
                    onClick = {
                        // Service auto-saves cumulative stats to the User object in database in real-time.
                        // Here on Stop, we save a distinct snapshot item representing the current exercise session to the History.
                        val session = com.example.data.model.ActivitySession(
                            patientEmail = user.email,
                            steps = sessionSteps,
                            walkingTimeSeconds = walkingSeconds,
                            sittingTimeSeconds = sittingSeconds,
                            standingTimeSeconds = standingSeconds,
                            joggingTimeSeconds = joggingSeconds,
                            distanceKm = sessionSteps * 0.0008,
                            caloriesBurned = runningCalories
                        )
                        viewModel.saveActivitySession(session)
                        
                        val intent = android.content.Intent(context, com.example.service.ActivityTrackingService::class.java).apply {
                            action = com.example.service.ActivityTrackingService.ACTION_STOP
                        }
                        context.startService(intent)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = RedText)
                ) {
                    Text(stringResource(R.string.str_stop___save_workout_139))
                }
            } else {
                Button(
                    onClick = {
                        val startTrackingAction = {
                            val intent = android.content.Intent(context, com.example.service.ActivityTrackingService::class.java).apply {
                                action = com.example.service.ActivityTrackingService.ACTION_START
                                putExtra("PATIENT_EMAIL", user.email)
                            }
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                context.startForegroundService(intent)
                            } else {
                                context.startService(intent)
                            }
                        }
                        
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                startTrackingAction()
                            } else {
                                permissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                            }
                        } else {
                            startTrackingAction()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentTeal)
                ) {
                    Text(stringResource(R.string.str_start_tracking_sessi_140))
                }
            }
        }
    }
}

@Composable
fun ResetDailyProgressCard(user: User, viewModel: AppViewModel) {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AppWhite),
        border = BorderStroke(1.dp, Slate100)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.str_daily_activity_opera_221),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Slate900
            )
            Text(
                text = stringResource(R.string.str_when_your_day_is_com_222),
                style = MaterialTheme.typography.bodySmall,
                color = Slate600
            )
            Button(
                onClick = {
                    if (user.dailySteps > 0 || user.walkingTimeSeconds > 0 || user.sittingTimeSeconds > 0 || user.standingTimeSeconds > 0 || user.joggingTimeSeconds > 0) {
                        val session = com.example.data.model.ActivitySession(
                            patientEmail = user.email,
                            steps = user.dailySteps,
                            walkingTimeSeconds = user.walkingTimeSeconds,
                            sittingTimeSeconds = user.sittingTimeSeconds,
                            standingTimeSeconds = user.standingTimeSeconds,
                            joggingTimeSeconds = user.joggingTimeSeconds,
                            distanceKm = user.distanceKm,
                            caloriesBurned = user.activityCalories,
                            timestamp = System.currentTimeMillis()
                        )
                        viewModel.saveActivitySession(session)
                    }
                    
                    val resetUser = user.copy(
                        dailySteps = 0,
                        walkingTimeSeconds = 0,
                        sittingTimeSeconds = 0,
                        standingTimeSeconds = 0,
                        joggingTimeSeconds = 0,
                        distanceKm = 0.0,
                        activityCalories = 0,
                        mealsLoggedCount = 0,
                        caloriesConsumed = 0,
                        waterIntakeMl = 0
                    )
                    viewModel.updateUser(resetUser)
                    android.widget.Toast.makeText(context, context.getString(R.string.str_daily_stats_successf_227), android.widget.Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Blue600)
            ) {
                Text(stringResource(R.string.str_complete___reset_day_141), color = AppWhite, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PatientActivityHistoryView(sessions: List<com.example.data.model.ActivitySession>) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AppWhite),
        border = BorderStroke(1.dp, Slate100)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.str_activity_sessions_hi_223),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Slate900
            )
            if (sessions.isEmpty()) {
                Text(
                    text = stringResource(R.string.str_no_activity_data_ava_224),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Slate500,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Text(stringResource(R.string.str_weekly_steps_overvie_142), style = MaterialTheme.typography.titleSmall, color = Blue600, fontWeight = FontWeight.Bold)
                
                // Simple Compose Canvas Bar Chart
                val maxSteps = sessions.maxOfOrNull { it.steps }?.coerceAtLeast(1000) ?: 1000
                Row(
                    modifier = Modifier.fillMaxWidth().height(150.dp).padding(vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    val recentSessions = sessions.takeLast(7)
                    recentSessions.forEach { session ->
                        val barHeightFactor = session.steps.toFloat() / maxSteps.toFloat()
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Text(
                                text = stringResource(R.string.str_session_steps),
                                fontSize = 10.sp,
                                color = Slate500,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .fillMaxHeight(barHeightFactor)
                                    .background(Blue600, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            )
                            Text(
                                text = session.formattedDate.takeLast(2), // Just the day
                                fontSize = 10.sp,
                                color = Slate900,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
                
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Slate100)
                
                sessions.reversed().forEach { session ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(text = stringResource(R.string.str_session_formatteddate_session_formattedtime), style = MaterialTheme.typography.bodySmall, color = Slate600)
                            Text(text = stringResource(R.string.str_session_caloriesburned_kcal), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Slate900)
                        }
                        Text(text = stringResource(R.string.str_session_steps_steps_string_format_java_util_locale_us)%.0f", session.distanceKm * 1000)} meters", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = stringResource(R.string.str_walk_formatsecstostring_session_walkingtimeseconds_run_formatsecstostring_session_joggingtimeseconds_sit_formatsecstostring_session_sittingtimeseconds_stand_formatsecstostring_session_standingtimeseconds),
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Slate100)
                    }
                }
            }
        }
    }
}

@Composable
fun ActivityPieChart(walkingSeconds: Int, sittingSeconds: Int, standingSeconds: Int, joggingSeconds: Int) {
    val total = walkingSeconds + sittingSeconds + standingSeconds + joggingSeconds
    if (total <= 0) return

    val walkAngle = (walkingSeconds.toFloat() / total) * 360f
    val sitAngle = (sittingSeconds.toFloat() / total) * 360f
    val standAngle = (standingSeconds.toFloat() / total) * 360f
    val jogAngle = (joggingSeconds.toFloat() / total) * 360f

    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val accentTeal = com.example.ui.theme.AccentTeal
        val blue600 = com.example.ui.theme.Blue600
        val yellowBorder = com.example.ui.theme.YellowBorder
        val redBorder = com.example.ui.theme.RedBorder
        androidx.compose.foundation.Canvas(modifier = Modifier.size(120.dp)) {
            var startAngle = 0f
            
            drawArc(color = accentTeal, startAngle = startAngle, sweepAngle = walkAngle, useCenter = true)
            startAngle += walkAngle
            
            drawArc(color = blue600, startAngle = startAngle, sweepAngle = sitAngle, useCenter = true)
            startAngle += sitAngle
            
            drawArc(color = yellowBorder, startAngle = startAngle, sweepAngle = standAngle, useCenter = true)
            startAngle += standAngle
            
            drawArc(color = redBorder, startAngle = startAngle, sweepAngle = jogAngle, useCenter = true)
        }
        
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LegendItem(color = com.example.ui.theme.AccentTeal, text = "Walking")
            LegendItem(color = com.example.ui.theme.Blue600, text = "Sitting")
            LegendItem(color = com.example.ui.theme.YellowBorder, text = "Standing")
            LegendItem(color = com.example.ui.theme.RedBorder, text = "Jogging")
        }
    }
}

@Composable
fun LegendItem(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(12.dp).background(color, CircleShape))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text, fontSize = 12.sp, color = com.example.ui.theme.Slate600, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun PatientNutritionReview(logs: List<com.example.data.model.FoodLog>, patientEmail: String) {
    val reviewedLogs = logs.filter { it.patientEmail == patientEmail }
    if (reviewedLogs.isEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Slate100),
            colors = CardDefaults.cardColors(containerColor = AppWhite)
        ) {
            Text(
                text = stringResource(R.string.str_no_recorded_intake_l_225),
                fontSize = 12.sp,
                color = Slate500,
                modifier = Modifier.padding(16.dp),
                textAlign = TextAlign.Center
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            reviewedLogs.forEach { log ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = AppWhite),
                    border = BorderStroke(1.dp, Slate100)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        val stripeColor = when(log.mealType) {
                            "Breakfast" -> GreenBorder
                            "Lunch" -> YellowBorder
                            "Dinner" -> RedBorder
                            else -> Blue500
                        }
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .fillMaxHeight()
                                .background(stripeColor)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val itemBg = when(log.mealType) {
                                    "Breakfast" -> GreenBg
                                    "Lunch" -> YellowBg
                                    "Dinner" -> RedBg
                                    else -> Blue50
                                }
                                val iconTint = when(log.mealType) {
                                    "Breakfast" -> GreenText
                                    "Lunch" -> YellowText
                                    "Dinner" -> RedText
                                    else -> Blue600
                                }
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(itemBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Restaurant,
                                        contentDescription = null,
                                        tint = iconTint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = log.foodName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Slate900
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = log.mealType.uppercase(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = iconTint,
                                            letterSpacing = 0.3.sp
                                        )
                                        Text(text = stringResource(R.string.str__226), fontSize = 9.sp, color = Slate400)
                                        Text(
                                            text = stringResource(R.string.str_log_quantity_toint_g_logged),
                                            fontSize = 10.sp,
                                            color = Slate500
                                        )
                                    }
                                }
                            }
                            Text(
                                text = log.formattedTime,
                                fontSize = 10.sp,
                                color = Slate400,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
                    Text(stringResource(R.string.str_overview), modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
                }
                Tab(selected = selectedTab == "DOCTORS", onClick = { selectedTab = "DOCTORS" }) {
                    Text(stringResource(R.string.str_doctor_management), modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
                }
                Tab(selected = selectedTab == "PATIENTS", onClick = { selectedTab = "PATIENTS" }) {
                    Text(stringResource(R.string.str_patient_directory), modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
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
            Text(stringResource(R.string.str_hospital_analytics), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Slate900)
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
                placeholder = { Text(stringResource(R.string.str_search_doctors_by_name_or_specialty)) },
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
                Text(stringResource(R.string.str_pending_approvals_pendingdoctors_size), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = YellowBorder, modifier = Modifier.padding(top = 8.dp))
            }
            items(pendingDoctors) { doc ->
                DoctorManagementCard(doc, patients, calls, onDoctorClick, isPending = true, viewModel = viewModel)
            }
        }
        
        item {
            Text(stringResource(R.string.str_active_doctors_activedoctors_size), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Slate900, modifier = Modifier.padding(top = 8.dp))
        }
        items(activeDoctors) { doc ->
            DoctorManagementCard(doc, patients, calls, onDoctorClick, isPending = false, viewModel = viewModel)
        }
        
        if (filteredDoctors.isEmpty()) {
            item {
                Text(stringResource(R.string.str_no_doctors_found), color = Slate500, modifier = Modifier.padding(16.dp))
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
                        Text(stringResource(R.string.str_docpatients), fontWeight = FontWeight.Bold, color = Slate900)
                        Text(stringResource(R.string.str_assigned), fontSize = 11.sp, color = Slate500)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.str_pendingdocpatients), fontWeight = FontWeight.Bold, color = YellowBorder)
                        Text(stringResource(R.string.str_pending), fontSize = 11.sp, color = Slate500)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.str_doccallstoday), fontWeight = FontWeight.Bold, color = Purple500)
                        Text(stringResource(R.string.str_calls_today), fontSize = 11.sp, color = Slate500)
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
                placeholder = { Text(stringResource(R.string.str_search_patients_by_name_or_id)) },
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
                        Text(stringResource(R.string.str_id_pat_patientid)N/A"}", fontSize = 13.sp, color = Slate500)
                        if (!pat.approved) {
                            Text(stringResource(R.string.str_pending_approval), fontSize = 11.sp, color = YellowBorder, fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(stringResource(R.string.str_assigned_to), fontSize = 11.sp, color = Slate500)
                        Text(doc?.name ?: "Unassigned", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Blue600)
                    }
                }
            }
        }
        
        if (filteredPatients.isEmpty()) {
            item {
                Text(stringResource(R.string.str_no_patients_found), color = Slate500, modifier = Modifier.padding(16.dp))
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
                    title = { Text(stringResource(R.string.str_doctor_details), fontWeight = FontWeight.Bold) },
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
                                Text(stringResource(R.string.str_contact_information), fontWeight = FontWeight.Bold, color = Slate900)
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
                                Text(stringResource(R.string.str_work_statistics), fontWeight = FontWeight.Bold, color = Slate900)
                                Divider(color = Slate100)
                                DetailRow("Total Assigned Patients", "${assignedPatients.size}")
                                DetailRow("Pending Patients", "${assignedPatients.count { !it.approved }}")
                                DetailRow("Total Consultations", "${doctor.appointmentsCount}")
                                DetailRow("Video Calls Today", "${allCalls.count { it.doctorEmail == doctor.email && it.status == "COMPLETED" && (System.currentTimeMillis() - it.timestamp < 86400000) }}")
                            }
                        }
                    }
                    
                    item {
                        Text(stringResource(R.string.str_assigned_patients), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Slate900, modifier = Modifier.padding(top = 8.dp))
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
                                    Text(stringResource(R.string.str_id_pat_patientid)N/A"}", fontSize = 12.sp, color = Slate500)
                                }
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "View", tint = Slate300)
                            }
                        }
                    }
                    
                    if (assignedPatients.isEmpty()) {
                        item {
                            Text(stringResource(R.string.str_no_patients_assigned_to_this_doctor), color = Slate500, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }
    }
}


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
                    title = { Text(stringResource(R.string.str_patient_overview), fontWeight = FontWeight.Bold) },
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
                                Text(stringResource(R.string.str_id_patient_patientid)N/A"}", fontSize = 16.sp, color = Slate500)
                            }
                        }
                    }
                    
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(R.string.str_health_profile), fontWeight = FontWeight.Bold, color = Slate900)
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
                                Text(stringResource(R.string.str_recent_nutrition), fontWeight = FontWeight.Bold, color = Slate900)
                                Divider(color = Slate100)
                                if (patientLogs.isEmpty()) {
                                    Text(stringResource(R.string.str_no_food_logs_available), color = Slate500, fontSize = 14.sp)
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
                                Text(stringResource(R.string.str_recent_activity), fontWeight = FontWeight.Bold, color = Slate900)
                                Divider(color = Slate100)
                                if (patientActivity.isEmpty()) {
                                    Text(stringResource(R.string.str_no_activity_sessions_available), color = Slate500, fontSize = 14.sp)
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
