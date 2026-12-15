package com.shortsmaker.app.ui.editor.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.shortsmaker.app.domain.model.SceneItem
import com.shortsmaker.app.ui.theme.ElectricCyan
import com.shortsmaker.app.ui.theme.ShortsCrimson
import com.shortsmaker.app.ui.theme.StudioSurface
import com.shortsmaker.app.ui.theme.StudioSurfaceVariant
import com.shortsmaker.app.ui.theme.WarmGold
import java.util.Locale

/**
 * Interactive horizontal timeline supporting long-press drag-and-drop reordering
 * as well as one-tap move, duplicate, delete, and add scene controls.
 */
@Composable
fun TimelineSceneStrip(
    scenes: List<SceneItem>,
    selectedSceneId: String?,
    isDirectMode: Boolean,
    onSelectScene: (String) -> Unit,
    onMoveScene: (fromIndex: Int, toIndex: Int) -> Unit,
    onDuplicateScene: (String) -> Unit,
    onDeleteScene: (String) -> Unit,
    onAddMediaClick: () -> Unit,
    onAddAiSceneClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentScenes by rememberUpdatedState(scenes)
    val currentOnMove by rememberUpdatedState(onMoveScene)

    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Timeline header + quick actions for selected scene
        val selectedIndex = scenes.indexOfFirst { it.id == selectedSceneId }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "타임라인 (${scenes.size}씬 · 길게 눌러 순서 변경)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (selectedIndex in scenes.indices) {
                val scene = scenes[selectedIndex]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onMoveScene(selectedIndex, (selectedIndex - 1).coerceAtLeast(0)) },
                        enabled = selectedIndex > 0,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "앞으로 이동", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { onMoveScene(selectedIndex, (selectedIndex + 1).coerceAtMost(scenes.lastIndex)) },
                        enabled = selectedIndex < scenes.lastIndex,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "뒤로 이동", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { onDuplicateScene(scene.id) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "씬 복제", modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = { onDeleteScene(scene.id) },
                        enabled = scenes.size > 1,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "씬 삭제", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(scenes, key = { _, item -> item.id }) { index, scene ->
                val isSelected = scene.id == selectedSceneId
                val isDragging = draggingIndex == index

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StudioSurface,
                    border = BorderStroke(
                        width = if (isSelected || isDragging) 2.dp else 1.dp,
                        color = when {
                            isDragging -> ElectricCyan
                            isSelected -> ShortsCrimson
                            else -> MaterialTheme.colorScheme.outline
                        }
                    ),
                    modifier = Modifier
                        .width(108.dp)
                        .height(104.dp)
                        .zIndex(if (isDragging) 10f else 0f)
                        .graphicsLayer {
                            translationX = if (isDragging) dragOffsetX else 0f
                            scaleX = if (isDragging) 1.06f else 1f
                            scaleY = if (isDragging) 1.06f else 1f
                        }
                        .pointerInput(scene.id) {
                            val swapThresholdPx = 220f
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    val liveIdx = currentScenes.indexOfFirst { it.id == scene.id }
                                    draggingIndex = liveIdx
                                    dragOffsetX = 0f
                                    onSelectScene(scene.id)
                                },
                                onDragEnd = {
                                    draggingIndex = -1
                                    dragOffsetX = 0f
                                },
                                onDragCancel = {
                                    draggingIndex = -1
                                    dragOffsetX = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetX += dragAmount.x
                                    val currentIdx = draggingIndex
                                    if (currentIdx >= 0) {
                                        if (dragOffsetX > swapThresholdPx && currentIdx < currentScenes.lastIndex) {
                                            currentOnMove(currentIdx, currentIdx + 1)
                                            draggingIndex = currentIdx + 1
                                            dragOffsetX -= swapThresholdPx
                                        } else if (dragOffsetX < -swapThresholdPx && currentIdx > 0) {
                                            currentOnMove(currentIdx, currentIdx - 1)
                                            draggingIndex = currentIdx - 1
                                            dragOffsetX += swapThresholdPx
                                        }
                                    }
                                }
                            )
                        }
                        .clickable { onSelectScene(scene.id) }
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (scene.mediaUri.isNotBlank()) {
                            AsyncImage(
                                model = scene.mediaUri,
                                contentDescription = scene.subtitleText,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Dark gradient overlay for legibility
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.42f))
                        )

                        // Top badges
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) ShortsCrimson else Color.Black.copy(alpha = 0.7f))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.7f))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                val speedTag = if (!scene.isImage && scene.playbackSpeed != 1.0f) {
                                    " ${scene.playbackSpeed}x"
                                } else {
                                    ""
                                }
                                val aiPrefix = if (scene.isAiGeneratedMedia) "AI " else ""
                                Text(
                                    text = String.format(Locale.US, "%s%.1fs%s", aiPrefix, scene.effectiveDurationMs / 1000f, speedTag),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (scene.isAiGeneratedMedia) WarmGold else ElectricCyan
                                )
                            }
                        }

                        // Bottom subtitle or effect preview
                        val bottomLabel = scene.subtitleText.ifBlank {
                            val typeText = if (scene.isImage) "이미지" else "영상"
                            if (scene.visualFilter.name != "NONE") "$typeText · ${scene.visualFilter.label}" else typeText
                        }
                        Text(
                            text = bottomLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                        )
                    }
                }
            }

            // Add Local Media Scene Button
            item(key = "add_media") {
                Surface(
                    onClick = onAddMediaClick,
                    shape = RoundedCornerShape(14.dp),
                    color = StudioSurfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .width(80.dp)
                        .height(104.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = ElectricCyan)
                        Spacer(Modifier.height(4.dp))
                        Text(if (isDirectMode) "클립 추가" else "미디어 추가", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }

            // Add AI Scene Button (available in both Direct Edit and AI mode)
            item(key = "add_ai") {
                Surface(
                    onClick = onAddAiSceneClick,
                    shape = RoundedCornerShape(14.dp),
                    color = StudioSurfaceVariant,
                    border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .width(86.dp)
                        .height(104.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = WarmGold)
                        Spacer(Modifier.height(4.dp))
                        Text("AI 장면 추가", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
        }
    }
}
