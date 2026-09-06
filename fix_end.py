import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

pattern = re.compile(r'    val hospitalPatients = allPatients\.filter \{ it\.assignedHospitalEmail == hospitalEmail \}.*', re.DOTALL)
content = pattern.sub('', content)

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
