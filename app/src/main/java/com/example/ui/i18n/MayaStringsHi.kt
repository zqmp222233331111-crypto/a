package com.example.ui.i18n

import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.SubAgentRole
import com.example.model.UserGender
import com.example.model.VoiceEmotionPreset
import com.example.model.VoiceEngineMode
import com.example.model.VoiceGenderTag

fun hindiMayaStrings(): MayaStrings = HindiMayaStrings

private object HindiMayaStrings : MayaStrings {
    override val navHome = "होम"
    override val navScan = "स्कैन"
    override val navVoiceStudio = "वॉइस"
    override val navMemories = "यादें"
    override val navChat = "चैट"
    override val navVoiceSpeakWith: (String) -> String = { name -> "$name से बात करें" }
    override val openMenuDesc = "मेनू खोलें"
    override val openSettingsDesc = "सेटिंग्स खोलें"
    override val openNotificationsDesc = "सूचनाएं"
    override val openSetupDesc = "माया सेटअप"
    override val backDesc = "वापस जाएं"
    override val cancel = "रद्द करें"
    override val save = "सहेजें"
    override val delete = "हटाएं"
    override val close = "बंद करें"
    override val activeBadge = "सक्रिय"
    override val recommendedBadge = "सुझावित"
    override val freeBadge = "मुफ़्त"
    override val unlockedBadge = "अनलॉक"

    override val authAppTitle = "माया AI"
    override val authSubtitle = "বাংলা, हिन्दी और English — पूरी तरह मुफ़्त और अनलॉक।"
    override val authLanguageLabel = "ऐप और बातचीत की भाषा चुनें"
    override val authFeatureLiveVoiceTitle = "लाइव वॉइस कॉल (Gemini Live)"
    override val authFeatureLiveVoiceSub = "ऑर्ब पर टैप करें — तुरंत बात करें, स्क्रीन दिखाएं और फ़ोन चलाएं।"
    override val authFeaturePhoneTitle = "पूर्ण फ़ोन नियंत्रण और एक्सेसिबिलिटी"
    override val authFeaturePhoneSub = "कोई भी ऐप खोलें, स्क्रॉल करें, टाइप करें, कॉल या संदेश भेजें।"
    override val authFeaturePersonalTitle = "यादें, जर्नल और व्यक्तित्व"
    override val authFeaturePersonalSub = "4 व्यक्तित्व, कस्टम साथी मोड, कोडिंग स्टूडियो और क्लाउड सिंक।"
    override val authGoogleButton = "Google से आगे बढ़ें"
    override val authContinueNoSignIn = "साइन-इन के बिना डिवाइस पर उपयोग करें"
    override val authPrivacyFooter = "पासवर्ड, OTP, PIN या कार्ड नंबर कभी सहेजे नहीं जाते।"
    override val authSigningIn = "साइन इन हो रहा है..."
    override val authGoogleError = "Google साइन-इन पूरा नहीं हो सका।"
    override val authSignedInNoUid = "साइन-इन हो गया पर उपयोगकर्ता आईडी नहीं मिली।"

    override val drawerHeaderTitle = "माया AI स्टूडियो"
    override val drawerHeaderSub = "स्मार्ट साथी और फ़ोन नियंत्रण"
    override val drawerSectionStudio = "स्टूडियो और उपकरण"
    override val drawerSectionAgent = "एजेंट और ऑटोमेशन"
    override val drawerSectionAutomation = "ऑटोमेशन और नियम"
    override val drawerSectionApp = "ऐप और जानकारी"
    override val drawerJournalTitle = "जर्नल और मूड"
    override val drawerCodingTitle = "कोडिंग स्टूडियो"
    override val drawerGamesTitle = "गेम्स और पहेलियाँ"
    override val drawerBrowserTitle = "स्मार्ट ब्राउज़र"
    override val drawerRulesTitle = "मेरे नियम"
    override val drawerQuickActionsTitle = "त्वरित कार्य"
    override val drawerSkillsTitle = "कौशल और प्लेबुक"
    override val drawerSubAgentsTitle = "AI सब-एजेंट"
    override val drawerConnectorsTitle = "कनेक्टर्स (GitHub / Telegram)"
    override val drawerAiEmailTitle = "AI ईमेल लेखक"
    override val drawerPhoneControlTitle = "फ़ोन नियंत्रण केंद्र"
    override val drawerNotificationsTitle = "सूचनाएं"
    override val drawerSettingsTitle = "सेटिंग्स"
    override val drawerAboutTitle = "परिचय और गोपनीयता"
    override val drawerSignOut = "साइन आउट"
    override val studyPromptTemplate: (String) -> String = { topic -> "मुझे सरल और क्रमबद्ध तरीके से समझाएं और अभ्यास प्रश्न दें: $topic" }
    override val subAgentActivatedBanner: (String) -> String = { title -> "सब-एजेंट सक्रिय: $title" }
    override val phoneActionOpenedWeather = "मौसम अपडेट किया गया।"
    override val phoneActionOpenedSettings = "सेटिंग्स खोली गईं।"
    override val musicSearchError = "म्यूज़िक ऐप नहीं खुल सका।"

