package com.example
import androidx.compose.ui.platform.LocalContext
import com.example.util.FirestoreArchiveManager
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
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
import com.example.util.ThemeManager
import com.example.util.LocalThemeManager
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
            val themeManager = androidx.compose.runtime.remember { ThemeManager(this) }
            val currentLanguage by localizationManager.currentLanguage.collectAsStateWithLifecycle()
            val isDarkMode by themeManager.isDarkMode.collectAsStateWithLifecycle()
            
            LocaleProvider(currentLanguage) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalLocalizationManager provides localizationManager,
                    LocalThemeManager provides themeManager
                ) {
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
    val registryOwner = (context as? androidx.activity.result.ActivityResultRegistryOwner)
        ?: (androidx.activity.compose.LocalActivityResultRegistryOwner.current)
    val locale = java.util.Locale(language)
    java.util.Locale.setDefault(locale)
    
    val configuration = android.content.res.Configuration(context.resources.configuration)
    configuration.setLocale(locale)
    configuration.setLayoutDirection(locale)
    
    val localizedContext = context.createConfigurationContext(configuration)
    
    val providedValues = mutableListOf<androidx.compose.runtime.ProvidedValue<*>>(
        androidx.compose.ui.platform.LocalContext provides localizedContext,
        androidx.compose.ui.platform.LocalConfiguration provides configuration
    )
    if (registryOwner != null) {
        providedValues.add(androidx.activity.compose.LocalActivityResultRegistryOwner provides registryOwner)
    }
    
    androidx.compose.runtime.CompositionLocalProvider(
        *providedValues.toTypedArray(),
        content = content
    )
}

fun String.tr(): String {
    return AppTranslations.translate(this)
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
    var showGlobalSettings by remember { mutableStateOf(false) }
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val globalMessage by appViewModel.globalMessage.collectAsStateWithLifecycle()
    
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val locManager = LocalLocalizationManager.current
    val isLanguageSet by locManager.isLanguageSet.collectAsStateWithLifecycle()

    LaunchedEffect(isLanguageSet) {
        if (!isLanguageSet && appViewModel.currentUser.value == null) {
            appViewModel.setScreen("LANGUAGE_SELECTION")
        }
    }

    var showNotificationPrompt by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        android.util.Log.d("MainActivity", "Notification permission callback result: $isGranted")
        if (isGranted) {
            com.example.service.NutriNotificationSyncService.start(context)
            showNotificationPrompt = false
        } else {
            showNotificationPrompt = true
        }
    }

    // Ask to allow notifications right at the starting of app only
    LaunchedEffect(Unit) {
        val notifManager = androidx.core.app.NotificationManagerCompat.from(context)
        val notificationsEnabled = notifManager.areNotificationsEnabled()

        if (!notificationsEnabled) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else {
                showNotificationPrompt = true
            }
        } else {
            com.example.service.NutriNotificationSyncService.start(context)
        }

        // Secondary hardware permissions requested safely after delay
        delay(1200)
        try {
            val activity = context as? android.app.Activity
            activity?.requestPermissions(
                arrayOf(
                    "android.permission.CAMERA",
                    "android.permission.RECORD_AUDIO",
                    "android.permission.ACTIVITY_RECOGNITION"
                ),
                101
            )
        } catch (e: Throwable) {
            android.util.Log.e("MainActivity", "Hardware permissions request failed: ${e.message}", e)
        }
    }

    LaunchedEffect(currentUser) {
        if (currentUser != null) {
            try {
                com.google.firebase.messaging.FirebaseMessaging.getInstance().token
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            val token = task.result
                            if (!token.isNullOrEmpty()) {
                                com.example.service.NutriFirebaseMessagingService.saveTokenToFirestore(token)
                            }
                        }
                    }
            } catch (e: Throwable) {
                android.util.Log.w("MainActivity", "FCM token registration skipped or failed: ${e.message}")
            }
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

    androidx.activity.compose.BackHandler(enabled = currentScreen != "LOGIN" && currentScreen != "LANGUAGE_SELECTION") {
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
        containerColor = AppWhite,
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHostState) },
        topBar = {
            if (currentScreen != "LANGUAGE_SELECTION") {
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
                                            text = "Welcome, ${currentUser?.name?.split(" ")?.firstOrNull() ?: ""}",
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
                                        contentDescription = "App Icon".tr(),
                                        tint = Blue600,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        stringResource(R.string.str_nutrimonitor_1).tr(),
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Slate900
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = AppWhite
                    ),
                    actions = {
                        if (currentUser != null) {
                            
                            IconButton(
                                onClick = { showGlobalSettings = true },
                                modifier = Modifier.testTag("settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings".tr(),
                                    tint = Slate600
                                )
                            }
IconButton(
                                onClick = { appViewModel.logout() },
                                modifier = Modifier.testTag("logout_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Logout".tr(),
                                    tint = RedBorder
                                )
                            }
                        }
                    }
                )
            }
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
                    "LANGUAGE_SELECTION" -> LanguageSelectionScreen(appViewModel)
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


            if (showGlobalSettings) {
                val locManager = LocalLocalizationManager.current
                val themeManager = LocalThemeManager.current
                val currentLang by locManager.currentLanguage.collectAsStateWithLifecycle()
                val isDarkMode by themeManager.isDarkMode.collectAsStateWithLifecycle()
                var showLangDialog by remember { mutableStateOf(false) }
                val activeLangOpt = AppTranslations.SUPPORTED_LANGUAGES.find { it.code == currentLang } ?: AppTranslations.SUPPORTED_LANGUAGES.first()
                
                AlertDialog(
                    onDismissRequest = { showGlobalSettings = false },
                    title = { Text("Settings".tr(), fontWeight = FontWeight.Bold, color = Slate900) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            // Language Setting Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showLangDialog = true }
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Language, contentDescription = null, tint = Slate600)
                                    Spacer(Modifier.width(12.dp))
                                    Text("Language".tr(), color = Slate900, fontWeight = FontWeight.Medium)
                                }
                                Text("${activeLangOpt.flag} ${activeLangOpt.title}", color = Blue600, fontWeight = FontWeight.Bold)
                            }

                            HorizontalDivider(color = Slate200, thickness = 1.dp)

                            // Theme Mode Switch Row (Light Mode Default, Dark Mode on user toggle)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { themeManager.toggleDarkMode() }
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                                        contentDescription = null,
                                        tint = if (isDarkMode) Blue600 else Slate600
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("Theme".tr(), color = Slate900, fontWeight = FontWeight.Medium)
                                        Text(
                                            if (isDarkMode) "Dark Mode".tr() else "Light Mode".tr(),
                                            color = Slate500,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                                Switch(
                                    checked = isDarkMode,
                                    onCheckedChange = { themeManager.setDarkMode(it) },
                                    modifier = Modifier.testTag("dark_mode_switch")
                                )
                            }

                            HorizontalDivider(color = Slate200, thickness = 1.dp)

                            // Privacy Policy & Data Safety Row
                            var showPrivacyDialog by remember { mutableStateOf(false) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showPrivacyDialog = true }
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Security, contentDescription = null, tint = Slate600)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("Privacy Policy & Data Safety".tr(), color = Slate900, fontWeight = FontWeight.Medium)
                                        Text("Health & Sensor Data Disclosure".tr(), color = Slate500, fontSize = 12.sp)
                                    }
                                }
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Slate400, modifier = Modifier.size(18.dp))
                            }

                            if (showPrivacyDialog) {
                                AlertDialog(
                                    onDismissRequest = { showPrivacyDialog = false },
                                    title = { Text("Privacy Policy & Data Safety".tr(), fontWeight = FontWeight.Bold, color = Slate900) },
                                    text = {
                                        Column(
                                            modifier = Modifier
                                                .verticalScroll(rememberScrollState())
                                                .padding(vertical = 4.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                "NutriMonitor respects user privacy and complies with Google Play Health Data & Privacy policies:\n\n" +
                                                "• Health & Dietary Logs: Food logs and activity metrics are stored locally on your device and synchronized securely with authorized healthcare providers.\n" +
                                                "• Motion Sensors: Accelerometer and step data are used strictly to calculate daily activity compliance and energy expenditure.\n" +
                                                "• Teleconsultation: Camera and microphone permissions are only accessed during active video consultation sessions.\n" +
                                                "• Data Control: You can request data deletion or account removal at any time through clinical administrator settings.",
                                                fontSize = 13.sp,
                                                color = Slate700,
                                                lineHeight = 18.sp
                                            )
                                        }
                                    },
                                    confirmButton = {
                                        TextButton(onClick = { showPrivacyDialog = false }) {
                                            Text("Close".tr(), color = Blue600)
                                        }
                                    }
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showGlobalSettings = false }) {
                            Text("Close".tr(), color = Blue600)
                        }
                    }
                )
                
                if (showLangDialog) {
                    AlertDialog(
                        onDismissRequest = { showLangDialog = false },
                        title = { Text("Select Language".tr(), fontWeight = FontWeight.Bold) },
                        text = {
                            LazyColumn(modifier = Modifier.heightIn(max = 350.dp)) {
                                items(AppTranslations.SUPPORTED_LANGUAGES.size) { index ->
                                    val langOpt = AppTranslations.SUPPORTED_LANGUAGES[index]
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { 
                                                locManager.setLanguage(langOpt.code)
                                                showLangDialog = false 
                                            }
                                            .padding(vertical = 12.dp, horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(langOpt.flag, fontSize = 18.sp)
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = "${langOpt.title} (${langOpt.nativeName})",
                                            fontWeight = if (langOpt.code == currentLang) FontWeight.Bold else FontWeight.Normal,
                                            color = if (langOpt.code == currentLang) Blue600 else Slate800,
                                            fontSize = 14.sp
                                        )
                                    }
                                    if (index < AppTranslations.SUPPORTED_LANGUAGES.size - 1) {
                                        HorizontalDivider(color = Slate200)
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showLangDialog = false }) {
                                Text("Cancel".tr(), color = Slate500)
                            }
                        }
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

            if (showNotificationPrompt) {
                AlertDialog(
                    onDismissRequest = { showNotificationPrompt = false },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Notifications",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    },
                    title = {
                        Text(
                            text = "Allow Notifications".tr(),
                            fontWeight = FontWeight.Bold,
                            color = Slate900
                        )
                    },
                    text = {
                        Text(
                            text = "Allow NutriMonitor to send notifications so you receive instant messages, doctor consultation calls, and clinical alerts even when the app is closed.".tr(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Slate700
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showNotificationPrompt = false
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    try {
                                        val intent = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = android.net.Uri.fromParts("package", context.packageName, null)
                                        }
                                        context.startActivity(intent)
                                    }
                                }
                            }
                        ) {
                            Text("Allow Notifications".tr())
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showNotificationPrompt = false }) {
                            Text("Maybe Later".tr(), color = Slate500)
                        }
                    }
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
                    text = stringResource(R.string.str_admin_authentication_143).tr(),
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
                    text = stringResource(R.string.str_please_enter_your_ad_144).tr(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Slate600
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { 
                        email = it
                        onClearError()
                    },
                    label = { Text(stringResource(R.string.str_admin_email_address_2).tr()) },
                    placeholder = { Text(stringResource(R.string.str_admin_gmail_com_3).tr()) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_auth_email"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RedBorder,
                        unfocusedBorderColor = Slate200
                    )
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { 
                        password = it
                        onClearError()
                    },
                    label = { Text(stringResource(R.string.str_admin_password_4).tr()) },
                    placeholder = { Text(stringResource(R.string.str__5).tr()) },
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
                                contentDescription = "Verification Error".tr(),
                                tint = RedBorder,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = errorMessage.tr(),
                                color = RedText,
                                fontSize = 12.sp,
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
                Text(stringResource(R.string.str_confirm___log_in_6).tr(), color = AppWhite)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onClearError()
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.str_cancel_7).tr(), color = Slate500)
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
            contentDescription = "Clinician".tr(),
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
            Text(stringResource(R.string.str_english).tr(), color = if (currentLang == "en") Slate900 else Slate400, fontWeight = FontWeight.Medium)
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
            Text(stringResource(R.string.str).tr(), color = if (currentLang == "hi") Slate900 else Slate400, fontWeight = FontWeight.Medium)

        }
    }
}

// 0. LANGUAGE SELECTION SCREEN
@Composable
fun LanguageSelectionScreen(viewModel: AppViewModel) {
    val locManager = LocalLocalizationManager.current
    val currentLang by locManager.currentLanguage.collectAsStateWithLifecycle()
    
    var selectedLang by remember { mutableStateOf(currentLang) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppWhite)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Healthcare / NutriMonitor Logo Badge
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            colors = listOf(Blue500, Blue700)
                        )
                    )
                    .padding(2.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(AppWhite)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        androidx.compose.ui.graphics.Brush.radialGradient(
                            colors = listOf(Blue50, Blue100)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MedicalServices,
                    contentDescription = "NutriMonitor Logo".tr(),
                    tint = Blue700,
                    modifier = Modifier.size(36.dp)
                )
            }

            // Header Titles
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "NutriMonitor",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Slate900
                )
                Text(
                    text = AppTranslations.translate("Select Your Language", selectedLang),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Blue700,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = AppTranslations.translate("Please choose your preferred language to continue", selectedLang),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Slate600,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Language Options
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppTranslations.SUPPORTED_LANGUAGES.forEach { langOpt ->
                    LanguageOptionCard(
                        flagEmoji = langOpt.flag,
                        languageTitle = langOpt.title,
                        nativeName = langOpt.nativeName,
                        isSelected = selectedLang == langOpt.code,
                        onClick = {
                            selectedLang = langOpt.code
                            locManager.setLanguage(langOpt.code)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Continue Button
            Button(
                onClick = {
                    locManager.setLanguage(selectedLang)
                    val loggedInUser = viewModel.currentUser.value
                    if (loggedInUser != null) {
                        val destination = when (loggedInUser.role) {
                            "PATIENT" -> "PATIENT_HOME"
                            "DOCTOR" -> "DOCTOR_HOME"
                            "ADMIN" -> "ADMIN_HOME"
                            "HOSPITAL" -> "HOSPITAL_HOME"
                            else -> "LOGIN"
                        }
                        viewModel.setScreen(destination)
                    } else {
                        viewModel.setScreen("LOGIN")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("continue_language_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Blue600,
                    contentColor = AppWhite
                ),
                shape = RoundedCornerShape(16.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = AppTranslations.translate("Continue", selectedLang),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun LanguageOptionCard(
    flagEmoji: String,
    languageTitle: String,
    nativeName: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lang_card_${if (languageTitle == "English") "en" else "hi"}"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) Blue600 else Slate200
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Blue50 else AppWhite
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isSelected) 2.dp else 0.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Blue100 else Slate100),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = flagEmoji,
                        fontSize = 22.sp
                    )
                }

                Column {
                    Text(
                        text = languageTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) Blue700 else Slate900
                    )
                    Text(
                        text = nativeName,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSelected) Blue600 else Slate500
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) Blue600 else Color.Transparent)
                    .border(
                        width = if (isSelected) 0.dp else 2.dp,
                        color = if (isSelected) Color.Transparent else Slate300,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected".tr(),
                        tint = AppWhite,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BottomLanguageSelector(viewModel: AppViewModel) {
    val locManager = LocalLocalizationManager.current
    val currentLangCode = locManager.currentLanguageCode
    var expanded by remember { mutableStateOf(false) }

    val currentLangOpt = AppTranslations.SUPPORTED_LANGUAGES.find { it.code == currentLangCode }
        ?: AppTranslations.SUPPORTED_LANGUAGES.first()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HorizontalDivider(color = Slate200, modifier = Modifier.padding(horizontal = 8.dp))
        Spacer(modifier = Modifier.height(2.dp))
        
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.Language,
                contentDescription = "Language".tr(),
                tint = Slate600,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = locManager.translate("Language") + ":",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = Slate600
            )
            Spacer(modifier = Modifier.width(8.dp))

            Box {
                Surface(
                    onClick = { expanded = true },
                    shape = RoundedCornerShape(20.dp),
                    color = Blue50,
                    border = BorderStroke(1.dp, Blue200)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(currentLangOpt.flag, fontSize = 14.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${currentLangOpt.title} (${currentLangOpt.nativeName})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Blue700
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select Language".tr(),
                            tint = Blue700,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.background(AppWhite)
                ) {
                    AppTranslations.SUPPORTED_LANGUAGES.forEach { langOpt ->
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(langOpt.flag, fontSize = 16.sp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "${langOpt.title} (${langOpt.nativeName})",
                                        fontWeight = if (langOpt.code == currentLangCode) FontWeight.Bold else FontWeight.Normal,
                                        color = if (langOpt.code == currentLangCode) Blue700 else Slate800,
                                        fontSize = 13.sp
                                    )
                                }
                            },
                            onClick = {
                                locManager.setLanguage(langOpt.code)
                                expanded = false
                            }
                        )
                    }
                    HorizontalDivider(color = Slate200)
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = Blue600, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = locManager.translate("Full Language Screen"),
                                    fontWeight = FontWeight.Bold,
                                    color = Blue600,
                                    fontSize = 13.sp
                                )
                            }
                        },
                        onClick = {
                            expanded = false
                            viewModel.setScreen("LANGUAGE_SELECTION")
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ProfileLanguageCard() {
    val locManager = LocalLocalizationManager.current
    val currentLangCode = locManager.currentLanguageCode
    var expanded by remember { mutableStateOf(false) }

    val currentLangOpt = AppTranslations.SUPPORTED_LANGUAGES.find { it.code == currentLangCode }
        ?: AppTranslations.SUPPORTED_LANGUAGES.first()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_language_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AppWhite),
        border = BorderStroke(1.dp, Slate200)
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
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Blue50),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Language".tr(),
                            tint = Blue600,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = locManager.translate("Language"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Slate900
                        )
                        Text(
                            text = "${currentLangOpt.flag} ${currentLangOpt.title} (${currentLangOpt.nativeName})",
                            fontSize = 12.sp,
                            color = Blue600,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Box {
                    Button(
                        onClick = { expanded = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(locManager.translate("Change"), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                    }

                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.background(AppWhite)
                    ) {
                        AppTranslations.SUPPORTED_LANGUAGES.forEach { langOpt ->
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(langOpt.flag, fontSize = 16.sp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "${langOpt.title} (${langOpt.nativeName})",
                                            fontWeight = if (langOpt.code == currentLangCode) FontWeight.Bold else FontWeight.Normal,
                                            color = if (langOpt.code == currentLangCode) Blue600 else Slate800,
                                            fontSize = 13.sp
                                        )
                                    }
                                },
                                onClick = {
                                    locManager.setLanguage(langOpt.code)
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

// 1. LOGIN SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(viewModel: AppViewModel, authError: String?, onAdminClick: () -> Unit) {
    val locManager = LocalLocalizationManager.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    
    val registrationSuccess by viewModel.registrationSuccess.collectAsStateWithLifecycle()
    val lastRegisteredRole by viewModel.lastRegisteredRole.collectAsStateWithLifecycle()
    
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    
    // Forgot Password states
    val coroutineScope = rememberCoroutineScope()
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var forgotPasswordEmail by remember { mutableStateOf("") }
    var forgotPasswordStatusMessage by remember { mutableStateOf<String?>(null) }
    var isSendingResetEmail by remember { mutableStateOf(false) }
    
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
            .background(AppWhite)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) {
                focusManager.clearFocus()
            },
        contentAlignment = Alignment.Center
    ) {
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
                    text = stringResource(R.string.str_nutrimonitor_145).tr(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Slate800,
                    letterSpacing = 2.sp
                )
                Text(
                    text = when (activeTab) {
                        "PATIENT" -> stringResource(R.string.str_patient_portal_146).tr()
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
                            Icon(imageVector = Icons.Default.CheckCircle, contentDescription = "Success".tr(), tint = GreenBorder, modifier = Modifier.size(20.dp))
                            Text(stringResource(R.string.str_registration_successful_waiting_for).tr(), color = GreenText, fontWeight = FontWeight.Medium, fontSize = 13.sp)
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
                            Icon(imageVector = Icons.Default.ErrorOutline, contentDescription = "Error".tr(), tint = RedBorder, modifier = Modifier.size(20.dp))
                            Text(authError.tr(), color = RedText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; viewModel.clearAuthError() },
                        label = { Text(locManager.translate("Email Address")) },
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
                        label = { Text(locManager.translate("Password")) },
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
                            text = locManager.translate("Forgot Password?"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Blue600,
                            modifier = Modifier.clickable { 
                                forgotPasswordEmail = email
                                forgotPasswordStatusMessage = null
                                showForgotPasswordDialog = true 
                            }
                        )
                    }

                    if (showForgotPasswordDialog) {
                        AlertDialog(
                            onDismissRequest = { 
                                if (!isSendingResetEmail) showForgotPasswordDialog = false 
                            },
                            title = {
                                Text(
                                    locManager.translate("Reset Password"),
                                    fontWeight = FontWeight.Bold,
                                    color = Slate800
                                )
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        locManager.translate("Enter your registered email address below. Firebase will send you an email with a link to reset your password."),
                                        fontSize = 13.sp,
                                        color = Slate600
                                    )
                                    OutlinedTextField(
                                        value = forgotPasswordEmail,
                                        onValueChange = { 
                                            forgotPasswordEmail = it
                                            forgotPasswordStatusMessage = null
                                        },
                                        label = { Text(locManager.translate("Email Address")) },
                                        singleLine = true,
                                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    if (forgotPasswordStatusMessage != null) {
                                        Text(
                                            text = forgotPasswordStatusMessage ?: "",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (forgotPasswordStatusMessage?.contains("sent", ignoreCase = true) == true || forgotPasswordStatusMessage?.contains("success", ignoreCase = true) == true) GreenText else RedText
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        if (forgotPasswordEmail.isBlank() || !forgotPasswordEmail.contains("@")) {
                                            forgotPasswordStatusMessage = "Please enter a valid email address."
                                            return@Button
                                        }
                                        isSendingResetEmail = true
                                        forgotPasswordStatusMessage = null
                                        coroutineScope.launch {
                                            val res = viewModel.sendPasswordResetEmail(forgotPasswordEmail)
                                            isSendingResetEmail = false
                                            if (res.isSuccess) {
                                                forgotPasswordStatusMessage = "Password reset link sent to $forgotPasswordEmail! Please check your email inbox."
                                            } else {
                                                forgotPasswordStatusMessage = res.exceptionOrNull()?.message ?: "Failed to send reset link. Please check the email address."
                                            }
                                        }
                                    },
                                    enabled = !isSendingResetEmail,
                                    colors = ButtonDefaults.buttonColors(containerColor = Blue600)
                                ) {
                                    if (isSendingResetEmail) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = AppWhite, strokeWidth = 2.dp)
                                    } else {
                                        Text(locManager.translate("Send Reset Link"))
                                    }
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = { showForgotPasswordDialog = false },
                                    enabled = !isSendingResetEmail
                                ) {
                                    Text(locManager.translate("Close"))
                                }
                            }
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
                        Text(locManager.translate("Secure Login"), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AppWhite)
                    }

                    if (activeTab != "ADMIN") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(locManager.translate("New to the platform?"), color = Slate500, fontSize = 13.sp)
                            TextButton(onClick = { 
                                viewModel.setRegisterRole(activeTab)
                                viewModel.setScreen("REGISTER") 
                                viewModel.clearAuthError()
                            }) {
                                Text(locManager.translate("Register"), color = Blue600, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }

                    BottomLanguageSelector(viewModel)
                }
            }
        }
    }
}

