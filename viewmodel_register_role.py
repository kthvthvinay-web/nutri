import re

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'r') as f:
    content = f.read()

if "fun setRegisterRole" not in content:
    content = content.replace("    fun setScreen(", "    fun setRegisterRole(role: String) {\n        _lastRegisteredRole.value = role\n    }\n\n    fun setScreen(")

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)