    override val morningGreeting: (String) -> String = { name -> "सुप्रभात, $name" }
    override val afternoonGreeting: (String) -> String = { name -> "नमस्कार, $name" }
    override val eveningGreeting: (String) -> String = { name -> "शुभ संध्या, $name" }
    override val homeBannerReady = "लाइव Gemini AI सक्रिय • पूरी तरह मुफ़्त और अनलॉक।"
    override val homeSetupPrompt: (String) -> String = { name -> "$name सेटअप करें (मुफ़्त Gemini Key + अनुमतियां)" }
    override val homeSetupButton = "सेटअप"
    override val liveConnecting = "लाइव कॉल जुड़ रही है..."
    override val liveSpeaking: (String) -> String = { name -> "$name बोल रही है..." }
    override val liveTapOrbHint = "सीधी लाइव कॉल शुरू करने के लिए ऑर्ब पर टैप करें"
    override val liveMute = "म्यूट"
    override val liveUnmute = "अनम्यूट"
    override val livePrivate = "प्राइवेट"
    override val livePrivateOn = "प्राइवेट चालू"
    override val liveScreen = "स्क्रीन"
    override val liveScreenOn = "स्क्रीन चालू"
    override val liveEnd = "कॉल काटें"
    override val liveListeningStatus = "सुन रही हूँ..."
    override val liveSpeakingStatus = "बोल रही हूँ..."
    override val liveMicMutedStatus = "माइक म्यूट"
    override val pillStudy = "पढ़ाई"
    override val pillWeather = "मौसम"
    override val pillSettings = "सेटिंग्स"
    override val pillMusic = "संगीत"
    override val weatherCardTitle = "मौसम"
    override val weatherTapRefresh = "ताज़ा करने के लिए टैप करें"
    override val journalCardTitle = "जर्नल"
    override val journalEntriesCount: (Int) -> String = { count -> "$count प्रविष्टियाँ" }
    override val journalEmptyHint = "अपने मन की बात लिखें"
    override val activeRulesTitle = "सक्रिय नियम"
    override val rulesCount: (Int) -> String = { count -> "$count नियम" }
    override val ruleSavedDefault = "सहेजे गए नियमों का पालन हो रहा है।"
    override val memoriesSummaryTitle = "यादें और सुरक्षा"
    override val memoriesSavedCount: (Int) -> String = { count -> "$count यादें सहेजी गईं" }
    override val memoriesAutoActive = "स्वतः स्मृति सक्रिय है"
    override val quickAskPlaceholder = "यहाँ तुरंत कुछ पूछें..."
    override val quickAskSendDesc = "संदेश भेजें"
    override val quickStudyDialogTitle = "त्वरित पढ़ाई"
    override val quickStudyTopicLabel = "आप कौन सा विषय समझना चाहते हैं?"
    override val quickStudyStart = "शुरू करें"
    override val quickCityDialogTitle = "मौसम का शहर बदलें"
    override val quickCityLabel = "शहर का नाम लिखें"
    override val quickCityUpdate = "अपडेट करें"
    override val quickMusicDialogTitle = "संगीत चलाएं"
    override val quickMusicSongLabel = "गाना या कलाकार का नाम"
    override val quickMusicPlay = "चलाएं"

    override val chatScreenTitle: (String) -> String = { name -> "$name से चैट" }
    override val chatStopDesc = "आवाज़ रोकें"
    override val chatClearButton = "साफ़ करें"
    override val chatTyping: (String) -> String = { name -> "$name लिख रही है..." }
    override val chatPhotoAttached = "फ़ोटो जोड़ी गई"
    override val chatRemoveImageDesc = "फ़ोटो हटाएं"
    override val chatEmptyHint: (String) -> String = { name -> "नीचे दिए सुझाव चुनें या $name से अपनी बात कहें।" }
    override val chatInputPlaceholder: (String) -> String = { name -> "$name को संदेश लिखें..." }
    override val chatAttachPhotoDesc = "फ़ोटो जोड़ें"
    override val chatSendDesc = "भेजें"
    override val chatReadAloud = "सुनें"
    override val chatRestoredBadge = "पुनर्स्थापित"
    override val chatStarter1: (String) -> String = { name -> "तुम कैसी हो $name?" }
    override val chatStarter2: (String) -> String = { _ -> "आज का मेरा दिन व्यवस्थित कर दो।" }
    override val chatStarter3 = "दिल को छू लेने वाली कोई शायरी सुनाओ।"
    override val chatStarter4: (String) -> String = { name -> "कुछ नया सिखाओ $name।" }

    override val scanTitle = "स्कैन"
    override val scanHeaderTitle = "विज़न स्कैन"
    override val scanHeaderSub = "नोट्स, सवाल, कोड या किसी भी फ़ोटो को दिखाएं और सरल उत्तर पाएं।"
    override val scanPromptLabel = "इस फ़ोटो के बारे में प्रश्न"
    override val scanPresetExplain = "सरल हिन्दी में समझाएं"
    override val scanPresetSummarize = "मुख्य बिंदु संक्षेप में बताएं"
    override val scanPresetSolve = "क्रम से हल करें"
    override val scanCameraButton = "कैमरा"
    override val scanGalleryButton = "गैलरी"
    override val scanResultHeader: (String) -> String = { name -> "$name का विश्लेषण" }
    override val scanLoading: (String) -> String = { name -> "$name फ़ोटो देख रही है..." }
    override val scanCamPermissionDenied = "कैमरा अनुमति के बिना फ़ोटो नहीं ली जा सकती।"
    override val scanSelectedImageDesc = "चयनित फ़ोटो"

    override val memoriesTitle = "यादें"
    override val aboutMeSection = "मेरे बारे में"
    override val memoriesCountLabel: (Int) -> String = { count -> "$count सहेजी गईं" }
    override val noAboutMeHint = "अभी कोई याद नहीं जोड़ी गई है — '+' दबाएं या स्वतः स्मृति चालू रखें।"
    override val pinMemoryDesc = "याद पिन करें"
    override val deleteMemoryDesc = "याद हटाएं"
    override val learnedTasksSection = "सीखे गए कार्य"
    override val autoMemoryTitle = "स्वतः स्मृति"
    override val autoMemorySub = "चैट से व्यक्तिगत पसंद सुरक्षित रूप से याद रखें"
    override val memoriesPrivacyRule = "पासवर्ड, OTP, PIN और कार्ड नंबर कभी सहेजे नहीं जाते। आपकी यादें सुरक्षित रहती हैं।"
    override val backupRestoreTitle = "बैकअप और पुनर्स्थापना"
    override val backupExportButton = "JSON निर्यात करें"
    override val backupImportButton = "JSON पुनर्स्थापित करें"
    override val addMemoryFabDesc = "याद जोड़ें"
    override val addMemoryDialogTitle = "नई याद जोड़ें"
    override val addMemoryCategoryLabel = "श्रेणी (जैसे: पसंद, काम, परिवार)"
    override val addMemoryContentLabel = "माया को क्या याद रखना चाहिए?"
    override val runTaskDialogTitle: (String) -> String = { title -> "$title चलाएं" }
    override val runTaskTopicLabel = "विषय या विवरण लिखें"
    override val runTaskButton = "चलाएं"

    override val settingsTitle = "सेटिंग्स"
    override val settingsPersonalTitle = "व्यक्तिगत जानकारी"
    override val settingsAssistantTitle = "सहायक और भाषा"
    override val settingsCompanionTitle = "साथी मोड"
    override val settingsSecretTitle = "गोपनीय सेटिंग्स और बैकअप"
    override val settingsPermissionsTitle = "फ़ोन अनुमतियां"
    override val settingsVoiceSection = "आवाज़ और स्वर"
    override val settingsVoiceEngineTitle = "वॉइस इंजन"
    override val settingsVoiceChoiceTitle = "आवाज़ चुनें"
    override val settingsVoicePreviewHint = "13 आवाज़ें और नमूने सुनें"
    override val settingsMoreSection = "अतिरिक्त विकल्प"
    override val settingsDarkThemeTitle = "थीम मोड"
    override val settingsThemeSystem = "सिस्टम"
    override val settingsThemeDark = "डार्क"
    override val settingsThemeLight = "लाइट"
    override val settingsSetupWizardTitle = "माया सेटअप विज़ार्ड"
    override val settingsSetupWizardSub = "Gemini Key, अनुमतियां और एक्सेसिबिलिटी सेटअप"

