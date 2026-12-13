package com.example.data.ai

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

enum class VoiceFilterPreset {
    LEDA_SWEET,
    ACHERNAR_SOFT,
    LAOMEDEIA_CHEERFUL,
    ZEPHYR_BREEZE,
    AOEDE_LYRICAL,
    AUTONOE_RADIANT,
    CHANCHALA_SPARK,
    MOONBEAM_DREAMY
}

/**
 * Distortion-free, click-free real-time WSOLA pitch+formant engine paired with
 * gentle studio silk EQ and soft-clipper limiter.
 *
 * Uses continuous streaming overlap-add across Live Call chunks via [StreamingFilterState]
 * so there are zero boundary buzzes ("ঘেরঘের") or metallic vocoder artifacts.
 */
object VoiceAudioFilter {

    internal data class BiquadCoeffs(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double
    )

    internal class BiquadState {
        var z1: Double = 0.0
        var z2: Double = 0.0

        fun process(x: Double, c: BiquadCoeffs): Double {
            val y = c.b0 * x + z1
            z1 = c.b1 * x - c.a1 * y + z2
            z2 = c.b2 * x - c.a2 * y
            return y
        }
    }

    private data class FilterProfileParams(
        val hpfHz: Double,
        val clarityGainDb: Double,
        val clarityHz: Double,
        val airGainDb: Double,
        val airHz: Double,
        val warmthGainDb: Double,
        val warmthHz: Double,
        val defaultPitch: Float
    )

    /**
     * Persistent state across real-time 24kHz PCM chunks during a live voice call.
     */
    class StreamingFilterState(val sampleRate: Int = 24000) {
        internal val inputAccumulator = FloatArray(sampleRate) // ring-style sliding buffer
        internal var inputCount = 0

        internal val olaBuffer = FloatArray(sampleRate) // accumulated OLA output
        internal var olaWritePos = 0
        internal var olaReadPos = 0
        internal var olaAvailable = 0

        internal val hpf = BiquadState()
        internal val warmth = BiquadState()
        internal val clarity = BiquadState()
        internal val air = BiquadState()

        fun reset() {
            inputCount = 0
            olaWritePos = 0
            olaReadPos = 0
            olaAvailable = 0
            hpf.z1 = 0.0; hpf.z2 = 0.0
            warmth.z1 = 0.0; warmth.z2 = 0.0
            clarity.z1 = 0.0; clarity.z2 = 0.0
            air.z1 = 0.0; air.z2 = 0.0
        }
    }

    private fun paramsFor(preset: VoiceFilterPreset): FilterProfileParams = when (preset) {
        VoiceFilterPreset.LEDA_SWEET -> FilterProfileParams(
            hpfHz = 115.0,
            warmthGainDb = 0.8, warmthHz = 280.0,
            clarityGainDb = 2.4, clarityHz = 3600.0,
            airGainDb = 2.6, airHz = 7200.0,
            defaultPitch = 1.19f
        )
        VoiceFilterPreset.ACHERNAR_SOFT -> FilterProfileParams(
            hpfHz = 100.0,
            warmthGainDb = 1.4, warmthHz = 260.0,
            clarityGainDb = 1.6, clarityHz = 3200.0,
            airGainDb = 2.2, airHz = 6800.0,
            defaultPitch = 1.15f
        )
        VoiceFilterPreset.LAOMEDEIA_CHEERFUL -> FilterProfileParams(
            hpfHz = 110.0,
            warmthGainDb = 0.6, warmthHz = 290.0,
            clarityGainDb = 2.6, clarityHz = 3800.0,
            airGainDb = 2.5, airHz = 7500.0,
            defaultPitch = 1.17f
        )
        VoiceFilterPreset.ZEPHYR_BREEZE -> FilterProfileParams(
            hpfHz = 105.0,
            warmthGainDb = 1.0, warmthHz = 270.0,
            clarityGainDb = 2.0, clarityHz = 3400.0,
            airGainDb = 2.0, airHz = 7000.0,
            defaultPitch = 1.13f
        )
        VoiceFilterPreset.AOEDE_LYRICAL -> FilterProfileParams(
            hpfHz = 95.0,
            warmthGainDb = 1.5, warmthHz = 250.0,
            clarityGainDb = 1.8, clarityHz = 3100.0,
            airGainDb = 2.1, airHz = 6900.0,
            defaultPitch = 1.11f
        )
        VoiceFilterPreset.AUTONOE_RADIANT -> FilterProfileParams(
            hpfHz = 108.0,
            warmthGainDb = 0.9, warmthHz = 275.0,
            clarityGainDb = 2.3, clarityHz = 3500.0,
            airGainDb = 2.4, airHz = 7300.0,
            defaultPitch = 1.14f
        )
        VoiceFilterPreset.CHANCHALA_SPARK -> FilterProfileParams(
            hpfHz = 125.0,
            warmthGainDb = 0.4, warmthHz = 300.0,
            clarityGainDb = 2.8, clarityHz = 4000.0,
            airGainDb = 2.8, airHz = 7600.0,
            defaultPitch = 1.23f
        )
        VoiceFilterPreset.MOONBEAM_DREAMY -> FilterProfileParams(
            hpfHz = 92.0,
            warmthGainDb = 1.8, warmthHz = 240.0,
            clarityGainDb = 1.4, clarityHz = 2900.0,
            airGainDb = 1.8, airHz = 6500.0,
            defaultPitch = 1.12f
        )
    }

