import json
import re

# We will generate a complete AppTranslations.kt
# First let's load all extracted strings
with open("all_extracted_strings.txt", "r") as f:
    all_keys = [line.strip() for line in f if line.strip()]

# Load existing
existing = {}
with open("app/src/main/java/com/example/AppTranslations.kt", "r") as f:
    content = f.read()

pattern = r'\"([^\"]+)\"\s*to\s*mapOf\s*\((.*?)\)'
for match in re.finditer(pattern, content, re.DOTALL):
    key = match.group(1)
    body = match.group(2)
    lang_dict = {}
    for m in re.finditer(r'\"([a-z]{2})\"\s*to\s*\"([^\"]*)\"', body):
        lang_dict[m.group(1)] = m.group(2)
    if lang_dict:
        existing[key] = lang_dict

print(f"Loaded existing translations: {len(existing)}")

# Master dictionary containing translation entries for medical, clinical, UI, tracking, nutrition, chat, video calling, admin
TRANSLATIONS_BASE = {
    # Existing entries are preserved, and new ones added
}
