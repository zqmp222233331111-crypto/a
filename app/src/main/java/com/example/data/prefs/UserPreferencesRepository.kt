package com.example.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.model.AppLanguage
import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.MusicAppChoice
import com.example.model.SubAgentRole
import com.example.model.UserGender
import com.example.model.UserSettings
import com.example.model.VoiceEngineMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mayaDataStore: DataStore<Preferences> by preferencesDataStore(name = "maya_user_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_GENDER = stringPreferencesKey("user_gender")
        val USER_BIO = stringPreferencesKey("user_bio")
        val ASSISTANT_NAME = stringPreferencesKey("assistant_name")
        val ASSISTANT_CALL_NAME = stringPreferencesKey("assistant_call_name")
        val PERSONA = stringPreferencesKey("persona")
        val COMPANION_LEVEL = stringPreferencesKey("companion_level")
        val CUSTOM_RELATIONSHIP = stringPreferencesKey("custom_relationship")
        val CUSTOM_DESCRIPTION = stringPreferencesKey("custom_description")
        val ACTIVE_SUB_AGENT = stringPreferencesKey("active_sub_agent")
        val VOICE_ID = stringPreferencesKey("voice_id")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val VOICE_ENGINE_MODE = stringPreferencesKey("voice_engine_mode")
        val MUSIC_APP = stringPreferencesKey("music_app")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val DARK_THEME = stringPreferencesKey("dark_theme_override")
        val BATTERY_SAVER = booleanPreferencesKey("battery_saver")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        val CUSTOM_API_KEY_VERSION = stringPreferencesKey("custom_api_key_ver")
        val YT_CHANNEL_URL = stringPreferencesKey("yt_channel_url")
        val YT_CHANNEL_ID = stringPreferencesKey("yt_channel_id")
        val YT_CHANNEL_TITLE = stringPreferencesKey("yt_channel_title")
        val YT_NICHE = stringPreferencesKey("yt_niche")
        val YT_OAUTH_CONNECTED = booleanPreferencesKey("yt_oauth_connected")
    }

    private val encryptedPrefs: SharedPreferences? by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "maya_secure_vault",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrNull()
    }

    val settingsFlow: Flow<UserSettings> = context.mayaDataStore.data.map { prefs ->
        val darkStr = prefs[Keys.DARK_THEME]
        val darkOverride = when (darkStr) {
            "true" -> true
            "false" -> false
            else -> null
        }
        val storedKey = prefs[Keys.CUSTOM_API_KEY_VERSION].orEmpty().let {
            encryptedPrefs?.getString("custom_gemini_key", "") ?: ""
        }
        UserSettings(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            userName = prefs[Keys.USER_NAME].orEmpty(),
            userGender = UserGender.fromName(prefs[Keys.USER_GENDER]),
            userBio = prefs[Keys.USER_BIO].orEmpty(),
            assistantName = prefs[Keys.ASSISTANT_NAME] ?: "মায়া",
            assistantCallName = prefs[Keys.ASSISTANT_CALL_NAME] ?: "বন্ধু",
            persona = AssistantPersona.fromId(prefs[Keys.PERSONA]),
            companionLevel = CompanionLevel.fromRaw(prefs[Keys.COMPANION_LEVEL]),
            customRelationship = prefs[Keys.CUSTOM_RELATIONSHIP].orEmpty(),
            customDescription = prefs[Keys.CUSTOM_DESCRIPTION].orEmpty(),
            activeSubAgent = SubAgentRole.fromRaw(prefs[Keys.ACTIVE_SUB_AGENT]),
            voiceId = prefs[Keys.VOICE_ID] ?: "Leda",
            voicePitch = prefs[Keys.VOICE_PITCH] ?: 1.19f,
            voiceSpeed = prefs[Keys.VOICE_SPEED] ?: 1.03f,
            voiceEngineMode = VoiceEngineMode.fromRaw(prefs[Keys.VOICE_ENGINE_MODE]),
            preferredMusicApp = MusicAppChoice.fromName(prefs[Keys.MUSIC_APP]),
            weatherCity = prefs[Keys.WEATHER_CITY] ?: "Dhaka",
            darkThemeOverride = darkOverride,
            batterySaver = prefs[Keys.BATTERY_SAVER] ?: false,
            biometricLock = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            appLockEnabled = prefs[Keys.APP_LOCK] ?: false,
            setupCompleted = prefs[Keys.SETUP_COMPLETED] ?: false,
            customApiKey = storedKey,
            youtubeChannelUrl = prefs[Keys.YT_CHANNEL_URL].orEmpty(),
            youtubeChannelId = prefs[Keys.YT_CHANNEL_ID].orEmpty(),
            youtubeChannelTitle = prefs[Keys.YT_CHANNEL_TITLE].orEmpty(),
            youtubeNiche = prefs[Keys.YT_NICHE].orEmpty(),
            youtubeOAuthConnected = prefs[Keys.YT_OAUTH_CONNECTED] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.mayaDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun updatePersonal(name: String, gender: UserGender, bio: String) {
        context.mayaDataStore.edit {
            it[Keys.USER_NAME] = name.trim()
            it[Keys.USER_GENDER] = gender.name
            it[Keys.USER_BIO] = bio.trim()
        }
    }

    suspend fun updateAssistantIdentity(assistantName: String, callName: String, persona: AssistantPersona) {
        context.mayaDataStore.edit {
            it[Keys.ASSISTANT_NAME] = assistantName.trim().ifBlank { "মায়া" }
            it[Keys.ASSISTANT_CALL_NAME] = callName.trim().ifBlank { "বন্ধু" }
            it[Keys.PERSONA] = persona.id
        }
    }

    suspend fun setCompanionLevel(level: CompanionLevel) {
        context.mayaDataStore.edit { it[Keys.COMPANION_LEVEL] = level.rawValue }
    }

    suspend fun setCustomCompanionProfile(relationship: String, description: String) {
        context.mayaDataStore.edit {
            it[Keys.COMPANION_LEVEL] = CompanionLevel.CUSTOM.rawValue
            it[Keys.CUSTOM_RELATIONSHIP] = relationship.trim().take(60)
            it[Keys.CUSTOM_DESCRIPTION] = description.trim().take(1000)
        }
    }

    suspend fun setActiveSubAgent(role: SubAgentRole) {
        context.mayaDataStore.edit { it[Keys.ACTIVE_SUB_AGENT] = role.rawId }
    }

    suspend fun setVoiceConfig(voiceId: String, pitch: Float, speed: Float, mode: VoiceEngineMode) {
        context.mayaDataStore.edit {
            it[Keys.VOICE_ID] = voiceId
            it[Keys.VOICE_PITCH] = pitch.coerceIn(0.85f, 1.35f)
            it[Keys.VOICE_SPEED] = speed.coerceIn(0.85f, 1.25f)
            it[Keys.VOICE_ENGINE_MODE] = mode.rawId
        }
    }

    suspend fun setPreferredMusicApp(choice: MusicAppChoice) {
        context.mayaDataStore.edit { it[Keys.MUSIC_APP] = choice.name }
    }

    suspend fun setWeatherCity(city: String) {
        context.mayaDataStore.edit { it[Keys.WEATHER_CITY] = city.trim().ifBlank { "Dhaka" } }
    }

    suspend fun setDarkThemeOverride(overrideValue: Boolean?) {
        context.mayaDataStore.edit {
            it[Keys.DARK_THEME] = when (overrideValue) {
                true -> "true"
                false -> "false"
                null -> "system"
            }
        }
    }

    suspend fun setBatterySaver(enabled: Boolean) {
        context.mayaDataStore.edit { it[Keys.BATTERY_SAVER] = enabled }
    }

    suspend fun setBiometricLock(enabled: Boolean) {
        context.mayaDataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setAppLock(enabled: Boolean) {
        context.mayaDataStore.edit { it[Keys.APP_LOCK] = enabled }
    }

    suspend fun setSetupCompleted(completed: Boolean) {
        context.mayaDataStore.edit { it[Keys.SETUP_COMPLETED] = completed }
    }

    suspend fun setGeminiApiKey(key: String) {
        encryptedPrefs?.edit()?.putString("custom_gemini_key", key.trim())?.apply()
        context.mayaDataStore.edit {
            it[Keys.CUSTOM_API_KEY_VERSION] = System.currentTimeMillis().toString()
        }
    }

    suspend fun setYouTubeChannelConfig(
        url: String,
        channelId: String,
        channelTitle: String,
        niche: String,
        oauthConnected: Boolean? = null
    ) {
        context.mayaDataStore.edit {
            it[Keys.YT_CHANNEL_URL] = url.trim().take(250)
            it[Keys.YT_CHANNEL_ID] = channelId.trim().take(80)
            it[Keys.YT_CHANNEL_TITLE] = channelTitle.trim().take(120)
            it[Keys.YT_NICHE] = niche.trim().take(120)
            if (oauthConnected != null) {
                it[Keys.YT_OAUTH_CONNECTED] = oauthConnected
            }
        }
    }
}
