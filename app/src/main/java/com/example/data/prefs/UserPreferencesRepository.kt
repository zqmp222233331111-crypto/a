package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.CustomVoiceRecord
import com.example.model.MusicAppChoice
import com.example.model.SubAgentRole
import com.example.model.UserGender
import com.example.model.UserSettings
import com.example.model.VoiceEngineMode
import com.example.model.VoiceGenderTag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "maya_user_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_GENDER = stringPreferencesKey("user_gender")
        val PHONE_NUMBER = stringPreferencesKey("phone_number")
        val MUSIC_APP = stringPreferencesKey("music_app")
        val FAVORITE_SONG = stringPreferencesKey("favorite_song")
        val ASSISTANT_NAME = stringPreferencesKey("assistant_name")
        val PERSONA = stringPreferencesKey("persona")
        val VOICE_ENGINE_MODE = stringPreferencesKey("voice_engine_mode")
        val SELECTED_VOICE_ID = stringPreferencesKey("selected_voice_id")
        val COMPANION_LEVEL = stringPreferencesKey("companion_level")
        val INTENSE_AGE_CONFIRMED = booleanPreferencesKey("intense_age_confirmed")
        val LANGUAGE = stringPreferencesKey("language")
        val AUTO_MEMORY_ENABLED = booleanPreferencesKey("auto_memory_enabled")
        val BATTERY_SAVER_ENABLED = booleanPreferencesKey("battery_saver_enabled")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN = stringPreferencesKey("app_lock_pin")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val ACTIVE_SUB_AGENT_ID = stringPreferencesKey("active_sub_agent_id")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val DARK_THEME_MODE = stringPreferencesKey("dark_theme_mode")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        val CUSTOM_RELATIONSHIP = stringPreferencesKey("custom_relationship")
        val CUSTOM_DESCRIPTION = stringPreferencesKey("custom_description")
        val CUSTOM_VOICES_JSON = stringPreferencesKey("custom_voices_json")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val darkOverride = when (prefs[Keys.DARK_THEME_MODE]) {
            "dark" -> true
            "light" -> false
            else -> null
        }
        UserSettings(
            userName = prefs[Keys.USER_NAME]?.ifBlank { "Friend" } ?: "Friend",
            userGender = UserGender.fromId(prefs[Keys.USER_GENDER] ?: "ladka"),
            phoneNumber = prefs[Keys.PHONE_NUMBER] ?: "",
            musicApp = MusicAppChoice.fromId(prefs[Keys.MUSIC_APP] ?: "yt_music"),
            favoriteSong = prefs[Keys.FAVORITE_SONG] ?: "Kesariya",
            assistantName = prefs[Keys.ASSISTANT_NAME]?.ifBlank { "Maya" } ?: "Maya",
            persona = AssistantPersona.fromId(prefs[Keys.PERSONA] ?: "maya"),
            voiceEngineMode = VoiceEngineMode.fromId(prefs[Keys.VOICE_ENGINE_MODE] ?: "agentic"),
            selectedVoiceId = prefs[Keys.SELECTED_VOICE_ID] ?: "Autonoe",
            companionLevel = CompanionLevel.fromId(prefs[Keys.COMPANION_LEVEL] ?: "friendly"),
            intenseAgeConfirmed = prefs[Keys.INTENSE_AGE_CONFIRMED] ?: false,
            language = AppLanguage.fromId(prefs[Keys.LANGUAGE] ?: "bangla"),
            autoMemoryEnabled = prefs[Keys.AUTO_MEMORY_ENABLED] ?: true,
            batterySaverEnabled = prefs[Keys.BATTERY_SAVER_ENABLED] ?: false,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            appLockPin = prefs[Keys.APP_LOCK_PIN] ?: "",
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
            activeSubAgentId = prefs[Keys.ACTIVE_SUB_AGENT_ID] ?: SubAgentRole.GENERAL.id,
            weatherCity = prefs[Keys.WEATHER_CITY]?.ifBlank { "Dhaka" } ?: "Dhaka",
            darkThemeOverride = darkOverride,
            geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
            setupCompleted = prefs[Keys.SETUP_COMPLETED] ?: false,
            customRelationship = prefs[Keys.CUSTOM_RELATIONSHIP] ?: "",
            customDescription = prefs[Keys.CUSTOM_DESCRIPTION] ?: ""
        )
    }

    suspend fun updatePersonal(
        userName: String,
        gender: UserGender,
        phoneNumber: String,
        musicApp: MusicAppChoice,
        favoriteSong: String,
        geminiApiKey: String? = null
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = userName.trim().ifBlank { "Friend" }
            prefs[Keys.USER_GENDER] = gender.id
            prefs[Keys.PHONE_NUMBER] = phoneNumber.trim()
            prefs[Keys.MUSIC_APP] = musicApp.id
            prefs[Keys.FAVORITE_SONG] = favoriteSong.trim().ifBlank { "Kesariya" }
            if (geminiApiKey != null) {
                prefs[Keys.GEMINI_API_KEY] = geminiApiKey.trim()
            }
        }
    }

    suspend fun updateAssistantIdentity(
        assistantName: String,
        persona: AssistantPersona,
        language: AppLanguage,
        autoMemoryEnabled: Boolean
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ASSISTANT_NAME] = assistantName.trim().ifBlank { "Maya" }
            prefs[Keys.PERSONA] = persona.id
            prefs[Keys.LANGUAGE] = language.id
            prefs[Keys.AUTO_MEMORY_ENABLED] = autoMemoryEnabled
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.id
        }
    }

    suspend fun setVoiceConfig(mode: VoiceEngineMode, voiceId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VOICE_ENGINE_MODE] = mode.id
            prefs[Keys.SELECTED_VOICE_ID] = voiceId
        }
    }

    suspend fun setCompanionLevel(level: CompanionLevel, ageConfirmed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.COMPANION_LEVEL] = level.id
            prefs[Keys.INTENSE_AGE_CONFIRMED] = ageConfirmed
        }
    }

    suspend fun setBatterySaver(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BATTERY_SAVER_ENABLED] = enabled
        }
    }

    suspend fun setAppLock(enabled: Boolean, pin: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
            prefs[Keys.APP_LOCK_PIN] = pin
        }
    }

    suspend fun setBiometricLock(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_LOCK_ENABLED] = enabled
        }
    }

    suspend fun setActiveSubAgent(subAgentId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_SUB_AGENT_ID] = subAgentId
        }
    }

    suspend fun setWeatherCity(city: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WEATHER_CITY] = city.trim().ifBlank { "Dhaka" }
        }
    }

    suspend fun setDarkThemeOverride(dark: Boolean?) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_THEME_MODE] = when (dark) {
                true -> "dark"
                false -> "light"
                null -> "system"
            }
        }
    }

    suspend fun setGeminiApiKey(apiKey: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GEMINI_API_KEY] = apiKey.trim()
        }
    }

    suspend fun setSetupCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SETUP_COMPLETED] = completed
        }
    }

    suspend fun setCustomCompanionProfile(
        userName: String,
        relationship: String,
        description: String
    ) {
        context.dataStore.edit { prefs ->
            val cleanUser = userName.trim()
            if (cleanUser.isNotBlank()) {
                prefs[Keys.USER_NAME] = cleanUser
            }
            prefs[Keys.CUSTOM_RELATIONSHIP] = relationship.trim()
            prefs[Keys.CUSTOM_DESCRIPTION] = description.trim()
            prefs[Keys.COMPANION_LEVEL] = CompanionLevel.CUSTOM.id
        }
    }

    val customVoicesFlow: Flow<List<CustomVoiceRecord>> = context.dataStore.data.map { prefs ->
        decodeCustomVoices(prefs[Keys.CUSTOM_VOICES_JSON].orEmpty())
    }

    suspend fun addCustomVoice(record: CustomVoiceRecord) {
        context.dataStore.edit { prefs ->
            val current = decodeCustomVoices(prefs[Keys.CUSTOM_VOICES_JSON].orEmpty()).toMutableList()
            current.removeAll { it.id == record.id || it.geminiVoiceId == record.geminiVoiceId }
            current.add(0, record)
            prefs[Keys.CUSTOM_VOICES_JSON] = encodeCustomVoices(current)
        }
    }

    suspend fun deleteCustomVoice(id: String) {
        context.dataStore.edit { prefs ->
            val current = decodeCustomVoices(prefs[Keys.CUSTOM_VOICES_JSON].orEmpty())
                .filterNot { it.id == id }
            prefs[Keys.CUSTOM_VOICES_JSON] = encodeCustomVoices(current)
        }
    }

    private fun decodeCustomVoices(raw: String): List<CustomVoiceRecord> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val geminiId = obj.optString("geminiVoiceId").trim()
                if (geminiId.isBlank()) return@mapNotNull null
                CustomVoiceRecord(
                    id = obj.optString("id").ifBlank { geminiId },
                    displayName = obj.optString("displayName").ifBlank { "Custom Voice" },
                    gender = VoiceGenderTag.fromId(obj.optString("gender")),
                    languageCode = obj.optString("languageCode").ifBlank { "en-US" },
                    geminiVoiceId = geminiId,
                    sourceType = obj.optString("sourceType").ifBlank { "replicated" },
                    createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeCustomVoices(list: List<CustomVoiceRecord>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("displayName", item.displayName)
                    .put("gender", item.gender.id)
                    .put("languageCode", item.languageCode)
                    .put("geminiVoiceId", item.geminiVoiceId)
                    .put("sourceType", item.sourceType)
                    .put("createdAtMs", item.createdAtMs)
            )
        }
        return arr.toString()
    }
}
