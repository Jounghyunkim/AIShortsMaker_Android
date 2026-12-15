package com.shortsmaker.app.ui.editor.components

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Comment
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.shortsmaker.app.domain.model.MotionEffect
import com.shortsmaker.app.domain.model.SceneItem
import com.shortsmaker.app.domain.model.ShortsProject
import com.shortsmaker.app.domain.model.SubtitleFontStyle
import com.shortsmaker.app.domain.model.SubtitlePosition
import com.shortsmaker.app.domain.model.SubtitleStyle
import com.shortsmaker.app.domain.model.VisualFilter
import com.shortsmaker.app.media.VisualFilterEffects
import com.shortsmaker.app.ui.theme.ElectricCyan
import com.shortsmaker.app.ui.theme.ShortsCrimson
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Fullscreen 9:16 YouTube Shorts preview overlay rendered directly inside the Activity's
 * edge-to-edge window so system bars & navigation bar insets are respected accurately with
 * zero bottom clipping on any screen ratio.
 */
@OptIn(UnstableApi::class)
@Composable
fun FullscreenPreviewDialog(
    project: ShortsProject,
    initialSceneIndex: Int,
    onSpeakSceneTts: (SceneItem) -> Unit,
    onStopTts: () -> Unit,
    onDismiss: (lastSceneId: String?) -> Unit
) {
    if (project.scenes.isEmpty()) {
        onDismiss(null)
        return
    }

    val context = LocalContext.current
    var currentIndex by remember {
        mutableIntStateOf(initialSceneIndex.coerceIn(0, project.scenes.lastIndex))
    }
    val currentScene = project.scenes.getOrElse(currentIndex) { project.scenes.first() }

    var isPlaying by remember { mutableStateOf(true) }
    var showControls by remember { mutableStateOf(true) }
    var showShortsGuide by remember { mutableStateOf(false) }
    var sceneElapsedMs by remember(currentScene.id) { mutableLongStateOf(0L) }
    var motionProgress by remember(currentScene.id) { mutableFloatStateOf(0f) }

    BackHandler {
        onStopTts()
        onDismiss(currentScene.id)
    }

    val videoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }
    val bgmPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onStopTts()
            videoPlayer.release()
            bgmPlayer.release()
        }
    }

    // Prepare looping BGM
    LaunchedEffect(project.bgmUri, project.bgmVolume) {
        bgmPlayer.volume = project.bgmVolume.coerceIn(0f, 1f)
        val uriStr = project.bgmUri
        if (uriStr.isNullOrBlank()) {
            bgmPlayer.stop()
            bgmPlayer.clearMediaItems()
        } else {
            bgmPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(uriStr)))
            bgmPlayer.prepare()
        }
    }

    LaunchedEffect(isPlaying, project.bgmUri) {
        if (isPlaying && !project.bgmUri.isNullOrBlank()) {
            bgmPlayer.play()
        } else {
            bgmPlayer.pause()
        }
    }

    // Sync video clip ExoPlayer & optional TTS on scene change
    LaunchedEffect(
        currentScene.id,
        currentScene.mediaUri,
        currentScene.startMs,
        currentScene.durationMs,
        currentScene.playbackSpeed,
        currentScene.visualFilter,
        project.originalAudioVolume
    ) {
        videoPlayer.volume = project.originalAudioVolume.coerceIn(0f, 1f)
        if (!currentScene.isImage && currentScene.mediaUri.isNotBlank()) {
            videoPlayer.setPlaybackSpeed(currentScene.playbackSpeed.coerceIn(0.5f, 2.0f))
            runCatching {
                videoPlayer.setVideoEffects(VisualFilterEffects.toMedia3Effects(currentScene.visualFilter))
            }
            val clippedItem = MediaItem.Builder()
                .setUri(Uri.parse(currentScene.mediaUri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(currentScene.startMs.coerceAtLeast(0L))
                        .setEndPositionMs(currentScene.endMs.coerceAtLeast(currentScene.startMs + 500L))
                        .build()
                )
                .build()
            videoPlayer.setMediaItem(clippedItem)
            videoPlayer.prepare()
            videoPlayer.playWhenReady = isPlaying
        } else {
            videoPlayer.pause()
            videoPlayer.clearMediaItems()
        }
    }

    LaunchedEffect(isPlaying, currentScene.id, project.enableTts) {
        if (!currentScene.isImage) {
            videoPlayer.playWhenReady = isPlaying
        }
        if (isPlaying && project.enableTts) {
            onSpeakSceneTts(currentScene)
        } else if (!isPlaying) {
            onStopTts()
        }
    }

    // Auto-hide controls after 3 seconds of playback
    LaunchedEffect(showControls, isPlaying) {
        if (showControls && isPlaying) {
            delay(3_000L)
            showControls = false
        }
    }

    // Smooth 60fps playback timer across all scenes (loops cleanly at end)
    LaunchedEffect(isPlaying, currentScene.id, currentScene.effectiveDurationMs, project.scenes.size) {
        if (!isPlaying) return@LaunchedEffect
        val sceneDuration = currentScene.effectiveDurationMs
        val tickMs = 16L
        while (isPlaying) {
            delay(tickMs)
            sceneElapsedMs = (sceneElapsedMs + tickMs).coerceAtMost(sceneDuration)
            motionProgress = (sceneElapsedMs.toFloat() / sceneDuration.toFloat()).coerceIn(0f, 1f)
            if (sceneElapsedMs >= sceneDuration) {
                val nextIndex = currentIndex + 1
                if (nextIndex < project.scenes.size) {
                    sceneElapsedMs = 0L
                    motionProgress = 0f
                    currentIndex = nextIndex
                } else {
                    sceneElapsedMs = 0L
                    motionProgress = 0f
                    currentIndex = 0
                }
                break
            }
        }
    }

    val totalDurationMs = project.totalDurationMs.coerceAtLeast(1L)
    val priorMs = project.scenes.take(currentIndex).sumOf { it.effectiveDurationMs }
    val globalElapsedMs = (priorMs + sceneElapsedMs).coerceAtMost(totalDurationMs)
    val globalProgress = (globalElapsedMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                showControls = !showControls
            },
        contentAlignment = Alignment.Center
    ) {
        // Fit the exact 9:16 stage completely inside the safe visible area (never clipped by
        // status bar or navigation bar, and never vertically/horizontally cut off).
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            val targetRatio = 9f / 16f
            val containerRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else targetRatio
            val stageModifier = if (containerRatio > targetRatio) {
                Modifier
                    .fillMaxHeight()
                    .aspectRatio(targetRatio)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(targetRatio)
            }

            Box(
                modifier = stageModifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black)
            ) {
                val eased = motionProgress * motionProgress * (3f - 2f * motionProgress)
                val (scale, txRatio, tyRatio) = computeFullscreenMotion(currentScene.effectType, eased)

                if (currentScene.isImage && currentScene.mediaUri.isNotBlank()) {
                    AsyncImage(
                        model = currentScene.mediaUri,
                        contentDescription = currentScene.subtitleText,
                        contentScale = ContentScale.Crop,
                        colorFilter = VisualFilterEffects.toComposeColorFilter(currentScene.visualFilter),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = size.width * txRatio
                                translationY = size.height * tyRatio
                            }
                    )
                } else if (!currentScene.isImage && currentScene.mediaUri.isNotBlank()) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = videoPlayer
                                useController = false
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        update = { view ->
                            if (view.player !== videoPlayer) {
                                view.player = videoPlayer
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                    )
                }

                // Real-scale Subtitle Overlay (aligned to exact 9:16 video frame)
                if (currentScene.subtitleText.isNotBlank()) {
                    val alignment = when (currentScene.subtitleStyle.position) {
                        SubtitlePosition.TOP -> Alignment.TopCenter
                        SubtitlePosition.CENTER -> Alignment.Center
                        SubtitlePosition.BOTTOM -> Alignment.BottomCenter
                    }
                    val topPad = if (currentScene.subtitleStyle.position == SubtitlePosition.TOP) 72.dp else 0.dp
                    val bottomPad = if (currentScene.subtitleStyle.position == SubtitlePosition.BOTTOM) 112.dp else 0.dp

                    Box(
                        modifier = Modifier
                            .align(alignment)
                            .padding(horizontal = 24.dp)
                            .padding(top = topPad, bottom = bottomPad)
                    ) {
                        FullscreenSubtitleBadge(
                            text = currentScene.subtitleText,
                            style = currentScene.subtitleStyle
                        )
                    }
                }

                // Optional YouTube Shorts Safe-Area Ghost Overlay (anchored to the 9:16 video)
                if (showShortsGuide) {
                    YouTubeShortsSafeZoneOverlay(
                        title = project.title,
                        hashtags = project.hashtags,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Center Play Indicator when paused
        AnimatedVisibility(
            visible = !isPlaying,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .clip(CircleShape)
                    .background(ShortsCrimson.copy(alpha = 0.88f))
                    .clickable { isPlaying = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "재생",
                    tint = Color.White,
                    modifier = Modifier.size(46.dp)
                )
            }
        }

        // Top & Bottom HUD Controls (properly inset for status bar & navigation bar)
        AnimatedVisibility(
            visible = showControls || !isPlaying,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Gradient Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent)
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = project.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaParts = buildList {
                            add("클립 ${currentIndex + 1}/${project.scenes.size}")
                            if (currentScene.visualFilter != VisualFilter.NONE) {
                                add(currentScene.visualFilter.label)
                            }
                            if (!currentScene.isImage && currentScene.playbackSpeed != 1.0f) {
                                add("${currentScene.playbackSpeed}x")
                            }
                            if (currentScene.effectType != MotionEffect.NONE) {
                                add(currentScene.effectType.label)
                            }
                        }
                        Text(
                            text = metaParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }

                    // Toggle YouTube Shorts UI guide
                    Surface(
                        onClick = { showShortsGuide = !showShortsGuide },
                        shape = RoundedCornerShape(999.dp),
                        color = if (showShortsGuide) ShortsCrimson.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (showShortsGuide) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = "쇼츠 UI 가이드",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "UI 가이드",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(Modifier.width(6.dp))

                    IconButton(
                        onClick = {
                            onStopTts()
                            onDismiss(currentScene.id)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FullscreenExit,
                            contentDescription = "전체화면 종료",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // Bottom Gradient Control Bar (guaranteed completely above navigation bar)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Segmented scene indicator bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        project.scenes.forEachIndexed { idx, scene ->
                            val weight = (scene.effectiveDurationMs.toFloat() / totalDurationMs.toFloat())
                                .coerceAtLeast(0.04f)
                            val segmentProgress = when {
                                idx < currentIndex -> 1f
                                idx > currentIndex -> 0f
                                else -> (sceneElapsedMs.toFloat() / scene.effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
                            }
                            LinearProgressIndicator(
                                progress = { segmentProgress },
                                modifier = Modifier
                                    .weight(weight)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        sceneElapsedMs = 0L
                                        motionProgress = 0f
                                        currentIndex = idx
                                    },
                                color = ShortsCrimson,
                                trackColor = Color.White.copy(alpha = 0.28f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${formatFullSeconds(globalElapsedMs)} / ${formatFullSeconds(totalDurationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    sceneElapsedMs = 0L
                                    motionProgress = 0f
                                    currentIndex = 0
                                    isPlaying = true
                                }
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = "처음부터", tint = Color.White)
                            }

                            IconButton(
                                onClick = {
                                    sceneElapsedMs = 0L
                                    motionProgress = 0f
                                    currentIndex = (currentIndex - 1).coerceAtLeast(0)
                                },
                                enabled = currentIndex > 0
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "이전 클립", tint = Color.White)
                            }

                            IconButton(
                                onClick = { isPlaying = !isPlaying },
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(ShortsCrimson)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "일시정지" else "재생",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    sceneElapsedMs = 0L
                                    motionProgress = 0f
                                    currentIndex = (currentIndex + 1).coerceAtMost(project.scenes.lastIndex)
                                },
                                enabled = currentIndex < project.scenes.lastIndex
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "다음 클립", tint = Color.White)
                            }
                        }

                        Text(
                            text = "9:16",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }

                    LinearProgressIndicator(
                        progress = { globalProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = Color.White.copy(alpha = 0.55f),
                        trackColor = Color.Transparent
                    )
                }
            }
        }
    }
}

