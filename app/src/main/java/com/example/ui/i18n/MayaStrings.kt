package com.example.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.model.AppLanguage
import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.SubAgentRole
import com.example.model.UserGender
import com.example.model.VoiceEmotionPreset
import com.example.model.VoiceEngineMode
import com.example.model.VoiceGenderTag

interface MayaStrings {
    // Common & Navigation
    val navHome: String
    val navScan: String
    val navVoiceStudio: String
    val navMemories: String
    val navChat: String
    val navVoiceSpeakWith: (String) -> String
    val openMenuDesc: String
    val openSettingsDesc: String
    val openNotificationsDesc: String
    val openSetupDesc: String
    val backDesc: String
    val cancel: String
    val save: String
    val delete: String
    val close: String
    val activeBadge: String
    val recommendedBadge: String
    val freeBadge: String
    val unlockedBadge: String

    // Auth / Welcome Screen
    val authAppTitle: String
    val authSubtitle: String
    val authLanguageLabel: String
    val authFeatureLiveVoiceTitle: String
    val authFeatureLiveVoiceSub: String
    val authFeaturePhoneTitle: String
    val authFeaturePhoneSub: String
    val authFeaturePersonalTitle: String
    val authFeaturePersonalSub: String
    val authGoogleButton: String
    val authContinueNoSignIn: String
    val authPrivacyFooter: String
    val authSigningIn: String
    val authGoogleError: String
    val authSignedInNoUid: String

    // Drawer & App shell
    val drawerHeaderTitle: String
    val drawerHeaderSub: String
    val drawerSectionStudio: String
    val drawerSectionAgent: String
    val drawerSectionAutomation: String
    val drawerSectionApp: String
    val drawerJournalTitle: String
    val drawerCodingTitle: String
    val drawerGamesTitle: String
    val drawerBrowserTitle: String
    val drawerRulesTitle: String
    val drawerQuickActionsTitle: String
    val drawerSkillsTitle: String
    val drawerSubAgentsTitle: String
    val drawerConnectorsTitle: String
    val drawerAiEmailTitle: String
    val drawerPhoneControlTitle: String
    val drawerNotificationsTitle: String
    val drawerSettingsTitle: String
    val drawerAboutTitle: String
    val drawerSignOut: String
    val studyPromptTemplate: (String) -> String
    val subAgentActivatedBanner: (String) -> String
    val phoneActionOpenedWeather: String
    val phoneActionOpenedSettings: String
    val musicSearchError: String

    // Home Screen
    val morningGreeting: (String) -> String
    val afternoonGreeting: (String) -> String
    val eveningGreeting: (String) -> String
    val homeBannerReady: String
    val homeSetupPrompt: (String) -> String
    val homeSetupButton: String
    val liveConnecting: String
    val liveSpeaking: (String) -> String
    val liveTapOrbHint: String
    val liveMute: String
    val liveUnmute: String
    val livePrivate: String
    val livePrivateOn: String
    val liveScreen: String
    val liveScreenOn: String
    val liveEnd: String
    val liveListeningStatus: String
    val liveSpeakingStatus: String
    val liveMicMutedStatus: String
    val pillStudy: String
    val pillWeather: String
    val pillSettings: String
    val pillMusic: String
    val weatherCardTitle: String
    val weatherTapRefresh: String
    val journalCardTitle: String
    val journalEntriesCount: (Int) -> String
    val journalEmptyHint: String
    val activeRulesTitle: String
    val rulesCount: (Int) -> String
    val ruleSavedDefault: String
    val memoriesSummaryTitle: String
    val memoriesSavedCount: (Int) -> String
    val memoriesAutoActive: String
    val quickAskPlaceholder: String
    val quickAskSendDesc: String
    val quickStudyDialogTitle: String
    val quickStudyTopicLabel: String
    val quickStudyStart: String
    val quickCityDialogTitle: String
    val quickCityLabel: String
    val quickCityUpdate: String
    val quickMusicDialogTitle: String
    val quickMusicSongLabel: String
    val quickMusicPlay: String

