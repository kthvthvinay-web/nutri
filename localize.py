import re
import os

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

# Find all Text("...") or Text(text = "...")
# Wait, it's safer to look for Text\s*\(\s*"(.*?)"
# and Text\s*\(\s*text\s*=\s*"(.*?)"
strings = {}
counter = 1

def replacer(match):
    global counter
    text = match.group(1)
    if '$' in text or '\\' in text:
        return match.group(0) # skip templates
    if text.strip() == "":
        return match.group(0)
    
    # create key
    key = "str_" + "".join(c if c.isalnum() else "_" for c in text.lower())[:20].strip('_') + f"_{counter}"
    counter += 1
    strings[key] = text
    return match.group(0).replace(f'"{text}"', f'stringResource(R.string.{key})')

content = re.sub(r'Text\s*\(\s*"([^"]+)"', replacer, content)
content = re.sub(r'Text\s*\(\s*text\s*=\s*"([^"]+)"', replacer, content)
content = re.sub(r'label\s*=\s*\{\s*Text\s*\(\s*"([^"]+)"', replacer, content)
content = re.sub(r'placeholder\s*=\s*\{\s*Text\s*\(\s*"([^"]+)"', replacer, content)
content = re.sub(r'\bToast\.makeText\([^,]+,\s*"([^"]+)"', replacer, content)
content = re.sub(r'\.title\s*=\s*"([^"]+)"', replacer, content)
content = re.sub(r'OutlinedTextField\([^)]*label\s*=\s*\{\s*Text\s*\(\s*"([^"]+)"', replacer, content)

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)

# Write to strings.xml
eng = '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <string name="app_name">NutriMonitor</string>\n'
for k, v in strings.items():
    safe_v = v.replace("'", "\\'").replace("&", "&amp;")
    eng += f'    <string name="{k}">{safe_v}</string>\n'
eng += '</resources>'

os.makedirs('app/src/main/res/values', exist_ok=True)
with open('app/src/main/res/values/strings.xml', 'w') as f:
    f.write(eng)

print(f"Extracted {len(strings)} strings.")