    override val personalTitle = "व्यक्तिगत जानकारी"
    override val personalNameLabel = "आपका नाम"
    override val personalGenderLabel = "संबोधन लिंग"
    override val personalPhoneLabel = "फ़ोन नंबर"
    override val personalMusicAppLabel = "पसंदीदा म्यूज़िक ऐप"
    override val personalFavSongLabel = "पसंदीदा गाना"
    override val personalGeminiKeyLabel = "Gemini API Key (वैकल्पिक)"
    override val personalSaveButton = "जानकारी सहेजें"

    override val assistantSettingsTitle = "सहायक और भाषा"
    override val assistantNameLabel = "सहायक का नाम"
    override val assistantPersonaLabel = "व्यक्तित्व (Persona)"
    override val assistantLanguageLabel = "ऐप और बातचीत की भाषा"
    override val assistantAutoMemTitle = "स्वतः स्मृति (Auto-memory)"
    override val assistantAutoMemSub = "बातचीत से सुरक्षित और उपयोगी बातें याद रखें"
    override val assistantSaveButton = "सेटिंग्स सहेजें"

    override val voiceSettingsTitle = "आवाज़ और स्वर"
    override val voiceEngineHeading = "वॉइस इंजन मोड"
    override val voiceChoiceHeading = "Gemini आवाज़ सूची"
    override val voicePreviewDesc = "आवाज़ का नमूना सुनें"

    override val companionSettingsTitle = "साथी मोड"
    override val companionAgeBadge = "18+ सुरक्षा"
    override val companionPrivacyLine = "सभी स्तरों पर 18 वर्ष से कम उम्र की सुरक्षा हमेशा सक्रिय रहती है।"
    override val companionMinorRule = "18 वर्ष से कम उम्र का कोई संदर्भ आने पर तुरंत Friendly मोड लागू हो जाता है।"
    override val companionCustomActiveTitle = "सक्रिय कस्टम प्रोफ़ाइल"
    override val companionCustomNameDisplay: (String) -> String = { n -> "नाम: $n" }
    override val companionCustomRelDisplay: (String) -> String = { r -> "रिश्ता: $r" }
    override val companionCustomDescDisplay: (String) -> String = { d -> "विवरण: $d" }
    override val companionCustomEditButton = "कस्टम विवरण संपादित करें"
    override val companionCustomNotSet = "निर्धारित नहीं"
    override val companionCustomDialogTitle = "कस्टम साथी सेटअप"
    override val companionCustomNameLabel = "आपका नाम"
    override val companionCustomRelLabel = "आपसे रिश्ता"
    override val companionCustomRelPlaceholder = "जैसे: गर्लफ्रेंड, पत्नी, मेंटर, सबसे अच्छी दोस्त"
    override val companionCustomDescLabel = "व्यवहार का पूरा विवरण (Custom Description)"
    override val companionCustomDescPlaceholder = "लिखें कि वह कैसे बात करे, भाव व्यक्त करे और व्यवहार करे..."
    override val companionCustomSaveButton = "कस्टम मोड सहेजें"
    override val ageConfirm1Title = "आयु पुष्टि (1/2)"
    override val ageConfirm1Body = "Intense (18+) मोड में गहरी भावनात्मक और आत्मीय बातचीत शामिल है। क्या आपकी आयु 18 वर्ष या उससे अधिक है?"
    override val ageConfirm1Btn = "हाँ, मेरी आयु 18+ है"
    override val ageConfirm2Title = "अंतिम पुष्टि (2/2)"
    override val ageConfirm2Body = "यह मोड वयस्क भावनात्मक बातचीत सक्रिय करता है (18+ सुरक्षा नीति के भीतर)। आगे बढ़ें?"
    override val ageConfirm2Btn = "सक्रिय करें"

    override val secretSettingsTitle = "गोपनीय सेटिंग्स"
    override val appLockPinTitle = "ऐप लॉक (PIN)"
    override val appLockPinSub = "ऐप खुलने से पहले 4-अंकों का पिन पूछेगा"
    override val appLockPinLabel = "4-अंकों का पिन"
    override val appLockPinError = "कृपया 4 अंकों का पिन दर्ज करें।"
    override val appLockUpdatePin = "पिन अपडेट करें"
    override val appLockEnable = "लॉक चालू करें"
    override val appLockTurnOff = "बंद करें"
    override val biometricTitle = "फ़िंगरप्रिंट अनलॉक"
    override val biometricReadySub = "पिन लॉक सक्रिय होने पर फ़िंगरप्रिंट से खोलें"
    override val biometricNotReadySub = "इस फ़ोन में बायोमेट्रिक पंजीकृत नहीं है"
    override val batterySaverTitle = "बैटरी सेवर"
    override val batterySaverSub = "ऑर्ब एनीमेशन और बैटरी खपत कम रखें"
    override val backupDataTitle = "डेटा बैकअप और पुनर्स्थापना"
    override val devicePermissionsTitle = "डिवाइस अनुमतियां"
    override val permMicLabel = "माइक्रोफ़ोन (वॉइस चैट)"
    override val permCamLabel = "कैमरा (स्कैन)"
    override val permLocLabel = "अनुमानित स्थान (मौसम)"
    override val grantPermissionsButton = "अनुमतियां दें"

