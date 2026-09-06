import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

new_setcontent = """        setContent {
            val localizationManager = androidx.compose.runtime.remember { LocalizationManager(this) }
            val currentLanguage by localizationManager.currentLanguage.collectAsStateWithLifecycle()
            
            LocaleProvider(currentLanguage) {
                androidx.compose.runtime.CompositionLocalProvider(LocalLocalizationManager provides localizationManager) {
                    MyApplicationTheme {
                        MainAppScreen()
                    }
                }
            }
        }"""

pattern = re.compile(r'        setContent \{\s*MyApplicationTheme \{\s*MainAppScreen\(\)\s*\}\s*\}', re.MULTILINE)
content = pattern.sub(new_setcontent, content)

# Also add LocalLocalizationManager at the top
local_loc_manager = """val LocalLocalizationManager = androidx.compose.runtime.staticCompositionLocalOf<LocalizationManager> {
    error("No LocalizationManager provided")
}
"""
if "val LocalLocalizationManager" not in content:
    content = content.replace("class MainActivity", local_loc_manager + "\nclass MainActivity")

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
