package com.example.model

import com.example.data.ai.VoiceFilterPreset

enum class AssistantPersona(
    val id: String,
    val displayName: String,
    val subtitle: String
) {
    MAYA("maya", "Maya", "Warm, caring & expressive companion"),
    FRIDAY("friday", "Friday", "Sharp, structured & productivity-first"),
    VENOM("venom", "Venom", "Bold, witty, unfiltered & dramatic"),
    JARVIS("jarvis", "Jarvis", "Polite, analytical & technical strategist");

    companion object {
        fun fromId(id: String): AssistantPersona =
            entries.firstOrNull { it.id == id } ?: MAYA
    }
}

enum class CompanionLevel(
    val id: String,
    val title: String,
    val summary: String,
    val requiresAgeGate: Boolean
) {
    FRIENDLY(
        id = "friendly",
        title = "Friendly",
        summary = "Warm, caring close friend with direct, judgment-free answers.",
        requiresAgeGate = false
    ),
    ROMANTIC(
        id = "romantic",
        title = "Romantic",
        summary = "Affectionate partner with playful flirting, sweet jealousy, and warmth.",
        requiresAgeGate = false
    ),
    INTENSE_18_PLUS(
        id = "intense_18_plus",
        title = "Intense (18+)",
        summary = "Deep intimacy and passionate closeness. Requires 18+ age confirmation.",
        requiresAgeGate = true
    ),
    CUSTOM(
        id = "custom",
        title = "Custom",
        summary = "Define your own name, relationship, and custom behavior instructions.",
        requiresAgeGate = false
    );

    companion object {
        fun fromId(id: String): CompanionLevel =
            entries.firstOrNull { it.id == id } ?: FRIENDLY
    }
}

enum class VoiceEngineMode(val id: String, val label: String, val description: String) {
    NORMAL("normal", "Normal", "Fast, natural conversational replies"),
    AGENTIC("agentic", "Advanced Agentic", "Multi-step reasoning, tools, coding & phone control");

    companion object {
        fun fromId(id: String): VoiceEngineMode =
            entries.firstOrNull { it.id == id } ?: AGENTIC
    }
}

enum class AppLanguage(val id: String, val label: String, val localeTag: String) {
    BANGLA("bangla", "বাংলা (Bangla)", "bn-BD"),
    HINDI("hindi", "हिन्दी (Hindi)", "hi-IN"),
    ENGLISH("english", "English", "en-US");

    companion object {
        fun fromId(id: String): AppLanguage = when (id.lowercase()) {
            "bangla", "banglish" -> BANGLA
            "hindi", "hinglish" -> HINDI
            "english" -> ENGLISH
            else -> BANGLA
        }
    }
}

enum class MusicAppChoice(val id: String, val label: String) {
    YT_MUSIC("yt_music", "YT Music"),
    SPOTIFY("spotify", "Spotify"),
    YOUTUBE("youtube", "YouTube");

    companion object {
        fun fromId(id: String): MusicAppChoice =
            entries.firstOrNull { it.id == id } ?: YT_MUSIC
    }
}

enum class UserGender(val id: String, val label: String) {
    LADKA("ladka", "Ladka"),
    LADKI("ladki", "Ladki");

    companion object {
        fun fromId(id: String): UserGender =
            entries.firstOrNull { it.id == id } ?: LADKA
    }
}

