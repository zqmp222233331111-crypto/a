package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppLanguage
import com.example.model.BuiltInTasks
import com.example.model.MusicAppChoice
import com.example.ui.MayaRoutes
import com.example.ui.components.MayaGlowCard
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaRose
import com.example.ui.theme.MayaViolet
import com.example.viewmodel.MayaViewModel

private data class ToolHubEntry(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun ToolsHubScreen(
    onNavigate: (String) -> Unit
) {
    val strings = LocalMayaStrings.current
    val entries = listOf(
        ToolHubEntry(MayaRoutes.CREATOR_STUDIO, strings.creatorStudioTitle, strings.creatorStudioSubtitle, Icons.Filled.ViewInAr, MayaRose),
        ToolHubEntry(MayaRoutes.PHONE_HUB, strings.phoneHubTitle, strings.cacheCleanerSubtitle, Icons.Filled.PhoneAndroid, MayaViolet),
        ToolHubEntry(MayaRoutes.SUB_AGENTS, strings.subAgentsTitle, "Planner · Coder · Study · Writer", Icons.Filled.Psychology, MayaRose),
        ToolHubEntry(MayaRoutes.BROWSER_HELPER, strings.browserHelperTitle, "In-app search & quick web lookup", Icons.Filled.Public, MayaCyan),
        ToolHubEntry(MayaRoutes.CODING_STUDIO, strings.codingStudioTitle, "Generate Kotlin, HTML/JS & live sandbox preview", Icons.Filled.Code, MayaViolet),
        ToolHubEntry(MayaRoutes.NOTIFICATIONS_READER, "Notifications Reader", "Read & summarize unread notifications", Icons.Filled.NotificationsActive, MayaRose),
        ToolHubEntry(MayaRoutes.GITHUB_CONNECTOR, strings.githubConnectorTitle, "Search live GitHub repositories", Icons.Filled.Hub, MayaCyan),
        ToolHubEntry(MayaRoutes.BACKUP_RESTORE, strings.backupExportTitle, "Export / Import encrypted JSON backups", Icons.Filled.Backup, MayaViolet)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = strings.toolsHubTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        items(entries, key = { it.route }) { item ->
            MayaGlowCard(
                accentColor = item.accent,
                onClick = { onNavigate(item.route) },
                modifier = Modifier.testTag("tool_card_${item.route}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.title,
                        tint = item.accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SubScreenHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("subscreen_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Spacer(Modifier.width(6.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun PhoneHubScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val strings = LocalMayaStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val cacheProgress by viewModel.cacheProgress.collectAsStateWithLifecycle()
    val isAccessibilityReady = viewModel.phoneController.isAccessibilityReady()
    var phoneStatus by remember { mutableStateOf("") }
    var musicQuery by remember { mutableStateOf("") }
    var waMessage by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(strings.phoneHubTitle, onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MayaGlowCard(accentColor = MayaViolet) {
                    Text(strings.cacheCleanerTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (cacheProgress.isRunning) {
                            "${strings.cacheRunning} ${cacheProgress.cleanedCount}/${cacheProgress.totalCount} · ${cacheProgress.currentAppName}"
                        } else {
                            cacheProgress.lastSummary.ifBlank { strings.cacheCleanerSubtitle }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isAccessibilityReady) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = strings.accessibilityRequiredHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { viewModel.phoneController.openSystemSettings("accessibility") },
                                    modifier = Modifier.testTag("open_accessibility_settings_button")
                                ) {
                                    Text(strings.openAccessibility)
                                }
                            }
                        }
                    }
                    if (cacheProgress.isRunning && cacheProgress.totalCount > 0) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { cacheProgress.cleanedCount.toFloat() / cacheProgress.totalCount.toFloat() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { viewModel.startCacheCleaner() },
                            enabled = !cacheProgress.isRunning,
                            modifier = Modifier.weight(1f).testTag("phone_hub_clear_cache_button")
                        ) {
                            Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.runCacheCleaner)
                        }
                        if (cacheProgress.isRunning) {
                            Button(
                                onClick = { viewModel.stopCacheCleaner() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                                modifier = Modifier.testTag("phone_hub_stop_cache_button")
                            ) {
                                Icon(Icons.Filled.Stop, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(strings.stopCacheCleaner)
                            }
                        }
                    }
                }
            }

            if (phoneStatus.isNotBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = phoneStatus,
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            item {
                MayaGlowCard(accentColor = MayaCyan) {
                    Text("Quick Device Shortcuts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { phoneStatus = viewModel.phoneController.toggleFlashlight().message },
                            modifier = Modifier.weight(1f).testTag("toggle_flashlight_button")
                        ) {
                            Icon(Icons.Filled.FlashlightOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Torch")
                        }
                        FilledTonalButton(
                            onClick = { phoneStatus = viewModel.phoneController.setAlarm(7, 0).message },
                            modifier = Modifier.weight(1f).testTag("quick_alarm_button")
                        ) {
                            Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("7:00 Alarm")
                        }
                        FilledTonalButton(
                            onClick = { phoneStatus = viewModel.phoneController.startTimer(300).message },
                            modifier = Modifier.weight(1f).testTag("quick_timer_button")
                        ) {
                            Text("5m Timer")
                        }
                    }
                }
            }

            item {
                MayaGlowCard {
                    Text("Music & WhatsApp", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MusicAppChoice.entries.forEach { choice ->
                            AssistChip(
                                onClick = { viewModel.setMusicApp(choice) },
                                label = {
                                    Text(
                                        text = if (settings.preferredMusicApp == choice) "✓ ${choice.label}" else choice.label
                                    )
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = musicQuery,
                            onValueChange = { musicQuery = it },
                            placeholder = { Text("Song or artist...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                phoneStatus = viewModel.phoneController.playMusicQuery(musicQuery, settings.preferredMusicApp).message
                            },
                            enabled = musicQuery.isNotBlank()
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Play")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = waMessage,
                            onValueChange = { waMessage = it },
                            placeholder = { Text("WhatsApp message draft...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                phoneStatus = viewModel.phoneController.openWhatsAppMessage("", waMessage).message
                            },
                            enabled = waMessage.isNotBlank()
                        ) {
                            Text("WhatsApp")
                        }
                    }
                }
            }

            item {
                Text("Built-in Voice Tasks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(BuiltInTasks.list(settings.language), key = { it.id }) { task ->
                MayaGlowCard {
                    Text(task.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("“${task.triggerPhrase}”", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Text(task.actionSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserHelperScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val strings = LocalMayaStrings.current
    val defaultUrl = "https://lite.duckduckgo.com/lite/"
    var urlInput by remember { mutableStateOf(defaultUrl) }
    var loadingProgress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler(enabled = webViewRef?.canGoBack() == true) {
        webViewRef?.goBack()
    }
    BackHandler(enabled = webViewRef?.canGoBack() != true) {
        onBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    fun resolveNavigationUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return defaultUrl
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        if (trimmed.contains(".") && !trimmed.contains(" ")) return "https://$trimmed"
        return "https://lite.duckduckgo.com/lite/?q=${Uri.encode(trimmed)}"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(strings.browserHelperTitle, onBack)

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                singleLine = true,
                placeholder = { Text("Search or URL...") },
                modifier = Modifier.weight(1f).testTag("browser_url_input")
            )
            IconButton(
                onClick = {
                    val target = resolveNavigationUrl(urlInput)
                    urlInput = target
                    webViewRef?.loadUrl(target)
                },
                modifier = Modifier.testTag("browser_go_button")
            ) {
                Icon(Icons.Filled.Search, contentDescription = "Go")
            }
            IconButton(onClick = { webViewRef?.reload() }) {
                Icon(Icons.Filled.Refresh, contentDescription = strings.refresh)
            }
        }

        if (loadingProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadingProgress / 100f },
                modifier = Modifier.fillMaxWidth()
            )
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            loadingProgress = newProgress
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            if (!url.isNullOrBlank() && url != "about:blank") {
                                urlInput = url
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            loadingProgress = 100
                            if (!url.isNullOrBlank() && url != "about:blank") {
                                urlInput = url
                            }
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val u = request?.url ?: return false
                            val scheme = u.scheme.orEmpty().lowercase()
                            if (scheme == "http" || scheme == "https") return false
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                            return true
                        }
                    }
                    loadUrl(defaultUrl)
                    webViewRef = this
                }
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CodingStudioScreen(
    viewModel: MayaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val strings = LocalMayaStrings.current
    val clipboard = LocalClipboardManager.current
    val toolState by viewModel.toolUiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var codePrompt by remember { mutableStateOf("") }
    var showHtmlPreview by remember { mutableStateOf(false) }

    val extractedHtml = remember(toolState.output) {
        val raw = toolState.output
        val match = Regex("```html\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE).find(raw)
        match?.groupValues?.getOrNull(1)?.trim()
            ?: raw.takeIf { it.contains("<html", ignoreCase = true) || it.contains("<!doctype", ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(strings.codingStudioTitle, onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = codePrompt,
                    onValueChange = { codePrompt = it },
                    label = { Text("Describe app, Kotlin code, or HTML page") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("coding_prompt_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            showHtmlPreview = false
                            val prefix = when (settings.language) {
                                AppLanguage.BANGLA -> "কোড লিখে দাও এবং HTML হলে ```html ব্লকে সম্পূর্ণ এক-ফাইল কোড দাও:\n"
                                AppLanguage.HINDI -> "साफ़ कोड लिखें, और यदि वेब UI हो तो ```html ब्लॉक में पूरा कोड दें:\n"
                                AppLanguage.ENGLISH -> "Write clean production code; if web UI, wrap full single-file HTML in ```html:\n"
                            }
                            viewModel.runToolPrompt(prefix + codePrompt)
                        },
                        enabled = codePrompt.isNotBlank() && !toolState.isLoading,
                        modifier = Modifier.weight(1f).testTag("coding_generate_button")
                    ) {
                        if (toolState.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Generate Code")
                        }
                    }
                    if (!extractedHtml.isNullOrBlank()) {
                        FilledTonalButton(
                            onClick = { showHtmlPreview = !showHtmlPreview },
                            modifier = Modifier.testTag("coding_preview_toggle_button")
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (showHtmlPreview) "Code" else "Preview")
                        }
                    }
                }
            }

            if (!toolState.error.isNullOrBlank()) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                        Text(toolState.error.orEmpty(), modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }

            if (toolState.output.isNotBlank()) {
                item {
                    if (showHtmlPreview && !extractedHtml.isNullOrBlank()) {
                        MayaGlowCard(accentColor = MayaCyan) {
                            AndroidView(
                                modifier = Modifier.fillMaxWidth().height(380.dp),
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        this.settings.javaScriptEnabled = true
                                        this.settings.allowFileAccess = false
                                        loadDataWithBaseURL("about:blank", extractedHtml, "text/html", "utf-8", null)
                                    }
                                },
                                update = { web ->
                                    web.loadDataWithBaseURL("about:blank", extractedHtml, "text/html", "utf-8", null)
                                }
                            )
                        }
                    } else {
                        MayaGlowCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Output", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(toolState.output)) }) {
                                    Text("Copy")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = toolState.output,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                            )
                        }
                    }
                }
            }
        }
    }
}
