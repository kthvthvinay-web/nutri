import json
import re
import xml.etree.ElementTree as ET

# Load existing translations
existing = {}
try:
    with open("app/src/main/java/com/example/AppTranslations.kt", "r") as f:
        content = f.read()
    pattern = r'\"([^\"]+)\"\s*to\s*mapOf\s*\((.*?)\)'
    for match in re.finditer(pattern, content, re.DOTALL):
        key = match.group(1).replace('\\"', '"').replace('\\n', '\n')
        body = match.group(2)
        lang_dict = {}
        for m in re.finditer(r'\"([a-z]{2})\"\s*to\s*\"([^\"]*)\"', body):
            lang_dict[m.group(1)] = m.group(2).replace('\\"', '"').replace('\\n', '\n')
        if lang_dict:
            existing[key] = lang_dict
except Exception as e:
    print("Error reading existing translations:", e)

print(f"Loaded {len(existing)} existing translations.")

# Collect all unique strings from strings.xml
tree = ET.parse("app/src/main/res/values/strings.xml")
root = tree.getroot()
xml_strings = []
for s in root.findall("string"):
    val = s.text or ""
    val = val.replace("\\'", "'").replace('\\"', '"').replace('&amp;', '&').strip()
    if val and not val.startswith("@"):
        xml_strings.append(val)

# Add domain strings from MainActivity & user screenshots
ui_strings = [
    "Quick Blood Sugar Log",
    "Fasting (Before Meal) mg/dL",
    "Postprandial (After Meal) mg/dL",
    "Notes / Symptoms (Optional)",
    "Save Reading",
    "Log Blood Sugar Test",
    "Record your Before Meal (Fasting) and After Meal (Postprandial) glucose readings in mg/dL. Your connected doctor will see your trend graph.",
    "Account Security",
    "Need to refresh your credential key? Update your account password here to keep logs and video consults secure.",
    "e.g. 95",
    "e.g. 135",
    "e.g. Felt good after breakfast",
    "Blood Sugar Reading Recorded!",
    "Quick Meal & Nutrition Log",
    "Food / Meal Name",
    "Weight (grams) or Portion",
    "Save Meal Log",
    "Meal Logged Successfully!",
    "Fasting",
    "Postprandial",
    "Before Meal",
    "After Meal",
    "Daily Blood Sugar Trend",
    "Target Blood Sugar (mg/dL)",
    "Target Met (METs)",
    "Save Targets",
    "Targets updated successfully!",
    "Security Settings",
    "Edit Password",
    "Change Password",
    "Current Password",
    "New Password",
    "Confirm New Password",
    "Update Password",
    "Password updated successfully!",
    "Passwords do not match",
    "Please enter a valid password",
    "NutriMonitor Activity Tracking",
    "NutriMonitor Alerts",
    "Daily stats reset successfully!",
    "Logged today's activity session with %s METs!",
    "Please enter valid blood sugar values for both Before and After meal tests.",
    "Blood sugar reading saved successfully!",
    "Live Video Call",
    "Incoming Video Call",
    "Incoming Audio Call",
    "Doctor Consultation Room",
    "Patient Chat Room",
    "Send Clinical Reminder",
    "Dietary Advice & Notes",
    "Prescribed Diet & Nutritional Notes",
    "Save Advice",
    "Advice saved successfully!",
    "Update Vitals & Health Targets",
    "Daily Steps Target",
    "Daily Calorie Target",
    "Overview",
    "Doctor Management",
    "Patient Directory",
    "Hospital Analytics",
    "Doctor Details",
    "Patient Overview",
    "Health Profile",
    "Recent Nutrition Logs",
    "Recent Activity Sessions",
    "Today's MET & Activity Level",
    "Search doctors by name or specialty...",
    "Search patients by name or ID...",
    "Pending Approvals",
    "Active Doctors",
    "No doctors found",
    "No patients found",
    "Assigned",
    "Pending",
    "Calls Today",
    "Assigned To:",
    "Unassigned",
    "Currently Online",
    "Online",
    "Offline",
    "Contact Information",
    "Work Statistics",
    "Assigned Patients",
    "No patients assigned to this doctor.",
    "No food logs available for this patient.",
    "No activity sessions available for this patient."
]

all_needed_strings = set(xml_strings + ui_strings + list(existing.keys()))
print(f"Total needed strings: {len(all_needed_strings)}")
