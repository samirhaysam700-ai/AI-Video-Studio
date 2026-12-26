package com.samir.aivideostudio.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.samir.aivideostudio.StudioUiState
import com.samir.aivideostudio.StudioViewModel
import com.samir.aivideostudio.model.AspectRatioOption
import com.samir.aivideostudio.model.VideoProject
import com.samir.aivideostudio.ui.components.*
import com.samir.aivideostudio.ui.navigation.StudioRoute
import com.samir.aivideostudio.ui.theme.StudioColors
import com.samir.aivideostudio.video.FilmstripExtractor

// ==========================================
// 1. الصفحة الرئيسية — تصميم CapCut الاحترافي
// ==========================================
@Composable
fun HomeScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onNavigate: (StudioRoute) -> Unit
) {
    val scroll = rememberScrollState()
    val newProjectVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.createNewProject("مشروع جديد", AspectRatioOption.TIKTOK_REELS)
            viewModel.importVideoFromUri(uri)
            onNavigate(StudioRoute.EDITOR)
        }
    }

    val autoEditVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.createNewProject("مونتاج تلقائي AI", AspectRatioOption.TIKTOK_REELS)
            viewModel.importVideoFromUri(uri)
            onNavigate(StudioRoute.EDITOR)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF09090E))
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // CapCut-style Clean Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.PrimaryGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("مونتاج AI", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
                    Text("استوديو مونتاج احترافي v2.0", style = MaterialTheme.typography.labelSmall, color = StudioColors.CyanAccent)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = { onNavigate(StudioRoute.EDITOR) },
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF171724))
                ) {
                    Icon(Icons.Default.MovieCreation, contentDescription = "الاستوديو", tint = StudioColors.CyanAccent, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { onNavigate(StudioRoute.SETTINGS) },
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF171724))
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // CapCut Signature Giant "+ مشروع جديد" Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF00D4FF), Color(0xFF5B21B6), Color(0xFF9333EA))
                    )
                )
                .clickable {
                    newProjectVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "مشروع جديد",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White
                )
                Text(
                    text = "اختار فيديو من المعرض وابدأ التعديل فوراً على التايم لاين",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Primary AI Auto-Edit CTA Button
        GradientActionButton(
            text = "مونتاج تلقائي بالذكاء الاصطناعي",
            icon = Icons.Default.AutoAwesome,
            heightDp = 54,
            onClick = {
                if (state.currentProject.video.localPath.isBlank()) {
                    autoEditVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                } else {
                    onNavigate(StudioRoute.EDITOR)
                    viewModel.runFullAutoEditPipeline {}
                }
            }
        )

        ProcessingBanner(state.isProcessing, state.processingProgress, state.processingStatus)

        Spacer(Modifier.height(18.dp))

        // CapCut-style Horizontal Quick Tools Strip
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CapCutQuickShortcut("كابشن تلقائي", Icons.Default.ClosedCaption, Color(0xFF00E5FF)) {
                onNavigate(StudioRoute.TRANSCRIPTION)
            }
            CapCutQuickShortcut("تعليق صوتي", Icons.Default.RecordVoiceOver, Color(0xFFB388FF)) {
                onNavigate(StudioRoute.VOICEOVER)
            }
            CapCutQuickShortcut("فيديو مرجعي", Icons.Default.Style, Color(0xFFFFEA00)) {
                onNavigate(StudioRoute.REFERENCE_VIDEO)
            }
            CapCutQuickShortcut("تعديل الكابشن", Icons.Default.Subtitles, Color(0xFF10B981)) {
                onNavigate(StudioRoute.CAPTION_EDITOR)
            }
            CapCutQuickShortcut("موشن جرافيك", Icons.Default.Animation, Color(0xFFFF4081)) {
                onNavigate(StudioRoute.MOTION_GRAPHICS)
            }
            CapCutQuickShortcut("المؤثرات", Icons.Default.ColorLens, Color(0xFFFF9100)) {
                onNavigate(StudioRoute.EFFECTS)
            }
            CapCutQuickShortcut("التصدير", Icons.Default.DownloadDone, Color(0xFF38BDF8)) {
                onNavigate(StudioRoute.EXPORT)
            }
        }

        Spacer(Modifier.height(22.dp))

        // CapCut-style Projects Section with Real Video Thumbnails
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("مشاريعي (${state.savedProjects.size})", style = MaterialTheme.typography.titleLarge, color = Color.White)
            if (state.savedProjects.isNotEmpty()) {
                TextButton(onClick = { onNavigate(StudioRoute.MY_PROJECTS) }) {
                    Text("إدارة الكل", color = StudioColors.CyanAccent)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (state.savedProjects.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF13131E))
                    .border(1.dp, Color(0xFF222234), RoundedCornerShape(18.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = Color(0xFF525870), modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("لسه مفيش مشاريع — اضغط على \"مشروع جديد\" للبدء", style = MaterialTheme.typography.bodyMedium, color = StudioColors.TextSecondary)
                }
            }
        } else {
            state.savedProjects.take(8).forEach { proj ->
                CapCutProjectRow(
                    project = proj,
                    onOpen = {
                        viewModel.openProject(proj)
                        onNavigate(StudioRoute.EDITOR)
                    },
                    onDuplicate = { viewModel.duplicateProject(proj) },
                    onDelete = { viewModel.deleteProject(proj.id) }
                )
            }
        }
        Spacer(Modifier.height(84.dp))
    }
}

