package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.ai.RecordedSample
import com.example.model.CustomVoiceRecord
import com.example.model.DialogueSpeakerRole
import com.example.model.DialogueTurn
import com.example.model.StudioVoiceCatalog
import com.example.model.StudioVoiceOption
import com.example.model.VoiceEmotionPreset
import com.example.model.VoiceGenderTag
import com.example.ui.i18n.LocalMayaStrings
import java.util.UUID

@Composable
fun VoiceStudioScreen(
    customVoices: List<CustomVoiceRecord>,
    isGenerating: Boolean,
    isPlaying: Boolean,
    generatedWavBytes: ByteArray?,
    generatedTitle: String,
    studioError: String?,
    isCreatingVoice: Boolean,
    isRecordingSample: Boolean,
    isRecordingConsent: Boolean,
    recordSeconds: Int,
    sampleAudio: RecordedSample?,
    consentAudio: RecordedSample?,
    onClearError: () -> Unit,
    onGenerateSingle: (String, StudioVoiceOption, VoiceEmotionPreset) -> Unit,
    onGenerateDialogue: (List<DialogueTurn>, StudioVoiceOption, StudioVoiceOption, VoiceEmotionPreset) -> Unit,
    onTogglePlay: () -> Unit,
    onDownloadAudio: () -> Unit,
    onShareAudio: () -> Unit,
    onStartSampleRecord: () -> Unit,
    onStopSampleRecord: () -> Unit,
    onImportSampleUri: (Uri) -> Unit,
    onStartConsentRecord: () -> Unit,
    onStopConsentRecord: () -> Unit,
    onCreateClonedVoice: (String, VoiceGenderTag) -> Unit,
    onCreateDesignedVoice: (String, VoiceGenderTag, String) -> Unit,
    onDeleteCustomVoice: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalMayaStrings.current

    val allVoices = remember(customVoices, strings) {
        val customOptions = customVoices.map { cv ->
            StudioVoiceOption(
                id = cv.geminiVoiceId,
                displayName = cv.displayName,
                gender = cv.gender,
                styleHint = cv.sourceType,
                isCustom = true
            )
        }
        customOptions + StudioVoiceCatalog.prebuiltVoices
    }

    val boyVoices = remember(allVoices) { allVoices.filter { it.gender == VoiceGenderTag.MALE } }
    val girlVoices = remember(allVoices) { allVoices.filter { it.gender == VoiceGenderTag.FEMALE } }

    var activeTab by remember { mutableIntStateOf(0) } // 0=Single, 1=Dialogue, 2=Clone
    var selectedVoice by remember(allVoices) {
        mutableStateOf(allVoices.firstOrNull() ?: StudioVoiceCatalog.prebuiltVoices.first())
    }
    var selectedBoyVoice by remember(boyVoices) {
        mutableStateOf(boyVoices.firstOrNull() ?: StudioVoiceCatalog.prebuiltVoices.first { it.gender == VoiceGenderTag.MALE })
    }
    var selectedGirlVoice by remember(girlVoices) {
        mutableStateOf(girlVoices.firstOrNull() ?: StudioVoiceCatalog.prebuiltVoices.first { it.gender == VoiceGenderTag.FEMALE })
    }
    var selectedEmotion by remember { mutableStateOf(VoiceEmotionPreset.NATURAL) }
    var singleScript by remember { mutableStateOf("") }
    var dialogueTurns by remember {
        mutableStateOf(
            listOf(
                DialogueTurn(UUID.randomUUID().toString(), DialogueSpeakerRole.BOY, ""),
                DialogueTurn(UUID.randomUUID().toString(), DialogueSpeakerRole.GIRL, "")
            )
        )
    }

    var pendingRecordAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingRecordAction?.invoke()
        }
        pendingRecordAction = null
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportSampleUri(uri)
        }
    }

    fun launchWithMicPermission(action: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            action()
        } else {
            pendingRecordAction = action
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.voiceStudioSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    label = { Text(strings.voiceStudioTabSingle) },
                    modifier = Modifier.testTag("voice_studio_tab_single")
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    label = { Text(strings.voiceStudioTabDialogue) },
                    modifier = Modifier.testTag("voice_studio_tab_dialogue")
                )
                FilterChip(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    label = { Text(strings.voiceStudioTabClone) },
                    modifier = Modifier.testTag("voice_studio_tab_clone")
                )
            }

            if (!studioError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = studioError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onClearError,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.close,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            if (generatedWavBytes != null && activeTab != 2) {
                StudioAudioResultCard(
                    wavBytes = generatedWavBytes,
                    title = generatedTitle,
                    isPlaying = isPlaying,
                    onTogglePlay = onTogglePlay,
                    onDownload = onDownloadAudio,
                    onShare = onShareAudio
                )
            }

            when (activeTab) {
                0 -> SingleVoiceTabPanel(
                    allVoices = allVoices,
                    selectedVoice = selectedVoice,
                    selectedEmotion = selectedEmotion,
                    scriptText = singleScript,
                    isGenerating = isGenerating,
                    onSelectVoice = { selectedVoice = it },
                    onSelectEmotion = { selectedEmotion = it },
                    onChangeScript = { singleScript = it },
                    onGenerate = { onGenerateSingle(singleScript, selectedVoice, selectedEmotion) }
                )

                1 -> DialogueTabPanel(
                    boyVoices = boyVoices,
                    girlVoices = girlVoices,
                    selectedBoyVoice = selectedBoyVoice,
                    selectedGirlVoice = selectedGirlVoice,
                    selectedEmotion = selectedEmotion,
                    turns = dialogueTurns,
                    isGenerating = isGenerating,
                    onSelectBoyVoice = { selectedBoyVoice = it },
                    onSelectGirlVoice = { selectedGirlVoice = it },
                    onSelectEmotion = { selectedEmotion = it },
                    onUpdateTurns = { dialogueTurns = it },
                    onGenerate = {
                        onGenerateDialogue(dialogueTurns, selectedBoyVoice, selectedGirlVoice, selectedEmotion)
                    }
                )

                else -> VoiceCloneTabPanel(
                    customVoices = customVoices,
                    isCreatingVoice = isCreatingVoice,
                    isRecordingSample = isRecordingSample,
                    isRecordingConsent = isRecordingConsent,
                    recordSeconds = recordSeconds,
                    sampleAudio = sampleAudio,
                    consentAudio = consentAudio,
                    onStartSampleRecord = { launchWithMicPermission(onStartSampleRecord) },
                    onStopSampleRecord = onStopSampleRecord,
                    onUploadSampleAudio = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                    onStartConsentRecord = { launchWithMicPermission(onStartConsentRecord) },
                    onStopConsentRecord = onStopConsentRecord,
                    onSubmitClone = onCreateClonedVoice,
                    onSubmitDesign = onCreateDesignedVoice,
                    onDeleteCustomVoice = onDeleteCustomVoice
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
