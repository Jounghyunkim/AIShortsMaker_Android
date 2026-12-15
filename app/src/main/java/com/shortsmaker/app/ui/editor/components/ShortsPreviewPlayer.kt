package com.shortsmaker.app.ui.editor.components

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.shortsmaker.app.media.VisualFilterEffects
import com.shortsmaker.app.ui.theme.ShortsCrimson
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * 9:16 Real-Time Shorts Preview Stage powered by Media3 ExoPlayer (for videos + BGM)
 * and GPU-accelerated Compose graphicsLayer animations (for images + live subtitle overlay).
 */
@OptIn(UnstableApi::class)
@Composable
fun ShortsPreviewPlayer(
    project: ShortsProject,
    selectedScene: SceneItem?,
    selectedSceneIndex: Int,
    isPlaying: Boolean,
    onPlayingChange: (Boolean) -> Unit,
    onSelectScene: (String) -> Unit,
    onFullscreenClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Video clip ExoPlayer
    val videoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }

    // Looping BGM ExoPlayer
    val bgmPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            videoPlayer.release()
            bgmPlayer.release()
        }
    }

    // Sync BGM track & volume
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

    // Sync video ExoPlayer when active scene changes
    LaunchedEffect(
        selectedScene?.id,
        selectedScene?.mediaUri,
        selectedScene?.startMs,
        selectedScene?.durationMs,
        selectedScene?.playbackSpeed,
        selectedScene?.visualFilter,
        project.originalAudioVolume
    ) {
        videoPlayer.volume = project.originalAudioVolume.coerceIn(0f, 1f)
        if (selectedScene != null && !selectedScene.isImage && selectedScene.mediaUri.isNotBlank()) {
            videoPlayer.setPlaybackSpeed(selectedScene.playbackSpeed.coerceIn(0.5f, 2.0f))
            runCatching {
                videoPlayer.setVideoEffects(VisualFilterEffects.toMedia3Effects(selectedScene.visualFilter))
            }
            val clippedItem = MediaItem.Builder()
                .setUri(Uri.parse(selectedScene.mediaUri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(selectedScene.startMs.coerceAtLeast(0L))
                        .setEndPositionMs(selectedScene.endMs.coerceAtLeast(selectedScene.startMs + 500L))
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

    LaunchedEffect(isPlaying, selectedScene?.id) {
        if (selectedScene != null && !selectedScene.isImage) {
            videoPlayer.playWhenReady = isPlaying
        }
    }

    // Sequential multi-scene timeline playback clock
    var sceneElapsedMs by remember(selectedScene?.id) { mutableLongStateOf(0L) }
    var motionProgress by remember(selectedScene?.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, selectedScene?.id, selectedScene?.effectiveDurationMs, project.scenes.size) {
        if (!isPlaying || selectedScene == null) return@LaunchedEffect
        val sceneDuration = selectedScene.effectiveDurationMs
        val tickMs = 33L
        while (isPlaying) {
            delay(tickMs)
            sceneElapsedMs = (sceneElapsedMs + tickMs).coerceAtMost(sceneDuration)
            motionProgress = (sceneElapsedMs.toFloat() / sceneDuration.toFloat()).coerceIn(0f, 1f)
            if (sceneElapsedMs >= sceneDuration) {
                val nextIndex = selectedSceneIndex + 1
                if (nextIndex < project.scenes.size) {
                    sceneElapsedMs = 0L
                    motionProgress = 0f
                    onSelectScene(project.scenes[nextIndex].id)
                } else {
                    sceneElapsedMs = 0L
                    motionProgress = 0f
                    onPlayingChange(false)
                    if (project.scenes.isNotEmpty()) {
                        onSelectScene(project.scenes.first().id)
                    }
                }
                break
            }
        }
    }

    val totalDurationMs = project.totalDurationMs.coerceAtLeast(1L)
    val priorMs = project.scenes.take(selectedSceneIndex).sumOf { it.effectiveDurationMs }
    val globalElapsedMs = (priorMs + sceneElapsedMs).coerceAtMost(totalDurationMs)
    val globalProgress = (globalElapsedMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 9:16 Preview Stage
        Box(
            modifier = Modifier
                .height(290.dp)
                .aspectRatio(9f / 16f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black)
                .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                .clickable { onPlayingChange(!isPlaying) }
        ) {
            if (selectedScene != null && selectedScene.mediaUri.isNotBlank()) {
                val eased = motionProgress * motionProgress * (3f - 2f * motionProgress)
                val (scale, txRatio, tyRatio) = computeMotionTransform(selectedScene.effectType, eased)

                if (selectedScene.isImage) {
                    AsyncImage(
                        model = selectedScene.mediaUri,
                        contentDescription = selectedScene.subtitleText,
                        contentScale = ContentScale.Crop,
                        colorFilter = VisualFilterEffects.toComposeColorFilter(selectedScene.visualFilter),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = size.width * txRatio
                                translationY = size.height * tyRatio
                            }
                    )
                } else {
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

                // Live Korean/CJK Subtitle Overlay Preview
                if (selectedScene.subtitleText.isNotBlank()) {
                    val alignment = when (selectedScene.subtitleStyle.position) {
                        SubtitlePosition.TOP -> Alignment.TopCenter
                        SubtitlePosition.CENTER -> Alignment.Center
                        SubtitlePosition.BOTTOM -> Alignment.BottomCenter
                    }
                    val topPad = if (selectedScene.subtitleStyle.position == SubtitlePosition.TOP) 34.dp else 0.dp
                    val bottomPad = if (selectedScene.subtitleStyle.position == SubtitlePosition.BOTTOM) 38.dp else 0.dp

                    Box(
                        modifier = Modifier
                            .align(alignment)
                            .padding(horizontal = 12.dp)
                            .padding(top = topPad, bottom = bottomPad)
                    ) {
                        LiveSubtitleBadge(
                            text = selectedScene.subtitleText,
                            style = selectedScene.subtitleStyle
                        )
                    }
                }
            }

            // Top scene badge
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.6f)
            ) {
                Text(
                    text = "씬 ${selectedSceneIndex + 1}/${project.scenes.size.coerceAtLeast(1)} · 9:16",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            // Top-right Fullscreen button directly on 9:16 preview
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable(onClick = onFullscreenClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fullscreen,
                    contentDescription = "전체화면 미리보기",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Center Play overlay when paused
            if (!isPlaying) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(ShortsCrimson.copy(alpha = 0.88f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "재생",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Compact Playback Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = {
                    val prev = (selectedSceneIndex - 1).coerceAtLeast(0)
                    project.scenes.getOrNull(prev)?.let {
                        sceneElapsedMs = 0L
                        onSelectScene(it.id)
                    }
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "이전 씬")
            }

            IconButton(
                onClick = { onPlayingChange(!isPlaying) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "일시정지" else "재생",
                    tint = ShortsCrimson
                )
            }

            IconButton(
                onClick = {
                    val next = (selectedSceneIndex + 1).coerceAtMost(project.scenes.lastIndex.coerceAtLeast(0))
                    project.scenes.getOrNull(next)?.let {
                        sceneElapsedMs = 0L
                        onSelectScene(it.id)
                    }
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "다음 씬")
            }

            LinearProgressIndicator(
                progress = { globalProgress },
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = ShortsCrimson,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Text(
                text = "${formatSeconds(globalElapsedMs)} / ${formatSeconds(totalDurationMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            IconButton(
                onClick = onFullscreenClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fullscreen,
                    contentDescription = "전체화면",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun LiveSubtitleBadge(
    text: String,
    style: com.shortsmaker.app.domain.model.SubtitleStyle
) {
    val fontFamily = when (style.fontStyle) {
        SubtitleFontStyle.BOLD_SANS -> FontFamily.SansSerif
        SubtitleFontStyle.SERIF -> FontFamily.Serif
        SubtitleFontStyle.MONOSPACE -> FontFamily.Monospace
        SubtitleFontStyle.IMPACT -> FontFamily.SansSerif
    }
    val previewFontSize = (style.fontSizeSp * 0.48f).coerceIn(10f, 18f).sp

    val containerModifier = if (style.backgroundBox) {
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xA80C0E16))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    } else {
        Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    }

    Box(modifier = containerModifier) {
        Text(
            text = text,
            textAlign = TextAlign.Center,
            style = TextStyle(
                color = Color(style.textColorHex),
                fontSize = previewFontSize,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = fontFamily,
                lineHeight = (previewFontSize.value * 1.25f).sp,
                shadow = Shadow(
                    color = Color(style.strokeColorHex),
                    offset = Offset(1.5f, 1.5f),
                    blurRadius = 3f
                )
            )
        )
    }
}

private fun computeMotionTransform(effect: MotionEffect, eased: Float): Triple<Float, Float, Float> =
    when (effect) {
        MotionEffect.NONE -> Triple(1.0f, 0f, 0f)
        MotionEffect.ZOOM_IN -> Triple(1.0f + 0.16f * eased, 0f, 0f)
        MotionEffect.ZOOM_OUT -> Triple(1.16f - 0.16f * eased, 0f, 0f)
        MotionEffect.PAN_LEFT -> Triple(1.16f, 0.04f - 0.08f * eased, 0f)
        MotionEffect.PAN_RIGHT -> Triple(1.16f, -0.04f + 0.08f * eased, 0f)
        MotionEffect.KEN_BURNS -> Triple(1.05f + 0.15f * eased, -0.03f + 0.06f * eased, -0.02f + 0.04f * eased)
    }

private fun formatSeconds(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", min, sec)
}
