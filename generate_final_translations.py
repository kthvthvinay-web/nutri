import re
import json

# Let's write the complete generator for AppTranslations.kt
def main():
    # Load existing translations
    existing = {}
    with open("app/src/main/java/com/example/AppTranslations.kt", "r") as f:
        content = f.read()

    pattern = r'\"([^\"]+)\"\s*to\s*mapOf\s*\((.*?)\)'
    for match in re.finditer(pattern, content, re.DOTALL):
        key = match.group(1)
        body = match.group(2)
        lang_dict = {}
        for m in re.finditer(r'\"([a-z]{2})\"\s*to\s*\"([^\"]*)\"', body):
            lang_dict[m.group(1)] = m.group(2)
        if lang_dict:
            existing[key] = lang_dict

    with open("all_extracted_strings.txt", "r") as f:
        all_keys = [line.strip() for line in f if line.strip()]

    # Curated medical & clinical translations for any missing phrases
    dictionary = {
        "Overview": {"hi": "अवलोकन", "te": "అవలోకనం", "ta": "கண்ணோட்டம்", "kn": "ಅವಲೋಕನ", "ml": "അവലോകനം", "mr": "आढावा", "bn": "সংক্ষিপ্ত বিবরণ", "gu": "ઝાંખી", "pa": "ਸੰਖੇਪ", "or": "ସମୀକ୍ଷା", "as": "অৱলোকন"},
        "Doctor Management": {"hi": "डॉक्टर प्रबंधन", "te": "వైద్యుల నిర్వహణ", "ta": "மருத்துவர் மேலாண்மை", "kn": "ವೈದ್ಯರ ನಿರ್ವಹಣೆ", "ml": "ഡോക്ടർ മാനേജ്മെന്റ്", "mr": "डॉक्टर व्यवस्थापन", "bn": "ডাক্তার ব্যবস্থাপনা", "gu": "ડોક્ટર સંચાલન", "pa": "ਡਾਕਟਰ ਪ੍ਰਬੰਧਨ", "or": "ଡାକ୍ତର ପରିଚାଳନା", "as": "চিকিৎসক ব্যৱস্থাপনা"},
        "Patient Directory": {"hi": "रोगी निर्देशिका", "te": "రోగుల డైరెక్టరీ", "ta": "நோயாளி அடைவு", "kn": "ರೋಗಿಗಳ ವಿವರ ಕೋಶ", "ml": "രോഗികളുടെ ഡയറക്ടറി", "mr": "रुग्ण निर्देशिका", "bn": "রোগী ডিরেক্টরি", "gu": "દર્દી ડિરેક્ટરી", "pa": "ਮਰੀਜ਼ ਡਾਇਰੈਕਟਰੀ", "or": "ରୋଗୀ ନିର୍ଦ୍ଦେଶିକା", "as": "ৰোগীৰ নিৰ্দেশিকা"},
        "Hospital Analytics": {"hi": "अस्पताल विश्लेषण", "te": "ఆసుపత్రి విశ్లేషణలు", "ta": "மருத்துவமனை பகுப்பாய்வு", "kn": "ಆಸ್ಪತ್ರೆ ವಿಶ್ಲೇಷಣೆ", "ml": "ആശുപത്രി അനലിറ്റിക്സ്", "mr": "रुग्णालय विश्लेषण", "bn": "হাসপাতাল বিশ্লেষণ", "gu": "હોસ્પિટલ એનાલિટિક્સ", "pa": "ਹਸਪਤਾਲ ਵਿਸ਼ਲੇਸ਼ਣ", "or": "ଡାକ୍ତରଖାନା ବିଶ୍ଳେଷଣ", "as": "হাস্পতাল বিশ্লেষণ"},
        "Doctor Details": {"hi": "डॉक्टर का विवरण", "te": "వైద్యుని వివరాలు", "ta": "மருத்துவர் விவரங்கள்", "kn": "ವೈದ್ಯರ ವಿವರಗಳು", "ml": "ഡോക്ടറുടെ വിവരങ്ങൾ", "mr": "डॉक्टर तपशील", "bn": "ডাক্তারের বিবরণ", "gu": "ડોક્ટરની વિગતો", "pa": "ਡਾਕਟਰ ਦੇ ਵੇਰਵੇ", "or": "ଡାକ୍ତରଙ୍କ ବିବରଣୀ", "as": "চিকিৎসকৰ বিৱৰণ"},
        "Patient Overview": {"hi": "रोगी का अवलोकन", "te": "రోగి అవలోకనం", "ta": "நோயாளி கண்ணோட்டம்", "kn": "ರೋಗಿಯ ಅವಲೋಕನ", "ml": "രോഗിയുടെ അവലോകനം", "mr": "रुग्ण आढावा", "bn": "রোগীর সংক্ষিপ্ত বিবরণ", "gu": "દર્દીની ઝાંખી", "pa": "ਮਰੀਜ਼ ਦਾ ਸੰਖੇਪ", "or": "ରୋଗୀ ସମୀକ୍ଷା", "as": "ৰোগীৰ অৱলোকন"},
        "Health Profile": {"hi": "स्वास्थ्य प्रोफ़ाइल", "te": "ఆరోగ్య ప్రొఫైల్", "ta": "சுகாதார சுயவிவரம்", "kn": "ಆರೋಗ್ಯ ಪ್ರೊಫೈಲ್", "ml": "ആരോഗ്യ പ്രൊഫൈൽ", "mr": "आरोग्य प्रोफाइल", "bn": "স্বাস্থ্য প্রোফাইল", "gu": "આરોગ્ય પ્રોફાઇલ", "pa": "ਸਿਹਤ ਪ੍ਰੋਫਾਈਲ", "or": "ସ୍ୱାସ୍ଥ୍ୟ ପ୍ରୋଫାଇଲ୍", "as": "স্বাস্থ্য প্ৰ'ফাইল"},
        "Recent Nutrition Logs": {"hi": "हाल के पोषण लॉग", "te": "ఇటీవలి పోషకాహార లాగ్‌లు", "ta": "சமீபத்திய ஊட்டச்சத்து பதிவுகள்", "kn": "ಇತ್ತೀಚಿನ ಪೌಷ್ಟಿಕಾಂಶ ದಾಖಲೆಗಳು", "ml": "സമീപകാല പോഷകാഹാര ലോഗുകൾ", "mr": "अलीकडील पोषण नोंदी", "bn": "সাম্প্রতিক পুষ্টি লগ", "gu": "તાજેતરના પોષણ લૉગ્સ", "pa": "ਤਾਜ਼ਾ ਪੋਸ਼ਣ ਲੌਗ", "or": "ସାମ୍ପ୍ରତିକ ପୋଷଣ ଲଗ୍", "as": "শেহতীয়া পুষ্টি লগ"},
        "Recent Activity Sessions": {"hi": "हाल के गतिविधि सत्र", "te": "ఇటీవలి కార్యాచరణ సెషన్‌లు", "ta": "சமீபத்திய செயல்பாட்டு அமர்வுகள்", "kn": "ಇತ್ತೀಚಿನ ಚಟುವಟಿಕೆ ಅವಧಿಗಳು", "ml": "സമീപകാല പ്രവർത്തന സെഷനുകൾ", "mr": "अलीकडील क्रियाकलाप सत्रे", "bn": "সাম্প্রতিক কার্যকলাপ সেশন", "gu": "તાજેતરના પ્રવૃત્તિ સત્રો", "pa": "ਤਾਜ਼ਾ ਗਤੀਵਿਧੀ ਸੈਸ਼ਨ", "or": "ସାମ୍ପ୍ରତିକ କାର୍ଯ୍ୟକଳାପ ଅଧିବେଶନ", "as": "শেহতীয়া কাৰ্য্যকলাপ অধিবেশন"},
        "Today's MET & Activity Level": {"hi": "आज का MET और गतिविधि स्तर", "te": "నేటి MET & కార్యాచరణ స్థాయి", "ta": "இன்றைய MET & செயல்பாட்டு நிலை", "kn": "ಇಂದಿನ MET & ಚಟುವಟಿಕೆಯ ಮಟ್ಟ", "ml": "ഇന്നത്തെ MET & പ്രവർത്തന നില", "mr": "आजची MET आणि क्रियाकलाप पातळी", "bn": "আজকের MET এবং কার্যকলাপের স্তর", "gu": "આજનો MET અને પ્રવૃત્તિ સ્તર", "pa": "ਅੱਜ ਦਾ MET ਅਤੇ ਗਤੀਵਿਧੀ ਪੱਧਰ", "or": "ଆଜିର MET ଏବଂ କାର୍ଯ୍ୟକଳାପ ସ୍ତର", "as": "আজিৰ MET আৰু কাৰ্য্যকলাপৰ স্তৰ"},
        "Search doctors by name or specialty...": {"hi": "नाम या विशेषता द्वारा डॉक्टरों को खोजें...", "te": "పేరు లేదా స్పెషాలిటీ ద్వారా వైద్యులను శోధించండి...", "ta": "பெயர் அல்லது சிறப்பு மூலம் மருத்துவர்களைத் தேடுங்கள்...", "kn": "ಹೆಸರು ಅಥವಾ ತಜ್ಞತೆಯ ಮೂಲಕ ವೈದ್ಯರನ್ನು ಹುಡುಕಿ...", "ml": "പേരോ സ്പെഷ്യാലിറ്റിയോ ഉപയോഗിച്ച് ഡോക്ടർമാരെ തിരയുക...", "mr": "नाव किंवा विशेषतेनुसार डॉक्टर शोधा...", "bn": "নাম বা বিশেষত্ব দ্বারা ডাক্তার খুঁজুন...", "gu": "નામ અથવા વિશેષતા દ્વારા ડોકટરો શોધો...", "pa": "ਨਾਮ ਜਾਂ ਵਿਸ਼ੇਸ਼ਤਾ ਦੁਆਰਾ ਡਾਕਟਰਾਂ ਦੀ ਖੋਜ ਕਰੋ...", "or": "ନାମ କିମ୍ବା ବିଶେଷଜ୍ଞତା ଦ୍ୱାରା ଡାକ୍ତରଙ୍କୁ ଖୋଜନ୍ତୁ...", "as": "নাম বা বিশেষজ্ঞতা অনুসৰি চিকিৎসক সন্ধান কৰক..."},
        "Search patients by name or ID...": {"hi": "नाम या आईडी द्वारा रोगियों को खोजें...", "te": "పేరు లేదా ID ద్వారా రోగులను శోధించండి...", "ta": "பெயர் அல்லது ஐடி மூலம் நோயாளிகளைத் தேடுங்கள்...", "kn": "ಹೆಸರು ಅಥವಾ ID ಮೂಲಕ ರೋಗಿಗಳನ್ನು ಹುಡುಕಿ...", "ml": "പേരോ ഐഡിയോ ഉപയോഗിച്ച് രോഗികളെ തിരയുക...", "mr": "नाव किंवा आयडीनुसार रुग्ण शोधा...", "bn": "নাম বা আইডি দ্বারা রোগী খুঁজুন...", "gu": "નામ અથવા ID દ્વારા દર્દીઓ શોધો...", "pa": "ਨਾਮ ਜਾਂ ID ਦੁਆਰਾ ਮਰੀਜ਼ਾਂ ਦੀ ਖੋਜ ਕਰੋ...", "or": "ନାମ କିମ୍ବା ଆଇଡି ଦ୍ୱାରା ରୋଗୀଙ୍କୁ ଖୋଜନ୍ତୁ...", "as": "নাম বা ID দ্বাৰা ৰোগী সন্ধান কৰক..."},
        "Pending Approvals": {"hi": "लंबित स्वीकृतियां", "te": "పెండింగ్ ఆమోదాలు", "ta": "நிலுவையில் உள்ள ஒப்புதல்கள்", "kn": "ಬಾಕಿ ಇರುವ ಅನುಮೋದನೆಗಳು", "ml": "തീർപ്പാക്കാത്ത അംഗീകാരങ്ങൾ", "mr": "प्रलंबित मंजुरी", "bn": "মুলতুবি অনুমোদন", "gu": "બાકી મંજૂરીઓ", "pa": "ਬਕਾਇਆ ਪ੍ਰਵਾਨਗੀਆਂ", "or": "ବକେୟା ଅନୁମୋଦନ", "as": "বাকী থকা অনুমোদন"},
        "Active Doctors": {"hi": "सक्रिय डॉक्टर", "te": "క్రియాశీల వైద్యులు", "ta": "செயலில் உள்ள மருத்துவர்கள்", "kn": "ಸಕ್ರಿಯ ವೈದ್ಯರು", "ml": "സജീവ ഡോക്ടർമാർ", "mr": "सक्रिय डॉक्टर", "bn": "সক্রিয় ডাক্তার", "gu": "સક્રિય ડોકટરો", "pa": "ਸਰਗਰਮ ਡਾਕਟਰ", "or": "ସକ୍ରିୟ ଡାକ୍ତର", "as": "সক্ৰিয় চিকিৎসক"},
        "No doctors found": {"hi": "कोई डॉक्टर नहीं मिला", "te": "వైద్యులు కనుగొనబడలేదు", "ta": "மருத்துவர்கள் காணப்படவில்லை", "kn": "ಯಾವುದೇ ವೈದ್ಯರು ಕಂಡುಬಂದಿಲ್ಲ", "ml": "ഡോക്ടർമാരെ കണ്ടെത്തിയില്ല", "mr": "कोणतेही डॉक्टर आढळले नाहीत", "bn": "কোন ডাক্তার পাওয়া যায়নি", "gu": "કોઈ ડોક્ટર મળ્યા નથી", "pa": "ਕੋਈ ਡਾਕਟਰ ਨਹੀਂ ਮਿਲਿਆ", "or": "କୌଣସି ଡାକ୍ତର ମିଳିଲେ ନାହିଁ", "as": "কোনো চিকিৎসক পোৱা নগল"},
        "No patients found": {"hi": "कोई रोगी नहीं मिला", "te": "రోగులు కనుగొనబడలేదు", "ta": "நோயாளிகள் காணப்படவில்லை", "kn": "ಯಾವುದೇ ರೋಗಿಗಳು ಕಂಡುಬಂದಿಲ್ಲ", "ml": "രോഗികളെ കണ്ടെത്തിയില്ല", "mr": "कोणतेही रुग्ण आढळले नाहीत", "bn": "কোন রোগী পাওয়া যায়নি", "gu": "કોઈ દર્દી મળ્યા નથી", "pa": "ਕੋਈ ਮਰੀਜ਼ ਨਹੀਂ ਮਿਲਿਆ", "or": "କୌଣସି ରୋଗୀ ମିଳିଲେ ନାହିଁ", "as": "কোনো ৰোগী পোৱা নগল"},
        "Assigned": {"hi": "सौंपा गया", "te": "కేటాయించబడింది", "ta": "ஒதுக்கப்பட்டது", "kn": "ನಿಯೋಜಿಸಲಾಗಿದೆ", "ml": "നിയോഗിച്ചു", "mr": "नियुक्त", "bn": "বরাদ্দকৃত", "gu": "સોંપાયેલ", "pa": "ਸੌਂਪਿਆ ਗਿਆ", "or": "ନ୍ୟସ୍ତ", "as": "নিয়োগ কৰা হৈছে"},
        "Pending": {"hi": "लंबित", "te": "పెండింగ్‌లో ఉంది", "ta": "நிலுவையில் உள்ளது", "kn": "ಬಾಕಿ ಇದೆ", "ml": "തീർപ്പാക്കാനുണ്ട്", "mr": "प्रलंबित", "bn": "মুলতুবি", "gu": "બાકી", "pa": "ਬਕਾਇਆ", "or": "ବକେୟା", "as": "বাকী আছে"},
        "Calls Today": {"hi": "आज के कॉल", "te": "నేటి కాల్స్", "ta": "இன்றைய அழைப்புகள்", "kn": "ಇಂದಿನ ಕರೆಗಳು", "ml": "ഇന്നത്തെ കോളുകൾ", "mr": "आजचे कॉल्स", "bn": "আজকের কল", "gu": "આજના કૉલ્સ", "pa": "ਅੱਜ ਦੀਆਂ ਕਾਲਾਂ", "or": "ଆଜିର କଲ୍", "as": "আজিৰ কলসমূহ"},
        "Assigned To:": {"hi": "को सौंपा गया:", "te": "దీనికి కేటాయించబడింది:", "ta": "ஒதுக்கப்பட்டது:", "kn": "ಇವರಿಗೆ ನಿಯೋಜಿಸಲಾಗಿದೆ:", "ml": "ഇവർക്ക് നൽകി:", "mr": "यांना नियुक्त:", "bn": "বরাদ্দ:", "gu": "ને સોંપાયેલ:", "pa": "ਨੂੰ ਸੌਂਪਿਆ ਗਿਆ:", "or": "ନ୍ୟସ୍ତ କରାଯାଇଛି:", "as": "নিয়োগ কৰা হৈছে:"},
        "Unassigned": {"hi": "अनअसाइन किया गया", "te": "కేటాయించబడలేదు", "ta": "ஒதுக்கப்படவில்லை", "kn": "ನಿಯೋಜಿಸಲಾಗಿಲ್ಲ", "ml": "നിയോഗിച്ചിട്ടില്ല", "mr": "अनियुक्त", "bn": "অনির্ধারিত", "gu": "સોંપાયેલ નથી", "pa": "ਅਣ-ਨਿਰਧਾਰਤ", "or": "ଅନ୍ୟସ୍ତ", "as": "অনিৰ্ধাৰিত"},
        "Currently Online": {"hi": "वर्तमान में ऑनलाइन", "te": "ప్రస్తుతం ఆన్‌లైన్‌లో ఉన్నారు", "ta": "தற்போது ஆன்லைனில் உள்ளார்", "kn": "ಪ್ರಸ್ತುತ ಆನ್‌ಲೈನ್‌ನಲ್ಲಿದ್ದಾರೆ", "ml": "നിലവിൽ ഓൺലൈനിലാണ്", "mr": "सध्या ऑनलाइन", "bn": "বর্তমানে অনলাইন", "gu": "હાલમાં ઓનલાઇન", "pa": "ਵਰਤਮਾਨ ਵਿੱਚ ਆਨਲਾਈਨ", "or": "ବର୍ତ୍ତମାନ ଅନଲାଇନ୍", "as": "বৰ্তমানে অনলাইন"},
        "Online": {"hi": "ऑनलाइन", "te": "ఆన్‌లైన్", "ta": "ஆன்லைன்", "kn": "ಆನ್‌ಲೈನ್", "ml": "ഓൺലൈൻ", "mr": "ऑनलाइन", "bn": "অনলাইন", "gu": "ઓનલાઇન", "pa": "ਆਨਲਾਈਨ", "or": "ଅନଲାଇନ୍", "as": "অনলাইন"},
        "Offline": {"hi": "ऑफ़लाइन", "te": "ఆఫ్‌లైన్", "ta": "ஆஃப்லைன்", "kn": "ಆಫ್‌ಲೈನ್", "ml": "ഓഫ്‌ലൈൻ", "mr": "ऑफलाइन", "bn": "অফলাইন", "gu": "ઓફલાઇન", "pa": "ਆਫ਼ਲਾਈਨ", "or": "ଅଫଲାଇନ୍", "as": "অফলাইন"},
        "Contact Information": {"hi": "संपर्क जानकारी", "te": "సంప్రదింపు సమాచారం", "ta": "தொடர்பு தகவல்", "kn": "ಸಂಪರ್ಕ ಮಾಹಿತಿ", "ml": "ബന്ധപ്പെടാനുള്ള വിവരങ്ങൾ", "mr": "संपर्क माहिती", "bn": "যোগাযোগের তথ্য", "gu": "સંપર્ક માહિતી", "pa": "ਸੰਪਰਕ ਜਾਣਕਾਰੀ", "or": "ଯୋଗାଯୋଗ ସୂଚନା", "as": "যোগাযোগৰ তথ্য"},
        "Work Statistics": {"hi": "कार्य सांख्यिकी", "te": "పని గణాంకాలు", "ta": "பணி புள்ளிவிவரங்கள்", "kn": "ಕೆಲಸದ ಅಂಕಿಅಂಶಗಳು", "ml": "ജോലി സ്ഥിതിവിവരക്കണക്കുകൾ", "mr": "कार्य आकडेवारी", "bn": "কাজের পরিসংখ্যান", "gu": "કાર્ય આંકડા", "pa": "ਕੰਮ ਦੇ ਅੰਕੜੇ", "or": "କାର୍ଯ୍ୟ ପରିସଂଖ୍ୟାନ", "as": "কামৰ পৰিসংখ্যা"},
        "Assigned Patients": {"hi": "सौंपे गए रोगी", "te": "కేటాయించిన రోగులు", "ta": "ஒதுக்கப்பட்ட நோயாளிகள்", "kn": "ನಿಯೋಜಿಸಲಾದ ರೋಗಿಗಳು", "ml": "നിയോഗിച്ച രോഗികൾ", "mr": "नियुक्त रुग्ण", "bn": "বরাদ্দকৃত রোগী", "gu": "સોંપાયેલ દર્દીઓ", "pa": "ਸੌਂਪੇ ਗਏ ਮਰੀਜ਼", "or": "ନ୍ୟସ୍ତ ରୋଗୀ", "as": "নিয়োগ কৰা ৰোগীসকল"},
        "No patients assigned to this doctor.": {"hi": "इस डॉक्टर को कोई मरीज नहीं सौंपा गया है।", "te": "ఈ వైద్యుడికి రోగులెవరూ కేటాయించబడలేదు.", "ta": "இந்த மருத்துவருக்கு எந்த நோயாளியும் ஒதுக்கப்படவில்லை.", "kn": "ಈ ವೈದ್ಯರಿಗೆ ಯಾವುದೇ ರೋಗಿಗಳನ್ನು ನಿಯೋಜಿಸಲಾಗಿಲ್ಲ.", "ml": "ഈ ഡോക്ടർക്ക് രോഗികളെയൊന്നും ചുമതലപ്പെടുത്തിയിട്ടില്ല.", "mr": "या डॉक्टरांकडे कोणताही रुग्ण नियुक्त नाही.", "bn": "এই ডাক্তারের কাছে কোন রোগী বরাদ্দ করা হয়নি।", "gu": "આ ડૉક્ટરને કોઈ દર્દી ફાળવવામાં આવ્યા નથી.", "pa": "ਇਸ ਡਾਕਟਰ ਨੂੰ ਕੋਈ ਮਰੀਜ਼ ਨਹੀਂ ਸੌਂਪਿਆ ਗਿਆ।", "or": "ଏହି ଡାକ୍ତରଙ୍କୁ କୌଣସି ରୋଗୀ ନ୍ୟସ୍ତ କରାଯାଇ ନାହିଁ।", "as": "এই চিকিৎসকৰ ওচৰত কোনো ৰোগী নিয়োগ কৰা হোৱা নাই।"},
        "No food logs available for this patient.": {"hi": "इस मरीज के लिए कोई भोजन लॉग उपलब्ध नहीं है।", "te": "ఈ రోగి కోసం ఆహార లాగ్‌లు ఏవీ అందుబాటులో లేవు.", "ta": "இந்த நோயாளிக்கு உணவுப் பதிவுகள் எதுவும் கிடைக்கவில்லை.", "kn": "ಈ ರೋಗಿಗೆ ಯಾವುದೇ ಆಹಾರ ದಾಖಲೆಗಳು ಲಭ್ಯವಿಲ್ಲ.", "ml": "ഈ രോഗിക്ക് ഭക്ഷണ ലോഗുകളൊന്നും ലഭ്യമല്ല.", "mr": "या रुग्णासाठी कोणतीही अन्न नोंद उपलब्ध नाही.", "bn": "এই রোগীর জন্য কোন খাদ্য লগ উপলব্ধ নেই।", "gu": "આ દર્દી માટે કોઈ ફૂડ લૉગ્સ ઉપલબ્ધ નથી.", "pa": "ਇਸ ਮਰੀਜ਼ ਲਈ ਕੋਈ ਭੋਜਨ ਲੌਗ ਉਪਲਬਧ ਨਹੀਂ ਹੈ।", "or": "ଏହି ରୋଗୀ ପାଇଁ କୌଣସି ଖାଦ୍ୟ ଲଗ୍ ଉପଲବ୍ଧ ନାହିଁ।", "as": "এই ৰোগীৰ বাবে কোনো খাদ্য লগ উপলব্ধ নাই।"},
        "No activity sessions available for this patient.": {"hi": "इस मरीज के लिए कोई गतिविधि सत्र उपलब्ध नहीं है।", "te": "ఈ రోగి కోసం కార్యాచరణ సెషన్‌లు ఏవీ అందుబాటులో లేవు.", "ta": "இந்த நோயாளிக்கு எந்த செயல்பாட்டு அமர்வுகளும் கிடைக்கவில்லை.", "kn": "ಈ ರೋಗಿಗೆ ಯಾವುದೇ ಚಟುವಟಿಕೆ ಅವಧಿಗಳು ಲಭ್ಯವಿಲ್ಲ.", "ml": "ഈ രോഗിക്ക് പ്രവർത്തന സെഷനുകളൊന്നും ലഭ്യമല്ല.", "mr": "या रुग्णासाठी कोणतेही क्रियाकलाप सत्र उपलब्ध नाही.", "bn": "এই রোগীর জন্য কোন কার্যকলাপ সেশন উপলব্ধ নেই।", "gu": "આ દર્દી માટે કોઈ પ્રવૃત્તિ સત્રો ઉપલબ્ધ નથી.", "pa": "ਇਸ ਮਰੀਜ਼ ਲਈ ਕੋਈ ਗਤੀਵਿਧੀ ਸੈਸ਼ਨ ਉਪਲਬਧ ਨਹੀਂ ਹੈ।", "or": "ଏହି ରୋଗୀ ପାଇଁ କୌଣସି କାର୍ଯ୍ୟକଳାପ ଅଧିବେଶନ ଉପଲବ୍ଧ ନାହିଁ।", "as": "এই ৰোগীৰ বাবে কোনো কাৰ্য্যকলাপ অধিবেশন উপলব্ধ নাই।"},
        "Logged today's activity session with %s METs!": {"hi": "आज का गतिविधि सत्र %s METs के साथ दर्ज किया गया!", "te": "నేటి కార్యాచరణ సెషన్ %s METs తో లాగ్ చేయబడింది!", "ta": "இன்றைய செயல்பாட்டு அமர்வு %s METs உடன் பதிவு செய்யப்பட்டது!", "kn": "ಇಂದಿನ ಚಟುವಟಿಕೆ ಅವಧಿಯನ್ನು %s METs ನೊಂದಿಗೆ ದಾಖಲಿಸಲಾಗಿದೆ!", "ml": "ഇന്നത്തെ പ്രവർത്തന സെഷൻ %s METs ഉപയോഗിച്ച് രേഖപ്പെടുത്തി!", "mr": "आजचे क्रियाकलाप सत्र %s METs सह नोंदवले गेले!", "bn": "আজকের কার্যকলাপ সেশন %s METs সহ রেকর্ড করা হয়েছে!", "gu": "આજનું પ્રવૃત્તિ સત્ર %s METs સાથે લૉગ થયું!", "pa": "ਅੱਜ ਦਾ ਗਤੀਵਿਧੀ ਸੈਸ਼ਨ %s METs ਨਾਲ ਦਰਜ ਕੀਤਾ ਗਿਆ!", "or": "ଆଜିର କାର୍ଯ୍ୟକଳାପ ଅଧିବେଶନ %s METs ସହିତ ଲଗ୍ ହୋଇଛି!", "as": "আজিৰ কাৰ্য্যকলাপ অধিবেশন %s METs সৈতে সংৰক্ষণ কৰা হৈছে!"},
        "Please enter valid blood sugar values for both Before and After meal tests.": {"hi": "कृपया भोजन से पहले और बाद दोनों परीक्षणों के लिए मान्य रक्त शर्करा मान दर्ज करें।", "te": "దయచేసి భోజనానికి ముందు మరియు తర్వాత పరీక్షల రెండింటికీ చెల్లుబాటు అయ్యే రక్తంలో చక్కెర విలువలను నమోదు చేయండి.", "ta": "உணவுக்கு முன் மற்றும் பின் ஆகிய இரு பரிசோதனைகளுக்கும் செல்லுபடியாகும் இரத்த சர்க்கரை அளவை உள்ளிடவும்.", "kn": "ದಯವಿಟ್ಟು ಊಟಕ್ಕೆ ಮುಂಚೆ ಮತ್ತು ನಂತರದ ಪರೀಕ್ಷೆಗಳೆರಡಕ್ಕೂ ಮಾನ್ಯವಾದ ರಕ್ತದ ಸಕ್ಕರೆ ಮೌಲ್ಯಗಳನ್ನು ನಮೂದಿಸಿ.", "ml": "ഭക്ഷണത്തിന് മുമ്പും ശേഷവുമുള്ള പരിശോധനകൾക്ക് സാധുവായ രക്തത്തിലെ പഞ്ചസാരയുടെ അളവ് നൽകുക.", "mr": "कृपया जेवणापूर्वी आणि नंतरच्या दोन्ही चाचण्यांसाठी वैध रक्त शर्करा मूल्ये प्रविष्ट करा.", "bn": "অনুগ্রহ করে খাবারের আগে এবং পরে উভয় পরীক্ষার জন্য সঠিক রক্তের শর্করার মান লিখুন।", "gu": "કૃપા કરીને ભોજન પહેલાં અને પછી બંને પરીક્ષણો માટે માન્ય બ્લડ સુગર મૂલ્યો દાખલ કરો.", "pa": "ਕਿਰਪਾ ਕਰਕੇ ਭੋਜਨ ਤੋਂ ਪਹਿਲਾਂ ਅਤੇ ਬਾਅਦ ਦੇ ਦੋਵਾਂ ਟੈਸਟਾਂ ਲਈ ਵੈਧ ਬਲੱਡ ਸ਼ੂਗਰ ਦੇ ਮੁੱਲ ਦਾਖਲ ਕਰੋ।", "or": "ଦୟାକରି ଖାଇବା ପୂର୍ବରୁ ଏବଂ ପରେ ଉଭୟ ପରୀକ୍ଷା ପାଇଁ ବୈଧ ରକ୍ତ ଶର୍କରା ମୂଲ୍ୟ ପ୍ରବେଶ କରନ୍ତୁ।", "as": "অনুগ্ৰহ কৰি আহাৰৰ আগৰ আৰু পিছৰ দুয়োটা পৰীক্ষাৰ বাবে বৈধ ৰক্ত শৰ্কৰাৰ মান দিয়ক।"},
        "Blood sugar reading saved successfully!": {"hi": "रक्त शर्करा रीडिंग सफलतापूर्वक सहेजी गई!", "te": "రక్తంలో చక్కెర రీడింగ్ విజయవంతంగా సేవ్ చేయబడింది!", "ta": "இரத்த சர்க்கரை அளவு வெற்றிகரமாக சேமிக்கப்பட்டது!", "kn": "ರಕ್ತದ ಸಕ್ಕರೆ ರೀಡಿಂಗ್ ಯಶಸ್ವಿಯಾಗಿ ಉಳಿಸಲಾಗಿದೆ!", "ml": "രക്തത്തിലെ പഞ്ചസാരയുടെ അളവ് വിജയകരമായി സംരക്ഷിച്ചു!", "mr": "रक्त शर्करा रीडिंग यशस्वीरित्या जतन केले!", "bn": "রক্তের শর্করার রিডিং সফলভাবে সংরক্ষিত হয়েছে!", "gu": "બ્લડ સુગર રીડિંગ સફળતાપૂર્વક સાચવવામાં આવ્યું!", "pa": "ਬਲੱਡ ਸ਼ੂਗਰ ਰੀਡਿੰਗ ਸਫਲਤਾਪੂਰਵਕ ਸੁਰੱਖਿਅਤ ਕੀਤੀ ਗਈ!", "or": "ରକ୍ତ ଶର୍କରା ରିଡିଂ ସଫଳତାର ସହିତ ସାଇତା ଗଲା!", "as": "ৰক্ত শৰ্কৰাৰ ৰিডিঙ সফলতাৰে সংৰক্ষণ কৰা হ'ল!"},
        "Daily stats reset successfully!": {"hi": "दैनिक आंकड़े सफलतापूर्वक रीसेट किए गए!", "te": "రోజువారీ గణాంకాలు విజయవంతంగా రీసెట్ చేయబడ్డాయి!", "ta": "தினசரி புள்ளிவிவரங்கள் வெற்றிகரமாக மீட்டமைக்கப்பட்டன!", "kn": "ದೈನಂದಿನ ಅಂಕಿಅಂಶಗಳನ್ನು ಯಶಸ್ವಿಯಾಗಿ ಮರುಹೊಂದಿಸಲಾಗಿದೆ!", "ml": "പ്രതിദിന സ്ഥിതിവിവരക്കണക്കുകൾ വിജയകരമായി പുനഃക്രമീകരിച്ചു!", "mr": "दैनिक आकडेवारी यशस्वीरित्या रीसेट केली!", "bn": "দৈনিক পরিসংখ্যান সফলভাবে পুনরায় সেট করা হয়েছে!", "gu": "દૈનિક આંકડા સફળતાપૂર્વક રીસેટ થયા!", "pa": "ਰੋਜ਼ਾਨਾ ਅੰਕੜੇ ਸਫਲਤਾਪੂਰਵਕ ਰੀਸੈਟ ਕੀਤੇ ਗਏ!", "or": "ଦୈନିକ ପରିସଂଖ୍ୟାନ ସଫଳତାର ସହିତ ରିସେଟ୍ ହେଲା!", "as": "দৈনন্দিন পৰিসংখ্যা সফলতাৰে ৰিছেট কৰা হ'ল!"},
        "NutriMonitor Activity Tracking": {"hi": "न्यूट्रिमॉनीटर गतिविधि ट्रैकिंग", "te": "న్యూట్రిమానిటర్ కార్యాచరణ ట్రాకింగ్", "ta": "நியூட்ரிமானிட்டர் செயல்பாட்டு கண்காணிப்பு", "kn": "ನ್ಯೂಟ್ರಿಮಾನಿಟರ್ ಚಟುವಟಿಕೆ ಟ್ರ್ಯಾಕಿಂಗ್", "ml": "ന്യൂട്രിമോണിറ്റർ പ്രവർത്തന ട്രാക്കിംഗ്", "mr": "न्यूट्रिमॉनीटर क्रियाकलाप ट्रॅकिंग", "bn": "নিউট্রিমনিটর কার্যকলাপ ট্র্যাকিং", "gu": "ન્યુટ્રિમોનિટર પ્રવૃત્તિ ટ્રેકિંગ", "pa": "ਨਿਊਟ੍ਰੀਮਾਨੀਟਰ ਗਤੀਵਿਧੀ ਟਰੈਕਿੰਗ", "or": "ନ୍ୟୁଟ୍ରିମନିଟର କାର୍ଯ୍ୟକଳାପ ଟ୍ରାକିଂ", "as": "নিউত্ৰিমনিটৰ কাৰ্য্যকলাপ অনুসৰণ"},
        "NutriMonitor Alerts": {"hi": "न्यूट्रिमॉनीटर अलर्ट", "te": "న్యూట్రిమానిటర్ హెచ్చరికలు", "ta": "நியூட்ரிமானிட்டர் விழிப்பூட்டல்கள்", "kn": "ನ್ಯೂಟ್ರಿಮಾನಿಟರ್ ಎಚ್ಚರಿಕೆಗಳು", "ml": "ന്യൂട്രിമോണിറ്റർ അലേർട്ടുകൾ", "mr": "न्यूट्रिमॉनीटर सूचना", "bn": "নিউট্রিমনিটর সতর্কতা", "gu": "ન્યુટ્રિમોનિટર ચેતવણીઓ", "pa": "ਨਿਊਟ੍ਰੀਮਾਨੀਟਰ ਚੇਤਾਵਨੀਆਂ", "or": "ନ୍ୟୁଟ୍ରିମନିଟର ସତର୍କତା", "as": "নিউত্ৰিমনিটৰ সতৰ্কবাৰ্তা"}
    }

    # Merge existing and dictionary
    merged = {}
    merged.update(existing)
    merged.update(dictionary)

    # Let's write out the complete AppTranslations.kt file
    code_lines = []
    code_lines.append("package com.example")
    code_lines.append("")
    code_lines.append("data class LanguageOption(")
    code_lines.append("    val code: String,")
    code_lines.append("    val title: String,")
    code_lines.append("    val nativeTitle: String,")
    code_lines.append("    val flag: String")
    code_lines.append(")")
    code_lines.append("")
    code_lines.append("object AppTranslations {")
    code_lines.append("    val SUPPORTED_LANGUAGES = listOf(")
    code_lines.append('        LanguageOption("en", "English", "English", "🇬🇧"),')
    code_lines.append('        LanguageOption("hi", "Hindi", "हिन्दी", "🇮🇳"),')
    code_lines.append('        LanguageOption("te", "Telugu", "తెలుగు", "🇮🇳"),')
    code_lines.append('        LanguageOption("ta", "Tamil", "தமிழ்", "🇮🇳"),')
    code_lines.append('        LanguageOption("kn", "Kannada", "ಕನ್ನಡ", "🇮🇳"),')
    code_lines.append('        LanguageOption("ml", "Malayalam", "മലയാളം", "🇮🇳"),')
    code_lines.append('        LanguageOption("mr", "Marathi", "मराठी", "🇮🇳"),')
    code_lines.append('        LanguageOption("bn", "Bengali", "বাংলা", "🇮🇳"),')
    code_lines.append('        LanguageOption("gu", "Gujarati", "ગુજરાતી", "🇮🇳"),')
    code_lines.append('        LanguageOption("pa", "Punjabi", "ਪੰਜਾਬੀ", "🇮🇳"),')
    code_lines.append('        LanguageOption("or", "Odia", "ଓଡ଼ିଆ", "🇮🇳"),')
    code_lines.append('        LanguageOption("as", "Assamese", "অসমীয়া", "🇮🇳")')
    code_lines.append("    )")
    code_lines.append("")
    code_lines.append("    val translations: Map<String, Map<String, String>> = mapOf(")

    # Write each translation
    keys_sorted = sorted(merged.keys())
    for k in keys_sorted:
        v = merged[k]
        escaped_key = k.replace('\\', '\\\\').replace('"', '\\"').replace('\n', '\\n')
        entries = []
        for lang_code in ["hi", "te", "ta", "kn", "ml", "mr", "bn", "gu", "pa", "or", "as"]:
            if lang_code in v:
                val = v[lang_code].replace('\\', '\\\\').replace('"', '\\"').replace('\n', '\\n')
                entries.append(f'"{lang_code}" to "{val}"')
        if entries:
            code_lines.append(f'        "{escaped_key}" to mapOf({", ".join(entries)}),')

    code_lines.append("    )")
    code_lines.append("")
    code_lines.append("    fun translate(text: String, langCode: String = LocalizationManager.globalLanguageCode): String {")
    code_lines.append('        if (langCode == "en" || text.isBlank()) return text')
    code_lines.append("")
    code_lines.append("        // 1. Direct match")
    code_lines.append("        val direct = translations[text]?.get(langCode)")
    code_lines.append("        if (!direct.isNullOrBlank()) return direct")
    code_lines.append("")
    code_lines.append("        // 2. Trimmed match")
    code_lines.append("        val trimmed = text.trim()")
    code_lines.append("        val trimmedMatch = translations[trimmed]?.get(langCode)")
    code_lines.append("        if (!trimmedMatch.isNullOrBlank()) {")
    code_lines.append("            val leading = text.takeWhile { it.isWhitespace() }")
    code_lines.append("            val trailing = text.takeLastWhile { it.isWhitespace() }")
    code_lines.append('            return "$leading$trimmedMatch$trailing"')
    code_lines.append("        }")
    code_lines.append("")
    code_lines.append("        // 3. Case-insensitive match")
    code_lines.append("        val caseMatch = translations.entries.firstOrNull { it.key.equals(trimmed, ignoreCase = true) }?.value?.get(langCode)")
    code_lines.append("        if (!caseMatch.isNullOrBlank()) return caseMatch")
    code_lines.append("")
    code_lines.append("        // 4. Dynamic metric & status patterns")
    code_lines.append('        if (trimmed.endsWith(" kcal")) {')
    code_lines.append('            val num = trimmed.removeSuffix(" kcal")')
    code_lines.append('            val unit = translations["kcal"]?.get(langCode) ?: "kcal"')
    code_lines.append('            return "$num $unit"')
    code_lines.append("        }")
    code_lines.append('        if (trimmed.endsWith(" METs")) {')
    code_lines.append('            val num = trimmed.removeSuffix(" METs")')
    code_lines.append('            val unit = translations["METs"]?.get(langCode) ?: "METs"')
    code_lines.append('            return "$num $unit"')
    code_lines.append("        }")
    code_lines.append('        if (trimmed.endsWith(" MET-mins")) {')
    code_lines.append('            val num = trimmed.removeSuffix(" MET-mins")')
    code_lines.append('            val unit = translations["MET-mins"]?.get(langCode) ?: "MET-mins"')
    code_lines.append('            return "$num $unit"')
    code_lines.append("        }")
    code_lines.append('        if (trimmed.endsWith(" mg/dL")) {')
    code_lines.append('            val num = trimmed.removeSuffix(" mg/dL")')
    code_lines.append('            val unit = translations["mg/dL"]?.get(langCode) ?: "mg/dL"')
    code_lines.append('            return "$num $unit"')
    code_lines.append("        }")
    code_lines.append('        if (trimmed.endsWith(" steps")) {')
    code_lines.append('            val num = trimmed.removeSuffix(" steps")')
    code_lines.append('            val unit = translations["steps"]?.get(langCode) ?: "steps"')
    code_lines.append('            return "$num $unit"')
    code_lines.append("        }")
    code_lines.append('        if (trimmed.startsWith("Fasting: ")) {')
    code_lines.append('            val rest = trimmed.removePrefix("Fasting: ")')
    code_lines.append('            val prefix = translations["Fasting"]?.get(langCode) ?: "Fasting"')
    code_lines.append('            return "$prefix: $rest"')
    code_lines.append("        }")
    code_lines.append('        if (trimmed.startsWith("Post-meal: ")) {')
    code_lines.append('            val rest = trimmed.removePrefix("Post-meal: ")')
    code_lines.append('            val prefix = translations["Post-meal"]?.get(langCode) ?: "Post-meal"')
    code_lines.append('            return "$prefix: $rest"')
    code_lines.append("        }")
    code_lines.append('        if (trimmed.startsWith("Note: ")) {')
    code_lines.append('            val rest = trimmed.removePrefix("Note: ")')
    code_lines.append('            val prefix = translations["Note"]?.get(langCode) ?: "Note"')
    code_lines.append('            return "$prefix: $rest"')
    code_lines.append("        }")
    code_lines.append("")
    code_lines.append("        return text")
    code_lines.append("    }")
    code_lines.append("}")
    code_lines.append("")

    with open("app/src/main/java/com/example/AppTranslations.kt", "w") as f:
        f.write("\n".join(code_lines))

    print("Wrote AppTranslations.kt with", len(keys_sorted), "keys.")

if __name__ == "__main__":
    main()
