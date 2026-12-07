package com.example.ui.i18n

import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.SubAgentRole
import com.example.model.UserGender
import com.example.model.VoiceEmotionPreset
import com.example.model.VoiceEngineMode
import com.example.model.VoiceGenderTag

fun banglaMayaStrings(): MayaStrings = BanglaMayaStrings

private object BanglaMayaStrings : MayaStrings {
    override val navHome = "হোম"
    override val navScan = "স্ক্যান"
    override val navVoiceStudio = "ভয়েস"
    override val navMemories = "স্মৃতি"
    override val navChat = "চ্যাট"
    override val navVoiceSpeakWith: (String) -> String = { name -> "$name-এর সাথে কথা বলুন" }
    override val openMenuDesc = "মেনু খুলুন"
    override val openSettingsDesc = "সেটিংস খুলুন"
    override val openNotificationsDesc = "নোটিফিকেশন"
    override val openSetupDesc = "মায়া সেটআপ"
    override val backDesc = "পিছনে যান"
    override val cancel = "বাতিল"
    override val save = "সংরক্ষণ"
    override val delete = "মুছুন"
    override val close = "বন্ধ করুন"
    override val activeBadge = "সক্রিয়"
    override val recommendedBadge = "সেরা"
    override val freeBadge = "ফ্রি"
    override val unlockedBadge = "আনলকড"

    override val authAppTitle = "মায়া AI"
    override val authSubtitle = "বাংলা, हिन्दी ও English — সম্পূর্ণ ফ্রি এবং আনলকড।"
    override val authLanguageLabel = "অ্যাপ ও কথার ভাষা বেছে নিন"
    override val authFeatureLiveVoiceTitle = "লাইভ ভয়েস কল (Gemini Live)"
    override val authFeatureLiveVoiceSub = "অর্বি ট্যাপ করুন — সাথে সাথে কথা বলুন, স্ক্রিন দেখান এবং ফোন চালান।"
    override val authFeaturePhoneTitle = "পূর্ণ ফোন কন্ট্রোল ও অ্যাক্সেসিবিলিটি"
    override val authFeaturePhoneSub = "যেকোনো অ্যাপ খুলুন, স্ক্রল করুন, টাইপ করুন, কল বা মেসেজ পাঠান।"
    override val authFeaturePersonalTitle = "স্মৃতি, জার্নাল ও পার্সোনা"
    override val authFeaturePersonalSub = "৪টি পার্সোনা, কাস্টম কম্প্যানিয়ন মোড, কোডিং স্টুডিও ও ক্লাউড সিঙ্ক।"
    override val authGoogleButton = "Google দিয়ে চালিয়ে যান"
    override val authContinueNoSignIn = "সাইন-ইন ছাড়াই অন-ডিভাইস চালান"
    override val authPrivacyFooter = "পাসওয়ার্ড, OTP, PIN বা কার্ড নম্বর কখনো সংরক্ষণ করা হয় না।"
    override val authSigningIn = "সাইন ইন হচ্ছে..."
    override val authGoogleError = "Google সাইন-ইন সম্পন্ন করা যায়নি।"
    override val authSignedInNoUid = "সাইন-ইন সফল হয়েছে কিন্তু ইউজার আইডি পাওয়া যায়নি।"

    override val drawerHeaderTitle = "মায়া AI স্টুডিও"
    override val drawerHeaderSub = "স্মার্ট সঙ্গী ও ফোন নিয়ন্ত্রণ"
    override val drawerSectionStudio = "স্টুডিও ও টুলস"
    override val drawerSectionAgent = "এজেন্ট ও অটোমেশন"
    override val drawerSectionAutomation = "অটোমেশন ও নিয়ম"
    override val drawerSectionApp = "অ্যাপ ও তথ্য"
    override val drawerJournalTitle = "জার্নাল ও মুড"
    override val drawerCodingTitle = "কোডিং স্টুডিও"
    override val drawerGamesTitle = "গেমস ও ধাঁধা"
    override val drawerBrowserTitle = "স্মার্ট ব্রাউজার"
    override val drawerRulesTitle = "আমার নিয়মাবলি"
    override val drawerQuickActionsTitle = "কুইক অ্যাকশন"
    override val drawerSkillsTitle = "স্কিল ও প্লেবুক"
    override val drawerSubAgentsTitle = "AI সাব-এজেন্ট"
    override val drawerConnectorsTitle = "কানেক্টরস (GitHub / Telegram)"
    override val drawerAiEmailTitle = "AI ইমেইল লেখক"
    override val drawerPhoneControlTitle = "ফোন কন্ট্রোল হাব"
    override val drawerNotificationsTitle = "নোটিফিকেশন"
    override val drawerSettingsTitle = "সেটিংস"
    override val drawerAboutTitle = "সম্পর্কে ও গোপনীয়তা"
    override val drawerSignOut = "সাইন আউট"
    override val studyPromptTemplate: (String) -> String = { topic -> "আমাকে সহজ ও ধাপে ধাপে বুঝিয়ে দাও এবং অনুশীলনের প্রশ্ন দাও: $topic" }
    override val subAgentActivatedBanner: (String) -> String = { title -> "সাব-এজেন্ট সক্রিয়: $title" }
    override val phoneActionOpenedWeather = "আবহাওয়া আপডেট করা হয়েছে।"
    override val phoneActionOpenedSettings = "সেটিংস খোলা হয়েছে।"
    override val musicSearchError = "মিউজিক অ্যাপ খোলা যায়নি।"

    override val morningGreeting: (String) -> String = { name -> "সুপ্রভাত, $name" }
    override val afternoonGreeting: (String) -> String = { name -> "শুভ অপরাহ্ন, $name" }
    override val eveningGreeting: (String) -> String = { name -> "শুভ সন্ধ্যা, $name" }
    override val homeBannerReady = "লাইভ Gemini AI সক্রিয় • সম্পূর্ণ ফ্রি ও আনলকড।"
    override val homeSetupPrompt: (String) -> String = { name -> "$name সেটআপ করুন (ফ্রি Gemini Key + অনুমতি)" }
    override val homeSetupButton = "সেটআপ"
    override val liveConnecting = "লাইভ কল সংযুক্ত হচ্ছে..."
    override val liveSpeaking: (String) -> String = { name -> "$name কথা বলছে..." }
    override val liveTapOrbHint = "সরাসরি লাইভ কল শুরু করতে অর্ব ট্যাপ করুন"
    override val liveMute = "মিউট"
    override val liveUnmute = "আনমিউট"
    override val livePrivate = "প্রাইভেট"
    override val livePrivateOn = "প্রাইভেট চালু"
    override val liveScreen = "স্ক্রিন"
    override val liveScreenOn = "স্ক্রিন চালু"
    override val liveEnd = "কল কাটুন"
    override val liveListeningStatus = "শুনছি..."
    override val liveSpeakingStatus = "কথা বলছি..."
    override val liveMicMutedStatus = "মাইক মিউট"
    override val pillStudy = "পড়াশোনা"
    override val pillWeather = "আবহাওয়া"
    override val pillSettings = "সেটিংস"
    override val pillMusic = "গান"
    override val weatherCardTitle = "আবহাওয়া"
    override val weatherTapRefresh = "রিফ্রেশ করতে ট্যাপ করুন"
    override val journalCardTitle = "জার্নাল"
    override val journalEntriesCount: (Int) -> String = { count -> "${count}টি এন্ট্রি" }
    override val journalEmptyHint = "মনের কথা লিখে রাখুন"
    override val activeRulesTitle = "সক্রিয় নিয়ম"
    override val rulesCount: (Int) -> String = { count -> "${count}টি নিয়ম" }
    override val ruleSavedDefault = "সংরক্ষিত নিয়ম অনুসরণ করা হচ্ছে।"
    override val memoriesSummaryTitle = "স্মৃতি ও নিরাপত্তা"
    override val memoriesSavedCount: (Int) -> String = { count -> "${count}টি স্মৃতি সংরক্ষিত" }
    override val memoriesAutoActive = "স্বয়ংক্রিয় স্মৃতি চালু আছে"
    override val quickAskPlaceholder = "এখানে দ্রুত প্রশ্ন লিখুন..."
    override val quickAskSendDesc = "প্রশ্ন পাঠান"
    override val quickStudyDialogTitle = "সহজ পড়াশোনা"
    override val quickStudyTopicLabel = "কোন বিষয়টি বুঝতে চান?"
    override val quickStudyStart = "শুরু করুন"
    override val quickCityDialogTitle = "আবহাওয়ার শহর পরিবর্তন"
    override val quickCityLabel = "শহরের নাম লিখুন"
    override val quickCityUpdate = "আপডেট"
    override val quickMusicDialogTitle = "গান চালান"
    override val quickMusicSongLabel = "গান বা শিল্পীর নাম"
    override val quickMusicPlay = "চালান"

