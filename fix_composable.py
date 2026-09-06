import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

# Fix 1: remember
content = content.replace("""    val (themeColor, labelText, calculatedPercent) = remember(loggedMealTypes) {""", """    val greenBorder = GreenBorder
    val yellowBorder = YellowBorder
    val redBorder = RedBorder
    val (themeColor, labelText, calculatedPercent) = remember(loggedMealTypes, greenBorder, yellowBorder, redBorder) {""")

# Fix 2: Canvas around 1849
content = content.replace("""                    // Handdrawn vector progress ring (SVG simulation)
                    Box(
                        modifier = Modifier.size(84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = Slate100,""", """                    // Handdrawn vector progress ring (SVG simulation)
                    val slate100 = Slate100
                    Box(
                        modifier = Modifier.size(84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = slate100,""")

# Fix 3: Canvas in ActivityPieChart
content = content.replace("""        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.size(120.dp)) {""", """        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val accentTeal = com.example.ui.theme.AccentTeal
        val blue600 = com.example.ui.theme.Blue600
        val yellowBorder = com.example.ui.theme.YellowBorder
        val redBorder = com.example.ui.theme.RedBorder
        androidx.compose.foundation.Canvas(modifier = Modifier.size(120.dp)) {""")

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
