package com.samir.aivideostudio.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.samir.aivideostudio.StudioUiState
import com.samir.aivideostudio.StudioViewModel
import com.samir.aivideostudio.model.*
import com.samir.aivideostudio.ui.components.*
import com.samir.aivideostudio.ui.navigation.StudioRoute
import com.samir.aivideostudio.ui.theme.StudioColors

// ==========================================
// 4. فيديو مرجعي (ReferenceVideoScreen)
// ==========================================
@Composable
fun ReferenceVideoScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.analyzeReferenceVideoFromUri(uri)
    }

    val style = state.currentProject.referenceStyle

    Column(modifier = Modifier.fillMaxSize().background(StudioColors.DeepBlack)) {
        StudioTopBar(title = "فيديو مرجعي", subtitle = "تحليل الستايل والألوان وسرعة المونتاج", onBack = onBack)
        ProcessingBanner(state.isProcessing, state.processingProgress, state.processingStatus)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioCard {
                Text("اختار فيديو مرجعي من المعرض", style = MaterialTheme.typography.titleLarge, color = StudioColors.TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "بنحلل الألوان، التباين، سرعة القص، إيقاع الحركة، ومكان الكابشن ونطلعلك إعدادات قابلة للتعديل وتطبيقها على فيديوك.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioColors.TextSecondary
                )
                Spacer(Modifier.height(14.dp))
                GradientActionButton(
                    text = "اختيار وتحليل فيديو مرجعي",
                    icon = Icons.Default.Style,
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                )
            }

            if (style != null) {
                StudioCard(borderColor = StudioColors.CyanAccent.copy(alpha = 0.6f)) {
                    Text("نتيجة تحليل الستايل: ${style.sourceVideoName}", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                    Spacer(Modifier.height(8.dp))
                    Text("سرعة المونتاج: ${style.editingSpeedLabel}", color = StudioColors.TextPrimary)
                    Text("متوسط طول اللقطة: ${String.format("%.1f", style.averageShotDurationMs / 1000.0)} ثانية", color = StudioColors.TextSecondary)
                    Text("الإيقاع البصري: ${(style.visualRhythmScore * 100).toInt()}%", color = StudioColors.TextSecondary)
                    Text("ستايل الكابشن المقترح: ${style.recommendedCaptionStyle.arabicName}", color = StudioColors.GoldHighlight)
                    Text("الانتقال المقترح: ${style.recommendedTransition.arabicName}", color = StudioColors.TextSecondary)

                    Spacer(Modifier.height(10.dp))
                    StudioSliderRow(
                        title = "شدة الزوم التلقائي",
                        valueLabel = "${String.format("%.2f", style.zoomIntensity)}x",
                        value = style.zoomIntensity,
                        valueRange = 1.02f..1.25f,
                        onValueChange = { v ->
                            viewModel.updateProject { it.copy(referenceStyle = style.copy(zoomIntensity = v)) }
                        }
                    )
                    StudioSliderRow(
                        title = "تشبع الألوان",
                        valueLabel = "${(style.saturation * 100).toInt()}%",
                        value = style.saturation,
                        valueRange = -0.4f..0.5f,
                        onValueChange = { v ->
                            viewModel.updateProject { it.copy(referenceStyle = style.copy(saturation = v)) }
                        }
                    )
                    StudioSliderRow(
                        title = "التباين",
                        valueLabel = "${(style.contrast * 100).toInt()}%",
                        value = style.contrast,
                        valueRange = -0.3f..0.4f,
                        onValueChange = { v ->
                            viewModel.updateProject { it.copy(referenceStyle = style.copy(contrast = v)) }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    GradientActionButton(
                        text = "تطبيق هذا الستايل على مشروعي",
                        icon = Icons.Default.CheckCircle,
                        onClick = { viewModel.applyReferenceStyleToProject() }
                    )
                }
            }
        }
    }
}

// ==========================================
// 5. المونتاج التلقائي (AutoEditScreen)
// ==========================================
@Composable
fun AutoEditScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onNavigate: (StudioRoute) -> Unit,
    onBack: () -> Unit
) {
    val cfg = state.currentProject.autoEdit
    val bgmLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackgroundMusic(uri)
    }

    Column(modifier = Modifier.fillMaxSize().background(StudioColors.DeepBlack)) {
        StudioTopBar(title = "المونتاج التلقائي", subtitle = state.currentProject.name, onBack = onBack)
        ProcessingBanner(state.isProcessing, state.processingProgress, state.processingStatus)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.lastAnalysisSummary.isNotBlank()) {
                StudioCard(borderColor = StudioColors.SuccessGreen) {
                    Text("ملخص آخر معالجة ذكية:", style = MaterialTheme.typography.titleMedium, color = StudioColors.SuccessGreen)
                    Spacer(Modifier.height(4.dp))
                    Text(state.lastAnalysisSummary, style = MaterialTheme.typography.bodyMedium, color = StudioColors.TextPrimary)
                }
            }

            StudioCard {
                Text("القص الذكي وإزالة الصمت", style = MaterialTheme.typography.titleLarge, color = StudioColors.CyanAccent)
                StudioSwitchRow(
                    title = "إزالة فترات الصمت تلقائياً",
                    subtitle = "تحليل الصوت وقص الأجزاء الصامتة بدقة",
                    checked = cfg.removeSilence,
                    onCheckedChange = { v -> viewModel.updateProject { it.copy(autoEdit = cfg.copy(removeSilence = v)) } }
                )
                StudioSwitchRow(
                    title = "قصّات سريعة ذكية (Smart Jump Cuts)",
                    subtitle = "تسريع إيقاع الفيديو للريلز وتيك توك",
                    checked = cfg.smartJumpCuts,
                    onCheckedChange = { v -> viewModel.updateProject { it.copy(autoEdit = cfg.copy(smartJumpCuts = v)) } }
                )
                StudioSliderRow(
                    title = "حساسية الصمت (dB)",
                    valueLabel = "${cfg.silenceThresholdDb.toInt()} dB",
                    value = cfg.silenceThresholdDb,
                    valueRange = -50f..-18f,
                    onValueChange = { v -> viewModel.updateProject { it.copy(autoEdit = cfg.copy(silenceThresholdDb = v)) } }
                )
            }

            StudioCard {
                Text("الكاميرا الذكية وتتبع الوجه", style = MaterialTheme.typography.titleLarge, color = StudioColors.CyanAccent)
                StudioSwitchRow(
                    title = "تتبع الوجه (ML Kit Offline)",
                    subtitle = "اكتشاف موقع الوجه داخل الفيديو تلقائياً",
                    checked = cfg.faceTracking,
                    onCheckedChange = { v -> viewModel.updateProject { it.copy(autoEdit = cfg.copy(faceTracking = v)) } }
                )
                StudioSwitchRow(
                    title = "إعادة التأطير الذكي (Smart Reframing)",
                    subtitle = "تثبيت المتحدث في منتصف كادر 9:16",
                    checked = cfg.smartReframing,
                    onCheckedChange = { v -> viewModel.updateProject { it.copy(autoEdit = cfg.copy(smartReframing = v)) } }
                )
                StudioSwitchRow(
                    title = "الزوم التلقائي الديناميكي",
                    subtitle = "تكبير ناعم متزامن مع الكلام",
                    checked = cfg.autoZoom,
                    onCheckedChange = { v -> viewModel.updateProject { it.copy(autoEdit = cfg.copy(autoZoom = v)) } }
                )
                if (cfg.autoZoom) {
                    StudioSliderRow(
                        title = "نسبة الزوم",
                        valueLabel = "${String.format("%.2f", cfg.autoZoomIntensity)}x",
                        value = cfg.autoZoomIntensity,
                        valueRange = 1.04f..1.25f,
                        onValueChange = { v -> viewModel.updateProject { it.copy(autoEdit = cfg.copy(autoZoomIntensity = v)) } }
                    )
                }
            }

            StudioCard {
                Text("تحسين الصوت والموسيقى الخلفية", style = MaterialTheme.typography.titleLarge, color = StudioColors.CyanAccent)
                StudioSwitchRow(
                    title = "عزل الضوضاء (Noise Reduction)",
                    subtitle = "فلتر بوابة ضوضاء حقيقي على الصوت",
                    checked = cfg.noiseReduction,
                    onCheckedChange = { v -> viewModel.updateProject { it.copy(autoEdit = cfg.copy(noiseReduction = v)) } }
                )
                StudioSwitchRow(
                    title = "تحسين ووضوح الصوت",
                    subtitle = "موازنة ورفع نقاء صوت المتحدث",
                    checked = cfg.audioEnhancement,
                    onCheckedChange = { v -> viewModel.updateProject { it.copy(autoEdit = cfg.copy(audioEnhancement = v)) } }
                )
                StudioSwitchRow(
                    title = "تصحيح الألوان التلقائي",
                    checked = cfg.colorCorrection,
                    onCheckedChange = { v -> viewModel.updateProject { it.copy(autoEdit = cfg.copy(colorCorrection = v)) } }
                )
                StudioSwitchRow(
                    title = "توليد الكابشن التلقائي (Whisper)",
                    checked = cfg.autoSubtitles,
                    onCheckedChange = { v -> viewModel.updateProject { it.copy(autoEdit = cfg.copy(autoSubtitles = v)) } }
                )
                StudioSwitchRow(
                    title = "إضافة الموشن جرافيك",
                    checked = cfg.addMotionGraphics,
                    onCheckedChange = { v -> viewModel.updateProject { it.copy(autoEdit = cfg.copy(addMotionGraphics = v)) } }
                )

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { bgmLauncher.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = StudioColors.CyanAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = cfg.backgroundMusicName ?: "اختيار موسيقى خلفية (BGM)",
                        color = StudioColors.CyanAccent
                    )
                }
                if (cfg.backgroundMusicPath != null) {
                    StudioSliderRow(
                        title = "مستوى صوت الموسيقى",
                        valueLabel = "${(cfg.backgroundMusicVolume * 100).toInt()}%",
                        value = cfg.backgroundMusicVolume,
                        valueRange = 0.05f..0.8f,
                        onValueChange = { v -> viewModel.updateProject { it.copy(autoEdit = cfg.copy(backgroundMusicVolume = v)) } }
                    )
                }
            }

            GradientActionButton(
                text = "مونتاج تلقائي بالذكاء الاصطناعي",
                icon = Icons.Default.AutoFixHigh,
                heightDp = 62,
                enabled = !state.isProcessing,
                onClick = {
                    viewModel.runFullAutoEditPipeline {
                        onNavigate(StudioRoute.PREVIEW)
                    }
                }
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ==========================================
// 6. التفريغ الصوتي (TranscriptionScreen)
// ==========================================
@Composable
fun TranscriptionScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onNavigate: (StudioRoute) -> Unit,
    onBack: () -> Unit
) {
    var selectedLang by remember { mutableStateOf("ar") }
    val langs = listOf(
        "ar" to "العربية / مصري",
        "auto" to "كشف تلقائي (مختلط)",
        "en" to "English"
    )

    Column(modifier = Modifier.fillMaxSize().background(StudioColors.DeepBlack)) {
        StudioTopBar(title = "التفريغ الصوتي", subtitle = "Whisper.cpp محلي بدون إنترنت", onBack = onBack)
        ProcessingBanner(state.isProcessing, state.processingProgress, state.processingStatus)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioCard(borderColor = StudioColors.PurplePrimary.copy(alpha = 0.6f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("موديلات Whisper المحلية", style = MaterialTheme.typography.titleLarge, color = StudioColors.TextPrimary)
                    OnlineOfflineBadge(isOnline = false)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "الرام المتاح بجهازك: ${String.format("%.1f", state.deviceRamGb)} GB — الموديل الموصى به: ${state.recommendedModel.id.uppercase()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioColors.GoldHighlight
                )
                Spacer(Modifier.height(10.dp))

                WhisperModelSpec.entries.forEach { spec ->
                    val isDownloaded = state.downloadedModels.contains(spec)
                    val isSelected = state.settings.selectedWhisperModel == spec
                    val isRecommended = state.recommendedModel == spec

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) StudioColors.PurpleDeep.copy(alpha = 0.45f) else StudioColors.CardElevated)
                            .border(1.dp, if (isSelected) StudioColors.CyanAccent else Color.Transparent, RoundedCornerShape(14.dp))
                            .clickable {
                                if (isDownloaded) viewModel.updateSettings { it.copy(selectedWhisperModel = spec) }
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spec.arabicName + if (isRecommended) " ⭐" else "",
                                style = MaterialTheme.typography.titleMedium,
                                color = StudioColors.TextPrimary
                            )
                            Text(
                                text = "الحجم: ${spec.sizeMb} MB • أقل رام: ${spec.minRamGb} GB",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioColors.TextSecondary
                            )
                        }
                        if (isDownloaded) {
                            Text("جاهز ✓", color = StudioColors.SuccessGreen, style = MaterialTheme.typography.labelLarge)
                        } else {
                            Button(
                                onClick = { viewModel.downloadWhisperModel(spec) },
                                enabled = !state.isDownloadingModel,
                                colors = ButtonDefaults.buttonColors(containerColor = StudioColors.CyanMuted)
                            ) {
                                Text("تحميل", color = StudioColors.DeepBlack)
                            }
                        }
                    }
                }

                if (state.isDownloadingModel) {
                    Spacer(Modifier.height(10.dp))
                    Text(state.modelDownloadLabel, color = StudioColors.CyanAccent, style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { state.modelDownloadProgress },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
                        color = StudioColors.CyanAccent
                    )
                    TextButton(onClick = { viewModel.cancelModelDownload() }) {
                        Text("إلغاء التحميل", color = StudioColors.DangerRed)
                    }
                }
            }

            StudioCard {
                Text("لغة التفريغ الصوتي", style = MaterialTheme.typography.titleMedium, color = StudioColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    langs.forEach { (code, label) ->
                        FilterChip(
                            selected = selectedLang == code,
                            onClick = { selectedLang = code },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                GradientActionButton(
                    text = "بدء التفريغ الصوتي وتوليد الكابشن",
                    icon = Icons.Default.Subtitles,
                    enabled = !state.isProcessing,
                    onClick = {
                        viewModel.runWhisperTranscription(state.settings.selectedWhisperModel, selectedLang)
                    }
                )
            }

            if (state.currentProject.captions.isNotEmpty()) {
                StudioCard {
                    Text(
                        "النتيجة (${state.currentProject.captions.size} جملة — لغة: ${state.currentProject.detectedLanguage})",
                        style = MaterialTheme.typography.titleMedium,
                        color = StudioColors.CyanAccent
                    )
                    Spacer(Modifier.height(8.dp))
                    state.currentProject.captions.take(6).forEach { cue ->
                        Text(
                            "[${formatDurationArabic(cue.startMs)}] ${cue.text}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudioColors.TextPrimary,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.exportSubtitlesNow() }) {
                            Text("حفظ SRT / ASS / TXT / JSON")
                        }
                        OutlinedButton(onClick = { onNavigate(StudioRoute.CAPTION_EDITOR) }) {
                            Text("تعديل الكابشن", color = StudioColors.CyanAccent)
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 7. التعليق الصوتي (VoiceoverScreen)
// ==========================================
@Composable
fun VoiceoverScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val vo = state.currentProject.voiceover

    Column(modifier = Modifier.fillMaxSize().background(StudioColors.DeepBlack)) {
        StudioTopBar(title = "التعليق الصوتي", subtitle = "Edge TTS أونلاين + Android TTS أوفلاين", onBack = onBack)
        ProcessingBanner(state.isProcessing, state.processingProgress, state.processingStatus)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("محرك الصوت", style = MaterialTheme.typography.titleMedium, color = StudioColors.TextPrimary)
                    OnlineOfflineBadge(isOnline = vo.provider.isOnline)
                }
                Spacer(Modifier.height(8.dp))
                VoiceoverProvider.entries.forEach { provider ->
                    val selected = vo.provider == provider
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) StudioColors.PurpleDeep.copy(alpha = 0.5f) else StudioColors.CardElevated)
                            .clickable {
                                viewModel.updateProject { it.copy(voiceover = vo.copy(provider = provider)) }
                            }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(provider.arabicName, color = StudioColors.TextPrimary)
                        if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = StudioColors.CyanAccent)
                    }
                }
            }

            StudioCard {
                Text("اختيار الصوت العربي", style = MaterialTheme.typography.titleMedium, color = StudioColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                ArabicVoices.all.forEach { voice ->
                    val selected = vo.voiceId == voice.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) StudioColors.PurpleDeep.copy(alpha = 0.45f) else StudioColors.CardElevated)
                            .border(1.dp, if (selected) StudioColors.CyanAccent else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable {
                                viewModel.updateProject { it.copy(voiceover = vo.copy(voiceId = voice.id)) }
                            }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(voice.arabicName, style = MaterialTheme.typography.titleMedium, color = StudioColors.TextPrimary)
                            Text("${voice.genderArabic} • ${voice.dialectArabic} • ${voice.id}", style = MaterialTheme.typography.bodyMedium, color = StudioColors.TextSecondary)
                        }
                        if (selected) Icon(Icons.Default.GraphicEq, contentDescription = null, tint = StudioColors.CyanAccent)
                    }
                }
            }

            StudioCard {
                Text("نص التعليق الصوتي (الاسكربت)", style = MaterialTheme.typography.titleMedium, color = StudioColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = vo.script,
                    onValueChange = { txt -> viewModel.updateProject { it.copy(voiceover = vo.copy(script = txt)) } },
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    placeholder = { Text("اكتب النص العربي اللي عايز تحوله لصوت احترافي...") }
                )

                Spacer(Modifier.height(10.dp))
                StudioSliderRow("السرعة", "${String.format("%.2f", vo.speed)}x", vo.speed, 0.6f..1.6f) { v ->
                    viewModel.updateProject { it.copy(voiceover = vo.copy(speed = v)) }
                }
                StudioSliderRow("طبقة الصوت (Pitch)", "${String.format("%.2f", vo.pitch)}", vo.pitch, 0.7f..1.4f) { v ->
                    viewModel.updateProject { it.copy(voiceover = vo.copy(pitch = v)) }
                }
                StudioSliderRow("مستوى صوت التعليق", "${(vo.volume * 100).toInt()}%", vo.volume, 0.2f..1.5f) { v ->
                    viewModel.updateProject { it.copy(voiceover = vo.copy(volume = v)) }
                }

                StudioSwitchRow(
                    title = "استبدال الصوت الأصلي للفيديو",
                    subtitle = "لو مقفولة هيتم دمج التعليق الصوتي مع صوت الفيديو الأصلي",
                    checked = vo.replaceOriginalAudio,
                    onCheckedChange = { v -> viewModel.updateProject { it.copy(voiceover = vo.copy(replaceOriginalAudio = v)) } }
                )

                Spacer(Modifier.height(10.dp))
                GradientActionButton(
                    text = "توليد التعليق الصوتي",
                    icon = Icons.Default.RecordVoiceOver,
                    enabled = !state.isProcessing,
                    onClick = { viewModel.generateVoiceover() }
                )

                if (!vo.generatedAudioPath.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { viewModel.previewVoiceover() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.CyanMuted)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = StudioColors.DeepBlack)
                            Spacer(Modifier.width(4.dp))
                            Text("معاينة الصوت", color = StudioColors.DeepBlack)
                        }
                        OutlinedButton(
                            onClick = { viewModel.stopVoiceoverPreview() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("إيقاف", color = StudioColors.TextPrimary)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
