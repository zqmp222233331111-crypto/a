package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.connectors.GitHubRepoSummary
import com.example.data.remote.SkillDoc
import com.example.model.BuiltInPlaybooks
import com.example.model.SkillPlaybook
import com.example.model.SubAgentRole
import com.example.model.UserSettings
import com.example.ui.components.FrostedCard
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.i18n.MayaStrings
import com.example.ui.theme.LocalMayaColors
import com.example.viewmodel.ToolUiState

private fun localizedPlaybook(playbook: SkillPlaybook, strings: MayaStrings): Triple<String, String, String> {
    val isBn = strings.navHome == "হোম"
    val isHi = strings.navHome == "होम"
    return when (playbook.id) {
        "morning_briefing" -> when {
            isBn -> Triple("সকালের ব্রিফিং", "দৈনন্দিন", "আবহাওয়া সারাংশ, দিনের ৩টি মূল কাজ ও রিমাইন্ডার।")
            isHi -> Triple("सुबह की ब्रीफिंग", "दैनिक", "मौसम सारांश, दिन के ३ मुख्य काम और रिमाइंडर।")
            else -> Triple(playbook.title, playbook.category, playbook.description)
        }
        "smart_email_writer" -> when {
            isBn -> Triple("স্মার্ট ইমেইল লেখক", "যোগাযোগ", "বিষয় ও মূল কথা সহ সুন্দর ইমেইল লিখে দেয়।")
            isHi -> Triple("स्मार्ट ईमेल लेखक", "संचार", "विषय और मुख्य संदेश के साथ साफ़ ईमेल लिखता है।")
            else -> Triple(playbook.title, playbook.category, playbook.description)
        }
        "code_bug_hunter" -> when {
            isBn -> Triple("কোড ও বাগ পর্যালোচনা", "কোডিং", "কোডের ভুল খুঁজে ঠিক করে ও পরিচ্ছন্ন সমাধান দেয়।")
            isHi -> Triple("कोड और बग समीक्षा", "कोडिंग", "कोड की समस्या ढूँढकर साफ़ समाधान देता है।")
            else -> Triple(playbook.title, playbook.category, playbook.description)
        }
        "exam_flashcards" -> when {
            isBn -> Triple("পরীক্ষার ফ্ল্যাশকার্ড", "পড়াশোনা", "যেকোনো অধ্যায় বা বিষয় থেকে ৫টি দ্রুত প্রশ্নোত্তর।")
            isHi -> Triple("परीक्षा फ्लैशकार्ड", "पढ़ाई", "किसी भी विषय से ५ त्वरित प्रश्नोत्तर तैयार करता है।")
            else -> Triple(playbook.title, playbook.category, playbook.description)
        }
        else -> Triple(playbook.title, playbook.category, playbook.description)
    }
}

private fun localizedPanelLabel(panelId: String, strings: MayaStrings): String {
    val isBn = strings.navHome == "হোম"
    val isHi = strings.navHome == "होम"
    return when (panelId) {
        "internet" -> when { isBn -> "ইন্টারনেট"; isHi -> "इंटरनेट"; else -> "Internet" }
        "volume" -> when { isBn -> "ভলিউম"; isHi -> "आवाज़"; else -> "Volume" }
        "bluetooth" -> when { isBn -> "ব্লুটুথ"; isHi -> "ब्लूटूथ"; else -> "Bluetooth" }
        "display" -> when { isBn -> "ডিসপ্লে"; isHi -> "डिस्प्ले"; else -> "Display" }
        else -> panelId
    }
}

