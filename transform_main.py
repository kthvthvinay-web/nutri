import re

with open("app/src/main/java/com/example/MainActivity.kt", "r") as f:
    code = f.read()

# 1. Transform stringResource(...) to stringResource(...).tr()
def fix_string_resource(text):
    # Match stringResource(R.string.xxx) or stringResource(R.string.xxx, arg1, ...)
    # If not already followed by .tr()
    pattern = r'stringResource\((R\.string\.[a-zA-Z0-9_]+(?:\s*,\s*[^)]+)?)\)(?!\.tr\(\))'
    return re.sub(pattern, r'stringResource(\1).tr()', text)

code = fix_string_resource(code)

# 2. Fix AnalyticsCard
code = code.replace(
    'Text(title, fontSize = 13.sp, color = Slate500, fontWeight = FontWeight.Medium, maxLines = 2, modifier = Modifier.weight(1f))',
    'Text(title.tr(), fontSize = 13.sp, color = Slate500, fontWeight = FontWeight.Medium, maxLines = 2, modifier = Modifier.weight(1f))'
)
code = code.replace(
    'Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Slate900)',
    'Text(value.tr(), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Slate900)'
)

# 3. Fix LegendItem
code = code.replace(
    'Text(text, fontSize = 12.sp, color = com.example.ui.theme.Slate600, fontWeight = FontWeight.SemiBold)',
    'Text(text.tr(), fontSize = 12.sp, color = com.example.ui.theme.Slate600, fontWeight = FontWeight.SemiBold)'
)

# 4. Fix AlarmSettingRow
code = code.replace(
    'Text(label, fontWeight = FontWeight.Bold, color = Slate800)',
    'Text(label.tr(), fontWeight = FontWeight.Bold, color = Slate800)'
)

# 5. Fix ProfileItemRow value
code = code.replace(
    'Text(text = value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate900)',
    'Text(text = value.tr(), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate900)'
)

# 6. Fix doctor/patient online status texts
code = code.replace(
    'Text(if (doc.isOnline) "Online" else "Offline", fontSize = 12.sp, color = if (doc.isOnline) GreenText else Slate500, fontWeight = FontWeight.Medium)',
    'Text(if (doc.isOnline) "Online".tr() else "Offline".tr(), fontSize = 12.sp, color = if (doc.isOnline) GreenText else Slate500, fontWeight = FontWeight.Medium)'
)
code = code.replace(
    'Text(if (doctor.isOnline) "Currently Online" else "Offline", fontWeight = FontWeight.Bold, color = if (doctor.isOnline) GreenText else Slate500)',
    'Text(if (doctor.isOnline) "Currently Online".tr() else "Offline".tr(), fontWeight = FontWeight.Bold, color = if (doctor.isOnline) GreenText else Slate500)'
)
code = code.replace(
    'Text(doc?.name ?: "Unassigned", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Blue600)',
    'Text(doc?.name ?: "Unassigned".tr(), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Blue600)'
)
code = code.replace(
    'Text("METs", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Slate700, modifier = Modifier.padding(bottom = 3.dp))',
    'Text("METs".tr(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Slate700, modifier = Modifier.padding(bottom = 3.dp))'
)

with open("app/src/main/java/com/example/MainActivity.kt", "w") as f:
    f.write(code)

print("MainActivity transformed successfully.")
