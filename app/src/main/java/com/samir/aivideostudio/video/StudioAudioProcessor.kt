package com.samir.aivideostudio.video

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.tanh

/**
 * Real-time PCM AudioProcessor for Media3 Transformer:
 * - Noise Gate (Noise Reduction)
 * - Soft-knee speech enhancement / loudness boost
 * - Volume gain control
 */
@OptIn(UnstableApi::class)
class StudioAudioProcessor(
    private val enableNoiseReduction: Boolean,
    private val enableEnhancement: Boolean,
    private val gainMultiplier: Float = 1.0f
) : BaseAudioProcessor() {

    private var gateEnvelope = 1f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val out = replaceOutputBuffer(remaining)
        val noiseFloor = 0.018f // ~ -35 dB noise gate threshold

        while (inputBuffer.remaining() >= 2) {
            val rawShort = inputBuffer.short
            var sample = rawShort / 32768f

            if (enableNoiseReduction) {
                val level = abs(sample)
                val targetGate = if (level < noiseFloor) 0.12f else 1.0f
                gateEnvelope += (targetGate - gateEnvelope) * 0.08f
                sample *= gateEnvelope
            }

            if (enableEnhancement) {
                // Soft-knee speech warmth & loudness boost without digital clipping
                sample = tanh((sample * 1.35f).toDouble()).toFloat()
            }

            sample = (sample * gainMultiplier).coerceIn(-1f, 1f)
            val outShort = (sample * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            out.putShort(outShort)
        }
        out.flip()
    }
}
