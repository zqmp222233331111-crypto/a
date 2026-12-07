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

        assertTrue(bnFull.contains("Kissing") && bnFull.contains("Jealous") && bnFull.contains("হাসি") && bnFull.contains("কান্না"))
        assertTrue(hiFull.contains("Kissing") && hiFull.contains("Jealous") && hiFull.contains("हँसी") && hiFull.contains("रोना"))
        assertTrue(enFull.contains("Kissing") && enFull.contains("Jealousy") && enFull.contains("Laughter") && enFull.contains("Crying"))
        assertTrue(!bnSafe.contains("Kissing") && bnSafe.contains("হাসি") && bnSafe.contains("কান্না"))
    }
}
