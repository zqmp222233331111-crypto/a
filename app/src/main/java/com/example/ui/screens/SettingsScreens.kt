package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppLanguage
import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.UserGender
import com.example.model.VoiceCatalog
import com.example.model.VoiceEngineMode
import com.example.ui.MayaRoutes
import com.example.ui.components.MayaGlowCard
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaRose
import com.example.ui.theme.MayaViolet
import com.example.viewmodel.MayaViewModel

@Composable
fun VoiceStudioScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val strings = LocalMayaStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()

    var pitch by remember(settings.voicePitch) { mutableFloatStateOf(settings.voicePitch) }
    var speed by remember(settings.voiceSpeed) { mutableFloatStateOf(settings.voiceSpeed) }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(strings.voiceStudioTitle, onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = strings.voiceStudioSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                MayaGlowCard(accentColor = MayaViolet) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.voiceEngineMode == VoiceEngineMode.GEMINI_NEURAL,
                            onClick = { viewModel.updateVoiceTuning(pitch, speed, VoiceEngineMode.GEMINI_NEURAL) },
                            label = { Text(strings.neuralEngine) },
                            modifier = Modifier.testTag("voice_engine_neural")
                        )
                        FilterChip(
                            selected = settings.voiceEngineMode == VoiceEngineMode.DEVICE_TTS,
                            onClick = { viewModel.updateVoiceTuning(pitch, speed, VoiceEngineMode.DEVICE_TTS) },
                            label = { Text(strings.deviceEngine) },
                            modifier = Modifier.testTag("voice_engine_tts")
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("${strings.pitchLabel}: ${String.format("%.2fx", pitch)}", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = pitch,
                        onValueChange = { pitch = it },
                        valueRange = 0.85f..1.35f,
                        onValueChangeFinished = {
                            viewModel.updateVoiceTuning(pitch, speed, settings.voiceEngineMode)
                        }
                    )

                    Text("${strings.speedLabel}: ${String.format("%.2fx", speed)}", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = speed,
                        onValueChange = { speed = it },
                        valueRange = 0.80f..1.30f,
                        onValueChangeFinished = {
                            viewModel.updateVoiceTuning(pitch, speed, settings.voiceEngineMode)
                        }
                    )

                    if (isSpeaking) {
                        OutlinedButton(onClick = { viewModel.stopSpeaking() }) {
                            Text(strings.stopSpeaking)
                        }
                    }
                    if (!voiceError.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = voiceError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            items(VoiceCatalog.cuteFemaleVoices, key = { it.id }) { voice ->
                val selected = settings.voiceId == voice.id
                MayaGlowCard(
                    accentColor = if (selected) MayaRose else MayaCyan,
                    onClick = { viewModel.selectVoice(voice.id) },
                    modifier = Modifier.testTag("voice_card_${voice.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = voice.localizedName(settings.language),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (selected) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MayaRose)
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = voice.localizedStyle(settings.language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                viewModel.selectVoice(voice.id)
                                viewModel.previewVoice(voice.id)
                            },
                            modifier = Modifier.testTag("preview_voice_${voice.id}")
                        ) {
                            Text(strings.testVoice)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CompanionModeScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val strings = LocalMayaStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var customRel by remember(settings.customRelationship) { mutableStateOf(settings.customRelationship) }
    var customDesc by remember(settings.customDescription) { mutableStateOf(settings.customDescription) }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(strings.companionModeTitle, onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(CompanionLevel.entries) { level ->
                val selected = settings.companionLevel == level
                val label = when (level) {
                    CompanionLevel.ASSISTANT -> "Smart Assistant"
                    CompanionLevel.FRIEND -> "Warm Friend"
                    CompanionLevel.BEST_FRIEND -> "Best Friend"
                    CompanionLevel.ROMANTIC -> "Affectionate Partner"
                    CompanionLevel.YOUTUBE_GROWTH -> strings.youtubeGrowthModeTitle
                    CompanionLevel.CUSTOM -> strings.customModeTitle
                }
                MayaGlowCard(
                    accentColor = if (selected) MayaRose else MayaViolet,
                    onClick = {
                        if (level == CompanionLevel.CUSTOM) {
                            viewModel.setCustomCompanion(customRel, customDesc)
                        } else {
                            viewModel.setCompanionLevel(level)
                        }
                    },
                    modifier = Modifier.testTag("companion_level_${level.rawValue}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (selected) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Active", tint = MayaRose)
                        }
                    }
                }
            }

            if (settings.companionLevel == CompanionLevel.YOUTUBE_GROWTH) {
                item {
                    YouTubeGrowthSection(viewModel = viewModel, settings = settings)
                }
            }

            if (settings.companionLevel == CompanionLevel.CUSTOM) {
                item {
                    MayaGlowCard(accentColor = MayaRose) {
                        OutlinedTextField(
                            value = customRel,
                            onValueChange = { customRel = it },
                            label = { Text(strings.customRelHint) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("custom_rel_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = customDesc,
                            onValueChange = { customDesc = it },
                            label = { Text(strings.customDescHint) },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("custom_desc_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.setCustomCompanion(customRel, customDesc) },
                            modifier = Modifier.fillMaxWidth().testTag("save_custom_companion_button")
                        ) {
                            Text(strings.save)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileAndIdentityScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val strings = LocalMayaStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var userName by remember(settings.userName) { mutableStateOf(settings.userName) }
    var gender by remember(settings.userGender) { mutableStateOf(settings.userGender) }
    var bio by remember(settings.userBio) { mutableStateOf(settings.userBio) }

    var assistantName by remember(settings.assistantName) { mutableStateOf(settings.assistantName) }
    var callName by remember(settings.assistantCallName) { mutableStateOf(settings.assistantCallName) }
    var persona by remember(settings.persona) { mutableStateOf(settings.persona) }
    var savedBanner by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(strings.profileTitle, onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                MayaGlowCard(accentColor = MayaCyan) {
                    Text(strings.profileTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = userName,
                        onValueChange = { userName = it },
                        label = { Text(strings.yourNameHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserGender.entries.forEach { g ->
                            val label = when (settings.language) {
                                AppLanguage.BANGLA -> g.labelBn
                                AppLanguage.HINDI -> g.labelHi
                                AppLanguage.ENGLISH -> g.labelEn
                            }
                            FilterChip(
                                selected = gender == g,
                                onClick = { gender = g },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text(strings.bioHint) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                MayaGlowCard(accentColor = MayaRose) {
                    Text(strings.assistantIdentityTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = assistantName,
                        onValueChange = { assistantName = it },
                        label = { Text(strings.assistantNameHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = callName,
                        onValueChange = { callName = it },
                        label = { Text(strings.callNameHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    AssistantPersona.entries.forEach { p ->
                        val title = when (settings.language) {
                            AppLanguage.BANGLA -> p.titleBn
                            AppLanguage.HINDI -> p.titleHi
                            AppLanguage.ENGLISH -> p.titleEn
                        }
                        FilterChip(
                            selected = persona == p,
                            onClick = { persona = p },
                            label = { Text(title) }
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        viewModel.updatePersonalProfile(userName, gender, bio)
                        viewModel.updateAssistantIdentity(assistantName, callName, persona)
                        savedBanner = true
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_profile_identity_button")
                ) {
                    Text(if (savedBanner) "✓ ${strings.save}" else strings.save)
                }
            }
        }
    }
}

@Composable
fun SettingsMainScreen(
    viewModel: MayaViewModel,
    isCloudSignedIn: Boolean = false,
    onSignInWithGoogle: ((String?) -> Unit) -> Unit = { it(null) },
    onNavigate: (String) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val strings = LocalMayaStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    var cloudAuthMessage by remember { mutableStateOf<String?>(null) }

    var apiKeyInput by remember { mutableStateOf(settings.customApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var apiKeySavedBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(settings.customApiKey) {
        if (apiKeyInput.isBlank() && settings.customApiKey.isNotBlank()) {
            apiKeyInput = settings.customApiKey
        }
    }

    val accessibilityReady = viewModel.phoneController.isAccessibilityReady()
    val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(strings.settingsTitle, onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val lang = settings.language
                val hasKey = apiKeyInput.isNotBlank()
                MayaGlowCard(accentColor = MayaRose) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = MayaRose)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when (lang) {
                                AppLanguage.BANGLA -> "Gemini API Key (মিষ্টি AI ভয়েস ও চ্যাট)"
                                AppLanguage.HINDI -> "Gemini API Key (AI आवाज़ और चैट)"
                                AppLanguage.ENGLISH -> "Gemini API Key (Neural Voice & Chat)"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (hasKey) Color(0xFF1B5E20).copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = when {
                                hasKey && lang == AppLanguage.BANGLA -> "✓ Gemini Key যুক্ত আছে — মায়ার মিষ্টি AI ভয়েস ও চ্যাট সক্রিয়।"
                                hasKey && lang == AppLanguage.HINDI -> "✓ Gemini Key जुड़ी है — माया की AI आवाज़ सक्रिय है।"
                                hasKey -> "✓ Gemini Key active — Maya neural voice & chat enabled."
                                lang == AppLanguage.BANGLA -> "! API Key যুক্ত নেই — তাই Google-এর সাধারণ ভয়েস বাজছে। নিচে Key বসিয়ে সেভ করুন।"
                                lang == AppLanguage.HINDI -> "! API Key नहीं जुड़ी है — नीचे Google AI Studio Key जोड़ें।"
                                else -> "! No API Key set — Maya falls back to device voice. Add key below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasKey) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.fillMaxWidth().padding(10.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = {
                            apiKeyInput = it
                            apiKeySavedBanner = null
                        },
                        label = { Text("Gemini API Key (AIza...)") },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showApiKey) "Hide API key" else "Show API key"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("settings_api_key_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val trimmed = apiKeyInput.trim()
                                apiKeyInput = trimmed
                                viewModel.saveCustomApiKey(trimmed)
                                apiKeySavedBanner = when (lang) {
                                    AppLanguage.BANGLA -> if (trimmed.isNotBlank()) "✓ Gemini API Key সেভ হয়েছে!" else "API Key মুছে ফেলা হয়েছে"
                                    AppLanguage.HINDI -> if (trimmed.isNotBlank()) "✓ Gemini API Key सेव हो गई!" else "API Key हटाई गई"
                                    AppLanguage.ENGLISH -> if (trimmed.isNotBlank()) "✓ Gemini API Key saved!" else "API Key cleared"
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_save_api_key_button")
                        ) {
                            Text(
                                when (lang) {
                                    AppLanguage.BANGLA -> "API Key সেভ করুন"
                                    AppLanguage.HINDI -> "API Key सेव करें"
                                    AppLanguage.ENGLISH -> "Save API Key"
                                }
                            )
                        }
                        OutlinedButton(
                            onClick = { viewModel.previewVoiceWithKey(settings.voiceId, apiKeyInput) },
                            modifier = Modifier.height(48.dp).testTag("settings_test_voice_button")
                        ) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.testVoice)
                        }
                    }
                    if (!apiKeySavedBanner.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = apiKeySavedBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF2E7D32),
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (!voiceError.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = voiceError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            item {
                MayaGlowCard(
                    accentColor = MayaCyan,
                    onClick = { onNavigate(MayaRoutes.SETUP_FLOW) },
                    modifier = Modifier.testTag("settings_open_setup_wizard")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.AccessibilityNew, contentDescription = null, tint = MayaCyan)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = when (settings.language) {
                                        AppLanguage.BANGLA -> "সেটআপ ও সব পারমিশন (Accessibility, Mic)"
                                        AppLanguage.HINDI -> "सेटअप और अनुमतियाँ (Accessibility, Mic)"
                                        AppLanguage.ENGLISH -> "Setup Wizard & Permissions"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Mic: ${if (micGranted) "ON" else "OFF"} · Accessibility: ${if (accessibilityReady) "ON" else "OFF"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                MayaGlowCard(accentColor = MayaRose) {
                    Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.language == lang,
                                onClick = { viewModel.setLanguage(lang) },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(strings.themeLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.darkThemeOverride == null,
                            onClick = { viewModel.setDarkThemeOverride(null) },
                            label = { Text(strings.themeSystem) }
                        )
                        FilterChip(
                            selected = settings.darkThemeOverride == true,
                            onClick = { viewModel.setDarkThemeOverride(true) },
                            label = { Text(strings.themeDark) }
                        )
                        FilterChip(
                            selected = settings.darkThemeOverride == false,
                            onClick = { viewModel.setDarkThemeOverride(false) },
                            label = { Text(strings.themeLight) }
                        )
                    }
                }
            }

            item {
                MayaGlowCard(onClick = { onNavigate(MayaRoutes.VOICE_STUDIO) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = MayaRose)
                        Spacer(Modifier.width(12.dp))
                        Text(strings.voiceStudioTitle, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            item {
                MayaGlowCard(onClick = { onNavigate(MayaRoutes.COMPANION_MODE) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Tune, contentDescription = null, tint = MayaViolet)
                        Spacer(Modifier.width(12.dp))
                        Text(strings.companionModeTitle, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            item {
                MayaGlowCard(onClick = { onNavigate(MayaRoutes.PROFILE_IDENTITY) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = MayaCyan)
                        Spacer(Modifier.width(12.dp))
                        Text(strings.profileTitle, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            item {
                MayaGlowCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MayaCyan)
                            Spacer(Modifier.width(10.dp))
                            Text("Battery Saver Mode")
                        }
                        Switch(
                            checked = settings.batterySaver,
                            onCheckedChange = { viewModel.setBatterySaver(it) }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = MayaRose)
                            Spacer(Modifier.width(10.dp))
                            Text("Biometric App Lock")
                        }
                        Switch(
                            checked = settings.biometricLock,
                            onCheckedChange = { viewModel.setBiometricLock(it) }
                        )
                    }
                }
            }

            item {
                MayaGlowCard(onClick = { onNavigate(MayaRoutes.SETUP_GUIDE) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = MayaViolet)
                        Spacer(Modifier.width(12.dp))
                        Text(strings.setupGuideTitle, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            item {
                MayaGlowCard(onClick = { onNavigate(MayaRoutes.ABOUT_MAYA) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = MayaCyan)
                        Spacer(Modifier.width(12.dp))
                        Text(strings.aboutTitle, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            item {
                if (isCloudSignedIn) {
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settings_sign_out_button")
                    ) {
                        Icon(Icons.Filled.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.signOut)
                    }
                } else {
                    MayaGlowCard(accentColor = MayaViolet) {
                        Text(
                            text = "ক্লাউড সিঙ্ক (ঐচ্ছিক)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "আপনি এখন লগইন ছাড়াই লোকাল মোডে ৩ডি স্টুডিও, চ্যাট ও ভিডিও রেকর্ডার ব্যবহার করছেন। চাইলে ক্লাউড ব্যাকআপের জন্য সাইন ইন করতে পারেন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!cloudAuthMessage.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = cloudAuthMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                cloudAuthMessage = null
                                onSignInWithGoogle { err ->
                                    cloudAuthMessage = err
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_optional_sign_in_button")
                        ) {
                            Text(strings.signInWithGoogle)
                        }
                    }
                }
            }
        }
    }
}
