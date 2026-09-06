import re

with open("app/src/main/java/com/example/MainActivity.kt", "r") as f:
    lines = f.readlines()

for i, line in enumerate(lines):
    line_s = line.strip()
    if line_s.startswith("//") or line_s.startswith("/*") or line_s.startswith("*"):
        continue
    # find Text(something)
    m = re.search(r'Text\s*\(([^,)]+)', line)
    if m:
        first_arg = m.group(1).strip()
        # check if it contains .tr() or translate( or stringResource
        if not (".tr()" in first_arg or "translate(" in first_arg or "stringResource" in first_arg):
            # check if it is not purely an icon or numeric formatting or single char
            print(f"Line {i+1}: {line_s}")
