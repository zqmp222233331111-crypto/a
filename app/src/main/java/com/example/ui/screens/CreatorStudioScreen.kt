package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AvatarAction
import com.example.model.AvatarCameraPreset
import com.example.model.StudioBackdrop
import com.example.model.WardrobeCategory
import com.example.service.MayaScreenRecorderService
import com.example.ui.components.AvatarStageView
import com.example.ui.components.MayaGlowCard
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaRose
import com.example.ui.theme.MayaViolet
import com.example.viewmodel.MayaViewModel
import kotlinx.coroutines.launch

@Composable
fun CreatorStudioScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val strings = LocalMayaStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val avatarState by viewModel.avatarStudioState.collectAsStateWithLifecycle()
    val wardrobeItems by viewModel.wardrobeCatalog.collectAsStateWithLifecycle()
    val speechAmp by viewModel.speechAmplitude.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val recState by viewModel.recordingState.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var pendingTopPickedUri by remember { mutableStateOf<Uri?>(null) }

    val topGlbPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingTopPickedUri = uri
        }
    }

    var scriptInput by remember {
        mutableStateOf("হ্যালো বন্ধুরা! আজ আমি নতুন জামদানি শাড়ি পরে তোমাদের জন্য একটি দারুণ ইউটিউব ভিডিও তৈরি করছি।")
    }
    var customPosePrompt by remember { mutableStateOf("") }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val data = res.data
        if (res.resultCode == Activity.RESULT_OK && data != null) {
            MayaScreenRecorderService.startRecording(context, res.resultCode, data)
        }
    }

    val micPermForRecLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
    }

    fun startStudioRecording() {
        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            micPermForRecLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
        }
    }

    if (pendingTopPickedUri != null) {
        ImportGlbOutfitDialog(
            language = settings.language,
            onDismiss = { pendingTopPickedUri = null },
            onConfirm = { name, cat ->
                val u = pendingTopPickedUri
                pendingTopPickedUri = null
                if (u != null) {
                    viewModel.importLocalGlbFile(u, name, cat)
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(strings.creatorStudioTitle, onBack)

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Live Interactive 3D Stage & Realistic Look Toggle
            item {
                MayaGlowCard(accentColor = MayaCyan) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(340.dp)
                                .clip(RoundedCornerShape(18.dp))
                        ) {
                            AvatarStageView(
                                avatarState = avatarState,
                                speechAmplitude = speechAmp,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        if (!avatarState.modelLoadError.isNullOrBlank()) {
                            Text(
                                text = avatarState.modelLoadError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        // Mode Toggle + Camera Presets + Video Record Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = !avatarState.isShowcasePortraitMode,
                                onClick = { viewModel.setShowcasePortraitMode(false) },
                                leadingIcon = { Icon(Icons.Filled.ViewInAr, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(strings.mode3dStageLabel, maxLines = 1) },
                                modifier = Modifier.testTag("studio_mode_3d_chip")
                            )
                            FilterChip(
                                selected = avatarState.isShowcasePortraitMode,
                                onClick = { viewModel.setShowcasePortraitMode(true) },
                                leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(strings.modeShowcasePhotoLabel, maxLines = 1) },
                                modifier = Modifier.testTag("studio_mode_photo_chip")
                            )
                            Spacer(Modifier.weight(1f))
                            Button(
                                onClick = {
                                    if (recState.isRecording) {
                                        MayaScreenRecorderService.stopRecording(context)
                                    } else {
                                        startStudioRecording()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (recState.isRecording) Color(0xFFE53935) else MayaRose
                                ),
                                modifier = Modifier.testTag("studio_record_video_button")
                            ) {
                                Icon(
                                    imageVector = if (recState.isRecording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (recState.isRecording) {
                                        "${strings.stopRecordingAction} (${recState.elapsedSeconds}s)"
                                    } else {
                                        strings.recordVideoAction
                                    },
                                    maxLines = 1
                                )
                            }
                        }

                        // Direct .glb/.vrm file import & Wardrobe jump right on top!
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { topGlbPickerLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("studio_top_import_glb_button")
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.import3dFileAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = {
                                    coroutineScope.launch { listState.animateScrollToItem(3) }
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("studio_jump_wardrobe_button")
                            ) {
                                Icon(Icons.Filled.Checkroom, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.wardrobeLabel.split(" ").firstOrNull() ?: "ওয়ার্ডরোব", maxLines = 1)
                            }
                        }

                        if (recState.statusMessage.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = recState.statusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Camera Presets
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp), tint = MayaCyan)
                            AvatarCameraPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = avatarState.cameraPreset == preset,
                                    onClick = { viewModel.setStudioCameraPreset(preset) },
                                    label = { Text(preset.localizedLabel(settings.language)) },
                                    modifier = Modifier.testTag("studio_cam_${preset.id}")
                                )
                            }
                        }

                        // Studio Backdrop Chips (Dark, Green Screen, Blue Screen, Warm, Neon)
                        Text(
                            text = strings.backdropsLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StudioBackdrop.entries.forEach { bg ->
                                FilterChip(
                                    selected = avatarState.backdrop == bg,
                                    onClick = { viewModel.setStudioBackdrop(bg) },
                                    label = { Text(bg.localizedLabel(settings.language)) },
                                    modifier = Modifier.testTag("studio_bg_${bg.id}")
                                )
                            }
                        }
                    }
                }
            }

            // 2. Full-Body Actions & Custom Pose Prompt
            item {
                MayaGlowCard(accentColor = MayaViolet) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = strings.actionsLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AvatarAction.entries.filter { it != AvatarAction.CUSTOM_POSE }.forEach { act ->
                                FilterChip(
                                    selected = avatarState.activeAction == act,
                                    onClick = { viewModel.triggerAvatarAction(act) },
                                    label = { Text(act.localizedLabel(settings.language)) },
                                    modifier = Modifier.testTag("studio_action_${act.id}")
                                )
                            }
                        }

                        // AI Natural-Language Custom Pose & Action Trigger
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customPosePrompt,
                                onValueChange = { customPosePrompt = it },
                                placeholder = { Text("যেমন: লাল শাড়ি পরে হাত নেড়ে সালাম দাও / বা যেকোনো পোজ বলো") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("studio_ai_command_input")
                            )
                            OutlinedButton(
                                onClick = {
                                    if (customPosePrompt.isNotBlank()) {
                                        viewModel.sendChatMessage(customPosePrompt, speakReply = true)
                                        customPosePrompt = ""
                                    }
                                },
                                modifier = Modifier.testTag("studio_ai_command_run")
                            ) {
                                Text("AI চালাও")
                            }
                        }
                    }
                }
            }

            // 3. YouTube Teleprompter Script -> Speak & Lip-Sync on Stage
            item {
                MayaGlowCard(accentColor = MayaCyan) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "YouTube ডায়ালগ ও লাইভ লিপ-সিং",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = scriptInput,
                            onValueChange = { scriptInput = it },
                            placeholder = { Text(strings.teleprompterHint) },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("studio_script_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (isSpeaking) {
                                        viewModel.stopSpeaking()
                                    } else {
                                        viewModel.speakStudioScript(scriptInput, avatarState.activeAction)
                                    }
                                },
                                enabled = scriptInput.isNotBlank() || isSpeaking,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("studio_speak_button")
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isSpeaking) strings.stopSpeaking else strings.speakAndPerformAction,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            AssistChip(
                                onClick = {
                                    viewModel.triggerAvatarAction(AvatarAction.WAVE)
                                    viewModel.speakStudioScript(scriptInput, AvatarAction.HEART)
                                },
                                label = { Text("ইন্ট্রো + পোজ") }
                            )
                        }
                    }
                }
            }

            // 4. Multi-Creator Wardrobe Collection & Step-by-Step Dressing
            item {
                WardrobeCatalogSection(
                    wardrobeItems = wardrobeItems,
                    activeOutfitId = avatarState.activeOutfit.id,
                    language = settings.language,
                    isDressingInProgress = avatarState.dressingStage.stepIndex in 1..4,
                    onWearStepByStep = { item -> viewModel.wearOutfitStepByStep(item) },
                    onImportLocalGlb = { uri, name, cat -> viewModel.importLocalGlbFile(uri, name, cat) },
                    onPublishCommunityOutfit = { name, cat, desc, url, pipe ->
                        viewModel.publishWardrobeOutfit(name, cat, desc, url, pipe)
                    },
                    onDeleteOutfit = { item -> viewModel.deleteWardrobeOutfit(item) }
                )
            }
        }
    }
}