@Composable
fun PortalCard(id: String, icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, activeTab: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val locManager = LocalLocalizationManager.current
    val translatedText = locManager.translate(text)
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
            Icon(imageVector = icon, contentDescription = translatedText, tint = contentColor, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = translatedText, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = contentColor)
        }
    }
}

// 2. REGISTER SCRE// 2. REGISTER SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(viewModel: AppViewModel, authError: String?) {
    val locManager = LocalLocalizationManager.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    
    val coroutineScope = rememberCoroutineScope()
    val allDoctors by viewModel.allDoctors.collectAsStateWithLifecycle()
    val allHospitals by viewModel.allHospitals.collectAsStateWithLifecycle()

    val lastRoleVal = viewModel.lastRegisteredRole.value ?: "PATIENT"
    var selectedRole by remember { mutableStateOf(lastRoleVal) }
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
    
    // Verification states
    var verificationSent by remember { mutableStateOf(false) }
    var isSendingVerification by remember { mutableStateOf(false) }
    var isCheckingVerification by remember { mutableStateOf(false) }
    var isVerified by remember { mutableStateOf(false) }
    var verificationInfoMessage by remember { mutableStateOf<String?>(null) }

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
    
    val availableDoctorsForHospital = remember(allDoctors, selectedHospital, doctorSearchQuery, selectedDoctor) {
        if (selectedHospital == null) emptyList()
        else allDoctors.filter { 
            it.assignedHospitalEmail == selectedHospital?.email &&
            (selectedDoctor != null || doctorSearchQuery.isBlank() || it.name.contains(doctorSearchQuery, ignoreCase = true) || it.clinicSpecialty.contains(doctorSearchQuery, ignoreCase = true))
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
                    Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back".tr(), tint = Slate800)
                }
                Text(locManager.translate("Create Account"), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Slate900)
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
                            .clickable { 
                                selectedRole = role 
                                localError = null
                                isVerified = false
                                verificationSent = false
                                verificationInfoMessage = null
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = locManager.translate(role.lowercase().replaceFirstChar { it.titlecase() }),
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
                        Icon(Icons.Default.ErrorOutline, contentDescription = "Error".tr(), tint = RedText, modifier = Modifier.size(20.dp))
                        Text(locManager.translate(finalError), color = RedText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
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
                            label = { Text(locManager.translate("Full Name")) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = email,
                                onValueChange = { 
                                    email = it
                                    localError = null
                                    isVerified = false
                                    verificationSent = false
                                    verificationInfoMessage = null
                                },
                                label = { Text(locManager.translate("Email Address")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )

                            if (verificationInfoMessage != null) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = if (isVerified) Color(0xFFF0FDF4) else Color(0xFFEFF6FF)),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (isVerified) Color(0xFFBBF7D0) else Color(0xFFBFDBFE))
                                ) {
                                    Text(
                                        text = locManager.translate(verificationInfoMessage ?: ""),
                                        color = if (isVerified) Color(0xFF166534) else Color(0xFF1E40AF),
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = Slate500,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = locManager.translate("Check spam/junk folder also if not received in inbox"),
                                    fontSize = 11.sp,
                                    color = Slate500,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (email.isBlank() || !email.contains("@")) {
                                            localError = "Please enter a valid email address first."
                                            return@Button
                                        }
                                        if (password.isBlank() || password.length < 6) {
                                            localError = "Please enter a password with at least 6 characters first."
                                            return@Button
                                        }
                                        isSendingVerification = true
                                        localError = null
                                        coroutineScope.launch {
                                            val res = viewModel.sendVerificationEmail(email, password)
                                            isSendingVerification = false
                                            if (res.isSuccess) {
                                                verificationSent = true
                                                verificationInfoMessage = "Verification link sent to $email. Please check your inbox and spam folder, click the link, then tap 'Verify Email'."
                                            } else {
                                                localError = res.exceptionOrNull()?.message ?: "Failed to send verification link."
                                            }
                                        }
                                    },
                                    enabled = !isSendingVerification && !isVerified,
                                    modifier = Modifier.weight(1f).height(44.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = if (verificationSent) Slate700 else Blue600),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    if (isSendingVerification) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                    } else {
                                        Text(if (verificationSent) locManager.translate("Resend Link") else locManager.translate("Send Verification Link"), fontSize = 12.sp)
                                    }
                                }

                                if (verificationSent || isVerified) {
                                    OutlinedButton(
                                        onClick = {
                                            isCheckingVerification = true
                                            localError = null
                                            coroutineScope.launch {
                                                val verified = viewModel.checkEmailVerified(email, password)
                                                isCheckingVerification = false
                                                if (verified) {
                                                    isVerified = true
                                                    verificationInfoMessage = "✅ Email verified successfully! You can now complete registration."
                                                } else {
                                                    localError = "Email not verified yet. Please open the link sent to your email inbox and click verify."
                                                }
                                            }
                                        },
                                        enabled = !isCheckingVerification,
                                        modifier = Modifier.weight(1f).height(44.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        if (isCheckingVerification) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Blue600, strokeWidth = 2.dp)
                                        } else {
                                            Text(if (isVerified) locManager.translate("Verified ✅") else locManager.translate("Verify Email"), fontSize = 12.sp, color = if (isVerified) Color(0xFF166534) else Blue600)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; localError = null },
                            label = { Text(locManager.translate("Password")) },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, contentDescription = "Toggle".tr())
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
                        Text(locManager.translate("Hospital Assignment"), fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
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
                                label = { Text(locManager.translate(if (selectedHospital == null) "Search Hospital" else "Selected Hospital")) },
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
                                                Text(locManager.translate(hosp.city ?: "Unknown City"), fontSize = 12.sp, color = Slate500)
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
                                        text = { Text(locManager.translate("No hospitals found")) },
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
                        Text(locManager.translate("Doctor Selection"), fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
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
                                    localError = null
                                },
                                label = { Text(locManager.translate(if (selectedDoctor == null) "Search Doctor" else "Selected Doctor")) },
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
                                            localError = null
                                        }
                                    )
                                }
                                if (availableDoctorsForHospital.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.str_no_doctors_found_for_this_hospital).tr()) },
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
                            label = { Text(locManager.translate("Specialization")) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                // HOSPITAL SPECIFIC
                if (selectedRole == "HOSPITAL") {
                    item {
                        Text(locManager.translate("Hospital Details"), fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
                    }
                    item {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; localError = null },
                            label = { Text(locManager.translate("Hospital Name")) },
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
                                        label = { Text(locManager.translate("Hospital Type")) },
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
                                label = { Text(locManager.translate("Registration Number")) },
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
                            label = { Text(locManager.translate("Medical License Number")) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    
                    item {
                        Text(locManager.translate("Contact & Location"), fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
                    }
                    item {
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = email,
                                onValueChange = { 
                                    email = it
                                    localError = null
                                    isVerified = false
                                    verificationSent = false
                                    verificationInfoMessage = null
                                },
                                label = { Text(locManager.translate("Hospital Email")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; localError = null },
                                label = { Text(locManager.translate("Password")) },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, contentDescription = "Toggle".tr())
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                shape = RoundedCornerShape(12.dp)
                            )

                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it; localError = null },
                                label = { Text(locManager.translate("Confirm Password")) },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                shape = RoundedCornerShape(12.dp)
                            )

                            if (verificationInfoMessage != null) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = if (isVerified) Color(0xFFF0FDF4) else Color(0xFFEFF6FF)),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (isVerified) Color(0xFFBBF7D0) else Color(0xFFBFDBFE))
                                ) {
                                    Text(
                                        text = locManager.translate(verificationInfoMessage ?: ""),
                                        color = if (isVerified) Color(0xFF166534) else Color(0xFF1E40AF),
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = Slate500,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = locManager.translate("Check spam/junk folder also if not received in inbox"),
                                    fontSize = 11.sp,
                                    color = Slate500,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (email.isBlank() || !email.contains("@")) {
                                            localError = "Please enter a valid hospital email address first."
                                            return@Button
                                        }
                                        if (password.isBlank() || password.length < 6) {
                                            localError = "Please enter a password with at least 6 characters first."
                                            return@Button
                                        }
                                        isSendingVerification = true
                                        localError = null
                                        coroutineScope.launch {
                                            val res = viewModel.sendVerificationEmail(email, password)
                                            isSendingVerification = false
                                            if (res.isSuccess) {
                                                verificationSent = true
                                                verificationInfoMessage = "Verification link sent to $email. Please check your inbox and spam folder, click the link, then tap 'Verify Email'."
                                            } else {
                                                localError = res.exceptionOrNull()?.message ?: "Failed to send verification link."
                                            }
                                        }
                                    },
                                    enabled = !isSendingVerification && !isVerified,
                                    modifier = Modifier.weight(1f).height(44.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = if (verificationSent) Slate700 else Blue600),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    if (isSendingVerification) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                    } else {
                                        Text(if (verificationSent) locManager.translate("Resend Link") else locManager.translate("Send Verification Link"), fontSize = 12.sp)
                                    }
                                }

                                if (verificationSent || isVerified) {
                                    OutlinedButton(
                                        onClick = {
                                            isCheckingVerification = true
                                            localError = null
                                            coroutineScope.launch {
                                                val verified = viewModel.checkEmailVerified(email, password)
                                                isCheckingVerification = false
                                                if (verified) {
                                                    isVerified = true
                                                    verificationInfoMessage = "✅ Email verified successfully! You can now complete registration."
                                                } else {
                                                    localError = "Email not verified yet. Please open the link sent to your email inbox and click verify."
                                                }
                                            }
                                        },
                                        enabled = !isCheckingVerification,
                                        modifier = Modifier.weight(1f).height(44.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        if (isCheckingVerification) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Blue600, strokeWidth = 2.dp)
                                        } else {
                                            Text(if (isVerified) locManager.translate("Verified ✅") else locManager.translate("Verify Email"), fontSize = 12.sp, color = if (isVerified) Color(0xFF166534) else Blue600)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it },
                            label = { Text(locManager.translate("Hospital Phone Number")) },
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
                            label = { Text(locManager.translate("Address")) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = city,
                                onValueChange = { city = it },
                                label = { Text(locManager.translate("City")) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = state,
                                onValueChange = { state = it },
                                label = { Text(locManager.translate("State")) },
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
                                label = { Text(locManager.translate("Country")) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = pinCode,
                                onValueChange = { pinCode = it },
                                label = { Text(locManager.translate("Pin Code")) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                    
                    item {
                        Text(locManager.translate("Administration"), fontWeight = FontWeight.Bold, color = Slate800, modifier = Modifier.padding(top = 8.dp))
                    }
                    item {
                        OutlinedTextField(
                            value = adminName,
                            onValueChange = { adminName = it },
                            label = { Text(locManager.translate("Administrator Name")) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = adminPhone,
                            onValueChange = { adminPhone = it },
                            label = { Text(locManager.translate("Administrator Phone")) },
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
                            label = { Text(locManager.translate("Website (Optional)")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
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
                            if (!isVerified) {
                                localError = "Please verify your email address before registering. Click 'Send Verification Link' and verify your email first."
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
                        Text(locManager.translate("Create " + selectedRole.lowercase().replaceFirstChar { it.titlecase() } + " Account"), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }

                item {
                    BottomLanguageSelector(viewModel)
                    Spacer(modifier = Modifier.height(16.dp))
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

    var selectedDashboardCategory by remember { mutableStateOf("ALL") }
    var showQuickLogMealDialog by remember { mutableStateOf(false) }
    var showQuickLogSugarDialog by remember { mutableStateOf(false) }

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
    data class PatientMealAlert(val mealType: String, val deadlineFormatted: String)

    val alertList = remember(currentHour, currentMinute, loggedMealTypes, breakfastAlert, lunchAlert, dinnerAlert) {
        val list = mutableListOf<PatientMealAlert>()
        val breakfastSec = breakfastAlert.first * 60 + breakfastAlert.second
        val lunchSec = lunchAlert.first * 60 + lunchAlert.second
        val dinnerSec = dinnerAlert.first * 60 + dinnerAlert.second
        val currentSec = currentHour * 60 + currentMinute

        if (currentSec >= breakfastSec && !loggedMealTypes.contains("Breakfast")) {
            list.add(PatientMealAlert("Breakfast", formatTime(breakfastAlert.first, breakfastAlert.second)))
        }
        if (currentSec >= lunchSec && !loggedMealTypes.contains("Lunch")) {
            list.add(PatientMealAlert("Lunch", formatTime(lunchAlert.first, lunchAlert.second)))
        }
        if (currentSec >= dinnerSec && !loggedMealTypes.contains("Dinner")) {
            list.add(PatientMealAlert("Dinner", formatTime(dinnerAlert.first, dinnerAlert.second)))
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
        alertList.forEach { alertItem ->
            val meal = alertItem.mealType
            if (meal.isNotEmpty() && !dispatchedMealAlertsToday.contains(meal)) {
                dispatchedMealAlertsToday = dispatchedMealAlertsToday + meal
                val message = when (meal) {
                    "Breakfast" -> "NutriMonitor Alert: Breakfast deadline (10:00 AM) has passed and no meal has been entered yet. Please log your entry!".tr()
                    "Lunch" -> "NutriMonitor Alert: Lunch deadline (2:00 PM) has passed. Keep your oncology tracking active by logging lunch!".tr()
                    else -> "NutriMonitor Alert: Dinner deadline (9:30 PM) has passed. Please complete your clinical meal log now!".tr()
                }
                com.example.util.NotificationHelper.showNotification(
                    context,
                    "Missed".tr() + " " + meal.tr() + " " + "Alert".tr(),
                    message
                )
            }
        }
    }


    val greenBorder = GreenBorder
    val yellowBorder = YellowBorder
    val redBorder = RedBorder
    // Dynamic Nutrition Accuracy calculations based on actual logged meals today
    val (adherenceColor, accuracyLabel, progressPercentage) = remember(loggedMealTypes, greenBorder, yellowBorder, redBorder) {
        val count = loggedMealTypes.intersect(setOf("Breakfast", "Lunch", "Dinner")).size
        val score = (count * 100) / 3
        
        val color = when {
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
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Blue50),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings".tr(),
                                    tint = Blue500,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = "Reminder Settings".tr(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Slate800
                                )
                                Text(
                                    text = "Configure your meal deadline alerts".tr(),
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
                                contentDescription = "Toggle controls".tr(),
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

                            AlarmSettingRow("Breakfast Alert".tr(), breakfastAlert, "🍳") { h, m -> viewModel.updateBreakfastTime(h, m) }
                            AlarmSettingRow("Lunch Alert".tr(), lunchAlert, "🥪") { h, m -> viewModel.updateLunchTime(h, m) }
                            AlarmSettingRow("Dinner Alert".tr(), dinnerAlert, "🍛") { h, m -> viewModel.updateDinnerTime(h, m) }
                            
                            val context = LocalContext.current
                            val prefs = remember { context.getSharedPreferences("nutrimonitor_prefs", Context.MODE_PRIVATE) }
                            var bgTrackingEnabled by remember { mutableStateOf(prefs.getBoolean("bg_step_tracking_enabled", false)) }
                            
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Background Step Tracking".tr(), fontWeight = FontWeight.Bold, color = Slate900)
                                    Text("Count steps when app is closed".tr(), fontSize = 11.sp, color = Slate500)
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
                                    text = stringResource(R.string.str_your_connected_docto_170).tr(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GreenBorder
                                )
                            }

                            ProfileLanguageCard()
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
                            text = stringResource(R.string.str_nutrition_accuracy_171).tr(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Slate500,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "$progressPercentage",
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Black,
                                color = Slate900
                            )
                            Text(
                                text = stringResource(R.string.str__172).tr(),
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
                                text = "$progressPercentage%",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Slate900
                            )
                            Text(
                                text = stringResource(R.string.str_score_173).tr(),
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
                    alertList.forEach { alertItem ->
                        val alertColor = if (alertItem.mealType == "Breakfast") YellowBorder else RedBorder
                        val alertBg = if (alertItem.mealType == "Breakfast") YellowBg else RedBg
                        val alertTxt = if (alertItem.mealType == "Breakfast") YellowText else RedText
                        
                        Card(
                            colors = CardDefaults.cardColors(containerColor = AppWhite),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Slate100),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { 
                                selectedMealType = alertItem.mealType 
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
                                            contentDescription = "Notification alert".tr(),
                                            tint = alertColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.str_adherence_alert_174).tr(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = alertColor,
                                            letterSpacing = 0.5.sp
                                        )
                                        Text(
                                            text = "You missed entering".tr() + " " + alertItem.mealType.tr() + " (" + "Deadline".tr() + ": ${alertItem.deadlineFormatted})",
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

        // Connected Doctor Section (At top of Patient Dashboard)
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
                                contentDescription = "Doctor required icon".tr(),
                                tint = Blue600,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                stringResource(R.string.str_clinician_connection_21).tr(),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = Slate900
                            )
                        }
                        
                        Text(
                            text = stringResource(R.string.str_connect_to_an_approv_176).tr(),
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
                                    stringResource(R.string.str_no_medical_clinician_22).tr(),
                                    fontSize = 11.sp,
                                    color = RedText,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            Text(
                                stringResource(R.string.str_available_medical_di_23).tr(),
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
                                            Text(stringResource(R.string.str_connect_24).tr(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                                    text = stringResource(R.string.str_connected_clinician_177).tr(),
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
                            
                            // Chat button works even when doctor is offline!
                            IconButton(
                                onClick = {
                                    viewModel.setChatPartner(connectedDocEmail)
                                    showChatDialog = true
                                },
                                modifier = Modifier
                                    .testTag("chat_icon_btn")
                                    .size(40.dp)
                                    .background(Slate800, CircleShape)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Open Chat Room".tr(), tint = AppWhite, modifier = Modifier.size(18.dp))
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(14.dp))
                        
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { 
                                    if (isDocOnline) {
                                        viewModel.requestVideoConsultation(connectedDocEmail) 
                                    } else {
                                        android.widget.Toast.makeText(context, "Doctor is offline. You can leave a message in the Chat Room.".tr(), android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(40.dp)
                                    .testTag("request_consultation_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDocOnline) Blue600 else Slate700
                                ),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Icon(Icons.Default.Videocam, contentDescription = "Video".tr(), modifier = Modifier.size(16.dp), tint = AppWhite)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isDocOnline) "Video Call" else "Doctor Offline",
                                    fontSize = 11.sp,
                                    color = AppWhite,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            
                            Button(
                                onClick = { 
                                    viewModel.setChatPartner(connectedDocEmail)
                                    showChatDialog = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("patient_chat_room_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Slate800
                                ),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.str_chat_room_178).tr(),
                                    fontSize = 11.sp,
                                    color = AppWhite,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions & Category Filter Bar
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AppWhite),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Slate100),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Quick Telemetry Actions & Shortcuts",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Slate900
                    )

                    // Quick Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // 🍏 Nutrition
                        Button(
                            onClick = {
                                selectedDashboardCategory = "NUTRITION"
                                showQuickLogMealDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Blue50, contentColor = Blue600),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Blue200),
                            modifier = Modifier.weight(1f).testTag("quick_btn_nutrition"),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 2.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp), tint = Blue600)
                                Spacer(modifier = Modifier.height(3.dp))
                                Text("Add Food".tr(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Blue600)
                            }
                        }

                        // ⚡ MET & Activity
                        Button(
                            onClick = {
                                selectedDashboardCategory = "MET_ACTIVITY"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GreenBg, contentColor = GreenBorder),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, GreenBorder.copy(alpha = 0.4f)),
                            modifier = Modifier.weight(1f).testTag("quick_btn_met"),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 2.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.DirectionsRun, contentDescription = null, modifier = Modifier.size(16.dp), tint = GreenBorder)
                                Spacer(modifier = Modifier.height(3.dp))
                                Text("MET & Activity".tr(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = GreenBorder)
                            }
                        }

                        // 🩸 Blood Sugar
                        Button(
                            onClick = {
                                selectedDashboardCategory = "BLOOD_SUGAR"
                                showQuickLogSugarDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RedBg, contentColor = RedText),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, RedBorder.copy(alpha = 0.4f)),
                            modifier = Modifier.weight(1f).testTag("quick_btn_sugar"),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 2.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.WaterDrop, contentDescription = null, modifier = Modifier.size(16.dp), tint = RedText)
                                Spacer(modifier = Modifier.height(3.dp))
                                Text("Blood Sugar".tr(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = RedText)
                            }
                        }

                        // 📋 History
                        Button(
                            onClick = {
                                selectedDashboardCategory = "HISTORY"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Slate100, contentColor = Slate800),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Slate200),
                            modifier = Modifier.weight(1f).testTag("quick_btn_history"),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 2.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp), tint = Slate800)
                                Spacer(modifier = Modifier.height(3.dp))
                                Text("History".tr(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Slate800)
                            }
                        }
                    }

                    HorizontalDivider(color = Slate100)

                    // Filter Chips Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    ) {
                        val filterOptions = listOf(
                            "ALL" to "All Views",
                            "NUTRITION" to "🍏 Nutrition",
                            "MET_ACTIVITY" to "⚡ MET & Activity",
                            "BLOOD_SUGAR" to "🩸 Blood Sugar",
                            "HISTORY" to "📋 History & Profile"
                        )
                        filterOptions.forEach { (code, label) ->
                            val isSel = selectedDashboardCategory == code
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedDashboardCategory = code },
                                label = { Text(label, fontSize = 11.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Blue600,
                                    selectedLabelColor = AppWhite,
                                    containerColor = Slate50,
                                    labelColor = Slate700
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }
            }
        }

        if (selectedDashboardCategory == "ALL" || selectedDashboardCategory == "MET_ACTIVITY") {
            item {
                user?.let { PatientActivityTracker(it, viewModel) }
            }

            item {
                user?.let { LogCustomActivityCard(it, viewModel) }
            }
        }

        if (selectedDashboardCategory == "ALL" || selectedDashboardCategory == "BLOOD_SUGAR") {
            item {
                user?.let { LogBloodSugarCard(it, viewModel) }
            }

            item {
                val sugarLogs by viewModel.patientBloodSugarLogs.collectAsStateWithLifecycle()
                BloodSugarGraphAndHistoryCard(sugarLogs)
            }
        }

        if (selectedDashboardCategory == "ALL" || selectedDashboardCategory == "HISTORY") {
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
                        text = stringResource(R.string.str_clinical_reminders_175).tr(),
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
                                contentDescription = "Alert".tr(),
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
                                    text = "Received on ${reminder.formattedDate} at ${reminder.formattedTime}",
                                    fontSize = 9.sp,
                                    color = YellowText,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedDashboardCategory == "ALL" || selectedDashboardCategory == "NUTRITION") {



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
                        text = stringResource(R.string.str_daily_nutritional_lo_179).tr(),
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
                        label = { Text(stringResource(R.string.str_what_did_you_eat_25).tr()) },
                        placeholder = { Text(stringResource(R.string.str_e_g__avocado_toast_w_26).tr()) },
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
                        label = { Text(stringResource(R.string.str_weight__grams_27).tr()) },
                        placeholder = { Text(stringResource(R.string.str_e_g__200_28).tr()) },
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
                        Text(stringResource(R.string.str_save_to_nutritional_29).tr(), fontWeight = FontWeight.Bold, color = AppWhite)
                    }
                }
            }
        }

        item {
            val sessions by viewModel.patientActivitySessions.collectAsStateWithLifecycle()
            PatientProgressAnalyticsCard(logs = logs, sessions = sessions, user = user)
        }
        // Diary headers and lists
        item {
            Text(
                text = stringResource(R.string.str_nutritional_diary_lo_180).tr(),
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
                                text = stringResource(R.string.str_your_nutritional_log_181).tr(),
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
                                        contentDescription = "Meal graphic icon".tr(),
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
                                            text = stringResource(R.string.str__182).tr(),
                                            fontSize = 9.sp,
                                            color = Slate400
                                        )
                                        Text(
                                            text = "${log.quantity.toInt()}g Total",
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
                                        contentDescription = "Delete entry".tr(),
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
                                contentDescription = "Security Settings".tr(),
                                tint = Blue600,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                stringResource(R.string.str_account_security_30).tr(),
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
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit Password".tr(), tint = Blue600, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = stringResource(R.string.str_need_to_refresh_your_183).tr(),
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
                Text(stringResource(R.string.str_update_password_31).tr(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.str_provide_your_new_cli_32).tr(), fontSize = 13.sp, color = Slate600)
                    OutlinedTextField(
                        value = passwordVal,
                        onValueChange = { passwordVal = it },
                        label = { Text(stringResource(R.string.str_new_password_33).tr()) },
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
                    Text(stringResource(R.string.str_save_34).tr())
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasswordDialog = false }) {
                    Text(stringResource(R.string.str_cancel_35).tr(), color = Slate500)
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

    if (showQuickLogMealDialog && user != null) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { showQuickLogMealDialog = false }) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = AppWhite),
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Restaurant, contentDescription = null, tint = Blue600, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Quick Meal & Nutrition Log".tr(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Slate900)
                    }
                    
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Breakfast", "Lunch", "Dinner", "Snack").forEach { meal ->
                            val isSel = selectedMealType == meal
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSel) Blue600 else Slate100)
                                    .clickable { selectedMealType = meal }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(meal.tr(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (isSel) AppWhite else Slate700)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = foodName,
                        onValueChange = { foodName = it },
                        label = { Text("Food / Meal Name".tr()) },
                        placeholder = { Text("e.g. Avocado Toast & Eggs".tr()) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("quick_food_name")
                    )

                    OutlinedTextField(
                        value = foodWeight,
                        onValueChange = { foodWeight = it },
                        label = { Text("Weight (grams) or Portion".tr()) },
                        placeholder = { Text("e.g. 150".tr()) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("quick_food_weight")
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { showQuickLogMealDialog = false }) {
                            Text("Cancel".tr(), color = Slate600)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (foodName.isNotBlank()) {
                                    val w = foodWeight.toDoubleOrNull() ?: 100.0
                                    viewModel.addFoodLog(
                                        foodName = foodName,
                                        quantity = w,
                                        unit = "grams",
                                        mealType = selectedMealType
                                    )
                                    foodName = ""
                                    foodWeight = ""
                                    showQuickLogMealDialog = false
                                    android.widget.Toast.makeText(context, "Meal Logged Successfully!".tr(), android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save Meal Log".tr(), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showQuickLogSugarDialog && user != null) {
        var beforeText by remember { mutableStateOf("") }
        var afterText by remember { mutableStateOf("") }
        var sugarNotes by remember { mutableStateOf("") }

        androidx.compose.ui.window.Dialog(onDismissRequest = { showQuickLogSugarDialog = false }) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = AppWhite),
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WaterDrop, contentDescription = null, tint = RedText, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Quick Blood Sugar Log".tr(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Slate900)
                    }

                    OutlinedTextField(
                        value = beforeText,
                        onValueChange = { beforeText = it },
                        label = { Text("Fasting (Before Meal) mg/dL".tr()) },
                        placeholder = { Text("e.g. 95".tr()) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = afterText,
                        onValueChange = { afterText = it },
                        label = { Text("Postprandial (After Meal) mg/dL".tr()) },
                        placeholder = { Text("e.g. 135".tr()) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = sugarNotes,
                        onValueChange = { sugarNotes = it },
                        label = { Text("Notes / Symptoms (Optional)".tr()) },
                        placeholder = { Text("e.g. Felt good after breakfast".tr()) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { showQuickLogSugarDialog = false }) {
                            Text("Cancel".tr(), color = Slate600)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val bVal = beforeText.toFloatOrNull()
                                val aVal = afterText.toFloatOrNull()
                                if (bVal != null || aVal != null) {
                                    viewModel.saveBloodSugarLog(
                                        com.example.data.model.BloodSugarLog(
                                            patientEmail = user!!.email,
                                            beforeMealMgDl = bVal ?: 0f,
                                            afterMealMgDl = aVal ?: 0f,
                                            notes = sugarNotes
                                        )
                                    )
                                    showQuickLogSugarDialog = false
                                    android.widget.Toast.makeText(context, "Blood Sugar Reading Recorded!".tr(), android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RedText),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save Reading".tr(), fontWeight = FontWeight.Bold, color = AppWhite)
                        }
                    }
                }
            }
        }
    }
}

// 4. DOCTOR HOME SCREEN
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoctorHomeScreen(viewModel: AppViewModel) {
    val locManager = LocalLocalizationManager.current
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
        val nowCal = Calendar.getInstance()
        allLogs.filter { log ->
            val logCal = Calendar.getInstance().apply { timeInMillis = log.timestamp }
            log.patientEmail == activeEmail &&
                    logCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR) &&
                    logCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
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
            score >= 90 -> locManager.translate("SUFFICIENT COMPLIANCE")
            score > 10 -> locManager.translate("PARTIAL OMISSION")
            else -> locManager.translate("DEFICIT ADHERENCE")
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
                        text = if (isCallConnected) locManager.translate("Active Consultation Call") else locManager.translate("Outgoing Audio Call"),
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
                            text = "${locManager.translate("Connected")} • ${String.format(java.util.Locale.US,"%02d:%02d", callDurationSeconds / 60, callDurationSeconds % 60)}",
                            fontSize = 14.sp,
                            color = GreenBorder,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(stringResource(R.string.str_ringing_36).tr(), fontSize = 14.sp, color = YellowBorder, fontWeight = FontWeight.Medium)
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
                    Text(stringResource(R.string.str_end_call_37).tr(), fontWeight = FontWeight.Bold)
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
                    text = stringResource(R.string.str_schedule_clinical_ap_184).tr(),
                    fontWeight = FontWeight.Bold,
                    color = Slate900
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "${locManager.translate("Create an appointment for")} ${pt.name}. ${locManager.translate("This will increment their appointment counter and notify them automatically.")}",
                        fontSize = 12.sp,
                        color = Slate600
                    )
                    
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text(stringResource(R.string.str_date_38).tr()) },
                        modifier = Modifier.fillMaxWidth().testTag("apt_date_input")
                    )
                    
                    OutlinedTextField(
                        value = timeText,
                        onValueChange = { timeText = it },
                        label = { Text(stringResource(R.string.str_time_39).tr()) },
                        modifier = Modifier.fillMaxWidth().testTag("apt_time_input")
                    )
                    
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text(stringResource(R.string.str_reason___notes_40).tr()) },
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
                    Text(stringResource(R.string.str_schedule_41).tr())
                }
            },
            dismissButton = {
                TextButton(onClick = { schedulingPatient = null }) {
                    Text(stringResource(R.string.str_cancel_42).tr(), color = Slate500)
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
                    Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back".tr())
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.str_patient_details_43).tr(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Slate900)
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
                        text = stringResource(R.string.str_clinical_actions_185).tr(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Slate900
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                            Text(stringResource(R.string.str_video_45).tr(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                            Text(stringResource(R.string.str_chat_46).tr(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                            Text(stringResource(R.string.str_reminder_47).tr(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                            Text(stringResource(R.string.str_appointment_48).tr(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            
            PatientProfileView(reviewedPatient, viewModel = viewModel, canEdit = false)
            
            // Today's MET & Activity Telemetry Card for Doctor
            Card(
                colors = CardDefaults.cardColors(containerColor = AppWhite),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Slate100),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.DirectionsRun, contentDescription = null, tint = GreenBorder, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Today's MET & Activity Telemetry",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = Slate900
                        )
                    }
                    HorizontalDivider(color = Slate100)
                    DetailRow("Daily Steps", "${reviewedPatient.dailySteps} steps (${String.format(java.util.Locale.US, "%.2f km", reviewedPatient.distanceKm)})")
                    DetailRow("Active Burn", "${reviewedPatient.activityCalories} kcal")
                    DetailRow("Calculated MET", "${String.format(java.util.Locale.US, "%.1f METs", com.example.data.model.MetCalculator.getTodayMetValue(reviewedPatient))} (${com.example.data.model.MetCalculator.getTodayMetCategory(reviewedPatient)})")
                    DetailRow("Metabolic Output", "${String.format(java.util.Locale.US, "%.0f MET-mins", com.example.data.model.MetCalculator.getTodayMetMinutes(reviewedPatient))}")
                }
            }

            // Blood Sugar Graph & History for Doctor
            val allSugarLogs by viewModel.allBloodSugarLogs.collectAsStateWithLifecycle()
            val patientSugarLogs = remember(allSugarLogs, reviewedPatient) {
                allSugarLogs.filter { it.patientEmail == reviewedPatient.email }
            }
            BloodSugarGraphAndHistoryCard(
                logs = patientSugarLogs,
                isDoctorView = true,
                patientName = reviewedPatient.name
            )

            PatientActivityHistoryView(reviewedPatientHistory)

            val activePatientReminders by viewModel.activePatientReminders.collectAsStateWithLifecycle()
            
            Text(
                text = stringResource(R.string.str_clinical_reminders_h_186).tr(),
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
                        Text(stringResource(R.string.str_no_reminders_sent_to_49).tr(), fontSize = 12.sp, color = Slate500)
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
                                    Text(stringResource(R.string.str_sent_date_time, r.formattedDate, r.formattedTime).tr(), fontSize = 9.sp, color = Slate400)
                                }
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Delivered".tr(),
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
                text = "${locManager.translate("Nutritional Review:")} ${reviewedPatient.name}",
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
                        Text(stringResource(R.string.str_dietary_compliance_50).tr(), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Slate500, letterSpacing = 0.5.sp)
                        Text(labelText, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColor)
                    }
                    Text(
                        text = "$calculatedPercent%",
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
                    Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back".tr())
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.str_patient_directory_187).tr(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Slate900
                )
            }

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.str_search_patient_51).tr(), fontSize = 13.sp) },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = "Search".tr(), tint = Slate400, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Clear".tr(), tint = Slate500, modifier = Modifier.size(16.dp))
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
                            text = stringResource(R.string.str_no_matching_patients_188).tr(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate700
                        )
                        Text(
                            text = stringResource(R.string.str_try_refining_your_se_189).tr(),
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
                            steps >= 4000 -> Triple(locManager.translate("Healthy Activity"), GreenBg, GreenText)
                            steps > 0 -> Triple(locManager.translate("Low Activity"), YellowBg, YellowText)
                            else -> Triple(locManager.translate("No Activity Recorded"), RedBg, RedText)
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
                                            text = "${locManager.translate("Age")}: ${patient.age} • ${locManager.translate("Gender")}: ${patient.gender}",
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
                                                text = if (patient.isOnline) locManager.translate("Online") else locManager.translate("Offline"),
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
                                        Text(stringResource(R.string.str_today_s_steps_52).tr(), fontSize = 8.sp, color = Slate400, fontWeight = FontWeight.Bold)
                                        Text(stringResource(R.string.str_steps_count, patient.dailySteps).tr(), fontSize = 12.sp, color = Slate800, fontWeight = FontWeight.SemiBold)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(stringResource(R.string.str_last_active_53).tr(), fontSize = 8.sp, color = Slate400, fontWeight = FontWeight.Bold)
                                        val formattedLastActive = remember(patient.lastUpdatedTime, locManager) {
                                            if (patient.lastUpdatedTime == 0L) locManager.translate("Never")
                                            else {
                                                val diffMs = System.currentTimeMillis() - patient.lastUpdatedTime
                                                val diffMins = diffMs / (60 * 1000)
                                                when {
                                                    diffMins < 1 -> locManager.translate("Just now")
                                                    diffMins < 60 -> "$diffMins ${locManager.translate("mins ago")}"
                                                    diffMins < 1440 -> "${diffMins / 60} ${locManager.translate("hours ago")}"
                                                    else -> "${diffMins / 1440} ${locManager.translate("days ago")}"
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
                                        Text(stringResource(R.string.str_view_profile_54).tr(), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
                            text = stringResource(R.string.str_clinical_practitione_190).tr(),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Blue500,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = doctorUser?.name ?: locManager.translate("Doctor"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = AppWhite
                        )
                        Text(
                            text = doctorUser?.clinicSpecialty ?: locManager.translate("Oncology Specialist"),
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
                                text = "${activeDoctorPatients.size}",
                                fontWeight = FontWeight.Bold,
                                color = AppWhite,
                                fontSize = 16.sp
                            )
                            Text(
                                text = stringResource(R.string.str_patients_191).tr(),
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
                            contentDescription = "View Patients".tr(),
                            tint = AppWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.str_view_patients_direct_192).tr(),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate900
                        )
                        Text(
                            text = stringResource(R.string.str_search_assigned_pati_193).tr(),
                            fontSize = 11.sp,
                            color = Slate500
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ArrowForward,
                        contentDescription = "Go".tr(),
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
                                text = stringResource(R.string.str_consultation_status_194).tr(),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate500,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = if (doctorUser?.isOnline == true) locManager.translate("Online & Accepting Calls") else locManager.translate("Offline (Do Not Disturb)"),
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
                                contentDescription = "Missed Calls".tr(),
                                tint = RedBorder
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${locManager.translate("Missed Consultation Requests")} (${missedCalls.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = RedText
                            )
                        }
                        
                        Text(
                            text = stringResource(R.string.str_patients_attempted_t_195).tr(),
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
                                    Text(stringResource(R.string.str_missed_consultation_55).tr(), fontSize = 10.sp, color = Slate500)
                                }
                                TextButton(
                                    onClick = {
                                        viewModel.resolveMissedCall(session.id)
                                    },
                                    modifier = Modifier.testTag("dismiss_missed_call_${session.id}")
                                ) {
                                    Text(stringResource(R.string.str_clear_56).tr(), color = RedBorder, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                                                text = stringResource(R.string.str_incoming_video_reque_196).tr(),
                                                fontSize = 9.sp,
                                                color = RedBorder,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.5.sp
                                            )
                                            Text(
                                                text = "${pt?.name ?: session.patientEmail} ${locManager.translate("wants to consult")}",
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
                                        Text(stringResource(R.string.str_accept_call_57).tr(), fontSize = 10.sp, color = AppWhite, fontWeight = FontWeight.Bold)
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
                    text = stringResource(R.string.str_pending_approvals_197).tr(),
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
                                Icon(Icons.Default.Close, contentDescription = "Reject".tr(), tint = RedBorder, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { viewModel.approvePatient(patient.email) },
                                modifier = Modifier.size(36.dp).background(GreenBg, CircleShape)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = "Approve".tr(), tint = GreenBorder, modifier = Modifier.size(16.dp))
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
                text = stringResource(R.string.str_bound_directory_pati_198).tr(),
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
                            text = stringResource(R.string.str_no_approved_patients_199).tr(),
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
                                        text = stringResource(R.string.str_status__no_activity_200).tr(),
                                        fontSize = 11.sp,
                                        color = Slate600,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.str_steps__0___distance_201).tr(),
                                        fontSize = 11.sp,
                                        color = Slate500,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                } else {
                                    Text(
                                        text = stringResource(R.string.str_status__activity_rec_202).tr(),
                                        fontSize = 11.sp,
                                        color = Slate600,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                    Text(
                                        text = "${locManager.translate("Steps")}: ${patient.dailySteps} • ${locManager.translate("Distance")}: ${String.format(java.util.Locale.US,"%.0f", patient.distanceKm * 1000.0)} • ${locManager.translate("Calories")}: ${patient.activityCalories}",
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
                                    contentDescription = "Message Log".tr(),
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
                                    contentDescription = "Direct Call stream".tr(),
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
                                    contentDescription = "Send Direct Reminder".tr(),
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
                            contentDescription = "Contact Admin Desk".tr(),
                            tint = Blue600,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.str_help_desk___admin_su_58).tr(),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = Slate900
                        )
                    }
                    
                    Text(
                        text = stringResource(R.string.str_secure_direct_commun_203).tr(),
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
                                Text(stringResource(R.string.str_request_callback_59).tr(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Blue600)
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
                                Text(stringResource(R.string.str_request_email_back_60).tr(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate700)
                            }
                        }
                    }

                    // Log history list of physician's support submissions
                    val selfRequests = remember(adminRequests, doctorUser) {
                        adminRequests.filter { it.doctorEmail == doctorUser?.email }
                    }
                    if (selfRequests.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(stringResource(R.string.str_active_requests_61).tr(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate600)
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
                                                text = if (req.requestType == "CALLBACK") locManager.translate("TELEPHONE CALLBACK") else locManager.translate("EMAIL CORRESPONDENCE"),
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
                                    text = stringResource(R.string.str_briefly_describe_you_204).tr(),
                                    fontSize = 12.sp,
                                    color = Slate600
                                )
                                OutlinedTextField(
                                    value = noteText,
                                    onValueChange = { 
                                        noteText = it
                                        submitErrorText = ""
                                    },
                                    label = { Text(stringResource(R.string.str_consultation_help_no_62).tr()) },
                                    placeholder = { Text(stringResource(R.string.str_e_g__need_assistance_63).tr()) },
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
                                Text(stringResource(R.string.str_submit_64).tr(), color = AppWhite)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showRequestDialog = false }) {
                                Text(stringResource(R.string.str_cancel_65).tr(), color = Slate500)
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
                                contentDescription = "Security Settings".tr(),
                                tint = Blue600,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                stringResource(R.string.str_account_security_66).tr(),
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
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit Password".tr(), tint = Blue600, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = stringResource(R.string.str_refresh_your_clinici_205).tr(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate500,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        item {
            ProfileLanguageCard()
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
                Text(stringResource(R.string.str_update_password_67).tr(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.str_provide_your_new_cli_68).tr(), fontSize = 13.sp, color = Slate600)
                    OutlinedTextField(
                        value = passwordVal,
                        onValueChange = { passwordVal = it },
                        label = { Text(stringResource(R.string.str_new_password_69).tr()) },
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
                    Text(stringResource(R.string.str_save_70).tr())
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasswordDialog = false }) {
                    Text(stringResource(R.string.str_cancel_71).tr(), color = Slate500)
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
            title = { Text(stringResource(R.string.str_send_reminder, targetPatient.name).tr(), fontWeight = FontWeight.Bold, color = Slate900) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.str_select_a_clinical_re_72).tr(), fontSize = 12.sp, color = Slate600)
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
                        placeholder = { Text(stringResource(R.string.str_or_enter_custom_remi_73).tr(), fontSize = 12.sp) },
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
                    Text(stringResource(R.string.str_send_reminder_74).tr())
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedPatientForReminder = null }) {
                    Text(stringResource(R.string.str_cancel_75).tr(), color = Slate500)
                }
            }
        )
    }
}

