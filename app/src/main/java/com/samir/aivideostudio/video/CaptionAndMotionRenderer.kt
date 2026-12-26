package com.samir.aivideostudio.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import androidx.annotation.OptIn
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import com.samir.aivideostudio.R
import com.samir.aivideostudio.model.CaptionAnimation
import com.samir.aivideostudio.model.CaptionConfig
import com.samir.aivideostudio.model.CaptionCue
import com.samir.aivideostudio.model.CaptionFont
import com.samir.aivideostudio.model.MotionGraphicItem
import com.samir.aivideostudio.model.MotionGraphicType
import com.samir.aivideostudio.model.VideoProject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Renders animated Arabic RTL captions (all 10 styles with connected Arabic letters,
 * active yellow word highlight, black stroke, drop shadow, glow, pop-up & bounce)
 * AND motion graphics onto a Bitmap for both live preview and Media3 Transformer export.
 */
class CaptionAndMotionRenderer(
    private val context: Context,
    private val project: VideoProject,
    private val width: Int,
    private val height: Int
) {
    private val cairoTypeface: Typeface =
        ResourcesCompat.getFont(context, R.font.cairo_extrabold) ?: Typeface.DEFAULT_BOLD
    private val tajawalTypeface: Typeface =
        ResourcesCompat.getFont(context, R.font.tajawal_extrabold) ?: Typeface.DEFAULT_BOLD

    private val bitmap: Bitmap = Bitmap.createBitmap(
        width.coerceAtLeast(360),
        height.coerceAtLeast(360),
        Bitmap.Config.ARGB_8888
    )
    private val canvas = Canvas(bitmap)

    fun renderFrame(timeMs: Long, totalDurationMs: Long): Bitmap {
        bitmap.eraseColor(Color.TRANSPARENT)

        // 1. Render enabled Motion Graphics
        if (project.autoEdit.addMotionGraphics) {
            project.motionGraphics.filter { it.enabled }.forEach { item ->
                if (timeMs in item.startMs..item.endMs || item.type == MotionGraphicType.PROGRESS_BAR || item.type == MotionGraphicType.CINEMATIC_BARS) {
                    drawMotionGraphic(canvas, item, timeMs, totalDurationMs)
                }
            }
        }

        // 2. Render Active Animated Arabic Caption
        if (project.captionConfig.enabled && project.captions.isNotEmpty()) {
            val activeCue = project.captions.firstOrNull { timeMs in it.startMs..it.endMs }
            if (activeCue != null) {
                drawAnimatedArabicCaption(canvas, activeCue, project.captionConfig, timeMs)
            }
        }

        return bitmap
    }

    private fun drawAnimatedArabicCaption(
        canvas: Canvas,
        cue: CaptionCue,
        config: CaptionConfig,
        timeMs: Long
    ) {
        val style = config.style
        val typeface = when (config.font) {
            CaptionFont.CAIRO_EXTRABOLD -> cairoTypeface
            CaptionFont.TAJAWAL_EXTRABOLD -> tajawalTypeface
        }

        val scaleFactor = width / 540f
        val baseTextSize = config.fontSizeSp * 1.45f * scaleFactor

        val cueProgress = ((timeMs - cue.startMs).toFloat() / 220f).coerceIn(0f, 1f)
        val animScale = when (config.animation) {
            CaptionAnimation.POP_UP -> 0.80f + 0.24f * sin(cueProgress * PI.toFloat() * 0.65f).coerceAtLeast(0f) + 0.0f
            CaptionAnimation.BOUNCE -> 1.0f + 0.14f * abs(sin(((timeMs - cue.startMs) / 140f) * PI.toFloat())) * (1f - cueProgress * 0.6f)
            CaptionAnimation.WORD_BY_WORD -> 1.0f
            CaptionAnimation.GLOW -> 1.02f + 0.03f * sin(timeMs / 180f)
        }.coerceIn(0.85f, 1.22f)

        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = baseTextSize
            color = style.primaryColorHex.toInt()
            textAlign = Paint.Align.CENTER
            if (config.shadowEnabled) {
                setShadowLayer(12f * scaleFactor, 0f, 4f * scaleFactor, Color.argb(210, 0, 0, 0))
            }
            if (config.glowEnabled && style.glowColorHex != 0L) {
                setShadowLayer(18f * scaleFactor, 0f, 0f, style.glowColorHex.toInt())
            }
        }

        val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = baseTextSize
            this.style = Paint.Style.STROKE
            strokeWidth = style.strokeWidth * scaleFactor
            strokeJoin = Paint.Join.ROUND
            color = style.strokeColorHex.toInt()
            textAlign = Paint.Align.CENTER
        }

        val centerX = width * config.positionX.coerceIn(0.12f, 0.88f)
        val centerY = height * config.positionY.coerceIn(0.12f, 0.90f)

        val words = if (cue.words.isNotEmpty()) {
            cue.words
        } else {
            val split = cue.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            val step = ((cue.endMs - cue.startMs).coerceAtLeast(300L)) / split.size.coerceAtLeast(1)
            split.mapIndexed { idx, w ->
                com.samir.aivideostudio.model.WordTiming(w, cue.startMs + idx * step, cue.startMs + (idx + 1) * step)
            }
        }

        if (words.isEmpty()) return

        // Group words into lines respecting maxWordsPerLine
        val activeWordIdx = words.indexOfFirst { timeMs in it.startMs..it.endMs }
            .let { if (it < 0) words.lastIndex else it }

        val chunkSize = config.maxWordsPerLine.coerceIn(2, 6)
        val pageIndex = activeWordIdx / chunkSize
        val pageStart = pageIndex * chunkSize
        val pageEnd = (pageStart + chunkSize).coerceAtMost(words.size)
        val visibleWords = words.subList(pageStart, pageEnd)
        val localActiveIdx = activeWordIdx - pageStart

        // Measure full line in RTL order so Arabic words flow right-to-left naturally
        val spaceWidth = fillPaint.measureText("  ")
        val wordWidths = visibleWords.map { fillPaint.measureText(it.word) }
        val totalLineWidth = wordWidths.sum() + spaceWidth * (visibleWords.size - 1).coerceAtLeast(0)
        val padH = 26f * scaleFactor
        val padV = 18f * scaleFactor
        val fm = fillPaint.fontMetrics
        val textHeight = fm.descent - fm.ascent

        canvas.save()
        canvas.scale(animScale, animScale, centerX, centerY)

        // Optional background pill for styles that use a panel
        if (style.backgroundColorHex != 0L) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.backgroundColorHex.toInt()
            }
            val rect = RectF(
                centerX - totalLineWidth / 2f - padH,
                centerY - textHeight / 2f - padV,
                centerX + totalLineWidth / 2f + padH,
                centerY + textHeight / 2f + padV
            )
            canvas.drawRoundRect(rect, 18f * scaleFactor, 18f * scaleFactor, bgPaint)
        }

        // Draw words right-to-left (Arabic RTL)
        var cursorRight = centerX + totalLineWidth / 2f
        val baselineY = centerY - (fm.ascent + fm.descent) / 2f

        visibleWords.forEachIndexed { idx, wordTiming ->
            val wWidth = wordWidths[idx]
            val wordCenterX = cursorRight - wWidth / 2f
            val isActive = idx == localActiveIdx

            val wordFill = TextPaint(fillPaint).apply {
                color = if (isActive) style.highlightColorHex.toInt() else style.primaryColorHex.toInt()
                if (isActive && config.animation == CaptionAnimation.POP_UP) {
                    textSize = baseTextSize * 1.12f
                }
            }
            val wordStroke = TextPaint(strokePaint).apply {
                textSize = wordFill.textSize
            }

            if (isActive && style.highlightColorHex != 0L) {
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(42, 255, 234, 0)
                }
                val r = RectF(
                    wordCenterX - wWidth / 2f - 10f * scaleFactor,
                    centerY - textHeight / 2f - 6f * scaleFactor,
                    wordCenterX + wWidth / 2f + 10f * scaleFactor,
                    centerY + textHeight / 2f + 6f * scaleFactor
                )
                canvas.drawRoundRect(r, 12f * scaleFactor, 12f * scaleFactor, pillPaint)
            }

            canvas.drawText(wordTiming.word, wordCenterX, baselineY, wordStroke)
            canvas.drawText(wordTiming.word, wordCenterX, baselineY, wordFill)

            cursorRight -= (wWidth + spaceWidth)
        }

        canvas.restore()
    }

    private fun drawMotionGraphic(
        canvas: Canvas,
        item: MotionGraphicItem,
        timeMs: Long,
        totalDurationMs: Long
    ) {
        val scale = width / 540f
        val accent = item.accentColorHex.toInt()

        when (item.type) {
            MotionGraphicType.PROGRESS_BAR -> {
                val progress = if (totalDurationMs > 0) {
                    (timeMs.toFloat() / totalDurationMs).coerceIn(0f, 1f)
                } else 0.5f
                val barHeight = 8f * scale
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 255, 255, 255) }
                val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, width.toFloat(), 0f, Color.parseColor("#9C4DFF"), Color.parseColor("#00E5FF"), Shader.TileMode.CLAMP)
                }
                canvas.drawRect(0f, height - barHeight, width.toFloat(), height.toFloat(), bgPaint)
                canvas.drawRect(0f, height - barHeight, width * progress, height.toFloat(), fgPaint)
            }

            MotionGraphicType.CINEMATIC_BARS -> {
                val barH = height * 0.085f
                val paint = Paint().apply { color = Color.BLACK }
                canvas.drawRect(0f, 0f, width.toFloat(), barH, paint)
                canvas.drawRect(0f, height - barH, width.toFloat(), height.toFloat(), paint)
            }

            MotionGraphicType.ANIMATED_TITLE, MotionGraphicType.KINETIC_TYPOGRAPHY -> {
                val elapsed = ((timeMs - item.startMs).toFloat() / 450f).coerceIn(0f, 1f)
                val slideY = (1f - elapsed) * 60f * scale
                val alpha = (elapsed * 255).toInt().coerceIn(0, 255)
                val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((alpha * 0.75f).toInt(), 18, 12, 36)
                }
                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = cairoTypeface
                    textSize = 30f * scale
                    color = Color.argb(alpha, 255, 255, 255)
                    textAlign = Paint.Align.CENTER
                }
                val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = tajawalTypeface
                    textSize = 18f * scale
                    color = Color.argb(alpha, 0, 229, 255)
                    textAlign = Paint.Align.CENTER
                }
                val topY = height * 0.14f + slideY
                val rect = RectF(width * 0.12f, topY - 40f * scale, width * 0.88f, topY + 46f * scale)
                canvas.drawRoundRect(rect, 20f * scale, 20f * scale, panelPaint)
                canvas.drawText(item.title, width / 2f, topY, titlePaint)
                if (item.subtitle.isNotBlank()) {
                    canvas.drawText(item.subtitle, width / 2f, topY + 28f * scale, subPaint)
                }
            }

            MotionGraphicType.SUBSCRIBE_BADGE, MotionGraphicType.FOLLOW_BADGE -> {
                val pulse = 1f + 0.05f * sin(timeMs / 160f)
                val cx = width * 0.5f
                val cy = height * 0.18f
                canvas.save()
                canvas.scale(pulse, pulse, cx, cy)
                val pillW = 240f * scale
                val pillH = 52f * scale
                val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        cx - pillW / 2, cy, cx + pillW / 2, cy,
                        if (item.type == MotionGraphicType.SUBSCRIBE_BADGE) Color.parseColor("#E53935") else Color.parseColor("#7C4DFF"),
                        if (item.type == MotionGraphicType.SUBSCRIBE_BADGE) Color.parseColor("#FF1744") else Color.parseColor("#00E5FF"),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRoundRect(
                    RectF(cx - pillW / 2, cy - pillH / 2, cx + pillW / 2, cy + pillH / 2),
                    pillH / 2, pillH / 2, bg
                )
                val txt = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = cairoTypeface
                    textSize = 20f * scale
                    color = Color.WHITE
                    textAlign = Paint.Align.CENTER
                }
                val label = item.title.ifBlank {
                    if (item.type == MotionGraphicType.SUBSCRIBE_BADGE) "اشترك في القناة 🔔" else "تابعنا للمزيد ✨"
                }
                canvas.drawText(label, cx, cy + 7f * scale, txt)
                canvas.restore()
            }

            MotionGraphicType.ANIMATED_COUNTER -> {
                val frac = ((timeMs - item.startMs).toFloat() / (item.endMs - item.startMs).coerceAtLeast(500L)).coerceIn(0f, 1f)
                val value = (item.counterTarget * frac).toInt()
                val cx = width * 0.80f
                val cy = height * 0.14f
                val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 12, 16, 30) }
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = 3f * scale
                    color = accent
                }
                val r = RectF(cx - 72f * scale, cy - 32f * scale, cx + 72f * scale, cy + 32f * scale)
                canvas.drawRoundRect(r, 16f * scale, 16f * scale, bg)
                canvas.drawRoundRect(r, 16f * scale, 16f * scale, border)
                val txt = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = cairoTypeface
                    textSize = 26f * scale
                    color = accent
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("$value+", cx, cy + 9f * scale, txt)
            }

            MotionGraphicType.DYNAMIC_OVERLAY -> {
                val alpha = (30 + 20 * sin(timeMs / 400f)).toInt().coerceIn(10, 65)
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, width.toFloat(), height.toFloat(),
                        Color.argb(alpha, 124, 77, 255),
                        Color.argb(alpha, 0, 229, 255),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width.toFloat(), height * 0.12f, glow)
            }
        }
    }

    fun release() {
        if (!bitmap.isRecycled) bitmap.recycle()
    }
}

@OptIn(UnstableApi::class)
class StudioBitmapOverlay(
    context: Context,
    project: VideoProject,
    width: Int,
    height: Int,
    private val totalDurationMs: Long
) : BitmapOverlay() {

    private val renderer = CaptionAndMotionRenderer(context, project, width, height)

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        return renderer.renderFrame(presentationTimeUs / 1000L, totalDurationMs)
    }

    override fun release() {
        super.release()
        renderer.release()
    }
}
