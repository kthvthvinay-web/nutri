import re
import json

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
    all_extracted = [line.strip() for line in f if line.strip()]

missing = [k for k in all_extracted if k not in existing]

with open("missing_keys.txt", "w") as f:
    for k in sorted(missing):
        f.write(k + "\n")

print(f"Written {len(missing)} missing keys to missing_keys.txt")