    // Chat Screen
    val chatScreenTitle: (String) -> String
    val chatStopDesc: String
    val chatClearButton: String
    val chatTyping: (String) -> String
    val chatPhotoAttached: String
    val chatRemoveImageDesc: String
    val chatEmptyHint: (String) -> String
    val chatInputPlaceholder: (String) -> String
    val chatAttachPhotoDesc: String
    val chatSendDesc: String
    val chatReadAloud: String
    val chatRestoredBadge: String
    val chatStarter1: (String) -> String
    val chatStarter2: (String) -> String
    val chatStarter3: String
    val chatStarter4: (String) -> String

    // Scan Screen
    val scanTitle: String
    val scanHeaderTitle: String
    val scanHeaderSub: String
    val scanPromptLabel: String
    val scanPresetExplain: String
    val scanPresetSummarize: String
    val scanPresetSolve: String
    val scanCameraButton: String
    val scanGalleryButton: String
    val scanResultHeader: (String) -> String
    val scanLoading: (String) -> String
    val scanCamPermissionDenied: String
    val scanSelectedImageDesc: String

    // Memories / Yaadein Screen
    val memoriesTitle: String
    val aboutMeSection: String
    val memoriesCountLabel: (Int) -> String
    val noAboutMeHint: String
    val pinMemoryDesc: String
    val deleteMemoryDesc: String
    val learnedTasksSection: String
    val autoMemoryTitle: String
    val autoMemorySub: String
    val memoriesPrivacyRule: String
    val backupRestoreTitle: String
    val backupExportButton: String
    val backupImportButton: String
    val addMemoryFabDesc: String
    val addMemoryDialogTitle: String
    val addMemoryCategoryLabel: String
    val addMemoryContentLabel: String
    val runTaskDialogTitle: (String) -> String
    val runTaskTopicLabel: String
    val runTaskButton: String

    // Settings Hub & Sub-screens
    val settingsTitle: String
    val settingsPersonalTitle: String
    val settingsAssistantTitle: String
    val settingsCompanionTitle: String
    val settingsSecretTitle: String
    val settingsPermissionsTitle: String
    val settingsVoiceSection: String
    val settingsVoiceEngineTitle: String
    val settingsVoiceChoiceTitle: String
    val settingsVoicePreviewHint: String
    val settingsMoreSection: String
    val settingsDarkThemeTitle: String
    val settingsThemeSystem: String
    val settingsThemeDark: String
    val settingsThemeLight: String
    val settingsSetupWizardTitle: String
    val settingsSetupWizardSub: String

    // Personal Settings
    val personalTitle: String
    val personalNameLabel: String
    val personalGenderLabel: String
    val personalPhoneLabel: String
    val personalMusicAppLabel: String
    val personalFavSongLabel: String
    val personalGeminiKeyLabel: String
    val personalSaveButton: String

    // Assistant Settings
    val assistantSettingsTitle: String
    val assistantNameLabel: String
    val assistantPersonaLabel: String
    val assistantLanguageLabel: String
    val assistantAutoMemTitle: String
    val assistantAutoMemSub: String
    val assistantSaveButton: String

    // Voice Settings
    val voiceSettingsTitle: String
    val voiceEngineHeading: String
    val voiceChoiceHeading: String
    val voicePreviewDesc: String

    // Companion Settings
    val companionSettingsTitle: String
    val companionAgeBadge: String
    val companionPrivacyLine: String
    val companionMinorRule: String
    val companionCustomActiveTitle: String
    val companionCustomNameDisplay: (String) -> String
    val companionCustomRelDisplay: (String) -> String
    val companionCustomDescDisplay: (String) -> String
    val companionCustomEditButton: String
    val companionCustomNotSet: String
    val companionCustomDialogTitle: String
    val companionCustomNameLabel: String
    val companionCustomRelLabel: String
    val companionCustomRelPlaceholder: String
    val companionCustomDescLabel: String
    val companionCustomDescPlaceholder: String
    val companionCustomSaveButton: String
    val ageConfirm1Title: String
    val ageConfirm1Body: String
    val ageConfirm1Btn: String
    val ageConfirm2Title: String
    val ageConfirm2Body: String
    val ageConfirm2Btn: String

