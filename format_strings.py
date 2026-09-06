import re
import xml.etree.ElementTree as ET

new_strings_en = {
    "str_create_role_account": "Create %s Account",
    "str_sent_date_time": "Sent: %1$s %2$s",
    "str_steps_count": "%d steps",
    "str_send_reminder": "Send Direct Reminder to %s",
    "str_approvals_count": "Approvals (%d)",
    "str_support_count": "Support (%d)",
    "str_credential_email": "Credential Email: %s",
    "str_prof_role_specialty": "Professional Role Specialty: %s",
    "str_clinic_access_keys": "Clinic Access Keys: %s",
    "str_status_activity": "Status: %s",
    "str_steps_label": "Steps: %d",
    "str_walking_jogging": "Walking: %1$s | Jogging: %2$s",
    "str_sitting_standing": "Sitting: %1$s | Standing: %2$s",
    "str_pending_approvals_count": "Pending Approvals (%d)",
    "str_active_doctors_count": "Active Doctors (%d)",
    "str_id_label": "ID: %s",
    "str_doc_patients": "%d",
    "str_pending_doc_patients": "%d",
    "str_doc_calls_today": "%d"
}

new_strings_hi = {
    "str_create_role_account": "%s खाता बनाएँ",
    "str_sent_date_time": "भेजा गया: %1$s %2$s",
    "str_steps_count": "%d कदम",
    "str_send_reminder": "%s को सीधा रिमाइंडर भेजें",
    "str_approvals_count": "अनुमोदन (%d)",
    "str_support_count": "सहायता (%d)",
    "str_credential_email": "क्रेडेंशियल ईमेल: %s",
    "str_prof_role_specialty": "व्यावसायिक भूमिका विशेषता: %s",
    "str_clinic_access_keys": "क्लिनिक एक्सेस कुंजियाँ: %s",
    "str_status_activity": "स्थिति: %s",
    "str_steps_label": "कदम: %d",
    "str_walking_jogging": "चलना: %1$s | दौड़ना: %2$s",
    "str_sitting_standing": "बैठना: %1$s | खड़ा होना: %2$s",
    "str_pending_approvals_count": "लंबित अनुमोदन (%d)",
    "str_active_doctors_count": "सक्रिय डॉक्टर (%d)",
    "str_id_label": "आईडी: %s",
    "str_doc_patients": "%d",
    "str_pending_doc_patients": "%d",
    "str_doc_calls_today": "%d"
}

def append_to_xml(file_path, strings_dict):
    try:
        tree = ET.parse(file_path)
        root = tree.getroot()
        existing_names = {child.attrib.get('name') for child in root.findall('string')}
        for k, v in strings_dict.items():
            if k not in existing_names:
                elem = ET.Element("string", name=k)
                elem.text = v.replace("'", r"\'").replace('"', r'\"').replace('\n', r'\n')
                root.append(elem)
        tree.write(file_path, encoding='utf-8', xml_declaration=True)
    except Exception as e:
        print(f"Error processing {file_path}: {e}")

append_to_xml('app/src/main/res/values/strings.xml', new_strings_en)
append_to_xml('app/src/main/res/values-hi/strings.xml', new_strings_hi)

# Now, we need to replace these patterns in MainActivity.kt
with open('app/src/main/java/com/example/MainActivity.kt', 'r', encoding='utf-8') as f:
    content = f.read()

replacements = [
    ('Text("Create ${selectedRole.lowercase().replaceFirstChar { it.titlecase() }} Account"', 'Text(stringResource(R.string.str_create_role_account, selectedRole.lowercase().replaceFirstChar { it.titlecase() })'),
    ('Text("Sent: ${r.formattedDate} ${r.formattedTime}"', 'Text(stringResource(R.string.str_sent_date_time, r.formattedDate, r.formattedTime)'),
    ('Text("${patient.dailySteps} steps"', 'Text(stringResource(R.string.str_steps_count, patient.dailySteps)'),
    ('Text("Send Direct Reminder to ${targetPatient.name}"', 'Text(stringResource(R.string.str_send_reminder, targetPatient.name)'),
    ('Text("Approvals (${doctors.filter { !it.approved }.size})"', 'Text(stringResource(R.string.str_approvals_count, doctors.filter { !it.approved }.size)'),
    ('Text("Support ($pendingRequestsCount)"', 'Text(stringResource(R.string.str_support_count, pendingRequestsCount)'),
    ('Text("Credential Email: ${doc.email}"', 'Text(stringResource(R.string.str_credential_email, doc.email)'),
    ('Text("Professional Role Specialty: ${doc.clinicSpecialty}"', 'Text(stringResource(R.string.str_prof_role_specialty, doc.clinicSpecialty)'),
    ('Text("Clinic Access Keys: ${doc.email}"', 'Text(stringResource(R.string.str_clinic_access_keys, doc.email)'),
    ('Text("Status: $currentActivity"', 'Text(stringResource(R.string.str_status_activity, currentActivity)'),
    ('Text("Steps: $sessionSteps"', 'Text(stringResource(R.string.str_steps_label, sessionSteps)'),
    ('Text("Walking: ${formatSecsToString(walkingSeconds)} | Jogging: ${formatSecsToString(joggingSeconds)}"', 'Text(stringResource(R.string.str_walking_jogging, formatSecsToString(walkingSeconds), formatSecsToString(joggingSeconds))'),
    ('Text("Sitting: ${formatSecsToString(sittingSeconds)} | Standing: ${formatSecsToString(standingSeconds)}"', 'Text(stringResource(R.string.str_sitting_standing, formatSecsToString(sittingSeconds), formatSecsToString(standingSeconds))'),
    ('Text("Pending Approvals (${pendingDoctors.size})"', 'Text(stringResource(R.string.str_pending_approvals_count, pendingDoctors.size)'),
    ('Text("Active Doctors (${activeDoctors.size})"', 'Text(stringResource(R.string.str_active_doctors_count, activeDoctors.size)'),
    ('Text("ID: ${pat.patientId ?: "', 'Text(stringResource(R.string.str_id_label, pat.patientId ?: "'),
    ('Text("ID: ${patient.patientId ?: "', 'Text(stringResource(R.string.str_id_label, patient.patientId ?: "'),
    ('Text("$docPatients"', 'Text(stringResource(R.string.str_doc_patients, docPatients)'),
    ('Text("$pendingDocPatients"', 'Text(stringResource(R.string.str_pending_doc_patients, pendingDocPatients)'),
    ('Text("$docCallsToday"', 'Text(stringResource(R.string.str_doc_calls_today, docCallsToday)')
]

for old, new in replacements:
    content = content.replace(old, new)

with open('app/src/main/java/com/example/MainActivity.kt', 'w', encoding='utf-8') as f:
    f.write(content)
