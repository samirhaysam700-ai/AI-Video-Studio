package com.samir.aivideostudio.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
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
import com.samir.aivideostudio.model.VideoProject
import com.samir.aivideostudio.ui.theme.StudioColors
import com.samir.aivideostudio.video.CaptionAndMotionRenderer
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = StudioColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.CyanAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "رجوع",
                        tint = StudioColors.TextPrimary
                    )
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = StudioColors.DeepBlack
        )
    )
}

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    borderColor: Color = StudioColors.BorderSubtle,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(StudioColors.CardDark)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .padding(16.dp),
        content = content
    )
}

@Composable
fun GradientActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    heightDp: Int = 56
) {
    val brush = if (enabled) StudioColors.PrimaryGradient else Brush.horizontalGradient(
        listOf(Color(0xFF2B2B3C), Color(0xFF2B2B3C))
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StudioSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = StudioColors.TextPrimary)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = StudioColors.TextSecondary)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = StudioColors.PurplePrimary,
                uncheckedTrackColor = StudioColors.CardElevated
            )
        )
    }
}

@Composable
fun StudioSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = StudioColors.TextPrimary)
            Text(valueLabel, style = MaterialTheme.typography.labelLarge, color = StudioColors.CyanAccent)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = StudioColors.CyanAccent,
                activeTrackColor = StudioColors.PurplePrimary,
                inactiveTrackColor = StudioColors.CardElevated
            )
        )
    }
}

@Composable
fun OnlineOfflineBadge(isOnline: Boolean) {
    val bg = if (isOnline) Color(0xFF162B4D) else Color(0xFF0E3A2F)
    val fg = if (isOnline) StudioColors.CyanAccent else StudioColors.SuccessGreen
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isOnline) Icons.Default.Cloud else Icons.Default.CloudOff,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = if (isOnline) "متصل بالإنترنت (Online)" else "بدون إنترنت (Offline)",
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}

@Composable
fun ProcessingBanner(isProcessing: Boolean, progress: Float, status: String) {
    if (!isProcessing) return
    StudioCard(
        borderColor = StudioColors.CyanAccent,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = status.ifBlank { "جاري المعالجة..." },
            style = MaterialTheme.typography.titleMedium,
            color = StudioColors.CyanAccent
        )
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
            color = StudioColors.CyanAccent,
            trackColor = StudioColors.CardElevated
        )
    }
}

@Composable
fun LiveVideoPreviewPlayer(
    videoPath: String,
    project: VideoProject,
    modifier: Modifier = Modifier,
    enableOverlay: Boolean = true,
    allowDragCaption: Boolean = false,
    onCaptionPositionChanged: ((Float, Float) -> Unit)? = null
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(project.video.durationMs.coerceAtLeast(1000L)) }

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
            currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0) durationMs = exoPlayer.duration
            delay(50L)
        }
    }

    val renderer = remember(project.captionConfig, project.captions, project.motionGraphics, project.autoEdit.addMotionGraphics) {
        CaptionAndMotionRenderer(context, project, 540, 960)
    }
    DisposableEffect(renderer) {
        onDispose { renderer.release() }
    }

    var overlayBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(currentPositionMs, renderer, enableOverlay) {
        if (enableOverlay) {
            overlayBitmap = renderer.renderFrame(currentPositionMs, durationMs)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black)
                .border(1.dp, StudioColors.BorderSubtle, RoundedCornerShape(20.dp))
                .then(
                    if (allowDragCaption && onCaptionPositionChanged != null) {
                        Modifier.pointerInput(project.captionConfig.positionX, project.captionConfig.positionY) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val nx = (project.captionConfig.positionX + dragAmount.x / size.width.toFloat()).coerceIn(0.15f, 0.85f)
                                val ny = (project.captionConfig.positionY + dragAmount.y / size.height.toFloat()).coerceIn(0.15f, 0.88f)
                                onCaptionPositionChanged(nx, ny)
                            }
                        }
                    } else Modifier
                )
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
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "اختار فيديو من المعرض للمعاينة المباشرة",
                        style = MaterialTheme.typography.bodyLarge,
                        color = StudioColors.TextSecondary
                    )
                }
            }

            if (enableOverlay && overlayBitmap != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bmp = overlayBitmap ?: return@Canvas
                    drawImage(
                        image = bmp.asImageBitmap(),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(size.width.toInt(), size.height.toInt())
                    )
                }
            }

            if (allowDragCaption) {
                Text(
                    text = "اسحب الكابشن بأصبعك لتغيير مكانه",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.GoldHighlight,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            IconButton(
                onClick = {
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(StudioColors.PurplePrimary.copy(alpha = 0.85f))
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "إيقاف" else "تشغيل",
                    tint = Color.White
                )
            }
        }

        if (videoPath.isNotBlank() && durationMs > 0) {
            Slider(
                value = (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                onValueChange = { frac -> exoPlayer.seekTo((frac * durationMs).toLong()) },
                colors = SliderDefaults.colors(
                    thumbColor = StudioColors.CyanAccent,
                    activeTrackColor = StudioColors.PurplePrimary
                )
            )
        }
    }
}

fun formatDurationArabic(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format("%02d:%02d", mins, secs)
}
