package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.LiveCallStatus
import com.example.data.ai.LiveCallUiState
import com.example.data.remote.JournalDoc
import com.example.model.UserSettings
import com.example.model.VoiceCatalog
import com.example.model.WeatherSummary
import com.example.ui.components.FrostedCard
import com.example.ui.components.NeuralConstellationOrb
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.theme.LocalMayaColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    settings: UserSettings,
    weather: WeatherSummary,
    latestJournal: JournalDoc?,
    liveCallState: LiveCallUiState,
    isSpeaking: Boolean,
    onOrbClick: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenMoodLogger: () -> Unit,
    onStartStudyChat: () -> Unit,
    onSendPromptToChat: (String, Uri?) -> Unit,
    onRefreshWeatherCity: (String) -> Unit,
    onOpenModesInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mayaColors = LocalMayaColors.current
    val strings = LocalMayaStrings.current

    var quickPrompt by remember { mutableStateOf("") }
    var attachedImageUri by remember { mutableStateOf<Uri?>(null) }
    var showCityDialog by remember { mutableStateOf(false) }
    var showMusicDialog by remember { mutableStateOf(false) }
    var cityInput by remember(weather.city) { mutableStateOf(weather.city) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) attachedImageUri = uri
    }

    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when {
        hour < 12 -> strings.morningGreeting(settings.userName)
        hour < 17 -> strings.afternoonGreeting(settings.userName)
        else -> strings.eveningGreeting(settings.userName)
    }
    val todayDay = remember { SimpleDateFormat("d", Locale.getDefault()).format(Date()) }
    val todaySub = remember { SimpleDateFormat("EEE, MMM", Locale.getDefault()).format(Date()) }
    val activeVoice = remember(settings.selectedVoiceId) { VoiceCatalog.byId(settings.selectedVoiceId) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Free & Unlimited Status Banner (replaces paid timer banner in original app)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenModesInfo)
                    .testTag("free_status_banner"),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.homeBannerReady,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${settings.persona.displayName} • ${strings.companionTitle(settings.companionLevel)} • ${activeVoice.geminiVoiceName} (${strings.voiceStyleLabel(activeVoice.id)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = strings.unlockedBadge,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Greeting Row + Mode Chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                FrostedCard(
                    cornerRadius = 18.dp,
                    onClick = onOpenModesInfo
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = mayaColors.warningAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = strings.freeBadge,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = settings.language.label.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val liveActive = liveCallState.status == LiveCallStatus.ACTIVE
            val liveConnecting = liveCallState.status == LiveCallStatus.CONNECTING

            // Live status line on Home (like "Bol rahi hai..." in screenshot)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val liveHeadline = when {
                    liveConnecting -> strings.liveConnecting
                    liveActive -> {
                        val mins = liveCallState.elapsedSeconds / 60
                        val secs = liveCallState.elapsedSeconds % 60
                        "${liveCallState.statusLabel} • %02d:%02d".format(mins, secs)
                    }
                    liveCallState.status == LiveCallStatus.ERROR -> liveCallState.errorMessage ?: liveCallState.statusLabel
                    isSpeaking -> strings.liveSpeaking(settings.assistantName)
                    else -> strings.liveTapOrbHint
                }
                Text(
                    text = liveHeadline,
                    style = MaterialTheme.typography.titleSmall,
                    color = when {
                        liveCallState.status == LiveCallStatus.ERROR -> MaterialTheme.colorScheme.error
                        liveActive || liveConnecting -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            // Central Neural Constellation Orb
            NeuralConstellationOrb(
                persona = settings.persona,
                isListening = liveActive && !liveCallState.isMuted,
                isSpeaking = liveActive && liveCallState.isModelSpeaking || liveConnecting || isSpeaking,
                batterySaver = settings.batterySaverEnabled,
                onClick = onOrbClick
            )

            if (liveActive || liveConnecting) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = mayaColors.cardSurface,
                        border = BorderStroke(1.dp, mayaColors.cardBorder),
                        onClick = onToggleMute,
                        modifier = Modifier.testTag("home_live_mute_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (liveCallState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                contentDescription = if (liveCallState.isMuted) strings.liveUnmute else strings.liveMute,
                                tint = if (liveCallState.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (liveCallState.isMuted) strings.liveUnmute else strings.liveMute,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    val isPrivateMode = !liveCallState.isSpeakerOn
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isPrivateMode) MaterialTheme.colorScheme.primaryContainer else mayaColors.cardSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isPrivateMode) MaterialTheme.colorScheme.primary else mayaColors.cardBorder
                        ),
                        onClick = onToggleSpeaker,
                        modifier = Modifier.testTag("home_live_private_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isPrivateMode) Icons.Default.Hearing else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isPrivateMode) strings.livePrivateOn else strings.livePrivate,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPrivateMode) strings.livePrivateOn else strings.livePrivate,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isPrivateMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (liveCallState.isScreenShareOn) MaterialTheme.colorScheme.primaryContainer else mayaColors.cardSurface,
                        border = BorderStroke(
                            1.dp,
                            if (liveCallState.isScreenShareOn) MaterialTheme.colorScheme.primary else mayaColors.cardBorder
                        ),
                        onClick = onToggleScreenShare,
                        modifier = Modifier.testTag("home_live_screen_share_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = if (liveCallState.isScreenShareOn) strings.liveScreenOn else strings.liveScreen,
                                tint = if (liveCallState.isScreenShareOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (liveCallState.isScreenShareOn) strings.liveScreenOn else strings.liveScreen,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (liveCallState.isScreenShareOn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                if (!liveCallState.lastDeviceAction.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = liveCallState.lastDeviceAction,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = strings.freeVoiceReady,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Action Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionPill(
                    icon = Icons.Default.MusicNote,
                    label = strings.pillMusic,
                    tag = "quick_gaane_button",
                    onClick = { showMusicDialog = true },
                    modifier = Modifier.weight(1f)
                )
                QuickActionPill(
                    icon = Icons.Default.MenuBook,
                    label = strings.pillStudy,
                    tag = "quick_padhai_button",
                    onClick = onStartStudyChat,
                    modifier = Modifier.weight(1f)
                )
                QuickActionPill(
                    icon = Icons.Default.Edit,
                    label = strings.journalCardTitle,
                    tag = "quick_journal_button",
                    onClick = onOpenJournal,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 3 Info Cards: Mausam, Aaj, Mood
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Mausam Card
                FrostedCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("weather_card"),
                    cornerRadius = 18.dp,
                    onClick = { showCityDialog = true }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Cloud,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.weatherCardTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (weather.isLoading) "..." else weather.temperatureC,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = "${weather.city} • ${strings.weatherConditionLabel(weather.condition)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Today Card
                FrostedCard(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 18.dp,
                    onClick = onOpenJournal
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.todayLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = todayDay,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = todaySub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                // Mood Card
                FrostedCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mood_card"),
                    cornerRadius = 18.dp,
                    onClick = onOpenMoodLogger
                ) {
                    Box(modifier = Modifier.padding(12.dp)) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = mayaColors.romanticAccent.copy(alpha = 0.22f),
                            modifier = Modifier
                                .size(44.dp)
                                .align(Alignment.Center)
                        )
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = null,
                                    tint = mayaColors.romanticAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = strings.moodLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = latestJournal?.moodLabel ?: strings.moodRomantic,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = latestJournal?.moodSubtext ?: strings.journalEmptyHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Ask Bar at Bottom of Home
            FrostedCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 28.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_attach_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AttachFile,
                            contentDescription = strings.chatAttachPhotoDesc,
                            tint = if (attachedImageUri != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    BasicTextField(
                        value = quickPrompt,
                        onValueChange = { quickPrompt = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp)
                            .testTag("home_quick_input"),
                        decorationBox = { inner ->
                            if (quickPrompt.isEmpty()) {
                                Text(
                                    text = strings.quickAskPlaceholder,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            inner()
                        }
                    )

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .size(44.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("home_send_button")
                    ) {
                        IconButton(
                            onClick = {
                                if (quickPrompt.isNotBlank() || attachedImageUri != null) {
                                    onSendPromptToChat(quickPrompt, attachedImageUri)
                                    quickPrompt = ""
                                    attachedImageUri = null
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = strings.quickAskSendDesc,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (attachedImageUri != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.imageAttachedAsk(settings.assistantName),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(104.dp))
        }
    }

    if (showCityDialog) {
        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            title = { Text(strings.quickCityDialogTitle) },
            text = {
                OutlinedTextField(
                    value = cityInput,
                    onValueChange = { cityInput = it },
                    label = { Text(strings.quickCityLabel) },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRefreshWeatherCity(cityInput)
                    showCityDialog = false
                }) {
                    Text(strings.quickCityUpdate)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCityDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showMusicDialog) {
        var songQuery by remember(settings.favoriteSong) { mutableStateOf(settings.favoriteSong) }
        AlertDialog(
            onDismissRequest = { showMusicDialog = false },
            title = { Text("${strings.quickMusicDialogTitle} • ${settings.musicApp.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = songQuery,
                        onValueChange = { songQuery = it },
                        label = { Text(strings.quickMusicSongLabel) },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val url = when (settings.musicApp) {
                        com.example.model.MusicAppChoice.YT_MUSIC ->
                            "https://music.youtube.com/search?q=${Uri.encode(songQuery)}"
                        com.example.model.MusicAppChoice.SPOTIFY ->
                            "https://open.spotify.com/search/${Uri.encode(songQuery)}"
                        com.example.model.MusicAppChoice.YOUTUBE ->
                            "https://www.youtube.com/results?search_query=${Uri.encode(songQuery)}"
                    }
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                    showMusicDialog = false
                }) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.quickMusicPlay)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMusicDialog = false }) { Text(strings.close) }
            }
        )
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FrostedCard(
        modifier = modifier.testTag(tag),
        cornerRadius = 18.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
