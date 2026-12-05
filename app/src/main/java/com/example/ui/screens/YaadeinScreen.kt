package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.MemoryDoc
import com.example.model.BuiltInTasks
import com.example.model.LearnedTask
import com.example.model.UserSettings
import com.example.ui.components.FrostedCard
import com.example.ui.theme.LocalMayaColors

@Composable
fun YaadeinScreen(
    settings: UserSettings,
    memories: List<MemoryDoc>,
    onToggleAutoMemory: (Boolean) -> Unit,
    onAddMemory: (String, String) -> Unit,
    onTogglePin: (MemoryDoc) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onRunTaskInChat: (String) -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onImportBackup: (android.net.Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val mayaColors = LocalMayaColors.current
    var showAddDialog by remember { mutableStateOf(false) }
    var newMemoryText by remember { mutableStateOf("") }
    var newMemoryCategory by remember { mutableStateOf("about_me") }
    var selectedTask by remember { mutableStateOf<LearnedTask?>(null) }
    var taskTopic by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBackup(uri)
    }

    val aboutMeItems = remember(memories) { memories.filter { it.category == "about_me" } }
    val otherMemories = remember(memories) { memories.filter { it.category != "about_me" } }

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
            // Mere baare me
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mere baare me",
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(
                    onClick = {
                        newMemoryCategory = "about_me"
                        showAddDialog = true
                    },
                    modifier = Modifier.testTag("add_about_me_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }

            if (aboutMeItems.isEmpty()) {
                FrostedCard(cornerRadius = 20.dp) {
                    Text(
                        text = "Abhi khaali hai. Apni details batao ya bio add karo — main yaad rakhungi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                aboutMeItems.forEach { item ->
                    MemoryCard(
                        item = item,
                        onTogglePin = { onTogglePin(item) },
                        onDelete = { onDeleteMemory(item.id) }
                    )
                }
            }

            // Sikhe hue tasks
            Text(
                text = "Sikhe hue tasks",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 4.dp)
            )

            BuiltInTasks.defaultTasks.forEach { task ->
                FrostedCard(
                    cornerRadius = 20.dp,
                    onClick = {
                        selectedTask = task
                        taskTopic = ""
                    },
                    modifier = Modifier.testTag("task_${task.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = task.stepsText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Chalao",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Chalao",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Auto-memory toggle + Privacy guarantee
            FrostedCard(cornerRadius = 20.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Baat ke baad khud yaad rakhe",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Har baat khatam hone par kaam ki baatein khud save karti hai",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.autoMemoryEnabled,
                            onCheckedChange = onToggleAutoMemory,
                            modifier = Modifier.testTag("auto_memory_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = mayaColors.successAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.privacy_memory_rule),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (otherMemories.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Saved Yaadein (${otherMemories.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(onClick = {
                        newMemoryCategory = "preference"
                        showAddDialog = true
                    }) {
                        Text("+ Add Note")
                    }
                }
                otherMemories.forEach { item ->
                    MemoryCard(
                        item = item,
                        onTogglePin = { onTogglePin(item) },
                        onDelete = { onDeleteMemory(item.id) }
                    )
                }
            }

            // Backup & Restore
            FrostedCard(cornerRadius = 20.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Backup & restore",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Apni yaadein, journal aur chats JSON file me export ya restore karo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { exportLauncher.launch("maya_backup.json") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("yaadein_export_button")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export")
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("yaadein_restore_button")
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(104.dp))
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Nayi Yaad Save Karo") },
            text = {
                OutlinedTextField(
                    value = newMemoryText,
                    onValueChange = { newMemoryText = it },
                    label = { Text("Apni baat, pasand ya routine likho") },
                    minLines = 2
                )
            },
            confirmButton = {
                Button(onClick = {
                    onAddMemory(newMemoryCategory, newMemoryText)
                    newMemoryText = ""
                    showAddDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }

    val activeTask = selectedTask
    if (activeTask != null) {
        AlertDialog(
            onDismissRequest = { selectedTask = null },
            title = { Text(activeTask.title) },
            text = {
                OutlinedTextField(
                    value = taskTopic,
                    onValueChange = { taskTopic = it },
                    label = { Text("Topic ya subject likho") },
                    singleLine = false
                )
            },
            confirmButton = {
                Button(onClick = {
                    val fullPrompt = activeTask.promptTemplate + taskTopic.ifBlank { "a creative everyday example" }
                    selectedTask = null
                    onRunTaskInChat(fullPrompt)
                }) {
                    Text("Chalao")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedTask = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MemoryCard(
    item: MemoryDoc,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    FrostedCard(cornerRadius = 18.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.content,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onTogglePin) {
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = "Pin memory",
                    tint = if (item.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete memory",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
