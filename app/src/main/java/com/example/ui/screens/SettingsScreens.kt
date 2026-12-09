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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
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
import com.example.ui.i18n.LocalMayaStrings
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
    val strings = LocalMayaStrings.current
    var searchQuery by remember { mutableStateOf("") }
    val activeVoice = remember(settings.selectedVoiceId) { VoiceCatalog.byId(settings.selectedVoiceId) }

    val activeSubAgent = remember(settings.activeSubAgentId) { SubAgentRole.fromId(settings.activeSubAgentId) }

    val sections = remember(settings, activeVoice, activeSubAgent, strings) {
        listOf(
            SettingsSectionEntry(
                id = "personal",
                title = strings.settingsPersonalTitle,
                subtitle = "${settings.userName} • ${settings.musicApp.label} • ${if (settings.geminiApiKey.isNotBlank()) strings.setupEnabledBadge else strings.personalGeminiKeyLabel}",
                icon = Icons.Default.Person,
                group = strings.settingsGroupProfile
            ),
            SettingsSectionEntry(
                id = "assistant",
                title = strings.settingsAssistantTitle,
                subtitle = "${settings.assistantName} (${settings.persona.displayName}) • ${settings.language.label}",
                icon = Icons.Default.Psychology,
                group = strings.settingsGroupAssistant
            ),
            SettingsSectionEntry(
                id = "voice",
                title = strings.settingsVoiceChoiceTitle,
                subtitle = "${strings.voiceEngineLabel(settings.voiceEngineMode)} • ${activeVoice.geminiVoiceName} (${strings.voiceStyleLabel(activeVoice.id)})",
                icon = Icons.Default.GraphicEq,
                group = strings.settingsGroupAssistant
            ),
            SettingsSectionEntry(
                id = "secret",
                title = strings.settingsCompanionTitle,
                subtitle = "${strings.companionTitle(settings.companionLevel)} • ${strings.freeBadge}",
                icon = Icons.Default.Favorite,
                group = strings.settingsGroupAssistant
            ),
            SettingsSectionEntry(
                id = "skills",
                title = strings.drawerSkillsTitle,
                subtitle = strings.skillsBuiltInHeader,
                icon = Icons.Default.AutoAwesome,
                group = strings.settingsGroupTools
            ),
            SettingsSectionEntry(
                id = "sub_agents",
                title = strings.drawerSubAgentsTitle,
                subtitle = strings.subAgentTitle(activeSubAgent),
                icon = Icons.Default.SmartToy,
                group = strings.settingsGroupTools
            ),
            SettingsSectionEntry(
                id = "ai_email",
                title = strings.drawerAiEmailTitle,
                subtitle = strings.aiEmailSub,
                icon = Icons.Default.Email,
                group = strings.settingsGroupTools
            ),
            SettingsSectionEntry(
                id = "phone_control",
                title = strings.drawerPhoneControlTitle,
                subtitle = strings.phoneControlSub,
                icon = Icons.Default.Bolt,
                group = strings.settingsGroupTools
            ),
            SettingsSectionEntry(
                id = "connectors",
                title = strings.drawerConnectorsTitle,
                subtitle = strings.connectorsGithubSub,
                icon = Icons.Default.Hub,
                group = strings.settingsGroupTools
            ),
            SettingsSectionEntry(
                id = "permissions",
                title = strings.settingsPermissionsTitle,
                subtitle = strings.settingsSetupWizardSub,
                icon = Icons.Default.Shield,
                group = strings.settingsGroupPrivacy
            ),
            SettingsSectionEntry(
                id = "privacy",
                title = strings.settingsSecretTitle,
                subtitle = "${strings.appLockPinTitle}: ${if (settings.appLockEnabled) strings.onLabel else strings.offLabel} • ${strings.biometricTitle}: ${if (settings.biometricLockEnabled) strings.onLabel else strings.offLabel}",
                icon = Icons.Default.Security,
                group = strings.settingsGroupPrivacy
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
                placeholder = { Text(strings.searchSettingsPlaceholder) },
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
                text = if (isLocalMode) strings.settingsGroupLocalStorage.uppercase() else strings.settingsGroupAccount.uppercase(),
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
                            text = if (isLocalMode) strings.settingsLocalActiveTitle else (userEmail?.takeIf { it.isNotBlank() } ?: strings.settingsAccountActiveTitle),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (isLocalMode) strings.settingsLocalSub else strings.settingsAccountSyncedSub,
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
                            Text(strings.drawerSignOut)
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
    val strings = LocalMayaStrings.current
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
                    Text(strings.personalNameLabel, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = { Text(strings.defaultUserName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(strings.personalGenderLabel, style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        UserGender.entries.forEach { option ->
                            FilterChip(
                                selected = gender == option,
                                onClick = { gender = option },
                                label = { Text(strings.genderLabel(option)) }
                            )
                        }
                    }

                    Text(strings.personalPhoneLabel, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        placeholder = { Text("+880 / +91 ...") },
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
                    Text(strings.personalMusicAppLabel, style = MaterialTheme.typography.titleMedium)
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
                        label = { Text(strings.personalFavSongLabel) },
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
                    Text(strings.personalGeminiKeyLabel, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = strings.setupKeyPrivacyNote(settings.assistantName),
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
                                    contentDescription = if (showApiKey) strings.hideKeyDesc else strings.showKeyDesc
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
                Text(strings.personalSaveButton)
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
    val strings = LocalMayaStrings.current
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
                    Text(strings.assistantNameLabel, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = assistantName,
                        onValueChange = { assistantName = it },
                        placeholder = { Text("Maya, Friday, Jarvis...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(strings.assistantPersonaLabel, style = MaterialTheme.typography.titleMedium)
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
                                        strings.personaSubtitle(item),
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
                    Text(strings.assistantLanguageLabel, style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = language == lang,
                                onClick = {
                                    language = lang
                                    onSave(assistantName, persona, lang, autoMemory)
                                },
                                label = { Text(lang.label) },
                                modifier = Modifier.testTag("lang_${lang.id}")
                            )
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.assistantAutoMemTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = strings.assistantAutoMemSub,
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
                        Text(strings.settingsDarkThemeTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val options = listOf(
                            null to strings.settingsThemeSystem,
                            false to strings.settingsThemeLight,
                            true to strings.settingsThemeDark
                        )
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
                Text(strings.assistantSaveButton)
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
    val strings = LocalMayaStrings.current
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
                    Text(strings.voiceEngineHeading, style = MaterialTheme.typography.titleMedium)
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
                                Text(strings.voiceEngineLabel(mode))
                            }
                        }
                    }
                    Text(
                        text = strings.voiceEngineDesc(selectedMode),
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
                val localizedStyle = strings.voiceStyleLabel(voice.id)
                val filterBadge = strings.voiceFilterBadge(voice.id)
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
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(localizedStyle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${voice.geminiVoiceName} • ${voice.personaTab.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = filterBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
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
                                        contentDescription = "${strings.voicePreviewDesc}: $localizedStyle",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = strings.activeBadge,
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
    val strings = LocalMayaStrings.current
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
                            Text(strings.companionSettingsTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = strings.companionSubHeader(settings.assistantName),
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
                                    Text(strings.companionTitle(level), style = MaterialTheme.typography.titleMedium)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = strings.companionSummary(level),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = strings.activeBadge,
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
                        text = strings.companionImmediateNote,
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
                                Text(strings.companionCustomDialogTitle, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = strings.companionSummary(CompanionLevel.CUSTOM),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = customUserName,
                            onValueChange = { customUserName = it },
                            label = { Text(strings.companionCustomNameLabel) },
                            placeholder = { Text(strings.defaultUserName) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_user_name_input")
                        )

                        OutlinedTextField(
                            value = customRelationship,
                            onValueChange = { customRelationship = it },
                            label = { Text(strings.companionCustomRelLabel) },
                            placeholder = { Text(strings.companionCustomRelPlaceholder) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_relationship_input")
                        )

                        OutlinedTextField(
                            value = customDescription,
                            onValueChange = { customDescription = it },
                            label = { Text(strings.companionCustomDescLabel) },
                            placeholder = { Text(strings.companionCustomDescPlaceholder) },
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
                            Text(strings.companionCustomSaveButton)
                        }
                    }
                }
            }

            // Companion policy + Minor protection
            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.companionAllowedTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = strings.companionAllowedBody,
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
                            text = "${strings.companionPrivacyLine} ${strings.companionMinorRule}",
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
            title = { Text(strings.ageConfirm1Title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.ageConfirm1Body)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { ageCheck1 = !ageCheck1 }
                    ) {
                        Checkbox(checked = ageCheck1, onCheckedChange = { ageCheck1 = it })
                        Text(strings.ageConfirm1Btn, style = MaterialTheme.typography.bodySmall)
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
                    Text(strings.setupNextButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAgeStep1 = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showAgeStep2) {
        AlertDialog(
            onDismissRequest = { showAgeStep2 = false },
            title = { Text(strings.ageConfirm2Title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.ageConfirm2Body)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { ageCheck2 = !ageCheck2 }
                    ) {
                        Checkbox(checked = ageCheck2, onCheckedChange = { ageCheck2 = it })
                        Text(strings.ageConfirm2Btn, style = MaterialTheme.typography.bodySmall)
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
                    Text(strings.ageConfirm2Btn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAgeStep2 = false }) { Text(strings.cancel) }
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
    val strings = LocalMayaStrings.current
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
                        Text(strings.appLockPinTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                        label = { Text(strings.appLockPinLabel) },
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
                                    pinError = strings.appLockPinError
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (settings.appLockEnabled) strings.appLockUpdatePin else strings.appLockEnable)
                        }
                        if (settings.appLockEnabled) {
                            OutlinedButton(
                                onClick = {
                                    pinInput = ""
                                    onSetAppLock(false, "")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(strings.appLockTurnOff)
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
                            Text(strings.biometricTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (biometricReady) {
                                    strings.biometricReadySub
                                } else {
                                    strings.biometricNotReadySub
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
                        Text(strings.batterySaverTitle, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = strings.batterySaverSub,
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
                    Text(strings.backupDataTitle, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { exportLauncher.launch("maya_backup.json") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.backupExportButton)
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.backupImportButton)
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
                    Text(strings.devicePermissionsTitle, style = MaterialTheme.typography.titleMedium)
                    PermissionStatusRow(strings.permMicLabel, micGranted)
                    PermissionStatusRow(strings.permCamLabel, camGranted)
                    PermissionStatusRow(strings.permLocLabel, locGranted)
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
                        Text(strings.grantPermissionsButton)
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
    val strings = LocalMayaStrings.current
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
                    text = if (granted) strings.setupEnabledBadge else strings.setupPendingBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) mayaColors.successAccent else mayaColors.warningAccent
                )
            }
        }
    }
}
