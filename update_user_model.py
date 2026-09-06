import re

with open('app/src/main/java/com/example/data/model/Models.kt', 'r') as f:
    content = f.read()

user_fields = """    val registrationDate: Long = System.currentTimeMillis(),
    val hospitalType: String? = null,
    val registrationNumber: String? = null,
    val licenseNumber: String? = null,
    val address: String? = null,
    val state: String? = null,
    val country: String? = null,
    val pinCode: String? = null,
    val phoneNumber: String? = null,
    val website: String? = null,
    val adminName: String? = null,
    val languagePref: String = "en",
    val approved: Boolean = false,"""

content = content.replace("    val registrationDate: Long = System.currentTimeMillis(),\n    val approved: Boolean = false,", user_fields)

with open('app/src/main/java/com/example/data/model/Models.kt', 'w') as f:
    f.write(content)