// 5. SUPER ADMIN WORKBENCH SCREEN
@Composable
fun AdminHomeScreen(viewModel: AppViewModel) {
    val locManager = LocalLocalizationManager.current
    val doctors by viewModel.allDoctors.collectAsStateWithLifecycle()
    val patients by viewModel.allPatients.collectAsStateWithLifecycle()
    val hospitals by viewModel.allHospitals.collectAsStateWithLifecycle()
    val adminRequests by viewModel.adminRequests.collectAsStateWithLifecycle()
    val pendingRequestsCount = remember(adminRequests) {
        adminRequests.filter { it.status == "PENDING" }.size
    }

    var activeTab by remember { mutableStateOf("PENDING") } // PENDING, HOSPITALS, CLINICIANS, PATIENTS, CONNECTIONS, SUPPORT

    var showTransferAccessDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var userEmailToChangePassword by remember { mutableStateOf<String?>(null) }
    var userNameToChangePassword by remember { mutableStateOf("") }

    val context = LocalContext.current
    var exportHospitalFilter by remember { mutableStateOf("ALL") }
    var exportDoctorFilter by remember { mutableStateOf("ALL") }
    var exportPatientFilter by remember { mutableStateOf("ALL") }
    var exportStartDate by remember {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -7)
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(cal.time))
    }
    var exportEndDate by remember {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()))
    }
    var exportProgressMsg by remember { mutableStateOf<String?>(null) }
    var isExporting by remember { mutableStateOf(false) }
    var syncStatusMessage by remember { mutableStateOf<String?>(null) }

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
                    Text(stringResource(R.string.str_change_password_76).tr(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Reset credentials for:\n${userNameToChangePassword} (${userEmailToChangePassword})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Slate600
                    )

                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { 
                            newPass = it
                            passError = null
                        },
                        label = { Text(stringResource(R.string.str_new_password_77).tr()) },
                        placeholder = { Text(stringResource(R.string.str_enter_secure_passwor_78).tr()) },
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
                    Text(stringResource(R.string.str_update_password_79).tr(), color = AppWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { userEmailToChangePassword = null }) {
                    Text(stringResource(R.string.str_cancel_80).tr(), color = Slate500)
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
                    Text(stringResource(R.string.str_system_settings_81).tr(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.str_video_consultation_s_206).tr(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate700
                    )
                    Text(
                        text = stringResource(R.string.str_specify_the_custom_j_207).tr(),
                        fontSize = 11.sp,
                        color = Slate500
                    )
                    
                    OutlinedTextField(
                        value = tempJitsiUrl,
                        onValueChange = { 
                            tempJitsiUrl = it
                            saveStatus = ""
                        },
                        placeholder = { Text(stringResource(R.string.str_https___your_jitsi_s_82).tr()) },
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

                    HorizontalDivider(color = Slate200)
                    ProfileLanguageCard()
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
                    Text(stringResource(R.string.str_save_83).tr(), color = AppWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text(stringResource(R.string.str_close_84).tr(), color = Slate500)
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
                    Text(stringResource(R.string.str_transfer_super_admin_85).tr(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.str_this_action_transfer_208).tr(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate600
                    )

                    OutlinedTextField(
                        value = newAdminEmail,
                        onValueChange = { 
                            newAdminEmail = it
                            transferError = null
                        },
                        label = { Text(stringResource(R.string.str_new_admin_email_86).tr()) },
                        placeholder = { Text(stringResource(R.string.str_admin_new_nutrimonit_87).tr()) },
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
                        label = { Text(stringResource(R.string.str_new_admin_password_88).tr()) },
                        placeholder = { Text(stringResource(R.string.str__89).tr()) },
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
                        Text(transferError!!.tr(), color = Color.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                    Text(stringResource(R.string.str_transfer_access_now_90).tr(), color = AppWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTransferAccessDialog = false }) {
                    Text(stringResource(R.string.str_cancel_91).tr(), color = Slate500)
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
                text = stringResource(R.string.str_super_admin_workbenc_209).tr(),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Slate900
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showSettingsDialog = true }) {
                    Icon(imageVector = Icons.Default.Settings, contentDescription = "Settings".tr(), tint = Slate500)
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
                    Text(stringResource(R.string.str_transfer_access_92).tr(), color = YellowText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Stats boxes
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(80.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Slate100),
                colors = CardDefaults.cardColors(containerColor = AppWhite)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = locManager.translate("Doctors").uppercase(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate500,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${doctors.size}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = Slate900
                    )
                }
            }
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(80.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Slate100),
                colors = CardDefaults.cardColors(containerColor = AppWhite)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = locManager.translate("Hospitals").uppercase(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Blue600,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${hospitals.size}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = Slate900
                    )
                }
            }
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(80.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Slate100),
                colors = CardDefaults.cardColors(containerColor = AppWhite)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = locManager.translate("Patients").uppercase(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate500,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${patients.size}",
                        fontSize = 20.sp,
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
            var showTransferAdminDialog by remember { mutableStateOf(false) }

            // Button 1: Change Admin Password
            Button(
                onClick = { showAdminPasswordChangeDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = Blue50),
                border = BorderStroke(1.dp, Blue200),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(36.dp).testTag("admin_change_password_btn")
            ) {
                Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = Blue600, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(stringResource(R.string.str_change_password_93).tr(), color = Blue800, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }

            // Button 2: Transfer Super Admin Access
            Button(
                onClick = { showTransferAdminDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = Blue50),
                border = BorderStroke(1.dp, Blue600),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1.1f).height(36.dp).testTag("admin_transfer_access_btn")
            ) {
                Icon(imageVector = Icons.Default.SwapHoriz, contentDescription = null, tint = Blue600, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text("Transfer Admin", color = Blue600, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }

            // Button 3: Remove All Accounts
            Button(
                onClick = { showWipeAccountsDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = RedBg),
                border = BorderStroke(1.dp, RedBorder),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1.1f).height(36.dp).testTag("admin_remove_all_accounts_btn")
            ) {
                Icon(imageVector = Icons.Default.Delete, contentDescription = null, tint = RedBorder, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(stringResource(R.string.str_remove_all_accounts_94).tr(), color = RedText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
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
                        Text(stringResource(R.string.str_change_admin_passwor_95).tr(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.str_enter_a_new_password_96).tr(), fontSize = 13.sp, color = Slate600)
                            OutlinedTextField(
                                value = newAdminPass,
                                onValueChange = { 
                                    newAdminPass = it
                                    adminPassError = null
                                    successText = ""
                                },
                                label = { Text(stringResource(R.string.str_new_admin_password_97).tr()) },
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
                            Text(stringResource(R.string.str_update_98).tr())
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAdminPasswordChangeDialog = false }) {
                            Text(stringResource(R.string.str_cancel_99).tr(), color = Slate500)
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
                        Text(stringResource(R.string.str_confirm_mass_reset_100).tr(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = RedBorder)
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                stringResource(R.string.str_this_will_permanentl_101).tr(),
                                fontSize = 12.sp,
                                color = Slate600
                            )
                            Text(
                                stringResource(R.string.str_please_verify_your_s_102).tr(),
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
                                label = { Text(stringResource(R.string.str_verify_admin_passwor_103).tr()) },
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
                            Text(stringResource(R.string.str_wipe_database_104).tr(), color = AppWhite)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showWipeAccountsDialog = false }) {
                            Text(stringResource(R.string.str_cancel_105).tr(), color = Slate500)
                        }
                    }
                )
            }

            // Dialog: Transfer Super Admin Access
            if (showTransferAdminDialog) {
                var newAdminEmailInput by remember { mutableStateOf("") }
                var newAdminPasswordInput by remember { mutableStateOf("") }
                var confirmPasswordInput by remember { mutableStateOf("") }
                var transferError by remember { mutableStateOf<String?>(null) }
                var passwordVisible by remember { mutableStateOf(false) }

                AlertDialog(
                    onDismissRequest = { showTransferAdminDialog = false },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = Blue600, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Transfer Super Admin Access", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Transferring Super Admin access will permanently assign administrative privileges to the new email and revoke privileges from the current admin account across all devices.",
                                fontSize = 12.sp,
                                color = Slate600
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = newAdminEmailInput,
                                onValueChange = { 
                                    newAdminEmailInput = it
                                    transferError = null
                                },
                                label = { Text("New Super Admin Email") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("transfer_admin_email_input")
                            )
                            OutlinedTextField(
                                value = newAdminPasswordInput,
                                onValueChange = { 
                                    newAdminPasswordInput = it
                                    transferError = null
                                },
                                label = { Text("New Admin Password") },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("transfer_admin_password_input")
                            )
                            OutlinedTextField(
                                value = confirmPasswordInput,
                                onValueChange = { 
                                    confirmPasswordInput = it
                                    transferError = null
                                },
                                label = { Text("Confirm New Password") },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("transfer_admin_confirm_password_input")
                            )
                            if (transferError != null) {
                                Text(transferError!!, color = Color.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val cleanEmail = newAdminEmailInput.trim().lowercase(java.util.Locale.ROOT)
                                val cleanPass = newAdminPasswordInput.trim()
                                if (cleanEmail.isEmpty() || !cleanEmail.contains("@")) {
                                    transferError = "Please enter a valid email address."
                                } else if (cleanPass.isEmpty() || cleanPass.length < 4) {
                                    transferError = "Password must be at least 4 characters."
                                } else if (cleanPass != confirmPasswordInput.trim()) {
                                    transferError = "Passwords do not match."
                                } else {
                                    viewModel.transferAdminAccess(cleanEmail, cleanPass) {
                                        showTransferAdminDialog = false
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                            modifier = Modifier.testTag("transfer_admin_confirm_btn")
                        ) {
                            Text("Confirm Transfer", color = AppWhite, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showTransferAdminDialog = false }) {
                            Text("Cancel", color = Slate500)
                        }
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Tab Row with clean, custom styling
        val pendingDoctors = remember(doctors) { doctors.filter { !it.approved } }
        val pendingHospitals = remember(hospitals) { hospitals.filter { !it.approved } }
        val approvedHospitalsList = remember(hospitals) { hospitals.filter { it.approved } }

        ScrollableTabRow(
            selectedTabIndex = when (activeTab) {
                "PENDING" -> 0
                "HOSPITALS" -> 1
                "CLINICIANS" -> 2
                "PATIENTS" -> 3
                "CONNECTIONS" -> 4
                "SUPPORT" -> 5
                "EXPORT" -> 6
                else -> 0
            },
            containerColor = AppWhite,
            contentColor = Blue600,
            edgePadding = 0.dp,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, Slate100, RoundedCornerShape(12.dp))
        ) {
            Tab(
                selected = activeTab == "PENDING",
                onClick = { activeTab = "PENDING" },
                text = { Text("${locManager.translate("Doctor Approvals")} (${pendingDoctors.size})", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                selectedContentColor = Blue600,
                unselectedContentColor = Slate500
            )
            Tab(
                selected = activeTab == "HOSPITALS",
                onClick = { activeTab = "HOSPITALS" },
                text = { Text("${locManager.translate("Hospitals")} (${pendingHospitals.size})", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                selectedContentColor = Blue600,
                unselectedContentColor = Slate500
            )
            Tab(
                selected = activeTab == "CLINICIANS",
                onClick = { activeTab = "CLINICIANS" },
                text = { Text(locManager.translate("Doctors"), fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                selectedContentColor = Blue600,
                unselectedContentColor = Slate500
            )
            Tab(
                selected = activeTab == "PATIENTS",
                onClick = { activeTab = "PATIENTS" },
                text = { Text(locManager.translate("Patients"), fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                selectedContentColor = Blue600,
                unselectedContentColor = Slate500
            )
            Tab(
                selected = activeTab == "CONNECTIONS",
                onClick = { activeTab = "CONNECTIONS" },
                text = { Text(locManager.translate("Staff Map"), fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                selectedContentColor = Blue600,
                unselectedContentColor = Slate500
            )
            Tab(
                selected = activeTab == "SUPPORT",
                onClick = { activeTab = "SUPPORT" },
                text = { Text("${locManager.translate("Support")} ($pendingRequestsCount)", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                selectedContentColor = Blue600,
                unselectedContentColor = Slate500
            )
            Tab(
                selected = activeTab == "EXPORT",
                onClick = { activeTab = "EXPORT" },
                text = { Text("📦 ${locManager.translate("Export ZIP & Archive")}", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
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
                    if (pendingDoctors.isEmpty()) {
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
                                        text = locManager.translate("No pending doctor approval requests found."),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate500,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            Text(
                                text = "${locManager.translate("Doctor Approvals").uppercase()} (${pendingDoctors.size})",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate500,
                                modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp)
                            )
                        }
                        items(pendingDoctors) { doc ->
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
                                            text = locManager.translate("PENDING CREDENTIAL REVIEW"),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Blue600,
                                            letterSpacing = 0.5.sp
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(doc.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
                                        Text("${locManager.translate("Email")}: ${doc.email}", fontSize = 11.sp, color = Slate500)
                                        Text("${locManager.translate("Specialty")}: ${doc.clinicSpecialty}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate600)
                                        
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
                                                Text(locManager.translate("Approve"), fontSize = 11.sp, color = AppWhite, fontWeight = FontWeight.Bold)
                                            }
                                            Button(
                                                onClick = { viewModel.deleteUser(doc.email) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("reject_${doc.email}"),
                                                colors = ButtonDefaults.buttonColors(containerColor = Slate100),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text(locManager.translate("Reject"), fontSize = 11.sp, color = Slate700, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "HOSPITALS" -> {
                    // SEPARATE WINDOW FOR HOSPITALS ACCEPT & REJECT
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${locManager.translate("Pending Hospitals").uppercase()} (${pendingHospitals.size})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE53935)
                            )
                        }
                    }

                    if (pendingHospitals.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Slate100),
                                colors = CardDefaults.cardColors(containerColor = AppWhite)
                            ) {
                                Text(
                                    text = locManager.translate("No pending hospital approvals found."),
                                    fontSize = 12.sp,
                                    color = Slate500,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(pendingHospitals) { hosp ->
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
                                            .width(6.dp)
                                            .fillMaxHeight()
                                            .background(Color(0xFFE53935))
                                    )
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = Color(0xFFFFEBEE),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = locManager.translate("PENDING APPROVAL"),
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFE53935),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            Icon(Icons.Default.LocalHospital, contentDescription = null, tint = Color(0xFFE53935), modifier = Modifier.size(20.dp))
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(hosp.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Slate900)
                                        Text("${locManager.translate("Email")}: ${hosp.email}", fontSize = 11.sp, color = Slate600)
                                        Text("${locManager.translate("Hospital Type")}: ${hosp.hospitalType ?: "General Hospital"}", fontSize = 11.sp, color = Slate600)
                                        Text("${locManager.translate("License Number")}: ${hosp.licenseNumber ?: "N/A"}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate700)
                                        Text("${locManager.translate("Registration Number")}: ${hosp.registrationNumber ?: "N/A"}", fontSize = 11.sp, color = Slate500)
                                        Text("${locManager.translate("Location")}: ${hosp.address ?: ""}, ${hosp.city ?: ""}, ${hosp.state ?: ""}", fontSize = 11.sp, color = Slate500)
                                        if (!hosp.phoneNumber.isNullOrEmpty()) {
                                            Text("${locManager.translate("Phone")}: ${hosp.phoneNumber}", fontSize = 11.sp, color = Slate500)
                                        }

                                        Spacer(modifier = Modifier.height(14.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Button(
                                                onClick = { viewModel.approveDoctor(hosp.email) },
                                                modifier = Modifier
                                                    .weight(1.2f)
                                                    .testTag("approve_hosp_${hosp.email}"),
                                                colors = ButtonDefaults.buttonColors(containerColor = GreenBorder),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = AppWhite, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(locManager.translate("Approve Hospital"), fontSize = 11.sp, color = AppWhite, fontWeight = FontWeight.Bold)
                                            }
                                            Button(
                                                onClick = { viewModel.deleteUser(hosp.email) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("reject_hosp_${hosp.email}"),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFEBEE)),
                                                border = BorderStroke(1.dp, Color(0xFFEF5350)),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = null, tint = Color(0xFFD32F2F), modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(locManager.translate("Reject Hospital"), fontSize = 11.sp, color = Color(0xFFD32F2F), fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Approved / Registered Hospitals
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "${locManager.translate("Approved Hospitals").uppercase()} (${approvedHospitalsList.size})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Blue600,
                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp)
                        )
                    }

                    if (approvedHospitalsList.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Slate100),
                                colors = CardDefaults.cardColors(containerColor = AppWhite)
                            ) {
                                Text(
                                    text = locManager.translate("No approved hospitals yet."),
                                    fontSize = 12.sp,
                                    color = Slate500,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(approvedHospitalsList) { hosp ->
                            val linkedDocCount = doctors.count { it.assignedHospitalEmail == hosp.email || it.hospitalName.equals(hosp.name, ignoreCase = true) }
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
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(Blue50),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Default.LocalHospital, contentDescription = null, tint = Blue600, modifier = Modifier.size(20.dp))
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(hosp.name, fontWeight = FontWeight.Bold, color = Slate900, fontSize = 14.sp)
                                                Text("${locManager.translate(hosp.hospitalType ?: "General Hospital")} • ${hosp.city ?: ""}", fontSize = 11.sp, color = Slate500)
                                            }
                                        }
                                        Surface(
                                            color = Blue50,
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text(
                                                text = "$linkedDocCount ${locManager.translate("Doctors")}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Blue600,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("${locManager.translate("Email")}: ${hosp.email}", fontSize = 11.sp, color = Slate600)
                                    if (!hosp.licenseNumber.isNullOrEmpty()) {
                                        Text("${locManager.translate("License Number")}: ${hosp.licenseNumber}", fontSize = 11.sp, color = Slate500)
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = {
                                                userEmailToChangePassword = hosp.email
                                                userNameToChangePassword = hosp.name
                                            }
                                        ) {
                                            Icon(Icons.Default.Lock, contentDescription = null, tint = Blue600, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(locManager.translate("Password"), fontSize = 11.sp, color = Blue600)
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        TextButton(
                                            onClick = { viewModel.deleteUser(hosp.email) }
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = null, tint = RedText, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(locManager.translate("Delete"), fontSize = 11.sp, color = RedText)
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
                                        stringResource(R.string.str_no_authorized_clinic_111).tr(),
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
                                                text = "${filterAllotments.size} Patients Bound",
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
                                                Text(stringResource(R.string.str_resume_service_112).tr(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AppWhite)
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
                                                 Text(stringResource(R.string.str_stop_license_113).tr(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AppWhite)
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
                                            Text(stringResource(R.string.str_change_pw_114).tr(), fontSize = 10.sp, color = Blue800, fontWeight = FontWeight.Bold)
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
                                            Text(stringResource(R.string.str_remove_115).tr(), fontSize = 10.sp, color = Slate700, fontWeight = FontWeight.Bold)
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
                                        text = stringResource(R.string.str_no_clinic_patients_r_214).tr(),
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
                                            Text(stringResource(R.string.str_change_password_116).tr(), fontSize = 10.sp, color = Blue800, fontWeight = FontWeight.Bold)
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
                                            Text(stringResource(R.string.str_remove_patient_117).tr(), fontSize = 10.sp, color = Slate700, fontWeight = FontWeight.Bold)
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
                                        text = stringResource(R.string.str_no_doctors_enrolled_215).tr(),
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
                                    Text(stringResource(R.string.str_clinic_access_keys, doc.email).tr(), fontSize = 11.sp, color = Slate500)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Direct Bound Patients (${allotted.size}):",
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
                                        text = stringResource(R.string.str_no_callback_or_email_216).tr(),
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
                                                text = "Clinician: ${req.doctorEmail}",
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
                                        text = stringResource(R.string.str_request_description_217).tr(),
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
                                                Text(stringResource(R.string.str_mark_resolved_118).tr(), fontSize = 10.sp, color = AppWhite, fontWeight = FontWeight.Bold)
                                            }
                                            
                                            Button(
                                                onClick = { viewModel.deleteAdminRequest(req.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Slate100),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .height(36.dp)
                                                    .testTag("delete_support_${req.id}")
                                            ) {
                                                Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete".tr(), tint = Slate500, modifier = Modifier.size(16.dp))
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
                                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete".tr(), tint = Slate500, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(stringResource(R.string.str_remove_call_email_re_119).tr(), fontSize = 10.sp, color = Slate700, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "EXPORT" -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = AppWhite),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Blue600.copy(alpha = 0.2f)),
                            modifier = Modifier.fillMaxWidth().testTag("export_overview_card")
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .background(Blue600.copy(alpha = 0.1f), RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(imageVector = Icons.Default.CloudDownload, contentDescription = null, tint = Blue600)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = locManager.translate("Cloud Firestore & ZIP Export Engine"),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Slate900
                                        )
                                        Text(
                                            text = locManager.translate("Hospital → Doctor → Patient Hierarchical Archive"),
                                            fontSize = 11.sp,
                                            color = Slate500
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(GreenBg, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = GreenBorder, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = locManager.translate("11:00 PM Nightly Archive Active • Admin-Only Cloud Sync • Free-Tier Safe"),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = GreenBorder
                                    )
                                }
                            }
                        }
                    }

                    // Hierarchy Selection
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = AppWhite),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Slate100),
                            modifier = Modifier.fillMaxWidth().testTag("export_filter_card")
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = locManager.translate("1. Select Hierarchy Filters"),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Slate800
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                var hospitalDropdownExpanded by remember { mutableStateOf(false) }
                                var doctorDropdownExpanded by remember { mutableStateOf(false) }
                                var patientDropdownExpanded by remember { mutableStateOf(false) }

                                val selectedHospitalObj = remember(approvedHospitalsList, exportHospitalFilter) {
                                    approvedHospitalsList.find { it.email.equals(exportHospitalFilter, ignoreCase = true) }
                                }
                                val selectedHospitalDisplay = if (exportHospitalFilter == "ALL") {
                                    locManager.translate("All Hospitals") + " (${approvedHospitalsList.size})"
                                } else {
                                    selectedHospitalObj?.hospitalName?.ifEmpty { selectedHospitalObj.name } ?: exportHospitalFilter
                                }

                                // 1. Hospital Selector Dropdown
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = locManager.translate("Hospital Network"),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Slate700
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { hospitalDropdownExpanded = true }
                                                .testTag("export_hospital_dropdown_trigger"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = Slate50,
                                            border = BorderStroke(1.dp, if (hospitalDropdownExpanded) Blue600 else Slate200)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.LocalHospital,
                                                        contentDescription = null,
                                                        tint = Blue600,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Column {
                                                        Text(
                                                            text = selectedHospitalDisplay,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Slate900,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = if (exportHospitalFilter == "ALL") "Export all hospitals" else (selectedHospitalObj?.email ?: exportHospitalFilter),
                                                            fontSize = 10.sp,
                                                            color = Slate500,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                Icon(
                                                    imageVector = if (hospitalDropdownExpanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                                    contentDescription = null,
                                                    tint = Slate600
                                                )
                                            }
                                        }

                                        DropdownMenu(
                                            expanded = hospitalDropdownExpanded,
                                            onDismissRequest = { hospitalDropdownExpanded = false },
                                            modifier = Modifier
                                                .fillMaxWidth(0.9f)
                                                .background(AppWhite)
                                        ) {
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(
                                                            text = locManager.translate("All Hospitals") + " (${approvedHospitalsList.size})",
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 13.sp,
                                                            color = if (exportHospitalFilter == "ALL") Blue600 else Slate900
                                                        )
                                                        Text(
                                                            text = "Include all approved hospitals",
                                                            fontSize = 10.sp,
                                                            color = Slate500
                                                        )
                                                    }
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Apartment,
                                                        contentDescription = null,
                                                        tint = if (exportHospitalFilter == "ALL") Blue600 else Slate400
                                                    )
                                                },
                                                trailingIcon = {
                                                    if (exportHospitalFilter == "ALL") {
                                                        Icon(Icons.Default.Check, contentDescription = null, tint = Blue600, modifier = Modifier.size(16.dp))
                                                    }
                                                },
                                                onClick = {
                                                    exportHospitalFilter = "ALL"
                                                    exportDoctorFilter = "ALL"
                                                    exportPatientFilter = "ALL"
                                                    hospitalDropdownExpanded = false
                                                }
                                            )

                                            HorizontalDivider(color = Slate100)

                                            approvedHospitalsList.forEach { hosp ->
                                                val isSelected = exportHospitalFilter.equals(hosp.email, ignoreCase = true)
                                                DropdownMenuItem(
                                                    text = {
                                                        Column {
                                                            Text(
                                                                text = hosp.hospitalName.ifEmpty { hosp.name },
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 13.sp,
                                                                color = if (isSelected) Blue600 else Slate900
                                                            )
                                                            Text(
                                                                text = "${hosp.hospitalType ?: "Hospital"} • ${hosp.email}",
                                                                fontSize = 10.sp,
                                                                color = Slate500
                                                            )
                                                        }
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Default.LocalHospital,
                                                            contentDescription = null,
                                                            tint = if (isSelected) Blue600 else Slate400
                                                        )
                                                    },
                                                    trailingIcon = {
                                                        if (isSelected) {
                                                            Icon(Icons.Default.Check, contentDescription = null, tint = Blue600, modifier = Modifier.size(16.dp))
                                                        }
                                                    },
                                                    onClick = {
                                                        exportHospitalFilter = hosp.email
                                                        exportDoctorFilter = "ALL"
                                                        exportPatientFilter = "ALL"
                                                        hospitalDropdownExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // 2. Doctor Selector Dropdown
                                val filteredDoctors = remember(doctors, exportHospitalFilter) {
                                    if (exportHospitalFilter == "ALL") doctors
                                    else doctors.filter { it.assignedHospitalEmail.equals(exportHospitalFilter, ignoreCase = true) }
                                }
                                val selectedDoctorObj = remember(filteredDoctors, exportDoctorFilter) {
                                    filteredDoctors.find { it.email.equals(exportDoctorFilter, ignoreCase = true) }
                                }
                                val selectedDoctorDisplay = if (exportDoctorFilter == "ALL") {
                                    locManager.translate("All Doctors") + " (${filteredDoctors.size})"
                                } else {
                                    selectedDoctorObj?.name ?: exportDoctorFilter
                                }

                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = locManager.translate("Supervising Doctor"),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Slate700
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { doctorDropdownExpanded = true }
                                                .testTag("export_doctor_dropdown_trigger"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = Slate50,
                                            border = BorderStroke(1.dp, if (doctorDropdownExpanded) Blue600 else Slate200)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.MedicalServices,
                                                        contentDescription = null,
                                                        tint = GreenBorder,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Column {
                                                        Text(
                                                            text = selectedDoctorDisplay,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Slate900,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = if (exportDoctorFilter == "ALL") "All doctors in selected hospital" else (selectedDoctorObj?.clinicSpecialty?.ifEmpty { selectedDoctorObj.email } ?: exportDoctorFilter),
                                                            fontSize = 10.sp,
                                                            color = Slate500,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                Icon(
                                                    imageVector = if (doctorDropdownExpanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                                    contentDescription = null,
                                                    tint = Slate600
                                                )
                                            }
                                        }

                                        DropdownMenu(
                                            expanded = doctorDropdownExpanded,
                                            onDismissRequest = { doctorDropdownExpanded = false },
                                            modifier = Modifier
                                                .fillMaxWidth(0.9f)
                                                .background(AppWhite)
                                        ) {
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(
                                                            text = locManager.translate("All Doctors") + " (${filteredDoctors.size})",
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 13.sp,
                                                            color = if (exportDoctorFilter == "ALL") Blue600 else Slate900
                                                        )
                                                        Text(
                                                            text = "Include all doctors under current hospital filter",
                                                            fontSize = 10.sp,
                                                            color = Slate500
                                                        )
                                                    }
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Groups,
                                                        contentDescription = null,
                                                        tint = if (exportDoctorFilter == "ALL") Blue600 else Slate400
                                                    )
                                                },
                                                trailingIcon = {
                                                    if (exportDoctorFilter == "ALL") {
                                                        Icon(Icons.Default.Check, contentDescription = null, tint = Blue600, modifier = Modifier.size(16.dp))
                                                    }
                                                },
                                                onClick = {
                                                    exportDoctorFilter = "ALL"
                                                    exportPatientFilter = "ALL"
                                                    doctorDropdownExpanded = false
                                                }
                                            )

                                            HorizontalDivider(color = Slate100)

                                            if (filteredDoctors.isEmpty()) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = "No doctors registered for this hospital",
                                                            fontSize = 12.sp,
                                                            color = Slate400
                                                        )
                                                    },
                                                    onClick = { doctorDropdownExpanded = false }
                                                )
                                            } else {
                                                filteredDoctors.forEach { doc ->
                                                    val isSelected = exportDoctorFilter.equals(doc.email, ignoreCase = true)
                                                    DropdownMenuItem(
                                                        text = {
                                                            Column {
                                                                Text(
                                                                    text = doc.name,
                                                                    fontWeight = FontWeight.Bold,
                                                                    fontSize = 13.sp,
                                                                    color = if (isSelected) Blue600 else Slate900
                                                                )
                                                                Text(
                                                                    text = "${doc.clinicSpecialty.ifEmpty { "Doctor" }} • ${doc.hospitalName.ifEmpty { doc.assignedHospitalEmail }}",
                                                                    fontSize = 10.sp,
                                                                    color = Slate500
                                                                )
                                                            }
                                                        },
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Default.MedicalServices,
                                                                contentDescription = null,
                                                                tint = if (isSelected) GreenBorder else Slate400
                                                            )
                                                        },
                                                        trailingIcon = {
                                                            if (isSelected) {
                                                                Icon(Icons.Default.Check, contentDescription = null, tint = Blue600, modifier = Modifier.size(16.dp))
                                                            }
                                                        },
                                                        onClick = {
                                                            exportDoctorFilter = doc.email
                                                            exportPatientFilter = "ALL"
                                                            doctorDropdownExpanded = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // 3. Patient Selector Dropdown
                                val filteredPatients = remember(patients, exportDoctorFilter, exportHospitalFilter) {
                                    patients.filter { p ->
                                        val matchHosp = exportHospitalFilter == "ALL" || p.assignedHospitalEmail.equals(exportHospitalFilter, ignoreCase = true)
                                        val matchDoc = exportDoctorFilter == "ALL" || p.connectedDoctorEmail.equals(exportDoctorFilter, ignoreCase = true)
                                        matchHosp && matchDoc
                                    }
                                }
                                val selectedPatientObj = remember(filteredPatients, exportPatientFilter) {
                                    filteredPatients.find { it.email.equals(exportPatientFilter, ignoreCase = true) }
                                }
                                val selectedPatientDisplay = if (exportPatientFilter == "ALL") {
                                    locManager.translate("All Patients") + " (${filteredPatients.size})"
                                } else {
                                    selectedPatientObj?.name ?: exportPatientFilter
                                }

                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "${locManager.translate("Target Patient")} (${filteredPatients.size} matched)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Slate700
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { patientDropdownExpanded = true }
                                                .testTag("export_patient_dropdown_trigger"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = Slate50,
                                            border = BorderStroke(1.dp, if (patientDropdownExpanded) Blue600 else Slate200)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Person,
                                                        contentDescription = null,
                                                        tint = Blue600,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Column {
                                                        Text(
                                                            text = selectedPatientDisplay,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Slate900,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = if (exportPatientFilter == "ALL") "All patients connected to this doctor" else ("ID: ${selectedPatientObj?.patientId ?: "-"} • ${selectedPatientObj?.email ?: exportPatientFilter}"),
                                                            fontSize = 10.sp,
                                                            color = Slate500,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                Icon(
                                                    imageVector = if (patientDropdownExpanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                                    contentDescription = null,
                                                    tint = Slate600
                                                )
                                            }
                                        }

                                        DropdownMenu(
                                            expanded = patientDropdownExpanded,
                                            onDismissRequest = { patientDropdownExpanded = false },
                                            modifier = Modifier
                                                .fillMaxWidth(0.9f)
                                                .background(AppWhite)
                                        ) {
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(
                                                            text = locManager.translate("All Patients") + " (${filteredPatients.size})",
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 13.sp,
                                                            color = if (exportPatientFilter == "ALL") Blue600 else Slate900
                                                        )
                                                        Text(
                                                            text = "Include all matched patients",
                                                            fontSize = 10.sp,
                                                            color = Slate500
                                                        )
                                                    }
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Group,
                                                        contentDescription = null,
                                                        tint = if (exportPatientFilter == "ALL") Blue600 else Slate400
                                                    )
                                                },
                                                trailingIcon = {
                                                    if (exportPatientFilter == "ALL") {
                                                        Icon(Icons.Default.Check, contentDescription = null, tint = Blue600, modifier = Modifier.size(16.dp))
                                                    }
                                                },
                                                onClick = {
                                                    exportPatientFilter = "ALL"
                                                    patientDropdownExpanded = false
                                                }
                                            )

                                            HorizontalDivider(color = Slate100)

                                            if (filteredPatients.isEmpty()) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = "No patients connected to selected doctor",
                                                            fontSize = 12.sp,
                                                            color = Slate400
                                                        )
                                                    },
                                                    onClick = { patientDropdownExpanded = false }
                                                )
                                            } else {
                                                filteredPatients.forEach { pat ->
                                                    val isSelected = exportPatientFilter.equals(pat.email, ignoreCase = true)
                                                    DropdownMenuItem(
                                                        text = {
                                                            Column {
                                                                Text(
                                                                    text = pat.name,
                                                                    fontWeight = FontWeight.Bold,
                                                                    fontSize = 13.sp,
                                                                    color = if (isSelected) Blue600 else Slate900
                                                                )
                                                                Text(
                                                                    text = "ID: ${pat.patientId} • Age: ${pat.age} • ${pat.gender} • ${pat.email}",
                                                                    fontSize = 10.sp,
                                                                    color = Slate500
                                                                )
                                                            }
                                                        },
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Default.Person,
                                                                contentDescription = null,
                                                                tint = if (isSelected) Blue600 else Slate400
                                                            )
                                                        },
                                                        trailingIcon = {
                                                            if (isSelected) {
                                                                Icon(Icons.Default.Check, contentDescription = null, tint = Blue600, modifier = Modifier.size(16.dp))
                                                            }
                                                        },
                                                        onClick = {
                                                            exportPatientFilter = pat.email
                                                            patientDropdownExpanded = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Active hierarchy path breadcrumb
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Blue50, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AccountTree,
                                            contentDescription = null,
                                            tint = Blue600,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${if (exportHospitalFilter == "ALL") "All Hospitals" else (selectedHospitalObj?.hospitalName ?: "Hospital")} → ${if (exportDoctorFilter == "ALL") "All Doctors" else (selectedDoctorObj?.name ?: "Doctor")} → ${if (exportPatientFilter == "ALL") "All Patients" else (selectedPatientObj?.name ?: "Patient")}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Blue800,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (exportHospitalFilter != "ALL" || exportDoctorFilter != "ALL" || exportPatientFilter != "ALL") {
                                        Text(
                                            text = "Reset",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Blue600,
                                            modifier = Modifier
                                                .clickable {
                                                    exportHospitalFilter = "ALL"
                                                    exportDoctorFilter = "ALL"
                                                    exportPatientFilter = "ALL"
                                                }
                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Date Range Selection
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = AppWhite),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Slate100),
                            modifier = Modifier.fillMaxWidth().testTag("export_date_card")
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = locManager.translate("2. Choose Date Range (YYYY-MM-DD)"),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Slate800
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = exportStartDate,
                                        onValueChange = { exportStartDate = it },
                                        label = { Text(locManager.translate("Start Date"), fontSize = 10.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("export_start_date_input"),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    OutlinedTextField(
                                        value = exportEndDate,
                                        onValueChange = { exportEndDate = it },
                                        label = { Text(locManager.translate("End Date"), fontSize = 10.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("export_end_date_input"),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Quick presets
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                                    val todayStr = sdf.format(Date())

                                    SuggestionChip(
                                        onClick = {
                                            exportStartDate = todayStr
                                            exportEndDate = todayStr
                                        },
                                        label = { Text(locManager.translate("Today"), fontSize = 10.sp) }
                                    )
                                    SuggestionChip(
                                        onClick = {
                                            val c = Calendar.getInstance()
                                            c.add(Calendar.DAY_OF_YEAR, -7)
                                            exportStartDate = sdf.format(c.time)
                                            exportEndDate = todayStr
                                        },
                                        label = { Text(locManager.translate("Past 7 Days"), fontSize = 10.sp) }
                                    )
                                    SuggestionChip(
                                        onClick = {
                                            val c = Calendar.getInstance()
                                            c.add(Calendar.DAY_OF_YEAR, -30)
                                            exportStartDate = sdf.format(c.time)
                                            exportEndDate = todayStr
                                        },
                                        label = { Text(locManager.translate("Past 30 Days"), fontSize = 10.sp) }
                                    )
                                    SuggestionChip(
                                        onClick = {
                                            val c = Calendar.getInstance()
                                            c.set(Calendar.DAY_OF_MONTH, 1)
                                            exportStartDate = sdf.format(c.time)
                                            exportEndDate = todayStr
                                        },
                                        label = { Text(locManager.translate("This Month"), fontSize = 10.sp) }
                                    )
                                }
                            }
                        }
                    }

                    // Status and Progress Message Box
                    if (exportProgressMsg != null || syncStatusMessage != null) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Blue600.copy(alpha = 0.08f)),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Blue600.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isExporting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = Blue600
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    } else {
                                        Icon(imageVector = Icons.Default.Info, contentDescription = null, tint = Blue600, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Text(
                                        text = exportProgressMsg ?: syncStatusMessage ?: "",
                                        fontSize = 11.sp,
                                        color = Slate800,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    // Download and Action Buttons
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    if (isExporting) return@Button
                                    isExporting = true
                                    exportProgressMsg = "Preparing export archive..."
                                    syncStatusMessage = null
                                    FirestoreArchiveManager.exportDateRangeZip(
                                        context = context,
                                        hospitalEmail = if (exportHospitalFilter == "ALL") null else exportHospitalFilter,
                                        doctorEmail = if (exportDoctorFilter == "ALL") null else exportDoctorFilter,
                                        patientEmail = if (exportPatientFilter == "ALL") null else exportPatientFilter,
                                        startDate = exportStartDate.trim(),
                                        endDate = exportEndDate.trim(),
                                        onProgress = { msg ->
                                            exportProgressMsg = msg
                                        },
                                        onComplete = { zipFile, error ->
                                            isExporting = false
                                            if (zipFile != null) {
                                                exportProgressMsg = null
                                                syncStatusMessage = "ZIP Archive ready: ${zipFile.name}"
                                                FirestoreArchiveManager.shareZipFile(context, zipFile)
                                            } else {
                                                exportProgressMsg = null
                                                syncStatusMessage = "Export Error: ${error ?: "Unknown error"}"
                                            }
                                        }
                                    )
                                },
                                enabled = !isExporting,
                                colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("download_zip_button")
                            ) {
                                Icon(imageVector = Icons.Default.FolderZip, contentDescription = null, tint = AppWhite, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = locManager.translate("Download Date-Range ZIP Archive (.zip)"),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppWhite
                                )
                            }

                            // Secondary Action: Full 3-Tier Hierarchy Sync (Hospitals -> Doctors -> Patients -> Records) - Admin Only
                            Button(
                                onClick = {
                                    syncStatusMessage = "Purging legacy root collections and syncing full 3-Tier Hierarchy to Cloud Firestore..."
                                    FirestoreArchiveManager.syncFullHierarchy(
                                        onProgress = { progress ->
                                            syncStatusMessage = progress
                                        },
                                        onComplete = { success, msg ->
                                            syncStatusMessage = msg
                                        },
                                        callerRole = "ADMIN"
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("manual_firestore_sync_button")
                            ) {
                                Icon(imageVector = Icons.Default.CloudSync, contentDescription = null, tint = AppWhite, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = locManager.translate("Purge Legacy Root & Sync 3-Tier Hierarchy (Admin)"),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppWhite
                                )
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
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
                Text(stringResource(R.string.str_close_chat_room_120).tr(), fontWeight = FontWeight.SemiBold)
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
                            text = stringResource(R.string.str_secure_consultation_218).tr(), 
                            fontSize = 10.sp, 
                            color = Slate400,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                
                IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close, 
                        contentDescription = "Close".tr(), 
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
                                        stringResource(R.string.str_no_messages_yet_nsend_a_message_to_s).tr(),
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
                        placeholder = { Text(stringResource(R.string.str_type_message_121).tr(), fontSize = 13.sp, color = Slate400) },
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
                            contentDescription = "Send Message".tr(), 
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
@Composable
fun VideoCallScreen(
    session: CallSession,
    role: String,
    viewModel: AppViewModel,
    onDecline: () -> Unit,
    onAccept: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val locManager = LocalLocalizationManager.current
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
                Text(locManager.translate("Active Session"), color = AppWhite, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(locManager.translate("Video Workspace is Ready"), color = Slate400, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(48.dp))
                Button(
                    onClick = onDecline,
                    colors = ButtonDefaults.buttonColors(containerColor = RedBorder),
                    modifier = Modifier.size(76.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    elevation = ButtonDefaults.buttonElevation(8.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "End Session".tr(), tint = AppWhite, modifier = Modifier.size(36.dp))
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(locManager.translate("End Session"), color = AppWhite, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        } else if (session.status == "BUSY") {
            // Doctor is engaged in another active consultation
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .clip(CircleShape)
                        .background(YellowBorder.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(YellowBorder),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhoneMissed,
                            contentDescription = "Doctor Busy".tr(),
                            tint = AppWhite,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                Text(
                    text = locManager.translate("Doctor is Currently Busy"),
                    fontSize = 24.sp,
                    color = AppWhite,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = locManager.translate("Doctor is currently in another consultation. Please try again in a few minutes or send a message in the chat."),
                    fontSize = 15.sp,
                    color = Slate400,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(48.dp))

                Button(
                    onClick = onDecline,
                    colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(50.dp)
                        .testTag("dismiss_busy_call_button")
                ) {
                    Text(
                        locManager.translate("Close"),
                        color = AppWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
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
                
                val callTitleRaw = if (role == session.requestedBy) "Calling..." else "Incoming Video Call"
                Text(
                    text = locManager.translate(callTitleRaw),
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
                            Text(locManager.translate("Accept"), color = AppWhite, fontSize = 15.sp, fontWeight = FontWeight.Medium)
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
                        Text(locManager.translate(if (role == session.requestedBy) "Cancel" else "Decline"), color = AppWhite, fontSize = 15.sp, fontWeight = FontWeight.Medium)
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
    val locManager = LocalLocalizationManager.current
    val m = seconds / 60
    val s = seconds % 60
    val minsStr = locManager.translate("mins")
    val secsStr = locManager.translate("secs")
    return if (m > 0) {
        "$m $minsStr $s $secsStr"
    } else {
        "$s $secsStr"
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
                    text = "Patient Profile Details".tr(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Slate900
                )
                if (canEdit) {
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit Profile".tr(), tint = Blue600)
                    }
                }
            }

            // Basic Information
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Basic Information".tr(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Blue600)
                ProfileItemRow(Icons.Default.Person, "Name", patient.name)
                ProfileItemRow(Icons.Default.Cake, "Age", "${patient.age} years")
                ProfileItemRow(Icons.Default.Wc, "Gender", patient.gender)
                ProfileItemRow(Icons.Default.LocationOn, "City", patient.city ?: "Not Set")
                ProfileItemRow(Icons.Default.Email, "Contact Information", patient.email)
            }
            HorizontalDivider(color = Slate100)

            // Body Metrics Information
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Body Metrics".tr(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Blue600)
                ProfileItemRow(Icons.Default.Height, "Height", if (patient.heightCm > 0f) "${patient.heightCm} cm" else "Not Set")
                ProfileItemRow(Icons.Default.MonitorWeight, "Weight", if (patient.weightKg > 0f) "${patient.weightKg} kg" else "Not Set")
                ProfileItemRow(Icons.Default.Calculate, "BMI", if (bmi > 0f) String.format(java.util.Locale.US, "%.1f (%s)", bmi, bmiCategory) else "Not Set")
            }
            HorizontalDivider(color = Slate100)

            // Dietary Advice based on BMI
            if (bmi > 0f) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Dietary Advice & Notes".tr(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = GreenText)
                    Text(text = dietAdvice, style = MaterialTheme.typography.bodySmall, color = Slate600)
                }
                HorizontalDivider(color = Slate100)
            }

            // Activity Information
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Activity Information".tr(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Blue600)
                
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
                            text = "No activity recorded yet. Enable activity tracking to record steps.".tr(),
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
                Text("Nutrition Information".tr(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = GreenText)
                ProfileItemRow(Icons.Default.Restaurant, "Total Meals Logged", "${patient.mealsLoggedCount} meals")
                ProfileItemRow(Icons.Default.Fastfood, "Total Calories Consumed", "${patient.caloriesConsumed} kcal")
                ProfileItemRow(Icons.Default.LocalDrink, "Total Water Intake", "${patient.waterIntakeMl} ml")
            }
            HorizontalDivider(color = Slate100)

            // Medical Information
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Medical Information".tr(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RedText)
                ProfileItemRow(Icons.Default.Event, "Appointments", "${patient.appointmentsCount}")
                ProfileItemRow(Icons.Default.Medication, "Prescriptions", "${patient.prescriptionsCount}")
                ProfileItemRow(Icons.Default.History, "Consultation History", patient.consultationHistoryStr.ifEmpty { "None" })
            }

            if (canEdit) {
                HorizontalDivider(color = Slate100)
                ProfileLanguageCard()
            }
        }
    }

    if (showEditDialog) {
        var inputHeight by remember { mutableStateOf(if (patient.heightCm > 0f) patient.heightCm.toString() else "") }
        var inputWeight by remember { mutableStateOf(if (patient.weightKg > 0f) patient.weightKg.toString() else "") }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Body Metrics".tr(), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = inputHeight,
                        onValueChange = { inputHeight = it },
                        label = { Text("Height (cm)".tr()) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = inputWeight,
                        onValueChange = { inputWeight = it },
                        label = { Text("Weight (kg)".tr()) },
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
                    Text("Save".tr())
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel".tr(), color = Slate500)
                }
            }
        )
    }
}

@Composable
fun ProfileItemRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    val locManager = LocalLocalizationManager.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = label, tint = Slate500, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = locManager.translate(label), fontSize = 12.sp, color = Slate600)
        }
        Text(text = value.tr(), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate900)
    }
}

@Composable
fun PatientActivityTracker(user: User, viewModel: AppViewModel) {
    val context = LocalContext.current
    val locManager = LocalLocalizationManager.current
    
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
                    text = locManager.translate("Live Activity Tracking"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Slate900
                )
            }
            
            if (isActive) {
                val liveTotalSecs = walkingSeconds + sittingSeconds + standingSeconds + joggingSeconds
                val liveMet = if (liveTotalSecs > 0) {
                    ((sittingSeconds * 1.3) + (standingSeconds * 1.8) + (walkingSeconds * 3.5) + (joggingSeconds * 7.5)) / liveTotalSecs
                } else 1.3
                val liveMetMins = liveMet * (liveTotalSecs / 60.0)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${locManager.translate("Status")}: ${locManager.translate(currentActivity)}", color = AccentTeal, fontWeight = FontWeight.Bold)
                        Text("${locManager.translate("Steps")}: $sessionSteps", fontSize = 14.sp)
                        Text("${locManager.translate("Walking")}: ${formatSecsToString(walkingSeconds)} | ${locManager.translate("Jogging")}: ${formatSecsToString(joggingSeconds)}", fontSize = 12.sp, color = Slate600)
                        Text("${locManager.translate("Sitting")}: ${formatSecsToString(sittingSeconds)} | ${locManager.translate("Standing")}: ${formatSecsToString(standingSeconds)}", fontSize = 12.sp, color = Slate600)
                        Text(
                            text = "METs: ${String.format(java.util.Locale.US, "%.1f", liveMet)} (${com.example.data.model.MetCalculator.getIntensityCategory(liveMet)}) • ${String.format(java.util.Locale.US, "%.0f", liveMetMins)} MET-mins",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Blue600,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    if (isPaused) {
                        Button(onClick = { 
                            val intent = android.content.Intent(context, com.example.service.ActivityTrackingService::class.java).apply {
                                action = com.example.service.ActivityTrackingService.ACTION_RESUME
                            }
                            context.startService(intent)
                        }, colors = ButtonDefaults.buttonColors(containerColor = GreenText)) { Text(locManager.translate("Resume")) }
                    } else {
                        Button(onClick = { 
                            val intent = android.content.Intent(context, com.example.service.ActivityTrackingService::class.java).apply {
                                action = com.example.service.ActivityTrackingService.ACTION_PAUSE
                            }
                            context.startService(intent)
                        }, colors = ButtonDefaults.buttonColors(containerColor = YellowBorder)) { Text(locManager.translate("Pause")) }
                    }
                }
                Button(
                    onClick = {
                        val session = com.example.data.model.ActivitySession(
                            patientEmail = user.email,
                            steps = sessionSteps,
                            walkingTimeSeconds = walkingSeconds,
                            sittingTimeSeconds = sittingSeconds,
                            standingTimeSeconds = standingSeconds,
                            joggingTimeSeconds = joggingSeconds,
                            distanceKm = sessionSteps * 0.0008,
                            caloriesBurned = runningCalories,
                            timestamp = System.currentTimeMillis()
                        )
                        viewModel.saveActivitySession(session)
                        
                        val updatedUser = user.copy(
                            dailySteps = user.dailySteps + sessionSteps,
                            walkingTimeSeconds = user.walkingTimeSeconds + walkingSeconds,
                            sittingTimeSeconds = user.sittingTimeSeconds + sittingSeconds,
                            standingTimeSeconds = user.standingTimeSeconds + standingSeconds,
                            joggingTimeSeconds = user.joggingTimeSeconds + joggingSeconds,
                            distanceKm = user.distanceKm + (sessionSteps * 0.0008),
                            activityCalories = user.activityCalories + runningCalories,
                            lastUpdatedTime = System.currentTimeMillis()
                        )
                        viewModel.updateUser(updatedUser)
                        
                        val intent = android.content.Intent(context, com.example.service.ActivityTrackingService::class.java).apply {
                            action = com.example.service.ActivityTrackingService.ACTION_STOP
                        }
                        context.startService(intent)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = RedText)
                ) {
                    Text(locManager.translate("Stop & Save Workout"))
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
                    Text(locManager.translate("Start Tracking Session"))
                }
            }
        }
    }
}

@Composable
fun LogCustomActivityCard(user: User, viewModel: AppViewModel) {
    val locManager = LocalLocalizationManager.current
    val context = LocalContext.current

    val calculatedMet = com.example.data.model.MetCalculator.getTodayMetValue(user)
    val metMinutes = com.example.data.model.MetCalculator.getTodayMetMinutes(user)
    val intensityCategory = com.example.data.model.MetCalculator.getTodayMetCategory(user)
    val calories = user.activityCalories
    val steps = user.dailySteps
    val distanceKm = user.distanceKm

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AppWhite),
        border = BorderStroke(1.dp, Slate100)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Default.FitnessCenter, contentDescription = null, tint = Blue600, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = locManager.translate("Calculated Patient Activity METs"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Slate900
                    )
                    Text(
                        text = locManager.translate("Automatic MET value calculated directly from your movement & activity logs"),
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate600
                    )
                }
            }

            // High-visibility MET Metric Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        calculatedMet < 1.6 -> Color(0xFFF1F5F9)
                        calculatedMet < 3.0 -> Color(0xFFE0F2FE)
                        calculatedMet < 6.0 -> Color(0xFFEFF6FF)
                        else -> Color(0xFFFEF3C7)
                    }
                ),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, when {
                    calculatedMet < 1.6 -> Color(0xFFCBD5E1)
                    calculatedMet < 3.0 -> Color(0xFFBAE6FD)
                    calculatedMet < 6.0 -> Color(0xFFBFDBFE)
                    else -> Color(0xFFFDE68A)
                })
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(locManager.translate("Today's Activity MET"), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Slate600)
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = String.format(java.util.Locale.US, "%.1f", calculatedMet),
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = when {
                                        calculatedMet < 1.6 -> Slate700
                                        calculatedMet < 3.0 -> Color(0xFF0369A1)
                                        calculatedMet < 6.0 -> Blue600
                                        else -> Color(0xFFD97706)
                                    }
                                )
                                Text("METs".tr(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Slate700, modifier = Modifier.padding(bottom = 3.dp))
                            }
                        }

                        Surface(
                            color = when {
                                calculatedMet < 1.6 -> Slate200
                                calculatedMet < 3.0 -> Color(0xFFBAE6FD)
                                calculatedMet < 6.0 -> Blue100
                                else -> Color(0xFFFDE68A)
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = intensityCategory,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    calculatedMet < 1.6 -> Slate800
                                    calculatedMet < 3.0 -> Color(0xFF0369A1)
                                    calculatedMet < 6.0 -> Blue800
                                    else -> Color(0xFFB45309)
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = Slate200.copy(alpha = 0.6f))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(locManager.translate("Total Energy Output"), fontSize = 11.sp, color = Slate600)
                            Text(String.format(java.util.Locale.US, "%.0f %s", metMinutes, locManager.translate("MET-mins")), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Slate900)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(locManager.translate("Calories Burned"), fontSize = 11.sp, color = Slate600)
                            Text("$calories ${locManager.translate("kcal")}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = GreenText)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(locManager.translate("Distance"), fontSize = 11.sp, color = Slate600)
                            Text(String.format(java.util.Locale.US, "%.2f %s", distanceKm, locManager.translate("km")), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Blue600)
                        }
                    }
                }
            }

            // Real-time Activity Breakdown Grid
            Text(locManager.translate("Today's Tracked Activity Breakdown"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate900)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActivityStatTile(locManager.translate("Steps"), "$steps", Icons.Default.DirectionsWalk, Blue600, Modifier.weight(1f))
                    ActivityStatTile(locManager.translate("Walking"), formatSecsToString(user.walkingTimeSeconds), Icons.Default.DirectionsWalk, AccentTeal, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActivityStatTile(locManager.translate("Jogging/Run"), formatSecsToString(user.joggingTimeSeconds), Icons.Default.DirectionsRun, RedText, Modifier.weight(1f))
                    ActivityStatTile(locManager.translate("Sitting"), formatSecsToString(user.sittingTimeSeconds), Icons.Default.AirlineSeatReclineNormal, Slate600, Modifier.weight(1f))
                }
            }

            Button(
                onClick = {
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
                    android.widget.Toast.makeText(context, "${locManager.translate("Logged today's activity session with")} ${String.format(java.util.Locale.US, "%.1f", calculatedMet)} ${locManager.translate("METs")}!", android.widget.Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(locManager.translate("Snapshot Today's MET Record"), color = AppWhite, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ActivityStatTile(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, iconTint: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, Slate200)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            Column {
                Text(label, fontSize = 11.sp, color = Slate600)
                Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate900)
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun LogBloodSugarCard(user: User, viewModel: AppViewModel) {
    val locManager = LocalLocalizationManager.current
    val context = LocalContext.current

    var beforeMealText by remember { mutableStateOf("") }
    var afterMealText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }

    val beforeMealVal = beforeMealText.toFloatOrNull()
    val afterMealVal = afterMealText.toFloatOrNull()

    fun getFastingStatus(valMgDl: Float): Pair<String, Color> {
        return when {
            valMgDl < 70f -> Pair("Low (<70 mg/dL)", Color(0xFFDC2626))
            valMgDl <= 99f -> Pair("Normal (70-99 mg/dL)", Color(0xFF16A34A))
            valMgDl <= 125f -> Pair("Pre-diabetes (100-125 mg/dL)", Color(0xFFD97706))
            else -> Pair("High / Diabetes (≥126 mg/dL)", Color(0xFFDC2626))
        }
    }

    fun getPostprandialStatus(valMgDl: Float): Pair<String, Color> {
        return when {
            valMgDl < 70f -> Pair("Low (<70 mg/dL)", Color(0xFFDC2626))
            valMgDl < 140f -> Pair("Normal (<140 mg/dL)", Color(0xFF16A34A))
            valMgDl <= 199f -> Pair("Pre-diabetes (140-199 mg/dL)", Color(0xFFD97706))
            else -> Pair("High / Diabetes (≥200 mg/dL)", Color(0xFFDC2626))
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AppWhite),
        border = BorderStroke(1.dp, Slate100)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Default.WaterDrop, contentDescription = null, tint = Color(0xFFE11D48), modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = locManager.translate("Log Blood Sugar Test"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Slate900
                )
            }
            Text(
                text = locManager.translate("Record your Before Meal (Fasting) and After Meal (Postprandial) glucose readings in mg/dL. Your connected doctor will see your trend graph."),
                style = MaterialTheme.typography.bodySmall,
                color = Slate600
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                // Before Meal Input
                Column(modifier = Modifier.weight(1f)) {
                    Text(locManager.translate("Before Meal (mg/dL)"), fontSize = 12.sp, color = Slate700, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = beforeMealText,
                        onValueChange = { beforeMealText = it.filter { c -> c.isDigit() || c == '.' } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        placeholder = { Text("e.g. 95".tr()) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (beforeMealVal != null) {
                        val (status, color) = getFastingStatus(beforeMealVal)
                        Text(status, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color, modifier = Modifier.padding(top = 2.dp))
                    }
                }

                // After Meal Input
                Column(modifier = Modifier.weight(1f)) {
                    Text(locManager.translate("After Meal (mg/dL)"), fontSize = 12.sp, color = Slate700, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = afterMealText,
                        onValueChange = { afterMealText = it.filter { c -> c.isDigit() || c == '.' } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        placeholder = { Text("e.g. 130".tr()) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (afterMealVal != null) {
                        val (status, color) = getPostprandialStatus(afterMealVal)
                        Text(status, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }

            // Optional Notes Input
            Column {
                Text(locManager.translate("Notes / Meal Info (Optional)"), fontSize = 12.sp, color = Slate700, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    singleLine = true,
                    placeholder = { Text("e.g. Breakfast: Oatmeal & green tea".tr()) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Button(
                onClick = {
                    val before = beforeMealText.toFloatOrNull()
                    val after = afterMealText.toFloatOrNull()
                    if (before == null || after == null || before <= 0 || after <= 0) {
                        android.widget.Toast.makeText(context, "Please enter valid blood sugar values for both Before and After meal tests.".tr(), android.widget.Toast.LENGTH_SHORT).show()
                        return@Button
                    }

                    val log = com.example.data.model.BloodSugarLog(
                        patientEmail = user.email,
                        beforeMealMgDl = before,
                        afterMealMgDl = after,
                        notes = notesText.trim(),
                        timestamp = System.currentTimeMillis()
                    )

                    viewModel.saveBloodSugarLog(log)
                    beforeMealText = ""
                    afterMealText = ""
                    notesText = ""
                    android.widget.Toast.makeText(context, "Blood sugar reading saved successfully!".tr(), android.widget.Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp), tint = AppWhite)
                Spacer(modifier = Modifier.width(8.dp))
                Text(locManager.translate("Save Blood Sugar Reading"), color = AppWhite, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun BloodSugarGraphAndHistoryCard(
    logs: List<com.example.data.model.BloodSugarLog>,
    isDoctorView: Boolean = false,
    patientName: String? = null
) {
    val locManager = LocalLocalizationManager.current

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AppWhite),
        border = BorderStroke(1.dp, Slate100)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (isDoctorView && patientName != null) "Blood Sugar History - $patientName" else locManager.translate("Weekly Blood Sugar History"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Slate900
                    )
                    Text(
                        text = locManager.translate("Before Meal (Fasting) vs After Meal Glucose Trends"),
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate500
                    )
                }
                Surface(
                    color = Color(0xFFFFF1F2),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${logs.size} Tests",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE11D48),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (logs.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(90.dp).background(Slate50, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        locManager.translate("No blood sugar logs recorded yet. Log readings above to view weekly trend charts."),
                        color = Slate500,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                val sortedLogs = logs.sortedBy { it.timestamp }
                val avgBefore = sortedLogs.map { it.beforeMealMgDl }.average()
                val avgAfter = sortedLogs.map { it.afterMealMgDl }.average()

                // Summary Numbers Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).padding(end = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(locManager.translate("Avg Fasting"), fontSize = 11.sp, color = Blue600, fontWeight = FontWeight.SemiBold)
                            Text(String.format(java.util.Locale.US, "%.0f %s", avgBefore, locManager.translate("mg/dL")), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E3A8A))
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF7ED)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).padding(start = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(locManager.translate("Avg Post-Meal"), fontSize = 11.sp, color = Color(0xFFEA580C), fontWeight = FontWeight.SemiBold)
                            Text(String.format(java.util.Locale.US, "%.0f %s", avgAfter, locManager.translate("mg/dL")), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9A3412))
                        }
                    }
                }

                // Legend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(10.dp).background(Blue600, CircleShape))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Before Meal".tr(), fontSize = 11.sp, color = Slate700)
                    Spacer(modifier = Modifier.width(16.dp))
                    Box(modifier = Modifier.size(10.dp).background(Color(0xFFEA580C), CircleShape))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("After Meal".tr(), fontSize = 11.sp, color = Slate700)
                }

                // Blood Sugar Trend Canvas Chart
                val displayLogs = sortedLogs.takeLast(8)
                androidx.compose.foundation.Canvas(
                    modifier = Modifier.fillMaxWidth().height(160.dp).padding(vertical = 4.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val paddingLeft = 40f
                    val paddingBottom = 30f
                    val paddingTop = 20f
                    val graphWidth = w - paddingLeft - 20f
                    val graphHeight = h - paddingBottom - paddingTop

                    val maxVal = maxOf(200f, (displayLogs.flatMap { listOf(it.beforeMealMgDl, it.afterMealMgDl) }.maxOrNull() ?: 180f) + 20f)
                    val minVal = 50f

                    // Target Healthy Zone Shading (70 to 140 mg/dL)
                    val targetYTop = paddingTop + graphHeight * (1f - (140f - minVal) / (maxVal - minVal))
                    val targetYBottom = paddingTop + graphHeight * (1f - (70f - minVal) / (maxVal - minVal))
                    drawRect(
                        color = Color(0xFFDCFCE7).copy(alpha = 0.6f),
                        topLeft = Offset(paddingLeft, targetYTop),
                        size = androidx.compose.ui.geometry.Size(graphWidth, targetYBottom - targetYTop)
                    )

                    // Baseline grid lines
                    val stepCount = 3
                    for (i in 0..stepCount) {
                        val y = paddingTop + graphHeight * (1f - i.toFloat() / stepCount)
                        drawLine(
                            color = Color(0xFFE2E8F0),
                            start = Offset(paddingLeft, y),
                            end = Offset(w - 20f, y),
                            strokeWidth = 1f
                        )
                    }

                    if (displayLogs.isNotEmpty()) {
                        val stepX = if (displayLogs.size > 1) graphWidth / (displayLogs.size - 1).toFloat() else graphWidth / 2f

                        val beforePoints: List<Offset> = displayLogs.mapIndexed { idx: Int, log: com.example.data.model.BloodSugarLog ->
                            val x = paddingLeft + (if (displayLogs.size == 1) graphWidth / 2f else idx.toFloat() * stepX)
                            val y = paddingTop + graphHeight * (1f - (log.beforeMealMgDl - minVal) / (maxVal - minVal))
                            Offset(x, y.coerceIn(paddingTop, h - paddingBottom))
                        }

                        val afterPoints: List<Offset> = displayLogs.mapIndexed { idx: Int, log: com.example.data.model.BloodSugarLog ->
                            val x = paddingLeft + (if (displayLogs.size == 1) graphWidth / 2f else idx.toFloat() * stepX)
                            val y = paddingTop + graphHeight * (1f - (log.afterMealMgDl - minVal) / (maxVal - minVal))
                            Offset(x, y.coerceIn(paddingTop, h - paddingBottom))
                        }

                        // Draw Before Meal Line (Blue)
                        if (beforePoints.size > 1) {
                            for (i in 0 until beforePoints.size - 1) {
                                drawLine(
                                    color = Color(0xFF2563EB),
                                    start = beforePoints[i],
                                    end = beforePoints[i + 1],
                                    strokeWidth = 3.dp.toPx()
                                )
                            }
                        }

                        // Draw After Meal Line (Orange)
                        if (afterPoints.size > 1) {
                            for (i in 0 until afterPoints.size - 1) {
                                drawLine(
                                    color = Color(0xFFEA580C),
                                    start = afterPoints[i],
                                    end = afterPoints[i + 1],
                                    strokeWidth = 3.dp.toPx()
                                )
                            }
                        }

                        // Draw Data Circles
                        beforePoints.forEach { pt: Offset ->
                            drawCircle(color = Color.White, radius = 5.dp.toPx(), center = pt)
                            drawCircle(color = Color(0xFF2563EB), radius = 3.dp.toPx(), center = pt)
                        }

                        afterPoints.forEach { pt: Offset ->
                            drawCircle(color = Color.White, radius = 5.dp.toPx(), center = pt)
                            drawCircle(color = Color(0xFFEA580C), radius = 3.dp.toPx(), center = pt)
                        }
                    }
                }

                HorizontalDivider(color = Slate100)

                // Recent History List
                Text(locManager.translate("Blood Sugar Readings History"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate900)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sortedLogs.reversed().take(5).forEach { log ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(log.formattedDate + " - " + log.formattedTime, fontSize = 11.sp, color = Slate500, fontWeight = FontWeight.Medium)
                                    Surface(
                                        color = if (log.afterMealMgDl < 140f && log.beforeMealMgDl < 100f) Color(0xFFDCFCE7) else Color(0xFFFEF3C7),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (log.afterMealMgDl < 140f && log.beforeMealMgDl < 100f) "Normal Zone" else "Elevated",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (log.afterMealMgDl < 140f && log.beforeMealMgDl < 100f) Color(0xFF166534) else Color(0xFF92400E),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${locManager.translate("Fasting")}: ${log.beforeMealMgDl.toInt()} ${locManager.translate("mg/dL")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Blue600)
                                    Text("${locManager.translate("Post-meal")}: ${log.afterMealMgDl.toInt()} ${locManager.translate("mg/dL")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEA580C))
                                }

                                if (log.notes.isNotEmpty()) {
                                    Text("${locManager.translate("Note")}: ${log.notes}", fontSize = 11.sp, color = Slate600, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ResetDailyProgressCard(user: User, viewModel: AppViewModel) {
    val context = LocalContext.current
    val locManager = LocalLocalizationManager.current
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AppWhite),
        border = BorderStroke(1.dp, Slate100)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = locManager.translate("Daily Activity Operations"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Slate900
            )
            Text(
                text = locManager.translate("When your day is complete, click below to log summary session and reset daily counters."),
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
                Text(locManager.translate("Complete & Reset Day"), color = AppWhite, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PatientActivityHistoryView(sessions: List<com.example.data.model.ActivitySession>) {
    val locManager = LocalLocalizationManager.current
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AppWhite),
        border = BorderStroke(1.dp, Slate100)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = locManager.translate("Activity Sessions History"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Slate900
            )
            if (sessions.isEmpty()) {
                Text(
                    text = locManager.translate("No activity data available."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Slate500,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                val totalMetMins = sessions.sumOf { it.metMinutes }
                val avgMet = if (sessions.isNotEmpty()) sessions.map { it.averageMet }.average() else 0.0
                val overallCategory = com.example.data.model.MetCalculator.getIntensityCategory(avgMet)

                // Metabolic Energy Summary Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = locManager.translate("Metabolic Energy Summary (METs)"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Slate900,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Surface(
                                color = when {
                                    avgMet < 3.0 -> Slate200
                                    avgMet < 6.0 -> Blue50
                                    else -> Color(0xFFFEF3C7)
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = overallCategory,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        avgMet < 3.0 -> Slate800
                                        avgMet < 6.0 -> Blue600
                                        else -> Color(0xFFD97706)
                                    },
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(locManager.translate("Avg Activity Intensity"), fontSize = 11.sp, color = Slate500)
                                Text(String.format(java.util.Locale.US, "%.1f %s", avgMet, locManager.translate("METs")), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Slate900)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(locManager.translate("Total MET-Minutes"), fontSize = 11.sp, color = Slate500)
                                Text(String.format(java.util.Locale.US, "%.0f %s", totalMetMins, locManager.translate("MET-mins")), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Blue600)
                            }
                        }

                        val targetMetMins = 500.0
                        val progress = (totalMetMins / targetMetMins).coerceIn(0.0, 1.0).toFloat()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(locManager.translate("Weekly Target (500 MET-mins):"), fontSize = 11.sp, color = Slate600)
                                Text("${(progress * 100).toInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (totalMetMins >= 500) GreenText else Blue600)
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = if (totalMetMins >= 500) GreenText else Blue600,
                                trackColor = Slate200
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = Slate100)

                Text(locManager.translate("Weekly Steps Overview"), style = MaterialTheme.typography.titleSmall, color = Blue600, fontWeight = FontWeight.Bold)
                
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
                                text = "${session.steps}",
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
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "${session.formattedDate} - ${session.formattedTime}", style = MaterialTheme.typography.bodySmall, color = Slate600)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    color = Color(0xFFEFF6FF),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = String.format(java.util.Locale.US, "%.1f %s", session.averageMet, locManager.translate("METs")),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Blue600,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(text = "${session.caloriesBurned} ${locManager.translate("kcal")}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Slate900)
                            }
                        }
                        Text(
                            text = "${session.steps} ${locManager.translate("steps")} | ${String.format(java.util.Locale.US,"%.0f", session.distanceKm * 1000)} ${locManager.translate("meters")} | ${locManager.translate(session.intensityCategory)} (${String.format(java.util.Locale.US, "%.0f", session.metMinutes)} ${locManager.translate("MET-mins")})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${locManager.translate("Walk")}: ${formatSecsToString(session.walkingTimeSeconds)} | ${locManager.translate("Run")}: ${formatSecsToString(session.joggingTimeSeconds)} | ${locManager.translate("Sit")}: ${formatSecsToString(session.sittingTimeSeconds)} | ${locManager.translate("Stand")}: ${formatSecsToString(session.standingTimeSeconds)}",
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
fun PatientProgressAnalyticsCard(
    logs: List<com.example.data.model.FoodLog>,
    sessions: List<com.example.data.model.ActivitySession>,
    user: User?
) {
    val locManager = LocalLocalizationManager.current
    
    // Calculate 6-month / aggregate progress metrics
    val now = System.currentTimeMillis()
    val sixMonthsAgo = now - (180L * 24 * 60 * 60 * 1000L)
    val periodLogs = remember(logs) { logs.filter { it.timestamp >= sixMonthsAgo } }
    val periodSessions = remember(sessions) { sessions.filter { it.timestamp >= sixMonthsAgo } }

    val dateFormat = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US) }
    
    // Unique days where meals were logged
    val logDays = remember(periodLogs) {
        periodLogs.groupBy { dateFormat.format(java.util.Date(it.timestamp)) }
    }
    val sessionDays = remember(periodSessions) {
        periodSessions.groupBy { dateFormat.format(java.util.Date(it.timestamp)) }
    }

    val activeDaysCount = maxOf(1, logDays.size)
    
    // Total nutrients & averages
    val totalCalories = periodLogs.sumOf { it.calories }
    val totalCarbs = periodLogs.sumOf { it.carbs }
    val totalProtein = periodLogs.sumOf { it.protein }

    val avgDailyCalories = if (logDays.isNotEmpty()) (totalCalories / activeDaysCount).toInt() else user?.caloriesConsumed ?: 0
    val avgCarbs = if (logDays.isNotEmpty()) (totalCarbs / activeDaysCount).toInt() else 0
    val avgProtein = if (logDays.isNotEmpty()) (totalProtein / activeDaysCount).toInt() else 0

    // Average steps
    val totalSessionSteps = periodSessions.sumOf { it.steps.toLong() }
    val avgSteps = if (sessionDays.isNotEmpty()) {
        (totalSessionSteps / sessionDays.size).toInt()
    } else {
        user?.dailySteps ?: 0
    }

    // Meal Compliance: percentage of logged days that met target or proportion of full meal coverage
    val calTarget = 2000.0
    val compliantDays = logDays.count { entry ->
        val dayLogs = entry.value
        val dayCal = dayLogs.sumOf { it.calories }
        (dayCal >= (calTarget * 0.75) && dayCal <= (calTarget * 1.25)) || dayLogs.size >= 3
    }
    val compliancePercent = if (logDays.isNotEmpty()) {
        ((compliantDays.toFloat() / logDays.size.toFloat()) * 100).toInt().coerceIn(10, 100)
    } else {
        0
    }

    val weightDisplay = if ((user?.weightKg ?: 0f) > 0f) "${user!!.weightKg.toInt()} kg" else "--"
    val wellnessStatus = when {
        compliancePercent >= 80 -> "Optimal"
        compliancePercent >= 50 -> "Good"
        logDays.isNotEmpty() -> "Moderate"
        else -> "Starting"
    }
    val wellnessColor = when (wellnessStatus) {
        "Optimal" -> GreenBorder
        "Good" -> Blue600
        "Moderate" -> YellowBorder
        else -> Slate500
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .testTag("progress_analytics_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AppWhite),
        border = BorderStroke(1.dp, Slate200),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Blue50),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Analytics,
                            contentDescription = null,
                            tint = Blue600,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = locManager.translate("6-Month Progress Analytics"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Slate900
                        )
                        Text(
                            text = locManager.translate("Dynamic aggregate health & nutrition telemetry"),
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                    }
                }
                
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = wellnessColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, wellnessColor.copy(alpha = 0.3f))
                ) {
                    Text(
                        text = locManager.translate(wellnessStatus),
                        color = wellnessColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = Slate100)

            // Compliance Progress Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = locManager.translate("Meal Compliance Rate"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Slate700
                )
                Text(
                    text = "$compliancePercent%",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (compliancePercent >= 70) GreenBorder else if (compliancePercent >= 40) YellowBorder else Slate700
                )
            }
            LinearProgressIndicator(
                progress = { compliancePercent / 100f },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                color = if (compliancePercent >= 70) GreenBorder else if (compliancePercent >= 40) YellowBorder else Slate500,
                trackColor = Slate100
            )

            // Metrics Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Avg Cal
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Slate50),
                    border = BorderStroke(1.dp, Slate100)
                ) {
                    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(locManager.translate("Avg Cal"), fontSize = 10.sp, color = Slate500, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("$avgDailyCalories", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate900)
                        Text(locManager.translate("kcal/day"), fontSize = 9.sp, color = Slate400)
                    }
                }
                // Carbs
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Slate50),
                    border = BorderStroke(1.dp, Slate100)
                ) {
                    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(locManager.translate("Carbs"), fontSize = 10.sp, color = Slate500, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("${avgCarbs}g", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate900)
                        Text(locManager.translate("daily avg"), fontSize = 9.sp, color = Slate400)
                    }
                }
                // Protein
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Slate50),
                    border = BorderStroke(1.dp, Slate100)
                ) {
                    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(locManager.translate("Protein"), fontSize = 10.sp, color = Slate500, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("${avgProtein}g", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate900)
                        Text(locManager.translate("daily avg"), fontSize = 9.sp, color = Slate400)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Steps
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Slate50),
                    border = BorderStroke(1.dp, Slate100)
                ) {
                    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(locManager.translate("Avg Steps"), fontSize = 10.sp, color = Slate500, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(if (avgSteps >= 1000) "${String.format(java.util.Locale.US, "%.1fk", avgSteps / 1000f)}" else "$avgSteps", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate900)
                        Text(locManager.translate("steps/day"), fontSize = 9.sp, color = Slate400)
                    }
                }
                // Weight
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Slate50),
                    border = BorderStroke(1.dp, Slate100)
                ) {
                    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(locManager.translate("Weight"), fontSize = 10.sp, color = Slate500, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(weightDisplay, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate900)
                        Text(locManager.translate("current"), fontSize = 9.sp, color = Slate400)
                    }
                }
                // Wellness
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Slate50),
                    border = BorderStroke(1.dp, Slate100)
                ) {
                    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(locManager.translate("Wellness"), fontSize = 10.sp, color = Slate500, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(locManager.translate(wellnessStatus), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = wellnessColor)
                        Text(locManager.translate("status"), fontSize = 9.sp, color = Slate400)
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
        Text(text.tr(), fontSize = 12.sp, color = com.example.ui.theme.Slate600, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun PatientNutritionReview(logs: List<com.example.data.model.FoodLog>, patientEmail: String) {
    val locManager = LocalLocalizationManager.current
    val reviewedLogs = logs.filter { it.patientEmail == patientEmail }
    if (reviewedLogs.isEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Slate100),
            colors = CardDefaults.cardColors(containerColor = AppWhite)
        ) {
            Text(
                text = locManager.translate("No recorded food intake log."),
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
                                        text = locManager.translate(log.foodName),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Slate900
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = locManager.translate(log.mealType).uppercase(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = iconTint,
                                            letterSpacing = 0.3.sp
                                        )
                                        Text(text = "•", fontSize = 9.sp, color = Slate400)
                                        Text(
                                            text = "${log.quantity.toInt()}g ${locManager.translate("logged")}",
                                            fontSize = 10.sp,
                                            color = Slate500
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${locManager.translate("Calories")}: ${log.calories.toInt()} kcal | ${locManager.translate("Protein")}: ${log.protein.toInt()}g | ${locManager.translate("Carbs")}: ${log.carbs.toInt()}g | ${locManager.translate("Fat")}: ${log.fat.toInt()}g",
                                        fontSize = 10.sp,
                                        color = Slate600
                                    )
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
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Logout".tr(), tint = RedText)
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
                    Text(stringResource(R.string.str_overview).tr(), modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
                }
                Tab(selected = selectedTab == "DOCTORS", onClick = { selectedTab = "DOCTORS" }) {
                    Text(stringResource(R.string.str_doctor_management).tr(), modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
                }
                Tab(selected = selectedTab == "PATIENTS", onClick = { selectedTab = "PATIENTS" }) {
                    Text(stringResource(R.string.str_patient_directory).tr(), modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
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
            Text(stringResource(R.string.str_hospital_analytics).tr(), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Slate900)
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
        item {
            ProfileLanguageCard()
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
                Text(title.tr(), fontSize = 13.sp, color = Slate500, fontWeight = FontWeight.Medium, maxLines = 2, modifier = Modifier.weight(1f))
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            }
            Text(value.tr(), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Slate900)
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
                placeholder = { Text(stringResource(R.string.str_search_doctors_by_name_or_specialty).tr()) },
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
                Text(stringResource(R.string.str_pending_approvals_count, pendingDoctors.size).tr(), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = YellowBorder, modifier = Modifier.padding(top = 8.dp))
            }
            items(pendingDoctors) { doc ->
                DoctorManagementCard(doc, patients, calls, onDoctorClick, isPending = true, viewModel = viewModel)
            }
        }
        
        item {
            Text(stringResource(R.string.str_active_doctors_count, activeDoctors.size).tr(), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Slate900, modifier = Modifier.padding(top = 8.dp))
        }
        items(activeDoctors) { doc ->
            DoctorManagementCard(doc, patients, calls, onDoctorClick, isPending = false, viewModel = viewModel)
        }
        
        if (filteredDoctors.isEmpty()) {
            item {
                Text(stringResource(R.string.str_no_doctors_found).tr(), color = Slate500, modifier = Modifier.padding(16.dp))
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
                    Text(doc.clinicSpecialty.ifBlank { "General" }.tr(), fontSize = 14.sp, color = Slate500)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (doc.isOnline) GreenBorder else Slate400))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (doc.isOnline) "Online".tr() else "Offline".tr(), fontSize = 12.sp, color = if (doc.isOnline) GreenText else Slate500, fontWeight = FontWeight.Medium)
                    }
                }
                if (isPending) {
                    Row {
                        IconButton(onClick = { viewModel.approveDoctor(doc.email) }, modifier = Modifier.background(GreenBg, CircleShape)) {
                            Icon(Icons.Default.Check, contentDescription = "Approve".tr(), tint = GreenBorder)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(onClick = { viewModel.deleteUser(doc.email) }, modifier = Modifier.background(RedBg, CircleShape)) {
                            Icon(Icons.Default.Close, contentDescription = "Reject".tr(), tint = RedBorder)
                        }
                    }
                }
            }
            if (!isPending) {
                Divider(modifier = Modifier.padding(vertical = 12.dp), color = Slate100)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.str_doc_patients, docPatients).tr(), fontWeight = FontWeight.Bold, color = Slate900)
                        Text(stringResource(R.string.str_assigned).tr(), fontSize = 11.sp, color = Slate500)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.str_pending_doc_patients, pendingDocPatients).tr(), fontWeight = FontWeight.Bold, color = YellowBorder)
                        Text(stringResource(R.string.str_pending).tr(), fontSize = 11.sp, color = Slate500)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.str_doc_calls_today, docCallsToday).tr(), fontWeight = FontWeight.Bold, color = Purple500)
                        Text(stringResource(R.string.str_calls_today).tr(), fontSize = 11.sp, color = Slate500)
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
                placeholder = { Text(stringResource(R.string.str_search_patients_by_name_or_id).tr()) },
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
                        Text(stringResource(R.string.str_id_label, pat.patientId ?: "N/A").tr(), fontSize = 13.sp, color = Slate500)
                        if (!pat.approved) {
                            Text(stringResource(R.string.str_pending_approval).tr(), fontSize = 11.sp, color = YellowBorder, fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(stringResource(R.string.str_assigned_to).tr(), fontSize = 11.sp, color = Slate500)
                        Text(doc?.name ?: "Unassigned".tr(), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Blue600)
                    }
                }
            }
        }
        
        if (filteredPatients.isEmpty()) {
            item {
                Text(stringResource(R.string.str_no_patients_found).tr(), color = Slate500, modifier = Modifier.padding(16.dp))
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
                    title = { Text(stringResource(R.string.str_doctor_details).tr(), fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back".tr()) }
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
                                Text(doctor.clinicSpecialty.ifBlank { "General Medicine" }.tr(), fontSize = 16.sp, color = Slate500)
                                
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(if (doctor.isOnline) GreenBorder else Slate400))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (doctor.isOnline) "Currently Online".tr() else "Offline".tr(), fontWeight = FontWeight.Bold, color = if (doctor.isOnline) GreenText else Slate500)
                                }
                            }
                        }
                    }
                    
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(R.string.str_contact_information).tr(), fontWeight = FontWeight.Bold, color = Slate900)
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
                                Text(stringResource(R.string.str_work_statistics).tr(), fontWeight = FontWeight.Bold, color = Slate900)
                                Divider(color = Slate100)
                                DetailRow("Total Assigned Patients", "${assignedPatients.size}")
                                DetailRow("Pending Patients", "${assignedPatients.count { !it.approved }}")
                                DetailRow("Total Consultations", "${doctor.appointmentsCount}")
                                DetailRow("Video Calls Today", "${allCalls.count { it.doctorEmail == doctor.email && it.status == "COMPLETED" && (System.currentTimeMillis() - it.timestamp < 86400000) }}")
                            }
                        }
                    }
                    
                    item {
                        Text(stringResource(R.string.str_assigned_patients).tr(), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Slate900, modifier = Modifier.padding(top = 8.dp))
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
                                    Text(stringResource(R.string.str_id_label, pat.patientId ?: "N/A").tr(), fontSize = 12.sp, color = Slate500)
                                }
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "View".tr(), tint = Slate300)
                            }
                        }
                    }
                    
                    if (assignedPatients.isEmpty()) {
                        item {
                            Text(stringResource(R.string.str_no_patients_assigned_to_this_doctor).tr(), color = Slate500, modifier = Modifier.padding(8.dp))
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
            Text(label.tr(), fontWeight = FontWeight.Bold, color = Slate800)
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
        Text(label.tr(), color = Slate500, fontSize = 14.sp)
        Text(value.tr(), fontWeight = FontWeight.Bold, color = Slate900, fontSize = 14.sp, modifier = Modifier.weight(1f, fill = false), textAlign = androidx.compose.ui.text.style.TextAlign.End)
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
                    title = { Text(stringResource(R.string.str_patient_overview).tr(), fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back".tr()) }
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
                                Text(stringResource(R.string.str_id_label, patient.patientId ?: "N/A").tr(), fontSize = 16.sp, color = Slate500)
                            }
                        }
                    }
                    
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(R.string.str_health_profile).tr(), fontWeight = FontWeight.Bold, color = Slate900)
                                Divider(color = Slate100)
                                DetailRow("Blood Group", patient.bloodGroup ?: "N/A")
                                DetailRow("Height", "${patient.heightCm} " + "cm".tr())
                                DetailRow("Weight", "${patient.weightKg} " + "kg".tr())
                            }
                        }
                    }
                    
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(R.string.str_recent_nutrition).tr(), fontWeight = FontWeight.Bold, color = Slate900)
                                Divider(color = Slate100)
                                if (patientLogs.isEmpty()) {
                                    Text(stringResource(R.string.str_no_food_logs_available).tr(), color = Slate500, fontSize = 14.sp)
                                } else {
                                    patientLogs.take(3).forEach { log ->
                                        DetailRow(log.formattedTime, "${log.foodName} (${log.calories.toInt()} " + "kcal".tr() + ")")
                                    }
                                }
                            }
                        }
                    }
                    
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Today's MET & Activity Level".tr(), fontWeight = FontWeight.Bold, color = Slate900)
                                Divider(color = Slate100)
                                DetailRow("Today's Steps", "${patient.dailySteps} " + "steps".tr() + " (" + String.format(java.util.Locale.US, "%.2f", patient.distanceKm) + " " + "km".tr() + ")")
                                DetailRow("Active Calories", "${patient.activityCalories} " + "kcal".tr())
                                val metVal = com.example.data.model.MetCalculator.getTodayMetValue(patient)
                                val metCat = com.example.data.model.MetCalculator.getTodayMetCategory(patient).tr()
                                DetailRow("Calculated MET", String.format(java.util.Locale.US, "%.1f", metVal) + " " + "METs".tr() + " (" + metCat + ")")
                                val metMins = com.example.data.model.MetCalculator.getTodayMetMinutes(patient)
                                DetailRow("Metabolic Output", String.format(java.util.Locale.US, "%.0f", metMins) + " " + "MET-mins".tr())
                            }
                        }
                    }

                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(R.string.str_recent_activity).tr(), fontWeight = FontWeight.Bold, color = Slate900)
                                Divider(color = Slate100)
                                if (patientActivity.isEmpty()) {
                                    Text(stringResource(R.string.str_no_activity_sessions_available).tr(), color = Slate500, fontSize = 14.sp)
                                } else {
                                    patientActivity.take(5).forEach { act ->
                                        DetailRow(act.formattedDate, "${act.steps} steps (${act.caloriesBurned} kcal) • ${String.format(java.util.Locale.US, "%.1f METs", act.averageMet)} (${String.format(java.util.Locale.US, "%.0f", act.metMinutes)} MET-mins)")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        val allSugarLogs by viewModel.allBloodSugarLogs.collectAsStateWithLifecycle()
                        val patientSugarLogs = allSugarLogs.filter { it.patientEmail == patient.email }
                        BloodSugarGraphAndHistoryCard(
                            logs = patientSugarLogs,
                            isDoctorView = true,
                            patientName = patient.name
                        )
                    }
                }
            }
        }
    }
}
