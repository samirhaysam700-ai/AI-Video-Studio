package com.samir.aivideostudio.video

import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import com.samir.aivideostudio.model.CaptionStylePreset
import com.samir.aivideostudio.model.ReferenceStyleProfile
import com.samir.aivideostudio.model.TransitionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Analyzes a user-selected reference video for color characteristics, visual contrast,
 * warmth, shot-cut pacing, and visual rhythm to produce an editable ReferenceStyleProfile.
 */
object StyleAnalyzer {

    suspend fun analyzeReferenceVideo(
        videoPath: String,
        displayName: String,
        onProgress: (Float) -> Unit = {}
    ): ReferenceStyleProfile = withContext(Dispatchers.Default) {
        val retriever = MediaMetadataRetriever()
        var brightnessSum = 0.0
        var contrastSum = 0.0
        var satSum = 0.0
        var warmthSum = 0.0
        var cutEvents = 0
        var lowerTextEnergySum = 0.0
        var prevAvgLuma = -1.0
        var prevR = -1.0
        var prevB = -1.0
        var samples = 0
        var durationMs = 0L

        try {
            retriever.setDataSource(videoPath)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 10_000L

            val sampleTotal = 14
            val stepMs = (durationMs / (sampleTotal + 1)).coerceAtLeast(350L)

            for (i in 1..sampleTotal) {
                onProgress(i.toFloat() / sampleTotal)
                val timeUs = (i * stepMs).coerceAtMost((durationMs - 100L).coerceAtLeast(0L)) * 1000L
                val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: continue
                val scaled = Bitmap.createScaledBitmap(frame, 64, 64, false)
                frame.recycle()

                val stats = analyzeFrameBitmap(scaled)
                scaled.recycle()

                brightnessSum += stats.avgLuma
                contrastSum += stats.stdDevLuma
                satSum += stats.avgSat
                warmthSum += (stats.avgR - stats.avgB)
                lowerTextEnergySum += stats.lowerBandEdgeDensity

                if (prevAvgLuma >= 0) {
                    val delta = abs(stats.avgLuma - prevAvgLuma) +
                        abs(stats.avgR - prevR) * 0.5 +
                        abs(stats.avgB - prevB) * 0.5
                    if (delta > 0.16) cutEvents++
                }
                prevAvgLuma = stats.avgLuma
                prevR = stats.avgR
                prevB = stats.avgB
                samples++
            }
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        if (samples == 0) {
            return@withContext ReferenceStyleProfile(sourceVideoName = displayName)
        }

        val avgBright = (brightnessSum / samples).toFloat()
        val avgContrast = (contrastSum / samples).toFloat()
        val avgSat = (satSum / samples).toFloat()
        val avgWarmth = (warmthSum / samples).toFloat()
        val avgShotMs = (durationMs / (cutEvents + 1).coerceAtLeast(1)).coerceIn(900L, 6500L)
        val rhythmScore = (cutEvents.toFloat() / samples.coerceAtLeast(1)).coerceIn(0.15f, 1.0f)

        val speedLabel = when {
            avgShotMs < 1800L -> "سريع جداً (تيك توك / ريلز)"
            avgShotMs < 3200L -> "متوسط ديناميكي (يوتيوب)"
            else -> "هادئ سينمائي (وثائقي)"
        }

        val recommendedStyle = when {
            avgContrast > 0.25f && avgBright < 0.42f -> CaptionStylePreset.CINEMATIC
            avgSat > 0.48f && rhythmScore > 0.45f -> CaptionStylePreset.VIRAL_REELS
            avgWarmth > 0.08f -> CaptionStylePreset.LUXURY_ARABIC
            rhythmScore > 0.55f -> CaptionStylePreset.BOLD_DYNAMIC
            else -> CaptionStylePreset.MODERN_SOCIAL
        }

        val recommendedTransition = when {
            rhythmScore > 0.55f -> TransitionType.WHIP_PAN
            rhythmScore > 0.30f -> TransitionType.SMOOTH_ZOOM
            else -> TransitionType.FADE
        }

        val subtitleY = if ((lowerTextEnergySum / samples) > 0.22) 0.74f else 0.80f

        ReferenceStyleProfile(
            name = "ستايل $displayName",
            sourceVideoName = displayName,
            averageShotDurationMs = avgShotMs,
            editingSpeedLabel = speedLabel,
            brightness = ((avgBright - 0.5f) * 0.4f).coerceIn(-0.25f, 0.25f),
            contrast = ((avgContrast - 0.18f) * 0.9f).coerceIn(-0.15f, 0.30f),
            saturation = ((avgSat - 0.35f) * 0.9f).coerceIn(-0.35f, 0.40f),
            warmth = (avgWarmth * 0.6f).coerceIn(-0.25f, 0.25f),
            zoomIntensity = (1.06f + rhythmScore * 0.14f).coerceIn(1.05f, 1.22f),
            subtitlePositionY = subtitleY,
            recommendedCaptionStyle = recommendedStyle,
            recommendedTransition = recommendedTransition,
            visualRhythmScore = rhythmScore
        )
    }

    private data class FrameStats(
        val avgLuma: Double,
        val stdDevLuma: Double,
        val avgSat: Double,
        val avgR: Double,
        val avgB: Double,
        val lowerBandEdgeDensity: Double
    )

    private fun analyzeFrameBitmap(bmp: Bitmap): FrameStats {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)

        var lumaSum = 0.0
        var lumaSqSum = 0.0
        var satSum = 0.0
        var rSum = 0.0
        var bSum = 0.0
        var lowerEdges = 0
        var lowerCount = 0

        for (y in 0 until h) {
            var prevL = 0.0
            for (x in 0 until w) {
                val c = pixels[y * w + x]
                val r = Color.red(c) / 255.0
                val g = Color.green(c) / 255.0
                val b = Color.blue(c) / 255.0
                val luma = 0.299 * r + 0.587 * g + 0.114 * b
                val maxC = max(r, max(g, b))
                val minC = min(r, min(g, b))
                val sat = if (maxC > 0.001) (maxC - minC) / maxC else 0.0

                lumaSum += luma
                lumaSqSum += luma * luma
                satSum += sat
                rSum += r
                bSum += b

                if (y >= (h * 0.65).toInt()) {
                    if (x > 0 && abs(luma - prevL) > 0.18) lowerEdges++
                    lowerCount++
                }
                prevL = luma
            }
        }
        val n = (w * h).toDouble()
        val meanL = lumaSum / n
        val variance = (lumaSqSum / n - meanL * meanL).coerceAtLeast(0.0)
        return FrameStats(
            avgLuma = meanL,
            stdDevLuma = sqrt(variance),
            avgSat = satSum / n,
            avgR = rSum / n,
            avgB = bSum / n,
            lowerBandEdgeDensity = if (lowerCount > 0) lowerEdges.toDouble() / lowerCount else 0.0
        )
    }
}
