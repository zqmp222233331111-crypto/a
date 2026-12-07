package com.example.ui.i18n

import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.SubAgentRole
import com.example.model.UserGender
import com.example.model.VoiceEmotionPreset
import com.example.model.VoiceEngineMode
import com.example.model.VoiceGenderTag

fun englishMayaStrings(): MayaStrings = EnglishMayaStrings

private object EnglishMayaStrings : MayaStrings {
    override val navHome = "Home"
    override val navScan = "Scan"
    override val navVoiceStudio = "Voice"
    override val navMemories = "Memories"
    override val navChat = "Chat"
    override val navVoiceSpeakWith: (String) -> String = { name -> "Speak with $name" }
    override val openMenuDesc = "Open menu"
    override val openSettingsDesc = "Open settings"
    override val openNotificationsDesc = "Notifications"
    override val openSetupDesc = "Set up Maya"
    override val backDesc = "Back"
    override val cancel = "Cancel"
    override val save = "Save"
    override val delete = "Delete"
    override val close = "Close"
    override val activeBadge = "Active"
    override val recommendedBadge = "Best"
    override val freeBadge = "Free"
    override val unlockedBadge = "Unlocked"

    override val authAppTitle = "Maya AI"
    override val authSubtitle = "বাংলা, हिन्दी & English — completely free and unlocked."
    override val authLanguageLabel = "Choose your app & voice language"
    override val authFeatureLiveVoiceTitle = "Live Voice Call (Gemini Live)"
    override val authFeatureLiveVoiceSub = "Tap the orb to talk hands-free, share your screen, and control apps."
    override val authFeaturePhoneTitle = "Full Phone Control & Accessibility"
    override val authFeaturePhoneSub = "Open any app, scroll, type, place calls, or send messages for you."
    override val authFeaturePersonalTitle = "Memories, Journal & Personas"
    override val authFeaturePersonalSub = "4 personas, custom companion modes, coding studio & cloud sync."
    override val authGoogleButton = "Continue with Google"
    override val authContinueNoSignIn = "Continue on-device without sign-in"
    override val authPrivacyFooter = "Passwords, OTPs, PINs, and card numbers are never stored."
    override val authSigningIn = "Signing in..."
    override val authGoogleError = "Could not complete Google Sign-In."
    override val authSignedInNoUid = "Signed in, but no user ID was returned."

    override val drawerHeaderTitle = "Maya AI Studio"
    override val drawerHeaderSub = "Smart Companion & Device Control"
    override val drawerSectionStudio = "Studio & Tools"
    override val drawerSectionAgent = "Agent & Automation"
    override val drawerSectionAutomation = "Automation & Rules"
    override val drawerSectionApp = "App & Info"
    override val drawerJournalTitle = "Journal & Mood"
    override val drawerCodingTitle = "Coding Studio"
    override val drawerGamesTitle = "Games & Riddles"
    override val drawerBrowserTitle = "Smart Browser"
    override val drawerRulesTitle = "My Rules"
    override val drawerQuickActionsTitle = "Quick Actions"
    override val drawerSkillsTitle = "Skills & Playbooks"
    override val drawerSubAgentsTitle = "AI Sub-Agents"
    override val drawerConnectorsTitle = "Connectors (GitHub / Telegram)"
    override val drawerAiEmailTitle = "AI Email Writer"
    override val drawerPhoneControlTitle = "Phone Control Hub"
    override val drawerNotificationsTitle = "Notifications"
    override val drawerSettingsTitle = "Settings"
    override val drawerAboutTitle = "About & Privacy"
    override val drawerSignOut = "Sign Out"
    override val studyPromptTemplate: (String) -> String = { topic -> "Explain this clearly step-by-step with practical examples and quick practice questions: $topic" }
    override val subAgentActivatedBanner: (String) -> String = { title -> "Sub-agent active: $title" }
    override val phoneActionOpenedWeather = "Weather refreshed."
    override val phoneActionOpenedSettings = "Opened settings."
    override val musicSearchError = "Could not open music app."