@Composable
private fun CapCutQuickShortcut(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(74.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF161624))
                .border(1.dp, tint.copy(alpha = 0.25f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = Color(0xFFD6DCEB),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CapCutProjectRow(
    project: VideoProject,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var thumb by remember(project.video.localPath) { mutableStateOf<Bitmap?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(project.video.localPath) {
        thumb = FilmstripExtractor.extractCoverThumbnail(project.video.localPath)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF141420))
            .clickable(onClick = onOpen)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Video Cover Thumbnail
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF202032)),
            contentAlignment = Alignment.Center
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb!!.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Default.Movie, contentDescription = null, tint = StudioColors.PurplePrimary)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = project.name,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "${formatDurationArabic(project.video.durationMs)} • ${project.exportConfig.aspectRatio.ratioLabel} • ${project.captions.size} كابشن",
                style = MaterialTheme.typography.labelSmall,
                color = StudioColors.TextSecondary
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "خيارات", tint = StudioColors.TextSecondary)
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(text = { Text("فتح في الاستوديو") }, onClick = { menuExpanded = false; onOpen() })
                DropdownMenuItem(text = { Text("نسخ المشروع") }, onClick = { menuExpanded = false; onDuplicate() })
                DropdownMenuItem(text = { Text("حذف", color = StudioColors.DangerRed) }, onClick = { menuExpanded = false; onDelete() })
            }
        }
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
                text = "إنشاء المشروع وفتح الاستوديو",
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                onClick = {
                    viewModel.createNewProject(projectName, selectedRatio)
                    onNavigate(StudioRoute.EDITOR)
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
        if (uri != null) {
            viewModel.importVideoFromUri(uri)
            onNavigate(StudioRoute.EDITOR)
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importVideoFromUri(uri)
            onNavigate(StudioRoute.EDITOR)
        }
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
                    "اختار الفيديو من معرض الهاتف وهيفتح مباشرة في استوديو المونتاج (CapCut Style).",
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
                StudioCard(borderColor = StudioColors.CyanAccent.copy(alpha = 0.5f)) {
                    Text("بيانات الفيديو الحالي", style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
                    Spacer(Modifier.height(8.dp))
                    Text("الاسم: ${video.displayName}", color = StudioColors.TextPrimary)
                    Text("الدقة: ${video.width} × ${video.height}", color = StudioColors.TextSecondary)
                    Text("المدة: ${formatDurationArabic(video.durationMs)} • FPS: ${video.fps.toInt()}", color = StudioColors.TextSecondary)
                }
                GradientActionButton(
                    text = "فتح في استوديو المونتاج",
                    icon = Icons.Default.MovieCreation,
                    onClick = { onNavigate(StudioRoute.EDITOR) }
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
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.savedProjects, key = { it.id }) { proj ->
                    CapCutProjectRow(
                        project = proj,
                        onOpen = {
                            viewModel.openProject(proj)
                            onNavigate(StudioRoute.EDITOR)
                        },
                        onDuplicate = { viewModel.duplicateProject(proj) },
                        onDelete = { viewModel.deleteProject(proj.id) }
                    )
                }
            }
        }
    }
}
