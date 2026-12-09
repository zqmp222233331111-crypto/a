package com.example.data.ai

import com.example.model.VoiceProfile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

enum class VoiceFilterPreset(
    val lowShelfDb: Float,
    val formantFreqHz: Float,
    val formantGainDb: Float,
    val formantQ: Float,
    val highAirDb: Float,
    val warmDrive: Float,
    val bloomMix: Float
) {
    /** Light, bubbly 18-year-old teen girl — bright youthful formant lift + airy sparkle. */
    SWEET_TEEN_SPARKLE(
        lowShelfDb = -4.5f,
        formantFreqHz = 2350f,
        formantGainDb = 4.2f,
        formantQ = 1.1f,
        highAirDb = 4.5f,
        warmDrive = 1.0f,
        bloomMix = 0.04f
    ),

    /** Ultra-soft shy whisper beside the ear — pillowy warmth with velvet top roll-off. */
    VELVET_SOFT_WHISPER(
        lowShelfDb = 1.5f,
        formantFreqHz = 1150f,
        formantGainDb = -2.2f,
        formantQ = 0.9f,
        highAirDb = -2.8f,
        warmDrive = 1.10f,
        bloomMix = 0.08f
    ),

    /** Sparkling joyful girl — crisp airy highs and smiling vocal shimmer. */
    CRYSTAL_JOYFUL_SHINE(
        lowShelfDb = -3.0f,
        formantFreqHz = 2650f,
        formantGainDb = 3.5f,
        formantQ = 1.2f,
        highAirDb = 5.2f,
        warmDrive = 1.0f,
        bloomMix = 0.0f
    ),

    /** Honey-sweet romantic girl — gentle analog warmth + melodic silky air. */
    HONEY_MELODIC_WARMTH(
        lowShelfDb = 3.2f,
        formantFreqHz = 1600f,
        formantGainDb = 1.8f,
        formantQ = 0.9f,
        highAirDb = 2.2f,
        warmDrive = 1.18f,
        bloomMix = 0.07f
    ),

    /** Bouncy cute animated girl — lighter chest weight and bright energetic formant. */
    BUBBLY_CUTE_BOUNCE(
        lowShelfDb = -5.0f,
        formantFreqHz = 2100f,
        formantGainDb = 4.8f,
        formantQ = 1.3f,
        highAirDb = 3.0f,
        warmDrive = 1.0f,
        bloomMix = 0.0f
    ),

    /** De-boxed silky intimate girl — smooth romantic softness with cozy room bloom. */
    SILKY_INTIMATE_BLOOM(
        lowShelfDb = 2.4f,
        formantFreqHz = 900f,
        formantGainDb = -3.0f,
        formantQ = 1.0f,
        highAirDb = 1.5f,
        warmDrive = 1.14f,
        bloomMix = 0.10f
    ),

    /** Radiant sweet sweetheart — balanced youthful glow and warm airy clarity. */
    RADIANT_SWEET_GLOW(
        lowShelfDb = -1.2f,
        formantFreqHz = 2000f,
        formantGainDb = 3.0f,
        formantQ = 1.0f,
        highAirDb = 3.6f,
        warmDrive = 1.06f,
        bloomMix = 0.04f
    ),

    /** Playful teasing girl — crisp airy sibilance and cute smiling presence. */
    PLAYFUL_TEASING_SMILE(
        lowShelfDb = -2.2f,
        formantFreqHz = 1450f,
        formantGainDb = -2.0f,
        formantQ = 1.1f,
        highAirDb = 4.8f,
        warmDrive = 1.08f,
        bloomMix = 0.02f
    ),

    /** Pure crystal-clear young voice — focused upper-mid clarity and delicate sweetness. */
    PURE_CRYSTAL_CLARITY(
        lowShelfDb = -3.5f,
        formantFreqHz = 2850f,
        formantGainDb = 4.0f,
        formantQ = 1.1f,
        highAirDb = 2.5f,
        warmDrive = 1.0f,
        bloomMix = 0.0f
    ),

    /** Dreamy late-night moonlight girl — cozy velvet warmth and gentle soft dream bloom. */
    DREAMY_MOONLIGHT_SILK(
        lowShelfDb = 3.8f,
        formantFreqHz = 2400f,
        formantGainDb = -2.4f,
        formantQ = 0.85f,
        highAirDb = -3.5f,
        warmDrive = 1.15f,
        bloomMix = 0.12f
    ),

    /** Expressive cute pouty girlfriend — forward lively sparkle with subtle warmth. */
    CANDID_CUTE_SPARK(
        lowShelfDb = -2.8f,
        formantFreqHz = 1750f,
        formantGainDb = 3.8f,
        formantQ = 1.25f,
        highAirDb = 3.2f,
        warmDrive = 1.10f,
        bloomMix = 0.03f
    ),

    /** Tender lifted honey-youth tone — trims heavy lows and adds bright breathy sweetness. */
    TENDER_BREATHY_YOUTH(
        lowShelfDb = -5.2f,
        formantFreqHz = 2500f,
        formantGainDb = 4.6f,
        formantQ = 1.15f,
        highAirDb = 4.2f,
        warmDrive = 1.05f,
        bloomMix = 0.05f
    )
}

