package com.example.data.ai

import com.example.model.VoiceProfile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Pure, zero-distortion linear studio vocal sculpting presets.
 * Uses smooth 2nd-order Biquad EQ + high-frequency anti-harshness smoothing with
 * headroom gain compensation—avoiding non-linear waveshaping overdrive or metallic
 * comb delays so voices stay 100% crisp, clear, and artifact-free.
 */
enum class VoiceFilterPreset(
    val lowShelfDb: Float,
    val formantFreqHz: Float,
    val formantGainDb: Float,
    val formantQ: Float,
    val highAirDb: Float,
    val deHissCutoffHz: Float
) {
    /** Light, bubbly 18-year-old teen girl — lighter chest weight & bright gentle clarity. */
    SWEET_TEEN_SPARKLE(
        lowShelfDb = -3.0f,
        formantFreqHz = 2350f,
        formantGainDb = 2.2f,
        formantQ = 0.85f,
        highAirDb = 1.8f,
        deHissCutoffHz = 9600f
    ),

    /** Ultra-soft shy delicate voice — pillowy smoothness with silky top roll-off. */
    VELVET_SOFT_WHISPER(
        lowShelfDb = 0.8f,
        formantFreqHz = 1200f,
        formantGainDb = -1.2f,
        formantQ = 0.80f,
        highAirDb = -1.8f,
        deHissCutoffHz = 7800f
    ),

    /** Sparkling joyful girl — crisp airy brilliance and clean smiling vocal lift. */
    CRYSTAL_JOYFUL_SHINE(
        lowShelfDb = -2.2f,
        formantFreqHz = 2650f,
        formantGainDb = 2.0f,
        formantQ = 0.90f,
        highAirDb = 2.2f,
        deHissCutoffHz = 10200f
    ),

    /** Honey-sweet romantic girl — smooth warm lower-mid glow and clear sweetness. */
    HONEY_MELODIC_WARMTH(
        lowShelfDb = 1.5f,
        formantFreqHz = 1650f,
        formantGainDb = 1.4f,
        formantQ = 0.80f,
        highAirDb = 0.8f,
        deHissCutoffHz = 8800f
    ),

    /** Bouncy cute animated girl — trims heaviness and focuses lively cute presence. */
    BUBBLY_CUTE_BOUNCE(
        lowShelfDb = -3.2f,
        formantFreqHz = 2100f,
        formantGainDb = 2.4f,
        formantQ = 0.95f,
        highAirDb = 1.4f,
        deHissCutoffHz = 9400f
    ),

    /** Silky intimate girl — relaxed midrange with gentle romantic velvet balance. */
    SILKY_INTIMATE_BLOOM(
        lowShelfDb = 1.2f,
        formantFreqHz = 950f,
        formantGainDb = -1.6f,
        formantQ = 0.80f,
        highAirDb = -0.6f,
        deHissCutoffHz = 8200f
    ),

    /** Radiant sweetheart — balanced youthful glow with crystal natural articulation. */
    RADIANT_SWEET_GLOW(
        lowShelfDb = -1.0f,
        formantFreqHz = 1950f,
        formantGainDb = 1.8f,
        formantQ = 0.85f,
        highAirDb = 1.6f,
        deHissCutoffHz = 9500f
    ),

    /** Playful teasing girl — light airy top sparkle with smooth midrange curve. */
    PLAYFUL_TEASING_SMILE(
        lowShelfDb = -1.8f,
        formantFreqHz = 1450f,
        formantGainDb = -1.2f,
        formantQ = 0.85f,
        highAirDb = 2.0f,
        deHissCutoffHz = 9800f
    ),

    /** Pure crystal-clear young voice — ultra-clean focused clarity and innocent diction. */
    PURE_CRYSTAL_CLARITY(
        lowShelfDb = -2.4f,
        formantFreqHz = 2850f,
        formantGainDb = 2.1f,
        formantQ = 0.90f,
        highAirDb = 1.2f,
        deHissCutoffHz = 10000f
    ),

    /** Dreamy late-night moonlight girl — calm warm sweetness with gentle sibilance roll-off. */
    DREAMY_MOONLIGHT_SILK(
        lowShelfDb = 1.6f,
        formantFreqHz = 2400f,
        formantGainDb = -1.5f,
        formantQ = 0.75f,
        highAirDb = -2.0f,
        deHissCutoffHz = 7400f
    ),

    /** Expressive cute pouty girlfriend — forward lively sparkle with clean balance. */
    CANDID_CUTE_SPARK(
        lowShelfDb = -1.9f,
        formantFreqHz = 1750f,
        formantGainDb = 2.0f,
        formantQ = 0.90f,
        highAirDb = 1.5f,
        deHissCutoffHz = 9300f
    ),

    /** Tender lifted honey-youth tone — removes chest mud while keeping airy softness. */
    TENDER_BREATHY_YOUTH(
        lowShelfDb = -2.8f,
        formantFreqHz = 2500f,
        formantGainDb = 2.3f,
        formantQ = 0.88f,
        highAirDb = 1.9f,
        deHissCutoffHz = 9700f
    )
}

