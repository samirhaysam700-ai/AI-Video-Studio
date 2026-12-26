package com.samir.aivideostudio.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samir.aivideostudio.StudioUiState
import com.samir.aivideostudio.StudioViewModel
import com.samir.aivideostudio.model.AspectRatioOption
import com.samir.aivideostudio.ui.components.*
import com.samir.aivideostudio.ui.navigation.StudioRoute
import com.samir.aivideostudio.ui.theme.StudioColors

// ==========================================
// 1. الصفحة الرئيسية (HomeScreen)
// ==========================================
@Composable
fun HomeScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onNavigate: (StudioRoute) -> Unit
) {
    val scroll = rememberScrollState()
    val quickPickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importVideoFromUri(uri)
            onNavigate(StudioRoute.AUTO_EDIT)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.DeepBlack)
            .verticalScroll(scroll)
            .padding(16.dp)
    ) {
        // Brand Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "مونتاج AI",
                    style = MaterialTheme.typography.headlineLarge,
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = "استوديو المونتاج التلقائي بالذكاء الاصطناعي",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioColors.CyanAccent
                )
            }
            IconButton(
                onClick = { onNavigate(StudioRoute.SETTINGS) },
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.CardDark)
            ) {
                Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = StudioColors.TextPrimary)
            }
        }

        Spacer(Modifier.height(18.dp))

        // Hero Card with Primary CTA: "مونتاج تلقائي بالذكاء الاصطناعي"
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(StudioColors.HeroGradient)
                .border(1.dp, StudioColors.PurplePrimary.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = StudioColors.GoldHighlight, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "بضغطة واحدة — فيديو جاهز للنشر",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioColors.CyanAccent
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "قص الصمت، زوم ذكي، تتبع الوجه، كابشن عربي متحرك، ألوان سينمائية وموشن جرافيك تلقائياً على موبايلك.",
                style = MaterialTheme.typography.bodyLarge,
                color = StudioColors.TextPrimary
            )
            Spacer(Modifier.height(16.dp))
            GradientActionButton(
                text = "مونتاج تلقائي بالذكاء الاصطناعي",
                icon = Icons.Default.AutoFixHigh,
                heightDp = 62,
                onClick = {
                    if (state.currentProject.video.localPath.isBlank()) {
                        quickPickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    } else {
                        viewModel.runFullAutoEditPipeline {
                            onNavigate(StudioRoute.PREVIEW)
                        }
                    }
                }
            )
            if (state.currentProject.video.localPath.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "المشروع النشط: ${state.currentProject.name} (${formatDurationArabic(state.currentProject.video.durationMs)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.GoldHighlight
                )
            }
        }

        ProcessingBanner(state.isProcessing, state.processingProgress, state.processingStatus)

        Spacer(Modifier.height(20.dp))
        Text("أدوات الاستوديو الاحترافية", style = MaterialTheme.typography.titleLarge, color = StudioColors.TextPrimary)
        Spacer(Modifier.height(12.dp))

        val tools = listOf(
            Triple(StudioRoute.NEW_PROJECT, "مشروع جديد", Icons.Default.AddCircle),
            Triple(StudioRoute.VIDEO_PICKER, "اختيار الفيديو", Icons.Default.VideoLibrary),
            Triple(StudioRoute.REFERENCE_VIDEO, "فيديو مرجعي", Icons.Default.Style),
            Triple(StudioRoute.AUTO_EDIT, "المونتاج التلقائي", Icons.Default.AutoAwesome),
            Triple(StudioRoute.TRANSCRIPTION, "التفريغ الصوتي", Icons.Default.Subtitles),
            Triple(StudioRoute.VOICEOVER, "التعليق الصوتي", Icons.Default.RecordVoiceOver),
            Triple(StudioRoute.CAPTION_EDITOR, "تعديل الكابشن", Icons.Default.ClosedCaption),
            Triple(StudioRoute.EFFECTS, "المؤثرات", Icons.Default.ColorLens),
            Triple(StudioRoute.MOTION_GRAPHICS, "الموشن جرافيك", Icons.Default.Animation),
            Triple(StudioRoute.PREVIEW, "معاينة الفيديو", Icons.Default.PlayCircle),
            Triple(StudioRoute.EXPORT, "التصدير", Icons.Default.DownloadDone),
            Triple(StudioRoute.MY_PROJECTS, "مشاريعي", Icons.Default.Folder)
        )

        tools.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { (route, label, icon) ->
                    ToolGridCard(
                        title = label,
                        icon = icon,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(route) }
                    )
                }
            }
        }

        if (state.savedProjects.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("آخر المشاريع", style = MaterialTheme.typography.titleLarge, color = StudioColors.TextPrimary)
                TextButton(onClick = { onNavigate(StudioRoute.MY_PROJECTS) }) {
                    Text("عرض الكل", color = StudioColors.CyanAccent)
                }
            }
            state.savedProjects.take(3).forEach { proj ->
                StudioCard(
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .clickable {
                            viewModel.openProject(proj)
                            onNavigate(StudioRoute.AUTO_EDIT)
                        }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(proj.name, style = MaterialTheme.typography.titleMedium, color = StudioColors.TextPrimary)
                            Text(
                                "${proj.exportConfig.aspectRatio.ratioLabel} • ${proj.captions.size} كابشن",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioColors.TextSecondary
                            )
                        }
                        Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = StudioColors.CyanAccent)
                    }
                }
            }
        }
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun ToolGridCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(StudioColors.CardDark)
            .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = title, tint = StudioColors.CyanAccent, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            color = StudioColors.TextPrimary,
            maxLines = 1
        )
    }
}

