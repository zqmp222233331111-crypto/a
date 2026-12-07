package com.example.data.remote

import androidx.annotation.Keep
import com.example.model.AppLanguage
import com.example.model.AssistantPersona
import com.example.model.CompanionLevel
import com.example.model.MusicAppChoice
import com.example.model.SubAgentRole
import com.example.model.UserGender
import com.example.model.UserSettings
import com.example.model.VoiceEngineMode
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    val userId: String = "",
    val userName: String = "Friend",
    val userGender: String = UserGender.LADKA.id,
    val phoneNumber: String = "",
    val musicApp: String = MusicAppChoice.YT_MUSIC.id,
    val favoriteSong: String = "Kesariya",
    val assistantName: String = "Maya",
    val persona: String = AssistantPersona.MAYA.id,
    val voiceEngineMode: String = VoiceEngineMode.AGENTIC.id,
    val selectedVoiceId: String = "Autonoe",
    val companionLevel: String = CompanionLevel.FRIENDLY.id,
    val intenseAgeConfirmed: Boolean = false,
    val language: String = AppLanguage.BANGLA.id,
    val autoMemoryEnabled: Boolean = true,
    val batterySaverEnabled: Boolean = false,
    val weatherCity: String = "Dhaka",
    val customRelationship: String = "",
    val customDescription: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toUserSettings(
        appLockEnabled: Boolean,
        appLockPin: String,
        biometricLockEnabled: Boolean = false,
        activeSubAgentId: String = SubAgentRole.GENERAL.id,
        darkThemeOverride: Boolean?,
        geminiApiKey: String = ""
    ): UserSettings = UserSettings(
        userName = userName.ifBlank { "Friend" },
        userGender = UserGender.fromId(userGender),
        phoneNumber = phoneNumber,
        musicApp = MusicAppChoice.fromId(musicApp),
        favoriteSong = favoriteSong,
        assistantName = assistantName.ifBlank { "Maya" },
        persona = AssistantPersona.fromId(persona),
        voiceEngineMode = VoiceEngineMode.fromId(voiceEngineMode),
        selectedVoiceId = selectedVoiceId.ifBlank { "Autonoe" },
        companionLevel = CompanionLevel.fromId(companionLevel),
        intenseAgeConfirmed = intenseAgeConfirmed,
        language = AppLanguage.fromId(language),
        autoMemoryEnabled = autoMemoryEnabled,
        batterySaverEnabled = batterySaverEnabled,
        appLockEnabled = appLockEnabled,
        appLockPin = appLockPin,
        biometricLockEnabled = biometricLockEnabled,
        activeSubAgentId = activeSubAgentId.ifBlank { SubAgentRole.GENERAL.id },
        weatherCity = weatherCity.ifBlank { "Dhaka" },
        darkThemeOverride = darkThemeOverride,
        geminiApiKey = geminiApiKey,
        customRelationship = customRelationship,
        customDescription = customDescription
    )
}

@Keep
@IgnoreExtraProperties
data class ChatMessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val imageUri: String? = null,
    val personaId: String = AssistantPersona.MAYA.id,
    val companionLevelId: String = CompanionLevel.FRIENDLY.id,
    val restoredFromBackup: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "about_me",
    val content: String = "",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JournalDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val moodLabel: String = "Pyaar bhari",
    val moodEmoji: String = "💖",
    val moodSubtext: String = "Sab badhiya",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RuleDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ruleText: String = "",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SkillDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Productivity",
    val description: String = "",
    val promptTemplate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