    override val chatScreenTitle: (String) -> String = { name -> "$name-এর সাথে চ্যাট" }
    override val chatStopDesc = "কথা থামান"
    override val chatClearButton = "মুছুন"
    override val chatTyping: (String) -> String = { name -> "$name লিখছে..." }
    override val chatPhotoAttached = "ছবি যুক্ত করা হয়েছে"
    override val chatRemoveImageDesc = "ছবি সরান"
    override val chatEmptyHint: (String) -> String = { name -> "নিচের যেকোনো প্রশ্ন বা আপনার মনের কথা $name-কে বলুন।" }
    override val chatInputPlaceholder: (String) -> String = { name -> "$name-কে মেসেজ লিখুন..." }
    override val chatAttachPhotoDesc = "ছবি যুক্ত করুন"
    override val chatSendDesc = "পাঠান"
    override val chatReadAloud = "শুনুন"
    override val chatRestoredBadge = "পুনরুদ্ধারকৃত"
    override val chatStarter1: (String) -> String = { name -> "তুমি কেমন আছো $name?" }
    override val chatStarter2: (String) -> String = { _ -> "আজকের কাজগুলো গুছিয়ে দাও।" }
    override val chatStarter3 = "কবিতা বা মন ভালো করা কথা শোনাও।"
    override val chatStarter4: (String) -> String = { name -> "নতুন কিছু শেখাও তো $name।" }

    override val scanTitle = "স্ক্যান"
    override val scanHeaderTitle = "ভিশন স্ক্যান"
    override val scanHeaderSub = "যেকোনো নোট, প্রশ্ন, কোড বা ছবি তুলে মায়াকে দেখান ও বুঝে নিন।"
    override val scanPromptLabel = "ছবি নিয়ে আপনার প্রশ্ন"
    override val scanPresetExplain = "সহজ বাংলায় বুঝিয়ে দাও"
    override val scanPresetSummarize = "মূল বিষয়গুলো সংক্ষেপে বলো"
    override val scanPresetSolve = "ধাপে ধাপে সমাধান করো"
    override val scanCameraButton = "ক্যামেরা"
    override val scanGalleryButton = "গ্যালারি"
    override val scanResultHeader: (String) -> String = { name -> "$name-এর বিশ্লেষণ" }
    override val scanLoading: (String) -> String = { name -> "$name ছবিটি দেখছে..." }
    override val scanCamPermissionDenied = "ক্যামেরা অনুমতি ছাড়া ছবি তোলা যাবে না।"
    override val scanSelectedImageDesc = "নির্বাচিত ছবি"

    override val memoriesTitle = "স্মৃতি (Memories)"
    override val aboutMeSection = "আমার সম্পর্কে"
    override val memoriesCountLabel: (Int) -> String = { count -> "${count}টি সংরক্ষিত" }
    override val noAboutMeHint = "এখনো কোনো স্মৃতি যোগ করা হয়নি — '+' চাপুন বা স্বয়ংক্রিয় স্মৃতি চালু রাখুন।"
    override val pinMemoryDesc = "স্মৃতি পিন করুন"
    override val deleteMemoryDesc = "স্মৃতি মুছুন"
    override val learnedTasksSection = "শেখা কাজসমূহ"
    override val autoMemoryTitle = "স্বয়ংক্রিয় স্মৃতি"
    override val autoMemorySub = "চ্যাট থেকে গুরুত্বপূর্ণ ব্যক্তিগত পছন্দ মনে রাখুন"
    override val memoriesPrivacyRule = "পাসওয়ার্ড, OTP, PIN এবং কার্ড নম্বর কখনোই সংরক্ষণ হয় না। আপনার স্মৃতি নিরাপদে সংরক্ষিত থাকে।"
    override val backupRestoreTitle = "ব্যাকআপ ও পুনরুদ্ধার"
    override val backupExportButton = "JSON এক্সপোর্ট"
    override val backupImportButton = "JSON রিস্টোর"
    override val addMemoryFabDesc = "স্মৃতি যোগ করুন"
    override val addMemoryDialogTitle = "নতুন স্মৃতি যোগ"
    override val addMemoryCategoryLabel = "বিভাগ (যেমন: পছন্দ, কাজ, পরিবার)"
    override val addMemoryContentLabel = "মায়াকে কী মনে রাখতে হবে?"
    override val runTaskDialogTitle: (String) -> String = { title -> "$title চালান" }
    override val runTaskTopicLabel = "বিষয় বা প্রম্পট লিখুন"
    override val runTaskButton = "চালান"

    override val settingsTitle = "সেটিংস"
    override val settingsPersonalTitle = "ব্যক্তিগত তথ্য"
    override val settingsAssistantTitle = "অ্যাসিস্ট্যান্ট ও ভাষা"
    override val settingsCompanionTitle = "কম্প্যানিয়ন মোড"
    override val settingsSecretTitle = "গোপন সেটিংস ও ব্যাকআপ"
    override val settingsPermissionsTitle = "ফোন অনুমতি"
    override val settingsVoiceSection = "ভয়েস ও কণ্ঠস্বর"
    override val settingsVoiceEngineTitle = "ভয়েস ইঞ্জিন"
    override val settingsVoiceChoiceTitle = "কণ্ঠস্বর পছন্দ করুন"
    override val settingsVoicePreviewHint = "১৩টি কণ্ঠস্বর ও নমুনা শুনুন"
    override val settingsMoreSection = "অতিরিক্ত সেটিংস"
    override val settingsDarkThemeTitle = "থিম মোড"
    override val settingsThemeSystem = "সিস্টেম"
    override val settingsThemeDark = "ডার্ক"
    override val settingsThemeLight = "লাইট"
    override val settingsSetupWizardTitle = "মায়া সেটআপ উইজার্ড"
    override val settingsSetupWizardSub = "Gemini Key, অনুমতি ও অ্যাক্সেসিবিলিটি সেটআপ"

