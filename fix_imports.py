import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

imports_to_add = """
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
"""

if "import androidx.compose.ui.input.pointer.pointerInput" not in content:
    content = content.replace("import androidx.compose.runtime.Composable", imports_to_add + "import androidx.compose.runtime.Composable")

# Fix line 6076: ProfileItemRow(Icons.Default.LocationOn, "City", patient.city)
content = content.replace('ProfileItemRow(Icons.Default.LocationOn, "City", patient.city)', 'ProfileItemRow(Icons.Default.LocationOn, "City", patient.city ?: "Not Set")')

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
