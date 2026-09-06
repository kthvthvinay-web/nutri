import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

replacements = {
    "Color.White": "AppWhite",
    "Color(0xFF0F172A)": "Slate900",
    "Color(0xFF1E293B)": "Slate800",
    "Color(0xFF334155)": "Slate700",
    "Color(0xFF475569)": "Slate600",
    "Color(0xFF4B5563)": "Slate600",
    "Color(0xFF64748B)": "Slate500",
    "Color(0xFF94A3B8)": "Slate400",
    "Color(0xFFCBD5E1)": "Slate300",
    "Color(0xFFE2E8F0)": "Slate200",
    "Color(0xFFEEF2F6)": "Slate100",
    "Color(0xFFF1F5F9)": "Slate100",
    "Color(0xFFF3F6F8)": "Slate100",
    "Color(0xFFF8FAFC)": "Slate50",
    
    "Color(0xFFDBEAFE)": "Blue100",
    "Color(0xFFBFDBFE)": "Blue200",
    "Color(0xFF93C5FD)": "Blue300",
    "Color(0xFF3B82F6)": "Blue500",
    "Color(0xFF2563EB)": "Blue600",
    "Color(0xFF1E50FF)": "Blue600",
    "Color(0xFF1A56DB)": "Blue600",
    "Color(0xFF1D4ED8)": "Blue700",
    "Color(0xFF1E40AF)": "Blue800",
    "Color(0xFFEFF6FF)": "Blue50",
    
    "Color(0xFFEF4444)": "RedBorder",
    "Color(0xFFDC2626)": "RedBorder",
    "Color(0xFFB91C1C)": "RedText",
    "Color(0xFF991B1B)": "RedText",
    "Color(0xFF7F1D1D)": "RedText",
    "Color(0xFFFEE2E2)": "RedBg",
    "Color(0xFFFEF2F2)": "RedBg",
    "Color(0xFFFCA5A5)": "RedBorder",
    
    "Color(0xFF10B981)": "GreenBorder",
    "Color(0xFF059669)": "GreenBorder",
    "Color(0xFF047857)": "GreenText",
    "Color(0xFF065F46)": "GreenText",
    "Color(0xFFECFDF5)": "GreenBg",
    "Color(0xFFD1FAE5)": "GreenBg",
    "Color(0xFFDCFCE7)": "GreenBg",
    "Color(0xFF16A34A)": "GreenBorder",
    
    "Color(0xFFF59E0B)": "YellowBorder",
    "Color(0xFFD97706)": "YellowBorder",
    "Color(0xFFB45309)": "YellowText",
    "Color(0xFF92400E)": "YellowText",
    "Color(0xFFFEF3C7)": "YellowBg",
    "Color(0xFFFDE68A)": "YellowBg",
    "Color(0xFFFCD34D)": "YellowBorder",
    "Color(0xFFFFFBEB)": "YellowBg",
    "Color(0xFF78350F)": "YellowText",

    "Color(0xFF8B5CF6)": "Purple500",
    "Color(0xFF7C3AED)": "Purple600",
    "Color(0xFFF3E8FF)": "Purple50"
}

for old, new in replacements.items():
    content = content.replace(old, new)

# Make sure they are imported if needed, actually we can just put them all in Color.kt and they'll be accessible if they are in the same package, or we can add imports.
# MainActivity is in com.example, Color.kt is in com.example.ui.theme.
# Let's add the imports to MainActivity.
import_str = "import com.example.ui.theme.*\n"
if "import com.example.ui.theme.*" not in content:
    content = content.replace("import android.os.Bundle", import_str + "import android.os.Bundle")

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
