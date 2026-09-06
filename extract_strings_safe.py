import re
import uuid

with open('app/src/main/java/com/example/MainActivity.kt', 'r', encoding='utf-8') as f:
    content = f.read()

# Only match strings with no $ or \n or " inside
pattern1 = r'Text\(\s*"([^"$\n]+)"'
pattern2 = r'Text\(\s*text\s*=\s*"([^"$\n]+)"'
pattern3 = r'label\s*=\s*{\s*Text\(\s*"([^"$\n]+)"'
pattern4 = r'placeholder\s*=\s*{\s*Text\(\s*"([^"$\n]+)"'

extracted = {}

def replacer(match):
    # Depending on which pattern matched, the string is in group 1
    string_val = match.group(1)
    
    # Avoid extracting very short or empty strings
    if len(string_val.strip()) == 0:
        return match.group(0)
    
    safe_name = "str_" + re.sub(r'[^a-zA-Z0-9]', '_', string_val.lower())
    safe_name = re.sub(r'_+', '_', safe_name).strip('_')
    if not safe_name or safe_name == "str_":
        safe_name = "str_empty_" + str(uuid.uuid4().hex)[:6]
    
    # Trim if too long
    if len(safe_name) > 40:
        safe_name = safe_name[:40].strip('_')
        
    base_name = safe_name
    counter = 1
    while safe_name in extracted and extracted[safe_name] != string_val:
        safe_name = f"{base_name}_{counter}"
        counter += 1
    
    extracted[safe_name] = string_val
    return match.group(0).replace('"' + string_val + '"', f'stringResource(R.string.{safe_name})')

new_content = re.sub(pattern1, replacer, content)
new_content = re.sub(pattern2, replacer, new_content)
new_content = re.sub(pattern3, replacer, new_content)
new_content = re.sub(pattern4, replacer, new_content)

with open('app/src/main/java/com/example/MainActivity.kt', 'w', encoding='utf-8') as f:
    f.write(new_content)

with open('extracted_strings.txt', 'w', encoding='utf-8') as f:
    for k, v in extracted.items():
        f.write(f"{k}==={v}\n")
