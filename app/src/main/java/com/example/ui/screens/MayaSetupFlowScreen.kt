package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppLanguage
import com.example.model.UserGender
import com.example.model.VoiceCatalog
import com.example.ui.components.MayaGlowCard
import com.example.ui.i18n.LocalMayaStrings
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaRose
import com.example.ui.theme.MayaViolet
import com.example.viewmodel.MayaViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MayaSetupFlowScreen(
    viewModel: MayaViewModel,
    onComplete: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    BackHandler(enabled = onBack != null) { onBack?.invoke() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = LocalMayaStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()

    var name by remember { mutableStateOf(settings.userName) }
    var apiKeyInput by remember { mutableStateOf(settings.customApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var apiKeySavedMsg by remember { mutableStateOf<String?>(null) }
    var permRefreshTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(settings.userName) {
        if (name.isBlank() && settings.userName.isNotBlank()) {
            name = settings.userName
        }
    }
    LaunchedEffect(settings.customApiKey) {
        if (apiKeyInput.isBlank() && settings.customApiKey.isNotBlank()) {
            apiKeyInput = settings.customApiKey
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permRefreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { permRefreshTick++ }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { permRefreshTick++ }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { permRefreshTick++ }

    val multiPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permRefreshTick++ }

    val micGranted = remember(permRefreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }
    val cameraGranted = remember(permRefreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
    }
    val notifGranted = remember(permRefreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
    }
    val accessibilityReady = remember(permRefreshTick) {
        viewModel.phoneController.isAccessibilityReady()
    }
    val overlayGranted = remember(permRefreshTick) {
        Settings.canDrawOverlays(context)
    }
    val notifListenerGranted = remember(permRefreshTick) {
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }

    val lang = settings.language
    val hasApiKey = apiKeyInput.isNotBlank()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (onBack != null && settings.setupCompleted) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("setup_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = MayaSetupDefaults.greetingSample(lang, name),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when (lang) {
                            AppLanguage.BANGLA -> "প্রথমে আপনার Gemini API Key দিন ও জরুরি পারমিশনগুলো চালু করুন — তাহলেই মায়া মিষ্টি কণ্ঠে ও পূর্ণ ক্ষমতায় কাজ করবে।"
                            AppLanguage.HINDI -> "पहले अपनी Gemini API Key जोड़ें और ज़रूरी अनुमतियाँ चालू करें — तभी माया मीठी आवाज़ में काम करेगी।"
                            AppLanguage.ENGLISH -> "Add your Gemini API key and grant permissions up front so Maya speaks in her natural neural voice and runs smoothly."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (settings.setupCompleted) {
                    TextButton(onClick = onComplete, modifier = Modifier.testTag("setup_skip_to_home_button")) {
                        Text(strings.tabHome)
                    }
                }
            }
        }

        // 1. Gemini API Key Card (First & Foremost)
        item {
            MayaGlowCard(accentColor = MayaRose) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = MayaRose)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when (lang) {
                            AppLanguage.BANGLA -> "১. Gemini API Key যোগ করুন"
                            AppLanguage.HINDI -> "1. Gemini API Key जोड़ें"
                            AppLanguage.ENGLISH -> "1. Add Gemini API Key"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasApiKey) Color(0xFF1B5E20).copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = when {
                            hasApiKey && lang == AppLanguage.BANGLA -> "✓ Gemini API Key দেওয়া আছে — মায়ার আসল মিষ্টি AI ভয়েস ও চ্যাট প্রস্তুত।"
                            hasApiKey && lang == AppLanguage.HINDI -> "✓ Gemini API Key जुड़ी है — माया की प्यारी AI आवाज़ तैयार है।"
                            hasApiKey -> "✓ Gemini API Key configured — Maya's neural voice & chat are ready."
                            lang == AppLanguage.BANGLA -> "! API Key ছাড়া ফোনের সাধারণ (রোবটিক) Google ভয়েস বাজবে। Google AI Studio Key দিন।"
                            lang == AppLanguage.HINDI -> "! API Key के बिना डिवाइस की सामान्य आवाज़ चलेगी। Google AI Studio Key डालें।"
                            else -> "! Without a Gemini API Key, Maya falls back to device TTS. Paste your AI Studio key below."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasApiKey) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.fillMaxWidth().padding(10.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = {
                        apiKeyInput = it
                        apiKeySavedMsg = null
                    },
                    label = { Text("Gemini API Key (AIza...)") },
                    placeholder = { Text("AIzaSy...") },
                    singleLine = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showApiKey) "Hide API key" else "Show API key"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("setup_api_key_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val trimmed = apiKeyInput.trim()
                            apiKeyInput = trimmed
                            viewModel.saveCustomApiKey(trimmed)
                            apiKeySavedMsg = when (lang) {
                                AppLanguage.BANGLA -> if (trimmed.isNotBlank()) "✓ API Key সেভ হয়েছে!" else "API Key মুছে ফেলা হয়েছে"
                                AppLanguage.HINDI -> if (trimmed.isNotBlank()) "✓ API Key सेव हो गई!" else "API Key हटाई गई"
                                AppLanguage.ENGLISH -> if (trimmed.isNotBlank()) "✓ API Key saved!" else "API Key cleared"
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("setup_save_api_key_button")
                    ) {
                        Text(
                            when (lang) {
                                AppLanguage.BANGLA -> "Key সেভ করুন"
                                AppLanguage.HINDI -> "Key सेव करें"
                                AppLanguage.ENGLISH -> "Save Key"
                            }
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.previewVoiceWithKey(settings.voiceId, apiKeyInput)
                        },
                        modifier = Modifier.height(48.dp).testTag("setup_test_voice_button")
                    ) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.testVoice)
                    }
                }
                if (!apiKeySavedMsg.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = apiKeySavedMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF2E7D32),
                        fontWeight = FontWeight.Medium
                    )
                }
                if (!voiceError.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = voiceError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // 2. All Required Permissions Up-Front
        item {
            MayaGlowCard(accentColor = MayaCyan) {
                Text(
                    text = when (lang) {
                        AppLanguage.BANGLA -> "২. জরুরি পারমিশনসমূহ (সব সামনেই)"
                        AppLanguage.HINDI -> "2. ज़रूरी अनुमतियाँ (Permissions)"
                        AppLanguage.ENGLISH -> "2. Essential Permissions"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when (lang) {
                        AppLanguage.BANGLA -> "ভয়েস কল, স্ক্রিন কন্ট্রোল ও ক্যাশ পরিষ্কারের জন্য নিচের পারমিশনগুলো অন করুন:"
                        AppLanguage.HINDI -> "वॉइस कॉल, स्क्रीन कंट्रोल और कैश क्लीन के लिए ये अनुमतियाँ चालू करें:"
                        else -> "Grant these permissions so Maya can hear you, see scans, and control phone tasks:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                PermissionRowItem(
                    icon = Icons.Filled.Mic,
                    title = when (lang) {
                        AppLanguage.BANGLA -> "মাইক্রোফোন (Microphone)"
                        AppLanguage.HINDI -> "माइक्रोफ़ोन (Microphone)"
                        AppLanguage.ENGLISH -> "Microphone"
                    },
                    subtitle = when (lang) {
                        AppLanguage.BANGLA -> "ভয়েস চ্যাট ও লাইভ কলের জন্য"
                        AppLanguage.HINDI -> "वॉइस चैट और लाइव कॉल के लिए"
                        AppLanguage.ENGLISH -> "For voice input and Live Calls"
                    },
                    granted = micGranted,
                    onGrantClick = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    testTag = "perm_mic_button",
                    lang = lang
                )

                PermissionRowItem(
                    icon = Icons.Filled.CameraAlt,
                    title = when (lang) {
                        AppLanguage.BANGLA -> "ক্যামেরা (Camera)"
                        AppLanguage.HINDI -> "कैमरा (Camera)"
                        AppLanguage.ENGLISH -> "Camera"
                    },
                    subtitle = when (lang) {
                        AppLanguage.BANGLA -> "লাইভ ভিডিও কল ও স্ক্যানের জন্য"
                        AppLanguage.HINDI -> "लाइव वीडियो कॉल और स्कैन के लिए"
                        AppLanguage.ENGLISH -> "For video calls and live scan"
                    },
                    granted = cameraGranted,
                    onGrantClick = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                    testTag = "perm_camera_button",
                    lang = lang
                )

                PermissionRowItem(
                    icon = Icons.Filled.Notifications,
                    title = when (lang) {
                        AppLanguage.BANGLA -> "নোটিফিকেশন (Notifications)"
                        AppLanguage.HINDI -> "नोटिफिकेशन (Notifications)"
                        AppLanguage.ENGLISH -> "Notifications"
                    },
                    subtitle = when (lang) {
                        AppLanguage.BANGLA -> "কল ও ব্যাকগ্রাউন্ড স্ট্যাটাসের জন্য"
                        AppLanguage.HINDI -> "कॉल और बैकग्राउंड स्टेटस के लिए"
                        AppLanguage.ENGLISH -> "For Live Calls and status alerts"
                    },
                    granted = notifGranted,
                    onGrantClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    testTag = "perm_notif_button",
                    lang = lang
                )

                PermissionRowItem(
                    icon = Icons.Filled.AccessibilityNew,
                    title = when (lang) {
                        AppLanguage.BANGLA -> "অ্যাক্সেসিবিলিটি সার্ভিস (Accessibility)"
                        AppLanguage.HINDI -> "एक्सेसिबिलिटी सेवा (Accessibility)"
                        AppLanguage.ENGLISH -> "Accessibility Service"
                    },
                    subtitle = when (lang) {
                        AppLanguage.BANGLA -> "অ্যাপ খোলা, স্ক্রিন ট্যাপ ও অটো ক্যাশ পরিষ্কার"
                        AppLanguage.HINDI -> "ऐप कंट्रोल और ऑटो कैश क्लीन"
                        AppLanguage.ENGLISH -> "Hands-free control & auto cache cleaner"
                    },
                    granted = accessibilityReady,
                    onGrantClick = { viewModel.phoneController.openSystemSettings("accessibility") },
                    testTag = "perm_accessibility_button",
                    lang = lang
                )

                PermissionRowItem(
                    icon = Icons.Filled.Layers,
                    title = when (lang) {
                        AppLanguage.BANGLA -> "স্ক্রিনের ওপর প্রদর্শন (Overlay)"
                        AppLanguage.HINDI -> "ओवरले अनुमति (Display Over Apps)"
                        AppLanguage.ENGLISH -> "Display Over Other Apps"
                    },
                    subtitle = when (lang) {
                        AppLanguage.BANGLA -> "পপআপ ও ফ্লোটিং স্ক্রিন অ্যাসিস্ট্যান্ট"
                        AppLanguage.HINDI -> "पॉपअप और फ्लोटिंग असिस्टेंट के लिए"
                        AppLanguage.ENGLISH -> "For floating assistant overlay"
                    },
                    granted = overlayGranted,
                    onGrantClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                    },
                    testTag = "perm_overlay_button",
                    lang = lang
                )

                PermissionRowItem(
                    icon = Icons.Filled.NotificationsActive,
                    title = when (lang) {
                        AppLanguage.BANGLA -> "নোটিফিকেশন রিডার (ঐচ্ছিক)"
                        AppLanguage.HINDI -> "नोटिफिकेशन रीडर (वैकल्पिक)"
                        AppLanguage.ENGLISH -> "Notification Reader (Optional)"
                    },
                    subtitle = when (lang) {
                        AppLanguage.BANGLA -> "আগত মেসেজ পড়ে শোনানোর জন্য"
                        AppLanguage.HINDI -> "आने वाले मैसेज पढ़कर सुनाने के लिए"
                        AppLanguage.ENGLISH -> "Read incoming notifications aloud"
                    },
                    granted = notifListenerGranted,
                    onGrantClick = { viewModel.phoneController.openSystemSettings("notifications") },
                    testTag = "perm_notif_listener_button",
                    lang = lang
                )

                if (!micGranted || !cameraGranted || !notifGranted) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            val list = buildList {
                                if (!micGranted) add(Manifest.permission.RECORD_AUDIO)
                                if (!cameraGranted) add(Manifest.permission.CAMERA)
                                if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            if (list.isNotEmpty()) {
                                multiPermLauncher.launch(list.toTypedArray())
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("perm_grant_all_runtime_button")
                    ) {
                        Text(
                            when (lang) {
                                AppLanguage.BANGLA -> "মাইক্রোফোন, ক্যামেরা ও নোটিফিকেশন একসাথে দিন"
                                AppLanguage.HINDI -> "माइक, कैमरा और नोटिफिकेशन एक साथ दें"
                                AppLanguage.ENGLISH -> "Grant Mic, Camera & Notifications"
                            }
                        )
                    }
                }
            }
        }

        // 3. Language, Name & Cute Voice Selector
        item {
            MayaGlowCard(accentColor = MayaViolet) {
                Text(
                    text = when (lang) {
                        AppLanguage.BANGLA -> "৩. আপনার নাম, ভাষা ও মায়ার কণ্ঠ"
                        AppLanguage.HINDI -> "3. आपका नाम, भाषा और माया की आवाज़"
                        AppLanguage.ENGLISH -> "3. Your Name, Language & Maya's Voice"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.yourNameHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("setup_name_input")
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppLanguage.entries.forEach { appLang ->
                        FilterChip(
                            selected = settings.language == appLang,
                            onClick = { viewModel.setLanguage(appLang) },
                            label = { Text(appLang.displayName) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = MayaRose, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.voiceStudioTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoiceCatalog.cuteFemaleVoices.take(5).forEach { voice ->
                        FilterChip(
                            selected = settings.voiceId == voice.id,
                            onClick = {
                                viewModel.selectVoice(voice.id)
                                viewModel.previewVoiceWithKey(voice.id, apiKeyInput)
                            },
                            label = { Text(voice.localizedName(lang)) }
                        )
                    }
                }
            }
        }

        // 4. Primary Complete Setup CTA
        item {
            Button(
                onClick = {
                    val trimmedKey = apiKeyInput.trim()
                    viewModel.saveCustomApiKey(trimmedKey)
                    if (name.isNotBlank()) {
                        viewModel.updatePersonalProfile(name.trim(), UserGender.OTHER, settings.userBio)
                    }
                    viewModel.completeSetup()
                    onComplete()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("complete_setup_button")
            ) {
                Text(
                    text = when (lang) {
                        AppLanguage.BANGLA -> "সেভ করে মায়া শুরু করুন"
                        AppLanguage.HINDI -> "सेव करके माया शुरू करें"
                        AppLanguage.ENGLISH -> "Save & Start Maya"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PermissionRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onGrantClick: () -> Unit,
    testTag: String,
    lang: AppLanguage
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (granted) Color(0xFF2E7D32) else MayaCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (granted) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Granted",
                        tint = Color(0xFF2E7D32),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = when (lang) {
                            AppLanguage.BANGLA -> "চালু"
                            AppLanguage.HINDI -> "चालू"
                            AppLanguage.ENGLISH -> "On"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF2E7D32),
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onGrantClick,
                    modifier = Modifier.height(48.dp).testTag(testTag)
                ) {
                    Text(
                        text = when (lang) {
                            AppLanguage.BANGLA -> "চালু করুন"
                            AppLanguage.HINDI -> "चालू करें"
                            AppLanguage.ENGLISH -> "Allow"
                        }
                    )
                }
            }
        }
    }
}