    // Secret Settings & Permissions
    val secretSettingsTitle: String
    val appLockPinTitle: String
    val appLockPinSub: String
    val appLockPinLabel: String
    val appLockPinError: String
    val appLockUpdatePin: String
    val appLockEnable: String
    val appLockTurnOff: String
    val biometricTitle: String
    val biometricReadySub: String
    val biometricNotReadySub: String
    val batterySaverTitle: String
    val batterySaverSub: String
    val backupDataTitle: String
    val devicePermissionsTitle: String
    val permMicLabel: String
    val permCamLabel: String
    val permLocLabel: String
    val grantPermissionsButton: String

    // Setup Flow (Steps 1-3)
    val setupHeaderTitle: (String) -> String
    val setupStepOf: (Int, Int) -> String
    val setupStep1Title: String
    val setupStep1Body: (String) -> String
    val setupStep1Instructions: (String) -> List<String>
    val setupFreeKeyButton: String
    val setupBrowserError: (String) -> String
    val setupKeyPlaceholder: String
    val setupPasteKeyButton: String
    val setupEmptyClipError: String
    val setupEmptyKeyError: String
    val setupInvalidKeyError: String
    val setupKeyPrivacyNote: (String) -> String
    val setupCheckingKey: String
    val setupSaveAndNext: String
    val setupAlreadyAddedKey: String
    val setupSkipForNow: String
    val setupStep2Title: (String) -> String
    val setupStep2Body: String
    val setupPermMicTitle: String
    val setupPermMicDesc: (String) -> String
    val setupPermCamTitle: String
    val setupPermCamDesc: String
    val setupPermCallTitle: String
    val setupPermCallDesc: String
    val setupPermContactsTitle: String
    val setupPermContactsDesc: String
    val setupPermSmsTitle: String
    val setupPermSmsDesc: String
    val setupPermLocTitle: String
    val setupPermLocDesc: String
    val setupPermPhoneStateTitle: String
    val setupPermPhoneStateDesc: String
    val setupPermNotifTitle: String
    val setupPermNotifDesc: String
    val setupAllowAllButton: String
    val setupNextButton: String
    val setupMicReadyHint: String
    val setupStep3Title: (String) -> String
    val setupStep3Body: (String) -> String
    val setupEnabledBadge: String
    val setupOpenSettingsButton: String
    val setupAccTitle: (String) -> String
    val setupAccDesc: (String) -> String
    val setupNotifReaderTitle: String
    val setupNotifReaderDesc: (String) -> String
    val setupOverlayTitle: (String) -> String
    val setupOverlayDesc: (String) -> String
    val setupFinishButton: (String) -> String

