package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.firebase.findActivity
import com.example.ui.components.BottomNavTab
import com.example.ui.components.MayaBottomBar
import com.example.ui.components.MayaTopBar
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AboutMayaScreen
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.BrowserHelperScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CodingStudioScreen
import com.example.ui.screens.CompanionModeScreen
import com.example.ui.screens.CreatorStudioScreen
import com.example.ui.screens.GitHubConnectorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MayaSetupFlowScreen
import com.example.ui.screens.NotificationsReaderScreen
import com.example.ui.screens.PhoneHubScreen
import com.example.ui.screens.ProfileAndIdentityScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.screens.SettingsMainScreen
import com.example.ui.screens.SetupGuideScreen
import com.example.ui.screens.SubAgentsScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.VoiceStudioScreen
import com.example.ui.screens.YaadeinScreen
import com.example.viewmodel.MayaViewModel
import kotlinx.coroutines.launch

object MayaRoutes {
    const val HOME = "home"
    const val CHAT = "chat"
    const val SCAN = "scan"
    const val YAADEIN = "yaadein"
    const val TOOLS = "tools"
    const val PHONE_HUB = "phone_hub"
    const val BROWSER_HELPER = "browser_helper"
    const val CODING_STUDIO = "coding_studio"
    const val SUB_AGENTS = "sub_agents"
    const val BACKUP_RESTORE = "backup_restore"
    const val NOTIFICATIONS_READER = "notifications_reader"
    const val GITHUB_CONNECTOR = "github_connector"
    const val CREATOR_STUDIO = "creator_studio"
    const val VOICE_STUDIO = "voice_studio"
    const val COMPANION_MODE = "companion_mode"
    const val PROFILE_IDENTITY = "profile_identity"
    const val SETTINGS_MAIN = "settings_main"
    const val SETUP_GUIDE = "setup_guide"
    const val ABOUT_MAYA = "about_maya"
    const val SETUP_FLOW = "setup_flow"
}

