package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.FrostedCard
import com.example.ui.components.MayaAtmosphericBackground
import com.example.ui.i18n.LocalMayaStrings
import kotlinx.coroutines.launch

private const val GOOGLE_AI_STUDIO_KEY_URL = "https://aistudio.google.com/apikey"

@Composable
fun MayaSetupFlowScreen(
    assistantName: String = "Maya",
    initialApiKey: String = "",
    initialStep: Int = 1,
    isFromSettings: Boolean = false,
    onVerifyAndSaveKey: suspend (String) -> Result<String>,
    onFinishSetup: () -> Unit,
    onBackFromSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var step by remember(initialStep) { mutableIntStateOf(initialStep.coerceIn(1, 3)) }

    BackHandler(enabled = isFromSettings || step > 1) {
        if (step > 1 && !(isFromSettings && step == 2)) {
            step -= 1
        } else if (isFromSettings) {
            onBackFromSettings?.invoke()
        }
    }

    MayaAtmosphericBackground(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                MayaSetupHeader(step = step, totalSteps = 3, assistantName = assistantName)
                Spacer(modifier = Modifier.height(16.dp))

                when (step) {
                    1 -> SetupStepApiKey(
                        assistantName = assistantName,
                        initialApiKey = initialApiKey,
                        onVerifyAndSaveKey = onVerifyAndSaveKey,
                        onAdvance = { step = 2 },
                        modifier = Modifier.weight(1f)
                    )
                    2 -> SetupStepPermissions(
                        assistantName = assistantName,
                        onAdvance = { step = 3 },
                        modifier = Modifier.weight(1f)
                    )
                    else -> SetupStepBackground(
                        assistantName = assistantName,
                        onDone = onFinishSetup,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupStepApiKey(
    assistantName: String,
    initialApiKey: String,
    onVerifyAndSaveKey: suspend (String) -> Result<String>,
    onAdvance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val strings = LocalMayaStrings.current

    var keyInput by remember(initialApiKey) { mutableStateOf(initialApiKey) }
    var showKey by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun saveAndContinue() {
        if (isSaving) return
        val candidate = keyInput.trim()
        if (candidate.isBlank()) {
            errorMsg = strings.setupEmptyKeyError
            return
        }
        errorMsg = null
        isSaving = true
        scope.launch {
            val res = onVerifyAndSaveKey(candidate)
            isSaving = false
            res.onSuccess { onAdvance() }
                .onFailure { err -> errorMsg = err.localizedMessage ?: strings.setupInvalidKeyError }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.setupStep1Title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = strings.setupStep1Body(assistantName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val instructions = strings.setupStep1Instructions(assistantName)
            instructions.forEachIndexed { idx, line ->
                Row(verticalAlignment = Alignment.Top) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        modifier = Modifier.size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            MayaWhitePillButton(
                text = strings.setupFreeKeyButton,
                icon = Icons.AutoMirrored.Filled.OpenInNew,
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(GOOGLE_AI_STUDIO_KEY_URL))
                        )
                    }.onFailure {
                        errorMsg = strings.setupBrowserError(GOOGLE_AI_STUDIO_KEY_URL)
                    }
                },
                modifier = Modifier.testTag("create_api_key_button")
            )

            FrostedCard(cornerRadius = 22.dp) {
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = {
                        keyInput = it
                        if (errorMsg != null) errorMsg = null
                    },
                    placeholder = { Text(strings.setupKeyPlaceholder) },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { saveAndContinue() }),
                    trailingIcon = {
                        IconButton(
                            onClick = { showKey = !showKey },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showKey) strings.hideKeyDesc else strings.showKeyDesc,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_key_setup_input")
                )
            }

            MayaWhitePillButton(
                text = strings.setupPasteKeyButton,
                icon = Icons.Default.Key,
                onClick = {
                    val clipText = clipboard.getText()?.text?.trim().orEmpty()
                    if (clipText.isNotBlank()) {
                        keyInput = clipText
                        errorMsg = null
                    } else {
                        errorMsg = strings.setupEmptyClipError
                    }
                },
                modifier = Modifier.testTag("paste_api_key_button")
            )

            AnimatedVisibility(visible = !errorMsg.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            Text(
                text = strings.setupKeyPrivacyNote(assistantName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (isSaving) {
            Surface(
                shape = RoundedCornerShape(27.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(strings.setupCheckingKey, color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        } else {
            MayaPrimaryGradientButton(
                text = strings.setupSaveAndNext,
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                onClick = { saveAndContinue() },
                modifier = Modifier.testTag("save_api_key_setup_button")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = {
                if (initialApiKey.isNotBlank()) onAdvance() else saveAndContinue()
            }) {
                Text(strings.setupAlreadyAddedKey, style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onAdvance) {
                Text(strings.setupSkipForNow, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SetupStepPermissions(
    assistantName: String,
    onAdvance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalMayaStrings.current
    var refreshTick by remember { mutableIntStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val multiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshTick++
    }
    val singleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        refreshTick++
    }

    val micGranted = remember(refreshTick) { hasRuntimePermission(context, Manifest.permission.RECORD_AUDIO) }
    val camGranted = remember(refreshTick) { hasRuntimePermission(context, Manifest.permission.CAMERA) }
    val callGranted = remember(refreshTick) { hasRuntimePermission(context, Manifest.permission.CALL_PHONE) }
    val contactsGranted = remember(refreshTick) { hasRuntimePermission(context, Manifest.permission.READ_CONTACTS) }
    val smsGranted = remember(refreshTick) { hasRuntimePermission(context, Manifest.permission.SEND_SMS) }
    val locationGranted = remember(refreshTick) {
        hasRuntimePermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
            hasRuntimePermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    val phoneStateGranted = remember(refreshTick) {
        hasRuntimePermission(context, Manifest.permission.READ_PHONE_STATE) &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || hasRuntimePermission(context, Manifest.permission.ANSWER_PHONE_CALLS))
    }
    val notifGranted = remember(refreshTick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            hasRuntimePermission(context, Manifest.permission.POST_NOTIFICATIONS)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.setupStep2Title(assistantName),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = strings.setupStep2Body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SetupPermissionCard(
                icon = Icons.Default.Mic,
                title = strings.setupPermMicTitle,
                description = strings.setupPermMicDesc(assistantName),
                isGranted = micGranted,
                onClick = { singleLauncher.launch(Manifest.permission.RECORD_AUDIO) }
            )
            SetupPermissionCard(
                icon = Icons.Default.CameraAlt,
                title = strings.setupPermCamTitle,
                description = strings.setupPermCamDesc,
                isGranted = camGranted,
                onClick = { singleLauncher.launch(Manifest.permission.CAMERA) }
            )
            SetupPermissionCard(
                icon = Icons.Default.Call,
                title = strings.setupPermCallTitle,
                description = strings.setupPermCallDesc,
                isGranted = callGranted,
                onClick = { singleLauncher.launch(Manifest.permission.CALL_PHONE) }
            )
            SetupPermissionCard(
                icon = Icons.Default.Contacts,
                title = strings.setupPermContactsTitle,
                description = strings.setupPermContactsDesc,
                isGranted = contactsGranted,
                onClick = { singleLauncher.launch(Manifest.permission.READ_CONTACTS) }
            )
            SetupPermissionCard(
                icon = Icons.Default.Sms,
                title = strings.setupPermSmsTitle,
                description = strings.setupPermSmsDesc,
                isGranted = smsGranted,
                onClick = { singleLauncher.launch(Manifest.permission.SEND_SMS) }
            )
            SetupPermissionCard(
                icon = Icons.Default.LocationOn,
                title = strings.setupPermLocTitle,
                description = strings.setupPermLocDesc,
                isGranted = locationGranted,
                onClick = {
                    multiLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            )
            SetupPermissionCard(
                icon = Icons.Default.HeadsetMic,
                title = strings.setupPermPhoneStateTitle,
                description = strings.setupPermPhoneStateDesc,
                isGranted = phoneStateGranted,
                onClick = {
                    val perms = buildList {
                        add(Manifest.permission.READ_PHONE_STATE)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            add(Manifest.permission.ANSWER_PHONE_CALLS)
                        }
                    }.toTypedArray()
                    multiLauncher.launch(perms)
                }
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                SetupPermissionCard(
                    icon = Icons.Default.Notifications,
                    title = strings.setupPermNotifTitle,
                    description = strings.setupPermNotifDesc,
                    isGranted = notifGranted,
                    onClick = { singleLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Spacer(modifier = Modifier.height(10.dp))

        MayaPrimaryGradientButton(
            text = strings.setupAllowAllButton,
            icon = Icons.Default.Check,
            onClick = {
                val needed = collectAllSetupRuntimePermissions()
                    .filterNot { hasRuntimePermission(context, it) }
                if (needed.isNotEmpty()) {
                    multiLauncher.launch(needed.toTypedArray())
                } else {
                    refreshTick++
                }
            },
            modifier = Modifier.testTag("allow_all_permissions_button")
        )

        Spacer(modifier = Modifier.height(10.dp))

        MayaPrimaryGradientButton(
            text = strings.setupNextButton,
            icon = Icons.AutoMirrored.Filled.ArrowForward,
            enabled = micGranted,
            onClick = onAdvance,
            modifier = Modifier.testTag("permissions_next_button")
        )

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (micGranted) strings.setupMicReadyHint else strings.setupPermMicDesc(assistantName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SetupStepBackground(
    assistantName: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalMayaStrings.current
    var snapshot by remember { mutableStateOf(readBackgroundSetupSnapshot(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = readBackgroundSetupSnapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        snapshot = readBackgroundSetupSnapshot(context)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.setupStep3Title(assistantName),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = strings.setupStep3Body(assistantName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SetupPermissionCard(
                icon = Icons.Default.BatteryChargingFull,
                title = strings.batterySaverTitle,
                description = strings.batterySaverSub,
                isGranted = snapshot.batteryUnrestricted,
                onClick = { openBatteryOptimizationSettings(context) }
            )
            SetupPermissionCard(
                icon = Icons.Default.Visibility,
                title = strings.setupOverlayTitle(assistantName),
                description = strings.setupOverlayDesc(assistantName),
                isGranted = snapshot.overlayPermission,
                onClick = { openOverlayPermissionSettings(context) }
            )
            SetupPermissionCard(
                icon = Icons.Default.Notifications,
                title = strings.setupNotifReaderTitle,
                description = strings.setupNotifReaderDesc(assistantName),
                isGranted = snapshot.notificationAccess,
                onClick = { openNotificationListenerSettings(context) }
            )
            SetupPermissionCard(
                icon = Icons.Default.AccessibilityNew,
                title = strings.setupAccTitle(assistantName),
                description = strings.setupAccDesc(assistantName),
                isGranted = snapshot.accessibilityEnabled,
                onClick = { openAccessibilitySettings(context) }
            )
            SetupPermissionCard(
                icon = Icons.Default.SupportAgent,
                title = strings.settingsAssistantTitle,
                description = strings.setupOverlayDesc(assistantName),
                isGranted = snapshot.defaultAssistant,
                onClick = {
                    val roleIntent = openDefaultAssistantSettings(context)
                    if (roleIntent != null) {
                        runCatching { roleLauncher.launch(roleIntent) }
                    }
                }
            )

            Spacer(modifier = Modifier.height(6.dp))
        }

        Spacer(modifier = Modifier.height(10.dp))

        MayaPrimaryGradientButton(
            text = strings.setupFinishButton(assistantName),
            icon = Icons.Default.Check,
            enabled = snapshot.batteryUnrestricted,
            onClick = onDone,
            modifier = Modifier.testTag("setup_done_button")
        )

        Spacer(modifier = Modifier.height(4.dp))
        if (!snapshot.batteryUnrestricted) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = onDone) {
                    Text(strings.setupSkipForNow, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
