import re
import json

# Comprehensive translation dictionary generator for NutriMonitor
# Target languages:
# en: English
# hi: Hindi (हिन्दी)
# te: Telugu (తెలుగు)
# ta: Tamil (தமிழ்)
# kn: Kannada (ಕನ್ನಡ)
# ml: Malayalam (മലയാളം)
# mr: Marathi (मराठी)
# bn: Bengali (বাংলা)
# gu: Gujarati (ગુજરાતી)
# pa: Punjabi (ਪੰਜਾਬੀ)
# or: Odia (ଓଡ଼ିଆ)
# as: Assamese (অসমীয়া)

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

print(f"Total keys to ensure: {len(all_keys)}")