object VoiceAudioFilter {
    private const val DEFAULT_SAMPLE_RATE = 24_000
    private const val LOW_SHELF_FREQ = 210.0
    private const val HIGH_SHELF_FREQ = 5200.0
    private const val HEADROOM_GAIN = 0.84

    class BiquadState {
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
    }

    class ChannelFilterState {
        val lowState = BiquadState()
        val formantState = BiquadState()
        val highState = BiquadState()
        val deHissState = BiquadState()
    }

    class StreamingFilterState(
        @Suppress("unused") sampleRate: Int = DEFAULT_SAMPLE_RATE
    ) {
        val left = ChannelFilterState()
        val right = ChannelFilterState()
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

        val audioFormat = ByteBuffer.wrap(wavBytes, 20, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
        val channels = (ByteBuffer.wrap(wavBytes, 22, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF)
            .coerceIn(1, 2)
        val bitsPerSample = ByteBuffer.wrap(wavBytes, 34, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
        if (audioFormat != 1 || bitsPerSample != 16) {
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
            channels = channels,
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
        channels = 1,
        state = state
    )

    fun processPcmStreaming(
        pcm16Le: ByteArray,
        preset: VoiceFilterPreset,
        sampleRate: Int,
        state: StreamingFilterState,
        channels: Int = 1
    ): ByteArray {
        val sampleCount = pcm16Le.size / 2
        if (sampleCount == 0) return pcm16Le

        val safeChannels = channels.coerceIn(1, 2)
        val lowCoeffs = lowShelfCoeffs(sampleRate, LOW_SHELF_FREQ, 0.707, preset.lowShelfDb.toDouble())
        val formantCoeffs = peakingEqCoeffs(
            sampleRate,
            preset.formantFreqHz.toDouble().coerceIn(250.0, sampleRate * 0.42),
            preset.formantQ.toDouble(),
            preset.formantGainDb.toDouble()
        )
        val highCoeffs = highShelfCoeffs(sampleRate, HIGH_SHELF_FREQ, 0.707, preset.highAirDb.toDouble())
        val deHissCoeffs = lowPassCoeffs(
            sampleRate,
            preset.deHissCutoffHz.toDouble().coerceIn(5000.0, sampleRate * 0.46),
            0.707
        )

        val outBytes = ByteArray(pcm16Le.size)
        // Preserve odd trailing byte unchanged if a frame ends mid-sample.
        if (pcm16Le.size and 1 == 1) {
            outBytes[pcm16Le.lastIndex] = pcm16Le.last()
        }

        var idx = 0
        var bytePos = 0
        while (idx < sampleCount) {
            val chState = if (safeChannels == 2 && (idx and 1) == 1) state.right else state.left
            val lo = pcm16Le[bytePos].toInt() and 0xFF
            val hi = pcm16Le[bytePos + 1].toInt()
            val rawShort = (hi shl 8) or lo
            val normalized = (rawShort / 32768.0) * HEADROOM_GAIN

            var shaped = lowCoeffs.process(normalized, chState.lowState)
            shaped = formantCoeffs.process(shaped, chState.formantState)
            shaped = highCoeffs.process(shaped, chState.highState)
            shaped = deHissCoeffs.process(shaped, chState.deHissState)

            // Transparent brick-wall safety guard only for extreme peaks above 0.96.
            if (abs(shaped) > 0.96) {
                val sign = if (shaped >= 0.0) 1.0 else -1.0
                val excess = abs(shaped) - 0.96
                shaped = sign * (0.96 + 0.038 * tanh(excess * 18.0))
            }

            val intSample = (shaped * 32767.0).toInt().coerceIn(-32768, 32767)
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

    private fun lowPassCoeffs(
        sampleRate: Int,
        freq: Double,
        q: Double
    ): BiquadCoeffs {
        val w0 = 2.0 * PI * freq / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * q)

        val b0 = (1.0 - cosW0) / 2.0
        val b1 = 1.0 - cosW0
        val b2 = (1.0 - cosW0) / 2.0
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha
        return BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }
}