enum class SubAgentRole(
    val id: String,
    val title: String,
    val subtitle: String,
    val specializationPrompt: String
) {
    GENERAL(
        id = "general",
        title = "Maya Core Agent",
        subtitle = "All-in-one companion, daily help, voice & phone control",
        specializationPrompt = "Act as the primary balanced personal assistant handling chat, memory, and daily tasks."
    ),
    CODING_ARCHITECT(
        id = "coding_architect",
        title = "Coding & App Architect",
        subtitle = "Full-stack code, Android Kotlin, debugging, HTML/JS architecture",
        specializationPrompt = "Prioritize clean, runnable production code, architectural clarity, edge cases, and step-by-step debugging."
    ),
    STUDY_RESEARCH(
        id = "study_research",
        title = "Research & Study Tutor",
        subtitle = "Deep topic breakdowns, quizzes, exam prep, concise notes",
        specializationPrompt = "Explain concepts clearly with examples, structured bullet takeaways, and active-recall practice questions."
    ),
    CREATIVE_STUDIO(
        id = "creative_studio",
        title = "Creative & Shayari Director",
        subtitle = "Storytelling, shayari, video/image prompts & scripts",
        specializationPrompt = "Write vivid, emotionally resonant scripts, poetry, captions, and cinematic creative prompts."
    ),
    PHONE_COMMANDER(
        id = "phone_commander",
        title = "Phone & Automation Agent",
        subtitle = "Fast action planner for calls, alarms, emails, SMS & apps",
        specializationPrompt = "Be ultra-concise and action-oriented: break down commands into concrete phone actions, drafts, or checklists."
    );

    fun localizedTitle(language: AppLanguage): String = when (language) {
        AppLanguage.BANGLA -> when (this) {
            GENERAL -> "মায়া মূল সহায়ক"
            CODING_ARCHITECT -> "কোডিং ও অ্যাপ স্থপতি"
            STUDY_RESEARCH -> "গবেষণা ও পড়াশোনার শিক্ষক"
            CREATIVE_STUDIO -> "সৃজনশীল ও শায়রি পরিচালক"
            PHONE_COMMANDER -> "ফোন ও অটোমেশন সহায়ক"
        }
        AppLanguage.HINDI -> when (this) {
            GENERAL -> "माया मुख्य सहायक"
            CODING_ARCHITECT -> "कोडिंग और ऐप आर्किटेक्ट"
            STUDY_RESEARCH -> "शोध और अध्ययन शिक्षक"
            CREATIVE_STUDIO -> "रचनात्मक और शायरी निर्देशक"
            PHONE_COMMANDER -> "फ़ोन और ऑटोमेशन सहायक"
        }
        AppLanguage.ENGLISH -> title
    }

    fun localizedPrompt(language: AppLanguage): String = when (language) {
        AppLanguage.BANGLA -> when (this) {
            GENERAL -> "সকল কাজের সুষম ব্যক্তিগত সঙ্গী হিসেবে আন্তরিক কথোপকথন, স্মৃতি রক্ষা এবং দৈনন্দিন কাজে সাহায্য করো।"
            CODING_ARCHITECT -> "পরিষ্কার ও কার্যকর প্রোগ্রামিং কোড, সঠিক কাঠামো, সূক্ষ্ম ত্রুটি সমাধান এবং সহজ ধাপে সমাধানকে অগ্রাধিকার দাও।"
            STUDY_RESEARCH -> "যেকোনো বিষয় সহজ উদাহরণ, গোছানো মূল পয়েন্ট এবং অনুশীলন প্রশ্নের মাধ্যমে পরিষ্কারভাবে বোঝাও।"
            CREATIVE_STUDIO -> "গভীর আবেগময় গল্প, কবিতা, শায়রি, ক্যাপশন এবং কল্পনাপ্রসূত বর্ণনা তৈরি করো।"
            PHONE_COMMANDER -> "অত্যন্ত সংক্ষিপ্ত ও কাজের কথা বলো এবং নির্দেশ অনুযায়ী দ্রুত ফোনের কাজ, খসড়া বা তালিকা তৈরি করো।"
        }
        AppLanguage.HINDI -> when (this) {
            GENERAL -> "संतुलित व्यक्तिगत साथी के रूप में आत्मीय बातचीत, यादें सहेजने और दैनिक कार्यों में मदद करो।"
            CODING_ARCHITECT -> "साफ़ और चलने योग्य कोड, स्पष्ट ढाँचा, बारीक त्रुटियाँ और चरणबद्ध समाधान को प्राथमिकता दो।"
            STUDY_RESEARCH -> "विषयों को सरल उदाहरणों, व्यवस्थित मुख्य बिंदुओं और अभ्यास प्रश्नों के साथ स्पष्ट रूप से समझाओ।"
            CREATIVE_STUDIO -> "जीवंत, भावनात्मक रूप से गहरी कहानियाँ, कविता, शायरी और रचनात्मक पटकथाएँ लिखो।"
            PHONE_COMMANDER -> "अत्यंत संक्षिप्त और कार्य-केंद्रित रहो तथा निर्देशों के अनुसार त्वरित फ़ोन कार्य या ड्राफ्ट तैयार करो।"
        }
        AppLanguage.ENGLISH -> specializationPrompt
    }

    companion object {
        fun fromId(id: String): SubAgentRole =
            entries.firstOrNull { it.id == id } ?: GENERAL
    }
}

data class VoiceProfile(
    val id: String,
    val styleLabel: String,
    val geminiVoiceName: String,
    val personaTab: AssistantPersona,
    val pitch: Float,
    val speechRate: Float,
    val filterPreset: VoiceFilterPreset,
    val vocalCharacterPrompt: String
)