    override val morningGreeting: (String) -> String = { name -> "Good morning, $name" }
    override val afternoonGreeting: (String) -> String = { name -> "Good afternoon, $name" }
    override val eveningGreeting: (String) -> String = { name -> "Good evening, $name" }
    override val homeBannerReady = "Live Gemini AI active • Free & Unlimited."
    override val homeSetupPrompt: (String) -> String = { name -> "Set up $name (Free Gemini Key + Permissions)" }
    override val homeSetupButton = "Set up"
    override val liveConnecting = "Connecting live call..."
    override val liveSpeaking: (String) -> String = { name -> "$name is speaking..." }
    override val liveTapOrbHint = "Tap the orb to start a direct live call"
    override val liveMute = "Mute"
    override val liveUnmute = "Unmute"
    override val livePrivate = "Private"
    override val livePrivateOn = "Private ON"
    override val liveScreen = "Screen"
    override val liveScreenOn = "Screen ON"
    override val liveEnd = "End Call"
    override val liveListeningStatus = "Listening..."
    override val liveSpeakingStatus = "Speaking..."
    override val liveMicMutedStatus = "Mic muted"
    override val pillStudy = "Study"
    override val pillWeather = "Weather"
    override val pillSettings = "Settings"
    override val pillMusic = "Music"
    override val weatherCardTitle = "Weather"
    override val weatherTapRefresh = "Tap to refresh"
    override val journalCardTitle = "Journal"
    override val journalEntriesCount: (Int) -> String = { count -> "$count entries" }
    override val journalEmptyHint = "Write what is on your mind"
    override val activeRulesTitle = "Active Rules"
    override val rulesCount: (Int) -> String = { count -> "$count rules" }
    override val ruleSavedDefault = "Following saved preferences."
    override val memoriesSummaryTitle = "Memories & Privacy"
    override val memoriesSavedCount: (Int) -> String = { count -> "$count memories saved" }
    override val memoriesAutoActive = "Auto-memory active"
    override val quickAskPlaceholder = "Ask something quickly..."
    override val quickAskSendDesc = "Send quick question"
    override val quickStudyDialogTitle = "Quick Study"
    override val quickStudyTopicLabel = "Which topic would you like to learn?"
    override val quickStudyStart = "Start"
    override val quickCityDialogTitle = "Change Weather City"
    override val quickCityLabel = "Enter city name"
    override val quickCityUpdate = "Update"
    override val quickMusicDialogTitle = "Play Music"
    override val quickMusicSongLabel = "Song or artist name"
    override val quickMusicPlay = "Play"

    override val chatScreenTitle: (String) -> String = { name -> "Chat with $name" }
    override val chatStopDesc = "Stop speaking"
    override val chatClearButton = "Clear"
    override val chatTyping: (String) -> String = { name -> "$name is typing..." }
    override val chatPhotoAttached = "Photo attached"
    override val chatRemoveImageDesc = "Remove image"
    override val chatEmptyHint: (String) -> String = { name -> "Pick a prompt below or message $name anything." }
    override val chatInputPlaceholder: (String) -> String = { name -> "Message $name..." }
    override val chatAttachPhotoDesc = "Attach photo"
    override val chatSendDesc = "Send"
    override val chatReadAloud = "Listen"
    override val chatRestoredBadge = "Restored"
    override val chatStarter1: (String) -> String = { name -> "How are you feeling today, $name?" }
    override val chatStarter2: (String) -> String = { _ -> "Help me organize my day." }
    override val chatStarter3 = "Write a short heartfelt poem."
    override val chatStarter4: (String) -> String = { name -> "Teach me something fascinating, $name." }

    override val scanTitle = "Scan"
    override val scanHeaderTitle = "Vision Scan"
    override val scanHeaderSub = "Snap or pick any note, problem, code, or photo for clear explanation."
    override val scanPromptLabel = "Question about this image"
    override val scanPresetExplain = "Explain clearly"
    override val scanPresetSummarize = "Summarize key points"
    override val scanPresetSolve = "Solve step by step"
    override val scanCameraButton = "Camera"
    override val scanGalleryButton = "Gallery"
    override val scanResultHeader: (String) -> String = { name -> "${name}'s Analysis" }
    override val scanLoading: (String) -> String = { name -> "$name is analyzing..." }
    override val scanCamPermissionDenied = "Camera permission is required to capture photos."
    override val scanSelectedImageDesc = "Selected scan image"

    override val memoriesTitle = "Memories"
    override val aboutMeSection = "About Me"
    override val memoriesCountLabel: (Int) -> String = { count -> "$count saved" }
    override val noAboutMeHint = "No personal memories yet — tap '+' or keep Auto-memory enabled."
    override val pinMemoryDesc = "Pin memory"
    override val deleteMemoryDesc = "Delete memory"
    override val learnedTasksSection = "Learned Tasks"
    override val autoMemoryTitle = "Auto-memory"
    override val autoMemorySub = "Remember safe personal preferences from conversations"
    override val memoriesPrivacyRule = "Passwords, OTPs, PINs, and card numbers are never stored. Your memories stay securely synced."
    override val backupRestoreTitle = "Backup & Restore"
    override val backupExportButton = "Export JSON"
    override val backupImportButton = "Restore JSON"
    override val addMemoryFabDesc = "Add memory"
    override val addMemoryDialogTitle = "Add Memory"
    override val addMemoryCategoryLabel = "Category (e.g. Preference, Work, Family)"
    override val addMemoryContentLabel = "What should Maya remember?"
    override val runTaskDialogTitle: (String) -> String = { title -> "Run $title" }
    override val runTaskTopicLabel = "Enter topic or prompt"
    override val runTaskButton = "Run"