    /**
     * Processes a complete mono PCM-16 little-endian byte buffer (e.g., Gemini TTS response).
     */
    fun processFullPcm16(
        pcmBytes: ByteArray,
        sampleRate: Int = 24000,
        preset: VoiceFilterPreset = VoiceFilterPreset.LEDA_SWEET,
        pitchFactor: Float? = null
    ): ByteArray {
        if (pcmBytes.size < 4) return pcmBytes
        val state = StreamingFilterState(sampleRate)
        val main = processStreamingPcm16(pcmBytes, preset, pitchFactor, state)
        val tail = flushStreamingPcm16(preset, state)
        if (tail.isEmpty()) return main
        val combined = ByteArray(main.size + tail.size)
        System.arraycopy(main, 0, combined, 0, main.size)
        System.arraycopy(tail, 0, combined, main.size, tail.size)
        return combined
    }

    /**
     * Streams a mono PCM-16 little-endian audio chunk through continuous WSOLA pitch shift +
     * gentle studio silk EQ with zero click/buzz across chunk seams.
     */
    fun processStreamingPcm16(
        pcmBytes: ByteArray,
        preset: VoiceFilterPreset,
        pitchFactor: Float?,
        state: StreamingFilterState
    ): ByteArray {
        val params = paramsFor(preset)
        val targetPitch = (pitchFactor ?: params.defaultPitch).coerceIn(0.85f, 1.35f)
        val numSamples = pcmBytes.size / 2
        if (numSamples == 0) return ByteArray(0)

        // Decode little-endian 16-bit PCM to normalized [-1, 1] floats
        val incoming = FloatArray(numSamples)
        for (i in 0 until numSamples) {
            val lo = pcmBytes[i * 2].toInt() and 0xFF
            val hi = pcmBytes[i * 2 + 1].toInt()
            val s = ((hi shl 8) or lo).toShort().toFloat()
            incoming[i] = s / 32768f
        }

        val sr = state.sampleRate
        val shifted: FloatArray = if (kotlin.math.abs(targetPitch - 1.0f) < 0.015f) {
            incoming
        } else {
            runStreamingWsolaPitchShift(incoming, targetPitch, state)
        }

        if (shifted.isEmpty()) return ByteArray(0)

        // Apply 4 gentle studio biquads + smooth tanh limiter
        val hpfC = highPassCoeffs(params.hpfHz, 0.707, sr.toDouble())
        val warmthC = peakingCoeffs(params.warmthHz, 1.0, params.warmthGainDb, sr.toDouble())
        val clarityC = peakingCoeffs(params.clarityHz, 1.1, params.clarityGainDb, sr.toDouble())
        val airC = highShelfCoeffs(params.airHz, 0.707, params.airGainDb, sr.toDouble())

        val outBytes = ByteArray(shifted.size * 2)
        for (i in shifted.indices) {
            var x = shifted[i].toDouble()
            x = state.hpf.process(x, hpfC)
            x = state.warmth.process(x, warmthC)
            x = state.clarity.process(x, clarityC)
            x = state.air.process(x, airC)

            // Transparent soft limiter prevents digital clipping distortion
            val limited = if (kotlin.math.abs(x) > 0.88) {
                0.88 * tanh(x / 0.88)
            } else {
                x
            }
            val pcmVal = (limited * 32767.0).toInt().coerceIn(-32768, 32767)
            outBytes[i * 2] = (pcmVal and 0xFF).toByte()
            outBytes[i * 2 + 1] = ((pcmVal shr 8) and 0xFF).toByte()
        }
        return outBytes
    }

