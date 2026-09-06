import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

content = content.replace("stringResource(R.string.str_email_address_151)", '"Email Address"')
content = content.replace("stringResource(R.string.str_password_152)", '"Password"')
content = content.replace("stringResource(R.string.str_secure_login_153)", '"Secure Login"')
content = content.replace("stringResource(R.string.str_new_to_the_platform__101)", '"New to the platform?"')

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