    override val settingsTitle = "Settings"
    override val settingsPersonalTitle = "Personal Info"
    override val settingsAssistantTitle = "Assistant & Language"
    override val settingsCompanionTitle = "Companion Mode"
    override val settingsSecretTitle = "Secret Settings & Backup"
    override val settingsPermissionsTitle = "Device Permissions"
    override val settingsVoiceSection = "Voice & Audio"
    override val settingsVoiceEngineTitle = "Voice Engine"
    override val settingsVoiceChoiceTitle = "Choose Voice"
    override val settingsVoicePreviewHint = "Explore 13 voices with audio preview"
    override val settingsMoreSection = "Preferences"
    override val settingsDarkThemeTitle = "Theme Mode"
    override val settingsThemeSystem = "System"
    override val settingsThemeDark = "Dark"
    override val settingsThemeLight = "Light"
    override val settingsSetupWizardTitle = "Maya Setup Wizard"
    override val settingsSetupWizardSub = "Gemini Key, permissions & accessibility setup"

    override val personalTitle = "Personal Info"
    override val personalNameLabel = "Your Name"
    override val personalGenderLabel = "Preferred Gender Grammar"
    override val personalPhoneLabel = "Phone Number"
    override val personalMusicAppLabel = "Preferred Music App"
    override val personalFavSongLabel = "Favorite Song"
    override val personalGeminiKeyLabel = "Gemini API Key (Optional)"
    override val personalSaveButton = "Save Personal Details"

    override val assistantSettingsTitle = "Assistant & Language"
    override val assistantNameLabel = "Assistant Name"
    override val assistantPersonaLabel = "Persona"
    override val assistantLanguageLabel = "App & Spoken Language"
    override val assistantAutoMemTitle = "Auto-memory"
    override val assistantAutoMemSub = "Safely learn preferences from conversations"
    override val assistantSaveButton = "Save Settings"

    override val voiceSettingsTitle = "Voice & Audio"
    override val voiceEngineHeading = "Voice Engine Mode"
    override val voiceChoiceHeading = "Gemini Voice Catalog"
    override val voicePreviewDesc = "Preview voice"

    override val companionSettingsTitle = "Companion Mode"
    override val companionAgeBadge = "18+ Safety"
    override val companionPrivacyLine = "Under-18 minor protection remains active across all companion modes."
    override val companionMinorRule = "If a minor context is detected, replies immediately lock to Friendly mode."
    override val companionCustomActiveTitle = "Active Custom Profile"
    override val companionCustomNameDisplay: (String) -> String = { n -> "Name: $n" }
    override val companionCustomRelDisplay: (String) -> String = { r -> "Relationship: $r" }
    override val companionCustomDescDisplay: (String) -> String = { d -> "Description: $d" }
    override val companionCustomEditButton = "Edit Custom Description"
    override val companionCustomNotSet = "Not set"
    override val companionCustomDialogTitle = "Custom Companion Setup"
    override val companionCustomNameLabel = "Your Name"
    override val companionCustomRelLabel = "Relationship with You"
    override val companionCustomRelPlaceholder = "e.g. Girlfriend, Wife, Mentor, Best Friend"
    override val companionCustomDescLabel = "Custom Behavior Description"
    override val companionCustomDescPlaceholder = "Describe exactly how she should talk, feel, and behave..."
    override val companionCustomSaveButton = "Save Custom Mode"
    override val ageConfirm1Title = "Age Confirmation (1/2)"
    override val ageConfirm1Body = "Intense (18+) mode unlocks passionate, mature emotional conversation. Confirm that you are 18 years or older."
    override val ageConfirm1Btn = "Yes, I am 18+"
    override val ageConfirm2Title = "Final Confirmation (2/2)"
    override val ageConfirm2Body = "This mode enables adult emotional intimacy within safety guidelines. Continue?"
    override val ageConfirm2Btn = "Enable"

    override val secretSettingsTitle = "Secret Settings"
    override val appLockPinTitle = "App Lock (PIN)"
    override val appLockPinSub = "Require a 4-digit PIN before opening the app"
    override val appLockPinLabel = "4-digit PIN"
    override val appLockPinError = "Please enter a 4-digit PIN."
    override val appLockUpdatePin = "Update PIN"
    override val appLockEnable = "Enable Lock"
    override val appLockTurnOff = "Turn Off"
    override val biometricTitle = "Fingerprint Unlock"
    override val biometricReadySub = "Unlock with fingerprint when PIN lock is active"
    override val biometricNotReadySub = "No biometric enrolled on this device"
    override val batterySaverTitle = "Battery saver"
    override val batterySaverSub = "Reduce orb animations and battery usage"
    override val backupDataTitle = "Data Backup & Restore"
    override val devicePermissionsTitle = "Device Permissions"
    override val permMicLabel = "Microphone (Voice Chat)"
    override val permCamLabel = "Camera (Scan)"
    override val permLocLabel = "Approximate Location (Weather)"
    override val grantPermissionsButton = "Grant Permissions"

