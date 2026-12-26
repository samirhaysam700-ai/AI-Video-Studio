package com.samir.aivideostudio.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class VideoMetadata(
    val uriString: String = "",
    val localPath: String = "",
    val displayName: String = "",
    val durationMs: Long = 0L,
    val width: Int = 1080,
    val height: Int = 1920,
    val fps: Float = 30f,
    val bitrate: Long = 0L,
    val hasAudio: Boolean = true,
    val fileSizeBytes: Long = 0L
)

@Serializable
data class KeepSegment(
    val startMs: Long,
    val endMs: Long,
    val isHighEnergy: Boolean = false
)

@Serializable
data class FaceTrackResult(
    val detected: Boolean = false,
    val averageCenterX: Float = 0.5f,
    val averageCenterY: Float = 0.42f,
    val averageFaceWidthRatio: Float = 0.25f,
    val samplesAnalyzed: Int = 0
)

@Serializable
data class AutoEditConfig(
    val removeSilence: Boolean = true,
    val silenceThresholdDb: Float = -34f,
    val minSilenceMs: Long = 450L,
    val smartJumpCuts: Boolean = true,
    val autoZoom: Boolean = true,
    val autoZoomIntensity: Float = 1.12f,
    val faceTracking: Boolean = true,
    val smartReframing: Boolean = true,
    val colorCorrection: Boolean = true,
    val audioEnhancement: Boolean = true,
    val noiseReduction: Boolean = true,
    val autoSubtitles: Boolean = true,
    val addMotionGraphics: Boolean = true,
    val backgroundMusicPath: String? = null,
    val backgroundMusicName: String? = null,
    val backgroundMusicVolume: Float = 0.22f,
    val transitionType: TransitionType = TransitionType.SMOOTH_ZOOM
)

@Serializable
enum class TransitionType(val arabicName: String) {
    NONE("بدون انتقال"),
    FADE("تلاشي ناعم"),
    SMOOTH_ZOOM("زوم سينمائي"),
    WHIP_PAN("حركة سريعة"),
    FLASH("فلاش ضوئي")
}

@Serializable
data class WordTiming(
    val word: String,
    val startMs: Long,
    val endMs: Long
)

@Serializable
data class CaptionCue(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<WordTiming> = emptyList()
)

@Serializable
enum class CaptionFont(val arabicName: String) {
    CAIRO_EXTRABOLD("Cairo ExtraBold"),
    TAJAWAL_EXTRABOLD("Tajawal ExtraBold")
}

@Serializable
enum class CaptionAnimation(val arabicName: String) {
    WORD_BY_WORD("كلمة بكلمة"),
    POP_UP("ظهور منبثق Pop-up"),
    BOUNCE("ارتداد Bounce"),
    GLOW("توهج نيون Glow")
}

@Serializable
enum class CaptionStylePreset(
    val arabicName: String,
    val primaryColorHex: Long,
    val highlightColorHex: Long,
    val strokeColorHex: Long,
    val backgroundColorHex: Long,
    val glowColorHex: Long,
    val defaultFont: CaptionFont,
    val defaultAnimation: CaptionAnimation,
    val strokeWidth: Float
) {
    VIRAL_REELS("فايرال ريلز", 0xFFFFFFFF, 0xFFFFEA00, 0xFF000000, 0x00000000, 0xFFFFEA00, CaptionFont.CAIRO_EXTRABOLD, CaptionAnimation.POP_UP, 8f),
    CINEMATIC("سينمائي", 0xFFF5F5F5, 0xFFFFD54F, 0xFF101010, 0x88000000, 0x00000000, CaptionFont.TAJAWAL_EXTRABOLD, CaptionAnimation.WORD_BY_WORD, 4f),
    LUXURY_ARABIC("عربي فاخر", 0xFFFFF8E1, 0xFFFFD700, 0xFF1A1200, 0xAA0D0A04, 0xFFFFD700, CaptionFont.CAIRO_EXTRABOLD, CaptionAnimation.GLOW, 5f),
    GAMING("جيمنج", 0xFFFFFFFF, 0xFF00E5FF, 0xFF1A0033, 0xCC120024, 0xFFB388FF, CaptionFont.CAIRO_EXTRABOLD, CaptionAnimation.BOUNCE, 9f),
    PODCAST("بودكاست", 0xFFFFFFFF, 0xFFFFEA00, 0xFF000000, 0xCC11131C, 0x00000000, CaptionFont.TAJAWAL_EXTRABOLD, CaptionAnimation.WORD_BY_WORD, 5f),
    DOCUMENTARY("وثائقي", 0xFFE8EAF6, 0xFF80DEEA, 0xFF000000, 0xB3090D16, 0x00000000, CaptionFont.TAJAWAL_EXTRABOLD, CaptionAnimation.WORD_BY_WORD, 4f),
    NEON("نيون", 0xFFE0F7FA, 0xFFFFEA00, 0xFF311B92, 0x6608001A, 0xFF00E5FF, CaptionFont.CAIRO_EXTRABOLD, CaptionAnimation.GLOW, 7f),
    MINIMAL("بسيط", 0xFFFFFFFF, 0xFFFFF176, 0xFF1A1A1A, 0x44000000, 0x00000000, CaptionFont.TAJAWAL_EXTRABOLD, CaptionAnimation.WORD_BY_WORD, 3f),
    BOLD_DYNAMIC("عريض ديناميكي", 0xFFFFFFFF, 0xFFFFEA00, 0xFF000000, 0x00000000, 0xFF7C4DFF, CaptionFont.CAIRO_EXTRABOLD, CaptionAnimation.BOUNCE, 10f),
    MODERN_SOCIAL("سوشيال ميديا حديث", 0xFFFFFFFF, 0xFFFFEA00, 0xFF0B0B14, 0xB3281054, 0xFF00E5FF, CaptionFont.CAIRO_EXTRABOLD, CaptionAnimation.POP_UP, 6f)
}

