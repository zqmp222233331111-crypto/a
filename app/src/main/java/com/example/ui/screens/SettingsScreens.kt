package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.biometric.BiometricManager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.AppLanguage
import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.MusicAppChoice
import com.example.model.SubAgentRole
import com.example.model.UserGender
import com.example.model.UserSettings
import com.example.model.VoiceCatalog
import com.example.model.VoiceEngineMode
import com.example.model.VoiceProfile
import com.example.ui.components.FrostedCard
import com.example.ui.theme.LocalMayaColors

data class SettingsSectionEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val group: String
)

@Composable
fun SettingsHubScreen(
    settings: UserSettings,
    userEmail: String? = null,
    isLocalMode: Boolean = false,
    onSignOut: () -> Unit = {},
    onNavigateSection: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val activeVoice = remember(settings.selectedVoiceId) { VoiceCatalog.byId(settings.selectedVoiceId) }

    val activeSubAgent = remember(settings.activeSubAgentId) { SubAgentRole.fromId(settings.activeSubAgentId) }

    val sections = remember(settings, activeVoice, activeSubAgent) {
        listOf(
            SettingsSectionEntry(
                id = "personal",
                title = "Personal, Music & Keys",
                subtitle = "${settings.userName} • ${settings.musicApp.label} • ${if (settings.geminiApiKey.isNotBlank()) "Gemini Key Set" else "API Key"}",
                icon = Icons.Default.Person,
                group = "Profile"
            ),
            SettingsSectionEntry(
                id = "assistant",
                title = "Assistant, Persona & Language",
                subtitle = "${settings.assistantName} (${settings.persona.displayName}) • ${settings.language.label}",
                icon = Icons.Default.Psychology,
                group = "Assistant"
            ),
            SettingsSectionEntry(
                id = "voice",
                title = "Voice Engine & 13 Voices",
                subtitle = "${settings.voiceEngineMode.label} • ${activeVoice.geminiVoiceName} (${activeVoice.styleLabel})",
                icon = Icons.Default.GraphicEq,
                group = "Assistant"
            ),
            SettingsSectionEntry(
                id = "secret",
                title = "Companion & Secret Settings",
                subtitle = "Current: ${settings.companionLevel.title} • Friendly, Romantic, Intense (18+), Custom",
                icon = Icons.Default.Favorite,
                group = "Assistant"
            ),
            SettingsSectionEntry(
                id = "skills",
                title = "Skills & Playbooks",
                subtitle = "Built-in playbooks aur cloud custom skills",
                icon = Icons.Default.AutoAwesome,
                group = "Agent Tools & Controls"
            ),
            SettingsSectionEntry(
                id = "sub_agents",
                title = "Sub-agents",
                subtitle = "Active: ${activeSubAgent.title}",
                icon = Icons.Default.SmartToy,
                group = "Agent Tools & Controls"
            ),
            SettingsSectionEntry(
                id = "ai_email",
                title = "AI Email Writer",
                subtitle = "Gemini se email likho aur mail app me kholo",
                icon = Icons.Default.Email,
                group = "Agent Tools & Controls"
            ),
            SettingsSectionEntry(
                id = "phone_control",
                title = "Phone Control Center",
                subtitle = "Torch, Alarms, Timers, Calls, SMS, Apps & System Panels",
                icon = Icons.Default.Bolt,
                group = "Agent Tools & Controls"
            ),
            SettingsSectionEntry(
                id = "connectors",
                title = "Connectors (GitHub & Telegram)",
                subtitle = "Live GitHub repos explorer aur Telegram Bot",
                icon = Icons.Default.Hub,
                group = "Agent Tools & Controls"
            ),
            SettingsSectionEntry(
                id = "permissions",
                title = "Permissions & Background",
                subtitle = "Mic, Camera, Calls, Contacts, Battery, Notification & Accessibility",
                icon = Icons.Default.Shield,
                group = "System & Privacy"
            ),
            SettingsSectionEntry(
                id = "privacy",
                title = "App Lock, Fingerprint & Backup",
                subtitle = "PIN: ${if (settings.appLockEnabled) "On" else "Off"} • Fingerprint: ${if (settings.biometricLockEnabled) "On" else "Off"}",
                icon = Icons.Default.Security,
                group = "System & Privacy"
            )
        )
    }

    val filtered = remember(searchQuery, sections) {
        if (searchQuery.isBlank()) sections
        else sections.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.subtitle.contains(searchQuery, ignoreCase = true)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Settings me dhundo...") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_search_field")
            )

            // Our own grouped Material 3 preference style
            val groups = filtered.groupBy { it.group }
            groups.forEach { (groupName, entries) ->
                Text(
                    text = groupName.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
                FrostedCard(cornerRadius = 22.dp) {
                    entries.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateSection(entry.id) }
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("settings_row_${entry.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = entry.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = entry.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (idx < entries.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }

            Text(
                text = if (isLocalMode) "STORAGE MODE" else "GOOGLE ACCOUNT",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
            FrostedCard(cornerRadius = 22.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isLocalMode) "On-Device Mode Active" else (userEmail?.takeIf { it.isNotBlank() } ?: "Google Cloud Sync Active"),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (isLocalMode) "Data phone me save hai • Personal me Gemini key de sakte hain" else "Yaadein, chats aur settings securely synced",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!isLocalMode) {
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("settings_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalSettingsScreen(
    settings: UserSettings,
    onSave: (String, UserGender, String, MusicAppChoice, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember(settings.userName) { mutableStateOf(settings.userName) }
    var gender by remember(settings.userGender) { mutableStateOf(settings.userGender) }
    var phone by remember(settings.phoneNumber) { mutableStateOf(settings.phoneNumber) }
    var musicApp by remember(settings.musicApp) { mutableStateOf(settings.musicApp) }
    var favoriteSong by remember(settings.favoriteSong) { mutableStateOf(settings.favoriteSong) }
    var geminiApiKey by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var showApiKey by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Tumhara naam", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Maya tumhe kya bulaye (khaali = \"dost\")",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = { Text("jaise Rahul") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Tum ho", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        UserGender.entries.forEach { option ->
                            FilterChip(
                                selected = gender == option,
                                onClick = { gender = option },
                                label = { Text(option.label) }
                            )
                        }
                    }

                    Text("Phone number (optional)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        placeholder = { Text("jaise +880 17...") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Music Preferences", style = MaterialTheme.typography.titleMedium)
                    Text("Isme bajao", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MusicAppChoice.entries.forEach { app ->
                            FilterChip(
                                selected = musicApp == app,
                                onClick = { musicApp = app },
                                label = { Text(app.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = favoriteSong,
                        onValueChange = { favoriteSong = it },
                        label = { Text("Favourite gaana") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Gemini API Key (Optional)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "GitHub APK use karne par AI chat aur voice chalane ke liye apna free Gemini key yahan save karein (sirf aapke phone me rehta hai).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = geminiApiKey,
                        onValueChange = { geminiApiKey = it },
                        placeholder = { Text("AIza...") },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showApiKey) "Hide key" else "Show key"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("personal_gemini_key_field")
                    )
                }
            }

            Button(
                onClick = { onSave(name, gender, phone, musicApp, favoriteSong, geminiApiKey) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_personal_button")
            ) {
                Text("Save Profile")
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AssistantSettingsScreen(
    settings: UserSettings,
    onSave: (String, AssistantPersona, AppLanguage, Boolean) -> Unit,
    onSetDarkTheme: (Boolean?) -> Unit,
    modifier: Modifier = Modifier
) {
    var assistantName by remember(settings.assistantName) { mutableStateOf(settings.assistantName) }
    var persona by remember(settings.persona) { mutableStateOf(settings.persona) }
    var language by remember(settings.language) { mutableStateOf(settings.language) }
    var autoMemory by remember(settings.autoMemoryEnabled) { mutableStateOf(settings.autoMemoryEnabled) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Assistant ka naam", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = assistantName,
                        onValueChange = { assistantName = it },
                        placeholder = { Text("jaise Maya, Aria, Jarvis...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Persona (Overall Vibe)", style = MaterialTheme.typography.titleMedium)
                    AssistantPersona.entries.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (persona == item) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (persona == item) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            onClick = { persona = item },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("persona_${item.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = persona == item, onClick = { persona = item })
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(item.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        item.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Bhasha (Language)", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = language == lang,
                                onClick = { language = lang },
                                label = { Text(lang.label) }
                            )
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Yaaddasht (Auto-Memory)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Kaam ki baatein khud save kare",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = autoMemory, onCheckedChange = { autoMemory = it })
                    }
                }
            }

            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("App Appearance", style = MaterialTheme.typography.titleMedium)
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val options = listOf(null to "System", false to "Light", true to "Dark")
                        options.forEachIndexed { idx, (value, label) ->
                            SegmentedButton(
                                selected = settings.darkThemeOverride == value,
                                onClick = { onSetDarkTheme(value) },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size)
                            ) {
                                Text(label)
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onSave(assistantName, persona, language, autoMemory) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_assistant_button")
            ) {
                Text("Save Assistant Settings")
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun VoiceEngineScreen(
    settings: UserSettings,
    onSelectVoice: (VoiceEngineMode, String) -> Unit,
    onPreviewVoice: (VoiceProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val personas = AssistantPersona.entries
    var selectedTab by remember {
        mutableIntStateOf(personas.indexOf(settings.persona).coerceAtLeast(0))
    }
    var selectedMode by remember(settings.voiceEngineMode) { mutableStateOf(settings.voiceEngineMode) }

    val tabPersona = personas[selectedTab]
    val voicesForTab = remember(tabPersona) {
        val primary = VoiceCatalog.allVoices.filter { it.personaTab == tabPersona }
        val others = VoiceCatalog.allVoices.filter { it.personaTab != tabPersona }
        primary + others
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FrostedCard(cornerRadius = 20.dp) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Engine Mode", style = MaterialTheme.typography.titleMedium)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        VoiceEngineMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = selectedMode == mode,
                                onClick = {
                                    selectedMode = mode
                                    onSelectVoice(mode, settings.selectedVoiceId)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = VoiceEngineMode.entries.size
                                )
                            ) {
                                Text(mode.label)
                            }
                        }
                    }
                    Text(
                        text = selectedMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                personas.forEachIndexed { idx, persona ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(persona.displayName) }
                    )
                }
            }

            voicesForTab.forEach { voice ->
                val isSelected = settings.selectedVoiceId.equals(voice.id, ignoreCase = true)
                FrostedCard(
                    cornerRadius = 18.dp,
                    borderColor = if (isSelected) MaterialTheme.colorScheme.primary else LocalMayaColors.current.cardBorder,
                    onClick = { onSelectVoice(selectedMode, voice.id) },
                    modifier = Modifier.testTag("voice_profile_${voice.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(voice.styleLabel, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${voice.geminiVoiceName} • ${voice.personaTab.displayName} style",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onPreviewVoice(voice) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("preview_voice_${voice.id}")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Preview ${voice.styleLabel}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Selected voice",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun SecretSettingsScreen(
    settings: UserSettings,
    onSelectCompanionLevel: (CompanionLevel, Boolean) -> Unit,
    onSaveCustomProfile: (userName: String, relationship: String, description: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val mayaColors = LocalMayaColors.current
    var showAgeStep1 by remember { mutableStateOf(false) }
    var showAgeStep2 by remember { mutableStateOf(false) }
    var ageCheck1 by remember { mutableStateOf(false) }
    var ageCheck2 by remember { mutableStateOf(false) }
    var customUserName by remember(settings.userName) { mutableStateOf(settings.userName) }
    var customRelationship by remember(settings.customRelationship) { mutableStateOf(settings.customRelationship) }
    var customDescription by remember(settings.customDescription) { mutableStateOf(settings.customDescription) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = mayaColors.romanticAccent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Girlfriend / Companion Mode", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${settings.assistantName} kitni kareeb hai — sab levels free hain",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    CompanionLevel.entries.forEach { level ->
                        val selected = settings.companionLevel == level
                        val cardColor = when {
                            selected && level == CompanionLevel.ROMANTIC -> mayaColors.romanticContainer
                            selected && level == CompanionLevel.INTENSE_18_PLUS -> mayaColors.venomContainer
                            selected -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cardColor,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            onClick = {
                                if (level == CompanionLevel.INTENSE_18_PLUS && !settings.intenseAgeConfirmed) {
                                    ageCheck1 = false
                                    ageCheck2 = false
                                    showAgeStep1 = true
                                } else {
                                    onSelectCompanionLevel(level, settings.intenseAgeConfirmed)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("companion_${level.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(level.title, style = MaterialTheme.typography.titleMedium)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = level.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    RadioButton(
                                        selected = false,
                                        onClick = {
                                            if (level == CompanionLevel.INTENSE_18_PLUS && !settings.intenseAgeConfirmed) {
                                                ageCheck1 = false
                                                ageCheck2 = false
                                                showAgeStep1 = true
                                            } else {
                                                onSelectCompanionLevel(level, settings.intenseAgeConfirmed)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Agli baatcheet me turant apply hota hai. Awaaz se nahi badal sakte.",
                        style = MaterialTheme.typography.labelMedium,
                        color = mayaColors.successAccent
                    )
                }
            }

            AnimatedVisibility(visible = settings.companionLevel == CompanionLevel.CUSTOM) {
                FrostedCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Custom Companion Setup", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "User-এর নাম, সম্পর্ক এবং বিস্তারিত Custom Description লেখো — Chat ও Live Call দুটোতেই এটি চালু হবে।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = customUserName,
                            onValueChange = { customUserName = it },
                            label = { Text("User-এর নাম ({userName})") },
                            placeholder = { Text("তোমার নাম লেখো") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_user_name_input")
                        )

                        OutlinedTextField(
                            value = customRelationship,
                            onValueChange = { customRelationship = it },
                            label = { Text("তোমার সাথে সম্পর্ক ({relationship})") },
                            placeholder = { Text("যেমন: প্রেমিকা, বউ, বেস্ট ফ্রেন্ড, কঠোর বস...") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_relationship_input")
                        )

                        OutlinedTextField(
                            value = customDescription,
                            onValueChange = { customDescription = it },
                            label = { Text("Custom Description (বিস্তারিত চরিত্র ও আচরণ)") },
                            placeholder = { Text("ওর স্বভাব, কথা বলার ধরন, আবেগ, আচরণ ও রিঅ্যাকশন যেভাবে চাও সেভাবে বিস্তারিত লেখো...") },
                            minLines = 6,
                            maxLines = 14,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_description_input")
                        )

                        Button(
                            onClick = {
                                onSaveCustomProfile(
                                    customUserName,
                                    customRelationship,
                                    customDescription
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("save_custom_companion_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Custom Mode Save করো")
                        }
                    }
                }
            }

            // Har level me kya allowed hai + Minor protection
            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Har level me kya allowed hai", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = stringResource(R.string.companion_rule_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = mayaColors.romanticAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.companion_minor_rule),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showAgeStep1) {
        AlertDialog(
            onDismissRequest = { showAgeStep1 = false },
            title = { Text("Age Confirmation (1/2)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Intense (18+) mode sirf adults ke liye hai. Koi pornographic language ya explicit acts nahi hote, aur Google safety filter active rehta hai.")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { ageCheck1 = !ageCheck1 }
                    ) {
                        Checkbox(checked = ageCheck1, onCheckedChange = { ageCheck1 = it })
                        Text("Main confirm karta/karti hoon ki meri umar 18+ hai.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = ageCheck1,
                    onClick = {
                        showAgeStep1 = false
                        showAgeStep2 = true
                    }
                ) {
                    Text("Aage badho")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAgeStep1 = false }) { Text("Cancel") }
            }
        )
    }

    if (showAgeStep2) {
        AlertDialog(
            onDismissRequest = { showAgeStep2 = false },
            title = { Text("Final Confirmation (2/2)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Kya aap sach me Intense (18+) romantic mode chalu karna chahte hain? Agar kabhi under-18 baatein detect hoti hain, mode apne aap Friendly pe aa jayega.")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { ageCheck2 = !ageCheck2 }
                    ) {
                        Checkbox(checked = ageCheck2, onCheckedChange = { ageCheck2 = it })
                        Text("Haan, rules samajh ke enable karo.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = ageCheck2,
                    onClick = {
                        showAgeStep2 = false
                        onSelectCompanionLevel(CompanionLevel.INTENSE_18_PLUS, true)
                    }
                ) {
                    Text("Activate Intense (18+)")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAgeStep2 = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun PrivacyAppLockScreen(
    settings: UserSettings,
    onSetAppLock: (Boolean, String) -> Unit,
    onSetBiometricLock: (Boolean) -> Unit,
    onSetBatterySaver: (Boolean) -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onImportBackup: (android.net.Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pinInput by remember { mutableStateOf(settings.appLockPin) }
    var pinError by remember { mutableStateOf<String?>(null) }
    val biometricReady = remember(context) {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    var micGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var camGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var locGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        micGranted = result[Manifest.permission.RECORD_AUDIO] ?: micGranted
        camGranted = result[Manifest.permission.CAMERA] ?: camGranted
        locGranted = result[Manifest.permission.ACCESS_COARSE_LOCATION] ?: locGranted
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportBackup(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportBackup(uri) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // App Lock
            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("App Lock (4-digit PIN)", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                        label = { Text("4-digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinError != null) {
                        Text(pinError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (pinInput.length == 4) {
                                    pinError = null
                                    onSetAppLock(true, pinInput)
                                } else {
                                    pinError = "Please enter a 4-digit PIN."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (settings.appLockEnabled) "Update PIN" else "Enable Lock")
                        }
                        if (settings.appLockEnabled) {
                            OutlinedButton(
                                onClick = {
                                    pinInput = ""
                                    onSetAppLock(false, "")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Turn Off")
                            }
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Fingerprint Unlock", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (biometricReady) {
                                    "PIN lock active hone par fingerprint se unlock karo"
                                } else {
                                    "Is device par biometric enrolled nahi hai"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.biometricLockEnabled,
                            enabled = biometricReady,
                            onCheckedChange = onSetBiometricLock
                        )
                    }
                }
            }

            // Battery Saver
            FrostedCard(cornerRadius = 22.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.BatterySaver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Battery saver", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Maya chalte waqt orb animations aur battery usage kam rakho",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = settings.batterySaverEnabled, onCheckedChange = onSetBatterySaver)
                }
            }

            // Backup & Restore
            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Data Backup & Restore", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { exportLauncher.launch("maya_backup.json") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export")
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                }
            }

            // Permissions
            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Device Permissions", style = MaterialTheme.typography.titleMedium)
                    PermissionStatusRow("Microphone (Voice Chat)", micGranted)
                    PermissionStatusRow("Camera (Scan)", camGranted)
                    PermissionStatusRow("Approximate Location (Weather)", locGranted)
                    Button(
                        onClick = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.RECORD_AUDIO,
                                    Manifest.permission.CAMERA,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Grant Permissions")
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PermissionStatusRow(label: String, granted: Boolean) {
    val mayaColors = LocalMayaColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (granted) mayaColors.successContainer else mayaColors.warningContainer
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (granted) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = mayaColors.successAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = if (granted) "Allowed" else "Baaki hai",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) mayaColors.successAccent else mayaColors.warningAccent
                )
            }
        }
    }
}