    override val personalTitle = "ব্যক্তিগত তথ্য"
    override val personalNameLabel = "আপনার নাম"
    override val personalGenderLabel = "সম্বোধন লিঙ্গ"
    override val personalPhoneLabel = "ফোন নম্বর"
    override val personalMusicAppLabel = "প্রিয় মিউজিক অ্যাপ"
    override val personalFavSongLabel = "প্রিয় গান"
    override val personalGeminiKeyLabel = "Gemini API Key (ঐচ্ছিক)"
    override val personalSaveButton = "তথ্য সংরক্ষণ করুন"

    override val assistantSettingsTitle = "অ্যাসিস্ট্যান্ট ও ভাষা"
    override val assistantNameLabel = "অ্যাসিস্ট্যান্টের নাম"
    override val assistantPersonaLabel = "পার্সোনা (চরিত্র)"
    override val assistantLanguageLabel = "অ্যাপ ও কথার ভাষা"
    override val assistantAutoMemTitle = "স্বয়ংক্রিয় স্মৃতি (Auto-memory)"
    override val assistantAutoMemSub = "কথাবার্তা থেকে নিরাপদ ও দরকারি তথ্য মনে রাখবে"
    override val assistantSaveButton = "সেটিংস সংরক্ষণ করুন"

    override val voiceSettingsTitle = "ভয়েস ও কণ্ঠস্বর"
    override val voiceEngineHeading = "ভয়েস ইঞ্জিন মোড"
    override val voiceChoiceHeading = "Gemini কণ্ঠস্বর তালিকা"
    override val voicePreviewDesc = "কণ্ঠস্বরের নমুনা শুনুন"

    override val companionSettingsTitle = "কম্প্যানিয়ন মোড"
    override val companionAgeBadge = "১৮+ সুরক্ষা"
    override val companionPrivacyLine = "সমস্ত স্তরে ১৮ বছরের কম বয়সীদের সুরক্ষা সর্বদা সক্রিয় থাকে।"
    override val companionMinorRule = "১৮ বছরের কম বয়সীদের কোনো বিষয় এলে সাথে সাথে Friendly মোডে লক হয়ে যাবে।"
    override val companionCustomActiveTitle = "সক্রিয় কাস্টম প্রোফাইল"
    override val companionCustomNameDisplay: (String) -> String = { n -> "নাম: $n" }
    override val companionCustomRelDisplay: (String) -> String = { r -> "সম্পর্ক: $r" }
    override val companionCustomDescDisplay: (String) -> String = { d -> "বিবরণ: $d" }
    override val companionCustomEditButton = "কাস্টম বিবরণ সম্পাদনা"
    override val companionCustomNotSet = "নির্ধারিত নয়"
    override val companionCustomDialogTitle = "কাস্টম কম্প্যানিয়ন সেটআপ"
    override val companionCustomNameLabel = "আপনার নাম"
    override val companionCustomRelLabel = "আপনার সাথে সম্পর্ক"
    override val companionCustomRelPlaceholder = "যেমন: গার্লফ্রেন্ড, স্ত্রী, মেন্টর, সেরা বন্ধু"
    override val companionCustomDescLabel = "বিস্তারিত আচরণের নির্দেশনা (Custom Description)"
    override val companionCustomDescPlaceholder = "সে কীভাবে কথা বলবে, অনুভূতি প্রকাশ করবে এবং আচরণ করবে তা লিখুন..."
    override val companionCustomSaveButton = "কাস্টম মোড সংরক্ষণ"
    override val ageConfirm1Title = "বয়স যাচাই (১/২)"
    override val ageConfirm1Body = "Intense (18+) মোডে গভীর আবেগ ও নৈকট্যপূর্ণ কথাবার্তা থাকে। আপনি কি নিশ্চিত যে আপনার বয়স ১৮ বছর বা তার বেশি?"
    override val ageConfirm1Btn = "হ্যাঁ, আমার বয়স ১৮+"
    override val ageConfirm2Title = "চূড়ান্ত নিশ্চিতকরণ (২/২)"
    override val ageConfirm2Body = "এই মোডে প্রাপ্তবয়স্ক ও আবেগপূর্ণ আলাপ থাকবে (১৮+ নিরাপত্তা নীতি মেনে)। চালিয়ে যেতে চান?"
    override val ageConfirm2Btn = "চালু করুন"

    override val secretSettingsTitle = "গোপন সেটিংস"
    override val appLockPinTitle = "অ্যাপ লক (PIN)"
    override val appLockPinSub = "অ্যাপ খোলার আগে ৪-সংখ্যার পিন চাইবে"
    override val appLockPinLabel = "৪-সংখ্যার পিন"
    override val appLockPinError = "অনুগ্রহ করে ৪-সংখ্যার পিন লিখুন।"
    override val appLockUpdatePin = "পিন আপডেট"
    override val appLockEnable = "লক চালু করুন"
    override val appLockTurnOff = "বন্ধ করুন"
    override val biometricTitle = "ফিঙ্গারপ্রিন্ট আনলক"
    override val biometricReadySub = "পিন লক চালু থাকলে ফিঙ্গারপ্রিন্ট দিয়ে আনলক করুন"
    override val biometricNotReadySub = "এই ডিভাইসে বায়োমেট্রিক যুক্ত করা নেই"
    override val batterySaverTitle = "ব্যাটারি সেভার"
    override val batterySaverSub = "অর্ব অ্যানিমেশন ও ব্যাটারি খরচ কম রাখুন"
    override val backupDataTitle = "ডেটা ব্যাকআপ ও পুনরুদ্ধার"
    override val devicePermissionsTitle = "ডিভাইস অনুমতি"
    override val permMicLabel = "মাইক্রোফোন (ভয়েস কল)"
    override val permCamLabel = "ক্যামেরা (স্ক্যান)"
    override val permLocLabel = "আনুমানিক অবস্থান (আবহাওয়া)"
    override val grantPermissionsButton = "অনুমতি দিন"

