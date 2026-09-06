import re

extracted = {}
with open('extracted_strings.txt', 'r', encoding='utf-8') as f:
    for line in f:
        if "===" in line:
            parts = line.split("===", 1)
            extracted[parts[0].strip()] = parts[1].strip()

with open('app/src/main/java/com/example/MainActivity.kt', 'r', encoding='utf-8') as f:
    content = f.read()

for k, v in extracted.items():
    content = content.replace(f'stringResource(R.string.{k})', f'"{v}"')

with open('app/src/main/java/com/example/MainActivity.kt', 'w', encoding='utf-8') as f:
    f.write(content)
