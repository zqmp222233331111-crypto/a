package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.ai.LiveCallStatus
import com.example.data.prefs.UserPreferencesRepository
import com.example.firebase.authStateFlow
import com.example.firebase.signOut
import com.example.model.UserSettings
import com.example.ui.components.BottomNavTab
import com.example.ui.components.MayaAtmosphericBackground
import com.example.ui.components.MayaBottomBar
import com.example.ui.components.MayaTopBar
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.i18n.MayaStrings
import com.example.ui.i18n.mayaStringsFor
import com.example.ui.screens.AboutPrivacyScreen
import com.example.ui.screens.AiEmailScreen
import com.example.ui.screens.AssistantSettingsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BrowserHelperScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CodingStudioScreen
import com.example.ui.screens.ConnectorsScreen
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.MayaSetupFlowScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PersonalSettingsScreen
import com.example.ui.screens.PhoneControlScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.PrivacyAppLockScreen
import com.example.ui.screens.QuickActionsScreen
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.screens.SecretSettingsScreen
import com.example.ui.screens.SettingsHubScreen
import com.example.ui.screens.SkillsScreen
import com.example.ui.screens.SubAgentsScreen
import com.example.ui.screens.VoiceEngineScreen
import com.example.ui.screens.VoiceStudioScreen
import com.example.ui.screens.YaadeinScreen
import com.example.ui.theme.LocalMayaColors
import com.example.ui.theme.MayaTheme
import com.example.viewmodel.MayaViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

object MayaRoutes {
    const val HOME = "home"
    const val SCAN = "scan"
    const val VOICE_STUDIO = "voice_studio"
    const val YAADEIN = "yaadein"
    const val CHAT = "chat"
    const val JOURNAL = "journal"
    const val CODING = "coding"
    const val GAMES = "games"
    const val BROWSER = "browser"
    const val RULES = "rules"
    const val QUICK_ACTIONS = "quick_actions"
    const val PHONE_CONTROL = "phone_control"
    const val SKILLS = "skills"
    const val SUB_AGENTS = "sub_agents"
    const val CONNECTORS = "connectors"
    const val AI_EMAIL = "ai_email"
    const val NOTIFICATIONS = "notifications"
    const val PRIVACY = "privacy"
    const val ABOUT = "about"
    const val SETTINGS = "settings"
    const val SETTINGS_PERSONAL = "settings_personal"
    const val SETTINGS_ASSISTANT = "settings_assistant"
    const val SETTINGS_VOICE = "settings_voice"
    const val SETTINGS_SECRET = "settings_secret"
    const val SETTINGS_PRIVACY = "settings_privacy"
    const val SETTINGS_PERMISSIONS = "settings_permissions"
}

@Composable
fun MayaApp(auth: FirebaseAuth? = null) {
    val context = LocalContext.current
    val prefsRepo = remember(context) { UserPreferencesRepository(context) }
    val rootSettings by prefsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettings())
    val rootScope = rememberCoroutineScope()

    val resolvedAuth = remember(auth, context) {
        auth ?: if (FirebaseApp.getApps(context).isNotEmpty()) {
            runCatching { Firebase.auth }.getOrNull()
        } else {
            null
        }
    }

    if (resolvedAuth == null) {
        MayaTheme {
            key("local_device_user") {
                val viewModel: MayaViewModel = viewModel(
                    key = "local_device_user",
                    factory = MayaViewModel.provideFactory(
                        currentUserId = "local_device_user",
                        displayName = null,
                        useLocalStoreOnly = true
                    )
                )
                val strings = mayaStringsFor(rootSettings.language)
                AuthenticatedMayaApp(
                    userEmail = strings.settingsLocalActiveTitle,
                    viewModel = viewModel,
                    isLocalMode = true
                )
            }
        }
        return
    }

    val currentUser by remember(resolvedAuth) { resolvedAuth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = resolvedAuth.currentUser)

    val user = currentUser
    if (user == null) {
        MayaTheme {
            CompositionLocalProvider(LocalMayaStrings provides mayaStringsFor(rootSettings.language)) {
                AuthScreen(
                    onAuthSuccess = {},
                    selectedLanguage = rootSettings.language,
                    onSelectLanguage = { lang ->
                        rootScope.launch { prefsRepo.setLanguage(lang) }
                    }
                )
            }
        }
        return
    }

    key(user.uid) {
        val viewModel: MayaViewModel = viewModel(
            key = user.uid,
            factory = MayaViewModel.provideFactory(
                currentUserId = user.uid,
                displayName = user.displayName
            )
        )
        AuthenticatedMayaApp(
            userEmail = user.email ?: user.displayName,
            viewModel = viewModel,
            isLocalMode = false
        )
    }
}