    // Tools & Info Screens
    val journalScreenTitle: String
    val journalAddMoodButton: String
    val journalEmptyTitle: String
    val journalEmptySub: String
    val journalDialogTitle: String
    val journalTitleLabel: String
    val journalNoteLabel: String
    val journalMoodLabel: String
    val journalMoodSubLabel: String
    val moodHappy: String
    val moodRomantic: String
    val moodCalm: String
    val moodLow: String
    val moodFocused: String
    val codingTitle: String
    val codingPromptPlaceholder: String
    val codingGenerateButton: String
    val codingGenerating: String
    val codingLivePreviewTitle: String
    val gamesTitle: String
    val gamesHeaderSub: String
    val gameQuizTitle: String
    val gameQuizDesc: String
    val gameWordTitle: String
    val gameWordDesc: String
    val gameRiddleTitle: String
    val gameRiddleDesc: String
    val gameMemoryTitle: String
    val gameMemoryDesc: String
    val gameYourMoveLabel: String
    val gameSendMoveButton: String
    val gameThinking: String
    val gameDefaultStartMove: String
    val browserTitle: String
    val browserSearchLabel: String
    val browserOpenButton: String
    val browserQuickLinksTitle: String
    val rulesTitle: String
    val rulesBannerText: String
    val rulesEmptyTitle: String
    val rulesAddDialogTitle: String
    val rulesTextLabel: String
    val quickActionsTitle: String
    val quickActionsSub: String
    val quickActionMusic: String
    val quickActionMaps: String
    val quickActionPhone: String
    val quickActionMail: String
    val quickActionScan: String
    val quickActionCode: String
    val skillsTitle: String
    val skillsAddButton: String
    val skillsBuiltInHeader: String
    val skillsMyCloudHeader: String
    val skillsEmptyHint: String
    val skillsRunButton: String
    val skillsDialogTitle: String
    val skillsNameLabel: String
    val skillsCategoryLabel: String
    val skillsDescLabel: String
    val skillsPromptLabel: String
    val subAgentsTitle: String
    val subAgentsSub: (String) -> String
    val connectorsTitle: String
    val connectorsGithubTitle: String
    val connectorsGithubSub: String
    val connectorsGithubUserLabel: String
    val connectorsGithubTokenLabel: String
    val connectorsGithubFetchBtn: String
    val connectorsTelegramTitle: String
    val connectorsTelegramSub: String
    val connectorsBotTokenLabel: String
    val connectorsChatIdLabel: String
    val connectorsMessageLabel: String
    val connectorsSendBtn: String
    val aiEmailTitle: String
    val aiEmailSub: String
    val aiEmailToLabel: String
    val aiEmailTopicLabel: String
    val aiEmailDetailsLabel: String
    val aiEmailDraftBtn: String
    val aiEmailOpenAppBtn: String
    val phoneControlTitle: String
    val phoneControlSub: String
    val phoneFlashTitle: String
    val phoneFlashOn: String
    val phoneFlashOff: String
    val phoneAlarmTitle: String
    val phoneHourLabel: String
    val phoneMinuteLabel: String
    val phoneSetAlarmBtn: String
    val phoneSetTimerBtn: String
    val phoneCallSmsTitle: String
    val phoneNumberLabel: String
    val phoneSmsTextLabel: String
    val phoneCallBtn: String
    val phoneSmsBtn: String
    val phonePanelsTitle: String
    val notificationsTitle: String
    val notificationsMarkRead: String
    val notificationsEmpty: String
    val aboutPrivacyTitle: String
    val aboutAppSubtitle: String
    val aboutModeNotice: String
    val aboutSecurityTitle: String
    val aboutSecurityBody: String
    val aboutCompanionPolicyTitle: String
    val aboutCompanionPolicyBody: String
    val aboutFreeNotice: String
    val pinLockTitle: String
    val pinLockSubtitle: String
    val pinLockEnterLabel: String
    val pinLockUnlockBtn: String
    val pinLockFingerprintBtn: String
    val pinLockWrongPin: String

    // Model display helpers
    val personaSubtitle: (AssistantPersona) -> String
    val companionTitle: (CompanionLevel) -> String
    val companionSummary: (CompanionLevel) -> String
    val voiceEngineLabel: (VoiceEngineMode) -> String
    val voiceEngineDesc: (VoiceEngineMode) -> String
    val genderLabel: (UserGender) -> String
    val subAgentTitle: (SubAgentRole) -> String
    val subAgentSubtitle: (SubAgentRole) -> String
    val voiceStyleLabel: (String) -> String
    val weatherConditionLabel: (String) -> String

    // ViewModel & Overlay status texts
    val defaultUserName: String
    val msgPersonalSavedLocal: String
    val msgPersonalSyncedCloud: String
    val msgPersonalLocalCloudFail: String
    val msgAssistantSynced: String
    val msgSettingsSyncFail: String
    val msgCompanionUpdated: (String) -> String
    val msgCustomSaved: String
    val msgCustomSaveFail: String
    val msgPinEnabled: String
    val msgPinDisabled: String
    val msgFingerprintEnabled: String
    val msgFingerprintDisabled: String
    val msgScreenShareNeedsAccess: String
    val msgSkillSaved: String
    val msgSubAgentActive: (String) -> String
    val msgNoReposFound: (String) -> String
    val msgReposLoaded: (Int) -> String
    val msgBackupExported: String
    val msgBackupRestored: (Int) -> String
    val overlayOpen: String
    val overlayEnd: String
    val liveCallNotifTitle: (String) -> String
    val liveCallNotifBody: String
    val todayLabel: String
    val moodLabel: String
    val freeVoiceReady: String
    val imageAttachedAsk: (String) -> String
    val searchSettingsPlaceholder: String
    val setupPendingBadge: String
    val onLabel: String
    val offLabel: String
    val showKeyDesc: String
    val hideKeyDesc: String
    val settingsGroupProfile: String
    val settingsGroupAssistant: String
    val settingsGroupTools: String
    val settingsGroupPrivacy: String
    val settingsGroupAccount: String
    val settingsGroupLocalStorage: String
    val settingsAccountActiveTitle: String
    val settingsAccountSyncedSub: String
    val settingsLocalActiveTitle: String
    val settingsLocalSub: String
    val companionSubHeader: (String) -> String
    val companionAllowedTitle: String
    val companionAllowedBody: String
    val companionImmediateNote: String
    val codingShowCode: String
    val assistantWorking: (String) -> String
    val browserGoButton: String
    val askAssistantLabel: (String) -> String
    val openGithubLabel: String
    val shareLabel: String
    val phoneOpenAppsMusicTitle: String
    val phoneWakeUpDefaultLabel: String
    val unlockTitle: (String) -> String
    val useFingerprintSub: String
    val usePinBtn: String
    val liveCallMicRequiredMsg: String
    val setupRequiredKeyMsg: String