    override val setupHeaderTitle: (String) -> String = { name -> "$name সেটআপ করুন" }
    override val setupStepOf: (Int, Int) -> String = { s, t -> "ধাপ $s / $t" }
    override val setupStep1Title = "আপনার Gemini Key দিন"
    override val setupStep1Body: (String) -> String = { name -> "${name}-এর কণ্ঠস্বর ও বুদ্ধিমত্তা Google Gemini-র মাধ্যমে চলে। এই Key ছাড়া সে শুনতে বা উত্তর দিতে পারবে না। এটি সম্পূর্ণ ফ্রি।" }
    override val setupStep1Instructions: (String) -> List<String> = { name ->
        listOf(
            "নিচের \"ফ্রি Key নিন\" চাপুন। Google AI Studio খুলবে।",
            "আপনার Google অ্যাকাউন্ট দিয়ে সাইন ইন করুন।",
            "\"Create API key\" চাপুন, প্রোজেক্ট বেছে \"Copy\" করুন।",
            "${name}-এ ফিরে এসে \"পেস্ট করুন\" চাপুন।"
        )
    }
    override val setupFreeKeyButton = "ফ্রি Key নিন"
    override val setupBrowserError: (String) -> String = { url -> "ব্রাউজার খোলেনি। ম্যানুয়ালি $url খুলুন।" }
    override val setupKeyPlaceholder = "আপনার Key এখানে দিন"
    override val setupPasteKeyButton = "পেস্ট করুন"
    override val setupEmptyClipError = "ক্লিপবোর্ড খালি — আগে Google AI Studio থেকে Key কপি করুন।"
    override val setupEmptyKeyError = "আপনার Gemini Key দিন বা পেস্ট করুন চাপুন।"
    override val setupInvalidKeyError = "API Key সঠিক নয়।"
    override val setupKeyPrivacyNote: (String) -> String = { name -> "Key সম্পূর্ণ ফ্রি এবং এনক্রিপ্টেড অবস্থায় শুধু আপনার ডিভাইসে ${name}-কে চালানোর জন্য ব্যবহৃত হয়।" }
    override val setupCheckingKey = "যাচাই হচ্ছে..."
    override val setupSaveAndNext = "সংরক্ষণ করে এগিয়ে যান"
    override val setupAlreadyAddedKey = "আমি আগেই Key দিয়েছি"
    override val setupSkipForNow = "এখন এড়িয়ে যান"
    override val setupStep2Title: (String) -> String = { name -> "${name}-কে ফোন ব্যবহারের অনুমতি দিন" }
    override val setupStep2Body = "একবার ট্যাপ করুন — শুধু মাইক্রোফোন বাধ্যতামূলক; বাকিগুলো দিলে সে ফোনের সব কাজ করতে পারবে।"
    override val setupPermMicTitle = "মাইক্রোফোন"
    override val setupPermMicDesc: (String) -> String = { name -> "যাতে আপনি ${name}-এর সাথে কথা বলতে পারেন। এটি আবশ্যক।" }
    override val setupPermCamTitle = "ক্যামেরা"
    override val setupPermCamDesc = "যাতে সে ছবি তুলতে বা আপনার দেখানো দৃশ্য দেখতে পারে।"
    override val setupPermCallTitle = "ফোন কল"
    override val setupPermCallDesc = "যাতে সে আপনার হয়ে কল করতে পারে।"
    override val setupPermContactsTitle = "কন্টাক্টস"
    override val setupPermContactsDesc = "যাতে শুধু নাম বললেই সে নম্বর খুঁজে পায়।"
    override val setupPermSmsTitle = "এসএমএস"
    override val setupPermSmsDesc = "যাতে সে টেক্সট মেসেজ পাঠাতে পারে।"
    override val setupPermLocTitle = "অবস্থান (Location)"
    override val setupPermLocDesc = "আবহাওয়া, রাস্তা ও আপনার অবস্থান জানার জন্য।"
    override val setupPermPhoneStateTitle = "কল ধরা ও পরিচালনা"
    override val setupPermPhoneStateDesc = "কে কল করছে তা জানানোর ও কল সামলানোর জন্য।"
    override val setupPermNotifTitle = "নোটিফিকেশন"
    override val setupPermNotifDesc = "যাতে ব্যাকগ্রাউন্ডে লাইভ কল সচল থাকে।"
    override val setupAllowAllButton = "সব অনুমতি দিন"
    override val setupNextButton = "এগিয়ে যান"
    override val setupMicReadyHint = "মাইক্রোফোন প্রস্তুত — এগিয়ে যান চাপুন।"
    override val setupStep3Title: (String) -> String = { name -> "${name}-কে বাড়তি সক্ষমতা দিন" }
    override val setupStep3Body: (String) -> String = { name -> "প্রতিটি অন করলে ${name} WhatsApp মেসেজ পড়তে, পর্দা দেখতে, যেকোনো অ্যাপে ট্যাপ ও স্ক্রল করতে এবং ফোনের ওপর ভাসমান আইকন হয়ে থাকতে পারবে।" }
    override val setupEnabledBadge = "চালু আছে"
    override val setupOpenSettingsButton = "সেটিংস খুলুন"
    override val setupAccTitle: (String) -> String = { name -> "অ্যাক্সেসিবিলিটি (${name} পর্দার লেখা পড়তে ও চালাতে পারবে)" }
    override val setupAccDesc: (String) -> String = { name -> "${name}-কে অন্য অ্যাপ খুলতে, স্ক্রল করতে, লিখতে ও ট্যাপ করতে দেয়।" }
    override val setupNotifReaderTitle = "নোটিফিকেশন রিডার (আগত মেসেজ পড়া)"
    override val setupNotifReaderDesc: (String) -> String = { name -> "${name}-কে WhatsApp মেসেজ, মিসড কল ও অ্যালার্ট পড়ে শোনাতে দেয়।" }
    override val setupOverlayTitle: (String) -> String = { name -> "অন্যান্য অ্যাপের ওপর ভাসমান (${name} ফ্লোটিং আইকন)" }
    override val setupOverlayDesc: (String) -> String = { name -> "যেকোনো অ্যাপে গেলে ছোট ভাসমান ${name} আইকন ও সরাসরি স্ক্রিন শেয়ার দেখাবে।" }
    override val setupFinishButton: (String) -> String = { name -> "সব প্রস্তুত — ${name}-এ প্রবেশ করুন" }

