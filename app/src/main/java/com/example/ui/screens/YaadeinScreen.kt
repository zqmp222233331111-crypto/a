package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.MayaGlowCard
import com.example.ui.i18n.LocalMayaStrings
import com.example.viewmodel.MayaViewModel

@Composable
fun YaadeinScreen(viewModel: MayaViewModel) {
    val strings = LocalMayaStrings.current
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val journals by viewModel.journals.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val skills by viewModel.skills.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var titleInput by remember { mutableStateOf("") }
    var detailInput by remember { mutableStateOf("") }

    val tabs = listOf(strings.memoriesTitle, strings.journalsTitle, strings.rulesTitle, strings.playbooksTitle)

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Filled.Add, contentDescription = strings.addMemory)
            }
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad)) {
            ScrollableTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label) }
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    0 -> items(memories, key = { it.id.ifBlank { it.title } }) { mem ->
                        MayaGlowCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mem.title, style = MaterialTheme.typography.titleMedium)
                                    Text(mem.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (mem.id.isNotBlank()) {
                                    IconButton(onClick = { viewModel.deleteMemory(mem.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = strings.delete)
                                    }
                                }
                            }
                        }
                    }
                    1 -> items(journals, key = { it.id.ifBlank { it.title } }) { j ->
                        MayaGlowCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(j.title, style = MaterialTheme.typography.titleMedium)
                                    Text(j.content, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (j.id.isNotBlank()) {
                                    IconButton(onClick = { viewModel.deleteJournal(j.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = strings.delete)
                                    }
                                }
                            }
                        }
                    }
                    2 -> items(rules, key = { it.id.ifBlank { it.title } }) { r ->
                        MayaGlowCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(r.title, style = MaterialTheme.typography.titleMedium)
                                    Text("${r.triggerPhrase} -> ${r.actionSummary}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (r.id.isNotBlank()) {
                                    IconButton(onClick = { viewModel.deleteRule(r.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = strings.delete)
                                    }
                                }
                            }
                        }
                    }
                    3 -> items(skills, key = { it.id.ifBlank { it.title } }) { sk ->
                        MayaGlowCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sk.title, style = MaterialTheme.typography.titleMedium)
                                    Text(sk.instruction, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (sk.id.isNotBlank()) {
                                    Switch(
                                        checked = sk.enabled,
                                        onCheckedChange = { viewModel.toggleSkill(sk.id, it) }
                                    )
                                    IconButton(onClick = { viewModel.deleteSkill(sk.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = strings.delete)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(tabs[selectedTab]) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text(strings.titleHint) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = detailInput,
                        onValueChange = { detailInput = it },
                        label = { Text(strings.detailHint) },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (selectedTab) {
                            0 -> viewModel.addMemory(titleInput, detailInput, "personal")
                            1 -> viewModel.addJournal(titleInput, detailInput, "warm")
                            2 -> viewModel.addRule(titleInput, "when requested", detailInput)
                            3 -> viewModel.addSkill(titleInput, "Custom", detailInput)
                        }
                        titleInput = ""
                        detailInput = ""
                        showAddDialog = false
                    },
                    enabled = titleInput.isNotBlank() || detailInput.isNotBlank()
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}
