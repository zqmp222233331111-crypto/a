package com.example.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.ai.AiRepository
import com.example.data.ai.AiStreamEvent
import com.example.data.ai.FirebaseAiRepository
import com.example.data.ai.GeminiLiveCallManager
import com.example.data.ai.LiveCallUiState
import com.example.data.ai.RecordedSample
import com.example.data.ai.VoiceSpeaker
import com.example.data.ai.VoiceStudioRepository
import com.example.data.backup.BackupManager
import com.example.data.connectors.ConnectorsRepository
import com.example.data.connectors.GitHubRepoSummary
import com.example.data.device.DeviceActionResult
import com.example.data.device.PhoneController
import com.example.data.local.LocalMayaRepository
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.remote.ChatMessageDoc
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.JournalDoc
import com.example.data.remote.MayaDataRepository
import com.example.data.remote.MemoryDoc
import com.example.data.remote.NotificationDoc
import com.example.data.remote.RuleDoc
import com.example.data.remote.SkillDoc
import com.example.data.weather.WeatherRepository
import com.example.model.AppLanguage
import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.CustomVoiceRecord
import com.example.model.DialogueTurn
import com.example.model.MusicAppChoice
import com.example.model.StudioVoiceOption
import com.example.model.SubAgentRole
import com.example.model.UserGender
import com.example.model.UserSettings
import com.example.model.VoiceCatalog
import com.example.model.VoiceEmotionPreset
import com.example.model.VoiceEngineMode
import com.example.model.VoiceGenderTag
import com.example.model.VoiceProfile
import com.example.model.WeatherSummary
import com.example.ui.i18n.mayaStringsFor
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private const val VM_TAG = "MayaViewModel"

sealed interface ToolUiState {
    data object Idle : ToolUiState
    data object Loading : ToolUiState
    data class Streaming(val text: String) : ToolUiState
    data class Success(val text: String) : ToolUiState
    data class Error(val message: String) : ToolUiState
}