    override val journalScreenTitle = "জার্নাল ও মুড"
    override val journalAddMoodButton = "মুড নোট"
    override val journalEmptyTitle = "এখনো কোনো জার্নাল লেখা নেই"
    override val journalEmptySub = "উপরের মুড নোট বাটনে ট্যাপ করে আপনার প্রথম অনুভূতি লিখে রাখুন।"
    override val journalDialogTitle = "নতুন জার্নাল ও মুড"
    override val journalTitleLabel = "শিরোনাম"
    override val journalNoteLabel = "আপনার মনের কথা লিখুন"
    override val journalMoodLabel = "মুড বেছে নিন"
    override val journalMoodSubLabel = "সংক্ষিপ্ত মুড নোট"
    override val moodHappy = "আনন্দিত"
    override val moodRomantic = "রোমান্টিক"
    override val moodCalm = "শান্ত"
    override val moodLow = "মন খারাপ"
    override val moodFocused = "মনোযোগী"
    override val codingTitle = "কোডিং স্টুডিও"
    override val codingPromptPlaceholder = "আপনার কী কোড, অ্যাপ স্ক্রিন বা HTML পেজ দরকার?"
    override val codingGenerateButton = "কোড তৈরি করুন"
    override val codingGenerating = "কোড লেখা হচ্ছে..."
    override val codingLivePreviewTitle = "লাইভ HTML প্রিভিউ"
    override val gamesTitle = "গেমস ও ধাঁধা"
    override val gamesHeaderSub = "যেকোনো গেম বেছে নিয়ে মায়ার সাথে খেলুন।"
    override val gameQuizTitle = "সাধারণ জ্ঞান কুইজ"
    override val gameQuizDesc = "প্রতিটি প্রশ্নে মজাদার প্রশ্নোত্তর চ্যালেঞ্জ"
    override val gameWordTitle = "শব্দ জোড়া খেলা"
    override val gameWordDesc = "বাংলা ও ইংরেজি শব্দ দিয়ে চটপটে খেলা"
    override val gameRiddleTitle = "মজাদার ধাঁধা"
    override val gameRiddleDesc = "মাথা খাটানো বুদ্ধির ধাঁধা ও উত্তর"
    override val gameMemoryTitle = "রহস্য ও গল্প"
    override val gameMemoryDesc = "ইন্টারেক্টিভ রহস্য সমাধানের গল্প"
    override val gameYourMoveLabel = "আপনার উত্তর বা চাল লিখুন"
    override val gameSendMoveButton = "চাল পাঠান"
    override val gameThinking = "পরবর্তী ধাপ ভাবা হচ্ছে..."
    override val gameDefaultStartMove = "শুরু করো!"
    override val browserTitle = "স্মার্ট ব্রাউজার"
    override val browserSearchLabel = "খুঁজুন বা URL লিখুন"
    override val browserOpenButton = "খুলুন"
    override val browserQuickLinksTitle = "দ্রুত লিঙ্কসমূহ"
    override val rulesTitle = "আমার নিয়মাবলি"
    override val rulesBannerText = "নিচের সব সক্রিয় নিয়ম চ্যাট ও লাইভ ভয়েস কলে সরাসরি মেনে চলা হয়।"
    override val rulesEmptyTitle = "এখনো কোনো ব্যক্তিগত নিয়ম যোগ করা হয়নি"
    override val rulesAddDialogTitle = "নতুন নিয়ম যোগ করুন"
    override val rulesTextLabel = "নিয়ম লিখুন (যেমন: সংক্ষেপে ও স্পষ্ট উত্তর দেবে)"
    override val quickActionsTitle = "কুইক অ্যাকশন"
    override val quickActionsSub = "এক ট্যাপে দরকারি কাজ ও টুলস খুলুন"
    override val quickActionMusic = "গান চালান"
    override val quickActionMaps = "ম্যাপস খুলুন"
    override val quickActionPhone = "ফোন কন্ট্রোল"
    override val quickActionMail = "AI ইমেইল"
    override val quickActionScan = "ভিশন স্ক্যান"
    override val quickActionCode = "কোড স্টুডিও"
    override val skillsTitle = "স্কিল ও প্লেবুক"
    override val skillsAddButton = "নতুন স্কিল"
    override val skillsBuiltInHeader = "বিল্ট-ইন প্লেবুক"
    override val skillsMyCloudHeader = "আমার ক্লাউড স্কিলস"
    override val skillsEmptyHint = "এখনো কোনো কাস্টম স্কিল যোগ করা হয়নি।"
    override val skillsRunButton = "চালান"
    override val skillsDialogTitle = "নতুন ক্লাউড স্কিল"
    override val skillsNameLabel = "স্কিলের নাম"
    override val skillsCategoryLabel = "বিভাগ"
    override val skillsDescLabel = "সংক্ষিপ্ত বিবরণ"
    override val skillsPromptLabel = "AI নির্দেশনা (Prompt)"
    override val subAgentsTitle = "AI সাব-এজেন্ট"
    override val subAgentsSub: (String) -> String = { name -> "কাজ অনুযায়ী $name-এর বিশেষজ্ঞ ভূমিকা বেছে নিন" }
    override val connectorsTitle = "কানেক্টরস"
    override val connectorsGithubTitle = "GitHub লাইভ রিপোজিটরি"
    override val connectorsGithubSub = "যেকোনো GitHub ইউজারনেমের পাবলিক রিপো দেখুন"
    override val connectorsGithubUserLabel = "GitHub ইউজারনেম"
    override val connectorsGithubTokenLabel = "Personal Access Token (ঐচ্ছিক)"
    override val connectorsGithubFetchBtn = "রিপো লোড করুন"
    override val connectorsTelegramTitle = "Telegram বট কানেক্টর"
    override val connectorsTelegramSub = "বট টোকেন ও চ্যাট আইডি দিয়ে সরাসরি মেসেজ পাঠান"
    override val connectorsBotTokenLabel = "Telegram Bot Token"
    override val connectorsChatIdLabel = "Chat ID"
    override val connectorsMessageLabel = "মেসেজ লিখুন"
    override val connectorsSendBtn = "মেসেজ পাঠান"
    override val aiEmailTitle = "AI ইমেইল লেখক"
    override val aiEmailSub = "বিষয় লিখলেই মায়া সুন্দর ইমেইল লিখে দেবে ও অ্যাপে খুলবে"
    override val aiEmailToLabel = "প্রাপকের ইমেইল (To)"
    override val aiEmailTopicLabel = "ইমেইলের বিষয়"
    override val aiEmailDetailsLabel = "মূল বক্তব্য লিখুন"
    override val aiEmailDraftBtn = "AI দিয়ে লিখুন"
    override val aiEmailOpenAppBtn = "ইমেইল অ্যাপে খুলুন"
    override val phoneControlTitle = "ফোন কন্ট্রোল হাব"
    override val phoneControlSub = "টর্চ, অ্যালার্ম, টাইমার, কল, এসএমএস ও সেটিংস সরাসরি নিয়ন্ত্রণ করুন"
    override val phoneFlashTitle = "ফ্ল্যাশলাইট"
    override val phoneFlashOn = "টর্চ চালু"
    override val phoneFlashOff = "টর্চ বন্ধ"
    override val phoneAlarmTitle = "অ্যালার্ম ও টাইমার"
    override val phoneHourLabel = "ঘণ্টা (২৪ঘ)"
    override val phoneMinuteLabel = "মিনিট"
    override val phoneSetAlarmBtn = "অ্যালার্ম সেট"
    override val phoneSetTimerBtn = "৬০সে. টাইমার"
    override val phoneCallSmsTitle = "কল ও এসএমএস"
    override val phoneNumberLabel = "নাম বা ফোন নম্বর"
    override val phoneSmsTextLabel = "এসএমএস বার্তা"
    override val phoneCallBtn = "কল করুন"
    override val phoneSmsBtn = "এসএমএস পাঠান"
    override val phonePanelsTitle = "সিস্টেম সেটিংস প্যানেল"
    override val notificationsTitle = "নোটিফিকেশন"
    override val notificationsMarkRead = "সব পঠিত"
    override val notificationsEmpty = "এখন কোনো নোটিফিকেশন নেই।"
    override val aboutPrivacyTitle = "সম্পর্কে ও গোপনীয়তা"
    override val aboutAppSubtitle = "আপনার ব্যক্তিগত, জীবন্ত AI সঙ্গী"
    override val aboutModeNotice = "লাইভ Gemini AI সক্রিয় • সম্পূর্ণ ফ্রি ও আনলকড।"
    override val aboutSecurityTitle = "তথ্য সুরক্ষা ও গোপনীয়তা"
    override val aboutSecurityBody = "পাসওয়ার্ড, OTP, PIN এবং ব্যাংক কার্ড নম্বর কখনোই সংরক্ষণ করা হয় না। আপনার স্মৃতি ও চ্যাট কেবল আপনার অ্যাকাউন্টেই সুরক্ষিত থাকে।"
    override val aboutCompanionPolicyTitle = "কম্প্যানিয়ন মোড নীতিমালা"
    override val aboutCompanionPolicyBody = "সব স্তরে ১৮ বছরের কম বয়সীদের সুরক্ষা বাধ্যতামূলকভাবে সক্রিয় থাকে।"
    override val aboutFreeNotice = "সম্পূর্ণ ফ্রি ও সব ফিচার আনলকড।"
    override val pinLockTitle = "মায়া সুরক্ষিত"
    override val pinLockSubtitle = "অ্যাপ খোলার জন্য আপনার ৪-সংখ্যার পিন দিন"
    override val pinLockEnterLabel = "৪-সংখ্যার পিন লিখুন"
    override val pinLockUnlockBtn = "আনলক করুন"
    override val pinLockFingerprintBtn = "ফিঙ্গারপ্রিন্ট দিয়ে খুলুন"
    override val pinLockWrongPin = "পিন সঠিক নয়। আবার চেষ্টা করুন।"

