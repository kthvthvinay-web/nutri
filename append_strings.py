import xml.etree.ElementTree as ET

# Load extracted strings
extracted = {}
with open('extracted_strings.txt', 'r', encoding='utf-8') as f:
    for line in f:
        if "===" in line:
            parts = line.split("===", 1)
            extracted[parts[0].strip()] = parts[1].strip()

def append_to_xml(file_path, strings_dict):
    try:
        tree = ET.parse(file_path)
        root = tree.getroot()
        
        # Check existing to avoid duplicates
        existing_names = {child.attrib.get('name') for child in root.findall('string')}
        
        for k, v in strings_dict.items():
            if k not in existing_names:
                elem = ET.Element("string", name=k)
                # Need to escape special chars like apostrophes
                v_safe = v.replace("'", r"\'").replace('"', r'\"').replace('\n', r'\n')
                elem.text = v_safe
                root.append(elem)
                
        # Write back
        tree.write(file_path, encoding='utf-8', xml_declaration=True)
    except Exception as e:
        print(f"Error processing {file_path}: {e}")

append_to_xml('app/src/main/res/values/strings.xml', extracted)

# For Hindi, we can do a simple placeholder or actually translate the common ones.
hindi_dict = extracted.copy()
# Just some basic ones for login screen
hindi_translations = {
    "English": "अंग्रेज़ी",
    "Email Address": "ईमेल पता",
    "Password": "पासवर्ड",
    "Secure Login": "सुरक्षित लॉगिन",
    "New to the platform?": "प्लेटफ़ॉर्म पर नए हैं?",
    "Create Account": "खाता बनाएँ",
    "Forgot Password?": "पासवर्ड भूल गए?",
    "Registration successful! Waiting for approval if required.": "पंजीकरण सफल! यदि आवश्यक हो तो अनुमोदन की प्रतीक्षा है।"
}

for k, v in hindi_dict.items():
    if v in hindi_translations:
        hindi_dict[k] = hindi_translations[v]
        
append_to_xml('app/src/main/res/values-hi/strings.xml', hindi_dict)
