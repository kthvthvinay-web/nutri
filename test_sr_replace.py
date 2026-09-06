import re

with open("app/src/main/java/com/example/MainActivity.kt", "r") as f:
    code = f.read()

# Let's see how stringResource is called:
# e.g. stringResource(R.string.foo)
# or stringResource(R.string.foo, arg1, arg2)
# If we replace `stringResource(...)` with `stringResource(...).tr()`
# Note: we need to be careful with parentheses matching!

def replace_string_resource(text):
    # Regex to match stringResource(...) with balanced parentheses or standard call
    # In Kotlin, stringResource calls don't have deeply nested parentheses usually
    pattern = r'stringResource\((R\.string\.[a-zA-Z0-9_]+(?:\s*,\s*[^)]+)?)\)'
    
    def repl(m):
        inner = m.group(1)
        return f"stringResource({inner}).tr()"
    
    return re.sub(pattern, repl, text)

new_code = replace_string_resource(code)
print(f"Original length: {len(code)}, New length: {len(new_code)}")
diff_count = len(re.findall(r'stringResource\(R\.string\.[a-zA-Z0-9_]+(?:\s*,\s*[^)]+)?\)\.tr\(\)', new_code))
print(f"Successfully transformed {diff_count} stringResource calls to stringResource(...).tr()")
