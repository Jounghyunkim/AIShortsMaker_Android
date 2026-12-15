package com.shortsmaker.app.ui.input

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.shortsmaker.app.domain.model.AttachedMedia
import com.shortsmaker.app.domain.model.MotionEffect
import com.shortsmaker.app.domain.model.ProjectMode
import com.shortsmaker.app.domain.model.ResearchResult
import com.shortsmaker.app.domain.model.ShortsProject
import com.shortsmaker.app.domain.model.ShortsTone
import com.shortsmaker.app.domain.model.VisualFilter
import com.shortsmaker.app.ui.theme.ElectricCyan
import com.shortsmaker.app.ui.theme.MintSuccess
import com.shortsmaker.app.ui.theme.ShortsCrimson
import com.shortsmaker.app.ui.theme.StudioSurface
import com.shortsmaker.app.ui.theme.StudioSurfaceVariant
import com.shortsmaker.app.ui.theme.WarmGold
import java.util.Locale

private data class QuickTemplate(
    val title: String,
    val scenario: String,
    val tone: ShortsTone,
    val durationSec: Int
)

private val QUICK_TEMPLATES = listOf(
    QuickTemplate(
        title = "⚡ 30초 생산성 꿀팁",
        scenario = "직장인과 학생이 하루 1시간 아끼는 AI 업무 자동화 꿀팁 3가지. 첫째, 회의록 자동 요약. 둘째, 이메일 초안 5초 완성. 셋째, 반복 리포트 템플릿화.",
        tone = ShortsTone.INFO_TIPS,
        durationSec = 30
    ),
    QuickTemplate(
        title = "☕ 감성 카페 브이로그",
        scenario = "비 오는 주말 오후, 혼자 찾아간 성수동 숨은 로스터리 카페. 갓 내린 핸드드립 커피 향과 잔잔한 음악 속에서 나만의 휴식을 즐기는 순간.",
        tone = ShortsTone.EMOTIONAL,
        durationSec = 30
    ),
    QuickTemplate(
        title = "🔥 신제품 1분 리뷰",
        scenario = "요즘 SNS에서 난리 난 휴대용 미니 빔프로젝터 직접 써봤습니다! 밝기, 휴대성, 배터리 3가지 핵심 장단점 솔직 총정리.",
        tone = ShortsTone.REVIEW,
        durationSec = 45
    ),
    QuickTemplate(
        title = "🎬 반전 스토리텔링",
        scenario = "매일 새벽 5시에 일어나던 평범한 회사원이 딱 90일 만에 인생이 바뀐 진짜 이유. 알고 보니 거창한 비결이 아니었습니다.",
        tone = ShortsTone.STORYTELLING,
        durationSec = 30
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InputStudioScreen(
    onOpenProject: (String) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: InputStudioViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val recentProjects by viewModel.recentProjects.collectAsStateWithLifecycle()
    val hasGeminiKey by viewModel.hasGeminiApiKey.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        viewModel.onMediaPicked(uris)
    }

    val bgmPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        viewModel.onBgmPicked(uri)
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    // Stage 1.5: When a text storyboard draft exists, show the dedicated review & confirm screen
    // BEFORE spending image-generation API cost.
    uiState.storyboardDraft?.let { draft ->
        StoryboardReviewScreen(
            draft = draft,
            attachedMedia = uiState.attachedMedia,
            enableTts = uiState.enableTts,
            revisionFeedback = uiState.revisionFeedback,
            isGeneratingDraft = uiState.isGeneratingDraft,
            isMaterializingImages = uiState.isMaterializingImages,
            generatingPreviewSceneIds = uiState.generatingPreviewSceneIds,
            translatingPromptSceneIds = uiState.translatingPromptSceneIds,
            generationStatus = uiState.generationStatus,
            snackbarHostState = snackbarHostState,
            onBackToInput = viewModel::onDiscardDraft,
            onTitleChange = viewModel::onDraftTitleChange,
            onHashtagsTextChange = viewModel::onDraftHashtagsTextChange,
            onUpdateScene = viewModel::onUpdateDraftScene,
            onMoveScene = viewModel::onMoveDraftScene,
            onDeleteScene = viewModel::onDeleteDraftScene,
            onAddScene = viewModel::onAddDraftScene,
            onGenerateScenePreview = viewModel::generateDraftScenePreview,
            onTranslatePromptToKorean = viewModel::translateDraftScenePromptToKorean,
            onRevisionFeedbackChange = viewModel::onRevisionFeedbackChange,
            onRegenerateDraft = viewModel::regenerateTextStoryboardDraft,
            onConfirmAndGenerate = {
                viewModel.confirmDraftAndGenerateImages(onProjectReady = onOpenProject)
            }
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(listOf(ShortsCrimson, Color(0xFFFF6B35)))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "ShortsMaker AI",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = if (hasGeminiKey) "Gemini AI 연결됨 · 9:16 Studio" else "로컬 스튜디오 · 설정에서 API 키 연결",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasGeminiKey) MintSuccess else WarmGold
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "AI 설정",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Mode Switcher: AI Auto-Director vs Direct Manual Edit (No AI)
            item {
                StudioModeSelector(
                    selectedMode = uiState.studioMode,
                    onSelectMode = viewModel::onStudioModeSelect
                )
            }

            if (uiState.studioMode == ProjectMode.DIRECT_EDIT) {
                // =========================================================
                // DIRECT EDIT MODE (NO AI GENERATION)
                // =========================================================
                item {
                    DirectMediaPickerCard(
                        uiState = uiState,
                        onPickMedia = {
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        onMoveMedia = viewModel::onMoveAttachedMedia,
                        onRemoveMedia = viewModel::onRemoveMedia
                    )
                }

                item {
                    DirectOptionsCard(
                        uiState = uiState,
                        onTitleChange = viewModel::onDirectTitleChange,
                        onDefaultImageDurationSelect = viewModel::onDefaultImageDurationSelect,
                        onDefaultMotionSelect = viewModel::onDefaultDirectMotionSelect,
                        onDefaultFilterSelect = viewModel::onDefaultDirectFilterSelect,
                        onPickBgm = { bgmPickerLauncher.launch(arrayOf("audio/*")) },
                        onClearBgm = viewModel::onClearBgm
                    )
                }

                item {
                    Button(
                        onClick = { viewModel.createDirectEditProject(onProjectReady = onOpenProject) },
                        enabled = uiState.attachedMedia.isNotEmpty() && !uiState.isImportingMedia,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = Color(0xFF001D24)
                        )
                    ) {
                        Icon(Icons.Rounded.ContentCut, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "바로 편집기에서 열기 (AI 생성 없음)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                // =========================================================
                // AI AUTO-DIRECTOR MODE
                // =========================================================
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "빠른 시작 템플릿",
                            style = MaterialTheme.typography.titleMedium
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(QUICK_TEMPLATES) { tpl ->
                                AssistChip(
                                    onClick = {
                                        viewModel.applyQuickTemplate(tpl.scenario, tpl.tone, tpl.durationSec)
                                    },
                                    label = { Text(tpl.title) }
                                )
                            }
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StudioSurface),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("1. 쇼츠 아이디어 / 시나리오", style = MaterialTheme.typography.titleMedium)
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = ShortsCrimson.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "9:16 YouTube Shorts",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ShortsCrimson,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = uiState.scenario,
                                onValueChange = viewModel::onScenarioChange,
                                placeholder = {
                                    Text("예: 2026년 최신 AI 코딩 도구 비교, 배터리 수명 늘리는 실전 꿀팁 등 주제를 입력하세요")
                                },
                                minLines = 3,
                                maxLines = 7,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            )

                            // Stage 0: Research-First Trigger Button (for Knowledge / Tips / Tech Shorts)
                            val hasTopic = uiState.scenario.isNotBlank()
                            OutlinedButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    viewModel.runTopicResearch()
                                },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (hasTopic) ElectricCyan.copy(alpha = 0.14f) else Color.Transparent,
                                    contentColor = if (hasTopic) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                border = BorderStroke(
                                    width = if (hasTopic) 1.5.dp else 1.dp,
                                    color = if (hasTopic) ElectricCyan else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                if (uiState.isResearching) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = ElectricCyan,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = uiState.generationStatus.ifBlank { "AI 리써치 진행 중..." },
                                        color = ElectricCyan,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.TravelExplore,
                                        contentDescription = null,
                                        tint = if (hasTopic) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (uiState.researchResult == null) {
                                            "AI 리써치 실행 · 지식/꿀팁/기술 조사"
                                        } else {
                                            "현재 주제로 AI 리써치 다시 실행"
                                        },
                                        color = if (hasTopic) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Research Result Summary & Prompt Injection Card
                            uiState.researchResult?.let { research ->
                                ResearchResultCard(
                                    research = research,
                                    enabled = !uiState.isBusy,
                                    onApplyToScenario = viewModel::applyResearchToScenario,
                                    onSelectHook = viewModel::applyResearchHookToScenario,
                                    onGenerateStoryboardWithResearch = viewModel::generateStoryboardFromResearch,
                                    onClear = viewModel::clearResearch
                                )
                            }

                            Text("톤앤매너", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ShortsTone.entries) { tone ->
                                    FilterChip(
                                        selected = uiState.selectedTone == tone,
                                        onClick = { viewModel.onToneSelect(tone) },
                                        label = { Text(tone.label) }
                                    )
                                }
                            }

                            Text("목표 길이", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(15, 30, 45, 60).forEach { sec ->
                                    FilterChip(
                                        selected = uiState.targetDurationSec == sec,
                                        onClick = { viewModel.onTargetDurationSelect(sec) },
                                        label = { Text("${sec}초") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StudioSurface),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("2. 사진 / 영상 소스 (선택)", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "미첨부 씬은 AI가 9:16 비주얼을 자동 생성합니다",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (uiState.isImportingMedia) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        mediaPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("사진·영상 첨부")
                                }

                                OutlinedButton(
                                    onClick = { bgmPickerLauncher.launch(arrayOf("audio/*")) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (uiState.bgmUri == null) "BGM 선택" else "BGM 변경")
                                }
                            }

                            if (uiState.attachedMedia.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    itemsIndexed(uiState.attachedMedia, key = { _, m -> m.id }) { idx, media ->
                                        AttachedMediaChipCard(
                                            index = idx,
                                            totalCount = uiState.attachedMedia.size,
                                            media = media,
                                            showReorder = false,
                                            onMoveLeft = {},
                                            onMoveRight = {},
                                            onRemove = { viewModel.onRemoveMedia(media.id) }
                                        )
                                    }
                                }
                            }

                            uiState.bgmTitle?.let { bgmName ->
                                BgmSelectedPill(bgmName = bgmName, onClear = viewModel::onClearBgm)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = WarmGold, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("빈 씬 AI 이미지 자동 채우기", style = MaterialTheme.typography.bodyMedium)
                                }
                                Switch(
                                    checked = uiState.autoFillMissingVisuals,
                                    onCheckedChange = viewModel::onToggleAutoFillVisuals
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("AI 음성 내레이션(TTS) 자동 포함", style = MaterialTheme.typography.bodyMedium)
                                }
                                Switch(
                                    checked = uiState.enableTts,
                                    onCheckedChange = viewModel::onToggleTts
                                )
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = viewModel::generateTextStoryboardDraft,
                        enabled = !uiState.isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ShortsCrimson)
                    ) {
                        if (uiState.isGeneratingDraft) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = uiState.generationStatus.ifBlank { "1차 텍스트 스토리보드 생성 중..." },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (uiState.researchResult != null) {
                                    "1단계: 리써치 기반 스토리보드 & 프롬프트 생성"
                                } else {
                                    "1단계: 텍스트 스토리보드 & 프롬프트 생성"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Recent Projects List (shared across both modes)
            if (recentProjects.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "최근 작업한 쇼츠 (${recentProjects.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                items(recentProjects, key = { it.id }) { project ->
                    RecentProjectCard(
                        project = project,
                        onOpen = { onOpenProject(project.id) },
                        onDelete = { viewModel.deleteProject(project.id) }
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ResearchResultCard(
    research: ResearchResult,
    enabled: Boolean,
    onApplyToScenario: () -> Unit,
    onSelectHook: (String) -> Unit,
    onGenerateStoryboardWithResearch: () -> Unit,
    onClear: () -> Unit
) {
    var expanded by remember(research.topic, research.summary) { mutableStateOf(true) }

    Surface(
        color = StudioSurfaceVariant,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = if (research.usedGoogleSearch) "Google 검색 리써치 완료" else "AI 리써치 완료",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MintSuccess
                    )
                    if (research.sources.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ElectricCyan.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "출처 ${research.sources.size}건",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "접기/펼치기",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onClear,
                        enabled = enabled,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "리써치 결과 닫기",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (expanded) {
                if (research.summary.isNotBlank()) {
                    Text(
                        text = research.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (research.mustIncludeItems.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Text(
                        text = "자막 필수 표기 항목 (순위·핵심 정보 ${research.mustIncludeItems.size}건)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ShortsCrimson
                    )
                    research.mustIncludeItems.forEach { item ->
                        Text(
                            text = "• $item",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (research.keyFacts.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Text(
                        text = "핵심 지식 & 팩트",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ElectricCyan
                    )
                    research.keyFacts.forEachIndexed { idx, fact ->
                        Text(
                            text = "${idx + 1}. $fact",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (research.actionableTips.isNotEmpty()) {
                    Text(
                        text = "실전 꿀팁",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = WarmGold
                    )
                    research.actionableTips.forEach { tip ->
                        Text(
                            text = "• $tip",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (research.hookIdeas.isNotEmpty()) {
                    Text(
                        text = "추천 오프닝 훅 (탭하여 시나리오에 추가)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(research.hookIdeas) { hook ->
                            AssistChip(
                                onClick = { onSelectHook(hook) },
                                enabled = enabled,
                                label = {
                                    Text(
                                        text = hook,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }

                if (research.sources.isNotEmpty()) {
                    Text(
                        text = "참고 출처: " + research.sources.take(3).joinToString(" · ") { it.title },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onApplyToScenario,
                        enabled = enabled,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("시나리오에 반영", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    Button(
                        onClick = onGenerateStoryboardWithResearch,
                        enabled = enabled,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ShortsCrimson),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("프롬프트 생성", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioModeSelector(
    selectedMode: ProjectMode,
    onSelectMode: (ProjectMode) -> Unit
) {
    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ModeToggleChip(
                label = "AI 자동 생성",
                icon = Icons.Rounded.AutoAwesome,
                selected = selectedMode == ProjectMode.AI_GENERATED,
                activeColor = ShortsCrimson,
                activeTextColor = Color.White,
                onClick = { onSelectMode(ProjectMode.AI_GENERATED) },
                modifier = Modifier.weight(1f)
            )
            ModeToggleChip(
                label = "직접 편집 (AI 없이)",
                icon = Icons.Rounded.ContentCut,
                selected = selectedMode == ProjectMode.DIRECT_EDIT,
                activeColor = ElectricCyan,
                activeTextColor = Color(0xFF001D24),
                onClick = { onSelectMode(ProjectMode.DIRECT_EDIT) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ModeToggleChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    activeColor: Color,
    activeTextColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) activeColor else Color.Transparent,
        modifier = modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) activeTextColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) activeTextColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DirectMediaPickerCard(
    uiState: InputStudioUiState,
    onPickMedia: () -> Unit,
    onMoveMedia: (Int, Int) -> Unit,
    onRemoveMedia: (String) -> Unit
) {
    val estimatedTotalSec = uiState.attachedMedia.sumOf {
        if (it.isImage) uiState.defaultImageDurationSec * 1000L else it.durationMs.coerceAtLeast(1000L)
    } / 1000f

    Card(
        colors = CardDefaults.cardColors(containerColor = StudioSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("1. 편집할 영상·이미지 불러오기", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "AI 생성 없이 보유한 영상/사진을 이어 붙이고 트리밍·효과를 적용합니다",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (uiState.isImportingMedia) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }

            OutlinedButton(
                onClick = onPickMedia,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.2.dp, ElectricCyan.copy(alpha = 0.7f))
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = ElectricCyan)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (uiState.attachedMedia.isEmpty()) {
                        "갤러리에서 영상·사진 선택하기"
                    } else {
                        "클립 더 추가하기 (${uiState.attachedMedia.size}개 선택됨 · 약 ${String.format(Locale.US, "%.1f초", estimatedTotalSec)})"
                    },
                    color = ElectricCyan,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (uiState.attachedMedia.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(uiState.attachedMedia, key = { _, m -> m.id }) { idx, media ->
                        AttachedMediaChipCard(
                            index = idx,
                            totalCount = uiState.attachedMedia.size,
                            media = media,
                            showReorder = true,
                            onMoveLeft = { onMoveMedia(idx, idx - 1) },
                            onMoveRight = { onMoveMedia(idx, idx + 1) },
                            onRemove = { onRemoveMedia(media.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectOptionsCard(
    uiState: InputStudioUiState,
    onTitleChange: (String) -> Unit,
    onDefaultImageDurationSelect: (Int) -> Unit,
    onDefaultMotionSelect: (MotionEffect) -> Unit,
    onDefaultFilterSelect: (VisualFilter) -> Unit,
    onPickBgm: () -> Unit,
    onClearBgm: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = StudioSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("2. 기본 편집 설정 (선택)", style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = uiState.directProjectTitle,
                onValueChange = onTitleChange,
                label = { Text("프로젝트 제목 (선택)") },
                placeholder = { Text("예: 제주도 여행 하이라이트") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Text("이미지 기본 길이", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2, 3, 4, 5).forEach { sec ->
                    FilterChip(
                        selected = uiState.defaultImageDurationSec == sec,
                        onClick = { onDefaultImageDurationSelect(sec) },
                        label = { Text("${sec}초") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text("기본 카메라 모션", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MotionEffect.entries) { effect ->
                    FilterChip(
                        selected = uiState.defaultDirectMotion == effect,
                        onClick = { onDefaultMotionSelect(effect) },
                        label = { Text(effect.label) }
                    )
                }
            }

            Text("기본 색감 필터", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VisualFilter.entries) { filter ->
                    FilterChip(
                        selected = uiState.defaultDirectFilter == filter,
                        onClick = { onDefaultFilterSelect(filter) },
                        label = { Text(filter.label) }
                    )
                }
            }

            OutlinedButton(
                onClick = onPickBgm,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (uiState.bgmUri == null) "배경음악(BGM) 추가 (선택)" else "배경음악(BGM) 변경")
            }

            uiState.bgmTitle?.let { bgmName ->
                BgmSelectedPill(bgmName = bgmName, onClear = onClearBgm)
            }
        }
    }
}

@Composable
private fun BgmSelectedPill(
    bgmName: String,
    onClear: () -> Unit
) {
    Surface(
        color = StudioSurfaceVariant,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = bgmName,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onClear, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "BGM 제거", modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun AttachedMediaChipCard(
    index: Int,
    totalCount: Int,
    media: AttachedMedia,
    showReorder: Boolean,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRemove: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .width(96.dp)
                .height(132.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(StudioSurfaceVariant)
        ) {
            AsyncImage(
                model = media.uri,
                contentDescription = media.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Order badge
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "#${index + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            // Bottom badge
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (media.isImage) "IMG" else String.format(Locale.US, "%.1fs", media.durationMs / 1000f),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }

            // Remove button
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.7f))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "제거",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        if (showReorder && totalCount > 1) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onMoveLeft,
                    enabled = index > 0,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "앞으로", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onMoveRight,
                    enabled = index < totalCount - 1,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "뒤로", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun RecentProjectCard(
    project: ShortsProject,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val isDirect = project.mode == ProjectMode.DIRECT_EDIT

    Card(
        onClick = onOpen,
        colors = CardDefaults.cardColors(containerColor = StudioSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(52.dp)
                    .height(78.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioSurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val thumbUri = project.scenes.firstOrNull()?.mediaUri
                if (!thumbUri.isNullOrBlank()) {
                    AsyncImage(
                        model = thumbUri,
                        contentDescription = project.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isDirect) ElectricCyan.copy(alpha = 0.18f) else ShortsCrimson.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = if (isDirect) "직접 편집" else "AI 생성",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDirect) ElectricCyan else ShortsCrimson,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(14.dp), tint = ElectricCyan)
                    Text(
                        text = "${project.scenes.size}클립 · ${String.format(Locale.US, "%.1f초", project.totalDurationMs / 1000f)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!isDirect && project.hashtags.isNotEmpty()) {
                    Text(
                        text = project.hashtags.take(3).joinToString(" "),
                        style = MaterialTheme.typography.labelSmall,
                        color = ShortsCrimson,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onOpen) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "편집 열기", tint = Color.White)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "프로젝트 삭제", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
