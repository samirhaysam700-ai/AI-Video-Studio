package com.samir.aivideostudio.video

import android.content.Context
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.samir.aivideostudio.model.AspectRatioOption
import com.samir.aivideostudio.model.ExportResolution
import com.samir.aivideostudio.model.VideoProject
import com.samir.aivideostudio.storage.StorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.sin

data class ExportProgressState(
    val isExporting: Boolean = false,
    val progress: Float = 0f,
    val etaSeconds: Long = 0L,
    val statusMessage: String = "",
    val outputFilePath: String? = null,
    val gallerySaved: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(UnstableApi::class)
class VideoExportEngine(
    private val context: Context,
    private val storage: StorageManager
) {
    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun cancelExport() {
        mainHandler.post {
            activeTransformer?.cancel()
            activeTransformer = null
        }
        ExportForegroundService.stop(context)
    }

    suspend fun exportProject(
        project: VideoProject,
        onProgress: (Float, Long, String) -> Unit
    ): Result<Pair<File, Boolean>> {
        val sourcePath = project.video.localPath
        if (sourcePath.isBlank() || !File(sourcePath).exists()) {
            return Result.failure(IllegalArgumentException("لم يتم العثور على ملف الفيديو الأصلي"))
        }

        val (targetW, targetH) = computeOutputDimensions(project)
        val outFile = File(storage.exportsDir, "MontageAI_${System.currentTimeMillis()}.mp4")
        val startTimeMs = System.currentTimeMillis()

        val exportResult = withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<Result<File>> { cont ->
                try {
                    val videoEffects = buildVideoEffects(project, targetW, targetH)
                    val audioProcessors = buildAudioProcessors(project)
                    val effects = Effects(audioProcessors, videoEffects)

                    val segments = if (project.autoEdit.removeSilence && project.keepSegments.isNotEmpty()) {
                        project.keepSegments
                    } else {
                        listOf(com.samir.aivideostudio.model.KeepSegment(0L, project.video.durationMs.coerceAtLeast(1000L)))
                    }

                    val sourceUri = Uri.fromFile(File(sourcePath))
                    val mainItems = segments.map { seg ->
                        val mediaItem = MediaItem.Builder()
                            .setUri(sourceUri)
                            .setClippingConfiguration(
                                MediaItem.ClippingConfiguration.Builder()
                                    .setStartPositionMs(seg.startMs.coerceAtLeast(0L))
                                    .setEndPositionMs(seg.endMs.coerceAtLeast(seg.startMs + 200L))
                                    .build()
                            )
                            .build()
                        EditedMediaItem.Builder(mediaItem)
                            .setRemoveAudio(project.voiceover.replaceOriginalAudio && !project.voiceover.generatedAudioPath.isNullOrBlank())
                            .setEffects(effects)
                            .build()
                    }

                    val sequences = mutableListOf<EditedMediaItemSequence>()
                    sequences.add(EditedMediaItemSequence(mainItems))

                    // Mix Voiceover track if generated
                    val voPath = project.voiceover.generatedAudioPath
                    if (!voPath.isNullOrBlank() && File(voPath).exists()) {
                        val voItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(File(voPath))))
                            .setRemoveVideo(true)
                            .setEffects(
                                Effects(
                                    listOf(
                                        StudioAudioProcessor(
                                            enableNoiseReduction = false,
                                            enableEnhancement = true,
                                            gainMultiplier = project.voiceover.volume
                                        )
                                    ),
                                    emptyList()
                                )
                            )
                            .build()
                        sequences.add(EditedMediaItemSequence(listOf(voItem)))
                    }

                    // Mix Background Music if selected
                    val bgmPath = project.autoEdit.backgroundMusicPath
                    if (!bgmPath.isNullOrBlank() && File(bgmPath).exists()) {
                        val bgmItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(File(bgmPath))))
                            .setRemoveVideo(true)
                            .setEffects(
                                Effects(
                                    listOf(
                                        StudioAudioProcessor(
                                            enableNoiseReduction = false,
                                            enableEnhancement = false,
                                            gainMultiplier = project.autoEdit.backgroundMusicVolume
                                        )
                                    ),
                                    emptyList()
                                )
                            )
                            .build()
                        sequences.add(EditedMediaItemSequence(listOf(bgmItem)))
                    }

                    val composition = Composition.Builder(sequences).build()
                    val progressHolder = ProgressHolder()
                    var pollRunnable: Runnable? = null

                    val transformer = Transformer.Builder(context)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(comp: Composition, result: ExportResult) {
                                pollRunnable?.let { mainHandler.removeCallbacks(it) }
                                activeTransformer = null
                                ExportForegroundService.stop(context)
                                onProgress(1f, 0L, "اكتمل التصدير بنجاح!")
                                if (cont.isActive) cont.resume(Result.success(outFile))
                            }

                            override fun onError(comp: Composition, result: ExportResult, e: ExportException) {
                                pollRunnable?.let { mainHandler.removeCallbacks(it) }
                                activeTransformer = null
                                ExportForegroundService.stop(context)
                                if (cont.isActive) cont.resume(Result.failure(e))
                            }
                        })
                        .build()

                    activeTransformer = transformer
                    ExportForegroundService.updateProgress(context, 1, "جاري تجهيز الفيديو للتصدير...")
                    transformer.start(composition, outFile.absolutePath)

                    pollRunnable = object : Runnable {
                        override fun run() {
                            val t = activeTransformer ?: return
                            val state = t.getProgress(progressHolder)
                            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                                val pct = progressHolder.progress.coerceIn(0, 99)
                                val frac = pct / 100f
                                val elapsedSec = ((System.currentTimeMillis() - startTimeMs) / 1000L).coerceAtLeast(1L)
                                val eta = if (frac > 0.03f) {
                                    ((elapsedSec / frac) - elapsedSec).toLong().coerceAtLeast(1L)
                                } else 0L
                                val msg = "جاري الرندر ($pct%) — متبقي ~${eta}ث"
                                onProgress(frac, eta, msg)
                                ExportForegroundService.updateProgress(context, pct, msg)
                            }
                            mainHandler.postDelayed(this, 350L)
                        }
                    }
                    mainHandler.postDelayed(pollRunnable, 350L)

                    cont.invokeOnCancellation {
                        pollRunnable.let { mainHandler.removeCallbacks(it) }
                        mainHandler.post {
                            activeTransformer?.cancel()
                            activeTransformer = null
                        }
                        ExportForegroundService.stop(context)
                    }
                } catch (e: Exception) {
                    ExportForegroundService.stop(context)
                    if (cont.isActive) cont.resume(Result.failure(e))
                }
            }
        }

        if (exportResult.isFailure) {
            return Result.failure(exportResult.exceptionOrNull() ?: IllegalStateException("فشل التصدير"))
        }

        val exportedFile = exportResult.getOrThrow()
        var savedToGallery = false
        if (project.exportConfig.saveToGallery) {
            onProgress(0.99f, 0L, "جاري الحفظ في معرض الهاتف...")
            val uri = storage.saveVideoToGallery(exportedFile, exportedFile.name)
            savedToGallery = uri != null
        }

        return Result.success(exportedFile to savedToGallery)
    }

    private fun computeOutputDimensions(project: VideoProject): Pair<Int, Int> {
        var res = project.exportConfig.resolution
        // Thermal-aware throttling on Android 10+
        if (project.exportConfig.thermalAware && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val thermal = pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
            if (thermal >= PowerManager.THERMAL_STATUS_SEVERE && res.shortSide > 720) {
                res = ExportResolution.HD_720
            }
        }

        val short = res.shortSide
        val long = res.longSide
        return when (project.exportConfig.aspectRatio) {
            AspectRatioOption.TIKTOK_REELS -> short to long
            AspectRatioOption.YOUTUBE -> long to short
            AspectRatioOption.INSTAGRAM_SQUARE -> short to short
            AspectRatioOption.FACEBOOK_FEED -> short to ((short * 5) / 4)
        }
    }

    private fun buildVideoEffects(project: VideoProject, targetW: Int, targetH: Int): List<Effect> {
        val list = mutableListOf<Effect>()

        // 1. Resolution & Aspect Ratio
        list.add(
            Presentation.createForWidthAndHeight(
                targetW,
                targetH,
                Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
            )
        )

        // 2. Smart Auto-Zoom & Face Tracking Reframing via MatrixTransformation
        if (project.autoEdit.autoZoom || (project.autoEdit.faceTracking && project.faceTrack.detected)) {
            val maxZoom = if (project.autoEdit.autoZoom) project.autoEdit.autoZoomIntensity.coerceIn(1.02f, 1.25f) else 1.0f
            val faceOffsetX = if (project.autoEdit.smartReframing && project.faceTrack.detected) {
                ((0.5f - project.faceTrack.averageCenterX) * 0.25f).coerceIn(-0.12f, 0.12f)
            } else 0f

            list.add(MatrixTransformation { presentationTimeUs ->
                val sec = presentationTimeUs / 1_000_000.0
                val zoom = 1.0f + ((maxZoom - 1.0f) * (0.5f + 0.5f * sin(sec * 1.1).toFloat()))
                Matrix().apply {
                    setScale(zoom, zoom)
                    postTranslate(faceOffsetX, 0f)
                }
            })
        }

        // 3. Color Correction (Contrast, Saturation, Warmth/Brightness)
        if (project.autoEdit.colorCorrection) {
            val grade = project.colorGrade
            if (grade.contrast != 0f) {
                list.add(Contrast(grade.contrast.coerceIn(-0.8f, 0.8f)))
            }
            if (grade.saturation != 0f) {
                list.add(
                    HslAdjustment.Builder()
                        .adjustSaturation((grade.saturation * 100f).coerceIn(-80f, 80f))
                        .adjustLightness((grade.brightness * 60f).coerceIn(-40f, 40f))
                        .build()
                )
            }
            if (grade.warmth != 0f) {
                list.add(
                    RgbAdjustment.Builder()
                        .setRedScale((1f + grade.warmth * 0.35f).coerceIn(0.75f, 1.35f))
                        .setBlueScale((1f - grade.warmth * 0.35f).coerceIn(0.75f, 1.35f))
                        .build()
                )
            }
        }

        // 4. Burn-in Animated Arabic Captions + Motion Graphics OverlayEffect
        val hasCaptions = project.captionConfig.enabled && project.captions.isNotEmpty()
        val hasMotion = project.autoEdit.addMotionGraphics && project.motionGraphics.any { it.enabled }
        if (hasCaptions || hasMotion) {
            val totalDurationMs = if (project.autoEdit.removeSilence && project.keepSegments.isNotEmpty()) {
                project.keepSegments.sumOf { it.endMs - it.startMs }
            } else {
                project.video.durationMs.coerceAtLeast(1000L)
            }
            val overlayW = (targetW / 2).coerceIn(540, 1080)
            val overlayH = (targetH / 2).coerceIn(540, 1920)
            val overlay = StudioBitmapOverlay(context, project, overlayW, overlayH, totalDurationMs)
            list.add(OverlayEffect(com.google.common.collect.ImmutableList.of(overlay)))
        }

        return list
    }

    private fun buildAudioProcessors(project: VideoProject): List<AudioProcessor> {
        val mixGain = if (!project.voiceover.generatedAudioPath.isNullOrBlank() && !project.voiceover.replaceOriginalAudio) {
            project.voiceover.originalAudioMixVolume
        } else {
            1.0f
        }
        return if (project.autoEdit.noiseReduction || project.autoEdit.audioEnhancement || mixGain != 1.0f) {
            listOf(
                StudioAudioProcessor(
                    enableNoiseReduction = project.autoEdit.noiseReduction,
                    enableEnhancement = project.autoEdit.audioEnhancement,
                    gainMultiplier = mixGain
                )
            )
        } else {
            emptyList()
        }
    }
}