    override val setupHeaderTitle: (String) -> String = { name -> "Set up $name" }
    override val setupStepOf: (Int, Int) -> String = { s, t -> "Step $s of $t" }
    override val setupStep1Title = "Enter your Gemini key"
    override val setupStep1Body: (String) -> String = { name -> "$name's voice and intelligence run on Google Gemini. Without a key she cannot hear you or reply. It's free and takes about a minute." }
    override val setupStep1Instructions: (String) -> List<String> = { name ->
        listOf(
            "Tap \"Get free key\" below to open Google AI Studio.",
            "Sign in with your Google account.",
            "Tap \"Create API key\", pick any project, and copy it.",
            "Come back to $name and tap \"Paste key\"."
        )
    }
    override val setupFreeKeyButton = "Get free key"
    override val setupBrowserError: (String) -> String = { url -> "Could not open browser. Visit $url manually." }
    override val setupKeyPlaceholder = "Paste your key here"
    override val setupPasteKeyButton = "Paste key"
    override val setupEmptyClipError = "Clipboard is empty — copy your key from Google AI Studio first."
    override val setupEmptyKeyError = "Enter your Gemini key or tap Paste key."
    override val setupInvalidKeyError = "API Key is not valid."
    override val setupKeyPrivacyNote: (String) -> String = { name -> "The key is free, stored encrypted on your device, and used only to power $name for you." }
    override val setupCheckingKey = "Verifying key..."
    override val setupSaveAndNext = "Save and continue"
    override val setupAlreadyAddedKey = "I already added a key"
    override val setupSkipForNow = "Skip for now"
    override val setupStep2Title: (String) -> String = { name -> "Let $name use your phone" }
    override val setupStep2Body = "One tap — only Microphone is required; the rest let her control apps, calls, and tools for you."
    override val setupPermMicTitle = "Microphone"
    override val setupPermMicDesc: (String) -> String = { name -> "So you can talk to $name. Required." }
    override val setupPermCamTitle = "Camera"
    override val setupPermCamDesc = "So she can capture photos or see what you show her."
    override val setupPermCallTitle = "Phone calls"
    override val setupPermCallDesc = "So she can place calls for you."
    override val setupPermContactsTitle = "Contacts"
    override val setupPermContactsDesc = "So just saying a name lets her find the number."
    override val setupPermSmsTitle = "SMS"
    override val setupPermSmsDesc = "So she can compose or send text messages."
    override val setupPermLocTitle = "Location"
    override val setupPermLocDesc = "For weather, directions, and local context."
    override val setupPermPhoneStateTitle = "Call handling"
    override val setupPermPhoneStateDesc = "So she can tell you who is calling and assist."
    override val setupPermNotifTitle = "Notifications"
    override val setupPermNotifDesc = "So live calls stay active in the background."
    override val setupAllowAllButton = "Allow all"
    override val setupNextButton = "Continue"
    override val setupMicReadyHint = "Microphone is ready — tap Continue."
    override val setupStep3Title: (String) -> String = { name -> "Extra powers for $name" }
    override val setupStep3Body: (String) -> String = { name -> "Turning each on lets $name read WhatsApp messages, see your screen, tap & scroll any app, and stay visible as a floating orb." }
    override val setupEnabledBadge = "Enabled"
    override val setupOpenSettingsButton = "Open Settings"
    override val setupAccTitle: (String) -> String = { name -> "Accessibility ($name can read & operate screen)" }
    override val setupAccDesc: (String) -> String = { name -> "Lets $name open apps, scroll, type, and tap controls on screen." }
    override val setupNotifReaderTitle = "Notification Reader (read incoming messages)"
    override val setupNotifReaderDesc: (String) -> String = { name -> "Lets $name read WhatsApp messages, missed calls, and alerts aloud." }
    override val setupOverlayTitle: (String) -> String = { name -> "Display over other apps (Floating $name icon)" }
    override val setupOverlayDesc: (String) -> String = { name -> "Shows a floating $name orb with quick screen share when you leave the app." }
    override val setupFinishButton: (String) -> String = { name -> "All set — Enter $name" }

