package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.RecordedSample
import com.example.data.ai.VoiceStudioRepository
import com.example.model.CustomVoiceRecord
import com.example.model.DialogueSpeakerRole
import com.example.model.DialogueTurn
import com.example.model.StudioVoiceOption
import com.example.model.VoiceEmotionPreset
import com.example.model.VoiceGenderTag
import com.example.ui.components.FrostedCard
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.theme.LocalMayaColors
import java.util.UUID

@Composable
private fun StudioCard(
    content: @Composable () -> Unit
) {
    FrostedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            content()
        }
    }
}

@Composable
internal fun StudioAudioResultCard(
    wavBytes: ByteArray,
    title: String,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit
) {
    val strings = LocalMayaStrings.current
    val durationSec = remember(wavBytes) { VoiceStudioRepository.estimateWavDurationSeconds(wavBytes) }

    StudioCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = strings.voiceStudioReadyTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${title.ifBlank { "Maya" }} • ${durationSec}s WAV",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onShare,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("voice_studio_share_btn")
            ) {
                Icon(Icons.Default.Share, contentDescription = strings.voiceStudioShareBtn)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onTogglePlay,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("voice_studio_play_btn")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isPlaying) strings.voiceStudioStopBtn else strings.voiceStudioPlayBtn)
            }

            OutlinedButton(
                onClick = onDownload,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("voice_studio_download_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.voiceStudioDownloadBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EmotionSelectorRow(
    selected: VoiceEmotionPreset,
    onSelect: (VoiceEmotionPreset) -> Unit
) {
    val strings = LocalMayaStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = strings.voiceStudioEmotionLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VoiceEmotionPreset.entries.forEach { preset ->
                FilterChip(
                    selected = selected == preset,
                    onClick = { onSelect(preset) },
                    label = { Text(strings.voiceStudioEmotionLabelFor(preset)) }
                )
            }
        }
    }
}

@Composable
internal fun SingleVoiceTabPanel(
    allVoices: List<StudioVoiceOption>,
    selectedVoice: StudioVoiceOption,
    selectedEmotion: VoiceEmotionPreset,
    scriptText: String,
    isGenerating: Boolean,
    onSelectVoice: (StudioVoiceOption) -> Unit,
    onSelectEmotion: (VoiceEmotionPreset) -> Unit,
    onChangeScript: (String) -> Unit,
    onGenerate: () -> Unit
) {
    val strings = LocalMayaStrings.current
    val mayaColors = LocalMayaColors.current
    var genderFilter by remember { mutableStateOf<VoiceGenderTag?>(null) }

    val filteredVoices = remember(allVoices, genderFilter) {
        if (genderFilter == null) allVoices else allVoices.filter { it.gender == genderFilter }
    }

    StudioCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = genderFilter == null,
                onClick = { genderFilter = null },
                label = { Text(strings.voiceStudioGenderAll) }
            )
            FilterChip(
                selected = genderFilter == VoiceGenderTag.FEMALE,
                onClick = { genderFilter = VoiceGenderTag.FEMALE },
                label = { Text(strings.voiceStudioGenderGirl) }
            )
            FilterChip(
                selected = genderFilter == VoiceGenderTag.MALE,
                onClick = { genderFilter = VoiceGenderTag.MALE },
                label = { Text(strings.voiceStudioGenderBoy) }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = strings.voiceStudioPrebuiltHeader,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(filteredVoices, key = { "${it.isCustom}_${it.id}" }) { voice ->
                val active = voice.id == selectedVoice.id && voice.isCustom == selectedVoice.isCustom
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (active) MaterialTheme.colorScheme.primaryContainer else mayaColors.cardSurface,
                    border = BorderStroke(
                        1.dp,
                        if (active) MaterialTheme.colorScheme.primary else mayaColors.cardBorder
                    ),
                    modifier = Modifier
                        .width(142.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectVoice(voice) }
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = voice.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = strings.voiceStudioGenderBadge(voice.gender),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (voice.isCustom) voice.styleHint else strings.voiceStudioStyleLabel(voice.id),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        EmotionSelectorRow(selected = selectedEmotion, onSelect = onSelectEmotion)

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = scriptText,
            onValueChange = onChangeScript,
            label = { Text(strings.voiceStudioSingleTextLabel) },
            placeholder = { Text(strings.voiceStudioSingleTextHint) },
            minLines = 4,
            maxLines = 7,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voice_studio_single_input")
        )

        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onGenerate,
            enabled = !isGenerating,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("voice_studio_generate_btn")
        ) {
            if (isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.voiceStudioGenerating)
            } else {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.voiceStudioGenerateBtn)
            }
        }
    }
}

