package com.example.ui.screens

import android.app.Activity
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.firebase.YouTubeAuthOutcome
import com.example.firebase.YouTubeOAuthHelper
import com.example.model.UserSettings
import com.example.ui.components.MayaGlowCard
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaRose
import com.example.ui.theme.MayaViolet
import com.example.viewmodel.MayaViewModel
import kotlinx.coroutines.launch

@Composable
fun YouTubeGrowthSection(
    viewModel: MayaViewModel,
    settings: UserSettings
) {
    val strings = LocalMayaStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val channelInsight by viewModel.youTubeInsight.collectAsStateWithLifecycle()
    val auditState by viewModel.youTubeAuditState.collectAsStateWithLifecycle()

    var channelUrlInput by remember(settings.youtubeChannelUrl) {
        mutableStateOf(settings.youtubeChannelUrl)
    }
    var nicheInput by remember(settings.youtubeNiche) {
        mutableStateOf(settings.youtubeNiche)
    }
    var oauthStatusMsg by remember { mutableStateOf<String?>(null) }

    var editingVideoId by remember { mutableStateOf<String?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editTags by remember { mutableStateOf("") }
    var editDesc by remember { mutableStateOf("") }

    val oauthResolutionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK || activityResult.data != null) {
            when (val outcome = YouTubeOAuthHelper.handleResolutionResult(context, activityResult.data)) {
                is YouTubeAuthOutcome.Success -> {
                    oauthStatusMsg = null
                    viewModel.onYouTubeOAuthConnected(true)
                }
                is YouTubeAuthOutcome.Error -> {
                    oauthStatusMsg = outcome.message
                }
                else -> Unit
            }
        } else {
            oauthStatusMsg = "YouTube Studio authorization was cancelled."
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Channel Link & OAuth Studio Connection Card
        MayaGlowCard(accentColor = MayaRose) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = MayaRose)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = strings.youtubeGrowthModeTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = strings.youtubeGrowthModeSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = channelUrlInput,
                onValueChange = { channelUrlInput = it },
                label = { Text(strings.youtubeChannelLinkHint) },
                leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("youtube_channel_link_input")
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = nicheInput,
                onValueChange = { nicheInput = it },
                label = { Text(strings.youtubeNicheHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("youtube_niche_input")
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.connectYouTubeChannel(channelUrlInput, nicheInput) },
                    enabled = !auditState.isLoading && (channelUrlInput.isNotBlank() || settings.youtubeOAuthConnected),
                    modifier = Modifier.weight(1f).testTag("connect_youtube_channel_button")
                ) {
                    if (auditState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text(strings.connectChannelAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                FilledTonalButton(
                    onClick = {
                        scope.launch {
                            when (val out = YouTubeOAuthHelper.authorizeOrGetToken(context, oauthResolutionLauncher)) {
                                is YouTubeAuthOutcome.Success -> {
                                    oauthStatusMsg = null
                                    viewModel.onYouTubeOAuthConnected(true)
                                }
                                is YouTubeAuthOutcome.ResolutionLaunched -> Unit
                                is YouTubeAuthOutcome.NeedsUserConsent -> oauthStatusMsg = out.message
                                is YouTubeAuthOutcome.Error -> oauthStatusMsg = out.message
                            }
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("connect_youtube_oauth_button")
                ) {
                    Icon(
                        imageVector = if (settings.youtubeOAuthConnected) Icons.Filled.CheckCircle else Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (settings.youtubeOAuthConnected) strings.studioConnectedBadge else strings.connectStudioOAuth,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!oauthStatusMsg.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = oauthStatusMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        // 2. Growth Actions Row (Audit + Viral Topics + Open YT Studio)
        MayaGlowCard(accentColor = MayaCyan) {
            if (settings.youtubeChannelTitle.isNotBlank() || channelInsight != null) {
                Text(
                    text = channelInsight?.channelTitle ?: settings.youtubeChannelTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                val sub = channelInsight?.subscriberSummary.orEmpty()
                if (sub.isNotBlank()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(8.dp))
            }

            Button(
                onClick = { viewModel.runYouTubeGrowthAudit() },
                enabled = !auditState.isLoading && (settings.youtubeChannelUrl.isNotBlank() || channelInsight != null),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("youtube_growth_audit_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.runGrowthAuditAction)
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.findViralYouTubeTopics(nicheInput) },
                    enabled = !auditState.isLoading,
                    modifier = Modifier.weight(1f).testTag("youtube_viral_topics_button")
                ) {
                    Icon(Icons.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.findViralTopicsAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { viewModel.phoneController.openYouTubeStudio(editingVideoId.orEmpty()) },
                    modifier = Modifier.weight(1f).testTag("open_yt_studio_button")
                ) {
                    Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.openStudioAppAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 3. Direct Metadata Editor (No Studio App Open Needed)
        editingVideoId?.let { vid ->
            MayaGlowCard(accentColor = MayaViolet) {
                Text(
                    text = "${strings.applyTitleTagsDirect} ($vid)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = editTitle,
                    onValueChange = { editTitle = it },
                    label = { Text("New Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("youtube_edit_title_input")
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = editTags,
                    onValueChange = { editTags = it },
                    label = { Text("SEO Tags (comma-separated)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("youtube_edit_tags_input")
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = editDesc,
                    onValueChange = { editDesc = it },
                    label = { Text("Description Hook (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("youtube_edit_desc_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.updateYouTubeVideoDirect(vid, editTitle, editTags, editDesc)
                            editingVideoId = null
                        },
                        enabled = !auditState.isLoading,
                        modifier = Modifier.weight(1f).testTag("youtube_apply_direct_edit_button")
                    ) {
                        Text(strings.save)
                    }
                    OutlinedButton(
                        onClick = { editingVideoId = null },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(strings.cancel)
                    }
                }
            }
        }

        // 4. Recent Synced Videos List
        channelInsight?.recentVideos?.take(6)?.let { videos ->
            if (videos.isNotEmpty()) {
                MayaGlowCard(accentColor = MayaViolet) {
                    Text(
                        text = "Recent Videos (${videos.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    videos.forEachIndexed { idx, video ->
                        if (idx > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = video.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = buildString {
                                    if (video.viewsText.isNotBlank()) append(video.viewsText)
                                    if (video.publishedAt.isNotBlank()) {
                                        if (isNotEmpty()) append(" · ")
                                        append(video.publishedAt)
                                    }
                                }
                                if (meta.isNotBlank()) {
                                    Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            OutlinedButton(
                                onClick = {
                                    editingVideoId = video.videoId
                                    editTitle = video.title
                                    editTags = video.tags.joinToString(", ")
                                    editDesc = video.descriptionSnippet
                                },
                                modifier = Modifier.testTag("edit_yt_video_${video.videoId}")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit video", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // 5. Audit / Error / Direct Update Output
        if (!auditState.error.isNullOrBlank()) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                Text(
                    text = auditState.error.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (auditState.output.isNotBlank()) {
            MayaGlowCard(accentColor = MayaRose) {
                Text(
                    text = auditState.output,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