    override val setupHeaderTitle: (String) -> String = { name -> "$name सेटअप करें" }
    override val setupStepOf: (Int, Int) -> String = { s, t -> "चरण $s / $t" }
    override val setupStep1Title = "अपनी Gemini Key डालें"
    override val setupStep1Body: (String) -> String = { name -> "$name की आवाज़ और बुद्धि Google Gemini पर चलती है। इस Key के बिना वह न सुन सकती है न जवाब दे सकती है। यह बिल्कुल मुफ़्त है।" }
    override val setupStep1Instructions: (String) -> List<String> = { name ->
        listOf(
            "नीचे \"मुफ़्त Key लें\" दबाएं। Google AI Studio खुलेगा।",
            "अपने Google खाते से साइन इन करें।",
            "\"Create API key\" दबाएं, प्रोजेक्ट चुनें और \"Copy\" करें।",
            "$name में वापस आकर \"पेस्ट करें\" दबाएं।"
        )
    }
    override val setupFreeKeyButton = "मुफ़्त Key लें"
    override val setupBrowserError: (String) -> String = { url -> "ब्राउज़र नहीं खुला। कृपया $url स्वयं खोलें।" }
    override val setupKeyPlaceholder = "अपनी Key यहाँ डालें"
    override val setupPasteKeyButton = "पेस्ट करें"
    override val setupEmptyClipError = "क्लिपबोर्ड खाली है — पहले Google AI Studio से Key कॉपी करें।"
    override val setupEmptyKeyError = "अपनी Gemini Key डालें या पेस्ट करें दबाएं।"
    override val setupInvalidKeyError = "API Key मान्य नहीं है।"
    override val setupKeyPrivacyNote: (String) -> String = { name -> "Key मुफ़्त है और एन्क्रिप्टेड रूप में केवल आपके फ़ोन पर $name चलाने के लिए उपयोग होती है।" }
    override val setupCheckingKey = "जांच हो रही है..."
    override val setupSaveAndNext = "सहेजकर आगे बढ़ें"
    override val setupAlreadyAddedKey = "मैंने पहले ही Key डाल दी है"
    override val setupSkipForNow = "अभी छोड़ें"
    override val setupStep2Title: (String) -> String = { name -> "$name को फ़ोन उपयोग करने दें" }
    override val setupStep2Body = "एक टैप करें — केवल माइक्रोफ़ोन अनिवार्य है; बाकी से वह फ़ोन के सभी काम कर पाती है।"
    override val setupPermMicTitle = "माइक्रोफ़ोन"
    override val setupPermMicDesc: (String) -> String = { name -> "ताकि आप $name से बात कर सकें। यह आवश्यक है।" }
    override val setupPermCamTitle = "कैमरा"
    override val setupPermCamDesc = "ताकि वह फोटो ले सके या जो आप दिखाएं वह देख सके।"
    override val setupPermCallTitle = "फ़ोन कॉल"
    override val setupPermCallDesc = "ताकि वह आपके लिए कॉल लगा सके।"
    override val setupPermContactsTitle = "संपर्क (Contacts)"
    override val setupPermContactsDesc = "ताकि सिर्फ नाम बोलने से वह नंबर ढूंढ सके।"
    override val setupPermSmsTitle = "एसएमएस"
    override val setupPermSmsDesc = "ताकि वह संदेश भेज सके।"
    override val setupPermLocTitle = "स्थान (Location)"
    override val setupPermLocDesc = "मौसम, रास्ता और स्थान जानने के लिए।"
    override val setupPermPhoneStateTitle = "कॉल संभालना"
    override val setupPermPhoneStateDesc = "ताकि वह बता सके किसका कॉल है और कॉल संभाल सके।"
    override val setupPermNotifTitle = "सूचनाएं"
    override val setupPermNotifDesc = "ताकि बैकग्राउंड में लाइव कॉल चालू रह सके।"
    override val setupAllowAllButton = "सभी की अनुमति दें"
    override val setupNextButton = "आगे बढ़ें"
    override val setupMicReadyHint = "माइक्रोफ़ोन तैयार है — आगे बढ़ें दबाएं।"
    override val setupStep3Title: (String) -> String = { name -> "$name को अतिरिक्त क्षमताएं दें" }
    override val setupStep3Body: (String) -> String = { name -> "प्रत्येक को चालू करने पर $name WhatsApp संदेश पढ़ सकती है, स्क्रीन देख सकती है, किसी भी ऐप में टैप/स्क्रॉल कर सकती है और फ्लोटिंग ऑर्ब दिखा सकती है।" }
    override val setupEnabledBadge = "सक्रिय है"
    override val setupOpenSettingsButton = "सेटिंग्स खोलें"
    override val setupAccTitle: (String) -> String = { name -> "एक्सेसिबिलिटी ($name स्क्रीन पढ़ और चला सकती है)" }
    override val setupAccDesc: (String) -> String = { name -> "$name को अन्य ऐप्स खोलने, स्क्रॉल करने, लिखने और टैप करने देती है।" }
    override val setupNotifReaderTitle = "सूचना वाचक (नए संदेश पढ़ना)"
    override val setupNotifReaderDesc: (String) -> String = { name -> "$name को WhatsApp संदेश, मिस्ड कॉल और सूचनाएं पढ़ने की अनुमति देता है।" }
    override val setupOverlayTitle: (String) -> String = { name -> "अन्य ऐप्स के ऊपर प्रदर्शन ($name फ्लोटिंग आइकन)" }
    override val setupOverlayDesc: (String) -> String = { name -> "दूसरे ऐप खोलने पर स्क्रीन पर $name का छोटा आइकन और स्क्रीन शेयर दिखाता है।" }
    override val setupFinishButton: (String) -> String = { name -> "सब तैयार — $name में प्रवेश करें" }

