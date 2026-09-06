import re
import json

# Comprehensive translation dataset generator
# Let's define the full dictionary in Python and write out AppTranslations.kt cleanly

LANGS = ["en", "hi", "te", "ta", "kn", "ml", "mr", "bn", "gu", "pa", "or", "as"]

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
    pass

print(f"Existing keys: {len(existing)}")
