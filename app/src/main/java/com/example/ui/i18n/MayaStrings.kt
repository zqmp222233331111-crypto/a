package com.example.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.model.AppLanguage

interface MayaStrings {
    val appTitle: String
    val tabHome: String
    val tabChat: String
    val tabScan: String
    val tabYaadein: String
    val tabTools: String
    val signInTitle: String
    val signInSubtitle: String
    val signInWithGoogle: String
    val signOut: String
    val startLiveCall: String
    val startVideoCall: String
    val endCall: String
    val muteMic: String
    val unmuteMic: String
    val speakerOn: String
    val speakerOff: String
    val callConnecting: String
    val callConnected: String
    val callIdleHint: String
    val voiceStudioTitle: String
    val voiceStudioSubtitle: String
    val testVoice: String
    val pitchLabel: String
    val speedLabel: String
    val neuralEngine: String
    val deviceEngine: String
    val chatPlaceholder: String
    val send: String
    val attachPhoto: String
    val speakReply: String
    val stopSpeaking: String
    val clearChat: String
    val weatherTitle: String
    val refresh: String
    val cityHint: String
    val cacheCleanerTitle: String
    val cacheCleanerSubtitle: String
    val runCacheCleaner: String
    val stopCacheCleaner: String
    val cacheRunning: String
    val accessibilityRequiredHint: String
    val openAccessibility: String
    val scanTitle: String
    val pickFromGallery: String
    val takePhoto: String
    val askAboutImage: String
    val memoriesTitle: String
    val journalsTitle: String
    val rulesTitle: String
    val playbooksTitle: String
    val addMemory: String
    val addJournal: String
    val addRule: String
    val addPlaybook: String
    val titleHint: String
    val detailHint: String
    val save: String
    val cancel: String
    val delete: String
    val companionModeTitle: String
    val customModeTitle: String
    val customRelHint: String
    val customDescHint: String
    val subAgentsTitle: String
    val settingsTitle: String
    val languageLabel: String
    val themeLabel: String
    val themeSystem: String
    val themeDark: String
    val themeLight: String
    val profileTitle: String
    val assistantIdentityTitle: String
    val yourNameHint: String
    val assistantNameHint: String
    val callNameHint: String
    val bioHint: String
    val toolsHubTitle: String
    val phoneHubTitle: String
    val browserHelperTitle: String
    val codingStudioTitle: String
    val backupExportTitle: String
    val githubConnectorTitle: String
    val setupGuideTitle: String
    val aboutTitle: String
    val openDrawer: String
    val youtubeGrowthModeTitle: String
    val youtubeGrowthModeSubtitle: String
    val youtubeChannelLinkHint: String
    val youtubeNicheHint: String
    val connectChannelAction: String
    val connectStudioOAuth: String
    val studioConnectedBadge: String
    val runGrowthAuditAction: String
    val findViralTopicsAction: String
    val openStudioAppAction: String
    val applyTitleTagsDirect: String
}

fun stringsFor(language: AppLanguage): MayaStrings = when (language) {
    AppLanguage.BANGLA -> BanglaMayaStrings
    AppLanguage.HINDI -> HindiMayaStrings
    AppLanguage.ENGLISH -> EnglishMayaStrings
}

val LocalMayaStrings = staticCompositionLocalOf<MayaStrings> { BanglaMayaStrings }