    override val journalScreenTitle = "Journal & Mood"
    override val journalAddMoodButton = "Mood Note"
    override val journalEmptyTitle = "No journal entries yet"
    override val journalEmptySub = "Tap Mood Note above to write your first reflection."
    override val journalDialogTitle = "New Journal & Mood"
    override val journalTitleLabel = "Title"
    override val journalNoteLabel = "Write your thoughts"
    override val journalMoodLabel = "Pick mood"
    override val journalMoodSubLabel = "Short mood note"
    override val moodHappy = "Happy"
    override val moodRomantic = "Romantic"
    override val moodCalm = "Calm"
    override val moodLow = "Low"
    override val moodFocused = "Focused"
    override val codingTitle = "Coding Studio"
    override val codingPromptPlaceholder = "Describe the code, Kotlin screen, or HTML page to generate..."
    override val codingGenerateButton = "Generate Code"
    override val codingGenerating = "Generating code..."
    override val codingLivePreviewTitle = "Live HTML Preview"
    override val gamesTitle = "Games & Riddles"
    override val gamesHeaderSub = "Pick a game to play live with Maya."
    override val gameQuizTitle = "Trivia Quiz"
    override val gameQuizDesc = "Fast multi-round general knowledge challenge"
    override val gameWordTitle = "Word Chain"
    override val gameWordDesc = "Quick word association rounds"
    override val gameRiddleTitle = "Brain Riddles"
    override val gameRiddleDesc = "Clever lateral-thinking riddles"
    override val gameMemoryTitle = "Mystery Story"
    override val gameMemoryDesc = "Interactive detective clue story"
    override val gameYourMoveLabel = "Your answer or move"
    override val gameSendMoveButton = "Send Move"
    override val gameThinking = "Thinking of next round..."
    override val gameDefaultStartMove = "Let's start!"
    override val browserTitle = "Smart Browser"
    override val browserSearchLabel = "Search or enter URL"
    override val browserOpenButton = "Open"
    override val browserQuickLinksTitle = "Quick Links"
    override val rulesTitle = "My Rules"
    override val rulesBannerText = "All enabled rules below are injected into chat and live voice calls."
    override val rulesEmptyTitle = "No custom rules added yet"
    override val rulesAddDialogTitle = "Add Custom Rule"
    override val rulesTextLabel = "Rule (e.g. Keep answers short and practical)"
    override val quickActionsTitle = "Quick Actions"
    override val quickActionsSub = "One-tap utilities & system shortcuts"
    override val quickActionMusic = "Play Music"
    override val quickActionMaps = "Open Maps"
    override val quickActionPhone = "Phone Hub"
    override val quickActionMail = "AI Email"
    override val quickActionScan = "Vision Scan"
    override val quickActionCode = "Code Studio"
    override val skillsTitle = "Skills & Playbooks"
    override val skillsAddButton = "New Skill"
    override val skillsBuiltInHeader = "Built-in Playbooks"
    override val skillsMyCloudHeader = "My Cloud Skills"
    override val skillsEmptyHint = "No custom skills added yet."
    override val skillsRunButton = "Run"
    override val skillsDialogTitle = "New Cloud Skill"
    override val skillsNameLabel = "Skill Name"
    override val skillsCategoryLabel = "Category"
    override val skillsDescLabel = "Short Description"
    override val skillsPromptLabel = "AI Prompt Template"
    override val subAgentsTitle = "AI Sub-Agents"
    override val subAgentsSub: (String) -> String = { name -> "Select ${name}'s specialized active role" }
    override val connectorsTitle = "Connectors"
    override val connectorsGithubTitle = "GitHub Live Repositories"
    override val connectorsGithubSub = "Fetch live public repositories for any GitHub username"
    override val connectorsGithubUserLabel = "GitHub Username"
    override val connectorsGithubTokenLabel = "Personal Access Token (Optional)"
    override val connectorsGithubFetchBtn = "Fetch Repos"
    override val connectorsTelegramTitle = "Telegram Bot Connector"
    override val connectorsTelegramSub = "Send messages directly via Bot Token and Chat ID"
    override val connectorsBotTokenLabel = "Telegram Bot Token"
    override val connectorsChatIdLabel = "Chat ID"
    override val connectorsMessageLabel = "Message"
    override val connectorsSendBtn = "Send Message"
    override val aiEmailTitle = "AI Email Writer"
    override val aiEmailSub = "Describe your topic and Maya drafts a ready-to-send email"
    override val aiEmailToLabel = "Recipient Email (To)"
    override val aiEmailTopicLabel = "Subject Hint"
    override val aiEmailDetailsLabel = "Key Details"
    override val aiEmailDraftBtn = "Draft with AI"
    override val aiEmailOpenAppBtn = "Open in Email App"
    override val phoneControlTitle = "Phone Control Hub"
    override val phoneControlSub = "Control flashlight, alarms, timers, calls, SMS & settings"
    override val phoneFlashTitle = "Flashlight"
    override val phoneFlashOn = "Torch ON"
    override val phoneFlashOff = "Torch OFF"
    override val phoneAlarmTitle = "Alarm & Timer"
    override val phoneHourLabel = "Hour (24h)"
    override val phoneMinuteLabel = "Minute"
    override val phoneSetAlarmBtn = "Set Alarm"
    override val phoneSetTimerBtn = "60s Timer"
    override val phoneCallSmsTitle = "Call & SMS"
    override val phoneNumberLabel = "Contact Name or Number"
    override val phoneSmsTextLabel = "SMS Message"
    override val phoneCallBtn = "Call"
    override val phoneSmsBtn = "Send SMS"
    override val phonePanelsTitle = "System Settings Panels"
    override val notificationsTitle = "Notifications"
    override val notificationsMarkRead = "Mark all read"
    override val notificationsEmpty = "No notifications right now."
    override val aboutPrivacyTitle = "About & Privacy"
    override val aboutAppSubtitle = "Your personal, expressive AI companion"
    override val aboutModeNotice = "Live Gemini AI active • Free & Unlimited."
    override val aboutSecurityTitle = "Security & Privacy"
    override val aboutSecurityBody = "Passwords, OTPs, PINs, and bank card numbers are never stored. Your memories and chats remain securely synced to your account."
    override val aboutCompanionPolicyTitle = "Companion Mode Policy"
    override val aboutCompanionPolicyBody = "Strict under-18 minor protection is always enforced across every companion level."
    override val aboutFreeNotice = "Completely free with all features unlocked."
    override val pinLockTitle = "Maya Locked"
    override val pinLockSubtitle = "Enter your 4-digit PIN to unlock"
    override val pinLockEnterLabel = "Enter 4-digit PIN"
    override val pinLockUnlockBtn = "Unlock"
    override val pinLockFingerprintBtn = "Unlock with Fingerprint"
    override val pinLockWrongPin = "Incorrect PIN. Please try again."

