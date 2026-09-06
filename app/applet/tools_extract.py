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

print(f"Total strings in strings.xml: {len(res_strings)}")

# Check MainActivity for stringResource usages
with open("app/src/main/java/com/example/MainActivity.kt", "r") as f:
    main_kt = f.read()

used_res = re.findall(r'stringResource\(R\.string\.([a-zA-Z0-9_]+)(?:,\s*[^)]+)?\)', main_kt)
print(f"Total stringResource references in MainActivity: {len(used_res)}")

missing_in_strings_xml = [r for r in used_res if r not in res_strings]
print(f"Missing in strings.xml: {missing_in_strings_xml}")
