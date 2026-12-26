package com.samir.aivideostudio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import com.samir.aivideostudio.video.VideoMetadataExtractor
import java.io.File

// ==========================================
// 8. تعديل الكابشن (CaptionEditorScreen)
// ==========================================
@Composable
fun CaptionEditorScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val cfg = state.currentProject.captionConfig
    val cues = state.currentProject.captions
    var newCueText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(StudioColors.DeepBlack)) {
        StudioTopBar(title = "تعديل الكابشن", subtitle = "10 ستايلات عربية احترافية • اسحب للتحريك", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LiveVideoPreviewPlayer(
                videoPath = state.currentProject.video.localPath,
                project = state.currentProject,
                enableOverlay = true,
                allowDragCaption = true,
                onCaptionPositionChanged = { nx, ny ->
                    viewModel.updateProject {
                        it.copy(captionConfig = it.captionConfig.copy(positionX = nx, positionY = ny))
                    }
                }
            )

            StudioCard {
                Text("10 ستايلات كابشن احترافية", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CaptionStylePreset.entries.forEach { preset ->
                        val selected = cfg.style == preset
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) StudioColors.PurpleDeep else StudioColors.CardElevated)
                                .border(1.dp, if (selected) StudioColors.GoldHighlight else StudioColors.BorderSubtle, RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.updateProject {
                                        it.copy(
                                            captionConfig = cfg.copy(
                                                style = preset,
                                                font = preset.defaultFont,
                                                animation = preset.defaultAnimation
                                            )
                                        )
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(preset.arabicName, color = Color(preset.highlightColorHex), style = MaterialTheme.typography.labelLarge)
                            Text(preset.defaultAnimation.arabicName, color = StudioColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("الخط العربي", style = MaterialTheme.typography.titleMedium, color = StudioColors.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    CaptionFont.entries.forEach { f ->
                        FilterChip(
                            selected = cfg.font == f,
                            onClick = { viewModel.updateProject { it.copy(captionConfig = cfg.copy(font = f)) } },
                            label = { Text(f.arabicName) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("حركة الكابشن", style = MaterialTheme.typography.titleMedium, color = StudioColors.TextPrimary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CaptionAnimation.entries.forEach { anim ->
                        FilterChip(
                            selected = cfg.animation == anim,
                            onClick = { viewModel.updateProject { it.copy(captionConfig = cfg.copy(animation = anim)) } },
                            label = { Text(anim.arabicName) }
                        )
                    }
                }

                StudioSliderRow("حجم الخط", "${cfg.fontSizeSp.toInt()} sp", cfg.fontSizeSp, 16f..48f) { v ->
                    viewModel.updateProject { it.copy(captionConfig = cfg.copy(fontSizeSp = v)) }
                }
                StudioSwitchRow("ظل النص (Drop Shadow)", checked = cfg.shadowEnabled) { v ->
                    viewModel.updateProject { it.copy(captionConfig = cfg.copy(shadowEnabled = v)) }
                }
                StudioSwitchRow("توهج الكلمات (Glow)", checked = cfg.glowEnabled) { v ->
                    viewModel.updateProject { it.copy(captionConfig = cfg.copy(glowEnabled = v)) }
                }
            }

            // Editable Subtitle Timeline
            StudioCard {
                Text("الخط الزمني للترجمة (${cues.size} جملة)", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                Spacer(Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newCueText,
                        onValueChange = { newCueText = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("أضف جملة كابشن جديدة...") }
                    )
                    Button(
                        onClick = {
                            if (newCueText.isNotBlank()) {
                                val start = cues.lastOrNull()?.endMs ?: 0L
                                val cue = CaptionCue(startMs = start, endMs = start + 2500L, text = newCueText.trim())
                                viewModel.updateProject { it.copy(captions = it.captions + cue) }
                                newCueText = ""
                            }
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "إضافة")
                    }
                }

                Spacer(Modifier.height(10.dp))
                cues.forEachIndexed { idx, cue ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioColors.CardElevated)
                            .padding(10.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${formatDurationArabic(cue.startMs)} → ${formatDurationArabic(cue.endMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.GoldHighlight
                            )
                            IconButton(
                                onClick = {
                                    viewModel.updateProject { p ->
                                        p.copy(captions = p.captions.filterNot { it.id == cue.id })
                                    }
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = StudioColors.DangerRed, modifier = Modifier.size(18.dp))
                            }
                        }
                        OutlinedTextField(
                            value = cue.text,
                            onValueChange = { updated ->
                                viewModel.updateProject { p ->
                                    val mutable = p.captions.toMutableList()
                                    mutable[idx] = cue.copy(text = updated, words = emptyList())
                                    p.copy(captions = mutable)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ==========================================
// 9. المؤثرات (EffectsScreen)
// ==========================================
@Composable
fun EffectsScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val grade = state.currentProject.colorGrade
    val auto = state.currentProject.autoEdit

    val presets = listOf(
        ColorGradeConfig("قياسي محسّن", 0.04f, 0.10f, 0.12f, 0.05f, 0.15f),
        ColorGradeConfig("سينمائي داكن", -0.05f, 0.24f, 0.08f, -0.08f, 0.45f),
        ColorGradeConfig("ريلز مشرق", 0.10f, 0.14f, 0.28f, 0.10f, 0.05f),
        ColorGradeConfig("ذهبي فاخر", 0.02f, 0.18f, 0.16f, 0.22f, 0.25f),
        ColorGradeConfig("نيون بارد", 0.0f, 0.20f, 0.30f, -0.18f, 0.30f)
    )

    Column(modifier = Modifier.fillMaxSize().background(StudioColors.DeepBlack)) {
        StudioTopBar(title = "المؤثرات وتصحيح الألوان", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioCard {
                Text("فلاتر ألوان جاهزة", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { p ->
                        FilterChip(
                            selected = grade.presetName == p.presetName,
                            onClick = { viewModel.updateProject { it.copy(colorGrade = p) } },
                            label = { Text(p.presetName) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                StudioSliderRow("السطوع", "${(grade.brightness * 100).toInt()}%", grade.brightness, -0.4f..0.4f) { v ->
                    viewModel.updateProject { it.copy(colorGrade = grade.copy(brightness = v)) }
                }
                StudioSliderRow("التباين", "${(grade.contrast * 100).toInt()}%", grade.contrast, -0.4f..0.4f) { v ->
                    viewModel.updateProject { it.copy(colorGrade = grade.copy(contrast = v)) }
                }
                StudioSliderRow("التشبع", "${(grade.saturation * 100).toInt()}%", grade.saturation, -0.8f..0.8f) { v ->
                    viewModel.updateProject { it.copy(colorGrade = grade.copy(saturation = v)) }
                }
                StudioSliderRow("دفء الألوان", "${(grade.warmth * 100).toInt()}%", grade.warmth, -0.4f..0.4f) { v ->
                    viewModel.updateProject { it.copy(colorGrade = grade.copy(warmth = v)) }
                }
            }

            StudioCard {
                Text("انتقالات الفيديو (Transitions)", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                Spacer(Modifier.height(8.dp))
                TransitionType.entries.forEach { t ->
                    val selected = auto.transitionType == t
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) StudioColors.PurpleDeep.copy(alpha = 0.45f) else StudioColors.CardElevated)
                            .clickable { viewModel.updateProject { it.copy(autoEdit = auto.copy(transitionType = t)) } }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(t.arabicName, color = StudioColors.TextPrimary)
                        if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = StudioColors.CyanAccent)
                    }
                }
            }
        }
    }
}

// ==========================================
// 10. الموشن جرافيك (MotionGraphicsScreen)
// ==========================================
@Composable
fun MotionGraphicsScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val items = state.currentProject.motionGraphics
    var titleInput by remember { mutableStateOf("أقوى فيديو النهاردة!") }

    Column(modifier = Modifier.fillMaxSize().background(StudioColors.DeepBlack)) {
        StudioTopBar(title = "الموشن جرافيك", subtitle = "رندر محلي Canvas + OpenGL يظهر في التصدير", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioCard {
                Text("إضافة عنصر موشن جرافيك", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("نص العنوان / العنصر") }
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MotionGraphicType.entries.forEach { type ->
                        AssistChip(
                            onClick = {
                                val newItem = MotionGraphicItem(
                                    type = type,
                                    title = titleInput.ifBlank { type.arabicName },
                                    startMs = 0L,
                                    endMs = 5000L,
                                    enabled = true
                                )
                                viewModel.updateProject { it.copy(motionGraphics = it.motionGraphics + newItem) }
                            },
                            label = { Text("+ ${type.arabicName}") }
                        )
                    }
                }
            }

            StudioCard {
                Text("العناصر المفعّلة في الفيديو (${items.size})", style = MaterialTheme.typography.titleMedium, color = StudioColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                items.forEachIndexed { idx, mg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioColors.CardElevated)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mg.type.arabicName, color = StudioColors.CyanAccent, style = MaterialTheme.typography.labelLarge)
                            Text(mg.title, color = StudioColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = mg.enabled,
                            onCheckedChange = { checked ->
                                viewModel.updateProject { p ->
                                    val copy = p.motionGraphics.toMutableList()
                                    copy[idx] = mg.copy(enabled = checked)
                                    p.copy(motionGraphics = copy)
                                }
                            }
                        )
                        IconButton(onClick = {
                            viewModel.updateProject { p -> p.copy(motionGraphics = p.motionGraphics.filterNot { it.id == mg.id }) }
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف", tint = StudioColors.DangerRed)
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 11. معاينة الفيديو (PreviewScreen)
// ==========================================
@Composable
fun PreviewScreen(
    state: StudioUiState,
    onNavigate: (StudioRoute) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(StudioColors.DeepBlack)) {
        StudioTopBar(title = "معاينة الفيديو", subtitle = state.currentProject.name, onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LiveVideoPreviewPlayer(
                videoPath = state.currentProject.video.localPath,
                project = state.currentProject,
                enableOverlay = true
            )

            StudioCard {
                Text("ملخص التعديلات المطبّقة", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                Spacer(Modifier.height(6.dp))
                Text("• مقاطع الفيديو بعد إزالة الصمت: ${state.currentProject.keepSegments.size.coerceAtLeast(1)} مقطع", color = StudioColors.TextPrimary)
                Text("• ستايل الكابشن: ${state.currentProject.captionConfig.style.arabicName} (${state.currentProject.captions.size} جملة)", color = StudioColors.TextPrimary)
                Text("• الموشن جرافيك النشط: ${state.currentProject.motionGraphics.count { it.enabled }} عنصر", color = StudioColors.TextPrimary)
                Text("• التعليق الصوتي: ${if (state.currentProject.voiceover.generatedAudioPath != null) "مضاف ✓" else "غير مضاف"}", color = StudioColors.TextPrimary)
                Text("• تتبع الوجه: ${if (state.currentProject.faceTrack.detected) "تم التحديد ✓" else "الكادر الافتراضي"}", color = StudioColors.TextPrimary)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onNavigate(StudioRoute.CAPTION_EDITOR) },
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Text("تعديل الكابشن", color = StudioColors.CyanAccent)
                }
                Button(
                    onClick = { onNavigate(StudioRoute.EXPORT) },
                    modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.PurplePrimary)
                ) {
                    Text("تصدير الفيديو")
                }
            }
        }
    }
}

// ==========================================
// 12. التصدير (ExportScreen)
// ==========================================
@Composable
fun ExportScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val cfg = state.currentProject.exportConfig
    val exp = state.exportState
    val caps = state.deviceCapabilities

    Column(modifier = Modifier.fillMaxSize().background(StudioColors.DeepBlack)) {
        StudioTopBar(title = "التصدير", subtitle = "MP4 • H.264 • AAC • بدون علامة مائية", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioCard {
                Text("جودة الفيديو (Resolution)", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExportResolution.entries.forEach { res ->
                        val supported = VideoMetadataExtractor.isResolutionSupported(res, caps)
                        FilterChip(
                            selected = cfg.resolution == res,
                            enabled = supported,
                            onClick = { viewModel.updateProject { it.copy(exportConfig = cfg.copy(resolution = res)) } },
                            label = { Text(if (supported) res.label else "${res.label} (غير مدعوم)") }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("معدل الإطارات (FPS)", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    listOf(24, 30, 60).forEach { fps ->
                        val supported = fps < 60 || caps.supports60Fps
                        FilterChip(
                            selected = cfg.fps == fps,
                            enabled = supported,
                            onClick = { viewModel.updateProject { it.copy(exportConfig = cfg.copy(fps = fps)) } },
                            label = { Text("$fps FPS") }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("مقاس الشاشة (Aspect Ratio)", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AspectRatioOption.entries.forEach { ar ->
                        FilterChip(
                            selected = cfg.aspectRatio == ar,
                            onClick = { viewModel.updateProject { it.copy(exportConfig = cfg.copy(aspectRatio = ar)) } },
                            label = { Text("${ar.ratioLabel} ${ar.arabicName}") }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                StudioSwitchRow(
                    title = "حفظ الفيديو مباشرة في معرض الهاتف",
                    subtitle = "Movies/AI-Video-Studio/Exports",
                    checked = cfg.saveToGallery,
                    onCheckedChange = { v -> viewModel.updateProject { it.copy(exportConfig = cfg.copy(saveToGallery = v)) } }
                )
            }

            if (exp.isExporting) {
                StudioCard(borderColor = StudioColors.CyanAccent) {
                    Text(exp.statusMessage, style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { exp.progress },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(8.dp)),
                        color = StudioColors.CyanAccent
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${(exp.progress * 100).toInt()}%", color = StudioColors.TextPrimary)
                        if (exp.etaSeconds > 0) Text("الوقت المتبقي: ~${exp.etaSeconds} ثانية", color = StudioColors.GoldHighlight)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { viewModel.cancelExport() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("إلغاء التصدير", color = StudioColors.DangerRed)
                    }
                }
            } else {
                GradientActionButton(
                    text = "تصدير الفيديو الآن (بدون علامة مائية)",
                    icon = Icons.Default.DownloadDone,
                    heightDp = 60,
                    onClick = { viewModel.startExport() }
                )
            }

            if (!exp.outputFilePath.isNullOrBlank() && File(exp.outputFilePath).exists()) {
                StudioCard(borderColor = StudioColors.SuccessGreen) {
                    Text("معاينة الفيديو النهائي المُصدَّر ✓", style = MaterialTheme.typography.titleMedium, color = StudioColors.SuccessGreen)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (exp.gallerySaved) "تم الحفظ في معرض الهاتف (Movies/AI-Video-Studio/Exports)" else "محفوظ في: ${exp.outputFilePath}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioColors.TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    LiveVideoPreviewPlayer(
                        videoPath = exp.outputFilePath,
                        project = state.currentProject,
                        enableOverlay = false
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ==========================================
// 14. الإعدادات (SettingsScreen)
// ==========================================
@Composable
fun SettingsScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val s = state.settings
    var edgeUrl by remember(s.customEdgeTtsEndpoint) { mutableStateOf(s.customEdgeTtsEndpoint) }
    var hyperUrl by remember(s.hyperFramesEndpoint) { mutableStateOf(s.hyperFramesEndpoint) }

    Column(modifier = Modifier.fillMaxSize().background(StudioColors.DeepBlack)) {
        StudioTopBar(title = "الإعدادات", subtitle = "مونتاج AI • com.samir.aivideostudio", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioCard {
                Text("الأداء وحماية الجهاز", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                StudioSwitchRow(
                    title = "حفظ تلقائي للمشاريع (Autosave)",
                    subtitle = "حماية من فقدان الشغل عند إغلاق التطبيق",
                    checked = s.autoSaveEnabled,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(autoSaveEnabled = v) } }
                )
                StudioSwitchRow(
                    title = "معالجة ذكية للحرارة (Thermal-Aware)",
                    subtitle = "تقليل الضغط تلقائياً لو حرارة الموبايل ارتفعت",
                    checked = s.thermalProtectionEnabled,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(thermalProtectionEnabled = v) } }
                )
                StudioSwitchRow(
                    title = "تنظيف الملفات المؤقتة تلقائياً بعد التصدير",
                    checked = s.autoCleanupTempFiles,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(autoCleanupTempFiles = v) } }
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { viewModel.cleanupTempFiles() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CleaningServices, contentDescription = null, tint = StudioColors.CyanAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("تنظيف الملفات المؤقتة الآن", color = StudioColors.CyanAccent)
                }
            }

            StudioCard {
                Text("خوادم اختيارية (Optional Backends)", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = edgeUrl,
                    onValueChange = { edgeUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("رابط Edge TTS مخصص (اختياري)") }
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = hyperUrl,
                    onValueChange = { hyperUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("رابط HyperFrames للرندر السحابي (اختياري)") }
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        viewModel.updateSettings { it.copy(customEdgeTtsEndpoint = edgeUrl.trim(), hyperFramesEndpoint = hyperUrl.trim()) }
                        viewModel.showMessage("تم حفظ إعدادات الخوادم")
                    }
                ) {
                    Text("حفظ الإعدادات")
                }
            }

            StudioCard {
                Text("معلومات الجهاز والتخزين", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                Spacer(Modifier.height(6.dp))
                Text("الرام: ${String.format("%.1f", state.deviceRamGb)} GB", color = StudioColors.TextPrimary)
                Text("أقصى دقة تشفير: ${state.deviceCapabilities.maxSupportedWidth} × ${state.deviceCapabilities.maxSupportedHeight}", color = StudioColors.TextSecondary)
                Text("دعم 60 FPS: ${if (state.deviceCapabilities.supports60Fps) "مدعوم ✓" else "30 FPS"}", color = StudioColors.TextSecondary)
                Text("المجلد الرئيسي: AI-Video-Studio/{Raw-Videos, Style-References, Exports, Styles, Voiceovers, Subtitles, Projects}", color = StudioColors.TextSecondary)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
