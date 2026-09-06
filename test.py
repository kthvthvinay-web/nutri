import xml.etree.ElementTree as ET

try:
    tree = ET.parse('app/src/main/res/values/strings.xml')
    print("Parsed successfully")
except Exception as e:
    print(f"Error: {e}")
