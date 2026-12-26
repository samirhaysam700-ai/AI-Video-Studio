package com.samir.aivideostudio.video

import android.media.MediaMetadataRetriever
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.samir.aivideostudio.model.FaceTrackResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * On-device, offline face tracking using ML Kit Face Detection across sampled frames.
 * Used for smart reframing (centering the speaker in 9:16/1:1/4:5 crops) and auto-zoom.
 */
object FaceTrackerAnalyzer {

    suspend fun analyzeFaces(
        videoPath: String,
        durationMs: Long,
        sampleCount: Int = 8
    ): FaceTrackResult = withContext(Dispatchers.Default) {
        if (durationMs <= 0L) return@withContext FaceTrackResult()

        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .build()
        val detector = FaceDetection.getClient(options)
        val retriever = MediaMetadataRetriever()

        var sumX = 0f
        var sumY = 0f
        var sumW = 0f
        var hits = 0
        var analyzed = 0

        try {
            retriever.setDataSource(videoPath)
            val stepMs = (durationMs / (sampleCount + 1)).coerceAtLeast(300L)
            for (i in 1..sampleCount) {
                val timeUs = (i * stepMs).coerceAtMost(durationMs - 100L) * 1000L
                val bmp = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: continue
                analyzed++
                val image = InputImage.fromBitmap(bmp, 0)
                val faces = suspendCancellableCoroutine { cont ->
                    detector.process(image)
                        .addOnSuccessListener { list -> if (cont.isActive) cont.resume(list) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(emptyList()) }
                }
                val primaryFace = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
                if (primaryFace != null) {
                    val box = primaryFace.boundingBox
                    sumX += (box.exactCenterX() / bmp.width.toFloat()).coerceIn(0.15f, 0.85f)
                    sumY += (box.exactCenterY() / bmp.height.toFloat()).coerceIn(0.15f, 0.85f)
                    sumW += (box.width().toFloat() / bmp.width.toFloat()).coerceIn(0.08f, 0.8f)
                    hits++
                }
                bmp.recycle()
            }
        } catch (_: Exception) {
            // Keep partial result safely
        } finally {
            runCatching { retriever.release() }
            runCatching { detector.close() }
        }

        if (hits == 0) {
            FaceTrackResult(detected = false, samplesAnalyzed = analyzed)
        } else {
            FaceTrackResult(
                detected = true,
                averageCenterX = sumX / hits,
                averageCenterY = sumY / hits,
                averageFaceWidthRatio = sumW / hits,
                samplesAnalyzed = analyzed
            )
        }
    }
}
