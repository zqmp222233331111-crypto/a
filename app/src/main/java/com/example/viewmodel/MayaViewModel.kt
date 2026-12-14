package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiStreamEvent
import com.example.data.ai.FirebaseAiRepository
import com.example.data.ai.GeminiLiveCallManager
import com.example.data.ai.LiveCallUiState
import com.example.data.ai.LiveWebSearchService
import com.example.data.ai.MayaToolExecutor
import com.example.data.ai.RestChatTurn
import com.example.data.ai.VoiceAudioFilter
import com.example.data.ai.VoiceSpeaker
import com.example.data.avatar.AvatarStudioBridge
import com.example.data.avatar.AvatarStudioCatalog
import com.example.data.avatar.AvatarStudioRepository
import com.example.data.avatar.AvatarStudioUiState
import com.example.data.backup.BackupManager
import com.example.data.backup.ChatBackupItem
import com.example.data.backup.JournalBackupItem
import com.example.data.backup.MayaBackupPayload
import com.example.data.backup.MemoryBackupItem
import com.example.data.backup.RuleBackupItem
import com.example.data.connectors.ConnectorsRepository
import com.example.data.connectors.GitHubRepoSummary
import com.example.data.device.CacheCleanerProgress
import com.example.data.device.DeviceActionResult
import com.example.data.device.PhoneController
import com.example.data.local.LocalMayaRepository
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.remote.ChatMessageDoc
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.JournalDoc
import com.example.data.remote.MayaDataRepository
import com.example.data.remote.MemoryDoc
import com.example.data.remote.RuleDoc
import com.example.data.remote.SkillDoc
import com.example.data.weather.WeatherRepository
import com.example.data.youtube.YouTubeStudioRepository
import com.example.model.AppLanguage
import com.example.model.AssistantPersona
import com.example.model.AvatarAction
import com.example.model.AvatarCameraPreset
import com.example.model.BuiltInPlaybooks
import com.example.model.BuiltInTasks
import com.example.model.CompanionLevel
import com.example.model.MusicAppChoice
import com.example.model.StudioBackdrop
import com.example.model.SubAgentRole
import com.example.model.UserGender
import com.example.model.UserSettings
import com.example.model.VoiceCatalog
import com.example.model.VoiceEngineMode
import com.example.model.WardrobeCategory
import com.example.model.WardrobeItem
import com.example.model.WeatherSummary
import com.example.model.YouTubeChannelInsight
import com.example.service.CapturedNotification
import com.example.service.MayaNotificationListenerService
import com.example.service.MayaScreenRecorderService
import com.example.service.ScreenRecordingState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ToolUiState(
    val isLoading: Boolean = false,
    val output: String = "",
    val error: String? = null
)