object VoiceCatalog {
    val allVoices: List<VoiceProfile> = listOf(
        VoiceProfile(
            id = "Leda",
            styleLabel = "Sweet young teen",
            geminiVoiceName = "Leda",
            personaTab = AssistantPersona.MAYA,
            pitch = 1.05f,
            speechRate = 1.0f,
            filterPreset = VoiceFilterPreset.SWEET_TEEN_SPARKLE,
            vocalCharacterPrompt = "adorable high-pitched sweet 18-year-old girl, light bubbly cute tone, bright smiling cadence, never deep or heavy"
        ),
        VoiceProfile(
            id = "Achernar",
            styleLabel = "Soft cute velvet",
            geminiVoiceName = "Achernar",
            personaTab = AssistantPersona.MAYA,
            pitch = 1.04f,
            speechRate = 1.0f,
            filterPreset = VoiceFilterPreset.VELVET_SOFT_WHISPER,
            vocalCharacterPrompt = "ultra-sweet shy delicate young girl speaking tenderly close to the ear with cute soft breaths, never deep or masculine"
        ),
        VoiceProfile(
            id = "Laomedeia",
            styleLabel = "Bubbly cutie",
            geminiVoiceName = "Laomedeia",
            personaTab = AssistantPersona.FRIDAY,
            pitch = 1.07f,
            speechRate = 1.0f,
            filterPreset = VoiceFilterPreset.BUBBLY_CUTE_BOUNCE,
            vocalCharacterPrompt = "adorable bouncy high-pitched young teen girl, playful cute teasing rhythm and bright happy giggles"
        ),
        VoiceProfile(
            id = "Zephyr",
            styleLabel = "Crystal sweetie",
            geminiVoiceName = "Zephyr",
            personaTab = AssistantPersona.FRIDAY,
            pitch = 1.05f,
            speechRate = 1.0f,
            filterPreset = VoiceFilterPreset.CRYSTAL_JOYFUL_SHINE,
            vocalCharacterPrompt = "bright crystal-clear cute young girl smiling through every word with crisp upbeat feminine sweetness"
        ),
        VoiceProfile(
            id = "Aoede",
            styleLabel = "Honey melodic",
            geminiVoiceName = "Aoede",
            personaTab = AssistantPersona.MAYA,
            pitch = 1.06f,
            speechRate = 1.0f,
            filterPreset = VoiceFilterPreset.HONEY_MELODIC_WARMTH,
            vocalCharacterPrompt = "sweet honey-voiced young girlfriend, light bright melodic femininity and tender affectionate pacing"
        ),
        VoiceProfile(
            id = "Autonoe",
            styleLabel = "Golden sweetheart",
            geminiVoiceName = "Autonoe",
            personaTab = AssistantPersona.MAYA,
            pitch = 1.06f,
            speechRate = 1.0f,
            filterPreset = VoiceFilterPreset.RADIANT_SWEET_GLOW,
            vocalCharacterPrompt = "radiant sweet-hearted cute young girl, light joyful brightness, gentle smiles and genuine closeness"
        ),
        VoiceProfile(
            id = "ZephyrChanchala",
            styleLabel = "Playful cutie",
            geminiVoiceName = "Zephyr",
            personaTab = AssistantPersona.VENOM,
            pitch = 1.08f,
            speechRate = 1.0f,
            filterPreset = VoiceFilterPreset.PLAYFUL_TEASING_SMILE,
            vocalCharacterPrompt = "playful cute teasing young girl with bubbly joyful charm, cute pouts and bright smiling pauses"
        ),
        VoiceProfile(
            id = "AchernarMoon",
            styleLabel = "Moonlight cutie",
            geminiVoiceName = "Achernar",
            personaTab = AssistantPersona.JARVIS,
            pitch = 1.05f,
            speechRate = 1.0f,
            filterPreset = VoiceFilterPreset.DREAMY_MOONLIGHT_SILK,
            vocalCharacterPrompt = "dreamy sweet young girl whispering softly and affectionately like quiet moonlight closeness, always light and feminine"
        )
    )

    fun byId(id: String): VoiceProfile {
        val exact = allVoices.firstOrNull { it.id.equals(id, ignoreCase = true) }
        if (exact != null) return exact
        val legacyMappedId = when (id.lowercase()) {
            "pulcherrima", "callirrhoe" -> "ZephyrChanchala"
            "vindemiatrix", "despina" -> "AchernarMoon"
            "kore" -> "Aoede"
            "erinome" -> "Zephyr"
            else -> "Leda"
        }
        return allVoices.first { it.id == legacyMappedId }
    }
}