@Serializable
data class CaptionConfig(
    val enabled: Boolean = true,
    val style: CaptionStylePreset = CaptionStylePreset.VIRAL_REELS,
    val font: CaptionFont = CaptionFont.CAIRO_EXTRABOLD,
    val animation: CaptionAnimation = CaptionAnimation.POP_UP,
    val fontSizeSp: Float = 28f,
    val positionX: Float = 0.5f, // 0..1 normalized
    val positionY: Float = 0.78f, // 0..1 normalized
    val shadowEnabled: Boolean = true,
    val glowEnabled: Boolean = true,
    val maxWordsPerLine: Int = 4
)

@Serializable
data class ColorGradeConfig(
    val presetName: String = "قياسي محسّن",
    val brightness: Float = 0.04f,   // -0.5 .. 0.5
    val contrast: Float = 0.10f,     // -0.5 .. 0.5
    val saturation: Float = 0.12f,   // -1.0 .. 1.0
    val warmth: Float = 0.05f,       // -0.5 .. 0.5
    val vignette: Float = 0.2f       // 0.0 .. 1.0
)

@Serializable
enum class MotionGraphicType(val arabicName: String) {
    ANIMATED_TITLE("عنوان متحرك"),
    KINETIC_TYPOGRAPHY("تايبوجرافي حركي"),
    PROGRESS_BAR("شريط تقدم"),
    ANIMATED_COUNTER("عداد أرقام متحرك"),
    SUBSCRIBE_BADGE("زر اشتراك متحرك"),
    FOLLOW_BADGE("زر متابعة متحرك"),
    CINEMATIC_BARS("إطار سينمائي"),
    DYNAMIC_OVERLAY("توهج وإضاءة ديناميكية")
}

@Serializable
data class MotionGraphicItem(
    val id: String = UUID.randomUUID().toString(),
    val type: MotionGraphicType,
    val title: String,
    val subtitle: String = "",
    val startMs: Long = 0L,
    val endMs: Long = 4000L,
    val enabled: Boolean = true,
    val accentColorHex: Long = 0xFF00E5FF,
    val counterTarget: Int = 100
)

@Serializable
enum class VoiceoverProvider(val arabicName: String, val isOnline: Boolean) {
    EDGE_TTS_ONLINE("Edge TTS (أونلاين - جودة احترافية)", true),
    ANDROID_TTS_OFFLINE("Android TTS (أوفلاين - بدون إنترنت)", false)
}

@Serializable
data class ArabicVoice(
    val id: String,
    val arabicName: String,
    val genderArabic: String,
    val dialectArabic: String,
    val localeTag: String
)

object ArabicVoices {
    val all = listOf(
        ArabicVoice("ar-EG-ShakirNeural", "شاكر (مصري)", "ذكر", "مصري", "ar-EG"),
        ArabicVoice("ar-EG-SalmaNeural", "سلمى (مصري)", "أنثى", "مصري", "ar-EG"),
        ArabicVoice("ar-SA-HamedNeural", "حامد (سعودي)", "ذكر", "خليجي / فصحى", "ar-SA"),
        ArabicVoice("ar-SA-ZariyahNeural", "زارية (سعودي)", "أنثى", "خليجي / فصحى", "ar-SA")
    )
}

