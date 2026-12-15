package com.shortsmaker.app.ui.editor.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shortsmaker.app.domain.model.MotionEffect
import com.shortsmaker.app.domain.model.ProjectMode
import com.shortsmaker.app.domain.model.SceneItem
import com.shortsmaker.app.domain.model.ShortsProject
import com.shortsmaker.app.domain.model.SubtitleFontStyle
import com.shortsmaker.app.domain.model.SubtitlePosition
import com.shortsmaker.app.domain.model.SubtitleStyle
import com.shortsmaker.app.domain.model.VisualFilter
import com.shortsmaker.app.ui.theme.ElectricCyan
import com.shortsmaker.app.ui.theme.ShortsCrimson
import com.shortsmaker.app.ui.theme.StudioSurface
import com.shortsmaker.app.ui.theme.StudioSurfaceVariant
import com.shortsmaker.app.ui.theme.WarmGold
import java.util.Locale

private val SUBTITLE_COLOR_PRESETS = listOf(
    0xFFFFFFFFL, // White
    0xFFFFD166L, // Shorts Yellow
    0xFF00E5FFL, // Cyan
    0xFFFF5E7EL, // Pink/Crimson
    0xFF2EE59DL  // Mint
)

private val SPEED_PRESETS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SceneInspectorPanel(
    project: ShortsProject,
    scene: SceneItem,
    isRegeneratingVisual: Boolean,
    isTranslatingPrompt: Boolean,
    onUpdateScene: (SceneItem) -> Unit,
    onApplyStyleToAll: (SubtitleStyle) -> Unit,
    onApplyEffectsToAll: (MotionEffect, VisualFilter) -> Unit,
    onSplitSceneClick: () -> Unit,
    onResetTrimClick: () -> Unit,
    onReplaceMediaClick: () -> Unit,
    onRegenerateAiVisualClick: () -> Unit,
    onTranslatePromptToKoreanClick: () -> Unit,
    onPickBgmClick: () -> Unit,
    onClearBgmClick: () -> Unit,
    onBgmVolumeChange: (Float) -> Unit,
    onOriginalVolumeChange: (Float) -> Unit,
    onTtsEnabledChange: (Boolean) -> Unit,
    onTtsVolumeChange: (Float) -> Unit,
    onPreviewTtsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDirectMode = project.mode == ProjectMode.DIRECT_EDIT
    var selectedTab by remember(project.id) {
        mutableIntStateOf(if (isDirectMode) 1 else 0)
    }

    val tabs = listOf(
        "자막" to Icons.Rounded.Subtitles,
        "클립·효과" to Icons.Rounded.MovieFilter,
        "오디오" to Icons.AutoMirrored.Rounded.VolumeUp
    )

    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = StudioSurface,
                contentColor = ShortsCrimson
            ) {
                tabs.forEachIndexed { index, (label, icon) ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> SubtitleInspectorTab(
                        scene = scene,
                        onUpdateScene = onUpdateScene,
                        onApplyStyleToAll = onApplyStyleToAll
                    )

                    1 -> ClipAndEffectsInspectorTab(
                        scene = scene,
                        isDirectMode = isDirectMode,
                        isRegeneratingVisual = isRegeneratingVisual,
                        isTranslatingPrompt = isTranslatingPrompt,
                        onUpdateScene = onUpdateScene,
                        onApplyEffectsToAll = onApplyEffectsToAll,
                        onSplitSceneClick = onSplitSceneClick,
                        onResetTrimClick = onResetTrimClick,
                        onReplaceMediaClick = onReplaceMediaClick,
                        onRegenerateAiVisualClick = onRegenerateAiVisualClick,
                        onTranslatePromptToKoreanClick = onTranslatePromptToKoreanClick
                    )

                    2 -> AudioAndTtsInspectorTab(
                        project = project,
                        scene = scene,
                        onUpdateScene = onUpdateScene,
                        onPickBgmClick = onPickBgmClick,
                        onClearBgmClick = onClearBgmClick,
                        onBgmVolumeChange = onBgmVolumeChange,
                        onOriginalVolumeChange = onOriginalVolumeChange,
                        onTtsEnabledChange = onTtsEnabledChange,
                        onTtsVolumeChange = onTtsVolumeChange,
                        onPreviewTtsClick = onPreviewTtsClick
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SubtitleInspectorTab(
    scene: SceneItem,
    onUpdateScene: (SceneItem) -> Unit,
    onApplyStyleToAll: (SubtitleStyle) -> Unit
) {
    val style = scene.subtitleStyle

    OutlinedTextField(
        value = scene.subtitleText,
        onValueChange = { onUpdateScene(scene.copy(subtitleText = it)) },
        label = { Text("화면 자막 (순위·핵심 정보 줄바꿈 지원)") },
        maxLines = 5,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("자막 위치", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { onApplyStyleToAll(style) }) {
            Text("전체 클립에 스타일 적용", style = MaterialTheme.typography.labelSmall)
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SubtitlePosition.entries.forEach { pos ->
            FilterChip(
                selected = style.position == pos,
                onClick = { onUpdateScene(scene.copy(subtitleStyle = style.copy(position = pos))) },
                label = { Text(pos.label) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    Text("폰트 스타일", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(SubtitleFontStyle.entries) { font ->
            FilterChip(
                selected = style.fontStyle == font,
                onClick = { onUpdateScene(scene.copy(subtitleStyle = style.copy(fontStyle = font))) },
                label = { Text(font.label) }
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("자막 색상", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SUBTITLE_COLOR_PRESETS.forEach { hex ->
                val selected = style.textColorHex == hex
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) ShortsCrimson else Color.White.copy(alpha = 0.4f),
                            shape = CircleShape
                        )
                        .clickable {
                            onUpdateScene(scene.copy(subtitleStyle = style.copy(textColorHex = hex)))
                        }
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "자막 크기 (${style.fontSizeSp.toInt()}sp)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("배경 박스", style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.width(6.dp))
            Switch(
                checked = style.backgroundBox,
                onCheckedChange = {
                    onUpdateScene(scene.copy(subtitleStyle = style.copy(backgroundBox = it)))
                }
            )
        }
    }

    Slider(
        value = style.fontSizeSp,
        onValueChange = { onUpdateScene(scene.copy(subtitleStyle = style.copy(fontSizeSp = it))) },
        valueRange = 18f..40f
    )
}

@Composable
private fun ClipAndEffectsInspectorTab(
    scene: SceneItem,
    isDirectMode: Boolean,
    isRegeneratingVisual: Boolean,
    isTranslatingPrompt: Boolean,
    onUpdateScene: (SceneItem) -> Unit,
    onApplyEffectsToAll: (MotionEffect, VisualFilter) -> Unit,
    onSplitSceneClick: () -> Unit,
    onResetTrimClick: () -> Unit,
    onReplaceMediaClick: () -> Unit,
    onRegenerateAiVisualClick: () -> Unit,
    onTranslatePromptToKoreanClick: () -> Unit
) {
    if (scene.isImage) {
        // Image clip duration slider + quick duration buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("이미지 재생 길이", style = MaterialTheme.typography.labelMedium)
            Text(
                text = String.format(Locale.US, "%.1f초", scene.durationMs / 1000f),
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan
            )
        }
        Slider(
            value = scene.durationMs.toFloat().coerceIn(1_000f, 15_000f),
            onValueChange = { onUpdateScene(scene.copy(durationMs = it.toLong())) },
            valueRange = 1_000f..15_000f
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(2_000L, 3_000L, 4_000L, 5_000L).forEach { presetMs ->
                FilterChip(
                    selected = kotlin.math.abs(scene.durationMs - presetMs) < 250L,
                    onClick = { onUpdateScene(scene.copy(durationMs = presetMs)) },
                    label = { Text("${presetMs / 1000}초") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    } else {
        // Dual-thumb video trimmer + fine-tuning buttons + Split / Reset
        val maxSourceMs = scene.sourceDurationMs.coerceAtLeast(1_500L).toFloat()
        val startF = scene.startMs.toFloat().coerceIn(0f, (maxSourceMs - 500f).coerceAtLeast(0f))
        val endF = scene.endMs.toFloat().coerceIn(startF + 500f, maxSourceMs)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("영상 구간 트리밍", style = MaterialTheme.typography.labelMedium)
            Text(
                text = String.format(
                    Locale.US,
                    "%.1fs ~ %.1fs (출력 %.1f초)",
                    startF / 1000f,
                    endF / 1000f,
                    scene.effectiveDurationMs / 1000f
                ),
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan
            )
        }
        RangeSlider(
            value = startF..endF,
            onValueChange = { range ->
                val newStart = range.start.toLong().coerceAtLeast(0L)
                val newDuration = (range.endInclusive - range.start).toLong().coerceAtLeast(500L)
                onUpdateScene(scene.copy(startMs = newStart, durationMs = newDuration))
            },
            valueRange = 0f..maxSourceMs
        )

        // Fine +/- 0.5s trim nudge controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SmallNudgeButton(
                label = "시작 -0.5s",
                onClick = {
                    val newStart = (scene.startMs - 500L).coerceAtLeast(0L)
                    val newDur = (scene.endMs - newStart).coerceAtLeast(500L)
                    onUpdateScene(scene.copy(startMs = newStart, durationMs = newDur))
                },
                modifier = Modifier.weight(1f)
            )
            SmallNudgeButton(
                label = "시작 +0.5s",
                onClick = {
                    val newStart = (scene.startMs + 500L).coerceAtMost((scene.endMs - 500L).coerceAtLeast(0L))
                    val newDur = (scene.endMs - newStart).coerceAtLeast(500L)
                    onUpdateScene(scene.copy(startMs = newStart, durationMs = newDur))
                },
                modifier = Modifier.weight(1f)
            )
            SmallNudgeButton(
                label = "끝 -0.5s",
                onClick = {
                    val newDur = (scene.durationMs - 500L).coerceAtLeast(500L)
                    onUpdateScene(scene.copy(durationMs = newDur))
                },
                modifier = Modifier.weight(1f)
            )
            SmallNudgeButton(
                label = "끝 +0.5s",
                onClick = {
                    val maxDur = (scene.sourceDurationMs - scene.startMs).coerceAtLeast(500L)
                    val newDur = (scene.durationMs + 500L).coerceAtMost(maxDur)
                    onUpdateScene(scene.copy(durationMs = newDur))
                },
                modifier = Modifier.weight(1f)
            )
        }

        // Playback speed selector for video clips
        Text("재생 속도", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SPEED_PRESETS) { speed ->
                FilterChip(
                    selected = kotlin.math.abs(scene.playbackSpeed - speed) < 0.05f,
                    onClick = { onUpdateScene(scene.copy(playbackSpeed = speed)) },
                    label = { Text("${speed}x") }
                )
            }
        }
    }

    // Clip Split & Trim Reset Actions
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onSplitSceneClick,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("클립 절반 분할")
        }
        if (!scene.isImage) {
            OutlinedButton(
                onClick = onResetTrimClick,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("원본 길이 복원")
            }
        }
    }

    // Visual Filter & Camera Motion section with one-tap "Apply to all"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("색감 필터 효과", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { onApplyEffectsToAll(scene.effectType, scene.visualFilter) }) {
            Text("전체 클립에 효과 적용", style = MaterialTheme.typography.labelSmall)
        }
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(VisualFilter.entries) { filter ->
            FilterChip(
                selected = scene.visualFilter == filter,
                onClick = { onUpdateScene(scene.copy(visualFilter = filter)) },
                label = { Text(filter.label) }
            )
        }
    }

    Text("카메라 모션 효과", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(MotionEffect.entries) { effect ->
            FilterChip(
                selected = scene.effectType == effect,
                onClick = { onUpdateScene(scene.copy(effectType = effect)) },
                label = { Text(effect.label) }
            )
        }
    }

    // Show AI prompt & regeneration for AI projects OR any AI-inserted clip inside Direct Edit
    val showAiVisualControls = !isDirectMode || scene.isAiGeneratedMedia
    if (showAiVisualControls) {
        var showKoreanPrompt by remember(scene.id) { mutableStateOf(false) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (showKoreanPrompt) "AI 비주얼 프롬프트 (한글)" else "AI 비주얼 프롬프트 (영문)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showKoreanPrompt) {
                    TextButton(
                        onClick = onTranslatePromptToKoreanClick,
                        enabled = !isTranslatingPrompt,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        if (isTranslatingPrompt) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Text("재번역", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                FilterChip(
                    selected = showKoreanPrompt,
                    onClick = {
                        val nextKo = !showKoreanPrompt
                        showKoreanPrompt = nextKo
                        if (nextKo && scene.imagePromptKo.isBlank()) {
                            onTranslatePromptToKoreanClick()
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (showKoreanPrompt) "영문 보기" else "한글로 보기",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }
        }

        if (showKoreanPrompt) {
            OutlinedTextField(
                value = scene.imagePromptKo,
                onValueChange = { newKo ->
                    onUpdateScene(scene.copy(imagePromptKo = newKo, imagePrompt = newKo))
                },
                label = { Text("한글 이미지 프롬프트 (수정 시 이 내용으로 재생성)") },
                minLines = 2,
                maxLines = 4,
                enabled = !isTranslatingPrompt,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        } else {
            OutlinedTextField(
                value = scene.imagePrompt,
                onValueChange = { onUpdateScene(scene.copy(imagePrompt = it)) },
                label = { Text("영문 AI 비주얼 프롬프트 (9:16 이미지 생성)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = onReplaceMediaClick,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (!showAiVisualControls) "다른 영상·사진으로 교체" else "갤러리 교체")
        }

        if (showAiVisualControls) {
            OutlinedButton(
                onClick = onRegenerateAiVisualClick,
                enabled = !isRegeneratingVisual,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isRegeneratingVisual) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = WarmGold, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text("AI 이미지 재생성")
            }
        }
    }
}

@Composable
private fun SmallNudgeButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(34.dp),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun AudioAndTtsInspectorTab(
    project: ShortsProject,
    scene: SceneItem,
    onUpdateScene: (SceneItem) -> Unit,
    onPickBgmClick: () -> Unit,
    onClearBgmClick: () -> Unit,
    onBgmVolumeChange: (Float) -> Unit,
    onOriginalVolumeChange: (Float) -> Unit,
    onTtsEnabledChange: (Boolean) -> Unit,
    onTtsVolumeChange: (Float) -> Unit,
    onPreviewTtsClick: () -> Unit
) {
    // 1. Original audio & BGM first (most used in direct edit!)
    Surface(
        color = StudioSurfaceVariant,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = WarmGold, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = project.bgmTitle ?: "배경음악(BGM) 없음",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onPickBgmClick) {
                Text(if (project.bgmUri == null) "선택" else "변경")
            }
            if (project.bgmUri != null) {
                IconButton(onClick = onClearBgmClick, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "BGM 삭제", modifier = Modifier.size(16.dp))
                }
            }
        }
    }

    VolumeSliderRow(
        label = "원본 영상 오디오 볼륨",
        value = project.originalAudioVolume,
        onValueChange = onOriginalVolumeChange
    )

    VolumeSliderRow(
        label = "BGM 볼륨",
        value = project.bgmVolume,
        onValueChange = onBgmVolumeChange
    )

    // 2. Optional TTS Narration Controls
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("음성 내레이션 (TTS)", style = MaterialTheme.typography.titleMedium)
        }
        Switch(checked = project.enableTts, onCheckedChange = onTtsEnabledChange)
    }

    if (project.enableTts) {
        OutlinedTextField(
            value = scene.narrationText,
            onValueChange = { onUpdateScene(scene.copy(narrationText = it)) },
            label = { Text("현재 클립 TTS 내레이션 대사") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            trailingIcon = {
                IconButton(onClick = onPreviewTtsClick) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "TTS 미리 듣기", tint = ElectricCyan)
                }
            }
        )

        VolumeSliderRow(
            label = "내레이션 볼륨",
            value = project.ttsVolume,
            onValueChange = onTtsVolumeChange
        )
    }
}

@Composable
private fun VolumeSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            valueRange = 0f..1f
        )
    }
}