@Composable
internal fun DialogueTabPanel(
    boyVoices: List<StudioVoiceOption>,
    girlVoices: List<StudioVoiceOption>,
    selectedBoyVoice: StudioVoiceOption,
    selectedGirlVoice: StudioVoiceOption,
    selectedEmotion: VoiceEmotionPreset,
    turns: List<DialogueTurn>,
    isGenerating: Boolean,
    onSelectBoyVoice: (StudioVoiceOption) -> Unit,
    onSelectGirlVoice: (StudioVoiceOption) -> Unit,
    onSelectEmotion: (VoiceEmotionPreset) -> Unit,
    onUpdateTurns: (List<DialogueTurn>) -> Unit,
    onGenerate: () -> Unit
) {
    val strings = LocalMayaStrings.current
    val mayaColors = LocalMayaColors.current
    var pasteScript by remember { mutableStateOf("") }
    var showPasteHelper by remember { mutableStateOf(false) }

    StudioCard {
        Text(
            text = strings.voiceStudioDialogueHint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = strings.voiceStudioBoyVoiceLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(boyVoices, key = { "boy_${it.isCustom}_${it.id}" }) { voice ->
                FilterChip(
                    selected = voice.id == selectedBoyVoice.id && voice.isCustom == selectedBoyVoice.isCustom,
                    onClick = { onSelectBoyVoice(voice) },
                    label = { Text(voice.displayName) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = strings.voiceStudioGirlVoiceLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(girlVoices, key = { "girl_${it.isCustom}_${it.id}" }) { voice ->
                FilterChip(
                    selected = voice.id == selectedGirlVoice.id && voice.isCustom == selectedGirlVoice.isCustom,
                    onClick = { onSelectGirlVoice(voice) },
                    label = { Text(voice.displayName) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        EmotionSelectorRow(selected = selectedEmotion, onSelect = onSelectEmotion)

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = { showPasteHelper = !showPasteHelper }) {
                Text(strings.voiceStudioQuickScriptLabel)
            }
        }

        if (showPasteHelper) {
            OutlinedTextField(
                value = pasteScript,
                onValueChange = { pasteScript = it },
                placeholder = { Text(strings.voiceStudioQuickScriptHint) },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    val parsed = VoiceStudioRepository.parseDialogueScript(pasteScript)
                    if (parsed.isNotEmpty()) {
                        onUpdateTurns(parsed)
                        showPasteHelper = false
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(strings.voiceStudioImportScriptBtn)
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        turns.forEachIndexed { idx, turn ->
            val isBoy = turn.role == DialogueSpeakerRole.BOY
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = mayaColors.cardSurface,
                border = BorderStroke(1.dp, mayaColors.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = true,
                            onClick = {
                                val toggled = if (isBoy) DialogueSpeakerRole.GIRL else DialogueSpeakerRole.BOY
                                onUpdateTurns(turns.toMutableList().also { it[idx] = turn.copy(role = toggled) })
                            },
                            leadingIcon = {
                                Icon(Icons.Default.SwapHoriz, contentDescription = strings.voiceStudioSwapSpeakersBtn, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                Text(if (isBoy) strings.voiceStudioSpeakerBoy else strings.voiceStudioSpeakerGirl)
                            }
                        )
                        if (turns.size > 1) {
                            IconButton(
                                onClick = {
                                    onUpdateTurns(turns.toMutableList().also { it.removeAt(idx) })
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Close, contentDescription = strings.delete)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = turn.text,
                        onValueChange = { updated ->
                            onUpdateTurns(turns.toMutableList().also { it[idx] = turn.copy(text = updated) })
                        },
                        placeholder = {
                            Text(if (isBoy) strings.voiceStudioSpeakerBoy else strings.voiceStudioSpeakerGirl)
                        },
                        minLines = 1,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    onUpdateTurns(turns + DialogueTurn(UUID.randomUUID().toString(), DialogueSpeakerRole.BOY, ""))
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.voiceStudioAddBoyLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = {
                    onUpdateTurns(turns + DialogueTurn(UUID.randomUUID().toString(), DialogueSpeakerRole.GIRL, ""))
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.voiceStudioAddGirlLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onGenerate,
            enabled = !isGenerating,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("voice_studio_generate_btn")
        ) {
            if (isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.voiceStudioGenerating)
            } else {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.voiceStudioGenerateBtn)
            }
        }
    }
}

@Composable
internal fun VoiceCloneTabPanel(
    customVoices: List<CustomVoiceRecord>,
    isCreatingVoice: Boolean,
    isRecordingSample: Boolean,
    isRecordingConsent: Boolean,
    recordSeconds: Int,
    sampleAudio: RecordedSample?,
    consentAudio: RecordedSample?,
    onStartSampleRecord: () -> Unit,
    onStopSampleRecord: () -> Unit,
    onUploadSampleAudio: () -> Unit,
    onStartConsentRecord: () -> Unit,
    onStopConsentRecord: () -> Unit,
    onSubmitClone: (String, VoiceGenderTag) -> Unit,
    onSubmitDesign: (String, VoiceGenderTag, String) -> Unit,
    onDeleteCustomVoice: (String) -> Unit
) {
    val strings = LocalMayaStrings.current
    var cloneModePrompt by remember { mutableStateOf(false) }
    var voiceName by remember { mutableStateOf("") }
    var voiceGender by remember { mutableStateOf(VoiceGenderTag.FEMALE) }
    var designPrompt by remember { mutableStateOf("") }

    StudioCard {
        Text(
            text = strings.voiceStudioCloneTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = strings.voiceStudioCloneSub,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !cloneModePrompt,
                onClick = { cloneModePrompt = false },
                label = { Text(strings.voiceStudioCloneModeRecord) }
            )
            FilterChip(
                selected = cloneModePrompt,
                onClick = { cloneModePrompt = true },
                label = { Text(strings.voiceStudioCloneModePrompt) }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = voiceName,
            onValueChange = { voiceName = it },
            label = { Text(strings.voiceStudioVoiceNameLabel) },
            placeholder = { Text(strings.voiceStudioVoiceNameHint) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = voiceGender == VoiceGenderTag.FEMALE,
                onClick = { voiceGender = VoiceGenderTag.FEMALE },
                label = { Text(strings.voiceStudioGenderGirl) }
            )
            FilterChip(
                selected = voiceGender == VoiceGenderTag.MALE,
                onClick = { voiceGender = VoiceGenderTag.MALE },
                label = { Text(strings.voiceStudioGenderBoy) }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        if (!cloneModePrompt) {
            Text(
                text = strings.voiceStudioSampleStepTitle,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = if (isRecordingSample) onStopSampleRecord else onStartSampleRecord,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (isRecordingSample) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (isRecordingSample) strings.voiceStudioRecordingSec(recordSeconds)
                        else strings.voiceStudioRecordBtn,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onUploadSampleAudio,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.voiceStudioUploadAudioBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            sampleAudio?.let {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.voiceStudioSampleReady(it.displayLabel), style = MaterialTheme.typography.bodySmall)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = strings.voiceStudioConsentStepTitle,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = strings.voiceStudioConsentReadAloud,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = if (isRecordingConsent) onStopConsentRecord else onStartConsentRecord,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (isRecordingConsent) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (isRecordingConsent) strings.voiceStudioRecordingSec(recordSeconds)
                    else strings.voiceStudioRecordBtn
                )
            }
            consentAudio?.let {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.voiceStudioSampleReady(it.displayLabel), style = MaterialTheme.typography.bodySmall)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = { onSubmitClone(voiceName, voiceGender) },
                enabled = !isCreatingVoice && !isRecordingSample && !isRecordingConsent,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("voice_studio_clone_submit_btn")
            ) {
                if (isCreatingVoice) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.voiceStudioCreatingVoice)
                } else {
                    Text(strings.voiceStudioCreateCloneBtn)
                }
            }
        } else {
            OutlinedTextField(
                value = designPrompt,
                onValueChange = { designPrompt = it },
                label = { Text(strings.voiceStudioClonePromptLabel) },
                placeholder = { Text(strings.voiceStudioClonePromptHint) },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { onSubmitDesign(voiceName, voiceGender, designPrompt) },
                enabled = !isCreatingVoice,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("voice_studio_design_submit_btn")
            ) {
                if (isCreatingVoice) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.voiceStudioCreatingVoice)
                } else {
                    Text(strings.voiceStudioCreateDesignBtn)
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))
    StudioCard {
        Text(
            text = strings.voiceStudioMyVoicesHeader,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (customVoices.isEmpty()) {
            Text(
                text = strings.voiceStudioSavedVoicesEmpty,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            customVoices.forEach { cv ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cv.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${strings.voiceStudioGenderBadge(cv.gender)} • ${cv.sourceType}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onDeleteCustomVoice(cv.id) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = strings.voiceStudioDeleteVoiceDesc)
                    }
                }
            }
        }
    }
}
