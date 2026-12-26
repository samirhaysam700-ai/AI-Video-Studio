package com.samir.aivideostudio.video

import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import com.samir.aivideostudio.model.ExportResolution
import com.samir.aivideostudio.model.VideoMetadata
import java.io.File

data class DeviceVideoCapabilities(
    val supports2K: Boolean,
    val supports4K: Boolean,
    val supports60Fps: Boolean,
    val maxSupportedWidth: Int,
    val maxSupportedHeight: Int
)

object VideoMetadataExtractor {

    fun extract(file: File, uriString: String = "", displayName: String = file.name): VideoMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
            val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null
            val captureFps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull() ?: 30f

            val (w, h) = if (rotation == 90 || rotation == 270) rawHeight to rawWidth else rawWidth to rawHeight
            VideoMetadata(
                uriString = uriString,
                localPath = file.absolutePath,
                displayName = displayName,
                durationMs = durationMs,
                width = w,
                height = h,
                fps = captureFps.coerceIn(15f, 120f),
                bitrate = bitrate,
                hasAudio = hasAudio,
                fileSizeBytes = file.length()
            )
        } catch (_: Exception) {
            VideoMetadata(
                uriString = uriString,
                localPath = file.absolutePath,
                displayName = displayName,
                fileSizeBytes = file.length()
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun detectDeviceCapabilities(): DeviceVideoCapabilities {
        var maxW = 1920
        var maxH = 1080
        var supports60 = false
        try {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            for (info in list.codecInfos) {
                if (!info.isEncoder) continue
                if (!info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) }) continue
                val caps = info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC).videoCapabilities ?: continue
                if (caps.supportedWidths.upper > maxW) maxW = caps.supportedWidths.upper
                if (caps.supportedHeights.upper > maxH) maxH = caps.supportedHeights.upper
                if (caps.areSizeAndRateSupported(1920, 1080, 60.0)) supports60 = true
            }
        } catch (_: Exception) {
        }
        return DeviceVideoCapabilities(
            supports2K = maxW >= 2560 || maxH >= 2560,
            supports4K = maxW >= 3840 || maxH >= 3840,
            supports60Fps = supports60,
            maxSupportedWidth = maxW,
            maxSupportedHeight = maxH
        )
    }

    fun isResolutionSupported(res: ExportResolution, caps: DeviceVideoCapabilities): Boolean = when (res) {
        ExportResolution.HD_720, ExportResolution.FHD_1080 -> true
        ExportResolution.QHD_2K -> caps.supports2K
        ExportResolution.UHD_4K -> caps.supports4K
    }
}