    override val personaSubtitle: (AssistantPersona) -> String = { persona ->
        when (persona) {
            AssistantPersona.MAYA -> "Warm, caring & expressive companion"
            AssistantPersona.FRIDAY -> "Sharp, structured & productivity-first"
            AssistantPersona.VENOM -> "Bold, witty, unfiltered & dramatic"
            AssistantPersona.JARVIS -> "Polite, analytical & technical strategist"
        }
    }
    override val companionTitle: (CompanionLevel) -> String = { level ->
        when (level) {
            CompanionLevel.FRIENDLY -> "Friendly"
            CompanionLevel.ROMANTIC -> "Romantic"
            CompanionLevel.INTENSE_18_PLUS -> "Intense (18+)"
            CompanionLevel.CUSTOM -> "Custom"
        }
    }
    override val companionSummary: (CompanionLevel) -> String = { level ->
        when (level) {
            CompanionLevel.FRIENDLY -> "Close, caring friend. No romance — direct, honest, judgment-free answers."
            CompanionLevel.ROMANTIC -> "Affectionate partner with playful flirting, cute teasing, and warmth."
            CompanionLevel.INTENSE_18_PLUS -> "Deep intimacy and emotional heat. Requires 18+ age verification."
            CompanionLevel.CUSTOM -> "Define your own name, relationship, and custom behavior description."
        }
    }
    override val voiceEngineLabel: (VoiceEngineMode) -> String = { mode ->
        when (mode) {
            VoiceEngineMode.NORMAL -> "Normal Mode"
            VoiceEngineMode.AGENTIC -> "Advanced Agentic"
        }
    }
    override val voiceEngineDesc: (VoiceEngineMode) -> String = { mode ->
        when (mode) {
            VoiceEngineMode.NORMAL -> "Fast, natural conversational replies"
            VoiceEngineMode.AGENTIC -> "Multi-step reasoning, coding, tools & phone control"
        }
    }
    override val genderLabel: (UserGender) -> String = { g -> if (g == UserGender.LADKA) "Male" else "Female" }
    override val subAgentTitle: (SubAgentRole) -> String = { role ->
        when (role) {
            SubAgentRole.GENERAL -> "Maya Core Agent"
            SubAgentRole.CODING_ARCHITECT -> "Coding & App Architect"
            SubAgentRole.STUDY_RESEARCH -> "Research & Study Tutor"
            SubAgentRole.CREATIVE_STUDIO -> "Creative & Poetry Director"
            SubAgentRole.PHONE_COMMANDER -> "Phone & Automation Agent"
        }
    }
    override val subAgentSubtitle: (SubAgentRole) -> String = { role ->
        when (role) {
            SubAgentRole.GENERAL -> "All-in-one companion, daily help, voice & phone control"
            SubAgentRole.CODING_ARCHITECT -> "Full-stack code, Android Kotlin, debugging & HTML/JS"
            SubAgentRole.STUDY_RESEARCH -> "Deep topic breakdowns, quizzes, exam prep & notes"
            SubAgentRole.CREATIVE_STUDIO -> "Storytelling, poetry, scripts & creative prompts"
            SubAgentRole.PHONE_COMMANDER -> "Fast action planner for calls, alarms, emails & apps"
        }
    }
    override val voiceStyleLabel: (String) -> String = { id ->
        when (id.lowercase()) {
            "aoede" -> "Light & airy"
            "kore" -> "Bold & deep"
            "leda" -> "Youthful"
            "zephyr" -> "Bright"
            "laomedeia" -> "Lively"
            "despina" -> "Soft"
            "erinome" -> "Clear"
            "callirrhoe" -> "Carefree"
            "autonoe" -> "Vibrant"
            "gacrux" -> "Mature"
            "pulcherrima" -> "Candid"
            "sulafat" -> "Warm"
            "vindemiatrix" -> "Gentle"
            else -> id
        }
    }
    override val weatherConditionLabel: (String) -> String = { cond -> cond }