    override val journalScreenTitle = "जर्नल और मूड"
    override val journalAddMoodButton = "मूड नोट"
    override val journalEmptyTitle = "अभी तक कोई जर्नल प्रविष्टि नहीं है"
    override val journalEmptySub = "ऊपर मूड नोट दबाकर अपनी पहली भावना लिखें।"
    override val journalDialogTitle = "नया जर्नल और मूड"
    override val journalTitleLabel = "शीर्षक"
    override val journalNoteLabel = "अपने विचार लिखें"
    override val journalMoodLabel = "मूड चुनें"
    override val journalMoodSubLabel = "संक्षिप्त मूड टिप्पणी"
    override val moodHappy = "खुश"
    override val moodRomantic = "रोमांटिक"
    override val moodCalm = "शांत"
    override val moodLow = "उदास"
    override val moodFocused = "केंद्रित"
    override val codingTitle = "कोडिंग स्टूडियो"
    override val codingPromptPlaceholder = "आपको कौन सा कोड, ऐप स्क्रीन या HTML पेज बनवाना है?"
    override val codingGenerateButton = "कोड बनाएं"
    override val codingGenerating = "कोड लिखा जा रहा है..."
    override val codingLivePreviewTitle = "लाइव HTML प्रीव्यू"
    override val gamesTitle = "गेम्स और पहेलियाँ"
    override val gamesHeaderSub = "माया के साथ खेलने के लिए कोई भी गेम चुनें।"
    override val gameQuizTitle = "सामान्य ज्ञान क्विज़"
    override val gameQuizDesc = "मज़ेदार प्रश्नोत्तरी चुनौती"
    override val gameWordTitle = "शब्द जोड़ो खेल"
    override val gameWordDesc = "तेज़ और रोचक शब्द पहेली"
    override val gameRiddleTitle = "दिलचस्प पहेलियाँ"
    override val gameRiddleDesc = "दिमागी पहेलियाँ और उनके उत्तर"
    override val gameMemoryTitle = "रहस्य और कहानी"
    override val gameMemoryDesc = "इंटरैक्टिव जासूसी कहानी"
    override val gameYourMoveLabel = "अपना उत्तर या चाल लिखें"
    override val gameSendMoveButton = "चाल भेजें"
    override val gameThinking = "अगला चरण तैयार हो रहा है..."
    override val gameDefaultStartMove = "शुरू करें!"
    override val browserTitle = "स्मार्ट ब्राउज़र"
    override val browserSearchLabel = "खोजें या URL दर्ज करें"
    override val browserOpenButton = "खोलें"
    override val browserQuickLinksTitle = "त्वरित लिंक"
    override val rulesTitle = "मेरे नियम"
    override val rulesBannerText = "नीचे सक्रिय सभी नियम चैट और लाइव वॉइस कॉल में हमेशा लागू रहते हैं।"
    override val rulesEmptyTitle = "अभी कोई कस्टम नियम नहीं जोड़ा गया है"
    override val rulesAddDialogTitle = "नया नियम जोड़ें"
    override val rulesTextLabel = "नियम लिखें (जैसे: संक्षिप्त और स्पष्ट उत्तर दें)"
    override val quickActionsTitle = "त्वरित कार्य"
    override val quickActionsSub = "एक टैप में उपयोगी उपकरण और कार्य खोलें"
    override val quickActionMusic = "संगीत चलाएं"
    override val quickActionMaps = "मैप्स खोलें"
    override val quickActionPhone = "फ़ोन नियंत्रण"
    override val quickActionMail = "AI ईमेल"
    override val quickActionScan = "विज़न स्कैन"
    override val quickActionCode = "कोड स्टूडियो"
    override val skillsTitle = "कौशल और प्लेबुक"
    override val skillsAddButton = "नया कौशल"
    override val skillsBuiltInHeader = "अंतर्निर्मित प्लेबुक"
    override val skillsMyCloudHeader = "मेरे क्लाउड कौशल"
    override val skillsEmptyHint = "अभी तक कोई कस्टम कौशल नहीं जोड़ा गया है।"
    override val skillsRunButton = "चलाएं"
    override val skillsDialogTitle = "नया क्लाउड कौशल"
    override val skillsNameLabel = "कौशल का नाम"
    override val skillsCategoryLabel = "श्रेणी"
    override val skillsDescLabel = "संक्षिप्त विवरण"
    override val skillsPromptLabel = "AI निर्देश (Prompt)"
    override val subAgentsTitle = "AI सब-एजेंट"
    override val subAgentsSub: (String) -> String = { name -> "अपने कार्य के अनुसार $name की विशेषज्ञ भूमिका चुनें" }
    override val connectorsTitle = "कनेक्टर्स"
    override val connectorsGithubTitle = "GitHub लाइव रिपॉज़िटरी"
    override val connectorsGithubSub = "किसी भी GitHub उपयोगकर्ता के पब्लिक रिपो देखें"
    override val connectorsGithubUserLabel = "GitHub उपयोगकर्ता नाम"
    override val connectorsGithubTokenLabel = "Personal Access Token (वैकल्पिक)"
    override val connectorsGithubFetchBtn = "रिपो लोड करें"
    override val connectorsTelegramTitle = "Telegram बॉट कनेक्टर"
    override val connectorsTelegramSub = "बॉट टोकन और चैट आईडी से सीधे संदेश भेजें"
    override val connectorsBotTokenLabel = "Telegram Bot Token"
    override val connectorsChatIdLabel = "Chat ID"
    override val connectorsMessageLabel = "संदेश लिखें"
    override val connectorsSendBtn = "संदेश भेजें"
    override val aiEmailTitle = "AI ईमेल लेखक"
    override val aiEmailSub = "विषय बताएं और माया पूरा ईमेल लिखकर ऐप में खोल देगी"
    override val aiEmailToLabel = "प्राप्तकर्ता ईमेल (To)"
    override val aiEmailTopicLabel = "ईमेल विषय"
    override val aiEmailDetailsLabel = "मुख्य विवरण लिखें"
    override val aiEmailDraftBtn = "AI से लिखवाएं"
    override val aiEmailOpenAppBtn = "ईमेल ऐप में खोलें"
    override val phoneControlTitle = "फ़ोन नियंत्रण केंद्र"
    override val phoneControlSub = "टॉर्च, अलार्म, टाइमर, कॉल, एसएमएस और सेटिंग्स सीधे चलाएं"
    override val phoneFlashTitle = "फ़्लैशलाइट"
    override val phoneFlashOn = "टॉर्च चालू"
    override val phoneFlashOff = "टॉर्च बंद"
    override val phoneAlarmTitle = "अलार्म और टाइमर"
    override val phoneHourLabel = "घंटा (24घ)"
    override val phoneMinuteLabel = "मिनट"
    override val phoneSetAlarmBtn = "अलार्म सेट करें"
    override val phoneSetTimerBtn = "60से. टाइमर"
    override val phoneCallSmsTitle = "कॉल और एसएमएस"
    override val phoneNumberLabel = "नाम या फ़ोन नंबर"
    override val phoneSmsTextLabel = "एसएमएस संदेश"
    override val phoneCallBtn = "कॉल करें"
    override val phoneSmsBtn = "एसएमएस भेजें"
    override val phonePanelsTitle = "सिस्टम सेटिंग्स पैनल"
    override val notificationsTitle = "सूचनाएं"
    override val notificationsMarkRead = "सभी पढ़े हुए"
    override val notificationsEmpty = "अभी कोई सूचना नहीं है।"
    override val aboutPrivacyTitle = "परिचय और गोपनीयता"
    override val aboutAppSubtitle = "आपकी व्यक्तिगत, जीवंत AI साथी"
    override val aboutModeNotice = "लाइव Gemini AI सक्रिय • पूरी तरह मुफ़्त और अनलॉक।"
    override val aboutSecurityTitle = "डेटा सुरक्षा और गोपनीयता"
    override val aboutSecurityBody = "पासवर्ड, OTP, PIN और बैंक कार्ड नंबर कभी सहेजे नहीं जाते। आपकी यादें और चैट केवल आपके खाते में सुरक्षित रहते हैं।"
    override val aboutCompanionPolicyTitle = "साथी मोड नीति"
    override val aboutCompanionPolicyBody = "सभी स्तरों पर 18 वर्ष से कम उम्र की सुरक्षा हमेशा सक्रिय रहती है।"
    override val aboutFreeNotice = "पूरी तरह मुफ़्त और सभी सुविधाएँ अनलॉक।"
    override val pinLockTitle = "माया सुरक्षित है"
    override val pinLockSubtitle = "ऐप खोलने के लिए अपना 4-अंकों का पिन दर्ज करें"
    override val pinLockEnterLabel = "4-अंकों का पिन डालें"
    override val pinLockUnlockBtn = "अनलॉक करें"
    override val pinLockFingerprintBtn = "फ़िंगरप्रिंट से खोलें"
    override val pinLockWrongPin = "पिन गलत है। कृपया पुनः प्रयास करें।"

