package com.samir.aivideostudio.video

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Extracts real video frames for the CapCut-style timeline filmstrip and project thumbnails.
 */
object FilmstripExtractor {

    suspend fun extractFilmstrip(
        videoPath: String,
        frameCount: Int = 10,
        thumbWidth: Int = 110,
        thumbHeight: Int = 140
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        if (videoPath.isBlank() || !File(videoPath).exists()) return@withContext emptyList()
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        try {
            retriever.setDataSource(videoPath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(500L) ?: 1000L
            val count = frameCount.coerceIn(4, 16)
            val stepMs = durationMs / count
            for (i in 0 until count) {
                val timeUs = (i * stepMs).coerceAtMost(durationMs - 50L) * 1000L
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (raw != null) {
                    val scaled = Bitmap.createScaledBitmap(raw, thumbWidth, thumbHeight, true)
                    if (scaled != raw) raw.recycle()
                    frames.add(scaled)
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    suspend fun extractCoverThumbnail(videoPath: String): Bitmap? = withContext(Dispatchers.IO) {
        if (videoPath.isBlank() || !File(videoPath).exists()) return@withContext null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoPath)
            val raw = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L)
            raw?.let {
                val scaled = Bitmap.createScaledBitmap(it, 180, 180, true)
                if (scaled != it) it.recycle()
                scaled
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
