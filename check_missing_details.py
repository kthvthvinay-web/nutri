import re
import json

# Load existing translations
existing = {}
try:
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
except Exception as e:
    print("Error reading existing translations:", e)

with open("all_extracted_strings.txt", "r") as f:
    all_extracted = [line.strip() for line in f if line.strip()]

print(f"Existing: {len(existing)}, All extracted: {len(all_extracted)}")
missing = [k for k in all_extracted if k not in existing]
print(f"Missing keys count: {len(missing)}")