@Composable
fun MayaMainApp(
    viewModel: MayaViewModel,
    isCloudSignedIn: Boolean = false,
    onSignInWithGoogle: ((String?) -> Unit) -> Unit = { it(null) },
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val initialSettings by viewModel.initialSettingsReady.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val firestoreError by viewModel.firestoreError.collectAsStateWithLifecycle()
    val strings = remember(settings.language) { stringsFor(settings.language) }
    val systemDark = isSystemInDarkTheme()
    val isDark = settings.darkThemeOverride ?: systemDark

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var biometricUnlocked by remember(settings.biometricLock) {
        mutableStateOf(!settings.biometricLock)
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(initialSettings?.setupCompleted) {
        if (initialSettings?.setupCompleted == true && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun navigateSingleTop(route: String) {
        navController.navigate(route) {
            popUpTo(MayaRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    CompositionLocalProvider(LocalMayaStrings provides strings) {
        if (!biometricUnlocked && settings.biometricLock) {
            BiometricGateScreen(
                isCloudSignedIn = isCloudSignedIn,
                onUnlocked = { biometricUnlocked = true },
                onSignOut = onSignOut
            )
            return@CompositionLocalProvider
        }

        val topLevelRoutes = remember {
            setOf(MayaRoutes.HOME, MayaRoutes.CHAT, MayaRoutes.SCAN, MayaRoutes.YAADEIN, MayaRoutes.TOOLS)
        }
        val resolvedStartRoute = when (initialSettings?.setupCompleted) {
            true -> MayaRoutes.HOME
            false -> MayaRoutes.SETUP_FLOW
            null -> MayaRoutes.SETUP_FLOW
        }
        val activeRoute = currentRoute ?: resolvedStartRoute
        val showChrome = activeRoute in topLevelRoutes

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
                    Column(
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = settings.assistantName.ifBlank { strings.appTitle },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = settings.userName.ifBlank { settings.language.displayName },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider()
                    Spacer(Modifier.height(6.dp))

                    val setupDrawerLabel = when (settings.language) {
                        com.example.model.AppLanguage.BANGLA -> "API Key ও পারমিশন"
                        com.example.model.AppLanguage.HINDI -> "API Key और अनुमतियाँ"
                        com.example.model.AppLanguage.ENGLISH -> "API Key & Permissions"
                    }
                    val drawerItems = listOf(
                        Triple(MayaRoutes.CREATOR_STUDIO, strings.creatorStudioTitle, Icons.Filled.ViewInAr),
                        Triple(MayaRoutes.VOICE_STUDIO, strings.voiceStudioTitle, Icons.Filled.RecordVoiceOver),
                        Triple(MayaRoutes.COMPANION_MODE, strings.companionModeTitle, Icons.Filled.Favorite),
                        Triple(MayaRoutes.PHONE_HUB, strings.phoneHubTitle, Icons.Filled.CleaningServices),
                        Triple(MayaRoutes.PROFILE_IDENTITY, strings.profileTitle, Icons.Filled.Person),
                        Triple(MayaRoutes.TOOLS, strings.toolsHubTitle, Icons.Filled.Build),
                        Triple(MayaRoutes.SETUP_FLOW, setupDrawerLabel, Icons.Filled.Key),
                        Triple(MayaRoutes.SETTINGS_MAIN, strings.settingsTitle, Icons.Filled.Settings),
                        Triple(MayaRoutes.SETUP_GUIDE, strings.setupGuideTitle, Icons.Filled.Info)
                    )

                    drawerItems.forEach { (route, label, icon) ->
                        NavigationDrawerItem(
                            selected = currentRoute == route,
                            onClick = {
                                scope.launch { drawerState.close() }
                                navigateSingleTop(route)
                            },
                            icon = { Icon(icon, contentDescription = null) },
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail && showChrome) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            Spacer(Modifier.height(12.dp))
                            BottomNavTab.entries.forEach { tab ->
                                val label = when (tab) {
                                    BottomNavTab.HOME -> strings.tabHome
                                    BottomNavTab.CHAT -> strings.tabChat
                                    BottomNavTab.SCAN -> strings.tabScan
                                    BottomNavTab.YAADEIN -> strings.tabYaadein
                                    BottomNavTab.TOOLS -> strings.tabTools
                                }
                                NavigationRailItem(
                                    selected = currentRoute == tab.route,
                                    onClick = { navigateSingleTop(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (currentRoute == tab.route) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        topBar = {
                            if (showChrome) {
                                MayaTopBar(
                                    assistantName = settings.assistantName.ifBlank { strings.appTitle },
                                    subtitle = settings.persona.let { p ->
                                        when (settings.language) {
                                            com.example.model.AppLanguage.BANGLA -> p.titleBn
                                            com.example.model.AppLanguage.HINDI -> p.titleHi
                                            com.example.model.AppLanguage.ENGLISH -> p.titleEn
                                        }
                                    },
                                    isDark = isDark,
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    onToggleTheme = { viewModel.setDarkThemeOverride(!isDark) }
                                )
                            }
                        },
                        bottomBar = {
                            if (!useRail && showChrome) {
                                MayaBottomBar(
                                    currentRoute = currentRoute,
                                    onSelectTab = { tab -> navigateSingleTop(tab.route) }
                                )
                            }
                        }
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (!firestoreError.isNullOrBlank()) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    onClick = { viewModel.clearBanner() }
                                ) {
                                    Text(
                                        text = firestoreError.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                val loadedSettings = initialSettings
                                if (loadedSettings == null) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                } else {
                                    MayaNavHost(
                                        navController = navController,
                                        startDestination = if (loadedSettings.setupCompleted) MayaRoutes.HOME else MayaRoutes.SETUP_FLOW,
                                        setupCompleted = settings.setupCompleted,
                                        viewModel = viewModel,
                                        isCloudSignedIn = isCloudSignedIn,
                                        onSignInWithGoogle = onSignInWithGoogle,
                                        onSignOut = onSignOut,
                                        onNavigate = { route -> navigateSingleTop(route) },
                                        modifier = Modifier
                                            .widthIn(max = 840.dp)
                                            .fillMaxSize()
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

@Composable
private fun MayaNavHost(
    navController: NavHostController,
    startDestination: String,
    setupCompleted: Boolean,
    viewModel: MayaViewModel,
    isCloudSignedIn: Boolean,
    onSignInWithGoogle: ((String?) -> Unit) -> Unit,
    onSignOut: () -> Unit,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(MayaRoutes.HOME) {
            HomeScreen(
                viewModel = viewModel,
                onNavigateToChat = { onNavigate(MayaRoutes.CHAT) },
                onOpenVoiceStudio = { onNavigate(MayaRoutes.VOICE_STUDIO) },
                onOpenPhoneHub = { onNavigate(MayaRoutes.PHONE_HUB) },
                onOpenCompanionMode = { onNavigate(MayaRoutes.COMPANION_MODE) },
                onOpenCreatorStudio = { navController.navigate(MayaRoutes.CREATOR_STUDIO) },
                onOpenSetupFlow = { navController.navigate(MayaRoutes.SETUP_FLOW) }
            )
        }
        composable(MayaRoutes.CHAT) {
            ChatScreen(viewModel = viewModel)
        }
        composable(MayaRoutes.SCAN) {
            ScanScreen(viewModel = viewModel)
        }
        composable(MayaRoutes.YAADEIN) {
            YaadeinScreen(viewModel = viewModel)
        }
        composable(MayaRoutes.TOOLS) {
            ToolsHubScreen(onNavigate = { route -> navController.navigate(route) })
        }
        composable(MayaRoutes.PHONE_HUB) {
            PhoneHubScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(MayaRoutes.BROWSER_HELPER) {
            BrowserHelperScreen(onBack = { navController.popBackStack() })
        }
        composable(MayaRoutes.CODING_STUDIO) {
            CodingStudioScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(MayaRoutes.SUB_AGENTS) {
            SubAgentsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(MayaRoutes.BACKUP_RESTORE) {
            BackupRestoreScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(MayaRoutes.NOTIFICATIONS_READER) {
            NotificationsReaderScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(MayaRoutes.GITHUB_CONNECTOR) {
            GitHubConnectorScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(MayaRoutes.CREATOR_STUDIO) {
            CreatorStudioScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(MayaRoutes.VOICE_STUDIO) {
            VoiceStudioScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(MayaRoutes.COMPANION_MODE) {
            CompanionModeScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(MayaRoutes.PROFILE_IDENTITY) {
            ProfileAndIdentityScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(MayaRoutes.SETTINGS_MAIN) {
            SettingsMainScreen(
                viewModel = viewModel,
                isCloudSignedIn = isCloudSignedIn,
                onSignInWithGoogle = onSignInWithGoogle,
                onNavigate = { route -> navController.navigate(route) },
                onSignOut = onSignOut,
                onBack = { navController.popBackStack() }
            )
        }
        composable(MayaRoutes.SETUP_GUIDE) {
            SetupGuideScreen(
                onOpenPhoneHub = { navController.navigate(MayaRoutes.PHONE_HUB) },
                onBack = { navController.popBackStack() }
            )
        }
        composable(MayaRoutes.ABOUT_MAYA) {
            AboutMayaScreen(onBack = { navController.popBackStack() })
        }
        composable(MayaRoutes.SETUP_FLOW) {
            MayaSetupFlowScreen(
                viewModel = viewModel,
                onComplete = {
                    navController.navigate(MayaRoutes.HOME) {
                        popUpTo(MayaRoutes.SETUP_FLOW) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onBack = if (setupCompleted) {
                    { navController.popBackStack() }
                } else null
            )
        }
    }
}

@Composable
private fun BiometricGateScreen(
    isCloudSignedIn: Boolean,
    onUnlocked: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val activity = context.findActivity() as? FragmentActivity
    var authError by remember { mutableStateOf<String?>(null) }

    fun triggerPrompt() {
        if (activity == null) {
            onUnlocked()
            return
        }
        val mgr = BiometricManager.from(context)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (mgr.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onUnlocked()
            return
        }
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onUnlocked()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    authError = errString.toString()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Maya")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(Unit) { triggerPrompt() }

    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Maya App Lock", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (!authError.isNullOrBlank()) {
                Text(authError.orEmpty(), color = MaterialTheme.colorScheme.error)
            }
            Button(onClick = { triggerPrompt() }, modifier = Modifier.testTag("unlock_biometric_button")) {
                Text("Unlock")
            }
            if (isCloudSignedIn) {
                TextButton(onClick = onSignOut) {
                    Text("Sign Out")
                }
            }
        }
    }
}
