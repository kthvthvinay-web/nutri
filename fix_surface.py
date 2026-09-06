with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

bad_surface = """                                        Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalLocalizationManager provides localizationManager) {"""

good_surface = """                                        Surface("""

content = content.replace(bad_surface, good_surface)

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