@Composable
private fun AuthenticatedMayaApp(
    userEmail: String?,
    viewModel: MayaViewModel,
    isLocalMode: Boolean = false
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val hasLoadedPrefs by viewModel.hasLoadedPrefs.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val streamingChatText by viewModel.streamingChatText.collectAsStateWithLifecycle()
    val isChatGenerating by viewModel.isChatGenerating.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val journalEntries by viewModel.journalEntries.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val skills by viewModel.skills.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val codingState by viewModel.codingState.collectAsStateWithLifecycle()
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val toolOutputState by viewModel.toolOutputState.collectAsStateWithLifecycle()
    val emailDraftState by viewModel.emailDraftState.collectAsStateWithLifecycle()
    val githubRepos by viewModel.githubRepos.collectAsStateWithLifecycle()
    val isFetchingRepos by viewModel.isFetchingRepos.collectAsStateWithLifecycle()
    val liveCallState by viewModel.liveCallState.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val attachedImageUri by viewModel.selectedImageUriForChat.collectAsStateWithLifecycle()
    val customVoices by viewModel.customVoices.collectAsStateWithLifecycle()
    val isStudioGenerating by viewModel.isStudioGenerating.collectAsStateWithLifecycle()
    val isStudioPlaying by viewModel.isStudioPlaying.collectAsStateWithLifecycle()
    val studioAudioBytes by viewModel.studioAudioBytes.collectAsStateWithLifecycle()
    val studioAudioTitle by viewModel.studioAudioTitle.collectAsStateWithLifecycle()
    val studioError by viewModel.studioError.collectAsStateWithLifecycle()
    val isStudioCreatingVoice by viewModel.isStudioCreatingVoice.collectAsStateWithLifecycle()
    val isRecordingSample by viewModel.isRecordingSample.collectAsStateWithLifecycle()
    val isRecordingConsent by viewModel.isRecordingConsent.collectAsStateWithLifecycle()
    val recordSeconds by viewModel.recordSeconds.collectAsStateWithLifecycle()
    val cloneSampleAudio by viewModel.cloneSampleAudio.collectAsStateWithLifecycle()
    val cloneConsentAudio by viewModel.cloneConsentAudio.collectAsStateWithLifecycle()

    val darkTheme = settings.darkThemeOverride ?: isSystemInDarkTheme()
    val strings = remember(settings.language) { mayaStringsFor(settings.language) }

    CompositionLocalProvider(LocalMayaStrings provides strings) {
    MayaTheme(darkTheme = darkTheme) {
        if (isLocalMode && !hasLoadedPrefs) {
            MayaAtmosphericBackground {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            return@MayaTheme
        }

        if (isLocalMode && !settings.setupCompleted) {
            MayaSetupFlowScreen(
                assistantName = settings.assistantName,
                initialApiKey = settings.geminiApiKey,
                initialStep = 1,
                onVerifyAndSaveKey = { key -> viewModel.verifyAndSaveGeminiApiKey(key) },
                onFinishSetup = { viewModel.completeSetup(true) }
            )
            return@MayaTheme
        }

        if (!isUnlocked && settings.appLockEnabled && settings.appLockPin.isNotBlank()) {
            PinLockScreen(
                assistantName = settings.assistantName,
                biometricEnabled = settings.biometricLockEnabled,
                onVerifyPin = { viewModel.verifyPinAndUnlock(it) },
                onBiometricSuccess = { viewModel.unlockWithBiometric() }
            )
            return@MayaTheme
        }

        val context = LocalContext.current
        val credentialManager = remember(context) { CredentialManager.create(context) }
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: MayaRoutes.HOME
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }
        val liveActive = liveCallState.status == LiveCallStatus.ACTIVE ||
            liveCallState.status == LiveCallStatus.CONNECTING

        val micPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                viewModel.startLiveCall()
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar(strings.liveCallMicRequiredMsg)
                }
            }
        }

        val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
        androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                when (event) {
                    androidx.lifecycle.Lifecycle.Event.ON_START -> viewModel.setAppInForeground(true)
                    androidx.lifecycle.Lifecycle.Event.ON_STOP -> viewModel.setAppInForeground(false)
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                viewModel.setAppInForeground(true)
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        LaunchedEffect(statusMessage) {
            val msg = statusMessage
            if (!msg.isNullOrBlank()) {
                snackbarHostState.showSnackbar(msg)
                viewModel.clearStatusMessage()
            }
        }

        val primaryTabRoutes = remember {
            setOf(MayaRoutes.HOME, MayaRoutes.SCAN, MayaRoutes.VOICE_STUDIO, MayaRoutes.YAADEIN, MayaRoutes.CHAT)
        }
        val isPrimaryTab = currentRoute in primaryTabRoutes
        val unreadCount = remember(notifications) { notifications.count { !it.read } }

        val topBarTitle = when (currentRoute) {
            MayaRoutes.HOME -> settings.assistantName
            MayaRoutes.SCAN -> strings.scanTitle
            MayaRoutes.VOICE_STUDIO -> strings.voiceStudioTitle
            MayaRoutes.YAADEIN -> strings.memoriesTitle
            MayaRoutes.CHAT -> strings.chatScreenTitle(settings.assistantName)
            MayaRoutes.JOURNAL -> strings.drawerJournalTitle
            MayaRoutes.CODING -> strings.drawerCodingTitle
            MayaRoutes.GAMES -> strings.drawerGamesTitle
            MayaRoutes.BROWSER -> strings.drawerBrowserTitle
            MayaRoutes.RULES -> strings.drawerRulesTitle
            MayaRoutes.QUICK_ACTIONS -> strings.drawerQuickActionsTitle
            MayaRoutes.PHONE_CONTROL -> strings.drawerPhoneControlTitle
            MayaRoutes.SKILLS -> strings.drawerSkillsTitle
            MayaRoutes.SUB_AGENTS -> strings.drawerSubAgentsTitle
            MayaRoutes.CONNECTORS -> strings.drawerConnectorsTitle
            MayaRoutes.AI_EMAIL -> strings.drawerAiEmailTitle
            MayaRoutes.NOTIFICATIONS -> strings.drawerNotificationsTitle
            MayaRoutes.PRIVACY -> strings.aboutPrivacyTitle
            MayaRoutes.ABOUT -> strings.drawerAboutTitle
            MayaRoutes.SETTINGS -> strings.settingsTitle
            MayaRoutes.SETTINGS_PERSONAL -> strings.settingsPersonalTitle
            MayaRoutes.SETTINGS_ASSISTANT -> strings.settingsAssistantTitle
            MayaRoutes.SETTINGS_VOICE -> strings.settingsVoiceChoiceTitle
            MayaRoutes.SETTINGS_SECRET -> strings.settingsCompanionTitle
            MayaRoutes.SETTINGS_PRIVACY -> strings.settingsSecretTitle
            MayaRoutes.SETTINGS_PERMISSIONS -> strings.settingsPermissionsTitle
            else -> settings.assistantName
        }

        fun navigateTopLevel(route: String) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        fun navigateDrawerRoute(route: String) {
            scope.launch { drawerState.close() }
            navController.navigate(route) {
                launchSingleTop = true
            }
        }

        fun triggerDirectLiveCall(toggleStopIfActive: Boolean = true) {
            if (liveActive) {
                if (toggleStopIfActive) viewModel.endLiveCall()
                return
            }
            if (isLocalMode && settings.geminiApiKey.isBlank()) {
                scope.launch {
                    snackbarHostState.showSnackbar(strings.setupRequiredKeyMsg)
                }
                viewModel.completeSetup(false)
                return
            }
            if (currentRoute != MayaRoutes.HOME) {
                navigateTopLevel(MayaRoutes.HOME)
            }
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.startLiveCall()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        fun handleSignOut() {
            signOut(
                credentialManager = credentialManager,
                scope = scope,
                onBeforeAuthSignOut = { viewModel.stopSpeaking() }
            )
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = isPrimaryTab,
            drawerContent = {
                MayaDrawerContent(
                    assistantName = settings.assistantName,
                    userEmail = userEmail,
                    isLocalMode = isLocalMode,
                    strings = strings,
                    onSearchClick = { navigateDrawerRoute(MayaRoutes.SETTINGS) },
                    onStartLiveCall = {
                        scope.launch { drawerState.close() }
                        triggerDirectLiveCall(toggleStopIfActive = true)
                    },
                    onNavigate = ::navigateDrawerRoute,
                    onSignOut = {
                        scope.launch { drawerState.close() }
                        handleSignOut()
                    }
                )
            }
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideScreen = maxWidth >= 700.dp

                MayaAtmosphericBackground {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (isWideScreen && isPrimaryTab) {
                            NavigationRail(
                                containerColor = LocalMayaColors.current.cardSurface.copy(alpha = 0.95f),
                                header = {
                                    FloatingActionButton(
                                        onClick = { triggerDirectLiveCall(toggleStopIfActive = true) },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = Color.White,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (liveActive) Icons.Default.Stop else Icons.Default.Mic,
                                            contentDescription = if (liveActive) strings.liveEnd else strings.navVoiceSpeakWith(settings.assistantName)
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .windowInsetsPadding(WindowInsets.statusBars)
                            ) {
                                BottomNavTab.entries.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    val tabLabel = tab.localizedLabel(strings)
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tabLabel
                                            )
                                        },
                                        label = { Text(tabLabel) }
                                    )
                                }
                            }
                        }

                        Scaffold(
                            containerColor = Color.Transparent,
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = {
                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                )
                            },
                            topBar = {
                                MayaTopBar(
                                    title = topBarTitle,
                                    isHome = isPrimaryTab,
                                    unreadNotifications = unreadCount,
                                    onMenuOrBackClick = {
                                        if (isPrimaryTab) {
                                            scope.launch { drawerState.open() }
                                        } else {
                                            navController.popBackStack()
                                        }
                                    },
                                    onNotificationClick = {
                                        navController.navigate(MayaRoutes.NOTIFICATIONS) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            },
                            bottomBar = {
                                if (!isWideScreen && isPrimaryTab) {
                                    MayaBottomBar(
                                        currentRoute = currentRoute,
                                        isListening = liveActive,
                                        assistantName = settings.assistantName,
                                        onNavigateTab = { tab -> navigateTopLevel(tab.route) },
                                        onVoiceOrbClick = { triggerDirectLiveCall(toggleStopIfActive = true) }
                                    )
                                }
                            }
                        ) { innerPadding ->
                            NavHost(
                                navController = navController,
                                startDestination = MayaRoutes.HOME,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                composable(MayaRoutes.HOME) {
                                    HomeScreen(
                                        settings = settings,
                                        weather = weather,
                                        latestJournal = journalEntries.firstOrNull(),
                                        liveCallState = liveCallState,
                                        isSpeaking = isSpeaking,
                                        onOrbClick = {
                                            if (liveActive) {
                                                viewModel.toggleLiveMute()
                                            } else {
                                                triggerDirectLiveCall(toggleStopIfActive = false)
                                            }
                                        },
                                        onToggleMute = { viewModel.toggleLiveMute() },
                                        onToggleSpeaker = { viewModel.toggleLiveSpeaker() },
                                        onToggleScreenShare = { viewModel.toggleLiveScreenShare() },
                                        onOpenJournal = { navController.navigate(MayaRoutes.JOURNAL) },
                                        onOpenMoodLogger = { navController.navigate(MayaRoutes.JOURNAL) },
                                        onStartStudyChat = {
                                            viewModel.sendChatMessage(strings.studyPromptTemplate(strings.pillStudy))
                                            navigateTopLevel(MayaRoutes.CHAT)
                                        },
                                        onSendPromptToChat = { prompt, uri ->
                                            viewModel.attachChatImage(uri?.toString())
                                            viewModel.sendChatMessage(prompt)
                                            navigateTopLevel(MayaRoutes.CHAT)
                                        },
                                        onRefreshWeatherCity = { viewModel.refreshWeather(it) },
                                        onOpenModesInfo = { navController.navigate(MayaRoutes.SETTINGS_SECRET) }
                                    )
                                }

                                composable(MayaRoutes.SCAN) {
                                    ScanScreen(
                                        settings = settings,
                                        scanState = scanState,
                                        onAnalyzeScan = { prompt, uri ->
                                            viewModel.analyzeScan(prompt, uri)
                                        }
                                    )
                                }

                                composable(MayaRoutes.VOICE_STUDIO) {
                                    VoiceStudioScreen(
                                        customVoices = customVoices,
                                        isGenerating = isStudioGenerating,
                                        isPlaying = isStudioPlaying,
                                        generatedWavBytes = studioAudioBytes,
                                        generatedTitle = studioAudioTitle,
                                        studioError = studioError,
                                        isCreatingVoice = isStudioCreatingVoice,
                                        isRecordingSample = isRecordingSample,
                                        isRecordingConsent = isRecordingConsent,
                                        recordSeconds = recordSeconds,
                                        sampleAudio = cloneSampleAudio,
                                        consentAudio = cloneConsentAudio,
                                        onClearError = { viewModel.clearStudioError() },
                                        onGenerateSingle = { text, voice, emotion ->
                                            viewModel.generateSingleStudioVoice(text, voice, emotion)
                                        },
                                        onGenerateDialogue = { turns, boy, girl, emotion ->
                                            viewModel.generateDialogueStudioVoice(turns, boy, girl, emotion)
                                        },
                                        onTogglePlay = { viewModel.togglePlayStudioAudio() },
                                        onDownloadAudio = { viewModel.downloadStudioAudio() },
                                        onShareAudio = { viewModel.shareStudioAudio(context) },
                                        onStartSampleRecord = { viewModel.startCloneSampleRecording() },
                                        onStopSampleRecord = { viewModel.stopCloneSampleRecording() },
                                        onImportSampleUri = { viewModel.importCloneSampleUri(it) },
                                        onStartConsentRecord = { viewModel.startCloneConsentRecording() },
                                        onStopConsentRecord = { viewModel.stopCloneConsentRecording() },
                                        onCreateClonedVoice = { name, gender ->
                                            viewModel.createClonedVoice(name, gender)
                                        },
                                        onCreateDesignedVoice = { name, gender, prompt ->
                                            viewModel.createDesignedVoice(name, gender, prompt)
                                        },
                                        onDeleteCustomVoice = { viewModel.deleteCustomVoice(it) }
                                    )
                                }

                                composable(MayaRoutes.YAADEIN) {
                                    YaadeinScreen(
                                        settings = settings,
                                        memories = memories,
                                        onToggleAutoMemory = { enabled ->
                                            viewModel.updateAssistantIdentity(
                                                settings.assistantName,
                                                settings.persona,
                                                settings.language,
                                                enabled
                                            )
                                        },
                                        onAddMemory = { cat, content -> viewModel.addMemory(cat, content) },
                                        onTogglePin = { viewModel.toggleMemoryPin(it) },
                                        onDeleteMemory = { viewModel.deleteMemory(it) },
                                        onRunTaskInChat = { prompt ->
                                            viewModel.sendChatMessage(prompt)
                                            navigateTopLevel(MayaRoutes.CHAT)
                                        },
                                        onExportBackup = { viewModel.exportBackupToUri(it) },
                                        onImportBackup = { viewModel.importBackupFromUri(it) }
                                    )
                                }

                                composable(MayaRoutes.CHAT) {
                                    ChatScreen(
                                        settings = settings,
                                        messages = chatMessages,
                                        streamingText = streamingChatText,
                                        isGenerating = isChatGenerating,
                                        isSpeaking = isSpeaking,
                                        attachedImageUri = attachedImageUri,
                                        onAttachImage = { viewModel.attachChatImage(it) },
                                        onSendMessage = { viewModel.sendChatMessage(it) },
                                        onSpeakMessage = { viewModel.speakText(it) },
                                        onStopSpeaking = { viewModel.stopSpeaking() },
                                        onOpenVoiceOverlay = { triggerDirectLiveCall(toggleStopIfActive = true) },
                                        onClearChat = { viewModel.clearChatHistory() },
                                        onOpenModesSettings = { navController.navigate(MayaRoutes.SETTINGS_ASSISTANT) }
                                    )
                                }

                                composable(MayaRoutes.JOURNAL) {
                                    JournalScreen(
                                        entries = journalEntries,
                                        onAddEntry = { t, c, ml, me, ms -> viewModel.addJournalEntry(t, c, ml, me, ms) },
                                        onDeleteEntry = { viewModel.deleteJournalEntry(it) }
                                    )
                                }

                                composable(MayaRoutes.CODING) {
                                    CodingStudioScreen(
                                        settings = settings,
                                        codingState = codingState,
                                        onGenerateCode = { p, l -> viewModel.generateCode(p, l) }
                                    )
                                }

                                composable(MayaRoutes.GAMES) {
                                    GamesScreen(
                                        settings = settings,
                                        gameState = gameState,
                                        onPlayMove = { g, m -> viewModel.playGameMove(g, m) }
                                    )
                                }

                                composable(MayaRoutes.BROWSER) {
                                    BrowserHelperScreen()
                                }

                                composable(MayaRoutes.RULES) {
                                    RulesScreen(
                                        rules = rules,
                                        onAddRule = { viewModel.addRule(it) },
                                        onToggleRule = { viewModel.toggleRule(it) },
                                        onDeleteRule = { viewModel.deleteRule(it) }
                                    )
                                }

                                composable(MayaRoutes.QUICK_ACTIONS) {
                                    QuickActionsScreen(
                                        settings = settings,
                                        onOpenMusicIntent = { viewModel.buildMusicSearchIntent(it) }
                                    )
                                }

                                composable(MayaRoutes.PHONE_CONTROL) {
                                    PhoneControlScreen(
                                        settings = settings,
                                        onToggleFlashlight = { viewModel.toggleFlashlight(it) },
                                        onSetAlarm = { h, m, l -> viewModel.setAlarm(h, m, l) },
                                        onSetTimer = { s, l -> viewModel.setTimer(s, l) },
                                        onMakePhoneCall = { viewModel.makePhoneCall(it) },
                                        onSendSms = { n, msg -> viewModel.sendSms(n, msg) },
                                        onOpenApp = { viewModel.openAppOrTarget(it) },
                                        onOpenPanel = { viewModel.openSystemPanel(it) },
                                        onPlayMusic = { viewModel.playMusicWithController(it) }
                                    )
                                }

                                composable(MayaRoutes.SKILLS) {
                                    SkillsScreen(
                                        customSkills = skills,
                                        toolOutputState = toolOutputState,
                                        onRunPlaybook = { title, template, topic ->
                                            viewModel.runAgentPlaybook(title, template, topic)
                                        },
                                        onAddCustomSkill = { t, c, d, p ->
                                            viewModel.addCustomSkill(t, c, d, p)
                                        },
                                        onDeleteCustomSkill = { viewModel.deleteSkill(it) }
                                    )
                                }

                                composable(MayaRoutes.SUB_AGENTS) {
                                    SubAgentsScreen(
                                        settings = settings,
                                        toolOutputState = toolOutputState,
                                        onSelectSubAgent = { viewModel.selectSubAgent(it) },
                                        onRunTaskWithAgent = { role, prompt ->
                                            viewModel.selectSubAgent(role)
                                            viewModel.runAgentPlaybook(role.title, role.specializationPrompt, prompt)
                                        }
                                    )
                                }

                                composable(MayaRoutes.CONNECTORS) {
                                    ConnectorsScreen(
                                        githubRepos = githubRepos,
                                        isFetchingRepos = isFetchingRepos,
                                        toolOutputState = toolOutputState,
                                        onFetchGitHubRepos = { user, tok -> viewModel.fetchGitHubRepos(user, tok) },
                                        onAnalyzeRepoWithMaya = { repo ->
                                            viewModel.runAgentPlaybook(
                                                "GitHub Repo Analysis",
                                                "Analyze this GitHub repository summary and suggest architecture insights or ideas:",
                                                "${repo.fullName} (${repo.language}, ${repo.stars} stars): ${repo.description}"
                                            )
                                        },
                                        onSendTelegramBot = { tok, cid, msg -> viewModel.sendTelegramMessage(tok, cid, msg) }
                                    )
                                }

                                composable(MayaRoutes.AI_EMAIL) {
                                    AiEmailScreen(
                                        emailDraftState = emailDraftState,
                                        onDraftEmail = { subj, det -> viewModel.draftAiEmail(subj, det) },
                                        onOpenEmailApp = { to, subj, body -> viewModel.launchEmailDraft(to, subj, body) }
                                    )
                                }

                                composable(MayaRoutes.NOTIFICATIONS) {
                                    NotificationsScreen(
                                        notifications = notifications,
                                        onMarkAllRead = { viewModel.markAllNotificationsRead() }
                                    )
                                }

                                composable(MayaRoutes.PRIVACY) {
                                    AboutPrivacyScreen(isPrivacyMode = true)
                                }

                                composable(MayaRoutes.ABOUT) {
                                    AboutPrivacyScreen(isPrivacyMode = false)
                                }

                                composable(MayaRoutes.SETTINGS) {
                                    SettingsHubScreen(
                                        settings = settings,
                                        userEmail = userEmail,
                                        isLocalMode = isLocalMode,
                                        onSignOut = ::handleSignOut,
                                        onNavigateSection = { section ->
                                            val route = when (section) {
                                                "personal" -> MayaRoutes.SETTINGS_PERSONAL
                                                "assistant" -> MayaRoutes.SETTINGS_ASSISTANT
                                                "voice" -> MayaRoutes.SETTINGS_VOICE
                                                "secret" -> MayaRoutes.SETTINGS_SECRET
                                                "skills" -> MayaRoutes.SKILLS
                                                "sub_agents" -> MayaRoutes.SUB_AGENTS
                                                "ai_email" -> MayaRoutes.AI_EMAIL
                                                "phone_control" -> MayaRoutes.PHONE_CONTROL
                                                "connectors" -> MayaRoutes.CONNECTORS
                                                "permissions" -> MayaRoutes.SETTINGS_PERMISSIONS
                                                else -> MayaRoutes.SETTINGS_PRIVACY
                                            }
                                            navController.navigate(route)
                                        }
                                    )
                                }

                                composable(MayaRoutes.SETTINGS_PERSONAL) {
                                    PersonalSettingsScreen(
                                        settings = settings,
                                        onSave = { n, g, p, m, s, key ->
                                            viewModel.updatePersonal(n, g, p, m, s, key)
                                        }
                                    )
                                }

                                composable(MayaRoutes.SETTINGS_ASSISTANT) {
                                    AssistantSettingsScreen(
                                        settings = settings,
                                        onSave = { n, p, l, m -> viewModel.updateAssistantIdentity(n, p, l, m) },
                                        onSetDarkTheme = { viewModel.setDarkThemeOverride(it) }
                                    )
                                }

                                composable(MayaRoutes.SETTINGS_VOICE) {
                                    VoiceEngineScreen(
                                        settings = settings,
                                        onSelectVoice = { mode, id -> viewModel.selectVoiceProfile(mode, id) },
                                        onPreviewVoice = { viewModel.previewVoice(it) }
                                    )
                                }

                                composable(MayaRoutes.SETTINGS_SECRET) {
                                    SecretSettingsScreen(
                                        settings = settings,
                                        onSelectCompanionLevel = { level, confirmed ->
                                            viewModel.selectCompanionLevel(level, confirmed)
                                        },
                                        onSaveCustomProfile = { userName, relationship, description ->
                                            viewModel.saveCustomCompanionProfile(userName, relationship, description)
                                        }
                                    )
                                }

                                composable(MayaRoutes.SETTINGS_PRIVACY) {
                                    PrivacyAppLockScreen(
                                        settings = settings,
                                        onSetAppLock = { enabled, pin -> viewModel.setAppLock(enabled, pin) },
                                        onSetBiometricLock = { viewModel.setBiometricLock(it) },
                                        onSetBatterySaver = { viewModel.setBatterySaver(it) },
                                        onExportBackup = { viewModel.exportBackupToUri(it) },
                                        onImportBackup = { viewModel.importBackupFromUri(it) }
                                    )
                                }

                                composable(MayaRoutes.SETTINGS_PERMISSIONS) {
                                    MayaSetupFlowScreen(
                                        assistantName = settings.assistantName,
                                        initialApiKey = settings.geminiApiKey,
                                        initialStep = 2,
                                        isFromSettings = true,
                                        onVerifyAndSaveKey = { key -> viewModel.verifyAndSaveGeminiApiKey(key) },
                                        onFinishSetup = { navController.popBackStack() },
                                        onBackFromSettings = { navController.popBackStack() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun MayaDrawerContent(
    assistantName: String,
    userEmail: String?,
    isLocalMode: Boolean,
    strings: MayaStrings,
    onSearchClick: () -> Unit,
    onStartLiveCall: () -> Unit,
    onNavigate: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val mayaColors = LocalMayaColors.current
    ModalDrawerSheet(
        drawerContainerColor = mayaColors.backgroundTop,
        modifier = Modifier.width(296.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.img_maya_avatar_1796470729228),
                    contentDescription = assistantName,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(assistantName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = userEmail ?: strings.drawerHeaderSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = mayaColors.cardSurface,
                border = BorderStroke(1.dp, mayaColors.cardBorder),
                onClick = onSearchClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drawer_search_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.searchSettingsPlaceholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            DrawerPill(Icons.Default.Call, strings.authFeatureLiveVoiceTitle, onClick = onStartLiveCall)
            DrawerPill(Icons.Default.GraphicEq, strings.voiceStudioTitle) { onNavigate(MayaRoutes.VOICE_STUDIO) }
            DrawerPill(Icons.Default.Bolt, strings.drawerPhoneControlTitle) { onNavigate(MayaRoutes.PHONE_CONTROL) }
            DrawerPill(Icons.Default.Code, strings.drawerCodingTitle) { onNavigate(MayaRoutes.CODING) }
            DrawerPill(Icons.Default.SportsEsports, strings.drawerGamesTitle) { onNavigate(MayaRoutes.GAMES) }
            DrawerPill(Icons.Default.Public, strings.drawerBrowserTitle) { onNavigate(MayaRoutes.BROWSER) }
            DrawerPill(Icons.Default.Edit, strings.drawerJournalTitle) { onNavigate(MayaRoutes.JOURNAL) }
            DrawerPill(Icons.Default.AutoAwesome, strings.drawerSkillsTitle) { onNavigate(MayaRoutes.SKILLS) }
            DrawerPill(Icons.Default.SmartToy, strings.drawerSubAgentsTitle) { onNavigate(MayaRoutes.SUB_AGENTS) }
            DrawerPill(Icons.Default.Email, strings.drawerAiEmailTitle) { onNavigate(MayaRoutes.AI_EMAIL) }
            DrawerPill(Icons.Default.Hub, strings.drawerConnectorsTitle) { onNavigate(MayaRoutes.CONNECTORS) }
            DrawerPill(Icons.Default.Bolt, strings.drawerQuickActionsTitle) { onNavigate(MayaRoutes.QUICK_ACTIONS) }

            Text(
                text = strings.drawerSectionAutomation,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
            )
            DrawerPill(Icons.Default.Settings, strings.drawerSettingsTitle) { onNavigate(MayaRoutes.SETTINGS) }
            DrawerPill(Icons.Default.Shield, strings.drawerRulesTitle) { onNavigate(MayaRoutes.RULES) }

            Text(
                text = strings.drawerSectionApp,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
            )
            DrawerPill(Icons.Default.Lock, strings.aboutPrivacyTitle) { onNavigate(MayaRoutes.PRIVACY) }
            DrawerPill(Icons.Default.Info, strings.drawerAboutTitle) { onNavigate(MayaRoutes.ABOUT) }
            DrawerPill(Icons.Default.Notifications, strings.drawerNotificationsTitle) { onNavigate(MayaRoutes.NOTIFICATIONS) }
            if (!isLocalMode) {
                DrawerPill(Icons.AutoMirrored.Filled.Logout, strings.drawerSignOut, onClick = onSignOut)
            }
        }
    }
}

@Composable
private fun DrawerPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val mayaColors = LocalMayaColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = mayaColors.cardSurface,
        border = BorderStroke(1.dp, mayaColors.cardBorder),
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