    override val personaSubtitle: (AssistantPersona) -> String = { persona ->
        when (persona) {
            AssistantPersona.MAYA -> "आत्मीय, देखभाल करने वाली और भावपूर्ण साथी"
            AssistantPersona.FRIDAY -> "तेज़, व्यवस्थित और कार्य-केंद्रित"
            AssistantPersona.VENOM -> "निडर, हाज़िरजवाब और दमदार"
            AssistantPersona.JARVIS -> "शांत, विश्लेषणात्मक और तकनीकी विशेषज्ञ"
        }
    }
    override val companionTitle: (CompanionLevel) -> String = { level ->
        when (level) {
            CompanionLevel.FRIENDLY -> "मित्रवत (Friendly)"
            CompanionLevel.ROMANTIC -> "रोमांटिक (Romantic)"
            CompanionLevel.INTENSE_18_PLUS -> "इंटेन्स (18+)"
            CompanionLevel.CUSTOM -> "कस्टम (Custom)"
        }
    }
    override val companionSummary: (CompanionLevel) -> String = { level ->
        when (level) {
            CompanionLevel.FRIENDLY -> "करीबी और समझदार दोस्त। कोई रोमांस नहीं, लेकिन हर सवाल का सीधा और ईमानदार जवाब।"
            CompanionLevel.ROMANTIC -> "प्यार भरा साथी — मीठी फ्लर्टिंग, प्यारे नखरे और अपनापन।"
            CompanionLevel.INTENSE_18_PLUS -> "गहरी नज़दीकी और आत्मीय बातचीत। केवल 18+ आयु पुष्टि के साथ।"
            CompanionLevel.CUSTOM -> "अपने हिसाब से नाम, रिश्ता और व्यवहार लिखें — वह बिल्कुल वैसा ही संवाद करेगी।"
        }
    }
    override val voiceEngineLabel: (VoiceEngineMode) -> String = { mode ->
        when (mode) {
            VoiceEngineMode.NORMAL -> "सामान्य मोड"
            VoiceEngineMode.AGENTIC -> "एडवांस्ड एजेंटिक"
        }
    }
    override val voiceEngineDesc: (VoiceEngineMode) -> String = { mode ->
        when (mode) {
            VoiceEngineMode.NORMAL -> "तेज़ और स्वाभाविक बातचीत के उत्तर"
            VoiceEngineMode.AGENTIC -> "गहरी सोच, कोडिंग, टूल्स और पूर्ण फ़ोन नियंत्रण"
        }
    }
    override val genderLabel: (UserGender) -> String = { g -> if (g == UserGender.LADKA) "पुरुष (लड़का)" else "महिला (लड़की)" }
    override val subAgentTitle: (SubAgentRole) -> String = { role ->
        when (role) {
            SubAgentRole.GENERAL -> "माया मुख्य एजेंट"
            SubAgentRole.CODING_ARCHITECT -> "कोडिंग और ऐप आर्किटेक्ट"
            SubAgentRole.STUDY_RESEARCH -> "अध्ययन और शोध शिक्षक"
            SubAgentRole.CREATIVE_STUDIO -> "रचनात्मक और शायरी निदेशक"
            SubAgentRole.PHONE_COMMANDER -> "फ़ोन और ऑटोमेशन एजेंट"
        }
    }
    override val subAgentSubtitle: (SubAgentRole) -> String = { role ->
        when (role) {
            SubAgentRole.GENERAL -> "दैनिक सहायता, बातचीत और फ़ोन नियंत्रण"
            SubAgentRole.CODING_ARCHITECT -> "कोडिंग, Android Kotlin, डिबगिंग और HTML/JS"
            SubAgentRole.STUDY_RESEARCH -> "विषय की स्पष्ट व्याख्या, क्विज़ और परीक्षा नोट्स"
            SubAgentRole.CREATIVE_STUDIO -> "कहानी, शायरी, स्क्रिप्ट और इमेज प्रॉम्प्ट"
            SubAgentRole.PHONE_COMMANDER -> "कॉल, अलार्म, ईमेल, एसएमएस और ऐप कमांड"
        }
    }
    override val voiceStyleLabel: (String) -> String = { id ->
        when (id.lowercase()) {
            "aoede" -> "हल्की-मीठी"
            "kore" -> "दमदार"
            "leda" -> "युवा"
            "zephyr" -> "चमकदार"
            "laomedeia" -> "जोशीली"
            "despina" -> "मुलायम"
            "erinome" -> "स्पष्ट"
            "callirrhoe" -> "बेफिक्र"
            "autonoe" -> "जीवंत"
            "gacrux" -> "परिपक्व"
            "pulcherrima" -> "बेबाक"
            "sulafat" -> "गर्मजोशी भरी"
            "vindemiatrix" -> "कोमल"
            else -> id
        }
    }
    override val weatherConditionLabel: (String) -> String = { cond ->
        when (cond.lowercase()) {
            "clear sky" -> "साफ़ आसमान"
            "partly cloudy" -> "आंशिक बादल"
            "overcast" -> "बादल छाए हैं"
            "foggy" -> "कोहरा"
            "rainy" -> "बारिश"
            "snow" -> "बर्फबारी"
            "showers" -> "बौछारें"
            "thunderstorm" -> "आंधी-तूफान"
            "mild" -> "सुहावना"
            "offline" -> "ऑफ़लाइन"
            "no data" -> "डेटा उपलब्ध नहीं"
            else -> cond
        }
    }

