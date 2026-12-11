package com.example

import com.example.model.AppLanguage
import com.example.ui.i18n.mayaStringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun appLanguagesContainOnlyPureBanglaHindiEnglish() {
        assertEquals(
            listOf(AppLanguage.BANGLA, AppLanguage.HINDI, AppLanguage.ENGLISH),
            AppLanguage.entries
        )
    }

    @Test
    fun legacyLanguageIdsMapCleanlyToPureLanguages() {
        assertEquals(AppLanguage.BANGLA, AppLanguage.fromId("banglish"))
        assertEquals(AppLanguage.BANGLA, AppLanguage.fromId("bangla"))
        assertEquals(AppLanguage.HINDI, AppLanguage.fromId("hinglish"))
        assertEquals(AppLanguage.HINDI, AppLanguage.fromId("hindi"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromId("english"))
        assertEquals(AppLanguage.BANGLA, AppLanguage.fromId("unknown_value"))
    }

    @Test
    fun mayaStringsAreDistinctAndNonBlankForAllLanguages() {
        val bn = mayaStringsFor(AppLanguage.BANGLA)
        val hi = mayaStringsFor(AppLanguage.HINDI)
        val en = mayaStringsFor(AppLanguage.ENGLISH)

        listOf(bn, hi, en).forEach { s ->
            assertTrue(s.navHome.isNotBlank())
            assertTrue(s.navScan.isNotBlank())
            assertTrue(s.navMemories.isNotBlank())
            assertTrue(s.navChat.isNotBlank())
            assertTrue(s.authAppTitle.isNotBlank())
            assertTrue(s.settingsTitle.isNotBlank())
            assertTrue(s.liveEnd.isNotBlank())
        }

        assertNotEquals(bn.navHome, hi.navHome)
        assertNotEquals(bn.navHome, en.navHome)
        assertNotEquals(hi.navHome, en.navHome)

        assertNotEquals(bn.settingsTitle, hi.settingsTitle)
        assertNotEquals(bn.settingsTitle, en.settingsTitle)
        assertNotEquals(hi.settingsTitle, en.settingsTitle)
    }

    @Test
    fun emotionalExpressionPromptCoversAllLanguagesAndRespectsMinorFlag() {
        val bnFull = com.example.data.ai.EmotionalExpressionPrompt.forLanguage(AppLanguage.BANGLA, includeKissing = true)
        val hiFull = com.example.data.ai.EmotionalExpressionPrompt.forLanguage(AppLanguage.HINDI, includeKissing = true)
        val enFull = com.example.data.ai.EmotionalExpressionPrompt.forLanguage(AppLanguage.ENGLISH, includeKissing = true)
        val bnSafe = com.example.data.ai.EmotionalExpressionPrompt.forLanguage(AppLanguage.BANGLA, includeKissing = false)

        assertTrue(bnFull.contains("চুমু") && bnFull.contains("ঈর্ষা") && bnFull.contains("হাসি") && bnFull.contains("কান্না"))
        assertTrue(!bnFull.contains("Kissing") && !bnFull.contains("Jealous"))
        assertTrue(hiFull.contains("चूमना") && hiFull.contains("ईर्ष्या") && hiFull.contains("हँसी") && hiFull.contains("रोना"))
        assertTrue(!hiFull.contains("Kissing") && !hiFull.contains("Jealous"))
        assertTrue(enFull.contains("Kissing") && enFull.contains("Jealousy") && enFull.contains("Laughter") && enFull.contains("Crying"))
        assertTrue(!bnSafe.contains("চুমু") && bnSafe.contains("হাসি") && bnSafe.contains("কান্না"))
    }

    @Test
    fun banglaAndHindiSystemInstructionsContainNoEnglishProseLeaks() {
        val repo = com.example.data.ai.FirebaseAiRepository(useFirebaseAiLogic = false)
        val bnSettings = com.example.model.UserSettings(
            userName = "রাহুল",
            assistantName = "মায়া",
            language = AppLanguage.BANGLA
        )
        val hiSettings = com.example.model.UserSettings(
            userName = "राहुल",
            assistantName = "माया",
            language = AppLanguage.HINDI
        )

        val bnPrompt = repo.buildSystemInstruction(bnSettings)
        val hiPrompt = repo.buildSystemInstruction(hiSettings)

        assertTrue(bnPrompt.contains("খাঁটি") && bnPrompt.contains("বাংলায়"))
        assertTrue(!bnPrompt.contains("Act as the primary balanced") && !bnPrompt.contains("User-এর") && !bnPrompt.contains("Friendly"))

        assertTrue(hiPrompt.contains("शुद्ध") && hiPrompt.contains("हिन्दी"))
        assertTrue(!hiPrompt.contains("Act as the primary balanced") && !hiPrompt.contains("Companion Mode"))
    }

    @Test
    fun companionModesAreDistinctAndContainNoBreakingSpeechInstructions() {
        val repo = com.example.data.ai.FirebaseAiRepository(useFirebaseAiLogic = false)
        val forbiddenSpeechPhrases = listOf(
            "ভেঙে ভেঙে", "গলা ভেঙে", "কথা আটকে", "ভাঙা ভাঙা",
            "भर्रा", "अटक", "voice cracks", "words break off", "stumble"
        )

        val bnFriendly = repo.buildSystemInstruction(
            com.example.model.UserSettings(
                userName = "রাহুল",
                assistantName = "মায়া",
                language = AppLanguage.BANGLA,
                companionLevel = com.example.model.CompanionLevel.FRIENDLY
            )
        )
        val bnRomantic = repo.buildSystemInstruction(
            com.example.model.UserSettings(
                userName = "রাহুল",
                assistantName = "মায়া",
                language = AppLanguage.BANGLA,
                companionLevel = com.example.model.CompanionLevel.ROMANTIC
            )
        )
        val bnIntense = repo.buildSystemInstruction(
            com.example.model.UserSettings(
                userName = "রাহুল",
                assistantName = "মায়া",
                language = AppLanguage.BANGLA,
                companionLevel = com.example.model.CompanionLevel.INTENSE_18_PLUS
            )
        )

        assertNotEquals(bnFriendly, bnRomantic)
        assertNotEquals(bnRomantic, bnIntense)
        assertNotEquals(bnFriendly, bnIntense)

        // Friendly must never get kissing/jealousy instructions
        assertTrue(bnFriendly.contains("বন্ধুত্বপূর্ণ মোডে"))
        assertTrue(!bnFriendly.contains("চুমু ও নৈকট্য") && !bnFriendly.contains("ঈর্ষা ও অভিমান"))

        // Romantic & Intense get distinct intensity levels + frequent breathing when extra warm
        assertTrue(bnRomantic.contains("রোমান্টিক মোডে") && bnRomantic.contains("চুমু ও নৈকট্য") && bnRomantic.contains("ঘন ঘন উষ্ণ নিঃশ্বাস"))
        assertTrue(bnIntense.contains("ইনটেন্স (১৮+) মোডে") && bnIntense.contains("শারীরিক নৈকট্য") && bnIntense.contains("ঘন ঘন উষ্ণ নিঃশ্বাস"))
        assertTrue(bnFriendly.contains("স্বাভাবিকভাবে নিঃশ্বাস"))

        // Zero breaking/choppy speech instructions across all 3 languages and modes
        val allPrompts = buildList {
            add(bnFriendly)
            add(bnRomantic)
            add(bnIntense)
            for (lang in AppLanguage.entries) {
                for (level in com.example.model.CompanionLevel.entries) {
                    if (level != com.example.model.CompanionLevel.CUSTOM) {
                        add(com.example.data.ai.EmotionalExpressionPrompt.companionModeBlock(lang, level, "Maya", "Rahul"))
                        add(com.example.data.ai.EmotionalExpressionPrompt.forLanguage(lang, level, includeKissing = true))
                    }
                    add(com.example.data.ai.EmotionalExpressionPrompt.liveVoiceBreathingDirective(lang, level))
                    add(
                        com.example.data.ai.EmotionalExpressionPrompt.liveInitialGreeting(
                            com.example.model.UserSettings(userName = "Rahul", language = lang, companionLevel = level)
                        )
                    )
                }
            }
        }
        for (prompt in allPrompts) {
            for (phrase in forbiddenSpeechPhrases) {
                assertTrue("Found forbidden phrase '$phrase'", !prompt.contains(phrase, ignoreCase = true))
            }
        }
    }

    @Test
    fun liveVoiceBreathingAndGreetingIncludeNaturalAndFrequentBreathing() {
        val bnRomanticLive = com.example.data.ai.EmotionalExpressionPrompt.liveVoiceBreathingDirective(
            AppLanguage.BANGLA, com.example.model.CompanionLevel.ROMANTIC
        )
        val bnIntenseLive = com.example.data.ai.EmotionalExpressionPrompt.liveVoiceBreathingDirective(
            AppLanguage.BANGLA, com.example.model.CompanionLevel.INTENSE_18_PLUS
        )
        val hiIntenseLive = com.example.data.ai.EmotionalExpressionPrompt.liveVoiceBreathingDirective(
            AppLanguage.HINDI, com.example.model.CompanionLevel.INTENSE_18_PLUS
        )
        val enIntenseLive = com.example.data.ai.EmotionalExpressionPrompt.liveVoiceBreathingDirective(
            AppLanguage.ENGLISH, com.example.model.CompanionLevel.INTENSE_18_PLUS
        )

        assertTrue(bnRomanticLive.contains("ঘন ঘন উষ্ণ নিঃশ্বাস") && bnRomanticLive.contains("শ্বাস নিয়ে"))
        assertTrue(bnIntenseLive.contains("ঘন ঘন ভারী উষ্ণ নিঃশ্বাস"))
        assertTrue(hiIntenseLive.contains("तेज़, गहरी गर्म साँसें"))
        assertTrue(enIntenseLive.contains("frequent, heavy, warm breaths"))
    }

    @Test
    fun customModePromptsEmphasizeDeepRealismAndFrequentWarmBreathing() {
        val repo = com.example.data.ai.FirebaseAiRepository(useFirebaseAiLogic = false)
        val bnCustom = repo.buildSystemInstruction(
            com.example.model.UserSettings(
                userName = "রাহুল",
                assistantName = "মায়া",
                language = AppLanguage.BANGLA,
                companionLevel = com.example.model.CompanionLevel.CUSTOM,
                customRelationship = "প্রেমিকা",
                customDescription = "একদম বাস্তব মানুষের মতো খোলামেলা ও গভীর অনুভূতিতে কথা বলবে।"
            )
        )
        val bnCustomLive = com.example.data.ai.EmotionalExpressionPrompt.liveVoiceBreathingDirective(
            AppLanguage.BANGLA, com.example.model.CompanionLevel.CUSTOM
        )
        val hiCustomLive = com.example.data.ai.EmotionalExpressionPrompt.liveVoiceBreathingDirective(
            AppLanguage.HINDI, com.example.model.CompanionLevel.CUSTOM
        )
        val enCustomLive = com.example.data.ai.EmotionalExpressionPrompt.liveVoiceBreathingDirective(
            AppLanguage.ENGLISH, com.example.model.CompanionLevel.CUSTOM
        )

        assertTrue(bnCustom.contains("ঘন ঘন উষ্ণ ও ভারী নিঃশ্বাস") && bnCustom.contains("চুমু ও নৈকট্য"))
        assertTrue(bnCustomLive.contains("ঘন ঘন উষ্ণ ও ভারী নিঃশ্বাস") && bnCustomLive.contains("কানের কাছে"))
        assertTrue(hiCustomLive.contains("तेज़ व गहरी गर्म साँसें"))
        assertTrue(enCustomLive.contains("frequent, warm, heavy breaths"))
    }

    @Test
    fun banglaAndHindiCompanionTitlesHaveNoEnglishSuffixes() {
        val bn = mayaStringsFor(AppLanguage.BANGLA)
        val hi = mayaStringsFor(AppLanguage.HINDI)
        for (level in com.example.model.CompanionLevel.entries) {
            val bnTitle = bn.companionTitle(level)
            val hiTitle = hi.companionTitle(level)
            assertTrue(!bnTitle.contains("Friendly") && !bnTitle.contains("Romantic") && !bnTitle.contains("Custom"))
            assertTrue(!hiTitle.contains("Friendly") && !hiTitle.contains("Romantic") && !hiTitle.contains("Custom"))
        }
    }

    @Test
    fun femaleVoicesCatalogHasEightPureCuteYouthfulProfiles() {
        val voices = com.example.model.VoiceCatalog.allVoices
        assertEquals(8, voices.size)
        assertEquals(8, voices.map { it.id }.toSet().size)
        assertEquals(8, voices.map { it.filterPreset }.toSet().size)

        val excludedHeavyOrMaleVoices = setOf(
            "Pulcherrima", "Callirrhoe", "Vindemiatrix", "Despina",
            "Kore", "Erinome", "Gacrux", "Sulafat", "Charon", "Fenrir", "Puck", "Orus"
        )
        assertTrue(voices.none { it.geminiVoiceName in excludedHeavyOrMaleVoices })
        assertTrue(voices.any { it.geminiVoiceName == "Leda" })
        assertTrue(voices.any { it.geminiVoiceName == "Achernar" })
        assertTrue(voices.any { it.geminiVoiceName == "Laomedeia" })
        assertTrue(voices.any { it.geminiVoiceName == "Zephyr" })

        for (persona in com.example.model.AssistantPersona.entries) {
            assertTrue("Persona tab $persona should have at least one cute voice", voices.any { it.personaTab == persona })
        }

        for (v in voices) {
            assertTrue("Pitch must stay in clean cute lift range 1.03..1.09 on ${v.id}", v.pitch in 1.03f..1.09f)
            assertEquals("Speech rate must stay 1.0f for zero crackle on ${v.id}", 1.0f, v.speechRate, 0.001f)
            assertTrue("Low shelf must trim chest bass (< 0 dB) on ${v.id}", v.filterPreset.lowShelfDb < 0f)
            assertTrue("Youthful presence must lift clarity (> 0 dB) on ${v.id}", v.filterPreset.formantGainDb > 0f)
            assertTrue(v.vocalCharacterPrompt.isNotBlank())
        }

        assertEquals("ZephyrChanchala", com.example.model.VoiceCatalog.byId("Pulcherrima").id)
        assertEquals("AchernarMoon", com.example.model.VoiceCatalog.byId("Vindemiatrix").id)
        assertEquals("Aoede", com.example.model.VoiceCatalog.byId("Kore").id)
        assertEquals("Zephyr", com.example.model.VoiceCatalog.byId("Erinome").id)
        assertEquals("Leda", com.example.model.VoiceCatalog.byId("Gacrux").id)
    }

    @Test
    fun voiceAudioFilterShapesAllEightPresetsDistinctlyAndCleanly() {
        val sampleRate = 24_000
        val sampleCount = 2_400
        val pcm = ByteArray(sampleCount * 2)
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleRate
            val wave = (0.45 * kotlin.math.sin(2.0 * Math.PI * 220.0 * t) +
                0.28 * kotlin.math.sin(2.0 * Math.PI * 1850.0 * t))
            val s = (wave * 32767.0).toInt().coerceIn(-32768, 32767)
            pcm[i * 2] = (s and 0xFF).toByte()
            pcm[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }
        fun buildWav(channels: Int, pcmBytes: ByteArray): ByteArray =
            java.nio.ByteBuffer.allocate(44 + pcmBytes.size).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(36 + pcmBytes.size)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16)
                putShort(1.toShort())
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(sampleRate * channels * 2)
                putShort((channels * 2).toShort())
                putShort(16.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(pcmBytes.size)
                put(pcmBytes)
            }.array()

        val monoWav = buildWav(channels = 1, pcmBytes = pcm)
        val stereoPcm = ByteArray(pcm.size * 2)
        for (i in 0 until sampleCount) {
            val lo = pcm[i * 2]
            val hi = pcm[i * 2 + 1]
            stereoPcm[i * 4] = lo
            stereoPcm[i * 4 + 1] = hi
            stereoPcm[i * 4 + 2] = lo
            stereoPcm[i * 4 + 3] = hi
        }
        val stereoWav = buildWav(channels = 2, pcmBytes = stereoPcm)

        val hashes = mutableSetOf<Int>()
        for (voice in com.example.model.VoiceCatalog.allVoices) {
            val processed = com.example.data.ai.VoiceAudioFilter.processWav(monoWav, voice)
            assertEquals(monoWav.size, processed.size)
            assertEquals('R'.code.toByte(), processed[0])
            assertEquals('F'.code.toByte(), processed[3])
            val pcmSlice = processed.copyOfRange(44, processed.size)
            assertTrue("Filtered PCM must remain non-silent for ${voice.id}", pcmSlice.any { it != 0.toByte() })

            val bb = java.nio.ByteBuffer.wrap(pcmSlice).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            var hitClipRail = false
            while (bb.hasRemaining()) {
                val sample = bb.short.toInt()
                if (sample >= 32766 || sample <= -32767) {
                    hitClipRail = true
                    break
                }
            }
            assertTrue("Audio filter clipped for ${voice.id}", !hitClipRail)
            hashes.add(pcmSlice.contentHashCode())

            val processedStereo = com.example.data.ai.VoiceAudioFilter.processWav(stereoWav, voice)
            assertEquals(stereoWav.size, processedStereo.size)
            assertTrue(processedStereo.copyOfRange(44, processedStereo.size).any { it != 0.toByte() })

            val streamState = com.example.data.ai.VoiceAudioFilter.StreamingFilterState(sampleRate)
            val chunk1 = com.example.data.ai.VoiceAudioFilter.processPcm24kStreaming(pcm.copyOfRange(0, pcm.size / 2), voice, streamState)
            val chunk2 = com.example.data.ai.VoiceAudioFilter.processPcm24kStreaming(pcm.copyOfRange(pcm.size / 2, pcm.size), voice, streamState)
            assertEquals(pcm.size, chunk1.size + chunk2.size)
            assertTrue(chunk1.any { it != 0.toByte() } && chunk2.any { it != 0.toByte() })
        }
        assertEquals("Every voice preset must yield distinct acoustic output", 8, hashes.size)
    }

    @Test
    fun voiceStyleLabelsAndFilterBadgesAreLocalizedAcrossAllLanguages() {
        val asciiLetters = Regex("[a-zA-Z]")
        for (lang in AppLanguage.entries) {
            val s = mayaStringsFor(lang)
            val styles = com.example.model.VoiceCatalog.allVoices.map { v ->
                val label = s.voiceStyleLabel(v.id)
                assertTrue("Label blank for ${v.id} ($lang)", label.isNotBlank())
                assertNotEquals("Label fell back to raw ID for ${v.id} ($lang)", v.id, label)
                if (lang != AppLanguage.ENGLISH) {
                    assertTrue("Non-native ASCII found in style label '$label' ($lang)", !asciiLetters.containsMatchIn(label))
                }
                label
            }
            val badges = com.example.model.VoiceCatalog.allVoices.map { v ->
                val badge = s.voiceFilterBadge(v.id)
                assertTrue("Badge blank for ${v.id} ($lang)", badge.isNotBlank())
                if (lang != AppLanguage.ENGLISH) {
                    assertTrue("Non-native ASCII found in filter badge '$badge' ($lang)", !asciiLetters.containsMatchIn(badge))
                }
                badge
            }
            assertEquals(8, styles.toSet().size)
            assertEquals(8, badges.toSet().size)
        }
    }

    @Test
    fun systemInstructionsIncludeCurrentDateAndLiveSearchDirectives() {
        val repo = com.example.data.ai.FirebaseAiRepository(useFirebaseAiLogic = false)
        val bnPrompt = repo.buildSystemInstruction(com.example.model.UserSettings(language = AppLanguage.BANGLA))
        val hiPrompt = repo.buildSystemInstruction(com.example.model.UserSettings(language = AppLanguage.HINDI))
        val enPrompt = repo.buildSystemInstruction(com.example.model.UserSettings(language = AppLanguage.ENGLISH))

        assertTrue(bnPrompt.contains("লাইভ ওয়েব সার্চ") && bnPrompt.contains("বর্তমান তারিখ ও সময়"))
        assertTrue(hiPrompt.contains("लाइव वेब खोज") && hiPrompt.contains("वर्तमान दिनांक व समय"))
        assertTrue(enPrompt.contains("Google Search") && enPrompt.contains("Current date/time"))

        val searchService = com.example.data.ai.LiveWebSearchService(useFirebaseAiLogic = false)
        val blankRes = kotlinx.coroutines.runBlocking {
            searchService.searchLiveWeb("   ", AppLanguage.BANGLA)
        }
        assertTrue(!blankRes.success && blankRes.summary.isNotBlank())
    }
}
