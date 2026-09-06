with open('app/src/main/java/com/example/MainActivity.kt', 'r', encoding='utf-8') as f:
    lines = f.readlines()

# Delete lines 648 to 679 (0-indexed 647 to 678)
del lines[647:679]

with open('app/src/main/java/com/example/MainActivity.kt', 'w', encoding='utf-8') as f:
    f.writelines(lines)