object VoiceAudioFilter {
    private const val DEFAULT_SAMPLE_RATE = 24_000
    private const val LOW_SHELF_FREQ = 230.0
    private const val HIGH_SHELF_FREQ = 4200.0

    class BiquadState {
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
    }

    class StreamingFilterState(sampleRate: Int = DEFAULT_SAMPLE_RATE) {
        val lowState = BiquadState()
        val formantState = BiquadState()
        val highState = BiquadState()
        val delayLen = ((sampleRate * 16) / 1000).coerceAtLeast(128)
        val delayRing = FloatArray(delayLen)
        var delayIdx = 0
        var dampLp = 0f
    }

    private data class BiquadCoeffs(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double
    ) {
        fun process(input: Double, state: BiquadState): Double {
            val out = b0 * input + b1 * state.x1 + b2 * state.x2 - a1 * state.y1 - a2 * state.y2
            state.x2 = state.x1
            state.x1 = input
            state.y2 = state.y1
            state.y1 = if (out.isFinite()) out else 0.0
            return state.y1
        }
    }

    fun processWav(wavBytes: ByteArray, profile: VoiceProfile): ByteArray {
        if (wavBytes.size <= 44) return wavBytes
        if (wavBytes[0] != 'R'.code.toByte() || wavBytes[1] != 'I'.code.toByte() ||
            wavBytes[2] != 'F'.code.toByte() || wavBytes[3] != 'F'.code.toByte()
        ) {
            return wavBytes
        }

        val dataOffset = findDataChunkOffset(wavBytes) ?: return wavBytes
        val dataHeaderStart = dataOffset - 8
        val declaredSize = ByteBuffer.wrap(wavBytes, dataHeaderStart + 4, 4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .int
            .coerceAtLeast(0)
        val pcmLen = minOf(declaredSize, wavBytes.size - dataOffset)
        if (pcmLen < 4) return wavBytes

        val sampleRate = ByteBuffer.wrap(wavBytes, 24, 4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .int
            .coerceIn(8_000, 48_000)

        val pcmCopy = wavBytes.copyOfRange(dataOffset, dataOffset + pcmLen)
        val filteredPcm = processPcmStreaming(
            pcm16Le = pcmCopy,
            preset = profile.filterPreset,
            sampleRate = sampleRate,
            state = StreamingFilterState(sampleRate)
        )

        val out = wavBytes.copyOf()
        System.arraycopy(filteredPcm, 0, out, dataOffset, filteredPcm.size)
        return out
    }

    fun processPcm24kStreaming(
        pcm16Le: ByteArray,
        profile: VoiceProfile,
        state: StreamingFilterState
    ): ByteArray = processPcmStreaming(
        pcm16Le = pcm16Le,
        preset = profile.filterPreset,
        sampleRate = DEFAULT_SAMPLE_RATE,
        state = state
    )

    fun processPcmStreaming(
        pcm16Le: ByteArray,
        preset: VoiceFilterPreset,
        sampleRate: Int,
        state: StreamingFilterState
    ): ByteArray {
        val sampleCount = pcm16Le.size / 2
        if (sampleCount == 0) return pcm16Le

        val lowCoeffs = lowShelfCoeffs(sampleRate, LOW_SHELF_FREQ, 0.707, preset.lowShelfDb.toDouble())
        val formantCoeffs = peakingEqCoeffs(
            sampleRate,
            preset.formantFreqHz.toDouble().coerceIn(200.0, sampleRate * 0.42),
            preset.formantQ.toDouble(),
            preset.formantGainDb.toDouble()
        )
        val highCoeffs = highShelfCoeffs(sampleRate, HIGH_SHELF_FREQ, 0.707, preset.highAirDb.toDouble())

        val outBytes = ByteArray(pcm16Le.size)
        val drive = preset.warmDrive
        val driveNorm = if (drive > 1.001f) tanh(drive.toDouble()).toFloat() else 1f
        val bloomMix = preset.bloomMix.coerceIn(0f, 0.18f)
        val ring = state.delayRing
        val ringLen = state.delayLen

        var idx = 0
        var bytePos = 0
        while (idx < sampleCount) {
            val lo = pcm16Le[bytePos].toInt() and 0xFF
            val hi = pcm16Le[bytePos + 1].toInt()
            val rawShort = (hi shl 8) or lo
            val normalized = rawShort / 32768.0

            var shaped = lowCoeffs.process(normalized, state.lowState)
            shaped = formantCoeffs.process(shaped, state.formantState)
            shaped = highCoeffs.process(shaped, state.highState)

            var s = shaped.toFloat()
            if (drive > 1.001f) {
                s = (tanh((s * drive).toDouble()) / driveNorm).toFloat()
            }

            if (bloomMix > 0.001f) {
                val delayed = ring[state.delayIdx]
                state.dampLp = state.dampLp * 0.65f + delayed * 0.35f
                ring[state.delayIdx] = s + state.dampLp * 0.22f
                state.delayIdx = (state.delayIdx + 1) % ringLen
                s = s * (1f - bloomMix * 0.4f) + state.dampLp * bloomMix
            }

            // Smooth safety ceiling prevents harsh digital clipping on bright EQ peaks.
            if (s > 0.90f || s < -0.90f) {
                s = (tanh((s * 0.95).toDouble()) * 0.97).toFloat()
            }

            val intSample = (s * 32767f).toInt().coerceIn(-32768, 32767)
            outBytes[bytePos] = (intSample and 0xFF).toByte()
            outBytes[bytePos + 1] = ((intSample shr 8) and 0xFF).toByte()
            idx++
            bytePos += 2
        }
        return outBytes
    }

    private fun findDataChunkOffset(wav: ByteArray): Int? {
        var offset = 12
        while (offset + 8 <= wav.size) {
            val id0 = wav[offset].toInt().toChar()
            val id1 = wav[offset + 1].toInt().toChar()
            val id2 = wav[offset + 2].toInt().toChar()
            val id3 = wav[offset + 3].toInt().toChar()
            val chunkSize = ByteBuffer.wrap(wav, offset + 4, 4)
                .order(ByteOrder.LITTLE_ENDIAN)
                .int
                .coerceAtLeast(0)
            if (id0 == 'd' && id1 == 'a' && id2 == 't' && id3 == 'a') {
                return offset + 8
            }
            val next = offset + 8 + chunkSize + (chunkSize and 1)
            if (next <= offset) break
            offset = next
        }
        return null
    }

    private fun peakingEqCoeffs(
        sampleRate: Int,
        freq: Double,
        q: Double,
        gainDb: Double
    ): BiquadCoeffs {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / a
        return BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun lowShelfCoeffs(
        sampleRate: Int,
        freq: Double,
        q: Double,
        gainDb: Double
    ): BiquadCoeffs {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * q)
        val beta = 2.0 * sqrt(a) * alpha

        val b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + beta)
        val b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - beta)
        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + beta
        val a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
        val a2 = (a + 1.0) + (a - 1.0) * cosW0 - beta
        return BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun highShelfCoeffs(
        sampleRate: Int,
        freq: Double,
        q: Double,
        gainDb: Double
    ): BiquadCoeffs {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * q)
        val beta = 2.0 * sqrt(a) * alpha

        val b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + beta)
        val b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - beta)
        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + beta
        val a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
        val a2 = (a + 1.0) - (a - 1.0) * cosW0 - beta
        return BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }
}