class MayaViewModel(
    application: Application,
    @Suppress("unused") private val accountUid: String
) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "MayaViewModel"

        fun factory(application: Application, uid: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MayaViewModel(application, uid) as T
                }
            }
    }

    private val context = application.applicationContext
    private val prefsRepo = UserPreferencesRepository(context)
    private val firestoreRepo = FirestoreRepository(context)
    private val localRepo = LocalMayaRepository(context)
    private val dataRepo = MayaDataRepository(firestoreRepo, localRepo)
    private val weatherRepo = WeatherRepository()
    private val liveSearchService = LiveWebSearchService(weatherRepo)
    private val youTubeRepo = YouTubeStudioRepository(liveSearchService)
    val phoneController = PhoneController(context)
    private val toolExecutor = MayaToolExecutor(weatherRepo, liveSearchService, phoneController, youTubeRepo)
    private val aiRepo = FirebaseAiRepository(toolExecutor = toolExecutor)
    val voiceSpeaker = VoiceSpeaker(context)
    val liveCallManager = GeminiLiveCallManager(context, toolExecutor)
    private val backupManager = BackupManager()
    private val connectorsRepo = ConnectorsRepository()
    private val avatarRepo = AvatarStudioRepository(context)

    val initialSettingsReady: StateFlow<UserSettings?> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val settings: StateFlow<UserSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val voiceError: StateFlow<String?> = voiceSpeaker.lastError

    private val _firestoreError = MutableStateFlow<String?>(null)
    val firestoreError: StateFlow<String?> = _firestoreError.asStateFlow()

    val chatMessages: StateFlow<List<ChatMessageDoc>> = dataRepo.observeChat()
        .catch { err ->
            unwrapFirestoreFlowError(err, "chat")
            emit(
                localRepo.snapshot.value.chat.map {
                    ChatMessageDoc(id = it.id, fromUser = it.fromUser, text = it.text, imageUri = it.imageUri)
                }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryDoc>> = dataRepo.observeMemories()
        .catch { err ->
            unwrapFirestoreFlowError(err, "memories")
            emit(localRepo.snapshot.value.memories.map { MemoryDoc(id = it.id, title = it.title, detail = it.detail, category = it.category) })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val journals: StateFlow<List<JournalDoc>> = dataRepo.observeJournals()
        .catch { err ->
            unwrapFirestoreFlowError(err, "journals")
            emit(localRepo.snapshot.value.journals.map { JournalDoc(id = it.id, title = it.title, content = it.content, mood = it.mood) })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rules: StateFlow<List<RuleDoc>> = dataRepo.observeRules()
        .catch { err ->
            unwrapFirestoreFlowError(err, "rules")
            emit(localRepo.snapshot.value.rules.map { RuleDoc(id = it.id, title = it.title, triggerPhrase = it.triggerPhrase, actionSummary = it.actionSummary) })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val skills: StateFlow<List<SkillDoc>> = dataRepo.observeSkills()
        .catch { err ->
            unwrapFirestoreFlowError(err, "skills")
            emit(localRepo.snapshot.value.skills.map { SkillDoc(id = it.id, title = it.title, category = it.category, instruction = it.instruction, enabled = it.enabled) })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val liveCallState: StateFlow<LiveCallUiState> = liveCallManager.uiState
    val isSpeaking: StateFlow<Boolean> = voiceSpeaker.isSpeaking
    val cacheProgress: StateFlow<CacheCleanerProgress> = phoneController.cacheProgress
    val capturedNotifications: StateFlow<List<CapturedNotification>> = MayaNotificationListenerService.notifications
    val avatarStudioState: StateFlow<AvatarStudioUiState> = AvatarStudioBridge.state
    val recordingState: StateFlow<ScreenRecordingState> = MayaScreenRecorderService.state

    val speechAmplitude: StateFlow<Float> = combine(
        voiceSpeaker.speechAmplitude,
        liveCallManager.speechAmplitude
    ) { ttsAmp, callAmp ->
        maxOf(ttsAmp, callAmp)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0f)

    private val _localWardrobe = MutableStateFlow<List<WardrobeItem>>(emptyList())

    val wardrobeCatalog: StateFlow<List<WardrobeItem>> = combine(
        _localWardrobe,
        dataRepo.observePublicWardrobe()
            .catch { err ->
                unwrapFirestoreFlowError(err, "wardrobe")
                emit(emptyList())
            }
    ) { localList, remoteDocs ->
        val merged = localList + AvatarStudioCatalog.starterOutfits + avatarRepo.mapCloudDocs(remoteDocs)
        AvatarStudioBridge.updateCatalogSnapshot(merged)
        merged
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AvatarStudioCatalog.starterOutfits)

    private val _isChatSending = MutableStateFlow(false)
    val isChatSending: StateFlow<Boolean> = _isChatSending.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _weather = MutableStateFlow<WeatherSummary?>(null)
    val weather: StateFlow<WeatherSummary?> = _weather.asStateFlow()

    private val _weatherLoading = MutableStateFlow(false)
    val weatherLoading: StateFlow<Boolean> = _weatherLoading.asStateFlow()

    private val _toolUiState = MutableStateFlow(ToolUiState())
    val toolUiState: StateFlow<ToolUiState> = _toolUiState.asStateFlow()

    private val _githubRepos = MutableStateFlow<List<GitHubRepoSummary>>(emptyList())
    val githubRepos: StateFlow<List<GitHubRepoSummary>> = _githubRepos.asStateFlow()

    private val _scanResult = MutableStateFlow(ToolUiState())
    val scanResult: StateFlow<ToolUiState> = _scanResult.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _youTubeInsight = MutableStateFlow<YouTubeChannelInsight?>(null)
    val youTubeInsight: StateFlow<YouTubeChannelInsight?> = _youTubeInsight.asStateFlow()

    private val _youTubeAuditState = MutableStateFlow(ToolUiState())
    val youTubeAuditState: StateFlow<ToolUiState> = _youTubeAuditState.asStateFlow()

    private var chatJob: Job? = null
    private var toolJob: Job? = null
    private var scanJob: Job? = null
    private var youtubeJob: Job? = null

    init {
        cleanupOldScanCache()
        syncRemoteProfileToPrefs()
        refreshWeather()
        refreshLocalWardrobe()
    }

    private fun unwrapFirestoreFlowError(error: Throwable, tag: String) {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        val msg = fsErr?.localizedMessage ?: error.localizedMessage
        Log.e(TAG, "Firestore stream error ($tag): $msg", error)
        _firestoreError.value = msg
    }

    private fun syncRemoteProfileToPrefs() {
        viewModelScope.launch {
            dataRepo.observeRemoteProfile()
                .catch { unwrapFirestoreFlowError(it, "profile") }
                .collect { doc ->
                    if (doc != null) {
                        val lang = AppLanguage.fromCode(doc.language)
                        prefsRepo.setLanguage(lang)
                        prefsRepo.updatePersonal(doc.name, UserGender.fromName(doc.gender), doc.bio)
                        prefsRepo.updateAssistantIdentity(
                            doc.assistantName,
                            doc.assistantCallName,
                            AssistantPersona.fromId(doc.persona)
                        )
                        val level = CompanionLevel.fromRaw(doc.companionLevel)
                        if (level == CompanionLevel.CUSTOM) {
                            prefsRepo.setCustomCompanionProfile(doc.customRelationship, doc.customDescription)
                        } else {
                            prefsRepo.setCompanionLevel(level)
                        }
                        prefsRepo.setActiveSubAgent(SubAgentRole.fromRaw(doc.activeSubAgent))
                        prefsRepo.setVoiceConfig(
                            doc.voiceId,
                            doc.voicePitch.toFloat(),
                            doc.voiceSpeed.toFloat(),
                            VoiceEngineMode.fromRaw(doc.voiceEngineMode)
                        )
                        prefsRepo.setPreferredMusicApp(MusicAppChoice.fromName(doc.preferredMusicApp))
                        prefsRepo.setWeatherCity(doc.weatherCity)
                        prefsRepo.setBatterySaver(doc.batterySaver)
                        prefsRepo.setBiometricLock(doc.biometricLock)
                        prefsRepo.setAppLock(doc.appLockEnabled)
                        prefsRepo.setSetupCompleted(doc.setupCompleted)
                        prefsRepo.setYouTubeChannelConfig(
                            url = doc.youtubeChannelUrl,
                            channelId = doc.youtubeChannelId,
                            channelTitle = doc.youtubeChannelTitle,
                            niche = doc.youtubeNiche,
                            oauthConnected = doc.youtubeOAuthConnected
                        )
                    }
                }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
        _chatError.value = null
        _firestoreError.value = null
    }

    fun cleanupBeforeSignOut() {
        liveCallManager.endCall()
        voiceSpeaker.stop()
        chatJob?.cancel()
        toolJob?.cancel()
        scanJob?.cancel()
        youtubeJob?.cancel()
        phoneController.stopCacheCleaner()
    }

    private fun cleanupOldScanCache() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val cutoff = System.currentTimeMillis() - 60 * 60 * 1000L
                context.cacheDir.listFiles { file ->
                    file.name.startsWith("scan_") && file.lastModified() < cutoff
                }?.forEach { it.delete() }
            }
        }
    }

    fun sendChatMessage(
        rawText: String,
        attachedImageUri: Uri? = null,
        speakReply: Boolean = false
    ) {
        val text = rawText.trim()
        if ((text.isBlank() && attachedImageUri == null) || _isChatSending.value) return

        // Handle direct cache cleaner command from chat cleanly without confusion
        val lower = text.lowercase()
        val isCacheCommand = (lower.contains("ক্যাশ") || lower.contains("cache") || lower.contains("कैश")) &&
            (lower.contains("ক্লিয়ার") || lower.contains("পরিষ্কার") || lower.contains("সাফ") ||
                lower.contains("clear") || lower.contains("clean") || lower.contains("साफ"))

        chatJob?.cancel()
        _chatError.value = null
        _isChatSending.value = true
        _streamingReply.value = ""

        chatJob = viewModelScope.launch {
            try {
                // Capture history BEFORE inserting the current user message so AI never sees a duplicate turn!
                val priorHistory = chatMessages.value.map {
                    RestChatTurn(isUser = it.fromUser, text = it.text)
                }

                // Persist Photo Picker image into app-private filesDir so it survives restarts
                val persistentUriString = if (attachedImageUri != null) {
                    copyUriToPrivateChatStorage(attachedImageUri) ?: attachedImageUri.toString()
                } else ""

                val bitmap = if (persistentUriString.isNotBlank()) {
                    loadBitmapSafe(persistentUriString)
                } else null

                dataRepo.addChatMessage(
                    fromUser = true,
                    text = text.ifBlank { "📷" },
                    imageUri = persistentUriString
                )

                if (isCacheCommand) {
                    val result = phoneController.startClearAllAppCaches()
                    val reply = localizeCacheReply(settings.value.language, result)
                    dataRepo.addChatMessage(fromUser = false, text = reply)
                    if (speakReply) voiceSpeaker.speak(reply, settings.value)
                    _isChatSending.value = false
                    return@launch
                }

                val memSummary = buildMemoriesSummary()
                val playbookSummary = buildPlaybooksSummary()
                var completedReply = ""

                aiRepo.streamChat(
                    userMessage = text,
                    history = priorHistory,
                    settings = settings.value,
                    extraMemories = memSummary,
                    extraPlaybooks = playbookSummary,
                    attachedImage = bitmap
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.Chunk -> _streamingReply.value = event.accumulatedText
                        is AiStreamEvent.Completed -> completedReply = event.finalText
                        is AiStreamEvent.Error -> _chatError.value = event.message
                    }
                }

                _streamingReply.value = ""
                if (completedReply.isNotBlank()) {
                    dataRepo.addChatMessage(fromUser = false, text = completedReply)
                    if (speakReply) {
                        voiceSpeaker.speak(completedReply, settings.value)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "sendChatMessage failed", e)
                _chatError.value = e.localizedMessage
            } finally {
                _streamingReply.value = ""
                _isChatSending.value = false
            }
        }
    }

    private suspend fun copyUriToPrivateChatStorage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "chat_images").apply { mkdirs() }
            val dest = File(dir, "img_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { out -> input.copyTo(out) }
            }
            Uri.fromFile(dest).toString()
        }.getOrNull()
    }

    private suspend fun loadBitmapSafe(uriStr: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriStr)
            val stream = if (uri.scheme == "file") {
                File(uri.path.orEmpty()).inputStream()
            } else {
                context.contentResolver.openInputStream(uri)
            }
            stream?.use { raw ->
                val bmp = BitmapFactory.decodeStream(raw) ?: return@runCatching null
                val maxSide = 1024
                if (bmp.width > maxSide || bmp.height > maxSide) {
                    val ratio = minOf(maxSide.toFloat() / bmp.width, maxSide.toFloat() / bmp.height)
                    Bitmap.createScaledBitmap(bmp, (bmp.width * ratio).toInt(), (bmp.height * ratio).toInt(), true)
                } else bmp
            }
        }.getOrNull()
    }

    fun speakText(text: String) = voiceSpeaker.speak(text, settings.value)
    fun stopSpeaking() = voiceSpeaker.stop()

    fun previewVoice(voiceId: String) = previewVoiceWithKey(voiceId, null)

    fun previewVoiceWithKey(voiceId: String, apiKeyOverride: String?) {
        val cleanOverride = apiKeyOverride?.trim()
        if (!cleanOverride.isNullOrBlank()) {
            viewModelScope.launch { prefsRepo.setGeminiApiKey(cleanOverride) }
        }
        val voice = VoiceCatalog.findVoice(voiceId)
        val previewSettings = settings.value.copy(
            voiceId = voice.id,
            voicePitch = voice.pitchMultiplier,
            voiceSpeed = voice.speakingRate,
            voiceEngineMode = VoiceEngineMode.GEMINI_NEURAL,
            customApiKey = cleanOverride?.takeIf { it.isNotBlank() } ?: settings.value.customApiKey
        )
        val sample = when (settings.value.language) {
            AppLanguage.BANGLA -> "হ্যালো! আমি মায়া, তোমার মিষ্টি সাথী। আমার এই কণ্ঠস্বর কি তোমার ভালো লাগছে?"
            AppLanguage.HINDI -> "नमस्ते! मैं माया हूँ, आपकी प्यारी साथी। क्या आपको मेरी यह आवाज़ पसंद आई?"
            AppLanguage.ENGLISH -> "Hi! I'm Maya, your sweet companion. How does my new voice sound?"
        }
        voiceSpeaker.speak(sample, previewSettings)
    }

    fun selectVoice(voiceId: String) {
        val profile = VoiceCatalog.findVoice(voiceId)
        viewModelScope.launch {
            prefsRepo.setVoiceConfig(profile.id, profile.pitchMultiplier, profile.speakingRate, settings.value.voiceEngineMode)
            syncCurrentSettings()
        }
    }

    fun updateVoiceTuning(pitch: Float, speed: Float, mode: VoiceEngineMode) {
        viewModelScope.launch {
            prefsRepo.setVoiceConfig(settings.value.voiceId, pitch, speed, mode)
            syncCurrentSettings()
        }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            prefsRepo.setLanguage(lang)
            syncCurrentSettings()
            refreshWeather()
        }
    }

    fun updatePersonalProfile(name: String, gender: UserGender, bio: String) {
        viewModelScope.launch {
            prefsRepo.updatePersonal(name, gender, bio)
            syncCurrentSettings()
        }
    }

    fun updateAssistantIdentity(assistantName: String, callName: String, persona: AssistantPersona) {
        viewModelScope.launch {
            prefsRepo.updateAssistantIdentity(assistantName, callName, persona)
            syncCurrentSettings()
        }
    }

    fun setCompanionLevel(level: CompanionLevel) {
        viewModelScope.launch {
            prefsRepo.setCompanionLevel(level)
            syncCurrentSettings()
        }
    }

    fun setCustomCompanion(relationship: String, description: String) {
        viewModelScope.launch {
            prefsRepo.setCustomCompanionProfile(relationship, description)
            syncCurrentSettings()
        }
    }

    fun setActiveSubAgent(role: SubAgentRole) {
        viewModelScope.launch {
            prefsRepo.setActiveSubAgent(role)
            syncCurrentSettings()
        }
    }

    fun setMusicApp(choice: MusicAppChoice) {
        viewModelScope.launch {
            prefsRepo.setPreferredMusicApp(choice)
            syncCurrentSettings()
        }
    }

    fun setWeatherCity(city: String) {
        viewModelScope.launch {
            prefsRepo.setWeatherCity(city)
            syncCurrentSettings()
            refreshWeather(city)
        }
    }

    fun setDarkThemeOverride(value: Boolean?) {
        viewModelScope.launch { prefsRepo.setDarkThemeOverride(value) }
    }

    fun setBatterySaver(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setBatterySaver(enabled)
            syncCurrentSettings()
        }
    }

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setBiometricLock(enabled)
            syncCurrentSettings()
        }
    }

    fun setAppLock(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAppLock(enabled)
            syncCurrentSettings()
        }
    }

    fun completeSetup() {
        viewModelScope.launch {
            prefsRepo.setSetupCompleted(true)
            syncCurrentSettings()
        }
    }

    fun saveCustomApiKey(key: String) {
        viewModelScope.launch { prefsRepo.setGeminiApiKey(key.trim()) }
    }

    private suspend fun syncCurrentSettings() {
        val res = dataRepo.syncProfile(settings.value)
        if (res.isFailure) {
            _firestoreError.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun refreshWeather(cityOverride: String? = null) {
        viewModelScope.launch {
            _weatherLoading.value = true
            val query = cityOverride?.takeIf { it.isNotBlank() } ?: settings.value.weatherCity
            val fetched = weatherRepo.fetchWeatherForCity(query, settings.value.language)
            if (fetched != null) {
                _weather.value = fetched
            }
            _weatherLoading.value = false
        }
    }

    fun startLiveCall(startWithVideo: Boolean = false) {
        liveCallManager.startCall(
            settings = settings.value,
            extraMemories = buildMemoriesSummary(),
            extraPlaybooks = buildPlaybooksSummary(),
            startWithVideo = startWithVideo
        )
    }

    fun endLiveCall() = liveCallManager.endCall()

    fun startCacheCleaner(): DeviceActionResult {
        val res = phoneController.startClearAllAppCaches()
        _statusBanner.value = localizeCacheReply(settings.value.language, res)
        return res
    }

    fun stopCacheCleaner() {
        phoneController.stopCacheCleaner()
    }

    fun runToolPrompt(prompt: String) {
        if (prompt.isBlank() || _toolUiState.value.isLoading) return
        toolJob?.cancel()
        toolJob = viewModelScope.launch {
            _toolUiState.value = ToolUiState(isLoading = true)
            val result = aiRepo.generateQuickReply(prompt, settings.value)
            _toolUiState.value = result.fold(
                onSuccess = { ToolUiState(isLoading = false, output = it) },
                onFailure = { ToolUiState(isLoading = false, error = it.localizedMessage ?: "Tool error") }
            )
        }
    }

    fun clearToolResult() {
        _toolUiState.value = ToolUiState()
    }

    fun analyzeScanImage(uri: Uri, questionPrompt: String) {
        if (_scanResult.value.isLoading) return
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _scanResult.value = ToolUiState(isLoading = true)
            val bmp = loadBitmapSafe(uri.toString())
            if (bmp == null) {
                _scanResult.value = ToolUiState(error = "Could not load selected image.")
                return@launch
            }
            val result = aiRepo.generateQuickReply(questionPrompt, settings.value, bmp)
            _scanResult.value = result.fold(
                onSuccess = { ToolUiState(output = it) },
                onFailure = { ToolUiState(error = it.localizedMessage ?: "Scan error") }
            )
        }
    }

    fun searchGitHub(query: String) {
        if (_toolUiState.value.isLoading) return
        toolJob?.cancel()
        toolJob = viewModelScope.launch {
            _toolUiState.value = ToolUiState(isLoading = true)
            val res = connectorsRepo.searchGitHubRepos(query)
            res.fold(
                onSuccess = {
                    _githubRepos.value = it
                    _toolUiState.value = ToolUiState(isLoading = false)
                },
                onFailure = {
                    _toolUiState.value = ToolUiState(isLoading = false, error = it.localizedMessage)
                }
            )
        }
    }

    fun connectYouTubeChannel(rawLinkOrHandle: String, niche: String) {
        if (_youTubeAuditState.value.isLoading) return
        youtubeJob?.cancel()
        youtubeJob = viewModelScope.launch {
            _youTubeAuditState.value = ToolUiState(isLoading = true)
            val cleanLink = rawLinkOrHandle.trim()
            val cleanNiche = niche.trim()
            val res = youTubeRepo.fetchChannelByLinkOrOAuth(cleanLink)
            res.fold(
                onSuccess = { insight ->
                    _youTubeInsight.value = insight
                    prefsRepo.setCompanionLevel(CompanionLevel.YOUTUBE_GROWTH)
                    prefsRepo.setYouTubeChannelConfig(
                        url = insight.channelUrl,
                        channelId = insight.channelId,
                        channelTitle = insight.channelTitle,
                        niche = cleanNiche,
                        oauthConnected = insight.isOAuthAuthenticated || settings.value.youtubeOAuthConnected
                    )
                    syncCurrentSettings()
                    _youTubeAuditState.value = ToolUiState(
                        isLoading = false,
                        output = "${insight.channelTitle} (${insight.recentVideos.size} videos synced)"
                    )
                },
                onFailure = { err ->
                    _youTubeAuditState.value = ToolUiState(
                        isLoading = false,
                        error = err.localizedMessage ?: "Failed to connect YouTube channel."
                    )
                }
            )
        }
    }

    fun onYouTubeOAuthConnected(granted: Boolean) {
        viewModelScope.launch {
            val cur = settings.value
            prefsRepo.setYouTubeChannelConfig(
                url = cur.youtubeChannelUrl,
                channelId = cur.youtubeChannelId,
                channelTitle = cur.youtubeChannelTitle,
                niche = cur.youtubeNiche,
                oauthConnected = granted
            )
            syncCurrentSettings()
            if (granted) {
                connectYouTubeChannel(cur.youtubeChannelUrl, cur.youtubeNiche)
            }
        }
    }

    fun runYouTubeGrowthAudit() {
        if (_youTubeAuditState.value.isLoading) return
        youtubeJob?.cancel()
        youtubeJob = viewModelScope.launch {
            _youTubeAuditState.value = ToolUiState(isLoading = true)
            val cur = settings.value
            val insight = _youTubeInsight.value ?: youTubeRepo.fetchChannelByLinkOrOAuth(cur.youtubeChannelUrl).getOrElse { err ->
                _youTubeAuditState.value = ToolUiState(
                    isLoading = false,
                    error = err.localizedMessage ?: "Please connect a YouTube channel link first."
                )
                return@launch
            }
            _youTubeInsight.value = insight
            val seed = cur.youtubeNiche.ifBlank { insight.channelTitle }
            val viralTrends = youTubeRepo.discoverViralTopics(seed, cur.language)
            val auditRes = aiRepo.generateYouTubeGrowthAudit(insight, viralTrends, cur)
            _youTubeAuditState.value = auditRes.fold(
                onSuccess = { ToolUiState(isLoading = false, output = it) },
                onFailure = { ToolUiState(isLoading = false, error = it.localizedMessage ?: "Audit failed") }
            )
        }
    }

    fun findViralYouTubeTopics(seedTopic: String) {
        if (_youTubeAuditState.value.isLoading) return
        youtubeJob?.cancel()
        youtubeJob = viewModelScope.launch {
            _youTubeAuditState.value = ToolUiState(isLoading = true)
            val topic = seedTopic.ifBlank {
                settings.value.youtubeNiche.ifBlank { settings.value.youtubeChannelTitle }
            }
            val trends = youTubeRepo.discoverViralTopics(topic, settings.value.language)
            _youTubeAuditState.value = ToolUiState(isLoading = false, output = trends)
        }
    }

    fun updateYouTubeVideoDirect(
        videoId: String,
        newTitle: String,
        newTagsCsv: String,
        newDescription: String
    ) {
        if (_youTubeAuditState.value.isLoading) return
        youtubeJob?.cancel()
        youtubeJob = viewModelScope.launch {
            _youTubeAuditState.value = ToolUiState(isLoading = true)
            val tags = newTagsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
            val res = youTubeRepo.updateVideoMetadataDirect(
                videoId = videoId,
                newTitle = newTitle.takeIf { it.isNotBlank() },
                newTags = tags,
                newDescription = newDescription.takeIf { it.isNotBlank() }
            )
            res.fold(
                onSuccess = { msg ->
                    val refreshed = youTubeRepo.fetchChannelByLinkOrOAuth(settings.value.youtubeChannelUrl).getOrNull()
                    if (refreshed != null) _youTubeInsight.value = refreshed
                    _youTubeAuditState.value = ToolUiState(isLoading = false, output = msg)
                },
                onFailure = { err ->
                    _youTubeAuditState.value = ToolUiState(
                        isLoading = false,
                        error = err.localizedMessage ?: "Direct Studio update failed"
                    )
                }
            )
        }
    }

    fun addMemory(title: String, detail: String, category: String) {
        viewModelScope.launch { dataRepo.addMemory(title, detail, category) }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch { dataRepo.deleteMemory(id) }
    }

    fun addJournal(title: String, content: String, mood: String) {
        viewModelScope.launch { dataRepo.addJournal(title, content, mood) }
    }

    fun deleteJournal(id: String) {
        viewModelScope.launch { dataRepo.deleteJournal(id) }
    }

    fun addRule(title: String, trigger: String, action: String) {
        viewModelScope.launch { dataRepo.addRule(title, trigger, action) }
    }

    fun deleteRule(id: String) {
        viewModelScope.launch { dataRepo.deleteRule(id) }
    }

    fun addSkill(title: String, category: String, instruction: String) {
        viewModelScope.launch { dataRepo.addSkill(title, category, instruction) }
    }

    fun toggleSkill(id: String, enabled: Boolean) {
        viewModelScope.launch { dataRepo.toggleSkill(id, enabled) }
    }

    fun deleteSkill(id: String) {
        viewModelScope.launch { dataRepo.deleteSkill(id) }
    }

    fun clearChatHistory() {
        viewModelScope.launch { dataRepo.clearChat() }
    }

    fun refreshLocalWardrobe() {
        viewModelScope.launch {
            _localWardrobe.value = avatarRepo.loadLocalAndBundledItems()
        }
    }

    fun importLocalGlbFile(uri: Uri, name: String, category: WardrobeCategory) {
        viewModelScope.launch {
            avatarRepo.importLocalGlbFile(uri, name, category).fold(
                onSuccess = { item ->
                    refreshLocalWardrobe()
                    AvatarStudioBridge.toggleShowcasePortraitMode(false)
                    AvatarStudioBridge.startStepByStepDressing(item, settings.value.language)
                    _statusBanner.value = "${item.name} — ৩ডি ফাইলটি যুক্ত হয়েছে!"
                },
                onFailure = { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to import .glb/.vrm file."
                }
            )
        }
    }

    fun publishWardrobeOutfit(
        name: String,
        category: WardrobeCategory,
        description: String,
        modelUrl: String,
        dressingStepsPipe: String
    ) {
        viewModelScope.launch {
            val creator = settings.value.userName.ifBlank { "Creator" }
            val cleanUrl = modelUrl.trim()
            if (cleanUrl.isBlank()) return@launch
            dataRepo.publishWardrobeItem(
                creatorName = creator,
                name = name,
                category = category.id,
                description = description,
                modelUrl = cleanUrl,
                dressingStepsPipe = dressingStepsPipe
            ).fold(
                onSuccess = { _statusBanner.value = "$name — সবার ওয়ার্ডরোবে শেয়ার হয়েছে!" },
                onFailure = { err -> _firestoreError.value = err.localizedMessage }
            )
        }
    }

    fun deleteWardrobeOutfit(item: WardrobeItem) {
        viewModelScope.launch {
            if (item.isLocalFile) {
                avatarRepo.deleteLocalItem(item)
                refreshLocalWardrobe()
            } else if (item.isCommunityShared) {
                dataRepo.deleteWardrobeItem(item.id)
            }
        }
    }

    fun wearOutfitStepByStep(item: WardrobeItem) {
        if (item.effectiveModelLoadUrl().isNotBlank()) {
            AvatarStudioBridge.toggleShowcasePortraitMode(false)
        }
        AvatarStudioBridge.startStepByStepDressing(item, settings.value.language)
    }

    fun triggerAvatarAction(action: AvatarAction, customPoseJson: String = "") {
        AvatarStudioBridge.triggerAction(action, customPoseJson)
    }

    fun setStudioBackdrop(backdrop: StudioBackdrop) {
        AvatarStudioBridge.setBackdrop(backdrop)
    }

    fun setStudioCameraPreset(preset: AvatarCameraPreset) {
        AvatarStudioBridge.setCameraPreset(preset)
    }

    fun setShowcasePortraitMode(enabled: Boolean) {
        AvatarStudioBridge.toggleShowcasePortraitMode(enabled)
    }

    fun speakStudioScript(script: String, action: AvatarAction = AvatarAction.WAVE) {
        if (script.isBlank()) return
        AvatarStudioBridge.triggerAction(action)
        voiceSpeaker.speak(script, settings.value)
    }

    fun exportBackupJson(): String {
        val payload = MayaBackupPayload(
            chat = chatMessages.value.map {
                ChatBackupItem(it.fromUser, it.text, it.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            },
            memories = memories.value.map { MemoryBackupItem(it.title, it.detail, it.category) },
            journals = journals.value.map { JournalBackupItem(it.title, it.content, it.mood) },
            rules = rules.value.map { RuleBackupItem(it.title, it.triggerPhrase, it.actionSummary) }
        )
        return backupManager.exportJson(payload)
    }

    fun importBackupJson(rawJson: String): Boolean {
        val payload = backupManager.importJson(rawJson) ?: return false
        viewModelScope.launch {
            payload.memories.forEach { dataRepo.addMemory(it.title, it.detail, it.category) }
            payload.journals.forEach { dataRepo.addJournal(it.title, it.content, it.mood) }
            payload.rules.forEach { dataRepo.addRule(it.title, it.triggerPhrase, it.actionSummary) }
        }
        return true
    }

    private fun buildMemoriesSummary(): String = memories.value
        .take(12)
        .joinToString("\n") { "- ${it.title}: ${it.detail}" }

    private fun buildPlaybooksSummary(): String {
        val custom = skills.value.filter { it.enabled }.map { "- ${it.title}: ${it.instruction}" }
        val builtIn = BuiltInPlaybooks.list(settings.value.language)
            .filter { it.isEnabled }
            .map { "- ${it.title}: ${it.instruction}" }
        return (custom + builtIn).take(10).joinToString("\n")
    }

    private fun localizeCacheReply(lang: AppLanguage, res: DeviceActionResult): String {
        return when (lang) {
            AppLanguage.BANGLA -> if (res.success) {
                "ঠিক আছে, আমি এইমাত্র আমার নিজের ক্যাশ সাফ করেছি এবং ব্যাকগ্রাউন্ডে ফোনের সব অ্যাপের স্টোরেজ ক্যাশ নিরাপদে পরিষ্কার করা শুরু করেছি। থামাতে চাইলে বলো!"
            } else {
                "আমি নিজের ক্যাশ সাফ করেছি, তবে বাকি সব অ্যাপের ক্যাশ অটো ক্লিয়ার করতে অ্যাক্সেসিবিলিটি সার্ভিস চালু করতে হবে।"
            }
            AppLanguage.HINDI -> if (res.success) {
                "ठीक है, मैंने अपना कैश साफ कर दिया है और बैकग्राउंड में सभी ऐप्स का स्टोरेज कैश सुरक्षित रूप से क्लीन करना शुरू कर दिया है!"
            } else {
                "मैंने अपना कैश साफ कर दिया है, सभी ऐप्स का कैश ऑटो-क्लीन करने के लिए कृपया एक्सेसिबिलिटी सेवा चालू करें।"
            }
            AppLanguage.ENGLISH -> res.message
        }
    }

    override fun onCleared() {
        super.onCleared()
        cleanupBeforeSignOut()
        voiceSpeaker.release()
    }
}