// ==========================================
// 2. مشروع جديد (NewProjectScreen)
// ==========================================
@Composable
fun NewProjectScreen(
    viewModel: StudioViewModel,
    onNavigate: (StudioRoute) -> Unit,
    onBack: () -> Unit
) {
    var projectName by remember { mutableStateOf("ريلز احترافي جديد") }
    var selectedRatio by remember { mutableStateOf(AspectRatioOption.TIKTOK_REELS) }

    Column(modifier = Modifier.fillMaxSize().background(StudioColors.DeepBlack)) {
        StudioTopBar(title = "مشروع جديد", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StudioCard {
                Text("اسم المشروع", style = MaterialTheme.typography.titleMedium, color = StudioColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("اكتب اسم المشروع...") }
                )
            }

            StudioCard {
                Text("مقاس الفيديو (Aspect Ratio)", style = MaterialTheme.typography.titleMedium, color = StudioColors.TextPrimary)
                Spacer(Modifier.height(10.dp))
                AspectRatioOption.entries.forEach { ratio ->
                    val selected = ratio == selectedRatio
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) StudioColors.PurpleDeep.copy(alpha = 0.5f) else StudioColors.CardElevated)
                            .border(1.dp, if (selected) StudioColors.CyanAccent else Color.Transparent, RoundedCornerShape(14.dp))
                            .clickable { selectedRatio = ratio }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(ratio.arabicName, style = MaterialTheme.typography.titleMedium, color = StudioColors.TextPrimary)
                        Text(ratio.ratioLabel, style = MaterialTheme.typography.labelLarge, color = StudioColors.CyanAccent)
                    }
                }
            }

            GradientActionButton(
                text = "إنشاء المشروع واختيار الفيديو",
                icon = Icons.Default.ArrowForward,
                onClick = {
                    viewModel.createNewProject(projectName, selectedRatio)
                    onNavigate(StudioRoute.VIDEO_PICKER)
                }
            )
        }
    }
}