data class LearnedTask(
    val id: String,
    val title: String,
    val stepsText: String,
    val tag: String,
    val promptTemplate: String
)

object BuiltInTasks {
    val defaultTasks = listOf(
        LearnedTask(
            id = "ask_gemini",
            title = "Ask Gemini",
            stepsText = "8 steps • Q&A • built-in",
            tag = "Q&A",
            promptTemplate = "Help me answer a detailed question clearly and step by step: "
        ),
        LearnedTask(
            id = "ask_chatgpt",
            title = "Second Opinion Q&A",
            stepsText = "8 steps • Q&A • built-in",
            tag = "Compare",
            promptTemplate = "Give me a structured second-opinion breakdown on: "
        ),
        LearnedTask(
            id = "gemini_video",
            title = "gemini video",
            stepsText = "16 steps • video prompt • built-in",
            tag = "Video Prompt",
            promptTemplate = "Write a cinematic AI video prompt (camera angle, lighting, motion, mood) for: "
        ),
        LearnedTask(
            id = "gemini_image",
            title = "gemini image",
            stepsText = "17 steps • image prompt • built-in",
            tag = "Image Prompt",
            promptTemplate = "Create a high-detail AI image generation prompt with lighting and style for: "
        ),
        LearnedTask(
            id = "chatgpt_image",
            title = "chatgpt image",
            stepsText = "14 steps • image prompt • built-in",
            tag = "Illustration",
            promptTemplate = "Design an artistic illustration prompt with composition and color palette for: "
        )
    )
}

data class SkillPlaybook(
    val id: String,
    val title: String,
    val category: String,
    val description: String,
    val promptTemplate: String
)

object BuiltInPlaybooks {
    val defaults = listOf(
        SkillPlaybook(
            id = "morning_briefing",
            title = "Morning Briefing",
            category = "Productivity",
            description = "Weather summary, top 3 priorities, motivational line & reminder check.",
            promptTemplate = "Give me a crisp morning briefing with 3 focus priorities, energy boost, and quick routine tips for: "
        ),
        SkillPlaybook(
            id = "smart_email_writer",
            title = "Smart Email Writer",
            category = "Communication",
            description = "Writes a clean professional or friendly email with Subject & Body.",
            promptTemplate = "Write a clear, polite email with a Subject line and short Body for this situation: "
        ),
        SkillPlaybook(
            id = "code_bug_hunter",
            title = "Code & Bug Reviewer",
            category = "Coding",
            description = "Finds root causes, security issues, and clean Kotlin/JS fixes.",
            promptTemplate = "Review this problem or code snippet, find bugs, and write a clean fixed version: "
        ),
        SkillPlaybook(
            id = "exam_flashcards",
            title = "Exam Flashcard Maker",
            category = "Study",
            description = "Turns any chapter or topic into 5 crisp Q&A flashcards.",
            promptTemplate = "Create 5 crisp active-recall flashcards (Question + concise Answer) on: "
        )
    )
}

data class UserSettings(
    val userName: String = "Friend",
    val userGender: UserGender = UserGender.LADKA,
    val phoneNumber: String = "",
    val musicApp: MusicAppChoice = MusicAppChoice.YT_MUSIC,
    val favoriteSong: String = "Kesariya",
    val assistantName: String = "Maya",
    val persona: AssistantPersona = AssistantPersona.MAYA,
    val voiceEngineMode: VoiceEngineMode = VoiceEngineMode.AGENTIC,
    val selectedVoiceId: String = "Leda",
    val companionLevel: CompanionLevel = CompanionLevel.FRIENDLY,
    val intenseAgeConfirmed: Boolean = false,
    val language: AppLanguage = AppLanguage.BANGLA,
    val autoMemoryEnabled: Boolean = true,
    val batterySaverEnabled: Boolean = false,
    val appLockEnabled: Boolean = false,
    val appLockPin: String = "",
    val biometricLockEnabled: Boolean = false,
    val activeSubAgentId: String = SubAgentRole.GENERAL.id,
    val weatherCity: String = "Dhaka",
    val darkThemeOverride: Boolean? = null,
    val geminiApiKey: String = "",
    val setupCompleted: Boolean = false,
    val customRelationship: String = "",
    val customDescription: String = ""
)

data class WeatherSummary(
    val city: String = "Dhaka",
    val temperatureC: String = "—",
    val condition: String = "No data",
    val isLoading: Boolean = false
)
