package com.samir.aivideostudio

import com.samir.aivideostudio.model.*
import com.samir.aivideostudio.video.AudioAnalyzer
import com.samir.aivideostudio.whisper.AudioDecoder
import com.samir.aivideostudio.whisper.SubtitleExporter
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class StudioCoreUnitTest {

    @Test
    fun testAllTenCaptionStylesExist() {
        assertEquals(10, CaptionStylePreset.entries.size)
        assertTrue(CaptionStylePreset.entries.any { it == CaptionStylePreset.VIRAL_REELS })
        assertTrue(CaptionStylePreset.entries.any { it == CaptionStylePreset.LUXURY_ARABIC })
        assertTrue(CaptionStylePreset.entries.any { it == CaptionStylePreset.NEON })
    }

    @Test
    fun testPreferredArabicVoicesPresent() {
        val ids = ArabicVoices.all.map { it.id }
        assertTrue(ids.contains("ar-EG-ShakirNeural"))
        assertTrue(ids.contains("ar-EG-SalmaNeural"))
        assertTrue(ids.contains("ar-SA-HamedNeural"))
        assertTrue(ids.contains("ar-SA-ZariyahNeural"))
    }

    @Test
    fun testSubtitleExporterFormatsSrtAssTxtJson() {
        val cues = listOf(
            CaptionCue(
                startMs = 0L,
                endMs = 2100L,
                text = "أهلاً بكم في مونتاج AI",
                words = listOf(
                    WordTiming("أهلاً", 0L, 500L),
                    WordTiming("بكم", 500L, 1000L),
                    WordTiming("في", 1000L, 1400L),
                    WordTiming("مونتاج", 1400L, 1800L),
                    WordTiming("AI", 1800L, 2100L)
                )
            )
        )
        val srt = SubtitleExporter.toSrt(cues)
        assertTrue(srt.contains("00:00:00,000 --> 00:00:02,100"))
        assertTrue(srt.contains("أهلاً بكم في مونتاج AI"))

        val ass = SubtitleExporter.toAss(cues, CaptionConfig())
        assertTrue(ass.contains("Dialogue:"))
        assertTrue(ass.contains("\u200F"))

        val txt = SubtitleExporter.toTxt(cues)
        assertEquals("أهلاً بكم في مونتاج AI", txt)

        val json = SubtitleExporter.toJson(cues)
        assertTrue(json.contains("مونتاج"))
    }

    @Test
    fun testAudioAnalyzerDetectsSilenceAndCreatesJumpCuts() {
        // 3 seconds at 16kHz: 1s tone, 1s silence, 1s tone
        val sr = 16000
        val samples = FloatArray(sr * 3)
        for (i in 0 until sr) {
            samples[i] = (0.4 * sin(2.0 * PI * 440.0 * i / sr)).toFloat()
        }
        // middle second stays 0f (silence)
        for (i in (sr * 2) until (sr * 3)) {
            samples[i] = (0.4 * sin(2.0 * PI * 440.0 * i / sr)).toFloat()
        }

        val report = AudioAnalyzer.computeSegmentsFromPcm(
            samples = samples,
            totalDurationMs = 3000L,
            silenceThresholdDb = -30f,
            minSilenceMs = 400L,
            paddingMs = 50L
        )
        assertEquals(2, report.keepSegments.size)
        assertTrue(report.removedSilenceMs >= 600L)
        assertEquals(1, report.jumpCutCount)
    }

    @Test
    fun testAudioDecoderDownmixAndResample() {
        val stereo = shortArrayOf(16384, -16384, 32767, 32767)
        val mono = AudioDecoder.downmixToMono(stereo, 2)
        assertEquals(2, mono.size)
        assertEquals(0f, mono[0], 0.01f)
        assertEquals(1f, mono[1], 0.01f)

        val resampled = AudioDecoder.resampleLinear(FloatArray(48000) { 0.5f }, 48000, 16000)
        assertEquals(16000, resampled.size)
    }
}
