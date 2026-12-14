package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.LiveCallStatus
import com.example.model.CompanionLevel
import com.example.model.VoiceCatalog
import com.example.ui.components.AvatarStageView
import com.example.ui.components.MayaGlowCard
import com.example.ui.components.MayaOrbVisualizer
import com.example.ui.components.SectionHeaderRow
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaRose
import com.example.ui.theme.MayaViolet
import com.example.viewmodel.MayaViewModel

@Composable
fun HomeScreen(
    viewModel: MayaViewModel,
    onNavigateToChat: () -> Unit,
    onOpenVoiceStudio: () -> Unit,
    onOpenPhoneHub: () -> Unit,
    onOpenCompanionMode: () -> Unit = {},
    onOpenCreatorStudio: () -> Unit = {},
    onOpenSetupFlow: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalMayaStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val callState by viewModel.liveCallState.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val weatherLoading by viewModel.weatherLoading.collectAsStateWithLifecycle()
    val cacheProgress by viewModel.cacheProgress.collectAsStateWithLifecycle()
    val isSending by viewModel.isChatSending.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val avatarState by viewModel.avatarStudioState.collectAsStateWithLifecycle()
    val speechAmp by viewModel.speechAmplitude.collectAsStateWithLifecycle()

    var quickPrompt by remember { mutableStateOf("") }
    var cityInput by remember(settings.weatherCity) { mutableStateOf(settings.weatherCity) }
    var pendingVideoStart by remember { mutableStateOf(false) }
    var showMini3dInCall by remember { mutableStateOf(false) }
    var pendingHomeGlbUri by remember { mutableStateOf<Uri?>(null) }

    val homeGlbPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingHomeGlbUri = uri
        }
    }

    if (pendingHomeGlbUri != null) {
        ImportGlbOutfitDialog(
            language = settings.language,
            onDismiss = { pendingHomeGlbUri = null },
            onConfirm = { name, cat ->
                val u = pendingHomeGlbUri
                pendingHomeGlbUri = null
                if (u != null) {
                    viewModel.importLocalGlbFile(u, name, cat)
                    onOpenCreatorStudio()
                }
            }
        )
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val micOk = grants[Manifest.permission.RECORD_AUDIO] == true
        if (micOk) {
            viewModel.startLiveCall(startWithVideo = pendingVideoStart)
        }
    }

    fun requestStartCall(withVideo: Boolean) {
        pendingVideoStart = withVideo
        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val hasCam = !withVideo || ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (hasMic && hasCam) {
            viewModel.startLiveCall(startWithVideo = withVideo)
        } else {
            val req = if (withVideo) {
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
            } else {
                arrayOf(Manifest.permission.RECORD_AUDIO)
            }
            micPermLauncher.launch(req)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!banner.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    onClick = { viewModel.clearBanner() }
                ) {
                    Text(
                        text = banner.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        if (settings.customApiKey.isBlank()) {
            item {
                MayaGlowCard(
                    accentColor = MayaRose,
                    onClick = onOpenSetupFlow,
                    modifier = Modifier.testTag("home_missing_api_key_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (settings.language) {
                                    com.example.model.AppLanguage.BANGLA -> "Gemini API Key যুক্ত করুন"
                                    com.example.model.AppLanguage.HINDI -> "Gemini API Key जोड़ें"
                                    com.example.model.AppLanguage.ENGLISH -> "Add Gemini API Key"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when (settings.language) {
                                    com.example.model.AppLanguage.BANGLA -> "রোবটিক ভয়েস বদলে মায়ার মিষ্টি AI ভয়েস ও চ্যাট চালু করতে Key দিন।"
                                    com.example.model.AppLanguage.HINDI -> "रोबोटिक आवाज़ हटाकर माया की प्यारी AI आवाज़ के लिए Key डालें।"
                                    com.example.model.AppLanguage.ENGLISH -> "Unlock Maya's cute neural voices, live calls & full AI chat."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(onClick = onOpenSetupFlow) {
                            Text(
                                when (settings.language) {
                                    com.example.model.AppLanguage.BANGLA -> "Key দিন"
                                    com.example.model.AppLanguage.HINDI -> "Key दें"
                                    com.example.model.AppLanguage.ENGLISH -> "Set Key"
                                }
                            )
                        }
                    }
                }
            }
        }

        if (settings.companionLevel == CompanionLevel.YOUTUBE_GROWTH) {
            item {
                MayaGlowCard(
                    accentColor = MayaRose,
                    onClick = onOpenCompanionMode,
                    modifier = Modifier.testTag("home_youtube_growth_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = MayaRose)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.youtubeGrowthModeTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = settings.youtubeChannelTitle.ifBlank {
                                        settings.youtubeChannelUrl.ifBlank { strings.youtubeChannelLinkHint }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(onClick = onOpenCompanionMode) {
                            Text(strings.connectChannelAction, maxLines = 1)
                        }
                    }
                }
            }
        }

        // 1. Live Voice & Video Call Hero Card
        item {
            MayaGlowCard(accentColor = if (callState.status == LiveCallStatus.CONNECTED) MayaCyan else MayaRose) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val statusLabel = when (callState.status) {
                        LiveCallStatus.IDLE -> strings.callIdleHint
                        LiveCallStatus.CONNECTING -> strings.callConnecting
                        LiveCallStatus.CONNECTED -> strings.callConnected
                        LiveCallStatus.ERROR -> callState.errorMessage ?: "Call Error"
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (callState.status == LiveCallStatus.ERROR) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !showMini3dInCall,
                            onClick = { showMini3dInCall = false },
                            label = { Text("অর্ব") }
                        )
                        FilterChip(
                            selected = showMini3dInCall,
                            onClick = { showMini3dInCall = true },
                            label = { Text("৩ডি মায়া") },
                            modifier = Modifier.testTag("home_toggle_3d_avatar")
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    if (showMini3dInCall) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                        ) {
                            AvatarStageView(
                                avatarState = avatarState,
                                speechAmplitude = speechAmp,
                                showOverlayLabels = false,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        MayaOrbVisualizer(
                            isActive = callState.status == LiveCallStatus.CONNECTED,
                            isConnecting = callState.status == LiveCallStatus.CONNECTING,
                            size = 148.dp,
                            onClick = {
                                if (callState.status == LiveCallStatus.IDLE || callState.status == LiveCallStatus.ERROR) {
                                    requestStartCall(withVideo = false)
                                } else {
                                    viewModel.endLiveCall()
                                }
                            }
                        )
                    }

                    if (callState.userTranscript.isNotBlank() || callState.modelTranscript.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        if (callState.userTranscript.isNotBlank()) {
                            Text(
                                text = "“${callState.userTranscript}”",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (callState.modelTranscript.isNotBlank()) {
                            Text(
                                text = callState.modelTranscript,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    if (callState.status == LiveCallStatus.CONNECTED || callState.status == LiveCallStatus.CONNECTING) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            FilledTonalButton(
                                onClick = { viewModel.liveCallManager.toggleMute() },
                                modifier = Modifier.testTag("call_mute_button")
                            ) {
                                Icon(
                                    imageVector = if (callState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (callState.isMuted) strings.unmuteMic else strings.muteMic)
                            }
                            FilledTonalButton(
                                onClick = { viewModel.liveCallManager.toggleSpeaker() },
                                modifier = Modifier.testTag("call_speaker_button")
                            ) {
                                Icon(
                                    imageVector = if (callState.isSpeakerOn) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                                    contentDescription = null
                                )
                            }
                            Button(
                                onClick = { viewModel.endLiveCall() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                                modifier = Modifier.testTag("end_call_button")
                            ) {
                                Icon(Icons.Filled.CallEnd, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.endCall)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { requestStartCall(withVideo = false) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("start_voice_call_button"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.startLiveCall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = { requestStartCall(withVideo = true) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("start_video_call_button"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.startVideoCall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // 1B. Featured 3D Creator Studio & Step-by-Step Wardrobe Card
        item {
            MayaGlowCard(
                accentColor = MayaRose,
                onClick = onOpenCreatorStudio,
                modifier = Modifier.testTag("home_creator_studio_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.ViewInAr, contentDescription = null, tint = MayaRose, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.creatorStudioTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.creatorStudioSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onOpenCreatorStudio,
                        modifier = Modifier.testTag("home_open_creator_studio_btn")
                    ) {
                        Text("খুলুন", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = { homeGlbPickerLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("home_import_glb_button")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.import3dFileAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 2. One-Command Cache Cleaner Card
        item {
            MayaGlowCard(accentColor = MayaViolet, onClick = onOpenPhoneHub) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.cacheCleanerTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (cacheProgress.isRunning) {
                                "${cacheProgress.cleanedCount}/${cacheProgress.totalCount} · ${cacheProgress.currentAppName}"
                            } else {
                                cacheProgress.lastSummary.ifBlank { strings.cacheCleanerSubtitle }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = {
                            if (cacheProgress.isRunning) viewModel.stopCacheCleaner()
                            else viewModel.startCacheCleaner()
                        },
                        modifier = Modifier.testTag("home_cache_cleaner_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (cacheProgress.isRunning) Color(0xFFE53935) else MayaViolet
                        )
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (cacheProgress.isRunning) strings.stopCacheCleaner else strings.runCacheCleaner)
                    }
                }
                if (cacheProgress.isRunning && cacheProgress.totalCount > 0) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { cacheProgress.cleanedCount.toFloat() / cacheProgress.totalCount.toFloat() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 3. Cute Voice Quick Selector Row
        item {
            SectionHeaderRow(
                title = strings.voiceStudioTitle,
                actionLabel = strings.settingsTitle.split(" ").firstOrNull() ?: "Studio",
                onAction = onOpenVoiceStudio
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(VoiceCatalog.cuteFemaleVoices, key = { it.id }) { voice ->
                    val selected = settings.voiceId == voice.id
                    FilterChip(
                        selected = selected,
                        onClick = {
                            viewModel.selectVoice(voice.id)
                            viewModel.previewVoice(voice.id)
                        },
                        label = { Text(voice.localizedName(settings.language)) },
                        modifier = Modifier.testTag("home_voice_chip_${voice.id}")
                    )
                }
            }
        }

        // 4. Live Weather Widget
        item {
            MayaGlowCard(accentColor = MayaCyan) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.weatherTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (weatherLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        IconButton(
                            onClick = { viewModel.refreshWeather(cityInput) },
                            modifier = Modifier.testTag("refresh_weather_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = strings.refresh)
                        }
                    }
                }

                weather?.let { w ->
                    Text(
                        text = "${w.city} · ${w.temperatureC}°C",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${w.condition} · Feels ${w.feelsLikeC}°C · Humidity ${w.humidityPercent}% · Wind ${w.windKmh} km/h",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = cityInput,
                        onValueChange = { cityInput = it },
                        placeholder = { Text(strings.cityHint, maxLines = 1) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { viewModel.setWeatherCity(cityInput) },
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text(strings.refresh)
                    }
                }
            }
        }

        // 5. Quick Ask Bar (with isSending lock)
        item {
            MayaGlowCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = quickPrompt,
                        onValueChange = { quickPrompt = it },
                        placeholder = { Text(strings.chatPlaceholder, maxLines = 1) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("home_quick_prompt_input")
                    )
                    Button(
                        onClick = {
                            val msg = quickPrompt
                            quickPrompt = ""
                            viewModel.sendChatMessage(msg, speakReply = true)
                            onNavigateToChat()
                        },
                        enabled = quickPrompt.isNotBlank() && !isSending,
                        modifier = Modifier.height(52.dp).testTag("home_quick_send_button")
                    ) {
                        Icon(Icons.Filled.Send, contentDescription = strings.send)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val quickChips = listOf(
                        "আজকের আমাদের কিশোরগঞ্জ এলাকার আবহাওয়া বলো",
                        "সব অ্যাপের ক্যাশ পরিষ্কার করো",
                        "আমার ইউটিউব চ্যানেল চেক করে ভাইরাল টপিক ও টাইটেল-ট্যাগ দাও",
                        "আজকের তাজা খবর বলো"
                    )
                    quickChips.forEach { sample ->
                        AssistChip(
                            onClick = { quickPrompt = sample },
                            label = { Text(sample, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
        }
    }
}