class MayaViewModel(
    private val appContext: Context,
    private val currentUserId: String,
    private val initialDisplayName: String?,
    private val firestoreRepo: MayaDataRepository,
    private val prefsRepo: UserPreferencesRepository,
    private val weatherRepo: WeatherRepository,
    val aiRepository: AiRepository,
    private val voiceSpeaker: VoiceSpeaker,
    private val useFirebaseAiLogic: Boolean = true
) : ViewModel() {

    private val backupManager = BackupManager(firestoreRepo)
    private val phoneController = PhoneController(appContext)
    private val connectorsRepo = ConnectorsRepository()
    private val liveCallManager = GeminiLiveCallManager(appContext, phoneController, useFirebaseAiLogic)
    private val voiceStudioRepo = VoiceStudioRepository(appContext, useFirebaseAiLogic)
    private val keyVerifyClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val _hasLoadedPrefs = MutableStateFlow(false)
    val hasLoadedPrefs: StateFlow<Boolean> = _hasLoadedPrefs.asStateFlow()

    private fun <T> unwrapFirestoreError(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) {
            throw error
        }
        return firestoreError ?: error
    }

    val settings: StateFlow<UserSettings> = combine(
        firestoreRepo.observeProfile(currentUserId).catch { err ->
            val root = unwrapFirestoreError<Any>(err)
            Log.w(VM_TAG, "Error observing profile", root)
            emit(null)
        },
        prefsRepo.settingsFlow.onEach { _hasLoadedPrefs.value = true }
    ) { remoteProfile, localPrefs ->
        remoteProfile?.toUserSettings(
            appLockEnabled = localPrefs.appLockEnabled,
            appLockPin = localPrefs.appLockPin,
            biometricLockEnabled = localPrefs.biometricLockEnabled,
            activeSubAgentId = localPrefs.activeSubAgentId,
            darkThemeOverride = localPrefs.darkThemeOverride,
            geminiApiKey = localPrefs.geminiApiKey
        )?.copy(
            setupCompleted = localPrefs.setupCompleted,
            customRelationship = remoteProfile.customRelationship.ifBlank { localPrefs.customRelationship },
            customDescription = remoteProfile.customDescription.ifBlank { localPrefs.customDescription }
        ) ?: localPrefs
    }.onEach { phoneController.language = it.language }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val chatMessages: StateFlow<List<ChatMessageDoc>> = firestoreRepo.observeChats(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreError<Any>(err)
            Log.w(VM_TAG, "Error observing chats", root)
            _statusMessage.value = root.localizedMessage ?: "Failed to load chats"
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val memories: StateFlow<List<MemoryDoc>> = firestoreRepo.observeMemories(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreError<Any>(err)
            Log.w(VM_TAG, "Error observing memories", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val journalEntries: StateFlow<List<JournalDoc>> = firestoreRepo.observeJournals(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreError<Any>(err)
            Log.w(VM_TAG, "Error observing journals", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val rules: StateFlow<List<RuleDoc>> = firestoreRepo.observeRules(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreError<Any>(err)
            Log.w(VM_TAG, "Error observing rules", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<NotificationDoc>> = firestoreRepo.observeNotifications(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreError<Any>(err)
            Log.w(VM_TAG, "Error observing notifications", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val skills: StateFlow<List<SkillDoc>> = firestoreRepo.observeSkills(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreError<Any>(err)
            Log.w(VM_TAG, "Error observing skills", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val isSpeaking: StateFlow<Boolean> = voiceSpeaker.isSpeaking
    val liveCallState: StateFlow<LiveCallUiState> = liveCallManager.uiState

    private val _weather = MutableStateFlow(WeatherSummary(isLoading = true))
    val weather: StateFlow<WeatherSummary> = _weather.asStateFlow()

    private val _streamingChatText = MutableStateFlow<String?>(null)
    val streamingChatText: StateFlow<String?> = _streamingChatText.asStateFlow()

    private val _isChatGenerating = MutableStateFlow(false)
    val isChatGenerating: StateFlow<Boolean> = _isChatGenerating.asStateFlow()

    private val _scanState = MutableStateFlow<ToolUiState>(ToolUiState.Idle)
    val scanState: StateFlow<ToolUiState> = _scanState.asStateFlow()

    private val _codingState = MutableStateFlow<ToolUiState>(ToolUiState.Idle)
    val codingState: StateFlow<ToolUiState> = _codingState.asStateFlow()

    private val _gameState = MutableStateFlow<ToolUiState>(ToolUiState.Idle)
    val gameState: StateFlow<ToolUiState> = _gameState.asStateFlow()

    private val _toolOutputState = MutableStateFlow<ToolUiState>(ToolUiState.Idle)
    val toolOutputState: StateFlow<ToolUiState> = _toolOutputState.asStateFlow()

    private val _emailDraftState = MutableStateFlow<ToolUiState>(ToolUiState.Idle)
    val emailDraftState: StateFlow<ToolUiState> = _emailDraftState.asStateFlow()

    private val _githubRepos = MutableStateFlow<List<GitHubRepoSummary>>(emptyList())
    val githubRepos: StateFlow<List<GitHubRepoSummary>> = _githubRepos.asStateFlow()

    private val _isFetchingRepos = MutableStateFlow(false)
    val isFetchingRepos: StateFlow<Boolean> = _isFetchingRepos.asStateFlow()

    private val _isUnlocked = MutableStateFlow(true)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _selectedImageUriForChat = MutableStateFlow<String?>(null)
    val selectedImageUriForChat: StateFlow<String?> = _selectedImageUriForChat.asStateFlow()

    // Voice Studio state flows
    val customVoices: StateFlow<List<CustomVoiceRecord>> = prefsRepo.customVoicesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val isStudioPlaying: StateFlow<Boolean> = voiceStudioRepo.isPlaying

    private val _isStudioGenerating = MutableStateFlow(false)
    val isStudioGenerating: StateFlow<Boolean> = _isStudioGenerating.asStateFlow()

    private val _isStudioCreatingVoice = MutableStateFlow(false)
    val isStudioCreatingVoice: StateFlow<Boolean> = _isStudioCreatingVoice.asStateFlow()

    private val _studioAudioBytes = MutableStateFlow<ByteArray?>(null)
    val studioAudioBytes: StateFlow<ByteArray?> = _studioAudioBytes.asStateFlow()

    private val _studioAudioTitle = MutableStateFlow("")
    val studioAudioTitle: StateFlow<String> = _studioAudioTitle.asStateFlow()

    private val _studioError = MutableStateFlow<String?>(null)
    val studioError: StateFlow<String?> = _studioError.asStateFlow()

    private val _isRecordingSample = MutableStateFlow(false)
    val isRecordingSample: StateFlow<Boolean> = _isRecordingSample.asStateFlow()

    private val _isRecordingConsent = MutableStateFlow(false)
    val isRecordingConsent: StateFlow<Boolean> = _isRecordingConsent.asStateFlow()

    private val _recordSeconds = MutableStateFlow(0)
    val recordSeconds: StateFlow<Int> = _recordSeconds.asStateFlow()

    private val _cloneSampleAudio = MutableStateFlow<RecordedSample?>(null)
    val cloneSampleAudio: StateFlow<RecordedSample?> = _cloneSampleAudio.asStateFlow()

    private val _cloneConsentAudio = MutableStateFlow<RecordedSample?>(null)
    val cloneConsentAudio: StateFlow<RecordedSample?> = _cloneConsentAudio.asStateFlow()

    init {
        viewModelScope.launch {
            val local = prefsRepo.settingsFlow.first()
            _hasLoadedPrefs.value = true
            _isUnlocked.value = !local.appLockEnabled || local.appLockPin.isBlank()
            firestoreRepo.ensureInitialUserData(currentUserId, initialDisplayName)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Cloud profile initialization failed."
                }
            refreshWeather(settings.value.weatherCity)
        }
    }

    suspend fun verifyAndSaveGeminiApiKey(rawKey: String): Result<String> {
        val lang = settings.value.language
        val strings = mayaStringsFor(lang)
        val cleanKey = rawKey.trim()
        if (cleanKey.length < 20) {
            return Result.failure(IllegalArgumentException(strings.setupInvalidKeyError))
        }
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models?key=$cleanKey")
                    .get()
                    .build()
                keyVerifyClient.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful || resp.code == 429) {
                        prefsRepo.setGeminiApiKey(cleanKey)
                        Result.success(cleanKey)
                    } else if (resp.code in listOf(400, 401, 403)) {
                        Result.failure(
                            IllegalArgumentException("${strings.setupInvalidKeyError} (${resp.code})")
                        )
                    } else {
                        prefsRepo.setGeminiApiKey(cleanKey)
                        Result.success(cleanKey)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val offlineMsg = when (lang) {
                    AppLanguage.BANGLA -> "নেটওয়ার্ক চেক করে আবার চেষ্টা করুন (${e.localizedMessage ?: "offline"})।"
                    AppLanguage.HINDI -> "नेटवर्क जांचकर पुनः प्रयास करें (${e.localizedMessage ?: "offline"})।"
                    AppLanguage.ENGLISH -> "Check your network connection and try again (${e.localizedMessage ?: "offline"})."
                }
                Result.failure(IllegalArgumentException(offlineMsg))
            }
        }
    }

    fun completeSetup(completed: Boolean = true) {
        viewModelScope.launch {
            prefsRepo.setSetupCompleted(completed)
        }
    }

    fun refreshWeather(city: String = settings.value.weatherCity) {
        val cleanCity = city.trim().ifBlank { "Dhaka" }.take(60)
        viewModelScope.launch {
            _weather.value = _weather.value.copy(city = cleanCity, isLoading = true)
            prefsRepo.setWeatherCity(cleanCity)
            firestoreRepo.updateProfileFields(currentUserId, mapOf("weatherCity" to cleanCity))
            _weather.value = weatherRepo.fetchWeatherForCity(cleanCity)
        }
    }

    fun attachChatImage(uri: String?) {
        _selectedImageUriForChat.value = uri
    }

    fun sendChatMessage(rawPrompt: String, speakReply: Boolean = false) {
        val prompt = rawPrompt.trim()
        val imageUri = _selectedImageUriForChat.value
        if (prompt.isBlank() && imageUri == null) return
        val defaultPhotoPrompt = when (settings.value.language) {
            AppLanguage.BANGLA -> "এই ছবিটি সম্পর্কে বিস্তারিত বলো।"
            AppLanguage.HINDI -> "इस तस्वीर के बारे में विस्तार से बताओ।"
            AppLanguage.ENGLISH -> "Tell me about this photo."
        }
        val effectivePrompt = prompt.ifBlank { defaultPhotoPrompt }
        _selectedImageUriForChat.value = null

        viewModelScope.launch {
            val currentSettings = settings.value
            val bitmap = imageUri?.let {
                FirebaseAiRepository.decodeScaledBitmap(appContext, Uri.parse(it))
            }

            firestoreRepo.addChatMessage(
                userId = currentUserId,
                role = "user",
                text = effectivePrompt,
                imageUri = imageUri,
                personaId = currentSettings.persona.id,
                companionLevelId = currentSettings.companionLevel.id
            ).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not save message."
            }

            if (currentSettings.autoMemoryEnabled) {
                aiRepository.extractSafeMemories(effectivePrompt).forEach { memo ->
                    firestoreRepo.addMemory(currentUserId, "learned", memo)
                }
            }

            _isChatGenerating.value = true
            _streamingChatText.value = ""
            try {
                aiRepository.streamChatReply(
                    prompt = effectivePrompt,
                    attachedBitmap = bitmap,
                    history = chatMessages.value,
                    settings = currentSettings,
                    memories = memories.value,
                    rules = rules.value
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.Delta -> _streamingChatText.value = event.accumulatedText
                        is AiStreamEvent.Completed -> {
                            _streamingChatText.value = null
                            _isChatGenerating.value = false
                            val replyLevel = if (event.minorProtectionTriggered) {
                                CompanionLevel.FRIENDLY.id
                            } else {
                                currentSettings.companionLevel.id
                            }
                            firestoreRepo.addChatMessage(
                                userId = currentUserId,
                                role = "assistant",
                                text = event.finalText,
                                imageUri = null,
                                personaId = currentSettings.persona.id,
                                companionLevelId = replyLevel
                            ).onFailure { err ->
                                _statusMessage.value = err.localizedMessage ?: "Failed to sync reply."
                            }
                            if (speakReply) {
                                speakText(event.finalText)
                            }
                        }
                        is AiStreamEvent.Error -> {
                            _streamingChatText.value = null
                            _isChatGenerating.value = false
                            _statusMessage.value = event.message
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _streamingChatText.value = null
                _isChatGenerating.value = false
                _statusMessage.value = e.localizedMessage ?: "Failed to generate reply."
            } finally {
                bitmap?.recycle()
            }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            firestoreRepo.clearChatMessages(currentUserId).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to clear chat history."
            }
        }
    }

    fun analyzeScan(prompt: String, imageUri: Uri?) {
        viewModelScope.launch {
            if (imageUri == null) {
                _scanState.value = ToolUiState.Error("Please capture or pick an image first.")
                return@launch
            }
            _scanState.value = ToolUiState.Loading
            val bitmap = FirebaseAiRepository.decodeScaledBitmap(appContext, imageUri)
            if (bitmap == null) {
                _scanState.value = ToolUiState.Error("Could not decode the selected image.")
                return@launch
            }
            try {
                aiRepository.streamVisionScan(
                    prompt = prompt.ifBlank { "Summarize and explain this image clearly." },
                    scanBitmap = bitmap,
                    settings = settings.value
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.Delta -> _scanState.value = ToolUiState.Streaming(event.accumulatedText)
                        is AiStreamEvent.Completed -> _scanState.value = ToolUiState.Success(event.finalText)
                        is AiStreamEvent.Error -> _scanState.value = ToolUiState.Error(event.message)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _scanState.value = ToolUiState.Error(e.localizedMessage ?: "Scan failed.")
            } finally {
                bitmap.recycle()
            }
        }
    }

    fun generateCode(prompt: String, languageLabel: String) {
        viewModelScope.launch {
            _codingState.value = ToolUiState.Loading
            try {
                aiRepository.streamCodeGeneration(prompt, languageLabel, settings.value)
                    .collect { event ->
                        when (event) {
                            is AiStreamEvent.Delta -> _codingState.value = ToolUiState.Streaming(event.accumulatedText)
                            is AiStreamEvent.Completed -> _codingState.value = ToolUiState.Success(event.finalText)
                            is AiStreamEvent.Error -> _codingState.value = ToolUiState.Error(event.message)
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _codingState.value = ToolUiState.Error(e.localizedMessage ?: "Code generation failed.")
            }
        }
    }

    fun playGameMove(gameTitle: String, userMove: String) {
        viewModelScope.launch {
            _gameState.value = ToolUiState.Loading
            try {
                aiRepository.generateGameTurn(gameTitle, userMove, settings.value)
                    .collect { event ->
                        when (event) {
                            is AiStreamEvent.Delta -> _gameState.value = ToolUiState.Streaming(event.accumulatedText)
                            is AiStreamEvent.Completed -> _gameState.value = ToolUiState.Success(event.finalText)
                            is AiStreamEvent.Error -> _gameState.value = ToolUiState.Error(event.message)
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _gameState.value = ToolUiState.Error(e.localizedMessage ?: "Game move failed.")
            }
        }
    }

    fun speakText(text: String) {
        val current = settings.value
        val profile = VoiceCatalog.byId(current.selectedVoiceId)
        voiceSpeaker.speak(
            text = text,
            voiceProfile = profile,
            language = current.language,
            engineMode = current.voiceEngineMode,
            persona = current.persona,
            companionLevel = current.companionLevel,
            geminiApiKey = current.geminiApiKey,
            scope = viewModelScope,
            onError = { msg -> _statusMessage.value = msg }
        )
    }

    fun previewVoice(profile: VoiceProfile) {
        val current = settings.value
        val strings = mayaStringsFor(current.language)
        val styleLabel = strings.voiceStyleLabel(profile.id)
        val sample = when (current.language) {
            AppLanguage.BANGLA -> "নমস্কার ${current.userName}, আমি ${current.assistantName} — $styleLabel কণ্ঠে কথা বলছি।"
            AppLanguage.HINDI -> "नमस्ते ${current.userName}, मैं ${current.assistantName} हूँ — $styleLabel आवाज़ में बात कर रही हूँ।"
            AppLanguage.ENGLISH -> "Hello ${current.userName}, this is ${current.assistantName} speaking in $styleLabel voice style."
        }
        voiceSpeaker.speak(
            text = sample,
            voiceProfile = profile,
            language = current.language,
            engineMode = current.voiceEngineMode,
            persona = current.persona,
            companionLevel = current.companionLevel,
            geminiApiKey = current.geminiApiKey,
            scope = viewModelScope,
            onError = { msg -> _statusMessage.value = msg }
        )
    }

    fun stopSpeaking() {
        voiceSpeaker.stop()
    }

    // Memories
    fun addMemory(category: String, content: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            firestoreRepo.addMemory(currentUserId, category, content).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to save memory."
            }
        }
    }

    fun toggleMemoryPin(item: MemoryDoc) {
        viewModelScope.launch {
            firestoreRepo.toggleMemoryPin(currentUserId, item.id, !item.pinned).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to update pin."
            }
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            firestoreRepo.deleteMemory(currentUserId, id).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to delete memory."
            }
        }
    }

    // Journal & Mood
    fun addJournalEntry(
        title: String,
        content: String,
        moodLabel: String,
        moodEmoji: String,
        moodSubtext: String
    ) {
        viewModelScope.launch {
            firestoreRepo.addJournalEntry(
                userId = currentUserId,
                title = title,
                content = content,
                moodLabel = moodLabel,
                moodEmoji = moodEmoji,
                moodSubtext = moodSubtext
            ).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to save journal."
            }
        }
    }

    fun deleteJournalEntry(id: String) {
        viewModelScope.launch {
            firestoreRepo.deleteJournalEntry(currentUserId, id).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to delete journal."
            }
        }
    }

    // Rules
    fun addRule(ruleText: String) {
        if (ruleText.isBlank()) return
        viewModelScope.launch {
            firestoreRepo.addRule(currentUserId, ruleText).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to add rule."
            }
        }
    }

    fun toggleRule(rule: RuleDoc) {
        viewModelScope.launch {
            firestoreRepo.toggleRule(currentUserId, rule.id, !rule.enabled).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to update rule."
            }
        }
    }

    fun deleteRule(id: String) {
        viewModelScope.launch {
            firestoreRepo.deleteRule(currentUserId, id).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to delete rule."
            }
        }
    }

    // Notifications
    fun markAllNotificationsRead() {
        viewModelScope.launch {
            firestoreRepo.markAllNotificationsRead(currentUserId)
        }
    }

    // Settings updates (dual sync to DataStore + Firestore profile)
    fun updatePersonal(
        userName: String,
        gender: UserGender,
        phoneNumber: String,
        musicApp: MusicAppChoice,
        favoriteSong: String,
        geminiApiKey: String = ""
    ) {
        val strings = mayaStringsFor(settings.value.language)
        val cleanName = userName.trim().ifBlank { strings.defaultUserName }.take(50)
        val cleanPhone = phoneNumber.trim().take(30)
        val cleanSong = favoriteSong.trim().take(100)
        val cleanKey = geminiApiKey.trim()
        viewModelScope.launch {
            prefsRepo.updatePersonal(cleanName, gender, cleanPhone, musicApp, cleanSong, cleanKey)
            if (!useFirebaseAiLogic) {
                _statusMessage.value = strings.msgPersonalSavedLocal
                return@launch
            }
            firestoreRepo.updateProfileFields(
                currentUserId,
                mapOf(
                    "userName" to cleanName,
                    "userGender" to gender.id,
                    "phoneNumber" to cleanPhone,
                    "musicApp" to musicApp.id,
                    "favoriteSong" to cleanSong
                )
            ).onSuccess {
                _statusMessage.value = strings.msgPersonalSyncedCloud
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: strings.msgPersonalLocalCloudFail
            }
        }
    }

    fun updateAssistantIdentity(
        assistantName: String,
        persona: AssistantPersona,
        language: AppLanguage,
        autoMemoryEnabled: Boolean
    ) {
        val cleanAssistant = assistantName.trim().ifBlank { "Maya" }.take(40)
        val strings = mayaStringsFor(language)
        phoneController.language = language
        viewModelScope.launch {
            prefsRepo.updateAssistantIdentity(cleanAssistant, persona, language, autoMemoryEnabled)
            firestoreRepo.updateProfileFields(
                currentUserId,
                mapOf(
                    "assistantName" to cleanAssistant,
                    "persona" to persona.id,
                    "language" to language.id,
                    "autoMemoryEnabled" to autoMemoryEnabled
                )
            ).onSuccess {
                _statusMessage.value = strings.msgAssistantSynced
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: strings.msgSettingsSyncFail
            }
        }
    }

    fun selectVoiceProfile(mode: VoiceEngineMode, voiceId: String) {
        viewModelScope.launch {
            prefsRepo.setVoiceConfig(mode, voiceId)
            firestoreRepo.updateProfileFields(
                currentUserId,
                mapOf(
                    "voiceEngineMode" to mode.id,
                    "selectedVoiceId" to voiceId.take(40)
                )
            )
        }
    }

    fun selectCompanionLevel(level: CompanionLevel, ageConfirmed: Boolean) {
        val strings = mayaStringsFor(settings.value.language)
        viewModelScope.launch {
            prefsRepo.setCompanionLevel(level, ageConfirmed)
            firestoreRepo.updateProfileFields(
                currentUserId,
                mapOf(
                    "companionLevel" to level.id,
                    "intenseAgeConfirmed" to ageConfirmed
                )
            ).onSuccess {
                _statusMessage.value = strings.msgCompanionUpdated(strings.companionTitle(level))
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: strings.msgSettingsSyncFail
            }
        }
    }

    fun saveCustomCompanionProfile(
        userName: String,
        relationship: String,
        description: String
    ) {
        val strings = mayaStringsFor(settings.value.language)
        val cleanName = userName.trim().ifBlank { settings.value.userName }
        val cleanRel = relationship.trim()
        val cleanDesc = description.trim()
        viewModelScope.launch {
            prefsRepo.setCustomCompanionProfile(cleanName, cleanRel, cleanDesc)
            firestoreRepo.updateProfileFields(
                currentUserId,
                mapOf(
                    "userName" to cleanName,
                    "companionLevel" to CompanionLevel.CUSTOM.id,
                    "customRelationship" to cleanRel,
                    "customDescription" to cleanDesc
                )
            ).onSuccess {
                _statusMessage.value = strings.msgCustomSaved
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: strings.msgCustomSaveFail
            }
        }
    }

    fun setBatterySaver(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setBatterySaver(enabled)
            firestoreRepo.updateProfileFields(currentUserId, mapOf("batterySaverEnabled" to enabled))
        }
    }

    fun setDarkThemeOverride(dark: Boolean?) {
        viewModelScope.launch { prefsRepo.setDarkThemeOverride(dark) }
    }

    fun setAppLock(enabled: Boolean, pin: String) {
        val strings = mayaStringsFor(settings.value.language)
        viewModelScope.launch {
            prefsRepo.setAppLock(enabled, pin)
            if (!enabled) _isUnlocked.value = true
            _statusMessage.value = if (enabled) strings.msgPinEnabled else strings.msgPinDisabled
        }
    }

    fun verifyPinAndUnlock(pin: String): Boolean {
        val ok = pin == settings.value.appLockPin
        if (ok) _isUnlocked.value = true
        return ok
    }

    fun setBiometricLock(enabled: Boolean) {
        val strings = mayaStringsFor(settings.value.language)
        viewModelScope.launch {
            prefsRepo.setBiometricLock(enabled)
            _statusMessage.value = if (enabled) strings.msgFingerprintEnabled else strings.msgFingerprintDisabled
        }
    }

    fun unlockWithBiometric() {
        _isUnlocked.value = true
    }

    // Live Hands-Free Call (Gemini Live API)
    fun startLiveCall() {
        stopSpeaking()
        val current = settings.value
        val strings = mayaStringsFor(current.language)
        phoneController.language = current.language
        liveCallManager.startCall(
            settings = current,
            memories = memories.value,
            rules = rules.value,
            onSaveMemory = { memo -> addMemory("learned", memo) },
            onAddJournal = { title, body ->
                addJournalEntry(
                    title = title,
                    content = body,
                    moodLabel = strings.navVoiceSpeakWith(current.assistantName),
                    moodEmoji = "🎙️",
                    moodSubtext = strings.liveSpeaking(current.assistantName)
                )
            }
        )
    }

    fun toggleLiveMute() = liveCallManager.toggleMute()
    fun toggleLiveSpeaker() = liveCallManager.toggleSpeakerphone()
    fun toggleLiveScreenShare() {
        if (!liveCallManager.toggleScreenShare()) {
            _statusMessage.value = mayaStringsFor(settings.value.language).msgScreenShareNeedsAccess
        }
    }
    fun setAppInForeground(inForeground: Boolean) = liveCallManager.setAppForegroundState(inForeground)
    fun endLiveCall() = liveCallManager.endCall()

    // Skills & Sub-Agents
    fun addCustomSkill(title: String, category: String, description: String, promptTemplate: String) {
        if (title.isBlank() || promptTemplate.isBlank()) return
        val strings = mayaStringsFor(settings.value.language)
        viewModelScope.launch {
            firestoreRepo.addSkill(currentUserId, title, category, description, promptTemplate)
                .onSuccess { _statusMessage.value = strings.msgSkillSaved }
                .onFailure { _statusMessage.value = it.localizedMessage ?: strings.msgSettingsSyncFail }
        }
    }

    fun deleteSkill(skillId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteSkill(currentUserId, skillId)
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to delete skill." }
        }
    }

    fun selectSubAgent(role: SubAgentRole) {
        val strings = mayaStringsFor(settings.value.language)
        viewModelScope.launch {
            prefsRepo.setActiveSubAgent(role.id)
            _statusMessage.value = strings.msgSubAgentActive(strings.subAgentTitle(role))
        }
    }

    fun runAgentPlaybook(title: String, promptTemplate: String, topic: String) {
        val combined = if (topic.isBlank()) promptTemplate else "$promptTemplate ${topic.trim()}"
        viewModelScope.launch {
            _toolOutputState.value = ToolUiState.Loading
            try {
                aiRepository.streamCustomPrompt(
                    systemDirective = "You are executing the skill \"$title\". Be structured, practical, and clear.",
                    userPrompt = combined,
                    settings = settings.value
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.Delta -> _toolOutputState.value = ToolUiState.Streaming(event.accumulatedText)
                        is AiStreamEvent.Completed -> _toolOutputState.value = ToolUiState.Success(event.finalText)
                        is AiStreamEvent.Error -> _toolOutputState.value = ToolUiState.Error(event.message)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _toolOutputState.value = ToolUiState.Error(e.localizedMessage ?: "Skill failed.")
            }
        }
    }

    // AI Email Writer & Phone Control
    fun draftAiEmail(subjectHint: String, details: String) {
        if (details.isBlank() && subjectHint.isBlank()) return
        viewModelScope.launch {
            _emailDraftState.value = ToolUiState.Loading
            try {
                aiRepository.streamCustomPrompt(
                    systemDirective = "Write a clean email with 'Subject: ...' on the first line followed by a blank line and the concise ready-to-send email body.",
                    userPrompt = "Topic: $subjectHint\nDetails: $details",
                    settings = settings.value
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.Delta -> _emailDraftState.value = ToolUiState.Streaming(event.accumulatedText)
                        is AiStreamEvent.Completed -> _emailDraftState.value = ToolUiState.Success(event.finalText)
                        is AiStreamEvent.Error -> _emailDraftState.value = ToolUiState.Error(event.message)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _emailDraftState.value = ToolUiState.Error(e.localizedMessage ?: "Email draft failed.")
            }
        }
    }

    fun launchEmailDraft(toEmail: String, subject: String, body: String) =
        reportDeviceAction(phoneController.draftEmail(toEmail, subject, body))

    fun toggleFlashlight(turnOn: Boolean) =
        reportDeviceAction(phoneController.toggleFlashlight(turnOn))

    fun setAlarm(hour: Int, minute: Int, label: String) =
        reportDeviceAction(phoneController.setAlarm(hour, minute, label))

    fun setTimer(seconds: Int, label: String) =
        reportDeviceAction(phoneController.setTimer(seconds, label))

    fun makePhoneCall(phoneNumber: String) =
        reportDeviceAction(phoneController.makePhoneCall(phoneNumber))

    fun sendSms(phoneNumber: String, message: String) =
        reportDeviceAction(phoneController.sendSms(phoneNumber, message))

    fun openAppOrTarget(target: String) =
        reportDeviceAction(phoneController.openAppOrTarget(target))

    fun openSystemPanel(panel: String) =
        reportDeviceAction(phoneController.openSystemPanel(panel))

    fun playMusicWithController(query: String) =
        reportDeviceAction(phoneController.playMusic(query.ifBlank { settings.value.favoriteSong }, settings.value.musicApp))

    private fun reportDeviceAction(res: DeviceActionResult) {
        _statusMessage.value = res.message
    }

    // Connectors: Live GitHub & Telegram Bot
    fun fetchGitHubRepos(username: String, token: String = "") {
        val lang = settings.value.language
        val strings = mayaStringsFor(lang)
        viewModelScope.launch {
            _isFetchingRepos.value = true
            connectorsRepo.fetchGitHubRepos(username, token, lang)
                .onSuccess { list ->
                    _githubRepos.value = list
                    _statusMessage.value = if (list.isEmpty()) strings.msgNoReposFound(username) else strings.msgReposLoaded(list.size)
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to load GitHub repos."
                }
            _isFetchingRepos.value = false
        }
    }

    fun sendTelegramMessage(botToken: String, chatId: String, message: String) {
        val lang = settings.value.language
        viewModelScope.launch {
            connectorsRepo.sendTelegramBotMessage(botToken, chatId, message, lang)
                .onSuccess { _statusMessage.value = it }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Telegram send failed." }
        }
    }

    // Backup & Restore via SAF
    fun exportBackupToUri(uri: Uri) {
        val strings = mayaStringsFor(settings.value.language)
        viewModelScope.launch {
            try {
                val json = backupManager.exportJson(
                    memories = memories.value,
                    journals = journalEntries.value,
                    rules = rules.value,
                    chats = chatMessages.value
                )
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                _statusMessage.value = strings.msgBackupExported
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Backup export failed."
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        val strings = mayaStringsFor(settings.value.language)
        viewModelScope.launch {
            try {
                val text = appContext.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader().readText()
                } ?: ""
                val result = backupManager.importJson(currentUserId, text)
                result.onSuccess { count ->
                    _statusMessage.value = strings.msgBackupRestored(count)
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Restore failed."
                }
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Could not read backup file."
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    // Quick Action Intents (Play Policy compliant zero-permission system intents)
    fun buildMusicSearchIntent(query: String): Intent {
        val encoded = Uri.encode(query.ifBlank { settings.value.favoriteSong })
        val url = when (settings.value.musicApp) {
            MusicAppChoice.YT_MUSIC -> "https://music.youtube.com/search?q=$encoded"
            MusicAppChoice.SPOTIFY -> "https://open.spotify.com/search/$encoded"
            MusicAppChoice.YOUTUBE -> "https://www.youtube.com/results?search_query=$encoded"
        }
        return Intent(Intent.ACTION_VIEW, Uri.parse(url))
    }

    // --- Gemini Voice Studio (Single TTS, Boy+Girl Dialogue, Voice Cloning/Design) ---
    fun clearStudioError() {
        _studioError.value = null
    }

    fun generateSingleStudioVoice(
        text: String,
        voice: StudioVoiceOption,
        emotion: VoiceEmotionPreset
    ) {
        val current = settings.value
        val strings = mayaStringsFor(current.language)
        if (text.isBlank()) {
            _studioError.value = strings.voiceStudioEmptyTextErr
            return
        }
        viewModelScope.launch {
            voiceStudioRepo.stopPlayback()
            _studioError.value = null
            _isStudioGenerating.value = true
            voiceStudioRepo.generateSingleVoiceWav(
                text = text,
                voice = voice,
                emotion = emotion,
                language = current.language,
                apiKey = current.geminiApiKey
            ).onSuccess { wav ->
                _studioAudioBytes.value = wav
                _studioAudioTitle.value = "${voice.displayName}_${emotion.id}"
                voiceStudioRepo.playWavBytes(wav, onError = { _studioError.value = it })
            }.onFailure { err ->
                _studioError.value = err.localizedMessage ?: "Voice generation failed."
            }
            _isStudioGenerating.value = false
        }
    }

    fun generateDialogueStudioVoice(
        turns: List<DialogueTurn>,
        boyVoice: StudioVoiceOption,
        girlVoice: StudioVoiceOption,
        emotion: VoiceEmotionPreset
    ) {
        val current = settings.value
        val strings = mayaStringsFor(current.language)
        if (turns.none { it.text.isNotBlank() }) {
            _studioError.value = strings.voiceStudioEmptyTextErr
            return
        }
        viewModelScope.launch {
            voiceStudioRepo.stopPlayback()
            _studioError.value = null
            _isStudioGenerating.value = true
            voiceStudioRepo.generateDialogueWav(
                turns = turns,
                boyVoice = boyVoice,
                girlVoice = girlVoice,
                emotion = emotion,
                language = current.language,
                apiKey = current.geminiApiKey
            ).onSuccess { wav ->
                _studioAudioBytes.value = wav
                _studioAudioTitle.value = "${boyVoice.displayName}_${girlVoice.displayName}_dialogue"
                voiceStudioRepo.playWavBytes(wav, onError = { _studioError.value = it })
            }.onFailure { err ->
                _studioError.value = err.localizedMessage ?: "Dialogue generation failed."
            }
            _isStudioGenerating.value = false
        }
    }

    fun togglePlayStudioAudio() {
        val bytes = _studioAudioBytes.value ?: return
        if (isStudioPlaying.value) {
            voiceStudioRepo.stopPlayback()
        } else {
            viewModelScope.launch {
                voiceStudioRepo.playWavBytes(bytes, onError = { _studioError.value = it })
            }
        }
    }

    fun stopStudioAudio() {
        voiceStudioRepo.stopPlayback()
    }

    fun downloadStudioAudio() {
        val bytes = _studioAudioBytes.value ?: return
        val strings = mayaStringsFor(settings.value.language)
        viewModelScope.launch {
            voiceStudioRepo.saveWavToDownloads(bytes, _studioAudioTitle.value)
                .onSuccess { path ->
                    _statusMessage.value = strings.voiceStudioSavedToDownloads(path)
                }
                .onFailure { err ->
                    _studioError.value = err.localizedMessage ?: "Download failed."
                }
        }
    }

    fun shareStudioAudio(context: Context) {
        val bytes = _studioAudioBytes.value ?: return
        val strings = mayaStringsFor(settings.value.language)
        viewModelScope.launch {
            voiceStudioRepo.buildShareAudioIntent(bytes, _studioAudioTitle.value.ifBlank { strings.voiceStudioTitle })
                .onSuccess { intent ->
                    runCatching {
                        val chooser = Intent.createChooser(intent, strings.shareLabel).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(chooser)
                    }.onFailure { err ->
                        _studioError.value = err.localizedMessage ?: "Share failed."
                    }
                }
                .onFailure { err ->
                    _studioError.value = err.localizedMessage ?: "Share failed."
                }
        }
    }

    fun startCloneSampleRecording() {
        val strings = mayaStringsFor(settings.value.language)
        _studioError.value = null
        if (_isRecordingConsent.value) stopCloneConsentRecording()
        _recordSeconds.value = 0
        val ok = voiceStudioRepo.startMicRecording(viewModelScope) { sec ->
            _recordSeconds.value = sec
        }
        if (ok) {
            _isRecordingSample.value = true
        } else {
            _studioError.value = strings.voiceStudioMicPermRequired
        }
    }

    fun stopCloneSampleRecording() {
        _isRecordingSample.value = false
        val sample = voiceStudioRepo.stopMicRecording(discard = false)
        if (sample != null) {
            _cloneSampleAudio.value = sample
        }
    }

    fun startCloneConsentRecording() {
        val strings = mayaStringsFor(settings.value.language)
        _studioError.value = null
        if (_isRecordingSample.value) stopCloneSampleRecording()
        _recordSeconds.value = 0
        val ok = voiceStudioRepo.startMicRecording(viewModelScope) { sec ->
            _recordSeconds.value = sec
        }
        if (ok) {
            _isRecordingConsent.value = true
        } else {
            _studioError.value = strings.voiceStudioMicPermRequired
        }
    }

    fun stopCloneConsentRecording() {
        _isRecordingConsent.value = false
        val sample = voiceStudioRepo.stopMicRecording(discard = false)
        if (sample != null) {
            _cloneConsentAudio.value = sample
        }
    }

    fun importCloneSampleUri(uri: Uri) {
        viewModelScope.launch {
            _studioError.value = null
            voiceStudioRepo.loadAudioSampleFromUri(uri)
                .onSuccess { _cloneSampleAudio.value = it }
                .onFailure { _studioError.value = it.localizedMessage ?: "Could not load audio file." }
        }
    }

    fun createClonedVoice(displayName: String, gender: VoiceGenderTag) {
        val current = settings.value
        val strings = mayaStringsFor(current.language)
        if (displayName.isBlank()) {
            _studioError.value = strings.voiceStudioMissingCloneNameErr
            return
        }
        val sample = _cloneSampleAudio.value
        val consent = _cloneConsentAudio.value
        if (sample == null || consent == null) {
            _studioError.value = strings.voiceStudioMissingSamplesErr
            return
        }
        viewModelScope.launch {
            _studioError.value = null
            _isStudioCreatingVoice.value = true
            voiceStudioRepo.createReplicatedVoice(
                apiKey = current.geminiApiKey,
                displayName = displayName,
                gender = gender,
                language = current.language,
                sourceAudio = sample,
                consentAudio = consent
            ).onSuccess { record ->
                prefsRepo.addCustomVoice(record)
                _cloneSampleAudio.value = null
                _cloneConsentAudio.value = null
                _statusMessage.value = strings.voiceStudioVoiceCreatedMsg(record.displayName)
            }.onFailure { err ->
                _studioError.value = err.localizedMessage ?: "Voice cloning failed."
            }
            _isStudioCreatingVoice.value = false
        }
    }

    fun createDesignedVoice(displayName: String, gender: VoiceGenderTag, prompt: String) {
        val current = settings.value
        val strings = mayaStringsFor(current.language)
        if (displayName.isBlank()) {
            _studioError.value = strings.voiceStudioMissingCloneNameErr
            return
        }
        if (prompt.isBlank()) {
            _studioError.value = strings.voiceStudioMissingPromptErr
            return
        }
        viewModelScope.launch {
            _studioError.value = null
            _isStudioCreatingVoice.value = true
            voiceStudioRepo.createPromptedVoice(
                apiKey = current.geminiApiKey,
                displayName = displayName,
                gender = gender,
                language = current.language,
                descriptionPrompt = prompt
            ).onSuccess { record ->
                prefsRepo.addCustomVoice(record)
                _statusMessage.value = strings.voiceStudioVoiceCreatedMsg(record.displayName)
            }.onFailure { err ->
                _studioError.value = err.localizedMessage ?: "Custom voice design failed."
            }
            _isStudioCreatingVoice.value = false
        }
    }

    fun deleteCustomVoice(id: String) {
        viewModelScope.launch {
            prefsRepo.deleteCustomVoice(id)
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceSpeaker.shutdown()
        voiceStudioRepo.stopPlayback()
        voiceStudioRepo.stopMicRecording(discard = true)
        liveCallManager.endCall()
    }

    companion object {
        fun provideFactory(
            currentUserId: String,
            displayName: String?,
            useLocalStoreOnly: Boolean = false
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val hasFirebase = !useLocalStoreOnly && FirebaseApp.getApps(app).isNotEmpty()
                val dataRepo: MayaDataRepository = if (hasFirebase) {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    FirestoreRepository(FirebaseFirestore.getInstance(databaseId))
                } else {
                    LocalMayaRepository(app.applicationContext)
                }
                val speaker = VoiceSpeaker(app.applicationContext, useFirebaseAiLogic = hasFirebase)
                MayaViewModel(
                    appContext = app.applicationContext,
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                    firestoreRepo = dataRepo,
                    prefsRepo = UserPreferencesRepository(app.applicationContext),
                    weatherRepo = WeatherRepository(),
                    aiRepository = FirebaseAiRepository(useFirebaseAiLogic = hasFirebase),
                    voiceSpeaker = speaker,
                    useFirebaseAiLogic = hasFirebase
                )
            }
        }
    }
}
