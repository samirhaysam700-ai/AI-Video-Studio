package com.samir.aivideostudio.whisper

import com.samir.aivideostudio.model.CaptionConfig
import com.samir.aivideostudio.model.CaptionCue
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale

object SubtitleExporter {

    private val json = Json { prettyPrint = true }

    fun toSrt(cues: List<CaptionCue>): String {
        val sb = StringBuilder()
        cues.forEachIndexed { index, cue ->
            sb.append(index + 1).append("\n")
            sb.append(formatSrtTime(cue.startMs))
                .append(" --> ")
                .append(formatSrtTime(cue.endMs))
                .append("\n")
            sb.append(cue.text.trim()).append("\n\n")
        }
        return sb.toString()
    }

    fun toAss(cues: List<CaptionCue>, config: CaptionConfig): String {
        val fontName = config.font.arabicName
        val header = """
            [Script Info]
            Title: AI Video Studio Arabic Subtitles
            ScriptType: v4.00+
            PlayResX: 1080
            PlayResY: 1920
            ScaledBorderAndShadow: yes

            [V4+ Styles]
            Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
            Style: Default,$fontName,${(config.fontSizeSp * 2.2f).toInt()},&H00FFFFFF,&H0000EAFF,&H00000000,&H80000000,-1,0,0,0,100,100,0,0,1,${config.style.strokeWidth.toInt()},3,2,60,60,${((1f - config.positionY) * 1920).toInt()},178

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
        """.trimIndent()

        val sb = StringBuilder(header).append("\n")
        cues.forEach { cue ->
            val start = formatAssTime(cue.startMs)
            val end = formatAssTime(cue.endMs)
            val lineText = if (cue.words.isNotEmpty()) {
                cue.words.joinToString(" ") { w ->
                    val durCs = ((w.endMs - w.startMs) / 10L).coerceAtLeast(10L)
                    "{\\kf$durCs}${w.word}"
                }
            } else {
                cue.text.trim()
            }
            // Add Unicode RLM for proper RTL alignment in ASS renderers
            sb.append("Dialogue: 0,$start,$end,Default,,0,0,0,,\u200F$lineText\n")
        }
        return sb.toString()
    }

    fun toTxt(cues: List<CaptionCue>): String {
        return cues.joinToString("\n") { it.text.trim() }
    }

    fun toJson(cues: List<CaptionCue>): String {
        return json.encodeToString(cues)
    }

    fun exportAllFormats(
        subtitlesDir: File,
        baseName: String,
        cues: List<CaptionCue>,
        config: CaptionConfig
    ): Map<String, File> {
        subtitlesDir.mkdirs()
        val safeBase = baseName.replace(Regex("[^a-zA-Z0-9._\\-\\u0600-\\u06FF]"), "_")
        val srt = File(subtitlesDir, "$safeBase.srt").apply { writeText(toSrt(cues)) }
        val ass = File(subtitlesDir, "$safeBase.ass").apply { writeText(toAss(cues, config)) }
        val txt = File(subtitlesDir, "$safeBase.txt").apply { writeText(toTxt(cues)) }
        val js = File(subtitlesDir, "$safeBase.json").apply { writeText(toJson(cues)) }
        return mapOf("SRT" to srt, "ASS" to ass, "TXT" to txt, "JSON" to js)
    }

    fun formatSrtTime(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val hours = clamped / 3_600_000
        val minutes = (clamped % 3_600_000) / 60_000
        val seconds = (clamped % 60_000) / 1000
        val millis = clamped % 1000
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }

    fun formatAssTime(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val hours = clamped / 3_600_000
        val minutes = (clamped % 3_600_000) / 60_000
        val seconds = (clamped % 60_000) / 1000
        val centis = (clamped % 1000) / 10
        return String.format(Locale.US, "%d:%02d:%02d.%02d", hours, minutes, seconds, centis)
    }
}
