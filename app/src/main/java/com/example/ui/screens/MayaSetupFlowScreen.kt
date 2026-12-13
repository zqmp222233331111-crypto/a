package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppLanguage
import com.example.model.UserGender
import com.example.model.VoiceCatalog
import com.example.ui.components.MayaGlowCard
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.theme.MayaRose
import com.example.viewmodel.MayaViewModel

@Composable
fun MayaSetupFlowScreen(
    viewModel: MayaViewModel,
    onComplete: () -> Unit
) {
    val strings = LocalMayaStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf(settings.userName) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = MayaSetupDefaults.greetingSample(settings.language, name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        item {
            MayaGlowCard(accentColor = MayaRose) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.yourNameHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { viewModel.setLanguage(lang) },
                            label = { Text(lang.displayName) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    VoiceCatalog.cuteFemaleVoices.take(4).forEach { voice ->
                        FilterChip(
                            selected = settings.voiceId == voice.id,
                            onClick = {
                                viewModel.selectVoice(voice.id)
                                viewModel.previewVoice(voice.id)
                            },
                            label = { Text(voice.localizedName(settings.language)) }
                        )
                    }
                }
            }
        }
        item {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        viewModel.updatePersonalProfile(name, UserGender.OTHER, "")
                    }
                    viewModel.completeSetup()
                    onComplete()
                },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("complete_setup_button")
            ) {
                Text(strings.save)
            }
        }
    }
}
