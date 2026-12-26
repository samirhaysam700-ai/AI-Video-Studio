package com.samir.aivideostudio.video

import com.samir.aivideostudio.model.KeepSegment
import com.samir.aivideostudio.whisper.AudioDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

data class AudioAnalysisReport(
    val totalDurationMs: Long,
    val keepSegments: List<KeepSegment>,
    val removedSilenceMs: Long,
    val averageRmsDb: Float,
    val jumpCutCount: Int
)

object AudioAnalyzer {

    private const val SAMPLE_RATE = 16000
    private const val WINDOW_MS = 50L

    suspend fun analyzeSilenceAndPacing(
        videoPath: String,
        durationMs: Long,
        silenceThresholdDb: Float = -34f,
        minSilenceMs: Long = 450L,
        paddingMs: Long = 120L,
        onProgress: (Float) -> Unit = {}
    ): AudioAnalysisReport = withContext(Dispatchers.Default) {
        val samples = AudioDecoder.decodeTo16kHzMonoFloat(videoPath, onProgress = onProgress)
        computeSegmentsFromPcm(
            samples = samples,
            totalDurationMs = durationMs,
            silenceThresholdDb = silenceThresholdDb,
            minSilenceMs = minSilenceMs,
            paddingMs = paddingMs
        )
    }

    internal fun computeSegmentsFromPcm(
        samples: FloatArray,
        totalDurationMs: Long,
        silenceThresholdDb: Float = -34f,
        minSilenceMs: Long = 450L,
        paddingMs: Long = 120L
    ): AudioAnalysisReport {
        if (samples.isEmpty() || totalDurationMs <= 0L) {
            return AudioAnalysisReport(
                totalDurationMs = totalDurationMs,
                keepSegments = if (totalDurationMs > 0) listOf(KeepSegment(0L, totalDurationMs)) else emptyList(),
                removedSilenceMs = 0L,
                averageRmsDb = -60f,
                jumpCutCount = 0
            )
        }

        val samplesPerWindow = ((SAMPLE_RATE * WINDOW_MS) / 1000L).toInt().coerceAtLeast(1)
        val numWindows = samples.size / samplesPerWindow
        if (numWindows == 0) {
            return AudioAnalysisReport(
                totalDurationMs = totalDurationMs,
                keepSegments = listOf(KeepSegment(0L, totalDurationMs)),
                removedSilenceMs = 0L,
                averageRmsDb = -30f,
                jumpCutCount = 0
            )
        }

        val windowDb = FloatArray(numWindows)
        var dbSum = 0.0
        for (w in 0 until numWindows) {
            val start = w * samplesPerWindow
            var sqSum = 0.0
            for (i in start until (start + samplesPerWindow)) {
                val s = samples[i].toDouble()
                sqSum += s * s
            }
            val rms = sqrt(sqSum / samplesPerWindow)
            val db = if (rms > 1e-6) (20.0 * log10(rms)).toFloat() else -90f
            windowDb[w] = db
            dbSum += db
        }
        val avgDb = (dbSum / numWindows).toFloat()

        // Find non-silent regions
        val rawActive = mutableListOf<Pair<Long, Long>>()
        var activeStart = -1L
        var silentRunMs = 0L

        for (w in 0 until numWindows) {
            val timeMs = w * WINDOW_MS
            val isSpeech = windowDb[w] >= silenceThresholdDb
            if (isSpeech) {
                if (activeStart < 0) activeStart = max(0L, timeMs - paddingMs)
                silentRunMs = 0L
            } else {
                if (activeStart >= 0) {
                    silentRunMs += WINDOW_MS
                    if (silentRunMs >= minSilenceMs) {
                        val endMs = (timeMs - silentRunMs + paddingMs).coerceAtMost(totalDurationMs)
                        if (endMs > activeStart + 150L) {
                            rawActive.add(activeStart to endMs)
                        }
                        activeStart = -1L
                        silentRunMs = 0L
                    }
                }
            }
        }
        if (activeStart >= 0) {
            rawActive.add(activeStart to totalDurationMs)
        }

        // Merge overlapping/very close segments
        val merged = mutableListOf<KeepSegment>()
        for ((s, e) in rawActive) {
            if (merged.isNotEmpty() && s <= merged.last().endMs + 100L) {
                val prev = merged.removeAt(merged.lastIndex)
                merged.add(prev.copy(endMs = max(prev.endMs, e)))
            } else {
                val segMidWindow = (((s + e) / 2) / WINDOW_MS).toInt().coerceIn(0, windowDb.lastIndex)
                val highEnergy = windowDb[segMidWindow] > avgDb + 4f
                merged.add(KeepSegment(s, e, isHighEnergy = highEnergy))
            }
        }

        val finalSegments = if (merged.isEmpty()) {
            listOf(KeepSegment(0L, totalDurationMs))
        } else {
            merged
        }

        val keptDuration = finalSegments.sumOf { it.endMs - it.startMs }
        val removed = (totalDurationMs - keptDuration).coerceAtLeast(0L)
        return AudioAnalysisReport(
            totalDurationMs = totalDurationMs,
            keepSegments = finalSegments,
            removedSilenceMs = removed,
            averageRmsDb = avgDb,
            jumpCutCount = (finalSegments.size - 1).coerceAtLeast(0)
        )
    }
}