// ==========================================
// 3. اختيار الفيديو (VideoPickerScreen)
// ==========================================
@Composable
fun VideoPickerScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onNavigate: (StudioRoute) -> Unit,
    onBack: () -> Unit
) {
    val videoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.importVideoFromUri(uri)
    }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importVideoFromUri(uri)
    }

    val video = state.currentProject.video

    Column(modifier = Modifier.fillMaxSize().background(StudioColors.DeepBlack)) {
        StudioTopBar(title = "اختيار الفيديو", subtitle = "من معرض الهاتف مباشرة", onBack = onBack)
        ProcessingBanner(state.isProcessing, state.processingProgress, state.processingStatus)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioCard {
                Text("استيراد فيديو من الجهاز", style = MaterialTheme.typography.titleLarge, color = StudioColors.TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "بنستخدم منتقي الملفات الرسمي في أندرويد (Scoped Storage) بدون طلب صلاحيات غير ضرورية.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioColors.TextSecondary
                )
                Spacer(Modifier.height(14.dp))
                GradientActionButton(
                    text = "اختيار فيديو من المعرض",
                    icon = Icons.Default.VideoLibrary,
                    onClick = {
                        videoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { fileLauncher.launch(arrayOf("video/*")) },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = StudioColors.CyanAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("تصفح مدير الملفات", color = StudioColors.CyanAccent)
                }
            }

            if (video.localPath.isNotBlank()) {
                LiveVideoPreviewPlayer(
                    videoPath = video.localPath,
                    project = state.currentProject,
                    enableOverlay = false
                )

                StudioCard(borderColor = StudioColors.CyanAccent.copy(alpha = 0.5f)) {
                    Text("بيانات الفيديو المختار", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                    Spacer(Modifier.height(8.dp))
                    Text("الاسم: ${video.displayName}", color = StudioColors.TextPrimary)
                    Text("الدقة: ${video.width} × ${video.height}", color = StudioColors.TextSecondary)
                    Text("المدة: ${formatDurationArabic(video.durationMs)} • FPS: ${video.fps.toInt()}", color = StudioColors.TextSecondary)
                    Text("الصوت: ${if (video.hasAudio) "موجود" else "صامت"} • الحجم: ${String.format("%.1f", video.fileSizeBytes / (1024.0 * 1024.0))} MB", color = StudioColors.TextSecondary)
                }

                GradientActionButton(
                    text = "الانتقال للمونتاج التلقائي بالذكاء الاصطناعي",
                    icon = Icons.Default.AutoFixHigh,
                    onClick = { onNavigate(StudioRoute.AUTO_EDIT) }
                )
            }
        }
    }
}

// ==========================================
// 13. مشاريعي (MyProjectsScreen)
// ==========================================
@Composable
fun MyProjectsScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onNavigate: (StudioRoute) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(StudioColors.DeepBlack)) {
        StudioTopBar(title = "مشاريعي", subtitle = "حفظ تلقائي واستعادة بعد الإغلاق", onBack = onBack)

        if (state.savedProjects.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = StudioColors.PurplePrimary, modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("لسه مفيش مشاريع محفوظة", style = MaterialTheme.typography.titleLarge, color = StudioColors.TextPrimary)
                    Spacer(Modifier.height(16.dp))
                    GradientActionButton(
                        text = "إنشاء أول مشروع",
                        icon = Icons.Default.Add,
                        onClick = { onNavigate(StudioRoute.NEW_PROJECT) }
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.savedProjects, key = { it.id }) { proj ->
                    StudioCard {
                        Text(proj.name, style = MaterialTheme.typography.titleLarge, color = StudioColors.TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "المقاس: ${proj.exportConfig.aspectRatio.ratioLabel} • الكابشن: ${proj.captions.size} • المدة: ${formatDurationArabic(proj.video.durationMs)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudioColors.TextSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    viewModel.openProject(proj)
                                    onNavigate(StudioRoute.AUTO_EDIT)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioColors.PurplePrimary)
                            ) {
                                Text("فتح")
                            }
                            OutlinedButton(onClick = { viewModel.duplicateProject(proj) }) {
                                Text("نسخ", color = StudioColors.CyanAccent)
                            }
                            OutlinedButton(onClick = { viewModel.deleteProject(proj.id) }) {
                                Text("حذف", color = StudioColors.DangerRed)
                            }
                        }
                    }
                }
            }
        }
    }
}