    override val defaultUserName = "मित्र"
    override val msgPersonalSavedLocal = "व्यक्तिगत जानकारी डिवाइस पर सहेजी गई!"
    override val msgPersonalSyncedCloud = "व्यक्तिगत जानकारी क्लाउड पर सिंक हो गई!"
    override val msgPersonalLocalCloudFail = "डिवाइस पर सहेजी गई; क्लाउड सिंक विफल रहा।"
    override val msgAssistantSynced = "सहायक सेटिंग्स सहेजी गईं!"
    override val msgSettingsSyncFail = "सेटिंग्स सिंक नहीं हो सकीं।"
    override val msgCompanionUpdated: (String) -> String = { level -> "साथी मोड अब: $level" }
    override val msgCustomSaved = "कस्टम मोड सहेजा गया!"
    override val msgCustomSaveFail = "कस्टम मोड सहेजा नहीं जा सका।"
    override val msgPinEnabled = "पिन ऐप लॉक चालू हो गया"
    override val msgPinDisabled = "ऐप लॉक बंद कर दिया गया"
    override val msgFingerprintEnabled = "फ़िंगरप्रिंट अनलॉक चालू हो गया"
    override val msgFingerprintDisabled = "फ़िंगरप्रिंट अनलॉक बंद कर दिया गया"
    override val msgScreenShareNeedsAccess = "स्क्रीन शेयर के लिए Settings -> अनुमतियां में Accessibility service चालू करें।"
    override val msgSkillSaved = "कौशल क्लाउड पर सहेजा गया!"
    override val msgSubAgentActive: (String) -> String = { title -> "सक्रिय सब-एजेंट: $title" }
    override val msgNoReposFound: (String) -> String = { user -> "$user का कोई पब्लिक रिपो नहीं मिला।" }
    override val msgReposLoaded: (Int) -> String = { count -> "$count GitHub रिपो लोड हुए।" }
    override val msgBackupExported = "बैकअप सफलतापूर्वक निर्यात हुआ!"
    override val msgBackupRestored: (Int) -> String = { count -> "$count आइटम पुनर्स्थापित हुए!" }
    override val overlayOpen = "खोलें"
    override val overlayEnd = "बंद करें"
    override val liveCallNotifTitle: (String) -> String = { name -> "$name लाइव कॉल सक्रिय" }
    override val liveCallNotifBody = "हैंड्स-फ़्री वॉइस बातचीत चालू है"
    override val todayLabel = "आज"
    override val moodLabel = "मूड"
    override val freeVoiceReady = "फ्री मोड • लाइव वॉइस तैयार है"
    override val imageAttachedAsk: (String) -> String = { name -> "फ़ोटो जुड़ गई — ${name} से पूछने के लिए भेजें दबाएँ" }
    override val searchSettingsPlaceholder = "सेटिंग्स में खोजें..."
    override val setupPendingBadge = "बाकी है"
    override val onLabel = "चालू"
    override val offLabel = "बंद"
    override val showKeyDesc = "Key दिखाएँ"
    override val hideKeyDesc = "Key छिपाएँ"
    override val settingsGroupProfile = "प्रोफ़ाइल"
    override val settingsGroupAssistant = "सहायक"
    override val settingsGroupTools = "एजेंट और फ़ोन टूल्स"
    override val settingsGroupPrivacy = "सिस्टम और गोपनीयता"
    override val settingsGroupAccount = "Google खाता"
    override val settingsGroupLocalStorage = "स्टोरेज मोड"
    override val settingsAccountActiveTitle = "Google क्लाउड सिंक सक्रिय"
    override val settingsAccountSyncedSub = "आपकी यादें, चैट और सेटिंग्स सुरक्षित रूप से सिंक हैं"
    override val settingsLocalActiveTitle = "ऑन-डिवाइस मोड सक्रिय"
    override val settingsLocalSub = "डेटा फ़ोन में सुरक्षित है • व्यक्तिगत जानकारी में Gemini Key दे सकते हैं"
    override val companionSubHeader: (String) -> String = { name -> "${name} कितनी क़रीब रहे — सभी स्तर बिल्कुल मुफ़्त हैं" }
    override val companionAllowedTitle = "हर स्तर में क्या अनुमति है"
    override val companionAllowedBody = "Friendly (कोई रोमांस नहीं), Romantic (प्यार भरी व चुलबुली), Intense (18+ गहन — केवल वयस्कों के लिए) और Custom (अपने अनुसार व्यवहार)।"
    override val companionImmediateNote = "अगली बातचीत में तुरंत लागू होता है। इसे आवाज़ से बदला नहीं जा सकता।"
    override val codingShowCode = "कोड देखें"
    override val assistantWorking: (String) -> String = { name -> "$name काम कर रही है..." }
    override val browserGoButton = "खोलें"
    override val askAssistantLabel: (String) -> String = { name -> "${name} से पूछें" }
    override val openGithubLabel = "GitHub खोलें"
    override val shareLabel = "शेयर करें"
    override val phoneOpenAppsMusicTitle = "ऐप्स और संगीत खोलें"
    override val phoneWakeUpDefaultLabel = "माया अलार्म"
    override val unlockTitle: (String) -> String = { name -> "$name अनलॉक करें" }
    override val useFingerprintSub = "अनलॉक करने के लिए अपना फ़िंगरप्रिंट उपयोग करें"
    override val usePinBtn = "पिन उपयोग करें"
    override val liveCallMicRequiredMsg = "लाइव कॉल के लिए माइक्रोफ़ोन अनुमति आवश्यक है।"
    override val setupRequiredKeyMsg = "कृपया पहले अपनी Gemini API Key जोड़ें।"