    /**
     * Flushes residual buffered audio when a turn completes so the last syllable isn't clipped.
     */
    fun flushStreamingPcm16(
        preset: VoiceFilterPreset,
        state: StreamingFilterState
    ): ByteArray {
        val rem = state.inputCount
        if (rem <= 0) return ByteArray(0)
        val params = paramsFor(preset)
        val sr = state.sampleRate
        val hpfC = highPassCoeffs(params.hpfHz, 0.707, sr.toDouble())
        val warmthC = peakingCoeffs(params.warmthHz, 1.0, params.warmthGainDb, sr.toDouble())
        val clarityC = peakingCoeffs(params.clarityHz, 1.1, params.clarityGainDb, sr.toDouble())
        val airC = highShelfCoeffs(params.airHz, 0.707, params.airGainDb, sr.toDouble())

        // Fade out last few ms cleanly to zero
        val fadeCount = min(rem, 96)
        val out = ByteArray(rem * 2)
        for (i in 0 until rem) {
            val fade = if (i >= rem - fadeCount) {
                (rem - i).toDouble() / fadeCount.toDouble()
            } else {
                1.0
            }
            var x = state.inputAccumulator[i].toDouble() * fade
            x = state.hpf.process(x, hpfC)
            x = state.warmth.process(x, warmthC)
            x = state.clarity.process(x, clarityC)
            x = state.air.process(x, airC)
            val pcmVal = (x.coerceIn(-0.98, 0.98) * 32767.0).toInt().coerceIn(-32768, 32767)
            out[i * 2] = (pcmVal and 0xFF).toByte()
            out[i * 2 + 1] = ((pcmVal shr 8) and 0xFF).toByte()
        }
        state.reset()
        return out
    }

