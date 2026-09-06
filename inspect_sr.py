import xml.etree.ElementTree as ET
import re

tree = ET.parse("app/src/main/res/values/strings.xml")
root = tree.getroot()

res_strings = {}
for item in root.findall("string"):
    name = item.attrib.get("name")
    val = item.text or ""
    val = val.replace("\\'", "'").replace('\\"', '"').replace('&amp;', '&')
    res_strings[name] = val

with open("app/src/main/java/com/example/MainActivity.kt", "r") as f:
    main_kt = f.read()

# Find all stringResource calls
matches = re.findall(r'stringResource\((R\.string\.[a-zA-Z0-9_]+)(\s*,\s*[^)]+)?\)', main_kt)
print(f"Found {len(matches)} stringResource calls.")

with_args = [m for m in matches if m[1]]
print(f"With args: {len(with_args)}")
for m in with_args:
    print("  ", m)
