import json
import re

# Load existing translations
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

with open("all_extracted_strings.txt", "r") as f:
    all_keys = [line.strip() for line in f if line.strip()]

print(f"Loaded {len(existing)} existing translations. Total keys to map: {len(all_keys)}")
