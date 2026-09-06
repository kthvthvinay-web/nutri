import re

with open('app/src/main/java/com/example/data/model/Models.kt', 'r') as f:
    content = f.read()

# I need to add some fields to User, but wait, it already has:
# hospitalType, registrationNumber, licenseNumber, address, state, country, pinCode, phoneNumber, website, adminName, city.
# I will just check if they are all there.
if "val city: String = \"San Francisco\"" in content:
    # Maybe make city nullable or just empty string default
    content = content.replace('val city: String = "San Francisco"', 'val city: String? = null')
    
# What about adminPhone? It's missing. Let's add it.
if "val adminPhone: String? = null" not in content:
    content = content.replace("val adminName: String? = null,", "val adminName: String? = null,\n    val adminPhone: String? = null,")

with open('app/src/main/java/com/example/data/model/Models.kt', 'w') as f:
    f.write(content)