    override val personaSubtitle: (AssistantPersona) -> String = { persona ->
        when (persona) {
            AssistantPersona.MAYA -> "উষ্ণ, যত্নশীল ও আবেগপ্রবণ সঙ্গী"
            AssistantPersona.FRIDAY -> "তীক্ষ্ণ, গোছানো ও কর্মমুখী"
            AssistantPersona.VENOM -> "সাহসী, রসিক ও স্পষ্টভাষী"
            AssistantPersona.JARVIS -> "শান্ত, বিশ্লেষণধর্মী ও প্রযুক্তিগতভাবে দক্ষ"
        }
    }
    override val companionTitle: (CompanionLevel) -> String = { level ->
        when (level) {
            CompanionLevel.FRIENDLY -> "বন্ধুত্বপূর্ণ (Friendly)"
            CompanionLevel.ROMANTIC -> "রোমান্টিক (Romantic)"
            CompanionLevel.INTENSE_18_PLUS -> "ইনটেন্স (১৮+)"
            CompanionLevel.CUSTOM -> "কাস্টম (Custom)"
        }
    }
    override val companionSummary: (CompanionLevel) -> String = { level ->
        when (level) {
            CompanionLevel.FRIENDLY -> "আপন ও যত্নশীল বন্ধু। কোনো রোমান্স নয়, তবে সব প্রশ্নের খোলামেলা ও সৎ উত্তর দেয়।"
            CompanionLevel.ROMANTIC -> "প্রেমময় সঙ্গী — মিষ্টি ফ্লার্ট, আদরভরা খুনসুটি ও ভালোবাসায় ভরা কথাবার্তা।"
            CompanionLevel.INTENSE_18_PLUS -> "গভীর নৈকট্য ও তীব্র আবেগপূর্ণ আলাপ। শুধুমাত্র ১৮+ বয়স নিশ্চিত করলে চালু হয়।"
            CompanionLevel.CUSTOM -> "নিজের মতো নাম, সম্পর্ক ও আচরণের নির্দেশনা লিখুন — সে ঠিক সেভাবেই কথা বলবে।"
        }
    }
    override val voiceEngineLabel: (VoiceEngineMode) -> String = { mode ->
        when (mode) {
            VoiceEngineMode.NORMAL -> "নরমাল মোড"
            VoiceEngineMode.AGENTIC -> "অ্যাডভান্সড এজেন্টিক"
        }
    }
    override val voiceEngineDesc: (VoiceEngineMode) -> String = { mode ->
        when (mode) {
            VoiceEngineMode.NORMAL -> "দ্রুত, হালকা ও স্বাভাবিক কথাবার্তার উত্তর"
            VoiceEngineMode.AGENTIC -> "গভীর চিন্তা, কোডিং, টুলস ও পূর্ণ ফোন নিয়ন্ত্রণ"
        }
    }
    override val genderLabel: (UserGender) -> String = { g -> if (g == UserGender.LADKA) "ছেলে (পুরুষ)" else "মেয়ে (নারী)" }
    override val subAgentTitle: (SubAgentRole) -> String = { role ->
        when (role) {
            SubAgentRole.GENERAL -> "মায়া মূল এজেন্ট"
            SubAgentRole.CODING_ARCHITECT -> "কোডিং ও অ্যাপ আর্কিটেক্ট"
            SubAgentRole.STUDY_RESEARCH -> "গবেষণা ও পড়াশোনা শিক্ষক"
            SubAgentRole.CREATIVE_STUDIO -> "সৃজনশীল ও গল্প পরিচালক"
            SubAgentRole.PHONE_COMMANDER -> "ফোন ও অটোমেশন এজেন্ট"
        }
    }
    override val subAgentSubtitle: (SubAgentRole) -> String = { role ->
        when (role) {
            SubAgentRole.GENERAL -> "সব কাজের সঙ্গী, দৈনন্দিন সাহায্য ও ফোন কন্ট্রোল"
            SubAgentRole.CODING_ARCHITECT -> "কোডিং, Android Kotlin, ডিবাগিং ও HTML/JS"
            SubAgentRole.STUDY_RESEARCH -> "বিষয়ের সহজ ব্যাখ্যা, কুইজ ও পরীক্ষার নোটস"
            SubAgentRole.CREATIVE_STUDIO -> "গল্প, কবিতা, স্ক্রিপ্ট ও ছবির প্রম্পট"
            SubAgentRole.PHONE_COMMANDER -> "কল, অ্যালার্ম, ইমেইল, এসএমএস ও অ্যাপ কমান্ড"
        }
    }
    override val voiceStyleLabel: (String) -> String = { id ->
        when (id.lowercase()) {
            "aoede" -> "হালকা-মিষ্টি"
            "kore" -> "দমদার"
            "leda" -> "তারুণ্যময়"
            "zephyr" -> "উজ্জ্বল"
            "laomedeia" -> "উচ্ছ্বল"
            "despina" -> "কোমল"
            "erinome" -> "স্পষ্ট"
            "callirrhoe" -> "নিশ্চিন্ত"
            "autonoe" -> "সজীব"
            "gacrux" -> "গম্ভীর"
            "pulcherrima" -> "অকপট"
            "sulafat" -> "উষ্ণ ও আন্তরিক"
            "vindemiatrix" -> "নরম"
            else -> id
        }
    }
    override val weatherConditionLabel: (String) -> String = { cond ->
        when (cond.lowercase()) {
            "clear sky" -> "পরিষ্কার আকাশ"
            "partly cloudy" -> "আংশিক মেঘলা"
            "overcast" -> "মেঘাচ্ছন্ন"
            "foggy" -> "কুয়াশাচ্ছন্ন"
            "rainy" -> "বৃষ্টি"
            "snow" -> "তুষারপাত"
            "showers" -> "হালকা বৃষ্টি"
            "thunderstorm" -> "বজ্রবৃষ্টি"
            "mild" -> "মনোরম"
            "offline" -> "অফলাইন"
            "no data" -> "তথ্য নেই"
            else -> cond
        }
    }