    override val defaultUserName = "Friend"
    override val msgPersonalSavedLocal = "Personal details saved on device!"
    override val msgPersonalSyncedCloud = "Personal details synced to cloud!"
    override val msgPersonalLocalCloudFail = "Saved locally; cloud sync failed."
    override val msgAssistantSynced = "Assistant settings synced!"
    override val msgSettingsSyncFail = "Failed to sync settings."
    override val msgCompanionUpdated: (String) -> String = { level -> "Companion mode set to $level" }
    override val msgCustomSaved = "Custom Mode saved!"
    override val msgCustomSaveFail = "Failed to save Custom Mode."
    override val msgPinEnabled = "PIN App Lock enabled"
    override val msgPinDisabled = "App Lock disabled"
    override val msgFingerprintEnabled = "Fingerprint unlock enabled"
    override val msgFingerprintDisabled = "Fingerprint unlock disabled"
    override val msgScreenShareNeedsAccess = "Enable Accessibility service in Settings -> Permissions for Screen Share."
    override val msgSkillSaved = "Skill saved to cloud!"
    override val msgSubAgentActive: (String) -> String = { title -> "Sub-agent active: $title" }
    override val msgNoReposFound: (String) -> String = { user -> "No public repos found for $user." }
    override val msgReposLoaded: (Int) -> String = { count -> "Loaded $count GitHub repositories." }
    override val msgBackupExported = "Backup exported successfully!"
    override val msgBackupRestored: (Int) -> String = { count -> "Restored $count items to your account!" }
    override val overlayOpen = "Open"
    override val overlayEnd = "End"
    override val liveCallNotifTitle: (String) -> String = { name -> "$name Live Call Active" }
    override val liveCallNotifBody = "Hands-free voice conversation is active"
    override val todayLabel = "Today"
    override val moodLabel = "Mood"
    override val freeVoiceReady = "Free mode • Direct Live Voice Ready"
    override val imageAttachedAsk: (String) -> String = { name -> "Image attached — tap Send to ask $name" }
    override val searchSettingsPlaceholder = "Search settings..."
    override val setupPendingBadge = "Pending"
    override val onLabel = "On"
    override val offLabel = "Off"
    override val showKeyDesc = "Show key"
    override val hideKeyDesc = "Hide key"
    override val settingsGroupProfile = "Profile"
    override val settingsGroupAssistant = "Assistant"
    override val settingsGroupTools = "Agent Tools & Controls"
    override val settingsGroupPrivacy = "System & Privacy"
    override val settingsGroupAccount = "Google Account"
    override val settingsGroupLocalStorage = "Storage Mode"
    override val settingsAccountActiveTitle = "Google Cloud Sync Active"
    override val settingsAccountSyncedSub = "Memories, chats, and settings are securely synced"
    override val settingsLocalActiveTitle = "On-Device Mode Active"
    override val settingsLocalSub = "Data is saved on device • Add Gemini Key in Personal settings"
    override val companionSubHeader: (String) -> String = { name -> "Choose how close $name is — all levels are free" }
    override val companionAllowedTitle = "What is allowed at each level"
    override val companionAllowedBody = "Friendly (non-romantic), Romantic (affectionate & playful), Intense (18+ passionate — adults only), and Custom (fully user-defined behavior)."
    override val companionImmediateNote = "Applies immediately in your next conversation. Cannot be changed by voice."
    override val codingShowCode = "Show Code"
    override val assistantWorking: (String) -> String = { name -> "$name is working..." }
    override val browserGoButton = "Go"
    override val askAssistantLabel: (String) -> String = { name -> "Ask $name" }
    override val openGithubLabel = "Open GitHub"
    override val shareLabel = "Share"
    override val phoneOpenAppsMusicTitle = "Open Apps & Music"
    override val phoneWakeUpDefaultLabel = "Maya Wake Up"
    override val unlockTitle: (String) -> String = { name -> "Unlock $name" }
    override val useFingerprintSub = "Use your fingerprint to unlock"
    override val usePinBtn = "Use PIN"
    override val liveCallMicRequiredMsg = "Microphone permission is required for Live Call."
    override val setupRequiredKeyMsg = "Please add your Gemini API Key first."

