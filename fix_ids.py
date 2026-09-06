import re
with open('app/src/main/java/com/example/MainActivity.kt', 'r', encoding='utf-8') as f:
    content = f.read()

content = content.replace('Text("ID: ${pat.patientId ?:\\"N/A\\"}"', 'Text(stringResource(R.string.str_id_label, pat.patientId ?: "N/A")')
content = content.replace('Text("ID: ${pat.patientId ?:"N/A"}"', 'Text(stringResource(R.string.str_id_label, pat.patientId ?: "N/A")')
content = content.replace('Text("ID: ${patient.patientId ?:"N/A"}"', 'Text(stringResource(R.string.str_id_label, patient.patientId ?: "N/A")')

with open('app/src/main/java/com/example/MainActivity.kt', 'w', encoding='utf-8') as f:
    f.write(content)