@Composable
fun SkillsScreen(
    customSkills: List<SkillDoc>,
    toolOutputState: ToolUiState,
    onRunPlaybook: (String, String, String) -> Unit,
    onAddCustomSkill: (String, String, String, String) -> Unit,
    onDeleteCustomSkill: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalMayaStrings.current
    var topicInput by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FrostedCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.skillsTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = strings.skillsBuiltInHeader,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.testTag("add_custom_skill_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.skillsAddButton)
                        }
                    }

                    OutlinedTextField(
                        value = topicInput,
                        onValueChange = { topicInput = it },
                        label = { Text(strings.runTaskTopicLabel) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (toolOutputState !is ToolUiState.Idle) {
                ToolResultOutputCard(state = toolOutputState, title = strings.skillsTitle)
            }

            Text(strings.skillsBuiltInHeader, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            BuiltInPlaybooks.defaults.forEach { playbook ->
                val (pTitle, pCat, pDesc) = localizedPlaybook(playbook, strings)
                FrostedCard(cornerRadius = 18.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "$pCat • $pDesc",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onRunPlaybook(pTitle, playbook.promptTemplate, topicInput) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = strings.skillsRunButton, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            Text(strings.skillsMyCloudHeader, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            if (customSkills.isEmpty()) {
                FrostedCard(cornerRadius = 18.dp) {
                    Text(
                        text = strings.skillsEmptyHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                customSkills.forEach { skill ->
                    FrostedCard(cornerRadius = 18.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(skill.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${skill.category} • ${skill.description.ifBlank { skill.promptTemplate.take(70) }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onRunPlaybook(skill.title, skill.promptTemplate, topicInput) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = strings.skillsRunButton, tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = { onDeleteCustomSkill(skill.id) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var promptTemplate by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(strings.skillsDialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(strings.skillsNameLabel) }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(strings.skillsCategoryLabel) }, singleLine = true)
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text(strings.skillsDescLabel) })
                    OutlinedTextField(value = promptTemplate, onValueChange = { promptTemplate = it }, label = { Text(strings.skillsPromptLabel) }, minLines = 2)
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank() && promptTemplate.isNotBlank(),
                    onClick = {
                        onAddCustomSkill(title, category.ifBlank { strings.skillsCategoryLabel }, description, promptTemplate)
                        showCreateDialog = false
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
fun SubAgentsScreen(
    settings: UserSettings,
    toolOutputState: ToolUiState,
    onSelectSubAgent: (SubAgentRole) -> Unit,
    onRunTaskWithAgent: (SubAgentRole, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalMayaStrings.current
    val activeRole = SubAgentRole.fromId(settings.activeSubAgentId)
    val activeRoleTitle = strings.subAgentTitle(activeRole)
    var quickPrompt by remember { mutableStateOf("") }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FrostedCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.subAgentsTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "${strings.activeBadge}: $activeRoleTitle • ${strings.subAgentsSub(settings.assistantName)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = quickPrompt,
                        onValueChange = { quickPrompt = it },
                        label = { Text(strings.runTaskTopicLabel) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = quickPrompt.isNotBlank(),
                        onClick = { onRunTaskWithAgent(activeRole, quickPrompt) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.skillsRunButton)
                    }
                }
            }

            if (toolOutputState !is ToolUiState.Idle) {
                ToolResultOutputCard(state = toolOutputState, title = activeRoleTitle, assistantName = settings.assistantName)
            }

            SubAgentRole.entries.forEach { role ->
                val selected = role == activeRole
                FrostedCard(
                    cornerRadius = 18.dp,
                    borderColor = if (selected) MaterialTheme.colorScheme.primary else LocalMayaColors.current.cardBorder,
                    onClick = { onSelectSubAgent(role) },
                    modifier = Modifier.testTag("sub_agent_${role.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.subAgentTitle(role), style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = strings.subAgentSubtitle(role),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Icon(Icons.Default.CheckCircle, contentDescription = strings.activeBadge, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun ConnectorsScreen(
    githubRepos: List<GitHubRepoSummary>,
    isFetchingRepos: Boolean,
    toolOutputState: ToolUiState,
    onFetchGitHubRepos: (String, String) -> Unit,
    onAnalyzeRepoWithMaya: (GitHubRepoSummary) -> Unit,
    onSendTelegramBot: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalMayaStrings.current
    val context = LocalContext.current
    var ghUser by remember { mutableStateOf("") }
    var ghToken by remember { mutableStateOf("") }

    var tgToken by remember { mutableStateOf("") }
    var tgChatId by remember { mutableStateOf("") }
    var tgMessage by remember { mutableStateOf("") }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FrostedCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.connectorsGithubTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = ghUser,
                        onValueChange = { ghUser = it },
                        label = { Text(strings.connectorsGithubUserLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ghToken,
                        onValueChange = { ghToken = it },
                        label = { Text(strings.connectorsGithubTokenLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onFetchGitHubRepos(ghUser, ghToken) },
                        enabled = ghUser.isNotBlank() && !isFetchingRepos,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isFetchingRepos) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text(strings.connectorsGithubFetchBtn)
                        }
                    }
                }
            }

            if (toolOutputState !is ToolUiState.Idle) {
                ToolResultOutputCard(state = toolOutputState, title = strings.connectorsGithubTitle)
            }

            githubRepos.forEach { repo ->
                FrostedCard(cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(repo.name, style = MaterialTheme.typography.titleSmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("${repo.stars} • ${repo.language}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (repo.description.isNotBlank()) {
                            Text(repo.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repo.htmlUrl)))
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(strings.openGithubLabel) }
                            Button(
                                onClick = { onAnalyzeRepoWithMaya(repo) },
                                modifier = Modifier.weight(1f)
                            ) { Text(strings.askAssistantLabel("AI")) }
                        }
                    }
                }
            }

            FrostedCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.connectorsTelegramTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = tgToken,
                        onValueChange = { tgToken = it },
                        label = { Text(strings.connectorsBotTokenLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tgChatId,
                        onValueChange = { tgChatId = it },
                        label = { Text(strings.connectorsChatIdLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tgMessage,
                        onValueChange = { tgMessage = it },
                        label = { Text(strings.connectorsMessageLabel) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSendTelegramBot(tgToken, tgChatId, tgMessage) },
                            enabled = tgToken.isNotBlank() && tgChatId.isNotBlank() && tgMessage.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) { Text(strings.connectorsSendBtn) }
                        OutlinedButton(
                            onClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, tgMessage.ifBlank { strings.homeBannerReady })
                                }
                                context.startActivity(Intent.createChooser(share, strings.shareLabel))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.shareLabel)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun AiEmailScreen(
    emailDraftState: ToolUiState,
    onDraftEmail: (String, String) -> Unit,
    onOpenEmailApp: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalMayaStrings.current
    var toEmail by remember { mutableStateOf("") }
    var subjectHint by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FrostedCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.aiEmailTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = toEmail,
                        onValueChange = { toEmail = it },
                        label = { Text(strings.aiEmailToLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subjectHint,
                        onValueChange = { subjectHint = it },
                        label = { Text(strings.aiEmailTopicLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text(strings.aiEmailDetailsLabel) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onDraftEmail(subjectHint, details) },
                        enabled = details.isNotBlank() || subjectHint.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.aiEmailDraftBtn)
                    }
                }
            }

            if (emailDraftState !is ToolUiState.Idle) {
                ToolResultOutputCard(state = emailDraftState, title = strings.aiEmailTitle)
            }

            val draftText = when (emailDraftState) {
                is ToolUiState.Success -> emailDraftState.text
                is ToolUiState.Streaming -> emailDraftState.text
                else -> ""
            }
            if (draftText.isNotBlank()) {
                Button(
                    onClick = {
                        val lines = draftText.lines()
                        val firstSubject = lines.firstOrNull { it.startsWith("Subject:", ignoreCase = true) }
                        val parsedSubject = firstSubject?.substringAfter(":")?.trim().orEmpty().ifBlank { subjectHint }
                        val parsedBody = if (firstSubject != null) {
                            lines.dropWhile { !it.startsWith("Subject:", ignoreCase = true) }.drop(1).joinToString("\n").trim()
                        } else {
                            draftText
                        }
                        onOpenEmailApp(toEmail, parsedSubject, parsedBody)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.aiEmailOpenAppBtn)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhoneControlScreen(
    settings: UserSettings,
    onToggleFlashlight: (Boolean) -> Unit,
    onSetAlarm: (Int, Int, String) -> Unit,
    onSetTimer: (Int, String) -> Unit,
    onMakePhoneCall: (String) -> Unit,
    onSendSms: (String, String) -> Unit,
    onOpenApp: (String) -> Unit,
    onOpenPanel: (String) -> Unit,
    onPlayMusic: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalMayaStrings.current
    val context = LocalContext.current
    var torchOn by remember { mutableStateOf(false) }
    var alarmHour by remember { mutableStateOf("07") }
    var alarmMinute by remember { mutableStateOf("30") }
    var alarmLabel by remember(strings.phoneWakeUpDefaultLabel) { mutableStateOf(strings.phoneWakeUpDefaultLabel) }
    var phoneInput by remember { mutableStateOf(settings.phoneNumber) }
    var smsBody by remember { mutableStateOf("") }
    var musicQuery by remember { mutableStateOf(settings.favoriteSong) }

    val isBn = strings.navHome == "হোম"
    val isHi = strings.navHome == "होम"
    val wifiLabel = when { isBn -> "ওয়াই-ফাই"; isHi -> "वाई-फाई"; else -> "Wi-Fi" }
    val min1Label = when { isBn -> "১ মিনিট"; isHi -> "१ मिनट"; else -> "1 Min" }
    val min5Label = when { isBn -> "৫ মিনিট"; isHi -> "५ मिनट"; else -> "5 Min" }
    val min15Label = when { isBn -> "১৫ মিনিট"; isHi -> "१५ मिनट"; else -> "15 Min" }

    val callPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onMakePhoneCall(phoneInput)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FrostedCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.phonePanelsTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                torchOn = !torchOn
                                onToggleFlashlight(torchOn)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("phone_flashlight_button")
                        ) {
                            Icon(if (torchOn) Icons.Default.FlashlightOff else Icons.Default.FlashlightOn, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (torchOn) strings.phoneFlashOff else strings.phoneFlashOn)
                        }
                        OutlinedButton(
                            onClick = { onOpenPanel("wifi") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Wifi, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(wifiLabel)
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("internet", "volume", "bluetooth", "display").forEach { panelId ->
                            FilterChip(
                                selected = false,
                                onClick = { onOpenPanel(panelId) },
                                label = { Text(localizedPanelLabel(panelId, strings)) }
                            )
                        }
                    }
                }
            }

            FrostedCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.phoneAlarmTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = alarmHour,
                            onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) alarmHour = it },
                            label = { Text(strings.phoneHourLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = alarmMinute,
                            onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) alarmMinute = it },
                            label = { Text(strings.phoneMinuteLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = alarmLabel,
                            onValueChange = { alarmLabel = it },
                            label = { Text(strings.journalTitleLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                    Button(
                        onClick = {
                            onSetAlarm(alarmHour.toIntOrNull() ?: 7, alarmMinute.toIntOrNull() ?: 30, alarmLabel)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(strings.phoneSetAlarmBtn) }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onSetTimer(60, min1Label) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(min1Label)
                        }
                        OutlinedButton(onClick = { onSetTimer(300, min5Label) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(min5Label)
                        }
                        OutlinedButton(onClick = { onSetTimer(900, min15Label) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(min15Label)
                        }
                    }
                }
            }

            FrostedCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.phoneCallSmsTitle, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text(strings.phoneNumberLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = smsBody,
                        onValueChange = { smsBody = it },
                        label = { Text(strings.phoneSmsTextLabel) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = phoneInput.isNotBlank(),
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CALL_PHONE
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) onMakePhoneCall(phoneInput)
                                else callPermLauncher.launch(Manifest.permission.CALL_PHONE)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.phoneCallBtn)
                        }
                        OutlinedButton(
                            enabled = phoneInput.isNotBlank(),
                            onClick = { onSendSms(phoneInput, smsBody) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.phoneSmsBtn)
                        }
                    }
                }
            }

            FrostedCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.phoneOpenAppsMusicTitle, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = musicQuery,
                            onValueChange = { musicQuery = it },
                            label = { Text(settings.musicApp.label) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { onPlayMusic(musicQuery) }) { Text(strings.quickMusicPlay) }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("WhatsApp", "YouTube", "YT Music", "Spotify", "Chrome", "Maps", "Camera", "Gmail", "Clock").forEach { appName ->
                            FilterChip(
                                selected = false,
                                onClick = { onOpenApp(appName) },
                                label = { Text(appName) }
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
private fun ToolResultOutputCard(
    state: ToolUiState,
    title: String,
    assistantName: String = "Maya"
) {
    val strings = LocalMayaStrings.current
    FrostedCard(cornerRadius = 20.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            when (state) {
                ToolUiState.Idle -> Unit
                ToolUiState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.assistantWorking(assistantName), style = MaterialTheme.typography.bodySmall)
                    }
                }
                is ToolUiState.Streaming -> Text(state.text, style = MaterialTheme.typography.bodyMedium)
                is ToolUiState.Success -> Text(state.text, style = MaterialTheme.typography.bodyMedium)
                is ToolUiState.Error -> Text(state.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
