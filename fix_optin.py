import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

content = content.replace("@Composable\nfun MainAppScreen", "@OptIn(ExperimentalMaterial3Api::class)\n@Composable\nfun MainAppScreen")
content = content.replace("@Composable\nfun LoginScreen", "@OptIn(ExperimentalMaterial3Api::class)\n@Composable\nfun LoginScreen")
content = content.replace("@Composable\nfun RegisterScreen", "@OptIn(ExperimentalMaterial3Api::class)\n@Composable\nfun RegisterScreen")

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
