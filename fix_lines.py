with open('app/src/main/java/com/example/MainActivity.kt', 'r', encoding='utf-8') as f:
    lines = f.readlines()

lines.insert(647, "    }\n}\n\n@Composable\n")

with open('app/src/main/java/com/example/MainActivity.kt', 'w', encoding='utf-8') as f:
    f.writelines(lines)
