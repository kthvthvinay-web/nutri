import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

# Add a LocaleProvider composable at the top of MainActivity.kt
locale_provider = """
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
"""

if "fun LocaleProvider" not in content:
    content = content.replace("@Composable\nfun MainAppScreen", locale_provider + "\n@Composable\nfun MainAppScreen")

# In MainActivity's setContent, wrap with LocaleProvider
set_content_old = """        setContent {
            NutriMonitorTheme {"""

set_content_new = """        val localizationManager = remember { LocalizationManager(this) }
        val currentLanguage by localizationManager.currentLanguage.collectAsStateWithLifecycle()
        
        setContent {
            val localizationManager = remember { LocalizationManager(this) }
            val currentLanguage by localizationManager.currentLanguage.collectAsStateWithLifecycle()
            LocaleProvider(currentLanguage) {
                NutriMonitorTheme {"""

if "LocaleProvider(currentLanguage)" not in content:
    content = content.replace("        setContent {\n            NutriMonitorTheme {", set_content_new)
    content = content.replace("                Surface(", "                Surface(\n                    modifier = Modifier.fillMaxSize(),\n                    color = MaterialTheme.colorScheme.background\n                ) {\n                    androidx.compose.runtime.CompositionLocalProvider(LocalLocalizationManager provides localizationManager) {")
    content = content.replace("                    MainAppScreen()\n                }\n            }", "                    MainAppScreen()\n                    }\n                }\n            }\n        }")

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