    override val defaultUserName = "বন্ধু"
    override val msgPersonalSavedLocal = "ব্যক্তিগত তথ্য ডিভাইসে সংরক্ষিত হয়েছে!"
    override val msgPersonalSyncedCloud = "ব্যক্তিগত তথ্য ক্লাউডে সিঙ্ক হয়েছে!"
    override val msgPersonalLocalCloudFail = "ডিভাইসে সংরক্ষিত; ক্লাউড সিঙ্ক ব্যর্থ হয়েছে।"
    override val msgAssistantSynced = "অ্যাসিস্ট্যান্ট সেটিংস আপডেট হয়েছে!"
    override val msgSettingsSyncFail = "সেটিংস সিঙ্ক করা যায়নি।"
    override val msgCompanionUpdated: (String) -> String = { level -> "কম্প্যানিয়ন মোড এখন: $level" }
    override val msgCustomSaved = "কাস্টম মোড সংরক্ষিত হয়েছে!"
    override val msgCustomSaveFail = "কাস্টম মোড সংরক্ষণ করা যায়নি।"
    override val msgPinEnabled = "পিন অ্যাপ লক চালু হয়েছে"
    override val msgPinDisabled = "অ্যাপ লক বন্ধ করা হয়েছে"
    override val msgFingerprintEnabled = "ফিঙ্গারপ্রিন্ট আনলক চালু হয়েছে"
    override val msgFingerprintDisabled = "ফিঙ্গারপ্রিন্ট আনলক বন্ধ করা হয়েছে"
    override val msgScreenShareNeedsAccess = "স্ক্রিন শেয়ারের জন্য Settings -> অনুমতি থেকে Accessibility service অন করুন।"
    override val msgSkillSaved = "স্কিল ক্লাউডে সংরক্ষিত হয়েছে!"
    override val msgSubAgentActive: (String) -> String = { title -> "সক্রিয় সাব-এজেন্ট: $title" }
    override val msgNoReposFound: (String) -> String = { user -> "$user-এর কোনো পাবলিক রিপো পাওয়া যায়নি।" }
    override val msgReposLoaded: (Int) -> String = { count -> "${count}টি GitHub রিপো লোড হয়েছে।" }
    override val msgBackupExported = "ব্যাকআপ সফলভাবে এক্সপোর্ট হয়েছে!"
    override val msgBackupRestored: (Int) -> String = { count -> "${count}টি আইটেম পুনরুদ্ধার হয়েছে!" }
    override val overlayOpen = "খুলুন"
    override val overlayEnd = "শেষ"
    override val liveCallNotifTitle: (String) -> String = { name -> "$name লাইভ কল চলছে" }
    override val liveCallNotifBody = "হ্যান্ডস-ফ্রি ভয়েস কল সক্রিয় আছে"
    override val todayLabel = "আজ"
    override val moodLabel = "মুড"
    override val freeVoiceReady = "ফ্রি মোড • সরাসরি লাইভ ভয়েস প্রস্তুত"
    override val imageAttachedAsk: (String) -> String = { name -> "ছবি যুক্ত হয়েছে — ${name}-কে জিজ্ঞাসা করতে পাঠান চাপুন" }
    override val searchSettingsPlaceholder = "সেটিংসে খুঁজুন..."
    override val setupPendingBadge = "বাকি আছে"
    override val onLabel = "চালু"
    override val offLabel = "বন্ধ"
    override val showKeyDesc = "Key দেখান"
    override val hideKeyDesc = "Key লুকান"
    override val settingsGroupProfile = "প্রোফাইল"
    override val settingsGroupAssistant = "অ্যাসিস্ট্যান্ট"
    override val settingsGroupTools = "এজেন্ট ও ফোন টুলস"
    override val settingsGroupPrivacy = "সিস্টেম ও গোপনীয়তা"
    override val settingsGroupAccount = "Google অ্যাকাউন্ট"
    override val settingsGroupLocalStorage = "স্টোরেজ মোড"
    override val settingsAccountActiveTitle = "Google ক্লাউড সিঙ্ক সক্রিয়"
    override val settingsAccountSyncedSub = "আপনার স্মৃতি, চ্যাট ও সেটিংস সুরক্ষিতভাবে সিঙ্ক আছে"
    override val settingsLocalActiveTitle = "অন-ডিভাইস মোড সক্রিয়"
    override val settingsLocalSub = "ডেটা ফোনে সংরক্ষিত • ব্যক্তিগত তথ্য থেকে Gemini Key দিতে পারেন"
    override val companionSubHeader: (String) -> String = { name -> "${name}-এর সাথে কতটা ঘনিষ্ঠভাবে কথা বলবেন — সব স্তর ফ্রি" }
    override val companionAllowedTitle = "প্রতিটি স্তরে কী অনুমতি রয়েছে"
    override val companionAllowedBody = "Friendly (কোনো রোমান্স নয়), Romantic (মিষ্টি ও প্রেমময়), Intense (১৮+ আবেগপূর্ণ — প্রাপ্তবয়স্কদের জন্য) ও Custom (সম্পূর্ণ নিজের মতো আচরণ)।"
    override val companionImmediateNote = "পরবর্তী কথাতেই এটি সরাসরি কার্যকর হবে। কণ্ঠ দিয়ে এটি বদলানো যায় না।"
    override val codingShowCode = "কোড দেখুন"
    override val assistantWorking: (String) -> String = { name -> "$name কাজ করছে..." }
    override val browserGoButton = "যান"
    override val askAssistantLabel: (String) -> String = { name -> "${name}-কে জিজ্ঞাসা করুন" }
    override val openGithubLabel = "GitHub খুলুন"
    override val shareLabel = "শেয়ার"
    override val phoneOpenAppsMusicTitle = "অ্যাপ ও মিউজিক খুলুন"
    override val phoneWakeUpDefaultLabel = "মায়া ওয়েক-আপ"
    override val unlockTitle: (String) -> String = { name -> "$name আনলক করুন" }
    override val useFingerprintSub = "আনলক করতে আপনার ফিঙ্গারপ্রিন্ট ব্যবহার করুন"
    override val usePinBtn = "পিন ব্যবহার করুন"
    override val liveCallMicRequiredMsg = "লাইভ কলের জন্য মাইক্রোফোন অনুমতি প্রয়োজন।"
    override val setupRequiredKeyMsg = "অনুগ্রহ করে প্রথমে আপনার Gemini API Key যোগ করুন।"

