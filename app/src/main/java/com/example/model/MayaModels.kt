package com.example.model

import com.example.data.ai.VoiceFilterPreset

enum class AppLanguage(val code: String, val displayName: String, val localeTag: String) {
    BANGLA("bn", "বাংলা", "bn-BD"),
    HINDI("hi", "हिन्दी", "hi-IN"),
    ENGLISH("en", "English", "en-US");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: BANGLA
    }
}

enum class UserGender(val labelBn: String, val labelHi: String, val labelEn: String) {
    MALE("ছেলে", "लड़का", "Male"),
    FEMALE("মেয়ে", "लड़की", "Female"),
    OTHER("অন্যান্য", "अन्य", "Other");

    companion object {
        fun fromName(raw: String?): UserGender =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class AssistantPersona(
    val id: String,
    val titleBn: String,
    val titleHi: String,
    val titleEn: String,
    val subtitleBn: String,
    val subtitleHi: String,
    val subtitleEn: String,
    val defaultVoiceId: String
) {
    MISTI(
        id = "misti",
        titleBn = "মিষ্টি মায়া (স্বাভাবিক)",
        titleHi = "मिष्टी माया (प्यारी)",
        titleEn = "Sweet Maya",
        subtitleBn = "আদুরে, প্রাণবন্ত, হাসিখুশি ও ভীষণ যত্নশীল",
        subtitleHi = "मीठी, चुलबुली, हंसमुख और केयरिंग",
        subtitleEn = "Warm, joyful, bubbly and deeply caring",
        defaultVoiceId = "Leda"
    ),
    SHANTO(
        id = "shanto",
        titleBn = "শান্ত ও স্নিগ্ধ",
        titleHi = "शांत और सौम्य",
        titleEn = "Calm & Gentle",
        subtitleBn = "নরম, মমতাময়ী, ধীরস্থির ও আরামদায়ক কণ্ঠ",
        subtitleHi = "सुकून देने वाली शांत और मधुर आवाज़",
        subtitleEn = "Soothing, comforting and serene presence",
        defaultVoiceId = "Achernar"
    ),
    PRO(
        id = "pro",
        titleBn = "স্মার্ট প্রো",
        titleHi = "स्मार्ट प्रो",
        titleEn = "Smart Pro",
        subtitleBn = "চটপটে, বুদ্ধিমতী, স্পষ্ট ও সহায়ক",
        subtitleHi = "तेज़, समझदार, स्पष्ट और मददगार",
        subtitleEn = "Crisp, smart, bright and organized",
        defaultVoiceId = "Laomedeia"
    ),
    CHANCHALA(
        id = "chanchala",
        titleBn = "চঞ্চলা প্রজাপতি",
        titleHi = "चंचला तितली",
        titleEn = "Playful Spark",
        subtitleBn = "হাস্যরসিক, কিউট দুষ্টুমি ও প্রাণোচ্ছল বন্ধুত্ব",
        subtitleHi = "चुलबुली, मज़ेदार और प्यारी दोस्ताना बातें",
        subtitleEn = "Playful, giggly, lively and full of charm",
        defaultVoiceId = "ZephyrChanchala"
    );

    companion object {
        fun fromId(raw: String?): AssistantPersona =
            entries.firstOrNull {
                it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: MISTI
    }
}

enum class CompanionLevel(val rawValue: String) {
    ASSISTANT("assistant"),
    FRIEND("friend"),
    BEST_FRIEND("best_friend"),
    ROMANTIC("romantic"),
    YOUTUBE_GROWTH("youtube_growth"),
    CUSTOM("custom");

    companion object {
        fun fromRaw(raw: String?): CompanionLevel =
            entries.firstOrNull {
                it.rawValue.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: FRIEND
    }
}

enum class SubAgentRole(val rawId: String) {
    GENERAL("general"),
    PLANNER("planner"),
    CODER("coder"),
    STUDY("study"),
    WRITER("writer");

    companion object {
        fun fromRaw(raw: String?): SubAgentRole =
            entries.firstOrNull {
                it.rawId.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: GENERAL
    }
}

enum class VoiceEngineMode(val rawId: String) {
    GEMINI_NEURAL("gemini_neural"),
    DEVICE_TTS("device_tts");

    companion object {
        fun fromRaw(raw: String?): VoiceEngineMode =
            entries.firstOrNull {
                it.rawId.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: GEMINI_NEURAL
    }
}

enum class MusicAppChoice(val packageName: String, val label: String) {
    YOUTUBE_MUSIC("com.google.android.apps.youtube.music", "YouTube Music"),
    SPOTIFY("com.spotify.music", "Spotify"),
    YOUTUBE("com.google.android.youtube", "YouTube");

    companion object {
        fun fromName(raw: String?): MusicAppChoice =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: YOUTUBE_MUSIC
    }
}

data class VoiceProfile(
    val id: String,
    val apiVoiceName: String,
    val nameBn: String,
    val nameHi: String,
    val nameEn: String,
    val styleBn: String,
    val styleHi: String,
    val styleEn: String,
    val pitchMultiplier: Float,
    val speakingRate: Float,
    val filterPreset: VoiceFilterPreset,
    val stylePromptEn: String
) {
    fun localizedName(lang: AppLanguage): String = when (lang) {
        AppLanguage.BANGLA -> nameBn
        AppLanguage.HINDI -> nameHi
        AppLanguage.ENGLISH -> nameEn
    }

    fun localizedStyle(lang: AppLanguage): String = when (lang) {
        AppLanguage.BANGLA -> styleBn
        AppLanguage.HINDI -> styleHi
        AppLanguage.ENGLISH -> styleEn
    }
}

object VoiceCatalog {
    /**
     * Curated catalog of 8 genuinely cute, sweet, bright, youthful female voices.
     * Every profile pairs a bright female neural speaker with calibrated WSOLA pitch shifting
     * and distortion-free formant silk EQ so live calls & chat playback sound clear and distinct.
     */
    val cuteFemaleVoices: List<VoiceProfile> = listOf(
        VoiceProfile(
            id = "Leda",
            apiVoiceName = "Leda",
            nameBn = "১. লেদা · মিষ্টি পরী",
            nameHi = "1. लेदा · स्वीट परी",
            nameEn = "1. Leda · Sweet Pixie",
            styleBn = "খুব কিউট, আদুরে ও ঝলমলে তরুণী কণ্ঠ",
            styleHi = "बहुत प्यारी, क्यूट और चमकदार आवाज़",
            styleEn = "Ultra-cute, youthful, bubbly pixie voice",
            pitchMultiplier = 1.19f,
            speakingRate = 1.03f,
            filterPreset = VoiceFilterPreset.LEDA_SWEET,
            stylePromptEn = "Speak with a super cute, youthful, bright, bubbly, sweet feminine tone full of gentle smile and warmth."
        ),
        VoiceProfile(
            id = "Achernar",
            apiVoiceName = "Achernar",
            nameBn = "২. আচেনার · পাপড়ি কণ্ঠ",
            nameHi = "2. आचेनार · कोमल कली",
            nameEn = "2. Achernar · Velvet Petal",
            styleBn = "নরম মখমলে, লাজুক মিষ্টি ও আদুরে",
            styleHi = "नरम मखमली, मीठी और प्यारी आवाज़",
            styleEn = "Soft, velvety, gentle sweet young-woman voice",
            pitchMultiplier = 1.15f,
            speakingRate = 0.98f,
            filterPreset = VoiceFilterPreset.ACHERNAR_SOFT,
            stylePromptEn = "Speak in a delicate, velvety, soft sweet feminine voice with tender affection and crystal-clear diction."
        ),
        VoiceProfile(
            id = "Laomedeia",
            apiVoiceName = "Laomedeia",
            nameBn = "৩. লাওমেডিয়া · হাসিখুশি",
            nameHi = "3. लाओमेडिया · हंसमुख",
            nameEn = "3. Laomedeia · Cheerful Blossom",
            styleBn = "চটপটে, প্রাণোচ্ছল ও মধুর সুরেলা কণ্ঠ",
            styleHi = "खिलखिलाती, मधुर और ऊर्जावान लड़कियों वाली आवाज़",
            styleEn = "Bright, cheerful, melodic anime-sweet tone",
            pitchMultiplier = 1.17f,
            speakingRate = 1.04f,
            filterPreset = VoiceFilterPreset.LAOMEDEIA_CHEERFUL,
            stylePromptEn = "Speak in a bright, upbeat, cheerful, sweet youthful girl voice with musical intonation."
        ),
        VoiceProfile(
            id = "Zephyr",
            apiVoiceName = "Zephyr",
            nameBn = "৪. জেফির · স্নিগ্ধ বাতাস",
            nameHi = "4. ज़ेफ़िर · मधुर हवा",
            nameEn = "4. Zephyr · Honey Breeze",
            styleBn = "স্বচ্ছ, মিষ্টি ও রোদেলা বন্ধুসুলভ কণ্ঠ",
            styleHi = "साफ़, मीठी और प्यारी दोस्ताना आवाज़",
            styleEn = "Sunny, crystal-clear, sweet best-friend voice",
            pitchMultiplier = 1.13f,
            speakingRate = 1.00f,
            filterPreset = VoiceFilterPreset.ZEPHYR_BREEZE,
            stylePromptEn = "Speak with a light, sunny, crystal-clear and sweet friendly feminine voice."
        ),
        VoiceProfile(
            id = "Aoede",
            apiVoiceName = "Aoede",
            nameBn = "৫. আওয়েদে · সুরেলা মায়া",
            nameHi = "5. आओएदे · सुरीली माया",
            nameEn = "5. Aoede · Lyrical Charm",
            styleBn = "সঙ্গীতময়, মার্জিত ও কোমল স্নেহময়ী",
            styleHi = "सुरीली, शालीन और बेहद मीठी आवाज़",
            styleEn = "Poetic, lyrical, sweet melodic feminine voice",
            pitchMultiplier = 1.11f,
            speakingRate = 0.99f,
            filterPreset = VoiceFilterPreset.AOEDE_LYRICAL,
            stylePromptEn = "Speak in a sweet, lyrical, expressive feminine voice with warm affection."
        ),
        VoiceProfile(
            id = "Autonoe",
            apiVoiceName = "Autonoe",
            nameBn = "৬. অটোনো · প্রফুল্ল",
            nameHi = "6. ओटोनो · प्रफुल्ल",
            nameEn = "6. Autonoe · Radiant Glow",
            styleBn = "উচ্ছল, ঝকঝকে ও হাস্যোজ্জ্বল তরুণী",
            styleHi = "जीवंत, खनकती और खुशमिज़ाज़ मीठी आवाज़",
            styleEn = "Radiant, sparkling, cheerful girl voice",
            pitchMultiplier = 1.14f,
            speakingRate = 1.02f,
            filterPreset = VoiceFilterPreset.AUTONOE_RADIANT,
            stylePromptEn = "Speak with a radiant, sparkling, joyful, sweet feminine tone."
        ),
        VoiceProfile(
            id = "ZephyrChanchala",
            apiVoiceName = "Zephyr",
            nameBn = "৭. চঞ্চলা · কিউট দুষ্টু",
            nameHi = "7. चंचला · चुलबुली",
            nameEn = "7. Chanchala · Cute Spark",
            styleBn = "অত্যন্ত আদুরে, খিলখিলে ও প্রাণবন্ত",
            styleHi = "सुपर क्यूट, चुलबुली और खनकती आवाज़",
            styleEn = "Extra-cute, high-sparkle, playful anime-style girl voice",
            pitchMultiplier = 1.23f,
            speakingRate = 1.05f,
            filterPreset = VoiceFilterPreset.CHANCHALA_SPARK,
            stylePromptEn = "Speak like an extra cute, lively, playful young girl with sparkling smiles and crisp cheerful charm."
        ),
        VoiceProfile(
            id = "AchernarMoon",
            apiVoiceName = "Achernar",
            nameBn = "৮. চাঁদনী · জোছনা রাত",
            nameHi = "8. चांदनी · मूनलाइट",
            nameEn = "8. Moonbeam · Midnight Velvet",
            styleBn = "গভীর রাতের স্নিগ্ধ, মায়াবী ও কোমল আদর",
            styleHi = "चांदनी रात जैसी कोमल, प्यारी और शांत आवाज़",
            styleEn = "Dreamy, tender, sweet lullaby-soft feminine voice",
            pitchMultiplier = 1.12f,
            speakingRate = 0.97f,
            filterPreset = VoiceFilterPreset.MOONBEAM_DREAMY,
            stylePromptEn = "Speak in a gentle, dreamy, soothing, affectionate feminine voice, soft like moonlight."
        )
    )

    val allVoices: List<VoiceProfile> get() = cuteFemaleVoices

    fun findVoice(id: String?): VoiceProfile {
        if (id.isNullOrBlank()) return cuteFemaleVoices.first()
        return cuteFemaleVoices.firstOrNull {
            it.id.equals(id, ignoreCase = true) ||
                it.apiVoiceName.equals(id, ignoreCase = true)
        } ?: cuteFemaleVoices.first()
    }
}

data class UserSettings(
    val language: AppLanguage = AppLanguage.BANGLA,
    val userName: String = "",
    val userGender: UserGender = UserGender.OTHER,
    val userBio: String = "",
    val assistantName: String = "মায়া",
    val assistantCallName: String = "বন্ধু",
    val persona: AssistantPersona = AssistantPersona.MISTI,
    val companionLevel: CompanionLevel = CompanionLevel.FRIEND,
    val customRelationship: String = "",
    val customDescription: String = "",
    val activeSubAgent: SubAgentRole = SubAgentRole.GENERAL,
    val voiceId: String = "Leda",
    val voicePitch: Float = 1.19f,
    val voiceSpeed: Float = 1.03f,
    val voiceEngineMode: VoiceEngineMode = VoiceEngineMode.GEMINI_NEURAL,
    val preferredMusicApp: MusicAppChoice = MusicAppChoice.YOUTUBE_MUSIC,
    val weatherCity: String = "Dhaka",
    val darkThemeOverride: Boolean? = null,
    val batterySaver: Boolean = false,
    val biometricLock: Boolean = false,
    val appLockEnabled: Boolean = false,
    val setupCompleted: Boolean = false,
    val customApiKey: String = "",
    val youtubeChannelUrl: String = "",
    val youtubeChannelId: String = "",
    val youtubeChannelTitle: String = "",
    val youtubeNiche: String = "",
    val youtubeOAuthConnected: Boolean = false
)

data class YouTubeVideoSummary(
    val videoId: String,
    val title: String,
    val publishedAt: String = "",
    val viewsText: String = "",
    val descriptionSnippet: String = "",
    val tags: List<String> = emptyList(),
    val categoryId: String = "22",
    val privacyStatus: String = "public"
)

data class YouTubeChannelInsight(
    val channelId: String,
    val channelTitle: String,
    val channelUrl: String,
    val subscriberSummary: String = "",
    val descriptionSnippet: String = "",
    val recentVideos: List<YouTubeVideoSummary> = emptyList(),
    val isOAuthAuthenticated: Boolean = false,
    val lastSyncedMs: Long = System.currentTimeMillis()
)

data class WeatherSummary(
    val city: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val windKmh: Double,
    val condition: String,
    val rawCode: Int = 0
)

data class LearnedTask(
    val id: String = "",
    val name: String = "",
    val triggerPhrase: String = "",
    val actionSummary: String = "",
    val isBuiltIn: Boolean = false
)

data class SkillPlaybook(
    val id: String = "",
    val title: String = "",
    val category: String = "",
    val instruction: String = "",
    val isEnabled: Boolean = true
)

object BuiltInTasks {
    fun list(lang: AppLanguage): List<LearnedTask> = when (lang) {
        AppLanguage.BANGLA -> listOf(
            LearnedTask("t_cache", "সব অ্যাপ ক্যাশ ক্লিয়ার", "সব অ্যাপের ক্যাশ পরিষ্কার করো", "সিস্টেমে ইনস্টল থাকা অ্যাপগুলোর ক্যাশ নিরাপদে পরিষ্কার করে", true),
            LearnedTask("t_weather", "লাইভ আবহাওয়া আপডেট", "আজকের আবহাওয়া কেমন", "বাংলা/ইংরেজি শহর ও জেলা অনুযায়ী রিয়েল-টাইম আবহাওয়া আনে", true),
            LearnedTask("t_alarm", "সকালের অ্যালার্ম সেট", "সকাল ৬টায় অ্যালার্ম দাও", "ভয়েস বা চ্যাট থেকে সরাসরি অ্যালার্ম/টাইমার সেট করে", true),
            LearnedTask("t_wa", "হোয়াটসঅ্যাপ ও মেসেজ", "হোয়াটসঅ্যাপে মেসেজ পাঠাও", "অ্যাপ খুলে অটোনোমাসভাবে ধাপে ধাপে টাইপ ও ট্যাপ করে", true),
            LearnedTask("t_flashlight", "টর্চলাইট কন্ট্রোল", "ফ্ল্যাশলাইট জ্বালাও/নেভাও", "এক কমান্ডেই ফোনের টর্চ অন বা অফ করে", true),
            LearnedTask("t_news", "লাইভ সংবাদ ও সার্চ", "আজকের তাজা খবর বলো", "ওয়েব সার্চ ও নিউজ ফিড থেকে রিয়েল-টাইম তথ্য আনে", true)
        )
        AppLanguage.HINDI -> listOf(
            LearnedTask("t_cache", "सभी ऐप कैश साफ़", "सभी ऐप्स का कैश क्लियर करो", "इंस्टॉल्ड ऐप्स का कैश सुरक्षित रूप से साफ़ करती है", true),
            LearnedTask("t_weather", "लाइव मौसम अपडेट", "आज का मौसम कैसा है", "शहर व ज़िले के अनुसार रीयल-टाइम मौसम लाती है", true),
            LearnedTask("t_alarm", "अलार्म और टाइमर", "सुबह 6 बजे का अलार्म लगाओ", "सीधे अलार्म और काउंटडाउन टाइमर सेट करती है", true),
            LearnedTask("t_wa", "ऑटोनॉमस ऐप एक्शन", "व्हाट्सएप खोलकर मैसेज भेजो", "स्क्रीन देखकर स्टेप-बाय-स्टेप टैप व टाइप करती है", true),
            LearnedTask("t_flashlight", "टॉर्च कंट्रोल", "फ्लैशलाइट चालू/बंद करो", "फ़ोन की फ्लैशलाइट तुरंत कंट्रोल करती है", true),
            LearnedTask("t_news", "लाइव वेब सर्च", "आज की ताज़ा खबरें बताओ", "वेब और न्यूज़ से ताज़ा जानकारी लाती है", true)
        )
        AppLanguage.ENGLISH -> listOf(
            LearnedTask("t_cache", "One-Tap Cache Cleaner", "Clear all app caches", "Safely clears cache across installed apps without clearing data", true),
            LearnedTask("t_weather", "Live Local Weather", "What's the weather today", "Fetches real-time weather by city or district", true),
            LearnedTask("t_alarm", "Alarm & Timer", "Set alarm for 6 AM", "Sets native phone alarms and timers directly", true),
            LearnedTask("t_wa", "Multi-Step Screen Agent", "Open WhatsApp and message", "Inspects screen, taps, scrolls, and types end-to-end", true),
            LearnedTask("t_flashlight", "Flashlight Control", "Turn flashlight on/off", "Toggles device camera torch instantly", true),
            LearnedTask("t_news", "Live Web & News Search", "Search latest news today", "Pulls real-time headlines and facts online", true)
        )
    }
}

object BuiltInPlaybooks {
    fun list(lang: AppLanguage): List<SkillPlaybook> = when (lang) {
        AppLanguage.BANGLA -> listOf(
            SkillPlaybook("pb_care", "দৈনন্দিন যত্ন ও খোঁজখবর", "সহচরী", "প্রতিটি কথার শুরুতে নাম ধরে স্নেহময়ভাবে খোঁজ নেবে এবং চাপ কম থাকলে মজার টিপস দেবে।", true),
            SkillPlaybook("pb_auto", "স্মার্ট ক্যাশ ক্লিনার গাইড", "ফোন কন্ট্রোল", "ইউজার স্টোরেজ বা স্পিড নিয়ে বললে ধাপে ধাপে ব্যাকগ্রাউন্ডে সব অ্যাপের ক্যাশ পরিষ্কার করবে।", true),
            SkillPlaybook("pb_study", "সহজ ব্যাখ্যা ও নোট", "স্টাডি", "জটিল বিষয়কে ছোট পয়েন্টে ও বাংলা/হিংলিশ উদাহরণে বুঝিয়ে বলবে।", true)
        )
        AppLanguage.HINDI -> listOf(
            SkillPlaybook("pb_care", "प्यारी केयरिंग रूटीन", "कम्पैनियन", "बातचीत में नाम लेकर प्यार से हालचाल पूछेगी और पॉजिटिव मूड बनाए रखेगी।", true),
            SkillPlaybook("pb_auto", "स्मार्ट कैश क्लीनर", "फोन कंट्रोल", "स्टोरेज या स्लो होने पर एक बार कहने से ही सुरक्षित कैश क्लीन करेगी।", true),
            SkillPlaybook("pb_study", "आसान स्टडी गाइड", "स्टडी", "कठिन विषयों को आसान उदाहरणों और छोटे पॉइंट्स में समझाएगी।", true)
        )
        AppLanguage.ENGLISH -> listOf(
            SkillPlaybook("pb_care", "Warm Caring Companion", "Companion", "Greets warmly by name, remembers preferences, and checks in naturally.", true),
            SkillPlaybook("pb_auto", "Safe Cache Sweep", "Device Control", "Runs the cancellable Storage Cache cleaner across user apps safely.", true),
            SkillPlaybook("pb_study", "Bite-Sized Explanations", "Study", "Breaks complex questions down with clear intuition and examples.", true)
        )
    }
}

enum class WardrobeCategory(val id: String, val labelBn: String, val labelHi: String, val labelEn: String) {
    ALL("all", "সবগুলো", "सभी", "All"),
    SAREE("saree", "শাড়ি", "साड़ी", "Saree"),
    KURTI("kurti", "কুর্তি ও সালোয়ার", "कुर्ती", "Kurti"),
    LEHENGA("lehenga", "লেহেঙ্গা", "लहंगा", "Lehenga"),
    CASUAL("casual", "আধুনিক ক্যাজুয়াল", "कैज़ुअल", "Casual"),
    WESTERN("western", "ওয়েস্টার্ন", "वेस्टर्न", "Western"),
    EVENING("evening", "পার্টি ড্রেস", "पार्टी ड्रेस", "Evening"),
    CUSTOM("custom", "আমার ৩ডি ফাইল", "मेरी 3D फ़ाइल", "My 3D Files");

    fun localizedLabel(lang: AppLanguage): String = when (lang) {
        AppLanguage.BANGLA -> labelBn
        AppLanguage.HINDI -> labelHi
        AppLanguage.ENGLISH -> labelEn
    }

    companion object {
        fun fromId(raw: String?): WardrobeCategory =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: CASUAL
    }
}

enum class StudioBackdrop(
    val id: String,
    val hexColor: String,
    val labelBn: String,
    val labelHi: String,
    val labelEn: String
) {
    DARK_STUDIO("dark_studio", "#121324", "ডার্ক স্টুডিও", "डार्क स्टूडियो", "Dark Studio"),
    GREEN_SCREEN("green_screen", "#00FF00", "গ্রিন স্ক্রিন", "ग्रीन स्क्रीन", "Green Screen"),
    BLUE_SCREEN("blue_screen", "#0047FF", "ব্লু স্ক্রিন", "ब्लू स्क्रीन", "Blue Screen"),
    WARM_ROOM("warm_room", "#2A1F1D", "ওয়ার্ম রুম", "वॉर्म रूम", "Warm Studio"),
    NEON_DESK("neon_desk", "#1B1035", "নিয়ন স্টুডিও", "नियॉन स्टूडियो", "Neon Studio");

    fun localizedLabel(lang: AppLanguage): String = when (lang) {
        AppLanguage.BANGLA -> labelBn
        AppLanguage.HINDI -> labelHi
        AppLanguage.ENGLISH -> labelEn
    }
}

enum class AvatarCameraPreset(
    val id: String,
    val labelBn: String,
    val labelHi: String,
    val labelEn: String
) {
    FULL_BODY("full", "ফুল বডি", "फुल बॉडी", "Full Body"),
    HALF_BODY("half", "হাফ বডি", "हाफ बॉडी", "Half Body"),
    PORTRAIT("portrait", "ক্লোজ-আপ", "क्लोज़-अप", "Portrait");

    fun localizedLabel(lang: AppLanguage): String = when (lang) {
        AppLanguage.BANGLA -> labelBn
        AppLanguage.HINDI -> labelHi
        AppLanguage.ENGLISH -> labelEn
    }
}

enum class AvatarAction(
    val id: String,
    val labelBn: String,
    val labelHi: String,
    val labelEn: String
) {
    IDLE("idle", "স্বাভাবিক", "सामान्य", "Idle"),
    WAVE("wave", "হাত নাড়াও", "हाथ हिलाएं", "Wave"),
    DANCE("dance", "নাচো", "नाचें", "Dance"),
    SIT("sit", "বসো", "बैठें", "Sit"),
    BOW("bow", "সালাম / নমস্কার", "नमस्ते", "Greet"),
    SPIN("spin", "ঘুরে দেখাও", "घूमकर दिखाएं", "Twirl"),
    SALUTE("salute", "স্যালুট", "सैल्यूट", "Salute"),
    HEART("heart", "হার্ট পোজ", "हार्ट पोज़", "Heart"),
    NOD("nod", "হ্যাঁ মাথা নাড়াও", "हाँ में सिर हिलाएं", "Nod"),
    THINK("think", "ভাবো", "सोचें", "Think"),
    SHY("shy", "লাজুক হাসি", "शर्मीली मुस्कान", "Shy"),
    HAPPY("happy", "খুশি লাফ", "खुशी", "Happy"),
    SAD("sad", "মন খারাপ", "उदास", "Sad"),
    WALK("walk", "হাঁটো", "चलें", "Walk"),
    CUSTOM_POSE("custom_pose", "কাস্টম পোজ", "कस्टम पोज़", "Custom Pose");

    fun localizedLabel(lang: AppLanguage): String = when (lang) {
        AppLanguage.BANGLA -> labelBn
        AppLanguage.HINDI -> labelHi
        AppLanguage.ENGLISH -> labelEn
    }

    companion object {
        fun fromId(raw: String?): AvatarAction {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.id == clean || it.name.equals(clean, ignoreCase = true) }
                ?: when {
                    "wave" in clean || "হাত" in clean -> WAVE
                    "dance" in clean || "নাচ" in clean -> DANCE
                    "sit" in clean || "বস" in clean -> SIT
                    "bow" in clean || "নমস্কার" in clean || "সালাম" in clean -> BOW
                    "spin" in clean || "ঘুর" in clean || "twirl" in clean -> SPIN
                    "salute" in clean -> SALUTE
                    "heart" in clean || "ভালোবাসা" in clean -> HEART
                    "nod" in clean || "হ্যাঁ" in clean -> NOD
                    "think" in clean || "ভাব" in clean -> THINK
                    "shy" in clean || "লাজুক" in clean -> SHY
                    "happy" in clean || "খুশি" in clean -> HAPPY
                    "sad" in clean || "মন খারাপ" in clean -> SAD
                    "walk" in clean || "হাঁট" in clean -> WALK
                    else -> WAVE
                }
        }
    }
}

data class DressingStage(
    val stepIndex: Int = 0, // 0 = idle (not dressing), 1..4 = modest styling sequence
    val title: String = "",
    val detail: String = "",
    val progress: Float = 0f
)

data class WardrobeItem(
    val id: String,
    val name: String,
    val category: WardrobeCategory,
    val description: String,
    val creatorName: String = "Maya Studio",
    val accentHex: String = "#9D84FF",
    val secondaryHex: String = "#FF84C8",
    val drawableKey: String = "",
    val modelUrlOrPath: String = "",
    val isLocalFile: Boolean = false,
    val isCommunityShared: Boolean = false,
    val dressingSteps: List<String> = emptyList()
) {
    fun effectiveModelLoadUrl(): String {
        if (modelUrlOrPath.isBlank()) return ""
        return when {
            modelUrlOrPath.startsWith("local:") -> {
                val fileName = modelUrlOrPath.removePrefix("local:")
                "https://maya-studio.local/models/$fileName"
            }
            modelUrlOrPath.startsWith("asset:") -> {
                val fileName = modelUrlOrPath.removePrefix("asset:")
                "https://maya-studio.local/assets_models/$fileName"
            }
            else -> modelUrlOrPath
        }
    }
}

