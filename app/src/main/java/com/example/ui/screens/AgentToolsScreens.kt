package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upload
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.SubAgentRole
import com.example.service.MayaNotificationListenerService
import com.example.ui.components.MayaGlowCard
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaRose
import com.example.ui.theme.MayaViolet
import com.example.viewmodel.MayaViewModel

@Composable
fun SubAgentsScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val strings = LocalMayaStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val toolState by viewModel.toolUiState.collectAsStateWithLifecycle()
    var taskPrompt by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(strings.subAgentsTitle, onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SubAgentRole.entries) { role ->
                        FilterChip(
                            selected = settings.activeSubAgent == role,
                            onClick = { viewModel.setActiveSubAgent(role) },
                            label = { Text(role.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = taskPrompt,
                    onValueChange = { taskPrompt = it },
                    label = { Text("Task for ${settings.activeSubAgent.name} sub-agent") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("subagent_prompt_input")
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        viewModel.runToolPrompt("[Active Sub-Agent: ${settings.activeSubAgent.name}] $taskPrompt")
                    },
                    enabled = taskPrompt.isNotBlank() && !toolState.isLoading,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("subagent_run_button")
                ) {
                    if (toolState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Run Specialist Agent")
                    }
                }
            }

            if (!toolState.error.isNullOrBlank()) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                        Text(toolState.error.orEmpty(), modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }

            if (toolState.output.isNotBlank()) {
                item {
                    MayaGlowCard(accentColor = MayaRose) {
                        Text(toolState.output, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun BackupRestoreScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val strings = LocalMayaStrings.current
    val clipboard = LocalClipboardManager.current
    var jsonText by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(strings.backupExportTitle, onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            jsonText = viewModel.exportBackupJson()
                            statusMsg = "Exported backup JSON."
                        },
                        modifier = Modifier.weight(1f).testTag("backup_export_button")
                    ) {
                        Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export")
                    }
                    Button(
                        onClick = {
                            val ok = viewModel.importBackupJson(jsonText)
                            statusMsg = if (ok) "Backup imported into Maya cloud memories!" else "Invalid backup JSON."
                        },
                        enabled = jsonText.isNotBlank(),
                        modifier = Modifier.weight(1f).testTag("backup_import_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import")
                    }
                }
            }

            if (statusMsg.isNotBlank()) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(statusMsg, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = jsonText,
                    onValueChange = { jsonText = it },
                    label = { Text("Backup JSON Payload") },
                    minLines = 10,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { clipboard.setText(AnnotatedString(jsonText)) },
                    enabled = jsonText.isNotBlank()
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy JSON")
                }
            }
        }
    }
}

@Composable
fun NotificationsReaderScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val strings = LocalMayaStrings.current
    val notifications by viewModel.capturedNotifications.collectAsStateWithLifecycle()
    val isConnected by MayaNotificationListenerService.isConnected.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader("Notifications Reader", onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MayaGlowCard(accentColor = if (isConnected) MayaCyan else MayaRose) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isConnected) "Notification Listener Active" else "Notification Access Not Enabled",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(onClick = { viewModel.phoneController.openSystemSettings("notifications") }) {
                            Text(strings.openAccessibility)
                        }
                    }
                }
            }

            if (notifications.isEmpty()) {
                item {
                    MayaGlowCard {
                        Text(
                            text = "No captured notifications yet. Incoming WhatsApp, SMS, or app alerts will appear here so Maya can read them aloud.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(notifications, key = { it.id }) { n ->
                    MayaGlowCard {
                        Text(n.appName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(n.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun GitHubConnectorScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val strings = LocalMayaStrings.current
    val repos by viewModel.githubRepos.collectAsStateWithLifecycle()
    val toolState by viewModel.toolUiState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("kotlin jetpack compose") }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(strings.githubConnectorTitle, onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search GitHub repositories...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("github_search_input")
                    )
                    Button(
                        onClick = { viewModel.searchGitHub(query) },
                        enabled = query.isNotBlank() && !toolState.isLoading,
                        modifier = Modifier.height(52.dp).testTag("github_search_button")
                    ) {
                        if (toolState.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Search, contentDescription = "Search")
                        }
                    }
                }
            }

            if (!toolState.error.isNullOrBlank()) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                        Text(toolState.error.orEmpty(), modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }

            items(repos, key = { it.fullName }) { repo ->
                MayaGlowCard(accentColor = MayaViolet) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(repo.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (repo.description.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(repo.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("★ ${repo.stars}", style = MaterialTheme.typography.labelSmall, color = MayaCyan)
                        }
                        IconButton(
                            onClick = {
                                if (repo.htmlUrl.isNotBlank()) {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repo.htmlUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }
                        ) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = "Open repo")
                        }
                    }
                }
            }
        }
    }
}
