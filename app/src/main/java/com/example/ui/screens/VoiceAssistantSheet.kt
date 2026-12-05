package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.example.data.ai.LiveCallStatus
import com.example.data.ai.LiveCallUiState
import com.example.model.UserSettings
import com.example.model.VoiceCatalog
import com.example.ui.components.FirebaseAiNoticeBanner
import com.example.ui.components.NeuralConstellationOrb
import com.example.ui.theme.LocalMayaColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAssistantSheet(
    settings: UserSettings,
    isSpeaking: Boolean,
    latestAssistantText: String?,
    liveCallState: LiveCallUiState,
    onStartLiveCall: () -> Unit,
    onToggleLiveMute: () -> Unit,
    onToggleLiveSpeaker: () -> Unit,
    onEndLiveCall: () -> Unit,
    onSendVoicePrompt: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val mayaColors = LocalMayaColors.current
    var modeTab by remember { mutableIntStateOf(0) } // 0 = Live Call, 1 = Quick 1-Turn
    var isListening by remember { mutableStateOf(false) }
    var transcript by remember { mutableStateOf("") }
    var quickErrorMsg by remember { mutableStateOf<String?>(null) }
    var micPermissionError by remember { mutableStateOf<String?>(null) }

    val voiceProfile = remember(settings.selectedVoiceId) { VoiceCatalog.byId(settings.selectedVoiceId) }

    val recognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(recognizer) {
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                quickErrorMsg = null
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }

            override fun onError(error: Int) {
                isListening = false
                quickErrorMsg = "Voice recognition unavailable or timed out (code $error). Try Live Call or Chat."
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    transcript = spoken
                    onSendVoicePrompt(spoken)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    transcript = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        onDispose {
            recognizer?.destroy()
        }
    }

    fun startQuickListening() {
        val sr = recognizer
        if (sr == null) {
            quickErrorMsg = "Device SpeechRecognizer unavailable. Use Live Call tab above."
            return
        }
        onStopSpeaking()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, settings.language.localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        sr.startListening(intent)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionError = null
            if (modeTab == 0) onStartLiveCall() else startQuickListening()
        } else {
            micPermissionError = "Microphone permission is required to talk continuously with ${settings.assistantName}."
        }
    }

    fun ensureMicAndRun(action: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            micPermissionError = null
            action()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (modeTab == 0) "${settings.assistantName} Live Call" else "${settings.assistantName} Quick Voice",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "${voiceProfile.geminiVoiceName} • ${voiceProfile.styleLabel} • ${settings.companionLevel.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close voice sheet")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf("Live Call (Continuous)", "Quick 1-Turn")
                tabs.forEachIndexed { idx, title ->
                    SegmentedButton(
                        selected = modeTab == idx,
                        onClick = { modeTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                        modifier = Modifier.testTag("voice_tab_$idx")
                    ) {
                        Text(title)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            FirebaseAiNoticeBanner(compact = true)
            Spacer(modifier = Modifier.height(10.dp))

            val liveActive = liveCallState.status == LiveCallStatus.ACTIVE
            val liveConnecting = liveCallState.status == LiveCallStatus.CONNECTING

            NeuralConstellationOrb(
                persona = settings.persona,
                isListening = if (modeTab == 0) (liveActive && !liveCallState.isMuted) else isListening,
                isSpeaking = if (modeTab == 0) liveActive else isSpeaking,
                batterySaver = settings.batterySaverEnabled,
                onClick = {
                    if (modeTab == 0) {
                        if (liveActive || liveConnecting) onToggleLiveMute()
                        else ensureMicAndRun { onStartLiveCall() }
                    } else {
                        ensureMicAndRun { startQuickListening() }
                    }
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (modeTab == 0) {
                if (liveActive) {
                    val mins = liveCallState.elapsedSeconds / 60
                    val secs = liveCallState.elapsedSeconds % 60
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = mayaColors.successContainer
                    ) {
                        Text(
                            text = "LIVE • %02d:%02d".format(mins, secs),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = mayaColors.successAccent,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                Text(
                    text = liveCallState.statusLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (!liveCallState.lastDeviceAction.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = liveCallState.lastDeviceAction,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                val liveError = micPermissionError ?: liveCallState.errorMessage
                if (!liveError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = liveError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (!liveActive && !liveConnecting) {
                    Button(
                        onClick = { ensureMicAndRun { onStartLiveCall() } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("start_live_call_button")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start Continuous Live Call")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onToggleLiveMute,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_mute_button")
                        ) {
                            Icon(
                                if (liveCallState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (liveCallState.isMuted) "Unmute" else "Mute")
                        }

                        OutlinedButton(
                            onClick = onToggleLiveSpeaker,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_speaker_button")
                        ) {
                            Icon(
                                if (liveCallState.isSpeakerOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (liveCallState.isSpeakerOn) "Speaker" else "Ear")
                        }

                        Button(
                            onClick = onEndLiveCall,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("end_live_call_button")
                        ) {
                            Icon(Icons.Default.CallEnd, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("End")
                        }
                    }
                }
            } else {
                Text(
                    text = when {
                        isListening -> "Sun rahi hoon... Bolo"
                        isSpeaking -> "${settings.assistantName} bol rahi hai..."
                        transcript.isNotBlank() -> "\"$transcript\""
                        else -> "Mic tap karke ${settings.language.label} me baat karo"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (!latestAssistantText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = latestAssistantText.take(220),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val err = micPermissionError ?: quickErrorMsg
                if (err != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (isListening) {
                                recognizer?.stopListening()
                                isListening = false
                            } else {
                                ensureMicAndRun { startQuickListening() }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_listen_toggle_button")
                    ) {
                        Icon(if (isListening) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isListening) "Stop" else "Bolo")
                    }

                    if (isSpeaking) {
                        OutlinedButton(
                            onClick = onStopSpeaking,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mute")
                        }
                    }
                }
            }
        }
    }
}