    // Voice Studio (Gemini TTS + Multi-Speaker Dialogue + Cloning)
    val voiceStudioTitle: String
    val voiceStudioSubtitle: String
    val voiceStudioTabSingle: String
    val voiceStudioTabDialogue: String
    val voiceStudioTabClone: String
    val voiceStudioGenderAll: String
    val voiceStudioGenderGirl: String
    val voiceStudioGenderBoy: String
    val voiceStudioMyVoicesHeader: String
    val voiceStudioPrebuiltHeader: String
    val voiceStudioEmotionLabel: String
    val voiceStudioEmotionLabelFor: (VoiceEmotionPreset) -> String
    val voiceStudioSingleTextLabel: String
    val voiceStudioSingleTextHint: String
    val voiceStudioBoyVoiceLabel: String
    val voiceStudioGirlVoiceLabel: String
    val voiceStudioSpeakerBoy: String
    val voiceStudioSpeakerGirl: String
    val voiceStudioDialogueHint: String
    val voiceStudioAddBoyLine: String
    val voiceStudioAddGirlLine: String
    val voiceStudioQuickScriptLabel: String
    val voiceStudioQuickScriptHint: String
    val voiceStudioImportScriptBtn: String
    val voiceStudioSwapSpeakersBtn: String
    val voiceStudioGenerateBtn: String
    val voiceStudioGenerating: String
    val voiceStudioReadyTitle: String
    val voiceStudioPlayBtn: String
    val voiceStudioStopBtn: String
    val voiceStudioDownloadBtn: String
    val voiceStudioShareBtn: String
    val voiceStudioCloneTitle: String
    val voiceStudioCloneSub: String
    val voiceStudioCloneModeRecord: String
    val voiceStudioCloneModePrompt: String
    val voiceStudioVoiceNameLabel: String
    val voiceStudioVoiceNameHint: String
    val voiceStudioClonePromptLabel: String
    val voiceStudioClonePromptHint: String
    val voiceStudioSampleStepTitle: String
    val voiceStudioConsentStepTitle: String
    val voiceStudioConsentReadAloud: String
    val voiceStudioRecordBtn: String
    val voiceStudioStopRecordBtn: String
    val voiceStudioRecordingSec: (Int) -> String
    val voiceStudioUploadAudioBtn: String
    val voiceStudioSampleReady: (String) -> String
    val voiceStudioCreateCloneBtn: String
    val voiceStudioCreateDesignBtn: String
    val voiceStudioCreatingVoice: String
    val voiceStudioSavedVoicesEmpty: String
    val voiceStudioDeleteVoiceDesc: String
    val voiceStudioSavedToDownloads: (String) -> String
    val voiceStudioVoiceCreatedMsg: (String) -> String
    val voiceStudioMicPermRequired: String
    val voiceStudioEmptyTextErr: String
    val voiceStudioMissingCloneNameErr: String
    val voiceStudioMissingSamplesErr: String
    val voiceStudioMissingPromptErr: String
    val voiceStudioStyleLabel: (String) -> String
    val voiceStudioGenderBadge: (VoiceGenderTag) -> String
}

val LocalMayaStrings = staticCompositionLocalOf<MayaStrings> { banglaMayaStrings() }

fun mayaStringsFor(language: AppLanguage): MayaStrings = when (language) {
    AppLanguage.BANGLA -> banglaMayaStrings()
    AppLanguage.HINDI -> hindiMayaStrings()
    AppLanguage.ENGLISH -> englishMayaStrings()
}
