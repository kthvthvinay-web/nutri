import json
import re
import os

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

# Read all extracted strings
with open("all_extracted_strings.txt", "r") as f:
    extracted_strings = [line.strip() for line in f if line.strip()]

print(f"Extracted strings count: {len(extracted_strings)}")

# Build translations for any missing string
# Let's create a curated translation mapping for Indian languages
# We support: en, hi, te, ta, kn, ml, mr, bn, gu, pa, or, as
LANGS = ["en", "hi", "te", "ta", "kn", "ml", "mr", "bn", "gu", "pa", "or", "as"]

print("Done preparing.")