    override val voiceStudioTitle = "वॉइस स्टूडियो"
    override val voiceStudioSubtitle = "लड़के व लड़की की स्वाभाविक आवाज़, दोहरा संवाद और वॉइस क्लोनिंग — सीधे Gemini से।"
    override val voiceStudioTabSingle = "एकल आवाज़"
    override val voiceStudioTabDialogue = "लड़का + लड़की"
    override val voiceStudioTabClone = "वॉइस क्लोन"
    override val voiceStudioGenderAll = "सभी आवाज़ें"
    override val voiceStudioGenderGirl = "लड़की की आवाज़"
    override val voiceStudioGenderBoy = "लड़के की आवाज़"
    override val voiceStudioMyVoicesHeader = "मेरी क्लोन और कस्टम आवाज़ें"
    override val voiceStudioPrebuiltHeader = "स्वाभाविक मानव आवाज़ें"
    override val voiceStudioEmotionLabel = "आवाज़ का भाव और शैली"
    override val voiceStudioEmotionLabelFor: (VoiceEmotionPreset) -> String = { preset ->
        when (preset) {
            VoiceEmotionPreset.NATURAL -> "स्वाभाविक"
            VoiceEmotionPreset.WARM_HAPPY -> "प्रसन्न और आत्मीय"
            VoiceEmotionPreset.EMOTIONAL -> "भावुक"
            VoiceEmotionPreset.STORYTELLER -> "कहानीकार"
            VoiceEmotionPreset.DRAMATIC -> "नाटकीय"
            VoiceEmotionPreset.WHISPER -> "धीमी और कोमल"
        }
    }
    override val voiceStudioSingleTextLabel = "बोलने के लिए पाठ लिखें"
    override val voiceStudioSingleTextHint = "यहाँ हिन्दी, बांग्ला या अंग्रेज़ी में लिखें — बिल्कुल इंसान जैसी स्वाभाविक आवाज़ में ऑडियो बनेगा।"
    override val voiceStudioBoyVoiceLabel = "लड़के की आवाज़ चुनें"
    override val voiceStudioGirlVoiceLabel = "लड़की की आवाज़ चुनें"
    override val voiceStudioSpeakerBoy = "लड़का"
    override val voiceStudioSpeakerGirl = "लड़की"
    override val voiceStudioDialogueHint = "हर पंक्ति में लड़का या लड़की चुनकर संवाद लिखें — दोनों आवाज़ों में एक साथ ऑडियो तैयार होगा।"
    override val voiceStudioAddBoyLine = "+ लड़के की पंक्ति"
    override val voiceStudioAddGirlLine = "+ लड़की की पंक्ति"
    override val voiceStudioQuickScriptLabel = "पूरा संवाद पेस्ट करें (वैकल्पिक)"
    override val voiceStudioQuickScriptHint = "उदाहरण:\nलड़का: आज का दिन कैसा रहा?\nलड़की: बहुत अच्छा रहा, तुम बताओ?"
    override val voiceStudioImportScriptBtn = "पंक्तियों में बदलें"
    override val voiceStudioSwapSpeakersBtn = "बदलें"
    override val voiceStudioGenerateBtn = "आवाज़ बनाएँ"
    override val voiceStudioGenerating = "मानव आवाज़ बन रही है..."
    override val voiceStudioReadyTitle = "तैयार किया गया ऑडियो"
    override val voiceStudioPlayBtn = "सुनें"
    override val voiceStudioStopBtn = "रोकें"
    override val voiceStudioDownloadBtn = "डाउनलोड (WAV)"
    override val voiceStudioShareBtn = "शेयर करें"
    override val voiceStudioCloneTitle = "वॉइस क्लोन और कस्टम आवाज़"
    override val voiceStudioCloneSub = "किसी अलग वेबसाइट की Key के बिना सीधे Gemini से अपनी आवाज़ क्लोन या नई आवाज़ तैयार करें।"
    override val voiceStudioCloneModeRecord = "आवाज़ रिकॉर्ड / अपलोड"
    override val voiceStudioCloneModePrompt = "लिखकर आवाज़ बनाएँ"
    override val voiceStudioVoiceNameLabel = "आवाज़ का नाम"
    override val voiceStudioVoiceNameHint = "जैसे: मेरी आवाज़, आरव, मीरा"
    override val voiceStudioClonePromptLabel = "कैसी आवाज़ चाहिए लिखें"
    override val voiceStudioClonePromptHint = "जैसे: 25 वर्षीय शांत और मधुर हिन्दी आवाज़, कहानी सुनाने जैसा गर्मजोशी भरा स्वर"
    override val voiceStudioSampleStepTitle = "चरण 1: आवाज़ का नमूना (10–20 सेकंड)"
    override val voiceStudioConsentStepTitle = "चरण 2: सहमति ऑडियो रिकॉर्ड"
    override val voiceStudioConsentReadAloud = "साफ़ आवाज़ में पढ़कर रिकॉर्ड करें: \"मैं अपनी आवाज़ क्लोन करने की अनुमति देता हूँ।\""
    override val voiceStudioRecordBtn = "रिकॉर्ड करें"
    override val voiceStudioStopRecordBtn = "रिकॉर्डिंग रोकें"
    override val voiceStudioRecordingSec: (Int) -> String = { sec -> "रिकॉर्डिंग जारी... ${sec}से." }
    override val voiceStudioUploadAudioBtn = "फ़ाइल अपलोड"
    override val voiceStudioSampleReady: (String) -> String = { label -> "तैयार: $label" }
    override val voiceStudioCreateCloneBtn = "वॉइस क्लोन बनाएँ"
    override val voiceStudioCreateDesignBtn = "कस्टम आवाज़ बनाएँ"
    override val voiceStudioCreatingVoice = "Gemini पर आवाज़ बन रही है..."
    override val voiceStudioSavedVoicesEmpty = "अभी तक कोई क्लोन या कस्टम आवाज़ नहीं बनाई गई है।"
    override val voiceStudioDeleteVoiceDesc = "आवाज़ हटाएँ"
    override val voiceStudioSavedToDownloads: (String) -> String = { path -> "सहेजा गया: $path" }
    override val voiceStudioVoiceCreatedMsg: (String) -> String = { name -> "\"$name\" आवाज़ सफलतापूर्वक जुड़ गई!" }
    override val voiceStudioMicPermRequired = "आवाज़ रिकॉर्ड करने के लिए माइक्रोफ़ोन अनुमति आवश्यक है।"
    override val voiceStudioEmptyTextErr = "कृपया पहले कुछ पाठ लिखें।"
    override val voiceStudioMissingCloneNameErr = "कृपया आवाज़ का नाम लिखें।"
    override val voiceStudioMissingSamplesErr = "क्लोनिंग के लिए नमूना ऑडियो और सहमति ऑडियो दोनों जोड़ें।"
    override val voiceStudioMissingPromptErr = "कृपया आवाज़ के बारे में विवरण लिखें।"
    override val voiceStudioStyleLabel: (String) -> String = { voiceId ->
        when (voiceId.lowercase()) {
            "aoede" -> "गर्मजोशी व स्वाभाविक"
            "leda" -> "युवा और कोमल"
            "zephyr" -> "चमकदार और स्पष्ट"
            "kore" -> "दमदार और भावपूर्ण"
            "despina" -> "शांत और सौम्य"
            "sulafat" -> "मित्रवत और आत्मीय"
            "autonoe" -> "जीवंत और ऊर्जावान"
            "charon" -> "गहरी और स्पष्ट"
            "puck" -> "जीवंत और मिलनसार"
            "fenrir" -> "मज़बूत और नाटकीय"
            "orus" -> "गंभीर और संतुलित"
            "gacrux" -> "परिपक्व और शांत"
            "vindemiatrix" -> "मधुर कथावाचक"
            else -> voiceId
        }
    }
    override val voiceStudioGenderBadge: (VoiceGenderTag) -> String = { gender ->
        if (gender == VoiceGenderTag.MALE) "लड़का" else "लड़की"
    }
}
