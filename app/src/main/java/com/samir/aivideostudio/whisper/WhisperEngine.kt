package com.samir.aivideostudio.whisper

import android.app.ActivityManager
import android.content.Context
import com.samir.aivideostudio.model.CaptionCue
import com.samir.aivideostudio.model.WhisperModelSpec
import com.samir.aivideostudio.model.WordTiming
import com.samir.aivideostudio.storage.StorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class TranscriptionResult(
    val detectedLanguage: String,
    val cues: List<CaptionCue>,
    val systemInfo: String
)

@Serializable
private data class NativeWhisperResponse(
    val language: String = "ar",
    val error: String? = null,
    val segments: List<NativeWhisperSegment> = emptyList()
)

@Serializable
private data class NativeWhisperSegment(
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val text: String = "",
    val tokens: List<NativeWhisperToken> = emptyList()
)

@Serializable
private data class NativeWhisperToken(
    val text: String = "",
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val p: Float = 1f
)

class WhisperEngine(
    private val context: Context,
    private val storage: StorageManager
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    fun getTotalRamGb(): Double {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        return info.totalMem / (1024.0 * 1024.0 * 1024.0)
    }

    fun recommendModel(): WhisperModelSpec {
        val ramGb = getTotalRamGb()
        return when {
            ramGb >= 6.5 -> WhisperModelSpec.SMALL
            ramGb >= 3.5 -> WhisperModelSpec.BASE
            else -> WhisperModelSpec.TINY
        }
    }

    fun getModelFile(spec: WhisperModelSpec): File = File(storage.modelsDir, spec.fileName)

    fun isModelDownloaded(spec: WhisperModelSpec): Boolean {
        val f = getModelFile(spec)
        return f.exists() && f.length() > 10 * 1024 * 1024L
    }

    fun deleteModel(spec: WhisperModelSpec): Boolean = getModelFile(spec).delete()

    suspend fun downloadModel(
        spec: WhisperModelSpec,
        onProgress: (Float, String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        storage.modelsDir.mkdirs()
        val destFile = getModelFile(spec)
        // Must be in the SAME directory/filesystem as destFile so renameTo() never fails silently on Android
        val tmpFile = File(storage.modelsDir, "${spec.fileName}.part")
        try {
            if (tmpFile.exists()) tmpFile.delete()
            val request = Request.Builder().url(spec.downloadUrl).build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("فشل التحميل (HTTP ${response.code})")
                    )
                }
                val body = response.body
                    ?: return@withContext Result.failure(IllegalStateException("استجابة فارغة"))
                val totalBytes = body.contentLength().coerceAtLeast(spec.sizeMb * 1024L * 1024L)
                var downloaded = 0L
                val buf = ByteArray(64 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        while (true) {
                            ensureActive()
                            val read = input.read(buf)
                            if (read == -1) break
                            output.write(buf, 0, read)
                            downloaded += read
                            val p = (downloaded.toFloat() / totalBytes).coerceIn(0f, 0.99f)
                            val mbDone = downloaded / (1024 * 1024)
                            val mbTotal = totalBytes / (1024 * 1024)
                            onProgress(p, "$mbDone MB / $mbTotal MB")
                        }
                        output.flush()
                    }
                }
            }
            if (tmpFile.length() < 10 * 1024 * 1024L) {
                tmpFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("الملف المحمّل غير مكتمل (${tmpFile.length() / (1024 * 1024)} MB)")
                )
            }
            if (destFile.exists()) destFile.delete()
            val moved = tmpFile.renameTo(destFile)
            if (!moved) {
                tmpFile.copyTo(destFile, overwrite = true)
                tmpFile.delete()
            }
            if (!isModelDownloaded(spec)) {
                return@withContext Result.failure(
                    IllegalStateException("تعذر حفظ الموديل على ذاكرة الهاتف")
                )
            }
            onProgress(1f, "تم التحميل والحفظ بنجاح (${destFile.length() / (1024 * 1024)} MB)")
            Result.success(destFile)
        } catch (e: Exception) {
            tmpFile.delete()
            Result.failure(e)
        }
    }

    suspend fun transcribeVideo(
        videoPath: String,
        modelSpec: WhisperModelSpec,
        languageCode: String = "ar",
        onStatus: (String, Float) -> Unit
    ): Result<TranscriptionResult> = withContext(Dispatchers.Default) {
        if (!WhisperNative.isLibraryLoaded) {
            return@withContext Result.failure(
                IllegalStateException("مكتبة whisper.cpp الأصلية غير محملة على هذه المعمارية")
            )
        }
        val modelFile = getModelFile(modelSpec)
        if (!isModelDownloaded(modelSpec)) {
            return@withContext Result.failure(
                IllegalStateException("يجب تحميل موديل ${modelSpec.arabicName} أولاً للتفريغ بدون إنترنت")
            )
        }

        try {
            onStatus("جاري استخراج الصوت (16kHz Mono)...", 0.15f)
            val pcmSamples = AudioDecoder.decodeTo16kHzMonoFloat(videoPath) { p ->
                onStatus("جاري فك تشفير الصوت...", 0.15f + p * 0.25f)
            }
            if (pcmSamples.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("الفيديو لا يحتوي على مسار صوتي"))
            }

            onStatus("جاري تحميل موديل Whisper المحلي...", 0.45f)
            val ctxPtr = WhisperNative.initContext(modelFile.absolutePath)
            if (ctxPtr == 0L) {
                return@withContext Result.failure(IllegalStateException("تعذر تهيئة موديل Whisper"))
            }

            val rawJson = try {
                onStatus("جاري التفريغ الصوتي بالذكاء الاصطناعي (أوفلاين)...", 0.60f)
                val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
                WhisperNative.fullTranscribe(ctxPtr, threads, pcmSamples, languageCode)
            } finally {
                WhisperNative.freeContext(ctxPtr)
            }

            onStatus("جاري تنظيم الكلمات والتوقيتات...", 0.92f)
            val parsed = json.decodeFromString<NativeWhisperResponse>(rawJson)
            if (parsed.error != null) {
                return@withContext Result.failure(IllegalStateException("خطأ في التفريغ: ${parsed.error}"))
            }

            val cues = buildWordTimedCues(parsed.segments)
            onStatus("تم التفريغ الصوتي بنجاح (${cues.size} جملة)", 1f)
            Result.success(
                TranscriptionResult(
                    detectedLanguage = parsed.language,
                    cues = cues,
                    systemInfo = WhisperNative.getSystemInfo()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildWordTimedCues(segments: List<NativeWhisperSegment>): List<CaptionCue> {
        val result = mutableListOf<CaptionCue>()
        for (seg in segments) {
            val cleanText = seg.text.trim()
            if (cleanText.isEmpty()) continue
            val words = mergeTokensIntoWords(seg.tokens, cleanText, seg.startMs, seg.endMs)
            result.add(
                CaptionCue(
                    startMs = seg.startMs,
                    endMs = seg.endMs.coerceAtLeast(seg.startMs + 300L),
                    text = cleanText,
                    words = words
                )
            )
        }
        return result
    }

    private fun mergeTokensIntoWords(
        tokens: List<NativeWhisperToken>,
        fallbackText: String,
        segStart: Long,
        segEnd: Long
    ): List<WordTiming> {
        val merged = mutableListOf<WordTiming>()
        var currentWord = StringBuilder()
        var wordStart = -1L
        var wordEnd = -1L

        for (tok in tokens) {
            val raw = tok.text
            if (raw.isEmpty()) continue
            if (raw.startsWith(" ") && currentWord.isNotEmpty()) {
                merged.add(WordTiming(currentWord.toString().trim(), wordStart, wordEnd.coerceAtLeast(wordStart + 80)))
                currentWord = StringBuilder()
                wordStart = -1L
            }
            if (wordStart < 0) wordStart = tok.startMs
            wordEnd = tok.endMs
            currentWord.append(raw)
        }
        if (currentWord.isNotEmpty()) {
            merged.add(WordTiming(currentWord.toString().trim(), wordStart.coerceAtLeast(segStart), wordEnd.coerceAtLeast(wordStart + 80)))
        }

        if (merged.isEmpty()) {
            val split = fallbackText.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (split.isEmpty()) return emptyList()
            val step = ((segEnd - segStart).coerceAtLeast(300L)) / split.size
            return split.mapIndexed { idx, w ->
                WordTiming(w, segStart + idx * step, segStart + (idx + 1) * step)
            }
        }
        return merged
    }
}
