import re

with open("app/src/main/java/com/example/MainActivity.kt", "r") as f:
    code = f.read()

# Let's check functions taking label/title/value and rendering Text(...)
# e.g.
# fun ProfileItemRow(...) -> Text(title.tr()), Text(value.tr())
# fun PortalCard(...) -> Text(title.tr()), Text(desc.tr())
# fun AnalyticsCard(...) -> Text(title.tr()), Text(value.tr())
# fun LegendItem(...) -> Text(text.tr())

for name in ["ProfileItemRow", "PortalCard", "AnalyticsCard", "LegendItem", "AlarmSettingRow", "LanguageOptionCard"]:
    m = re.search(r'fun\s+' + name + r'\s*\([^)]*\)\s*\{([^}]*)\}', code)
    if m:
        print(f"=== {name} ===")
        print(m.group(0))
