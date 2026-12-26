package com.samir.aivideostudio.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.samir.aivideostudio.StudioUiState
import com.samir.aivideostudio.StudioViewModel
import com.samir.aivideostudio.model.*
import com.samir.aivideostudio.ui.components.*
import com.samir.aivideostudio.ui.navigation.StudioRoute
import com.samir.aivideostudio.ui.theme.StudioColors
import com.samir.aivideostudio.video.CaptionAndMotionRenderer
import com.samir.aivideostudio.video.FilmstripExtractor
import kotlinx.coroutines.delay
import java.io.File

enum class CapCutToolTab(val arabicLabel: String, val icon: ImageVector) {
    NONE("", Icons.Default.Home),
    EDIT("تعديل", Icons.Default.ContentCut),
    AUDIO("صوت", Icons.Default.MusicNote),
    CAPTIONS("كابشن", Icons.Default.ClosedCaption),
    MOTION("موشن", Icons.Default.Animation),
    FILTERS("فلاتر", Icons.Default.AutoFixNormal),
    RATIO("المقاس", Icons.Default.AspectRatio)
}

@Composable
fun CapCutEditorScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    initialTool: CapCutToolTab = CapCutToolTab.NONE,
    onNavigate: (StudioRoute) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val project = state.currentProject
    val videoPath = project.video.localPath

    var activeTool by remember { mutableStateOf(initialTool) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(project.video.durationMs.coerceAtLeast(1000L)) }
    var filmstrip by remember { mutableStateOf<List<Bitmap>>(emptyList()) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.importVideoFromUri(uri)
    }

    val bgmPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackgroundMusic(uri)
    }

    val refVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.analyzeReferenceVideoFromUri(uri)
    }

    // Load real video filmstrip thumbnails for the CapCut timeline
    LaunchedEffect(videoPath) {
        filmstrip = if (videoPath.isNotBlank() && File(videoPath).exists()) {
            FilmstripExtractor.extractFilmstrip(videoPath, frameCount = 10)
        } else {
            emptyList()
        }
    }

    // ExoPlayer for smooth CapCut-like live preview
    val exoPlayer = remember(videoPath) {
        ExoPlayer.Builder(context).build().apply {
            if (videoPath.isNotBlank() && File(videoPath).exists()) {
                setMediaItem(MediaItem.fromUri(Uri.fromFile(File(videoPath))))
                prepare()
            }
            repeatMode = Player.REPEAT_MODE_ALL
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0) durationMs = exoPlayer.duration
            delay(45L)
        }
    }

    val renderer = remember(
        project.captionConfig,
        project.captions,
        project.motionGraphics,
        project.autoEdit.addMotionGraphics
    ) {
        CaptionAndMotionRenderer(context, project, 540, 960)
    }
    DisposableEffect(renderer) {
        onDispose { renderer.release() }
    }

    var overlayBmp by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(currentPosMs, renderer) {
        overlayBmp = renderer.renderFrame(currentPosMs, durationMs)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF08080C))
    ) {
        // ========================================
        // 1. CapCut Top Slim Action Bar
        // ========================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0D0D14))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.White)
            }

            // Quality + Ratio Pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF1A1A26))
                    .clickable { activeTool = CapCutToolTab.RATIO }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${project.exportConfig.resolution.shortSide}P • ${project.exportConfig.aspectRatio.ratioLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = StudioColors.CyanAccent, modifier = Modifier.size(16.dp))
            }

            // CapCut Cyan Export Button
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioColors.PrimaryGradient)
                    .clickable { onNavigate(StudioRoute.EXPORT) }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "تصدير",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                    color = Color.White
                )
            }
        }

        // Processing Banner (when AI auto-edit / Whisper / Voiceover is running)
        ProcessingBanner(state.isProcessing, state.processingProgress, state.processingStatus)

        // ========================================
        // 2. Center Live Video Preview Stage
        // ========================================
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (activeTool == CapCutToolTab.NONE) 1.05f else 0.78f)
                .background(Color(0xFF050508))
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            val aspectF = project.exportConfig.aspectRatio.ratioW.toFloat() /
                project.exportConfig.aspectRatio.ratioH.toFloat()

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(aspectF.coerceIn(0.5f, 1.8f))
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
                    .border(1.dp, Color(0xFF222234), RoundedCornerShape(12.dp))
                    .pointerInput(project.captionConfig.positionX, project.captionConfig.positionY) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            val nx = (project.captionConfig.positionX + drag.x / size.width.toFloat()).coerceIn(0.15f, 0.85f)
                            val ny = (project.captionConfig.positionY + drag.y / size.height.toFloat()).coerceIn(0.14f, 0.88f)
                            viewModel.updateProject {
                                it.copy(captionConfig = it.captionConfig.copy(positionX = nx, positionY = ny))
                            }
                        }
                    }
            ) {
                if (videoPath.isNotBlank() && File(videoPath).exists()) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = false
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        update = { it.player = exoPlayer },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Subtle live color warmth/brightness visual feedback
                    val warmthAlpha = (kotlin.math.abs(project.colorGrade.warmth) * 0.25f).coerceIn(0f, 0.18f)
                    if (warmthAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    if (project.colorGrade.warmth > 0) Color(0xFFFFB74D).copy(alpha = warmthAlpha)
                                    else Color(0xFF29B6F6).copy(alpha = warmthAlpha)
                                )
                        )
                    }

                    // Live Animated Arabic Captions + Motion Graphics Overlay
                    overlayBmp?.let { bmp ->
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawImage(
                                image = bmp.asImageBitmap(),
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(size.width.toInt(), size.height.toInt())
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable {
                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            },
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(StudioColors.PrimaryGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("اضغط لإضافة فيديو من المعرض", color = StudioColors.CyanAccent, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // ========================================
        // 3. CapCut Playback & One-Tap AI Bar
        // ========================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0E0E15))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Current Time / Duration
            Text(
                text = "${formatDurationArabic(currentPosMs)} / ${formatDurationArabic(durationMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = StudioColors.TextSecondary
            )

            // Play / Pause Center Button
            IconButton(
                onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1F1F2E))
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "إيقاف" else "تشغيل",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            // One-Tap AI Auto-Edit Sparkle Pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF6D28D9), Color(0xFF00B8D4)))
                    )
                    .clickable(enabled = !state.isProcessing) {
                        if (videoPath.isBlank()) {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        } else {
                            viewModel.runFullAutoEditPipeline {}
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = StudioColors.GoldHighlight, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("مونتاج تلقائي AI", style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
        }

        // ========================================
        // 4. CapCut Multi-Track Timeline OR Inline Tool Panel
        // ========================================
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (activeTool == CapCutToolTab.NONE) 0.92f else 1.25f)
                .background(Color(0xFF111119))
        ) {
            if (activeTool == CapCutToolTab.NONE) {
                CapCutTimelineView(
                    project = project,
                    filmstrip = filmstrip,
                    currentPosMs = currentPosMs,
                    durationMs = durationMs,
                    onSeek = { targetMs -> exoPlayer.seekTo(targetMs) },
                    onAddVideo = {
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    onOpenTool = { tool -> activeTool = tool }
                )
            } else {
                CapCutInlineToolPanel(
                    activeTool = activeTool,
                    state = state,
                    viewModel = viewModel,
                    onClose = { activeTool = CapCutToolTab.NONE },
                    onPickBgm = { bgmPicker.launch(arrayOf("audio/*")) },
                    onPickRefVideo = {
                        refVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    onSeekTo = { ms -> exoPlayer.seekTo(ms) }
                )
            }
        }

        // ========================================
        // 5. CapCut Bottom Icon Tool Dock
        // ========================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0A10))
                .border(1.dp, Color(0xFF1E1E2E))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val dockTabs = listOf(
                CapCutToolTab.EDIT,
                CapCutToolTab.AUDIO,
                CapCutToolTab.CAPTIONS,
                CapCutToolTab.MOTION,
                CapCutToolTab.FILTERS,
                CapCutToolTab.RATIO
            )
            dockTabs.forEach { tab ->
                val selected = activeTool == tab
                Column(
                    modifier = Modifier
                        .width(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) StudioColors.PurpleDeep.copy(alpha = 0.55f) else Color.Transparent)
                        .clickable {
                            activeTool = if (selected) CapCutToolTab.NONE else tab
                        }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.arabicLabel,
                        tint = if (selected) StudioColors.CyanAccent else Color(0xFFD0D5E4),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.arabicLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = if (selected) StudioColors.CyanAccent else Color(0xFFA0A8BE),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CapCutTimelineView(
    project: VideoProject,
    filmstrip: List<Bitmap>,
    currentPosMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    onAddVideo: () -> Unit,
    onOpenTool: (CapCutToolTab) -> Unit
) {
    val safeDur = durationMs.coerceAtLeast(1000L)
    val progressFrac = (currentPosMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Time Ruler + Playhead Scrubber
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .pointerInput(safeDur) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeek((frac * safeDur).toLong())
                    }
                }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                for (i in 0..4) {
                    Text(
                        text = formatDurationArabic((safeDur * i) / 4),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color(0xFF707892)
                    )
                }
            }
        }

        // Track 1: Video Filmstrip Track with Live Playhead Needle
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1A1A26))
                .border(1.dp, StudioColors.CyanAccent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                .pointerInput(safeDur) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeek((frac * safeDur).toLong())
                    }
                }
        ) {
            if (filmstrip.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxSize()) {
                    filmstrip.forEach { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxSize().clickable(onClick = onAddVideo).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.VideoCall, contentDescription = null, tint = StudioColors.CyanAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("اضغط لإضافة فيديو إلى التايم لاين", color = StudioColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                }
            }

            // Silence-removed jump-cut indicator badge
            if (project.keepSegments.isNotEmpty()) {
                Text(
                    text = "✂ ${project.keepSegments.size} لقطة بعد إزالة الصمت",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color.Black,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(StudioColors.CyanAccent)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            // White Playhead Vertical Line
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val xOffset = maxWidth * progressFrac
                Box(
                    modifier = Modifier
                        .offset(x = xOffset)
                        .width(2.5.dp)
                        .fillMaxHeight()
                        .background(Color.White)
                )
            }
        }

        // Track 2: Arabic Captions Track
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF171722))
                .clickable { onOpenTool(CapCutToolTab.CAPTIONS) }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.ClosedCaption, contentDescription = null, tint = StudioColors.GoldHighlight, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            if (project.captions.isEmpty()) {
                Text("+ إضافة كابشن عربي تلقائي (Whisper AI)", style = MaterialTheme.typography.labelSmall, color = StudioColors.TextSecondary)
            } else {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    project.captions.take(15).forEach { cue ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF3B2E00))
                                .border(1.dp, StudioColors.GoldHighlight.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .clickable {
                                    onSeek(cue.startMs)
                                    onOpenTool(CapCutToolTab.CAPTIONS)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = cue.text,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = StudioColors.GoldHighlight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Track 3: Audio / Voiceover / BGM Track
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF171722))
                .clickable { onOpenTool(CapCutToolTab.AUDIO) }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = StudioColors.PurplePrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                val audioLabel = buildString {
                    if (!project.voiceover.generatedAudioPath.isNullOrBlank()) append("🎙 تعليق صوتي AI ")
                    if (!project.autoEdit.backgroundMusicName.isNullOrBlank()) append("🎵 ${project.autoEdit.backgroundMusicName}")
                    if (isEmpty()) append("+ إضافة تعليق صوتي AI أو موسيقى خلفية")
                }
                Text(audioLabel, style = MaterialTheme.typography.labelSmall, color = Color(0xFFD6BCFA), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Track 4: Motion Graphics & Overlays Track
        val activeMg = project.motionGraphics.filter { it.enabled }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF171722))
                .clickable { onOpenTool(CapCutToolTab.MOTION) }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Animation, contentDescription = null, tint = StudioColors.CyanAccent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (activeMg.isEmpty()) "+ إضافة موشن جرافيك وعناوين متحركة"
                else "✨ موشن نشط: " + activeMg.joinToString(" • ") { it.type.arabicName },
                style = MaterialTheme.typography.labelSmall,
                color = StudioColors.CyanAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CapCutInlineToolPanel(
    activeTool: CapCutToolTab,
    state: StudioUiState,
    viewModel: StudioViewModel,
    onClose: () -> Unit,
    onPickBgm: () -> Unit,
    onPickRefVideo: () -> Unit,
    onSeekTo: (Long) -> Unit
) {
    val project = state.currentProject
    Column(modifier = Modifier.fillMaxSize()) {
        // Panel Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF171724))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(activeTool.arabicLabel, style = MaterialTheme.typography.titleMedium, color = StudioColors.CyanAccent)
            IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Check, contentDescription = "تم", tint = StudioColors.CyanAccent)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTool) {
                CapCutToolTab.EDIT -> {
                    val cfg = project.autoEdit
                    GradientActionButton(
                        text = "تشغيل المونتاج التلقائي الذكي الآن",
                        icon = Icons.Default.AutoAwesome,
                        heightDp = 48,
                        enabled = !state.isProcessing,
                        onClick = { viewModel.runFullAutoEditPipeline {} }
                    )
                    StudioSwitchRow("إزالة الصمت تلقائياً", checked = cfg.removeSilence) { v ->
                        viewModel.updateProject { it.copy(autoEdit = cfg.copy(removeSilence = v)) }
                    }
                    StudioSwitchRow("قصّات سريعة ذكية (Jump Cuts)", checked = cfg.smartJumpCuts) { v ->
                        viewModel.updateProject { it.copy(autoEdit = cfg.copy(smartJumpCuts = v)) }
                    }
                    StudioSliderRow("حساسية الصمت", "${cfg.silenceThresholdDb.toInt()} dB", cfg.silenceThresholdDb, -50f..-18f) { v ->
                        viewModel.updateProject { it.copy(autoEdit = cfg.copy(silenceThresholdDb = v)) }
                    }
                    StudioSwitchRow("تتبع الوجه + إعادة تأطير ذكي", checked = cfg.faceTracking) { v ->
                        viewModel.updateProject { it.copy(autoEdit = cfg.copy(faceTracking = v, smartReframing = v)) }
                    }
                    StudioSwitchRow("زوم تلقائي ديناميكي", checked = cfg.autoZoom) { v ->
                        viewModel.updateProject { it.copy(autoEdit = cfg.copy(autoZoom = v)) }
                    }
                    if (cfg.autoZoom) {
                        StudioSliderRow("قوة الزوم", "${String.format("%.2f", cfg.autoZoomIntensity)}x", cfg.autoZoomIntensity, 1.04f..1.25f) { v ->
                            viewModel.updateProject { it.copy(autoEdit = cfg.copy(autoZoomIntensity = v)) }
                        }
                    }
                    Text("الانتقالات (Transitions)", style = MaterialTheme.typography.labelLarge, color = StudioColors.CyanAccent)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TransitionType.entries.forEach { t ->
                            FilterChip(
                                selected = cfg.transitionType == t,
                                onClick = { viewModel.updateProject { it.copy(autoEdit = cfg.copy(transitionType = t)) } },
                                label = { Text(t.arabicName) }
                            )
                        }
                    }
                }

                CapCutToolTab.AUDIO -> {
                    val cfg = project.autoEdit
                    val vo = project.voiceover
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("التعليق الصوتي بالذكاء الاصطناعي", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        OnlineOfflineBadge(isOnline = vo.provider.isOnline)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VoiceoverProvider.entries.forEach { p ->
                            FilterChip(
                                selected = vo.provider == p,
                                onClick = { viewModel.updateProject { it.copy(voiceover = vo.copy(provider = p)) } },
                                label = { Text(if (p.isOnline) "Edge TTS (أونلاين)" else "Android TTS (أوفلاين)") }
                            )
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ArabicVoices.all.forEach { v ->
                            FilterChip(
                                selected = vo.voiceId == v.id,
                                onClick = { viewModel.updateProject { it.copy(voiceover = vo.copy(voiceId = v.id)) } },
                                label = { Text(v.arabicName) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = vo.script,
                        onValueChange = { txt -> viewModel.updateProject { it.copy(voiceover = vo.copy(script = txt)) } },
                        modifier = Modifier.fillMaxWidth().height(84.dp),
                        placeholder = { Text("اكتب النص العربي لتحويله لتعليق صوتي...") }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { viewModel.generateVoiceover() },
                            enabled = !state.isProcessing,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.PurplePrimary)
                        ) {
                            Text("توليد الصوت")
                        }
                        if (!vo.generatedAudioPath.isNullOrBlank()) {
                            OutlinedButton(onClick = { viewModel.previewVoiceover() }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = StudioColors.CyanAccent)
                                Text("معاينة", color = StudioColors.CyanAccent)
                            }
                        }
                    }
                    StudioSwitchRow("استبدال الصوت الأصلي بالتعليق", checked = vo.replaceOriginalAudio) { v ->
                        viewModel.updateProject { it.copy(voiceover = vo.copy(replaceOriginalAudio = v)) }
                    }
                    HorizontalDivider(color = StudioColors.BorderSubtle)
                    StudioSwitchRow("عزل الضوضاء + تحسين الصوت", checked = cfg.noiseReduction) { v ->
                        viewModel.updateProject { it.copy(autoEdit = cfg.copy(noiseReduction = v, audioEnhancement = v)) }
                    }
                    OutlinedButton(onClick = onPickBgm, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = StudioColors.CyanAccent)
                        Spacer(Modifier.width(6.dp))
                        Text(cfg.backgroundMusicName ?: "إضافة موسيقى خلفية (BGM)", color = StudioColors.CyanAccent)
                    }
                    if (cfg.backgroundMusicPath != null) {
                        StudioSliderRow("صوت الموسيقى", "${(cfg.backgroundMusicVolume * 100).toInt()}%", cfg.backgroundMusicVolume, 0.05f..0.8f) { v ->
                            viewModel.updateProject { it.copy(autoEdit = cfg.copy(backgroundMusicVolume = v)) }
                        }
                    }
                }

                CapCutToolTab.CAPTIONS -> {
                    val capCfg = project.captionConfig
                    var subTab by remember { mutableStateOf(0) } // 0=Auto Whisper, 1=10 Styles, 2=Timeline Edit
                    var selectedLang by remember { mutableStateOf("ar") }
                    var newCueText by remember { mutableStateOf("") }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(selected = subTab == 0, onClick = { subTab = 0 }, label = { Text("كابشن تلقائي AI") })
                        FilterChip(selected = subTab == 1, onClick = { subTab = 1 }, label = { Text("10 ستايلات") })
                        FilterChip(selected = subTab == 2, onClick = { subTab = 2 }, label = { Text("تعديل النص (${project.captions.size})") })
                    }

                    when (subTab) {
                        0 -> {
                            Text(
                                "موديلات Whisper المحلية (أوفلاين) — الموصى به لجهازك: ${state.recommendedModel.id.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.GoldHighlight
                            )
                            WhisperModelSpec.entries.forEach { spec ->
                                val isReady = state.downloadedModels.contains(spec)
                                val isSel = state.settings.selectedWhisperModel == spec
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSel) StudioColors.PurpleDeep.copy(alpha = 0.5f) else Color(0xFF1A1A28))
                                        .clickable { if (isReady) viewModel.updateSettings { it.copy(selectedWhisperModel = spec) } }
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${spec.id.uppercase()} (${spec.sizeMb} MB)", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                        Text(spec.arabicName, color = StudioColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (isReady) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("محمّل وجاهز ✓", color = StudioColors.SuccessGreen, style = MaterialTheme.typography.labelSmall)
                                            IconButton(onClick = { viewModel.deleteWhisperModel(spec) }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = StudioColors.DangerRed, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    } else {
                                        Button(
                                            onClick = { viewModel.downloadWhisperModel(spec) },
                                            enabled = !state.isDownloadingModel,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.CyanMuted)
                                        ) {
                                            Text("تحميل", color = Color.Black, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }

                            if (state.isDownloadingModel) {
                                Text(state.modelDownloadLabel, color = StudioColors.CyanAccent, style = MaterialTheme.typography.labelSmall)
                                LinearProgressIndicator(
                                    progress = { state.modelDownloadProgress },
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(8.dp)),
                                    color = StudioColors.CyanAccent
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("ar" to "عربي / مصري", "auto" to "تلقائي", "en" to "English").forEach { (code, lbl) ->
                                    FilterChip(selected = selectedLang == code, onClick = { selectedLang = code }, label = { Text(lbl) })
                                }
                            }
                            GradientActionButton(
                                text = "توليد الكابشن التلقائي الآن (أوفلاين)",
                                icon = Icons.Default.Subtitles,
                                heightDp = 46,
                                enabled = !state.isProcessing,
                                onClick = { viewModel.runWhisperTranscription(state.settings.selectedWhisperModel, selectedLang) }
                            )
                        }

                        1 -> {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CaptionStylePreset.entries.forEach { preset ->
                                    val sel = capCfg.style == preset
                                    Column(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (sel) StudioColors.PurpleDeep else Color(0xFF1D1D2C))
                                            .border(1.dp, if (sel) StudioColors.GoldHighlight else Color.Transparent, RoundedCornerShape(12.dp))
                                            .clickable {
                                                viewModel.updateProject {
                                                    it.copy(captionConfig = capCfg.copy(style = preset, font = preset.defaultFont, animation = preset.defaultAnimation))
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(preset.arabicName, color = Color(preset.highlightColorHex), style = MaterialTheme.typography.labelLarge)
                                        Text(preset.defaultAnimation.arabicName, color = StudioColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CaptionFont.entries.forEach { f ->
                                    FilterChip(
                                        selected = capCfg.font == f,
                                        onClick = { viewModel.updateProject { it.copy(captionConfig = capCfg.copy(font = f)) } },
                                        label = { Text(f.arabicName) }
                                    )
                                }
                            }
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CaptionAnimation.entries.forEach { a ->
                                    FilterChip(
                                        selected = capCfg.animation == a,
                                        onClick = { viewModel.updateProject { it.copy(captionConfig = capCfg.copy(animation = a)) } },
                                        label = { Text(a.arabicName) }
                                    )
                                }
                            }
                            StudioSliderRow("حجم الخط", "${capCfg.fontSizeSp.toInt()} sp", capCfg.fontSizeSp, 16f..48f) { v ->
                                viewModel.updateProject { it.copy(captionConfig = capCfg.copy(fontSizeSp = v)) }
                            }
                        }

                        2 -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = newCueText,
                                    onValueChange = { newCueText = it },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    placeholder = { Text("أضف جملة كابشن...") }
                                )
                                Button(onClick = {
                                    if (newCueText.isNotBlank()) {
                                        val start = project.captions.lastOrNull()?.endMs ?: 0L
                                        val cue = CaptionCue(startMs = start, endMs = start + 2500L, text = newCueText.trim())
                                        viewModel.updateProject { it.copy(captions = it.captions + cue) }
                                        newCueText = ""
                                    }
                                }) { Icon(Icons.Default.Add, contentDescription = "إضافة") }
                            }
                            if (project.captions.isNotEmpty()) {
                                OutlinedButton(onClick = { viewModel.exportSubtitlesNow() }, modifier = Modifier.fillMaxWidth()) {
                                    Text("تصدير ملفات SRT / ASS / TXT / JSON", color = StudioColors.CyanAccent)
                                }
                            }
                            project.captions.forEachIndexed { idx, cue ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF1A1A28))
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        formatDurationArabic(cue.startMs),
                                        color = StudioColors.GoldHighlight,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.clickable { onSeekTo(cue.startMs) }.padding(end = 8.dp)
                                    )
                                    OutlinedTextField(
                                        value = cue.text,
                                        onValueChange = { txt ->
                                            viewModel.updateProject { p ->
                                                val list = p.captions.toMutableList()
                                                list[idx] = cue.copy(text = txt, words = emptyList())
                                                p.copy(captions = list)
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                    IconButton(onClick = {
                                        viewModel.updateProject { p -> p.copy(captions = p.captions.filterNot { it.id == cue.id }) }
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف", tint = StudioColors.DangerRed)
                                    }
                                }
                            }
                        }
                    }
                }

                CapCutToolTab.MOTION -> {
                    var mgTitle by remember { mutableStateOf("أقوى فيديو النهاردة!") }
                    OutlinedTextField(
                        value = mgTitle,
                        onValueChange = { mgTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("نص العنصر / العنوان المتحرك") }
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MotionGraphicType.entries.forEach { type ->
                            AssistChip(
                                onClick = {
                                    val item = MotionGraphicItem(type = type, title = mgTitle.ifBlank { type.arabicName }, startMs = 0L, endMs = 5000L, enabled = true)
                                    viewModel.updateProject { it.copy(motionGraphics = it.motionGraphics + item) }
                                },
                                label = { Text("+ ${type.arabicName}") }
                            )
                        }
                    }
                    project.motionGraphics.forEachIndexed { idx, mg ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF1A1A28)).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(mg.type.arabicName, color = StudioColors.CyanAccent, style = MaterialTheme.typography.labelLarge)
                                Text(mg.title, color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                            Switch(checked = mg.enabled, onCheckedChange = { c ->
                                viewModel.updateProject { p ->
                                    val copy = p.motionGraphics.toMutableList()
                                    copy[idx] = mg.copy(enabled = c)
                                    p.copy(motionGraphics = copy)
                                }
                            })
                            IconButton(onClick = {
                                viewModel.updateProject { p -> p.copy(motionGraphics = p.motionGraphics.filterNot { it.id == mg.id }) }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = StudioColors.DangerRed)
                            }
                        }
                    }
                }

                CapCutToolTab.FILTERS -> {
                    val grade = project.colorGrade
                    val presets = listOf(
                        ColorGradeConfig("قياسي محسّن", 0.04f, 0.10f, 0.12f, 0.05f, 0.15f),
                        ColorGradeConfig("سينمائي داكن", -0.05f, 0.24f, 0.08f, -0.08f, 0.45f),
                        ColorGradeConfig("ريلز مشرق", 0.10f, 0.14f, 0.28f, 0.10f, 0.05f),
                        ColorGradeConfig("ذهبي فاخر", 0.02f, 0.18f, 0.16f, 0.22f, 0.25f),
                        ColorGradeConfig("نيون بارد", 0.0f, 0.20f, 0.30f, -0.18f, 0.30f)
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEach { p ->
                            FilterChip(
                                selected = grade.presetName == p.presetName,
                                onClick = { viewModel.updateProject { it.copy(colorGrade = p) } },
                                label = { Text(p.presetName) }
                            )
                        }
                    }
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
                    HorizontalDivider(color = StudioColors.BorderSubtle)
                    OutlinedButton(onClick = onPickRefVideo, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Style, contentDescription = null, tint = StudioColors.CyanAccent)
                        Spacer(Modifier.width(6.dp))
                        Text("نسخ ستايل من فيديو مرجعي (Style Match)", color = StudioColors.CyanAccent)
                    }
                    project.referenceStyle?.let { ref ->
                        Button(onClick = { viewModel.applyReferenceStyleToProject() }, modifier = Modifier.fillMaxWidth()) {
                            Text("تطبيق ستايل: ${ref.sourceVideoName}")
                        }
                    }
                }

                CapCutToolTab.RATIO -> {
                    val expCfg = project.exportConfig
                    Text("مقاس الفيديو (Aspect Ratio)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AspectRatioOption.entries.forEach { ar ->
                            FilterChip(
                                selected = expCfg.aspectRatio == ar,
                                onClick = { viewModel.updateProject { it.copy(exportConfig = expCfg.copy(aspectRatio = ar)) } },
                                label = { Text("${ar.ratioLabel} ${ar.arabicName}") }
                            )
                        }
                    }
                    Text("جودة التصدير", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportResolution.entries.forEach { res ->
                            FilterChip(
                                selected = expCfg.resolution == res,
                                onClick = { viewModel.updateProject { it.copy(exportConfig = expCfg.copy(resolution = res)) } },
                                label = { Text(res.label) }
                            )
                        }
                    }
                }

                CapCutToolTab.NONE -> {}
            }
        }
    }
}
