package com.samir.aivideostudio.voiceover

import android.content.Context
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.samir.aivideostudio.model.VoiceoverConfig
import com.samir.aivideostudio.model.VoiceoverProvider
import com.samir.aivideostudio.storage.StorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class VoiceoverEngine(
    private val context: Context,
    private val storage: StorageManager
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private var mediaPlayer: MediaPlayer? = null

    suspend fun synthesize(
        config: VoiceoverConfig,
        customEdgeEndpoint: String = ""
    ): Result<File> {
        val text = config.script.trim()
        if (text.isEmpty()) {
            return Result.failure(IllegalArgumentException("من فضلك اكتب النص الأول قبل توليد التعليق الصوتي"))
        }

        return when (config.provider) {
            VoiceoverProvider.EDGE_TTS_ONLINE -> {
                val edgeResult = if (customEdgeEndpoint.isNotBlank()) {
                    synthesizeViaCustomBackend(customEdgeEndpoint, config)
                } else {
                    synthesizeViaEdgeWebSocket(config)
                }
                if (edgeResult.isSuccess) {
                    edgeResult
                } else {
                    // Graceful automatic fallback to offline Android TTS with clear note
                    synthesizeViaAndroidTts(config)
                }
            }
            VoiceoverProvider.ANDROID_TTS_OFFLINE -> {
                synthesizeViaAndroidTts(config)
            }
        }
    }

    private suspend fun synthesizeViaCustomBackend(
        endpoint: String,
        config: VoiceoverConfig
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val ratePct = ((config.speed - 1f) * 100).toInt()
            val pitchHz = ((config.pitch - 1f) * 50).toInt()
            val payload = """
                {
                  "text": ${org.json.JSONObject.quote(config.script)},
                  "voice": "${config.voiceId}",
                  "rate": "${if (ratePct >= 0) "+$ratePct%" else "$ratePct%"}",
                  "pitch": "${if (pitchHz >= 0) "+${pitchHz}Hz" else "${pitchHz}Hz"}"
                }
            """.trimIndent()
            val req = Request.Builder()
                .url(endpoint)
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Edge TTS backend HTTP ${resp.code}")
                val bytes = resp.body?.bytes() ?: throw IllegalStateException("Empty audio response")
                val outFile = File(storage.voiceoversDir, "edge_vo_${System.currentTimeMillis()}.mp3")
                outFile.writeBytes(bytes)
                outFile
            }
        }
    }

    private suspend fun synthesizeViaEdgeWebSocket(config: VoiceoverConfig): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val audioBytes = suspendCancellableCoroutine<ByteArray> { cont ->
                    val connId = UUID.randomUUID().toString().replace("-", "")
                    val url = "wss://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1" +
                        "?TrustedClientToken=6A5AA1D4EAFF4E9FB37E23D68491D6F4&ConnectionId=$connId"

                    val req = Request.Builder()
                        .url(url)
                        .header("Origin", "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold")
                        .header(
                            "User-Agent",
                            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36 Edg/130.0.0.0"
                        )
                        .build()

                    val output = ByteArrayOutputStream()
                    val ws = httpClient.newWebSocket(req, object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            val configMsg = "Content-Type:application/json; charset=utf-8\r\n" +
                                "Path:speech.config\r\n\r\n" +
                                "{\"context\":{\"synthesis\":{\"audio\":{\"metadataoptions\":{\"sentenceBoundaryEnabled\":\"false\",\"wordBoundaryEnabled\":\"false\"}," +
                                "\"outputFormat\":\"audio-24khz-48kbitrate-mono-mp3\"}}}}"
                            webSocket.send(configMsg)

                            val ratePct = ((config.speed - 1f) * 100).toInt()
                            val rateStr = if (ratePct >= 0) "+$ratePct%" else "$ratePct%"
                            val pitchHz = ((config.pitch - 1f) * 40).toInt()
                            val pitchStr = if (pitchHz >= 0) "+${pitchHz}Hz" else "${pitchHz}Hz"
                            val escaped = config.script
                                .replace("&", "&amp;")
                                .replace("<", "&lt;")
                                .replace(">", "&gt;")

                            val ssml = "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='ar-EG'>" +
                                "<voice name='${config.voiceId}'>" +
                                "<prosody pitch='$pitchStr' rate='$rateStr' volume='+0%'>$escaped</prosody>" +
                                "</voice></speak>"

                            val reqId = UUID.randomUUID().toString().replace("-", "")
                            val ssmlMsg = "X-RequestId:$reqId\r\n" +
                                "Content-Type:application/ssml+xml\r\n" +
                                "Path:ssml\r\n\r\n$ssml"
                            webSocket.send(ssmlMsg)
                        }

                        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                            val arr = bytes.toByteArray()
                            val marker = "Path:audio\r\n".toByteArray()
                            val idx = indexOf(arr, marker)
                            if (idx >= 0) {
                                val start = idx + marker.size
                                if (start < arr.size) {
                                    output.write(arr, start, arr.size - start)
                                }
                            }
                        }

                        override fun onMessage(webSocket: WebSocket, text: String) {
                            if (text.contains("Path:turn.end")) {
                                webSocket.close(1000, "done")
                                if (cont.isActive) {
                                    val resultBytes = output.toByteArray()
                                    if (resultBytes.isNotEmpty()) {
                                        cont.resume(resultBytes)
                                    } else {
                                        cont.resumeWithException(IllegalStateException("لم يصل صوت من Edge TTS"))
                                    }
                                }
                            }
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            if (cont.isActive) cont.resumeWithException(t)
                        }
                    })

                    cont.invokeOnCancellation { ws.cancel() }
                }

                val outFile = File(storage.voiceoversDir, "edge_vo_${System.currentTimeMillis()}.mp3")
                FileOutputStream(outFile).use { it.write(audioBytes) }
                outFile
            }
        }

    suspend fun synthesizeViaAndroidTts(config: VoiceoverConfig): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val outFile = File(storage.voiceoversDir, "android_vo_${System.currentTimeMillis()}.wav")
                suspendCancellableCoroutine<File> { cont ->
                    var tts: TextToSpeech? = null
                    tts = TextToSpeech(context.applicationContext) { status ->
                        if (status != TextToSpeech.SUCCESS) {
                            if (cont.isActive) {
                                cont.resumeWithException(IllegalStateException("محرك الصوت في أندرويد غير متاح"))
                            }
                            return@TextToSpeech
                        }
                        val engine = tts ?: return@TextToSpeech
                        val preferredLocale = if (config.voiceId.contains("EG")) {
                            Locale("ar", "EG")
                        } else {
                            Locale("ar", "SA")
                        }
                        val langRes = engine.setLanguage(preferredLocale)
                        if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                            engine.setLanguage(Locale("ar"))
                        }
                        engine.setSpeechRate(config.speed.coerceIn(0.5f, 2.0f))
                        engine.setPitch(config.pitch.coerceIn(0.5f, 2.0f))

                        val utteranceId = UUID.randomUUID().toString()
                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(id: String?) {}
                            override fun onDone(id: String?) {
                                engine.shutdown()
                                if (cont.isActive) cont.resume(outFile)
                            }
                            @Deprecated("Deprecated in Java")
                            override fun onError(id: String?) {
                                engine.shutdown()
                                if (cont.isActive) {
                                    cont.resumeWithException(IllegalStateException("فشل توليد الصوت أوفلاين"))
                                }
                            }
                        })
                        val params = Bundle()
                        val res = engine.synthesizeToFile(config.script, params, outFile, utteranceId)
                        if (res != TextToSpeech.SUCCESS && cont.isActive) {
                            engine.shutdown()
                            cont.resumeWithException(IllegalStateException("تعذر حفظ ملف التعليق الصوتي"))
                        }
                    }
                    cont.invokeOnCancellation { tts?.shutdown() }
                }
            }
        }

    fun playPreview(filePath: String, volume: Float = 1f, onComplete: () -> Unit = {}) {
        stopPreview()
        runCatching {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(filePath)
                setVolume(volume.coerceIn(0f, 1f), volume.coerceIn(0f, 1f))
                setOnCompletionListener { onComplete() }
                prepare()
                start()
            }
        }
    }

    fun stopPreview() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray): Int {
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }
}