    override val voiceStudioTitle = "ভয়েস স্টুডিও"
    override val voiceStudioSubtitle = "ছেলে ও মেয়ের বাস্তবসম্মত কণ্ঠ, যৌথ সংলাপ এবং নিজস্ব ভয়েস ক্লোন — সম্পূর্ণ Gemini দিয়ে।"
    override val voiceStudioTabSingle = "একক কণ্ঠ"
    override val voiceStudioTabDialogue = "ছেলে + মেয়ে"
    override val voiceStudioTabClone = "ভয়েস ক্লোন"
    override val voiceStudioGenderAll = "সব কণ্ঠ"
    override val voiceStudioGenderGirl = "মেয়ের কণ্ঠ"
    override val voiceStudioGenderBoy = "ছেলের কণ্ঠ"
    override val voiceStudioMyVoicesHeader = "আমার ক্লোন ও কাস্টম কণ্ঠ"
    override val voiceStudioPrebuiltHeader = "বাস্তবসম্মত মানব কণ্ঠ"
    override val voiceStudioEmotionLabel = "কণ্ঠের ভাব ও ধরন"
    override val voiceStudioEmotionLabelFor: (VoiceEmotionPreset) -> String = { preset ->
        when (preset) {
            VoiceEmotionPreset.NATURAL -> "স্বাভাবিক"
            VoiceEmotionPreset.WARM_HAPPY -> "হাসিখুশি ও আন্তরিক"
            VoiceEmotionPreset.EMOTIONAL -> "আবেগপূর্ণ"
            VoiceEmotionPreset.STORYTELLER -> "গল্পকথক"
            VoiceEmotionPreset.DRAMATIC -> "নাটকীয়"
            VoiceEmotionPreset.WHISPER -> "নরম ও মৃদু"
        }
    }
    override val voiceStudioSingleTextLabel = "কী বলতে হবে লিখুন"
    override val voiceStudioSingleTextHint = "এখানে বাংলা, হিন্দি বা ইংরেজিতে যেকোনো লেখা দিন — মানুষ যেভাবে কথা বলে ঠিক তেমন বাস্তব কণ্ঠে অডিও তৈরি হবে।"
    override val voiceStudioBoyVoiceLabel = "ছেলের কণ্ঠ বেছে নিন"
    override val voiceStudioGirlVoiceLabel = "মেয়ের কণ্ঠ বেছে নিন"
    override val voiceStudioSpeakerBoy = "ছেলে"
    override val voiceStudioSpeakerGirl = "মেয়ে"
    override val voiceStudioDialogueHint = "প্রতিটি লাইনে ছেলে বা মেয়ে বেছে সংলাপ লিখুন — একবারেই দুইজনের কথোপকথনের সম্পূর্ণ অডিও তৈরি হবে।"
    override val voiceStudioAddBoyLine = "+ ছেলের লাইন"
    override val voiceStudioAddGirlLine = "+ মেয়ের লাইন"
    override val voiceStudioQuickScriptLabel = "পুরো স্ক্রিপ্ট পেস্ট করুন (ঐচ্ছিক)"
    override val voiceStudioQuickScriptHint = "উদাহরণ:\nছেলে: কেমন আছো আজ?\nমেয়ে: খুব ভালো আছি, তোমার কী খবর?"
    override val voiceStudioImportScriptBtn = "লাইনে সাজান"
    override val voiceStudioSwapSpeakersBtn = "বদলান"
    override val voiceStudioGenerateBtn = "ভয়েস তৈরি করুন"
    override val voiceStudioGenerating = "মানব কণ্ঠ তৈরি হচ্ছে..."
    override val voiceStudioReadyTitle = "তৈরি হওয়া ভয়েস প্রস্তুত"
    override val voiceStudioPlayBtn = "শুনুন"
    override val voiceStudioStopBtn = "থামান"
    override val voiceStudioDownloadBtn = "ডাউনলোড (WAV)"
    override val voiceStudioShareBtn = "শেয়ার"
    override val voiceStudioCloneTitle = "ভয়েস ক্লোন ও কাস্টম কণ্ঠ"
    override val voiceStudioCloneSub = "আলাদা কোনো ওয়েবসাইটের Key ছাড়াই সরাসরি Gemini দিয়ে নিজের কণ্ঠ ক্লোন বা নতুন কণ্ঠ ডিজাইন করুন।"
    override val voiceStudioCloneModeRecord = "কণ্ঠ রেকর্ড / আপলোড"
    override val voiceStudioCloneModePrompt = "লিখে কণ্ঠ তৈরি"
    override val voiceStudioVoiceNameLabel = "কণ্ঠের নাম"
    override val voiceStudioVoiceNameHint = "যেমন: আমার কণ্ঠ, আরিফ, রিয়া"
    override val voiceStudioClonePromptLabel = "কেমন কণ্ঠ চান লিখুন"
    override val voiceStudioClonePromptHint = "যেমন: ২৫ বছর বয়সী শান্ত ও মিষ্টি বাংলা কণ্ঠ, গল্প বলার মতো উষ্ণ ভঙ্গি"
    override val voiceStudioSampleStepTitle = "ধাপ ১: কণ্ঠের নমুনা (১০–২০ সেকেন্ড)"
    override val voiceStudioConsentStepTitle = "ধাপ ২: সম্মতি অডিও রেকর্ড"
    override val voiceStudioConsentReadAloud = "পরিষ্কারভাবে পড়ে রেকর্ড করুন: \"আমি আমার নিজের কণ্ঠ ক্লোন করার অনুমতি দিচ্ছি।\""
    override val voiceStudioRecordBtn = "রেকর্ড করুন"
    override val voiceStudioStopRecordBtn = "রেকর্ড থামান"
    override val voiceStudioRecordingSec: (Int) -> String = { sec -> "রেকর্ডিং চলছে... ${sec}সে." }
    override val voiceStudioUploadAudioBtn = "ফাইল আপলোড"
    override val voiceStudioSampleReady: (String) -> String = { label -> "যুক্ত হয়েছে: $label" }
    override val voiceStudioCreateCloneBtn = "ভয়েস ক্লোন তৈরি করুন"
    override val voiceStudioCreateDesignBtn = "কাস্টম কণ্ঠ তৈরি করুন"
    override val voiceStudioCreatingVoice = "Gemini-তে কণ্ঠ তৈরি হচ্ছে..."
    override val voiceStudioSavedVoicesEmpty = "এখনো কোনো ক্লোন বা কাস্টম কণ্ঠ তৈরি করা হয়নি।"
    override val voiceStudioDeleteVoiceDesc = "কণ্ঠ মুছুন"
    override val voiceStudioSavedToDownloads: (String) -> String = { path -> "সংরক্ষিত হয়েছে: $path" }
    override val voiceStudioVoiceCreatedMsg: (String) -> String = { name -> "\"$name\" কণ্ঠ সফলভাবে যোগ হয়েছে!" }
    override val voiceStudioMicPermRequired = "ভয়েস রেকর্ড করার জন্য মাইক্রোফোন অনুমতি প্রয়োজন।"
    override val voiceStudioEmptyTextErr = "অনুগ্রহ করে আগে কিছু লেখা দিন।"
    override val voiceStudioMissingCloneNameErr = "অনুগ্রহ করে কণ্ঠের একটি নাম দিন।"
    override val voiceStudioMissingSamplesErr = "ক্লোন করার জন্য নমুনা অডিও এবং সম্মতি অডিও দুটিই দিন।"
    override val voiceStudioMissingPromptErr = "কণ্ঠের ধরন সম্পর্কে সংক্ষিপ্ত বিবরণ লিখুন।"
    override val voiceStudioStyleLabel: (String) -> String = { voiceId ->
        when (voiceId.lowercase()) {
            "aoede" -> "উষ্ণ ও স্বাভাবিক"
            "leda" -> "তারুণ্যময় ও কোমল"
            "zephyr" -> "উজ্জ্বল ও স্পষ্ট"
            "kore" -> "দমদার ও আবেগপূর্ণ"
            "despina" -> "শান্ত ও স্নিগ্ধ"
            "sulafat" -> "আন্তরিক ও বন্ধুভাবাপন্ন"
            "autonoe" -> "সজীব ও প্রাণবন্ত"
            "charon" -> "গভীর ও স্পষ্ট"
            "puck" -> "প্রাণচঞ্চল ও হাসিখুশি"
            "fenrir" -> "দৃঢ় ও নাটকীয়"
            "orus" -> "গম্ভীর ও দৃঢ়"
            "gacrux" -> "পরিণত ও শান্ত"
            "vindemiatrix" -> "নরম গল্পকথক"
            else -> voiceId
        }
    }
    override val voiceStudioGenderBadge: (VoiceGenderTag) -> String = { gender ->
        if (gender == VoiceGenderTag.MALE) "ছেলে" else "মেয়ে"
    }
}
