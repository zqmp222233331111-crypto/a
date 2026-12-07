package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.remote.JournalDoc
import com.example.data.remote.RuleDoc
import com.example.model.UserSettings
import com.example.ui.components.FirebaseAiNoticeBanner
import com.example.ui.components.FrostedCard
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.ToolUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalScreen(
    entries: List<JournalDoc>,
    onAddEntry: (String, String, String, String, String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalMayaStrings.current
    val moods = listOf(
        Triple(strings.moodRomantic, "💖", strings.moodRomantic),
        Triple(strings.moodHappy, "😊", strings.moodHappy),
        Triple(strings.moodCalm, "🌿", strings.moodCalm),
        Triple(strings.moodFocused, "⚡", strings.moodFocused),
        Triple(strings.moodLow, "🌧️", strings.moodLow)
    )
    var selectedMoodIndex by remember { mutableStateOf(0) }
    val selectedMood = moods[selectedMoodIndex.coerceIn(moods.indices)]
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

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
                    Text(strings.journalScreenTitle, style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        moods.forEachIndexed { idx, mood ->
                            FilterChip(
                                selected = selectedMoodIndex == idx,
                                onClick = { selectedMoodIndex = idx },
                                label = { Text("${mood.second} ${mood.first}") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(strings.journalTitleLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text(strings.journalNoteLabel) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onAddEntry(
                                title,
                                content.ifBlank { selectedMood.first },
                                selectedMood.first,
                                selectedMood.second,
                                selectedMood.third
                            )
                            title = ""
                            content = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_journal_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.save)
                    }
                }
            }

            entries.forEach { entry ->
                FrostedCard(cornerRadius = 18.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(entry.moodEmoji, style = MaterialTheme.typography.headlineSmall)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${entry.moodLabel} • ${entry.moodSubtext}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(entry.content, style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(onClick = { onDeleteEntry(entry.id) }) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = strings.delete,
                                tint = MaterialTheme.colorScheme.error
                            )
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
fun CodingStudioScreen(
    settings: UserSettings,
    codingState: ToolUiState,
    onGenerateCode: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalMayaStrings.current
    var selectedLanguage by remember { mutableStateOf("HTML") }
    var prompt by remember { mutableStateOf("") }
    var showPreview by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.img_coding_banner_1796470730430),
                contentDescription = strings.codingTitle,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(22.dp)),
                contentScale = ContentScale.Crop
            )

            FirebaseAiNoticeBanner(compact = true)

            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.codingTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("HTML", "Kotlin", "Python", "JavaScript").forEach { lang ->
                            FilterChip(
                                selected = selectedLanguage == lang,
                                onClick = { selectedLanguage = lang },
                                label = { Text(lang) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text(strings.codingPromptPlaceholder) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onGenerateCode(prompt.ifBlank { strings.codingPromptPlaceholder }, selectedLanguage) },
                        enabled = codingState !is ToolUiState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_code_button")
                    ) {
                        Text(strings.codingGenerateButton)
                    }
                }
            }

            val outputText = when (codingState) {
                is ToolUiState.Streaming -> codingState.text
                is ToolUiState.Success -> codingState.text
                else -> null
            }

            if (codingState is ToolUiState.Loading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.codingGenerating)
                }
            }

            if (outputText != null) {
                if (selectedLanguage == "HTML" && outputText.contains("<html", ignoreCase = true)) {
                    OutlinedButton(
                        onClick = { showPreview = !showPreview },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (showPreview) strings.codingShowCode else strings.codingLivePreviewTitle)
                    }
                }

                if (showPreview) {
                    val html = outputText.substringAfter("```HTML\n").substringAfter("```html\n").substringBefore("\n```")
                    FrostedCard(cornerRadius = 20.dp) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    this.settings.javaScriptEnabled = false
                                    loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                                }
                            },
                            update = { view ->
                                view.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                        )
                    }
                } else {
                    FrostedCard(cornerRadius = 20.dp) {
                        Text(
                            text = outputText,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamesScreen(
    settings: UserSettings,
    gameState: ToolUiState,
    onPlayMove: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalMayaStrings.current
    val games = listOf(strings.gameRiddleTitle, strings.gameWordTitle, strings.gameMemoryTitle)
    var selectedGameIndex by remember { mutableStateOf(0) }
    val activeGame = games[selectedGameIndex.coerceIn(games.indices)]
    var moveInput by remember { mutableStateOf("") }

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
            FirebaseAiNoticeBanner(compact = true)

            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SportsEsports, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.gamesTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = strings.gamesHeaderSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        games.forEachIndexed { idx, game ->
                            FilterChip(
                                selected = selectedGameIndex == idx,
                                onClick = { selectedGameIndex = idx },
                                label = { Text(game) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = moveInput,
                        onValueChange = { moveInput = it },
                        label = { Text(strings.gameYourMoveLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onPlayMove(activeGame, moveInput.ifBlank { strings.gameDefaultStartMove })
                            moveInput = ""
                        },
                        enabled = gameState !is ToolUiState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("play_game_button")
                    ) {
                        Text(strings.gameSendMoveButton)
                    }
                }
            }

            when (gameState) {
                is ToolUiState.Streaming -> FrostedCard(cornerRadius = 20.dp) {
                    Text(gameState.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                }
                is ToolUiState.Success -> FrostedCard(cornerRadius = 20.dp) {
                    Text(gameState.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                }
                is ToolUiState.Loading -> CircularProgressIndicator()
                is ToolUiState.Error -> Text(gameState.message, color = MaterialTheme.colorScheme.error)
                ToolUiState.Idle -> Unit
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun BrowserHelperScreen(
    modifier: Modifier = Modifier
) {
    val strings = LocalMayaStrings.current
    var urlInput by remember { mutableStateOf("https://en.wikipedia.org") }
    var activeUrl by remember { mutableStateOf("https://en.wikipedia.org") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                leadingIcon = { Icon(Icons.Default.Public, contentDescription = null) },
                placeholder = { Text(strings.browserSearchLabel) },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val trimmed = urlInput.trim()
                    activeUrl = when {
                        trimmed.startsWith("https://") -> trimmed
                        trimmed.startsWith("http://") -> trimmed.replaceFirst("http://", "https://")
                        trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
                        else -> "https://duckduckgo.com/?q=${Uri.encode(trimmed)}"
                    }
                }
            ) {
                Text(strings.browserGoButton)
            }
        }

        FrostedCard(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            cornerRadius = 20.dp
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewClient = WebViewClient()
                        settings.javaScriptEnabled = true
                        loadUrl(activeUrl)
                    }
                },
                update = { view ->
                    if (view.url != activeUrl) {
                        view.loadUrl(activeUrl)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
fun RulesScreen(
    rules: List<RuleDoc>,
    onAddRule: (String) -> Unit,
    onToggleRule: (RuleDoc) -> Unit,
    onDeleteRule: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalMayaStrings.current
    var newRule by remember { mutableStateOf("") }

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
                    Text(strings.rulesTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = strings.rulesBannerText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newRule,
                        onValueChange = { newRule = it },
                        label = { Text(strings.rulesTextLabel) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onAddRule(newRule)
                            newRule = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_rule_button")
                    ) {
                        Text(strings.rulesAddDialogTitle)
                    }
                }
            }

            rules.forEach { rule ->
                FrostedCard(cornerRadius = 18.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Switch(checked = rule.enabled, onCheckedChange = { onToggleRule(rule) })
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = rule.ruleText,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDeleteRule(rule.id) }) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = strings.delete,
                                tint = MaterialTheme.colorScheme.error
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
fun QuickActionsScreen(
    settings: UserSettings,
    onOpenMusicIntent: (String) -> Intent,
    modifier: Modifier = Modifier
) {
    val strings = LocalMayaStrings.current
    val context = LocalContext.current
    var songQuery by remember(settings.favoriteSong) { mutableStateOf(settings.favoriteSong) }
    var dialNumber by remember { mutableStateOf("") }
    var smsPhone by remember { mutableStateOf("") }
    var smsBody by remember { mutableStateOf("") }
    var emailTo by remember { mutableStateOf("") }
    var emailSubject by remember { mutableStateOf("") }
    var emailBody by remember { mutableStateOf("") }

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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${strings.quickActionMusic} (${settings.musicApp.label})", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = songQuery,
                        onValueChange = { songQuery = it },
                        label = { Text(strings.quickMusicSongLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { runCatching { context.startActivity(onOpenMusicIntent(songQuery)) } },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.quickMusicPlay)
                    }
                }
            }

            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Call, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.phoneCallBtn, style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = dialNumber,
                        onValueChange = { dialNumber = it },
                        label = { Text(strings.phoneNumberLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dialNumber")))
                            }
                        },
                        enabled = dialNumber.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.phoneCallBtn)
                    }
                }
            }

            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Sms, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.phoneSmsBtn, style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = smsPhone,
                        onValueChange = { smsPhone = it },
                        label = { Text(strings.phoneNumberLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = smsBody,
                        onValueChange = { smsBody = it },
                        label = { Text(strings.phoneSmsTextLabel) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(smsPhone)}")).apply {
                                putExtra("sms_body", smsBody)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        enabled = smsBody.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.phoneSmsBtn)
                    }
                }
            }

            FrostedCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.aiEmailTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = emailTo,
                        onValueChange = { emailTo = it },
                        label = { Text(strings.aiEmailToLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = emailSubject,
                        onValueChange = { emailSubject = it },
                        label = { Text(strings.aiEmailTopicLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = emailBody,
                        onValueChange = { emailBody = it },
                        label = { Text(strings.aiEmailDetailsLabel) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(emailTo)}")).apply {
                                putExtra(Intent.EXTRA_SUBJECT, emailSubject)
                                putExtra(Intent.EXTRA_TEXT, emailBody)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        enabled = emailTo.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.aiEmailOpenAppBtn)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
