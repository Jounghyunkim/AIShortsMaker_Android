package com.shortsmaker.app.ui.input

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.shortsmaker.app.domain.model.AttachedMedia
import com.shortsmaker.app.domain.model.MotionEffect
import com.shortsmaker.app.domain.model.StoryboardDraft
import com.shortsmaker.app.domain.model.StoryboardSceneDraft
import com.shortsmaker.app.ui.theme.ElectricCyan
import com.shortsmaker.app.ui.theme.MintSuccess
import com.shortsmaker.app.ui.theme.ShortsCrimson
import com.shortsmaker.app.ui.theme.StudioSurface
import com.shortsmaker.app.ui.theme.StudioSurfaceVariant
import com.shortsmaker.app.ui.theme.WarmGold
import java.util.Locale

/**
 * Stage 1.5 Review Screen:
 * Allows inspecting/editing text storyboard, toggling Korean prompt display,
 * preview-generating individual cut images (automatically reused in Stage 2 without duplicates),
 * or regenerating the text storyboard before full confirmation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryboardReviewScreen(
    draft: StoryboardDraft,
    attachedMedia: List<AttachedMedia>,
    enableTts: Boolean,
    revisionFeedback: String,
    isGeneratingDraft: Boolean,
    isMaterializingImages: Boolean,
    generatingPreviewSceneIds: Set<String>,
    translatingPromptSceneIds: Set<String>,
    generationStatus: String,
    snackbarHostState: SnackbarHostState,
    onBackToInput: () -> Unit,
    onTitleChange: (String) -> Unit,
    onHashtagsTextChange: (String) -> Unit,
    onUpdateScene: (StoryboardSceneDraft) -> Unit,
    onMoveScene: (Int, Int) -> Unit,
    onDeleteScene: (String) -> Unit,
    onAddScene: () -> Unit,
    onGenerateScenePreview: (sceneId: String, forceRegenerate: Boolean) -> Unit,
    onTranslatePromptToKorean: (sceneId: String) -> Unit,
    onRevisionFeedbackChange: (String) -> Unit,
    onRegenerateDraft: () -> Unit,
    onConfirmAndGenerate: () -> Unit
) {
    val isBusy = isGeneratingDraft || isMaterializingImages
    val newAiImageCount = draft.estimatedAiImageCount(attachedMedia.size)
    val reusedPreviewCount = draft.reusablePreviewCount(attachedMedia.size)
    val attachedUsedCount = draft.scenes.count { it.mediaIndex in attachedMedia.indices }
    var hashtagsInput by remember(draft.revisionCount) {
        mutableStateOf(draft.hashtags.joinToString(" "))
    }
    var zoomedImageUri by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = !isMaterializingImages) {
        if (zoomedImageUri != null) {
            zoomedImageUri = null
        } else {
            onBackToInput()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBackToInput,
                        enabled = !isMaterializingImages
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "시나리오로 돌아가기")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "1차 스토리보드 검토 (v${draft.revisionCount})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "프롬프트 한글 확인 · 컷별 이미지 미리보기(재사용)",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = StudioSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "총 ${draft.scenes.size}컷 · 약 ${String.format(Locale.US, "%.1f초", draft.totalDurationMs / 1000f)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val costText = when {
                            newAiImageCount > 0 && reusedPreviewCount > 0 ->
                                "신규 생성 ${newAiImageCount}장 · 재사용 ${reusedPreviewCount}장"
                            newAiImageCount > 0 ->
                                "예상 AI 이미지 생성: ${newAiImageCount}장"
                            reusedPreviewCount > 0 ->
                                "미리 생성 ${reusedPreviewCount}장 재사용 (추가 비용 0원)"
                            else ->
                                "AI 이미지 비용 없음 (0장)"
                        }
                        Text(
                            text = costText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (newAiImageCount > 0) WarmGold else MintSuccess
                        )
                    }

                    Button(
                        onClick = onConfirmAndGenerate,
                        enabled = !isBusy && generatingPreviewSceneIds.isEmpty() && draft.scenes.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ShortsCrimson)
                    ) {
                        if (isMaterializingImages) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = generationStatus.ifBlank { "AI 이미지 생성 중..." },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (newAiImageCount > 0) {
                                    "컨펌 완료 · 나머지 ${newAiImageCount}장 생성 및 편집기 열기"
                                } else {
                                    "컨펌 완료 · 기존 이미지로 바로 편집기 열기"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Cost-Saving Banner
            item {
                Surface(
                    color = ElectricCyan.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "1차 검증 & 중복 방지 캐시 활성화",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ElectricCyan
                        )
                        Text(
                            text = "각 컷의 이미지 프롬프트를 한글로 확인하고, 원하는 컷만 미리 이미지를 생성해 볼 수 있습니다. 미리 만든 이미지는 최종 컨펌 시 중복 생성되지 않고 그대로 재사용됩니다." +
                                if (attachedUsedCount > 0) " (첨부 미디어 ${attachedUsedCount}개 자동 배치)" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Title & Hashtags Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("프로젝트 기본 정보", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = draft.title,
                            onValueChange = onTitleChange,
                            label = { Text("쇼츠 제목") },
                            singleLine = true,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = hashtagsInput,
                            onValueChange = {
                                hashtagsInput = it
                                onHashtagsTextChange(it)
                            },
                            label = { Text("추천 해시태그 (공백 구분)") },
                            singleLine = true,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }

            // Revision Feedback & Text-Only Regeneration Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = WarmGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("수정 요청 후 텍스트 스토리보드 재생성", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedTextField(
                            value = revisionFeedback,
                            onValueChange = onRevisionFeedbackChange,
                            label = { Text("수정 방향 입력 (비워두면 새로운 버전으로 다시 기획)") },
                            placeholder = { Text("예: 1번 컷 훅을 더 자극적으로 바꾸고, 전체를 4컷으로 줄여줘") },
                            minLines = 2,
                            maxLines = 4,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedButton(
                            onClick = onRegenerateDraft,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.7f))
                        ) {
                            if (isGeneratingDraft) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = WarmGold,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = generationStatus.ifBlank { "스토리보드 재생성 중..." },
                                    color = WarmGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = WarmGold, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (revisionFeedback.isBlank()) {
                                        "텍스트 스토리보드 다시 생성 (이미지 비용 0원)"
                                    } else {
                                        "수정 요청 반영해 재생성 (이미지 비용 0원)"
                                    },
                                    color = WarmGold,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Storyboard Scene Cards Header
            item {
                Text(
                    text = "컷별 스토리보드 & 이미지 프롬프트 (${draft.scenes.size}컷)",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            itemsIndexed(draft.scenes, key = { _, scene -> scene.id }) { index, scene ->
                StoryboardSceneDraftCard(
                    index = index,
                    totalCount = draft.scenes.size,
                    scene = scene,
                    attachedMedia = attachedMedia,
                    enableTts = enableTts,
                    enabled = !isBusy,
                    isGeneratingPreview = scene.id in generatingPreviewSceneIds,
                    isTranslatingPrompt = scene.id in translatingPromptSceneIds,
                    onUpdate = onUpdateScene,
                    onMoveUp = { onMoveScene(index, index - 1) },
                    onMoveDown = { onMoveScene(index, index + 1) },
                    onDelete = { onDeleteScene(scene.id) },
                    onGeneratePreview = { force -> onGenerateScenePreview(scene.id, force) },
                    onTranslatePromptToKorean = { onTranslatePromptToKorean(scene.id) },
                    onZoomPreviewImage = { uri -> zoomedImageUri = uri }
                )
            }

            // Add New Cut Manually Button
            item {
                OutlinedButton(
                    onClick = onAddScene,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("새 컷 직접 추가하기")
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    // Fullscreen Zoom Modal when tapping a generated 9:16 preview thumbnail
    zoomedImageUri?.let { uri ->
        Dialog(
            onDismissRequest = { zoomedImageUri = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { zoomedImageUri = null }
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = uri,
                    contentDescription = "미리보기 이미지 확대",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(16.dp))
                )
                IconButton(
                    onClick = { zoomedImageUri = null },
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "닫기", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun StoryboardSceneDraftCard(
    index: Int,
    totalCount: Int,
    scene: StoryboardSceneDraft,
    attachedMedia: List<AttachedMedia>,
    enableTts: Boolean,
    enabled: Boolean,
    isGeneratingPreview: Boolean,
    isTranslatingPrompt: Boolean,
    onUpdate: (StoryboardSceneDraft) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    onGeneratePreview: (forceRegenerate: Boolean) -> Unit,
    onTranslatePromptToKorean: () -> Unit,
    onZoomPreviewImage: (String) -> Unit
) {
    val attached = scene.mediaIndex.takeIf { it in attachedMedia.indices }?.let { attachedMedia[it] }
    var showKoreanPrompt by remember(scene.id) { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = StudioSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ShortsCrimson
                    ) {
                        Text(
                            text = "컷 #${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    val (badgeLabel, badgeColor) = when {
                        attached != null -> "첨부: ${attached.displayName.take(12)}" to ElectricCyan
                        scene.useAiImage && scene.hasReusablePreview -> "미리 생성 완료 (재사용)" to MintSuccess
                        scene.useAiImage -> "AI 이미지 예정" to WarmGold
                        else -> "무료 스튜디오 배경" to MintSuccess
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = enabled && index > 0,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "위로 이동", modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = enabled && index < totalCount - 1,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "아래로 이동", modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = onDelete,
                        enabled = enabled && totalCount > 1,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "컷 삭제", modifier = Modifier.size(18.dp))
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            // Subtitle Text (supports multi-line rankings/lists)
            OutlinedTextField(
                value = scene.subtitleText,
                onValueChange = { onUpdate(scene.copy(subtitleText = it)) },
                label = { Text("화면 자막 (순위·핵심 정보 줄바꿈 지원)") },
                maxLines = 5,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            )

            // TTS Narration Text
            if (enableTts) {
                OutlinedTextField(
                    value = scene.narrationText,
                    onValueChange = { onUpdate(scene.copy(narrationText = it)) },
                    label = { Text("TTS 음성 내레이션") },
                    maxLines = 3,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
            }

            // Visual Source, Korean/English Prompt Toggle, and Single-Cut Image Preview
            if (attached == null) {
                Surface(
                    color = StudioSurfaceVariant,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("이 컷에 AI 이미지 생성 사용", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = when {
                                    !scene.useAiImage -> "무료 스튜디오 배경 사용 (비용 절감)"
                                    scene.hasReusablePreview -> "미리 생성된 이미지가 컨펌 시 그대로 재사용됩니다"
                                    else -> "컨펌 시 9:16 AI 이미지 1장 생성"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (scene.useAiImage && scene.hasReusablePreview) MintSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = scene.useAiImage,
                            onCheckedChange = { onUpdate(scene.copy(useAiImage = it)) },
                            enabled = enabled
                        )
                    }
                }

                if (scene.useAiImage) {
                    // Korean / English Prompt Toggle Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (showKoreanPrompt) "장면 이미지 프롬프트 (한글)" else "장면 이미지 프롬프트 (영문 원문)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (showKoreanPrompt) {
                                TextButton(
                                    onClick = onTranslatePromptToKorean,
                                    enabled = enabled && !isTranslatingPrompt,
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
                                    val nextShowKo = !showKoreanPrompt
                                    showKoreanPrompt = nextShowKo
                                    if (nextShowKo && scene.imagePromptKo.isBlank()) {
                                        onTranslatePromptToKorean()
                                    }
                                },
                                enabled = enabled,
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
                                onUpdate(
                                    scene.copy(
                                        imagePromptKo = newKo,
                                        imagePrompt = newKo
                                    )
                                )
                            },
                            label = { Text("한글 이미지 프롬프트 (수정 시 이 내용으로 생성)") },
                            minLines = 2,
                            maxLines = 5,
                            enabled = enabled && !isTranslatingPrompt,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )
                    } else {
                        OutlinedTextField(
                            value = scene.imagePrompt,
                            onValueChange = { newEn ->
                                onUpdate(scene.copy(imagePrompt = newEn))
                            },
                            label = { Text("영문 이미지 생성 프롬프트 (수정 가능)") },
                            minLines = 2,
                            maxLines = 5,
                            enabled = enabled,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }

                    // Per-Cut Image Preview Generation & Reuse Section
                    if (!scene.previewImageUri.isNullOrBlank()) {
                        Surface(
                            color = StudioSurfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (scene.hasReusablePreview) MintSuccess.copy(alpha = 0.55f) else WarmGold.copy(alpha = 0.55f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = scene.previewImageUri,
                                    contentDescription = "컷 #${index + 1} 미리보기 이미지",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(76.dp)
                                        .height(134.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onZoomPreviewImage(scene.previewImageUri) }
                                )

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (scene.hasReusablePreview) {
                                            "✓ 미리보기 생성 완료"
                                        } else {
                                            "프롬프트가 수정되었습니다"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (scene.hasReusablePreview) MintSuccess else WarmGold
                                    )
                                    Text(
                                        text = if (scene.hasReusablePreview) {
                                            "최종 컨펌 시 다시 생성하지 않고 이 이미지를 그대로 재사용합니다. (탭하여 확대)"
                                        } else {
                                            "새 프롬프트로 미리보기를 다시 생성하거나, 컨펌 시 자동 생성할 수 있습니다."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = { onGeneratePreview(true) },
                                            enabled = enabled && !isGeneratingPreview,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            if (isGeneratingPreview) {
                                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                                Spacer(Modifier.width(6.dp))
                                                Text("생성 중...", style = MaterialTheme.typography.labelSmall)
                                            } else {
                                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("새로 다시 생성", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onGeneratePreview(false) },
                            enabled = enabled && !isGeneratingPreview,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f))
                        ) {
                            if (isGeneratingPreview) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = ElectricCyan,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("9:16 미리보기 이미지 생성 중...", color = ElectricCyan)
                            } else {
                                Icon(Icons.Rounded.Image, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "이 컷 이미지 미리보기 생성 (컨펌 시 재사용)",
                                    color = ElectricCyan,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Duration & Motion controls
            Text(
                text = "컷 길이 (${String.format(Locale.US, "%.1f초", scene.durationMs / 1000f)})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(2_000L, 3_000L, 4_000L, 5_000L, 6_000L).forEach { ms ->
                    FilterChip(
                        selected = kotlin.math.abs(scene.durationMs - ms) < 500L,
                        onClick = { onUpdate(scene.copy(durationMs = ms)) },
                        enabled = enabled,
                        label = { Text("${ms / 1000}초") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(MotionEffect.entries) { effect ->
                    FilterChip(
                        selected = scene.effectType == effect,
                        onClick = { onUpdate(scene.copy(effectType = effect)) },
                        enabled = enabled,
                        label = { Text(effect.label) }
                    )
                }
            }
        }
    }
}