    override val voiceStudioTitle = "Voice Studio"
    override val voiceStudioSubtitle = "Lifelike male & female human voices, dual-speaker dialogues, and voice cloning powered by Gemini."
    override val voiceStudioTabSingle = "Single Voice"
    override val voiceStudioTabDialogue = "Boy + Girl"
    override val voiceStudioTabClone = "Voice Clone"
    override val voiceStudioGenderAll = "All"
    override val voiceStudioGenderGirl = "Girl"
    override val voiceStudioGenderBoy = "Boy"
    override val voiceStudioMyVoicesHeader = "My Cloned & Custom Voices"
    override val voiceStudioPrebuiltHeader = "Human-Like Voices"
    override val voiceStudioEmotionLabel = "Tone & Emotion"
    override val voiceStudioEmotionLabelFor: (VoiceEmotionPreset) -> String = { preset ->
        when (preset) {
            VoiceEmotionPreset.NATURAL -> "Natural"
            VoiceEmotionPreset.WARM_HAPPY -> "Warm & Happy"
            VoiceEmotionPreset.EMOTIONAL -> "Emotional"
            VoiceEmotionPreset.STORYTELLER -> "Storyteller"
            VoiceEmotionPreset.DRAMATIC -> "Dramatic"
            VoiceEmotionPreset.WHISPER -> "Soft Whisper"
        }
    }
    override val voiceStudioSingleTextLabel = "Script to speak"
    override val voiceStudioSingleTextHint = "Write anything in Bengali, Hindi, or English — generated in natural human speech."
    override val voiceStudioBoyVoiceLabel = "Select Boy voice"
    override val voiceStudioGirlVoiceLabel = "Select Girl voice"
    override val voiceStudioSpeakerBoy = "Boy"
    override val voiceStudioSpeakerGirl = "Girl"
    override val voiceStudioDialogueHint = "Build a Boy + Girl conversation turn by turn and generate one seamless audio track."
    override val voiceStudioAddBoyLine = "+ Boy line"
    override val voiceStudioAddGirlLine = "+ Girl line"
    override val voiceStudioQuickScriptLabel = "Paste full script (optional)"
    override val voiceStudioQuickScriptHint = "Example:\nBoy: Hey, how was your day?\nGirl: It was great! How about you?"
    override val voiceStudioImportScriptBtn = "Parse Lines"
    override val voiceStudioSwapSpeakersBtn = "Swap"
    override val voiceStudioGenerateBtn = "Generate Voice"
    override val voiceStudioGenerating = "Synthesizing human voice..."
    override val voiceStudioReadyTitle = "Generated Voice Ready"
    override val voiceStudioPlayBtn = "Play"
    override val voiceStudioStopBtn = "Stop"
    override val voiceStudioDownloadBtn = "Download WAV"
    override val voiceStudioShareBtn = "Share"
    override val voiceStudioCloneTitle = "Voice Clone & Design"
    override val voiceStudioCloneSub = "Clone your own voice or design a new human voice directly with Gemini — no extra API keys."
    override val voiceStudioCloneModeRecord = "Record / Upload Sample"
    override val voiceStudioCloneModePrompt = "Prompt Voice Design"
    override val voiceStudioVoiceNameLabel = "Voice name"
    override val voiceStudioVoiceNameHint = "e.g. My Voice, Aarav, Priya"
    override val voiceStudioClonePromptLabel = "Describe desired voice"
    override val voiceStudioClonePromptHint = "e.g. A warm, natural 25-year-old voice with gentle conversational pacing"
    override val voiceStudioSampleStepTitle = "Step 1: Voice Sample (10–20s)"
    override val voiceStudioConsentStepTitle = "Step 2: Consent Recording"
    override val voiceStudioConsentReadAloud = "Record clearly saying: \"I give consent to clone my voice.\""
    override val voiceStudioRecordBtn = "Record"
    override val voiceStudioStopRecordBtn = "Stop Rec"
    override val voiceStudioRecordingSec: (Int) -> String = { sec -> "Recording... ${sec}s" }
    override val voiceStudioUploadAudioBtn = "Upload Audio"
    override val voiceStudioSampleReady: (String) -> String = { label -> "Ready: $label" }
    override val voiceStudioCreateCloneBtn = "Create Cloned Voice"
    override val voiceStudioCreateDesignBtn = "Create Custom Voice"
    override val voiceStudioCreatingVoice = "Creating voice in Gemini..."
    override val voiceStudioSavedVoicesEmpty = "No cloned or custom voices saved yet."
    override val voiceStudioDeleteVoiceDesc = "Delete voice"
    override val voiceStudioSavedToDownloads: (String) -> String = { path -> "Saved to: $path" }
    override val voiceStudioVoiceCreatedMsg: (String) -> String = { name -> "Voice \"$name\" created!" }
    override val voiceStudioMicPermRequired = "Microphone permission is required to record voice samples."
    override val voiceStudioEmptyTextErr = "Please enter some text first."
    override val voiceStudioMissingCloneNameErr = "Please enter a voice name."
    override val voiceStudioMissingSamplesErr = "Please record or upload both a voice sample and consent recording."
    override val voiceStudioMissingPromptErr = "Please describe the voice style you want to create."
    override val voiceStudioStyleLabel: (String) -> String = { voiceId ->
        when (voiceId.lowercase()) {
            "aoede" -> "Warm & natural"
            "leda" -> "Youthful & soft"
            "zephyr" -> "Bright & clear"
            "kore" -> "Firm & expressive"
            "despina" -> "Gentle & calm"
            "sulafat" -> "Friendly & warm"
            "autonoe" -> "Vibrant & lively"
            "charon" -> "Deep & clear"
            "puck" -> "Upbeat & friendly"
            "fenrir" -> "Bold & dramatic"
            "orus" -> "Firm & grounded"
            "gacrux" -> "Mature & calm"
            "vindemiatrix" -> "Gentle narrator"
            else -> voiceId
        }
    }
    override val voiceStudioGenderBadge: (VoiceGenderTag) -> String = { gender ->
        if (gender == VoiceGenderTag.MALE) "Boy" else "Girl"
    }
}
