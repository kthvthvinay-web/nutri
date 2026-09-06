import xml.etree.ElementTree as ET
import re
import os

all_strings = set()

# 1. From strings.xml
tree = ET.parse("app/src/main/res/values/strings.xml")
root = tree.getroot()
for item in root.findall("string"):
    val = item.text or ""
    val = val.replace("\\'", "'").replace('\\"', '"').replace('&amp;', '&')
    if val.strip() and not val.strip().startswith("•") and not val.strip().startswith("@"):
        all_strings.add(val.strip())

# 2. From existing AppTranslations.kt
with open("app/src/main/java/com/example/AppTranslations.kt", "r") as f:
    trans_code = f.read()

for k in re.findall(r'\"([^\"]+)\"\s*to\s*mapOf', trans_code):
    all_strings.add(k.strip())

# 3. From MainActivity.kt
with open("app/src/main/java/com/example/MainActivity.kt", "r") as f:
    main_code = f.read()

# Look for Text("..."), DetailRow("...", "..."), Toast, Button labels, Tab names, etc.
patterns = [
    r'Text\(\s*\"([^\"]+)\"',
    r'DetailRow\(\s*\"([^\"]+)\"',
    r'label\s*=\s*\{\s*Text\(\s*\"([^\"]+)\"',
    r'placeholder\s*=\s*\{\s*Text\(\s*\"([^\"]+)\"',
    r'title\s*=\s*\{\s*Text\(\s*\"([^\"]+)\"',
    r'Toast\.makeText\([^,]+,\s*\"([^\"]+)\"',
    r'\"([A-Za-z0-9\s,\.\(\)\:\?\!\-\_\'\/\&\%\@\#\+\=\;]+)\"\.tr\(\)',
    r'listOf\(\s*\"([^\"]+)\"'
]

for p in patterns:
    for m in re.finditer(p, main_code):
        matched = m.group(1)
        if len(matched.strip()) > 1:
            all_strings.add(matched.strip())

# Add specific UI strings like tabs, roles, status, etc.
extra_strings = [
    "Overview", "Doctor Management", "Patient Directory", "Hospital Analytics",
    "Search doctors by name or specialty...", "Search patients by name or ID...",
    "Pending Approvals", "Active Doctors", "No doctors found matching query.",
    "Assigned", "Pending", "Calls Today", "Assigned To:", "Unassigned",
    "No patients found matching query.", "Doctor Details", "Currently Online", "Offline",
    "Online", "Contact Information", "Work Statistics", "Assigned Patients",
    "No patients assigned to this doctor.", "Patient Overview", "Health Profile",
    "Recent Nutrition Logs", "No food logs available for this patient.",
    "Recent Activity Sessions", "No activity sessions available for this patient.",
    "Today's MET & Activity Level", "Basic Information", "Body Metrics", "Dietary Advice & Notes",
    "Prescribed Diet & Nutritional Notes", "Save Advice", "Advice saved successfully!",
    "Consultations & Logs", "Live Video Call", "Patient Chat", "Send Clinical Reminder",
    "Update Vitals & Health Targets", "Daily Steps Target", "Daily Calorie Target",
    "Target Blood Sugar (mg/dL)", "Target Met (METs)", "Save Targets", "Targets updated successfully!",
    "Incoming Video Call", "Incoming Audio Call", "Accept", "Decline", "Mute", "Unmute",
    "Camera Off", "Camera On", "Switch Camera", "End Call", "Connecting...",
    "Connected", "Call Ended", "Patient Chat Room", "Doctor Consultation Room",
    "Type clinical message...", "Type message...", "Send", "Quick Prompts:",
    "Please update your daily activity steps tracker.",
    "Please log all meals, water intake, and calories.",
    "Please complete your health metrics survey.",
    "Please review the prescribed clinical diet plan.",
    "Daily Steps", "Active Burn", "Calculated MET", "Metabolic Output",
    "Sedentary", "Light", "Moderate", "Vigorous", "Very Vigorous",
    "Sitting", "Standing", "Walking", "Jogging", "Jogging/Jumping",
    "Before Meal", "After Meal", "Fasting", "Postprandial", "Normal", "Elevated", "High",
    "Breakfast", "Lunch", "Dinner", "Snack", "Water", "Hydration", "Calories",
    "Add Food", "MET & Activity", "Blood Sugar", "History",
    "Quick Meal & Nutrition Log", "Food / Meal Name", "Weight (grams) or Portion",
    "Save Meal Log", "Quick Blood Sugar Log", "Fasting (Before Meal) mg/dL",
    "Postprandial (After Meal) mg/dL", "Notes / Symptoms (Optional)", "Save Reading",
    "Meal Logged Successfully!", "Blood Sugar Reading Recorded!",
    "PATIENT", "DOCTOR", "HOSPITAL", "ADMIN", "SUPER ADMIN",
    "Private", "Government", "Clinic", "Trust",
    "Email", "Password", "Confirm Password", "Full Name", "Phone", "Phone Number",
    "License Number", "Specialty", "Hospital", "Select Hospital", "Select Doctor",
    "Age", "Gender", "Male", "Female", "Other", "Blood Group", "Height", "Weight",
    "Login", "Register", "Sign In", "Sign Up", "Log Out", "Settings", "Language",
    "Select Language", "Cancel", "Save", "Close", "Submit", "Update", "Delete",
    "Approve", "Reject", "Approved", "Pending", "Active", "Inactive",
    "NutriMonitor Clinical Platform", "Patient Portal", "Doctor Portal", "Hospital Portal",
    "Administrator Portal", "System Diagnostics", "Clinical Alerts", "Notifications",
    "No notifications at this time", "Mark as read", "Clear All",
    "Activity Tracking", "Background Step Tracking", "Count steps when app is closed",
    "Step counter sensor active", "Live Activity Tracking",
    "Steps: %d | Activity: %s", "NutriMonitor Activity Tracking",
    "Please enter valid blood sugar values for both Before and After meal tests.",
    "Blood sugar reading saved successfully!", "Daily stats reset successfully!"
]

for s in extra_strings:
    all_strings.add(s)

print(f"Total unique strings extracted: {len(all_strings)}")
with open("all_extracted_strings.txt", "w") as f:
    for s in sorted(all_strings):
        f.write(s + "\n")