@Composable
private fun FullscreenSubtitleBadge(
    text: String,
    style: SubtitleStyle
) {
    val fontFamily = when (style.fontStyle) {
        SubtitleFontStyle.BOLD_SANS -> FontFamily.SansSerif
        SubtitleFontStyle.SERIF -> FontFamily.Serif
        SubtitleFontStyle.MONOSPACE -> FontFamily.Monospace
        SubtitleFontStyle.IMPACT -> FontFamily.SansSerif
    }
    val realFontSize = (style.fontSizeSp * 0.92f).coerceIn(18f, 38f).sp

    val containerModifier = if (style.backgroundBox) {
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xA80C0E16))
            .padding(horizontal = 16.dp, vertical = 10.dp)
    } else {
        Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    }

    Box(modifier = containerModifier) {
        Text(
            text = text,
            textAlign = TextAlign.Center,
            style = TextStyle(
                color = Color(style.textColorHex),
                fontSize = realFontSize,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = fontFamily,
                lineHeight = (realFontSize.value * 1.24f).sp,
                shadow = Shadow(
                    color = Color(style.strokeColorHex),
                    offset = Offset(2.5f, 2.5f),
                    blurRadius = 5f
                )
            )
        )
    }
}

@Composable
private fun YouTubeShortsSafeZoneOverlay(
    title: String,
    hashtags: List<String>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .padding(bottom = 24.dp, end = 12.dp, start = 16.dp)
    ) {
        // Right-side Shorts action icons ghost
        Column(
            modifier = Modifier.align(Alignment.BottomEnd),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            listOf(
                Icons.Rounded.ThumbUp to "좋아요",
                Icons.AutoMirrored.Rounded.Comment to "댓글",
                Icons.Rounded.Share to "공유"
            ).forEach { (icon, label) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.55f)
                    )
                }
            }
        }

        // Bottom-left channel/title ghost
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(end = 68.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "@ShortsMaker",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.6f)
            )
            Text(
                text = title + if (hashtags.isNotEmpty()) " ${hashtags.take(2).joinToString(" ")}" else "",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.55f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun computeFullscreenMotion(effect: MotionEffect, eased: Float): Triple<Float, Float, Float> =
    when (effect) {
        MotionEffect.NONE -> Triple(1.0f, 0f, 0f)
        MotionEffect.ZOOM_IN -> Triple(1.0f + 0.16f * eased, 0f, 0f)
        MotionEffect.ZOOM_OUT -> Triple(1.16f - 0.16f * eased, 0f, 0f)
        MotionEffect.PAN_LEFT -> Triple(1.16f, 0.04f - 0.08f * eased, 0f)
        MotionEffect.PAN_RIGHT -> Triple(1.16f, -0.04f + 0.08f * eased, 0f)
        MotionEffect.KEN_BURNS -> Triple(1.05f + 0.15f * eased, -0.03f + 0.06f * eased, -0.02f + 0.04f * eased)
    }

private fun formatFullSeconds(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", min, sec)
}