@Serializable
data class VoiceoverConfig(
    val provider: VoiceoverProvider = VoiceoverProvider.EDGE_TTS_ONLINE,
    val voiceId: String = "ar-EG-ShakirNeural",
    val script: String = "",
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val volume: Float = 1.0f,
    val replaceOriginalAudio: Boolean = false,
    val originalAudioMixVolume: Float = 0.35f,
    val generatedAudioPath: String? = null
)

@Serializable
data class ReferenceStyleProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "ستايل مرجعي مخصص",
    val sourceVideoName: String = "",
    val averageShotDurationMs: Long = 2400L,
    val editingSpeedLabel: String = "سريع (ريلز)",
    val brightness: Float = 0.05f,
    val contrast: Float = 0.14f,
    val saturation: Float = 0.15f,
    val warmth: Float = 0.08f,
    val zoomIntensity: Float = 1.14f,
    val subtitlePositionY: Float = 0.76f,
    val recommendedCaptionStyle: CaptionStylePreset = CaptionStylePreset.VIRAL_REELS,
    val recommendedTransition: TransitionType = TransitionType.SMOOTH_ZOOM,
    val visualRhythmScore: Float = 0.75f
)

@Serializable
enum class ExportResolution(val label: String, val shortSide: Int, val longSide: Int) {
    HD_720("720p HD", 720, 1280),
    FHD_1080("1080p Full HD", 1080, 1920),
    QHD_2K("2K QHD", 1440, 2560),
    UHD_4K("4K Ultra HD", 2160, 3840)
}

@Serializable
enum class AspectRatioOption(val arabicName: String, val ratioLabel: String, val ratioW: Int, val ratioH: Int) {
    TIKTOK_REELS("تيك توك وريلز", "9:16", 9, 16),
    YOUTUBE("يوتيوب", "16:9", 16, 9),
    INSTAGRAM_SQUARE("إنستجرام مربع", "1:1", 1, 1),
    FACEBOOK_FEED("فيسبوك", "4:5", 4, 5)
}

@Serializable
data class ExportConfig(
    val resolution: ExportResolution = ExportResolution.FHD_1080,
    val fps: Int = 30,
    val aspectRatio: AspectRatioOption = AspectRatioOption.TIKTOK_REELS,
    val saveToGallery: Boolean = true,
    val thermalAware: Boolean = true,
    val hardwareAcceleration: Boolean = true
)

@Serializable
enum class WhisperModelSpec(
    val id: String,
    val arabicName: String,
    val fileName: String,
    val sizeMb: Int,
    val minRamGb: Int,
    val downloadUrl: String
) {
    TINY(
        "tiny",
        "Tiny (سريع جداً - للأجهزة المتوسطة)",
        "ggml-tiny.bin",
        75,
        2,
        "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin"
    ),
    BASE(
        "base",
        "Base (متوازن - موصى به للعربي)",
        "ggml-base.bin",
        142,
        4,
        "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin"
    ),
    SMALL(
        "small",
        "Small (دقة عالية جداً للهجة المصرية)",
        "ggml-small.bin",
        466,
        6,
        "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small.bin"
    )
}

@Serializable
data class AppSettings(
    val selectedWhisperModel: WhisperModelSpec = WhisperModelSpec.BASE,
    val customEdgeTtsEndpoint: String = "",
    val hyperFramesEndpoint: String = "",
    val autoSaveEnabled: Boolean = true,
    val thermalProtectionEnabled: Boolean = true,
    val autoCleanupTempFiles: Boolean = true
)

@Serializable
data class VideoProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "مشروع جديد",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val video: VideoMetadata = VideoMetadata(),
    val keepSegments: List<KeepSegment> = emptyList(),
    val faceTrack: FaceTrackResult = FaceTrackResult(),
    val autoEdit: AutoEditConfig = AutoEditConfig(),
    val captions: List<CaptionCue> = emptyList(),
    val captionConfig: CaptionConfig = CaptionConfig(),
    val colorGrade: ColorGradeConfig = ColorGradeConfig(),
    val motionGraphics: List<MotionGraphicItem> = listOf(
        MotionGraphicItem(
            type = MotionGraphicType.PROGRESS_BAR,
            title = "شريط التقدم",
            startMs = 0L,
            endMs = 600000L,
            enabled = true
        ),
        MotionGraphicItem(
            type = MotionGraphicType.SUBSCRIBE_BADGE,
            title = "اشترك في القناة",
            subtitle = "وفعّل الجرس",
            startMs = 2000L,
            endMs = 6500L,
            enabled = false
        )
    ),
    val voiceover: VoiceoverConfig = VoiceoverConfig(),
    val referenceStyle: ReferenceStyleProfile? = null,
    val exportConfig: ExportConfig = ExportConfig(),
    val lastExportedPath: String? = null,
    val detectedLanguage: String = "auto"
)
