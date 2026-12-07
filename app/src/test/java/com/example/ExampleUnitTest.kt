package com.example

import com.example.data.ai.VoiceStudioRepository
import com.example.model.AppLanguage
import com.example.model.DialogueSpeakerRole
import com.example.model.StudioVoiceCatalog
import com.example.model.VoiceGenderTag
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
            assertTrue(s.navVoiceStudio.isNotBlank())
            assertTrue(s.voiceStudioTitle.isNotBlank())
            assertTrue(s.voiceStudioSpeakerBoy.isNotBlank())
            assertTrue(s.voiceStudioSpeakerGirl.isNotBlank())
            assertTrue(s.voiceStudioGenerateBtn.isNotBlank())
            assertTrue(s.voiceStudioDownloadBtn.isNotBlank())
            assertTrue(s.authAppTitle.isNotBlank())
            assertTrue(s.settingsTitle.isNotBlank())
            assertTrue(s.liveEnd.isNotBlank())
        }

        assertNotEquals(bn.navHome, hi.navHome)
        assertNotEquals(bn.navHome, en.navHome)
        assertNotEquals(hi.navHome, en.navHome)

        assertNotEquals(bn.navVoiceStudio, hi.navVoiceStudio)
        assertNotEquals(bn.navVoiceStudio, en.navVoiceStudio)
        assertNotEquals(hi.navVoiceStudio, en.navVoiceStudio)

        assertNotEquals(bn.settingsTitle, hi.settingsTitle)
        assertNotEquals(bn.settingsTitle, en.settingsTitle)
        assertNotEquals(hi.settingsTitle, en.settingsTitle)
    }

    @Test
    fun parseDialogueScriptSupportsBanglaHindiEnglishAndAlternatingFallback() {
        val script = """
            ছেলে: কেমন আছো?
            মেয়ে: ভালো আছি!
            लड़का: आज मौसम अच्छा है।
            लड़की: हाँ, बिल्कुल।
            Boy: Ready?
            Girl: Always!
        """.trimIndent()
        val parsed = VoiceStudioRepository.parseDialogueScript(script)
        assertEquals(6, parsed.size)
        assertEquals(DialogueSpeakerRole.BOY, parsed[0].role)
        assertEquals("কেমন আছো?", parsed[0].text)
        assertEquals(DialogueSpeakerRole.GIRL, parsed[1].role)
        assertEquals(DialogueSpeakerRole.BOY, parsed[2].role)
        assertEquals(DialogueSpeakerRole.GIRL, parsed[3].role)
        assertEquals(DialogueSpeakerRole.BOY, parsed[4].role)
        assertEquals(DialogueSpeakerRole.GIRL, parsed[5].role)
    }

    @Test
    fun wavWrappingAndStitchingProduceValidRiffWaveAudio() {
        val oneSecPcm = ByteArray(24_000 * 2) // 1 second of 24kHz 16-bit mono PCM
        val wav1 = VoiceStudioRepository.buildWavFromPcm(oneSecPcm, sampleRate = 24_000)
        val wav2 = VoiceStudioRepository.buildWavFromPcm(oneSecPcm, sampleRate = 24_000)
        val stitched = VoiceStudioRepository.stitchWavTracks(listOf(wav1, wav2), silenceMs = 200)

        assertTrue(stitched.size > wav1.size + 40_000)
        assertEquals("RIFF", String(stitched, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(stitched, 8, 4, Charsets.US_ASCII))
        assertTrue(VoiceStudioRepository.estimateWavDurationSeconds(stitched) >= 2)
    }

    @Test
    fun voiceCatalogContainsBothMaleAndFemaleVoices() {
        val maleCount = StudioVoiceCatalog.prebuiltVoices.count { it.gender == VoiceGenderTag.MALE }
        val femaleCount = StudioVoiceCatalog.prebuiltVoices.count { it.gender == VoiceGenderTag.FEMALE }
        assertTrue(maleCount >= 5)
        assertTrue(femaleCount >= 5)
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

        // Romantic & Intense get distinct intensity levels
        assertTrue(bnRomantic.contains("রোমান্টিক মোডে") && bnRomantic.contains("চুমু ও নৈকট্য"))
        assertTrue(bnIntense.contains("ইনটেন্স (১৮+) মোডে") && bnIntense.contains("শারীরিক নৈকট্য") && bnIntense.contains("ঘন নিঃশ্বাসের"))

        // Zero breaking/choppy speech instructions across all 3 languages and modes
        val allPrompts = buildList {
            add(bnFriendly)
            add(bnRomantic)
            add(bnIntense)
            for (lang in AppLanguage.entries) {
                for (level in listOf(
                    com.example.model.CompanionLevel.FRIENDLY,
                    com.example.model.CompanionLevel.ROMANTIC,
                    com.example.model.CompanionLevel.INTENSE_18_PLUS
                )) {
                    add(com.example.data.ai.EmotionalExpressionPrompt.companionModeBlock(lang, level, "Maya", "Rahul"))
                    add(com.example.data.ai.EmotionalExpressionPrompt.forLanguage(lang, level, includeKissing = true))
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
}