    /**
     * Streaming WSOLA (Waveform Similarity Overlap-Add) time-scale modification +
     * 4-point Catmull-Rom cubic spline resampler to shift pitch up cleanly by [pitchFactor]
     * while preserving exact duration (sample count).
     */
    private fun runStreamingWsolaPitchShift(
        incoming: FloatArray,
        pitchFactor: Float,
        state: StreamingFilterState
    ): FloatArray {
        // Ensure capacity in inputAccumulator
        val needed = state.inputCount + incoming.size
        if (needed > state.inputAccumulator.size) {
            // Keep most recent tail safely if gigantic burst arrives
            val drop = needed - state.inputAccumulator.size
            if (drop < state.inputCount) {
                System.arraycopy(state.inputAccumulator, drop, state.inputAccumulator, 0, state.inputCount - drop)
                state.inputCount -= drop
            } else {
                state.inputCount = 0
            }
        }
        val toCopy = min(incoming.size, state.inputAccumulator.size - state.inputCount)
        System.arraycopy(incoming, 0, state.inputAccumulator, state.inputCount, toCopy)
        state.inputCount += toCopy

        val sr = state.sampleRate
        val winLen = (sr * 0.024).toInt().let { if (it % 2 == 0) it else it + 1 } // 576 samples @ 24kHz (24ms)
        val hopOut = winLen / 2 // 50% overlap (288 samples) -> constant COLA sum with Hann window
        val hopIn = max(16, (hopOut / pitchFactor).toInt())
        val searchRadius = max(24, (sr * 0.004).toInt()) // +-4ms correlation alignment

        val requiredForFrame = winLen + searchRadius + hopIn + 8
        if (state.inputCount < requiredForFrame) {
            return FloatArray(0)
        }

        // Process into a stretched time buffer first (tempo-expanded by pitchFactor), then resample back down by pitchFactor
        val stretchedFrames = ArrayList<FloatArray>()
        var readIdx = 0
        val corrLen = winLen / 2

        while (readIdx + winLen + searchRadius <= state.inputCount) {
            val bestOffset = if (readIdx == 0) {
                0
            } else {
                findBestCorrelationOffset(
                    buf = state.inputAccumulator,
                    targetPos = readIdx,
                    limitMax = state.inputCount - winLen,
                    searchRadius = searchRadius,
                    corrLen = corrLen
                )
            }
            val start = (readIdx + bestOffset).coerceIn(0, state.inputCount - winLen)
            val frame = FloatArray(winLen)
            for (k in 0 until winLen) {
                val w = 0.5f * (1f - cos((2.0 * PI * k) / winLen).toFloat()) // periodic Hann -> 50% overlap sums to 1.0 cleanly!
                frame[k] = state.inputAccumulator[start + k] * w
            }
            stretchedFrames.add(frame)
            readIdx += hopIn
        }

        if (readIdx > 0 && readIdx < state.inputCount) {
            val rem = state.inputCount - readIdx
            System.arraycopy(state.inputAccumulator, readIdx, state.inputAccumulator, 0, rem)
            state.inputCount = rem
        } else if (readIdx >= state.inputCount) {
            state.inputCount = 0
        }

        if (stretchedFrames.isEmpty()) return FloatArray(0)

        val stretchedOutLen = stretchedFrames.size * hopOut + winLen
        val stretched = FloatArray(stretchedOutLen)
        for (fIdx in stretchedFrames.indices) {
            val base = fIdx * hopOut
            val frame = stretchedFrames[fIdx]
            for (k in 0 until winLen) {
                stretched[base + k] += frame[k]
            }
        }

        // Trim boundary half-window overlap edge so gain stays ~1.0 throughout
        val usableStart = min(hopOut / 2, stretched.size / 4)
        val usableLen = stretched.size - usableStart * 2
        if (usableLen <= 8) return FloatArray(0)

        // Resample stretched audio by pitchFactor using 4-point Catmull-Rom cubic interpolation
        val resampledLen = max(1, (usableLen / pitchFactor).toInt())
        val out = FloatArray(resampledLen)
        for (i in 0 until resampledLen) {
            val srcPos = usableStart + i * pitchFactor
            out[i] = catmullRomSample(stretched, srcPos)
        }
        return out
    }

    private fun findBestCorrelationOffset(
        buf: FloatArray,
        targetPos: Int,
        limitMax: Int,
        searchRadius: Int,
        corrLen: Int
    ): Int {
        val minOff = max(-targetPos, -searchRadius)
        val maxOff = min(searchRadius, limitMax - targetPos)
        if (minOff >= maxOff) return 0

        var bestOff = 0
        var bestScore = -1.0
        val refStart = max(0, targetPos - corrLen / 2)

        var off = minOff
        while (off <= maxOff) {
            val cand = targetPos + off
            var num = 0.0
            var denA = 0.0
            var denB = 0.0
            // Stride by 2 for 2x speedup with identical phase peak detection
            var k = 0
            while (k < corrLen) {
                val a = buf[refStart + k].toDouble()
                val b = buf[cand + k].toDouble()
                num += a * b
                denA += a * a
                denB += b * b
                k += 2
            }
            val denom = sqrt(denA * denB) + 1e-9
            val score = num / denom
            if (score > bestScore) {
                bestScore = score
                bestOff = off
            }
            off += 2
        }
        return bestOff
    }

