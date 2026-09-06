with open('app/src/main/java/com/example/MainActivity.kt', 'r', encoding='utf-8') as f:
    content = f.read()

content = content.replace("stringResource(R.string.str_settings)", '"Settings"')
content = content.replace("stringResource(R.string.str_close)", '"Close"')
content = content.replace("stringResource(R.string.str_select_language)", '"Select Language"')
content = content.replace("stringResource(R.string.str_cancel)", '"Cancel"')

with open('app/src/main/java/com/example/MainActivity.kt', 'w', encoding='utf-8') as f:
    f.write(content)
