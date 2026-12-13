package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    val userId: String = "",
    val name: String = "",
    val gender: String = "OTHER",
    val bio: String = "",
    val assistantName: String = "মায়া",
    val assistantCallName: String = "বন্ধু",
    val persona: String = "misti",
    val companionLevel: String = "friend",
    val customRelationship: String = "",
    val customDescription: String = "",
    val activeSubAgent: String = "general",
    val voiceId: String = "Leda",
    val voicePitch: Double = 1.19,
    val voiceSpeed: Double = 1.03,
    val voiceEngineMode: String = "gemini_neural",
    val preferredMusicApp: String = "YOUTUBE_MUSIC",
    val weatherCity: String = "Dhaka",
    val language: String = "bn",
    val batterySaver: Boolean = false,
    val biometricLock: Boolean = false,
    val appLockEnabled: Boolean = false,
    val setupCompleted: Boolean = false,
    val youtubeChannelUrl: String = "",
    val youtubeChannelId: String = "",
    val youtubeChannelTitle: String = "",
    val youtubeNiche: String = "",
    val youtubeOAuthConnected: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fromUser: Boolean = true,
    val text: String = "",
    val imageUri: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val detail: String = "",
    val category: String = "personal",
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
    val mood: String = "calm",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RuleDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val triggerPhrase: String = "",
    val actionSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SkillDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Custom",
    val instruction: String = "",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appName: String = "",
    val title: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WardrobeItemDoc(
    @DocumentId val id: String = "",
    val creatorUid: String = "",
    val creatorName: String = "",
    val name: String = "",
    val category: String = "saree",
    val description: String = "",
    val modelUrl: String = "",
    val dressingStepsPipe: String = "",
    val isPublic: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