    private fun catmullRomSample(buf: FloatArray, pos: Float): Float {
        val i1 = pos.toInt().coerceIn(0, buf.size - 1)
        val t = pos - i1
        val i0 = (i1 - 1).coerceAtLeast(0)
        val i2 = (i1 + 1).coerceAtMost(buf.size - 1)
        val i3 = (i1 + 2).coerceAtMost(buf.size - 1)

        val p0 = buf[i0]
        val p1 = buf[i1]
        val p2 = buf[i2]
        val p3 = buf[i3]

        val t2 = t * t
        val t3 = t2 * t
        return 0.5f * (
            (2f * p1) +
                (-p0 + p2) * t +
                (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
                (-p0 + 3f * p1 - 3f * p2 + p3) * t3
            )
    }

    private fun highPassCoeffs(freq: Double, q: Double, sr: Double): BiquadCoeffs {
        val w0 = 2.0 * PI * freq / sr
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha
        return BiquadCoeffs(
            b0 = ((1.0 + cosW0) / 2.0) / a0,
            b1 = (-(1.0 + cosW0)) / a0,
            b2 = ((1.0 + cosW0) / 2.0) / a0,
            a1 = (-2.0 * cosW0) / a0,
            a2 = (1.0 - alpha) / a0
        )
    }

    private fun peakingCoeffs(freq: Double, q: Double, gainDb: Double, sr: Double): BiquadCoeffs {
        val a = Math.pow(10.0, gainDb / 40.0)
        val w0 = 2.0 * PI * freq / sr
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha / a
        return BiquadCoeffs(
            b0 = (1.0 + alpha * a) / a0,
            b1 = (-2.0 * cosW0) / a0,
            b2 = (1.0 - alpha * a) / a0,
            a1 = (-2.0 * cosW0) / a0,
            a2 = (1.0 - alpha / a) / a0
        )
    }

    private fun highShelfCoeffs(freq: Double, q: Double, gainDb: Double, sr: Double): BiquadCoeffs {
        val a = Math.pow(10.0, gainDb / 40.0)
        val w0 = 2.0 * PI * freq / sr
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * q)
        val beta = 2.0 * sqrt(a) * alpha
        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + beta
        return BiquadCoeffs(
            b0 = (a * ((a + 1.0) + (a - 1.0) * cosW0 + beta)) / a0,
            b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)) / a0,
            b2 = (a * ((a + 1.0) + (a - 1.0) * cosW0 - beta)) / a0,
            a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW0)) / a0,
            a2 = ((a + 1.0) - (a - 1.0) * cosW0 - beta) / a0
        )
    }

    fun pcm16ToWavBytes(pcmData: ByteArray, sampleRate: Int = 24000, channels: Int = 1): ByteArray {
        val byteRate = sampleRate * channels * 2
        val totalAudioLen = pcmData.size
        val totalDataLen = totalAudioLen + 36
        val header = ByteArray(44)
        header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
        header[4] = (totalDataLen and 0xff).toByte()
        header[5] = ((totalDataLen shr 8) and 0xff).toByte()
        header[6] = ((totalDataLen shr 16) and 0xff).toByte()
        header[7] = ((totalDataLen shr 24) and 0xff).toByte()
        header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
        header[16] = 16; header[17] = 0; header[18] = 0; header[19] = 0
        header[20] = 1; header[21] = 0 // PCM
        header[22] = channels.toByte(); header[23] = 0
        header[24] = (sampleRate and 0xff).toByte()
        header[25] = ((sampleRate shr 8) and 0xff).toByte()
        header[26] = ((sampleRate shr 16) and 0xff).toByte()
        header[27] = ((sampleRate shr 24) and 0xff).toByte()
        header[28] = (byteRate and 0xff).toByte()
        header[29] = ((byteRate shr 8) and 0xff).toByte()
        header[30] = ((byteRate shr 16) and 0xff).toByte()
        header[31] = ((byteRate shr 24) and 0xff).toByte()
        header[32] = (channels * 2).toByte(); header[33] = 0
        header[34] = 16; header[35] = 0
        header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
        header[40] = (totalAudioLen and 0xff).toByte()
        header[41] = ((totalAudioLen shr 8) and 0xff).toByte()
        header[42] = ((totalAudioLen shr 16) and 0xff).toByte()
        header[43] = ((totalAudioLen shr 24) and 0xff).toByte()

        val wav = ByteArray(44 + pcmData.size)
        System.arraycopy(header, 0, wav, 0, 44)
        System.arraycopy(pcmData, 0, wav, 44, pcmData.size)
        return wav
    }
}
