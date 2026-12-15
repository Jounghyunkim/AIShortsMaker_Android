package com.shortsmaker.app.ui.input

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shortsmaker.app.domain.model.AttachedMedia
import com.shortsmaker.app.domain.model.GenerationRequest
import com.shortsmaker.app.domain.model.MotionEffect
import com.shortsmaker.app.domain.model.ProjectMode
import com.shortsmaker.app.domain.model.ResearchResult
import com.shortsmaker.app.domain.model.SceneItem
import com.shortsmaker.app.domain.model.ShortsProject
import com.shortsmaker.app.domain.model.ShortsTone
import com.shortsmaker.app.domain.model.StoryboardDraft
import com.shortsmaker.app.domain.model.StoryboardSceneDraft
import com.shortsmaker.app.domain.model.VisualFilter
import com.shortsmaker.app.domain.repository.AiDirectorRepository
import com.shortsmaker.app.domain.repository.ProjectRepository
import com.shortsmaker.app.domain.repository.SettingsRepository
import com.shortsmaker.app.media.MediaMetadataExtractor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class InputStudioUiState(
    val studioMode: ProjectMode = ProjectMode.AI_GENERATED,
    val scenario: String = "",
    val directProjectTitle: String = "",
    val defaultImageDurationSec: Int = 3,
    val defaultDirectMotion: MotionEffect = MotionEffect.NONE,
    val defaultDirectFilter: VisualFilter = VisualFilter.NONE,
    val selectedTone: ShortsTone = ShortsTone.TRENDY,
    val targetDurationSec: Int = 30,
    val attachedMedia: List<AttachedMedia> = emptyList(),
    val bgmUri: String? = null,
    val bgmTitle: String? = null,
    val autoFillMissingVisuals: Boolean = true,
    val enableTts: Boolean = true,
    val isImportingMedia: Boolean = false,
    // Stage 0: Topic Research (Google Search grounding for knowledge, tips, tech)
    val researchResult: ResearchResult? = null,
    val isResearching: Boolean = false,
    // Stage 1: Text Storyboard Draft Review (before expensive image generation)
    val storyboardDraft: StoryboardDraft? = null,
    val revisionFeedback: String = "",
    val isGeneratingDraft: Boolean = false,
    val generatingPreviewSceneIds: Set<String> = emptySet(),
    val translatingPromptSceneIds: Set<String> = emptySet(),
    // Stage 2: Confirmed AI Image Generation & Project Creation
    val isMaterializingImages: Boolean = false,
    val generationStatus: String = "",
    val errorMessage: String? = null
) {
    val isBusy: Boolean
        get() = isResearching || isGeneratingDraft || isMaterializingImages
}

@HiltViewModel
class InputStudioViewModel @Inject constructor(
    private val aiDirectorRepository: AiDirectorRepository,
    private val projectRepository: ProjectRepository,
    private val mediaMetadataExtractor: MediaMetadataExtractor,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(InputStudioUiState())
    val uiState: StateFlow<InputStudioUiState> = _uiState.asStateFlow()

    val recentProjects: StateFlow<List<ShortsProject>> = projectRepository.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val hasGeminiApiKey: StateFlow<Boolean> = settingsRepository.observeSettings()
        .map { it.hasApiKey }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun onStudioModeSelect(mode: ProjectMode) {
        _uiState.update { it.copy(studioMode = mode, errorMessage = null) }
    }

    fun onDirectTitleChange(value: String) {
        _uiState.update { it.copy(directProjectTitle = value) }
    }

    fun onDefaultImageDurationSelect(sec: Int) {
        _uiState.update { it.copy(defaultImageDurationSec = sec.coerceIn(1, 10)) }
    }

    fun onDefaultDirectMotionSelect(effect: MotionEffect) {
        _uiState.update { it.copy(defaultDirectMotion = effect) }
    }

    fun onDefaultDirectFilterSelect(filter: VisualFilter) {
        _uiState.update { it.copy(defaultDirectFilter = filter) }
    }

    fun onScenarioChange(value: String) {
        _uiState.update { it.copy(scenario = value, errorMessage = null) }
    }

    fun applyQuickTemplate(scenario: String, tone: ShortsTone, durationSec: Int) {
        _uiState.update {
            it.copy(
                scenario = scenario,
                selectedTone = tone,
                targetDurationSec = durationSec,
                errorMessage = null
            )
        }
    }

    fun onToneSelect(tone: ShortsTone) {
        _uiState.update { it.copy(selectedTone = tone) }
    }

    fun onTargetDurationSelect(durationSec: Int) {
        _uiState.update { it.copy(targetDurationSec = durationSec) }
    }

    fun onToggleAutoFillVisuals(enabled: Boolean) {
        _uiState.update { it.copy(autoFillMissingVisuals = enabled) }
    }

    fun onToggleTts(enabled: Boolean) {
        _uiState.update { it.copy(enableTts = enabled) }
    }

    fun onMediaPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingMedia = true, errorMessage = null) }
            val imported = uris.mapNotNull { uri ->
                runCatching { mediaMetadataExtractor.importVisualMedia(uri) }.getOrNull()
            }
            _uiState.update { state ->
                state.copy(
                    attachedMedia = state.attachedMedia + imported,
                    isImportingMedia = false
                )
            }
        }
    }

    fun onMoveAttachedMedia(fromIndex: Int, toIndex: Int) {
        _uiState.update { state ->
            val list = state.attachedMedia.toMutableList()
            if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
                return@update state
            }
            val item = list.removeAt(fromIndex)
            list.add(toIndex, item)
            state.copy(attachedMedia = list)
        }
    }

    fun onRemoveMedia(mediaId: String) {
        _uiState.update { state ->
            state.copy(attachedMedia = state.attachedMedia.filterNot { it.id == mediaId })
        }
    }

    fun onBgmPicked(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            runCatching { mediaMetadataExtractor.importAudioMedia(uri) }
                .onSuccess { (localUri, name) ->
                    _uiState.update { it.copy(bgmUri = localUri, bgmTitle = name) }
                }
                .onFailure {
                    _uiState.update { it.copy(errorMessage = "BGM 파일을 불러오지 못했습니다.") }
                }
        }
    }

    fun onClearBgm() {
        _uiState.update { it.copy(bgmUri = null, bgmTitle = null) }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            projectRepository.deleteProject(projectId)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    // =========================================================================
    // DIRECT EDIT MODE (NO AI GENERATION)
    // =========================================================================

    fun createDirectEditProject(onProjectReady: (String) -> Unit) {
        val current = _uiState.value
        if (current.attachedMedia.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "편집할 영상 또는 이미지를 1개 이상 선택해 주세요.")
            }
            return
        }
        if (current.isImportingMedia || current.isBusy) return

        viewModelScope.launch {
            val imageDurationMs = current.defaultImageDurationSec * 1_000L
            val scenes = current.attachedMedia.map { media ->
                val clipDurationMs = if (media.isImage) {
                    imageDurationMs
                } else {
                    media.durationMs.coerceAtLeast(1_000L)
                }
                SceneItem(
                    id = UUID.randomUUID().toString(),
                    mediaUri = media.uri,
                    isImage = media.isImage,
                    sourceDurationMs = if (media.isImage) 15_000L else media.durationMs.coerceAtLeast(1_000L),
                    startMs = 0L,
                    durationMs = clipDurationMs,
                    subtitleText = "",
                    narrationText = "",
                    effectType = current.defaultDirectMotion,
                    visualFilter = current.defaultDirectFilter,
                    playbackSpeed = 1.0f,
                    isAiGeneratedMedia = false
                )
            }

            val title = current.directProjectTitle.trim().ifBlank {
                "직접 편집 쇼츠 (${scenes.size}클립)"
            }
            val project = ShortsProject(
                id = UUID.randomUUID().toString(),
                title = title,
                mode = ProjectMode.DIRECT_EDIT,
                scenario = "",
                targetDurationSec = (scenes.sumOf { it.effectiveDurationMs } / 1000L).toInt().coerceAtLeast(1),
                hashtags = listOf("#Shorts"),
                scenes = scenes,
                bgmUri = current.bgmUri,
                bgmTitle = current.bgmTitle,
                bgmVolume = if (current.bgmUri != null) 0.45f else 0.35f,
                originalAudioVolume = 1.0f,
                ttsVolume = 0f,
                enableTts = false,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            projectRepository.saveProject(project)
            onProjectReady(project.id)
        }
    }

    // =========================================================================
    // STAGE 0: AI RESEARCH (KNOWLEDGE, TIPS, TECH GROUNDING)
    // =========================================================================

    fun runTopicResearch() {
        val current = _uiState.value
        val topic = current.scenario.trim()
        if (topic.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "리써치할 지식·꿀팁·기술 주제를 먼저 입력해 주세요.")
            }
            return
        }
        if (current.isBusy) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isResearching = true,
                    generationStatus = "주제 관련 최신 자료를 리써치하는 중...",
                    errorMessage = null
                )
            }
            aiDirectorRepository.researchTopic(
                topic = topic,
                tone = current.selectedTone,
                targetDurationSec = current.targetDurationSec,
                onStatusUpdate = { status ->
                    _uiState.update { it.copy(generationStatus = status) }
                }
            ).onSuccess { result ->
                _uiState.update {
                    it.copy(
                        researchResult = result,
                        isResearching = false,
                        generationStatus = ""
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isResearching = false,
                        generationStatus = "",
                        errorMessage = err.localizedMessage ?: "리써치 실행 중 오류가 발생했습니다."
                    )
                }
            }
        }
    }

    fun applyResearchToScenario() {
        val result = _uiState.value.researchResult ?: return
        val composed = buildString {
            if (result.suggestedScenario.isNotBlank()) {
                appendLine(result.suggestedScenario.trim())
            } else {
                if (result.hookIdeas.isNotEmpty()) appendLine(result.hookIdeas.first())
                if (result.summary.isNotBlank()) appendLine(result.summary)
            }
            if (result.mustIncludeItems.isNotEmpty()) {
                val missing = result.mustIncludeItems.filterNot { item ->
                    val token = item.substringBefore("—").substringBefore("-").trim()
                    token.isNotEmpty() && result.suggestedScenario.contains(token, ignoreCase = true)
                }
                if (missing.isNotEmpty()) {
                    appendLine()
                    appendLine("[자막 필수 표기 항목]")
                    result.mustIncludeItems.forEach { appendLine(it) }
                }
            }
        }.trim()
        _uiState.update { it.copy(scenario = composed, errorMessage = null) }
    }

    fun applyResearchHookToScenario(hook: String) {
        val cleanHook = hook.trim()
        if (cleanHook.isEmpty()) return
        _uiState.update { state ->
            val currentText = state.scenario.trim()
            val updated = if (currentText.startsWith(cleanHook)) {
                currentText
            } else if (currentText.isEmpty()) {
                cleanHook
            } else {
                "$cleanHook\n$currentText"
            }
            state.copy(scenario = updated, errorMessage = null)
        }
    }

    fun clearResearch() {
        _uiState.update { it.copy(researchResult = null) }
    }

    fun generateStoryboardFromResearch() {
        val current = _uiState.value
        val result = current.researchResult
        if (result != null && current.scenario.trim().length < 30 && result.suggestedScenario.isNotBlank()) {
            _uiState.update { it.copy(scenario = result.suggestedScenario) }
        }
        generateTextStoryboardDraft()
    }

    // =========================================================================
    // STAGE 1: TEXT-ONLY STORYBOARD DRAFT GENERATION & USER REVIEW/EDIT
    // =========================================================================

    fun generateTextStoryboardDraft() {
        val current = _uiState.value
        if (current.scenario.isBlank() && current.attachedMedia.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "시나리오 주제를 입력하거나 이미지/영상을 첨부해 주세요.")
            }
            return
        }
        if (current.isBusy) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGeneratingDraft = true,
                    generationStatus = "1차 텍스트 스토리보드 및 프롬프트를 생성 중...",
                    errorMessage = null
                )
            }

            val request = buildGenerationRequest(current)
            aiDirectorRepository.generateStoryboardDraft(
                request = request,
                previousDraft = null,
                revisionFeedback = "",
                onStatusUpdate = { status ->
                    _uiState.update { it.copy(generationStatus = status) }
                }
            ).onSuccess { draft ->
                _uiState.update {
                    it.copy(
                        storyboardDraft = draft,
                        revisionFeedback = "",
                        isGeneratingDraft = false,
                        generationStatus = ""
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isGeneratingDraft = false,
                        generationStatus = "",
                        errorMessage = err.localizedMessage ?: "1차 스토리보드 생성에 실패했습니다."
                    )
                }
            }
        }
    }

    fun regenerateTextStoryboardDraft() {
        val current = _uiState.value
        val existingDraft = current.storyboardDraft ?: return
        if (current.isBusy) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGeneratingDraft = true,
                    generationStatus = "수정 요청을 반영해 텍스트 스토리보드를 재생성 중...",
                    errorMessage = null
                )
            }

            val request = buildGenerationRequest(current)
            aiDirectorRepository.generateStoryboardDraft(
                request = request,
                previousDraft = existingDraft,
                revisionFeedback = current.revisionFeedback,
                onStatusUpdate = { status ->
                    _uiState.update { it.copy(generationStatus = status) }
                }
            ).onSuccess { revisedDraft ->
                _uiState.update {
                    it.copy(
                        storyboardDraft = revisedDraft,
                        revisionFeedback = "",
                        isGeneratingDraft = false,
                        generationStatus = ""
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isGeneratingDraft = false,
                        generationStatus = "",
                        errorMessage = err.localizedMessage ?: "스토리보드 재생성에 실패했습니다."
                    )
                }
            }
        }
    }

    fun onRevisionFeedbackChange(value: String) {
        _uiState.update { it.copy(revisionFeedback = value) }
    }

    fun onDraftTitleChange(title: String) {
        mutateDraft { it.copy(title = title) }
    }

    fun onDraftHashtagsTextChange(raw: String) {
        val tags = raw.split(Regex("[\\s,]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { if (it.startsWith("#")) it else "#$it" }
        mutateDraft { it.copy(hashtags = tags) }
    }

    fun onUpdateDraftScene(updated: StoryboardSceneDraft) {
        mutateDraft { draft ->
            draft.copy(
                scenes = draft.scenes.map { if (it.id == updated.id) updated else it }
            )
        }
    }

    fun onAddDraftScene() {
        mutateDraft { draft ->
            val nextNum = draft.scenes.size + 1
            val newScene = StoryboardSceneDraft(
                id = UUID.randomUUID().toString(),
                mediaIndex = -1,
                durationMs = 3_500L,
                subtitleText = "추가 장면 #$nextNum 자막을 입력하세요",
                narrationText = "",
                effectType = MotionEffect.KEN_BURNS,
                imagePrompt = "Vertical 9:16 cinematic scene for: ${draft.title}, studio lighting, ultra crisp, no text",
                useAiImage = _uiState.value.autoFillMissingVisuals
            )
            draft.copy(scenes = draft.scenes + newScene)
        }
    }

    fun onDeleteDraftScene(sceneId: String) {
        val draft = _uiState.value.storyboardDraft ?: return
        if (draft.scenes.size <= 1) {
            _uiState.update { it.copy(errorMessage = "최소 1개 이상의 컷은 유지되어야 합니다.") }
            return
        }
        mutateDraft { it.copy(scenes = it.scenes.filterNot { s -> s.id == sceneId }) }
    }

    fun onMoveDraftScene(fromIndex: Int, toIndex: Int) {
        mutateDraft { draft ->
            val list = draft.scenes.toMutableList()
            if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
                return@mutateDraft draft
            }
            val item = list.removeAt(fromIndex)
            list.add(toIndex, item)
            draft.copy(scenes = list)
        }
    }

    fun onDiscardDraft() {
        if (_uiState.value.isMaterializingImages) return
        _uiState.update {
            it.copy(
                storyboardDraft = null,
                revisionFeedback = "",
                generatingPreviewSceneIds = emptySet(),
                translatingPromptSceneIds = emptySet(),
                generationStatus = ""
            )
        }
    }

    fun generateDraftScenePreview(sceneId: String, forceRegenerate: Boolean = false) {
        val current = _uiState.value
        val draft = current.storyboardDraft ?: return
        val sceneIndex = draft.scenes.indexOfFirst { it.id == sceneId }
        if (sceneIndex < 0) return
        if (sceneId in current.generatingPreviewSceneIds || current.isMaterializingImages) return

        val scene = draft.scenes[sceneIndex]
        val promptToUse = scene.imagePrompt.trim().ifBlank {
            scene.imagePromptKo.trim().ifBlank {
                "Vertical 9:16 cinematic YouTube Shorts visual for: ${scene.subtitleText.ifBlank { draft.title }}, vibrant lighting, no text"
            }
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    generatingPreviewSceneIds = it.generatingPreviewSceneIds + sceneId,
                    errorMessage = null
                )
            }
            aiDirectorRepository.generateSceneVisual(
                prompt = promptToUse,
                sceneIndex = sceneIndex,
                fallbackSubtitle = scene.subtitleText.ifBlank { draft.title },
                forceRegenerate = forceRegenerate
            ).onSuccess { uri ->
                mutateDraft { latestDraft ->
                    latestDraft.copy(
                        scenes = latestDraft.scenes.map { item ->
                            if (item.id == sceneId) {
                                item.copy(
                                    imagePrompt = promptToUse,
                                    previewImageUri = uri,
                                    previewGeneratedForPrompt = promptToUse
                                )
                            } else {
                                item
                            }
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.localizedMessage ?: "미리보기 이미지 생성에 실패했습니다.")
                }
            }
            _uiState.update {
                it.copy(generatingPreviewSceneIds = it.generatingPreviewSceneIds - sceneId)
            }
        }
    }

    fun translateDraftScenePromptToKorean(sceneId: String) {
        val current = _uiState.value
        val draft = current.storyboardDraft ?: return
        val scene = draft.scenes.firstOrNull { it.id == sceneId } ?: return
        if (sceneId in current.translatingPromptSceneIds) return
        val source = scene.imagePrompt.trim()
        if (source.isEmpty()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(translatingPromptSceneIds = it.translatingPromptSceneIds + sceneId)
            }
            aiDirectorRepository.translatePromptToKorean(source)
                .onSuccess { koreanText ->
                    mutateDraft { latestDraft ->
                        latestDraft.copy(
                            scenes = latestDraft.scenes.map { item ->
                                if (item.id == sceneId) item.copy(imagePromptKo = koreanText) else item
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(errorMessage = err.localizedMessage ?: "프롬프트 한글 번역에 실패했습니다.")
                    }
                }
            _uiState.update {
                it.copy(translatingPromptSceneIds = it.translatingPromptSceneIds - sceneId)
            }
        }
    }

    // =========================================================================
    // STAGE 2: CONFIRMED DRAFT -> AI IMAGE GENERATION & OPEN EDITOR
    // =========================================================================

    fun confirmDraftAndGenerateImages(onProjectReady: (String) -> Unit) {
        val current = _uiState.value
        val draft = current.storyboardDraft ?: return
        if (current.isBusy) return
        if (draft.scenes.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "최소 1개 이상의 컷이 필요합니다.") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isMaterializingImages = true,
                    generationStatus = "컨펌된 스토리보드로 비주얼을 생성하는 중...",
                    errorMessage = null
                )
            }

            val request = buildGenerationRequest(current)
            aiDirectorRepository.materializeProjectFromDraft(
                draft = draft,
                request = request,
                onStatusUpdate = { status ->
                    _uiState.update { it.copy(generationStatus = status) }
                }
            ).onSuccess { project ->
                projectRepository.saveProject(project)
                _uiState.update {
                    it.copy(
                        storyboardDraft = null,
                        revisionFeedback = "",
                        isMaterializingImages = false,
                        generationStatus = ""
                    )
                }
                onProjectReady(project.id)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isMaterializingImages = false,
                        generationStatus = "",
                        errorMessage = err.localizedMessage ?: "AI 이미지 생성 중 오류가 발생했습니다."
                    )
                }
            }
        }
    }

    private fun buildGenerationRequest(state: InputStudioUiState) = GenerationRequest(
        scenario = state.scenario.ifBlank { "첨부된 사진과 영상으로 멋진 브이로그 쇼츠 제작" },
        tone = state.selectedTone,
        targetDurationSec = state.targetDurationSec,
        attachedMedia = state.attachedMedia,
        bgmUri = state.bgmUri,
        bgmTitle = state.bgmTitle,
        autoFillMissingVisuals = state.autoFillMissingVisuals,
        enableTts = state.enableTts,
        researchContext = state.researchResult
    )

    private fun mutateDraft(transform: (StoryboardDraft) -> StoryboardDraft) {
        _uiState.update { state ->
            val currentDraft = state.storyboardDraft ?: return@update state
            state.copy(storyboardDraft = transform(currentDraft))
        }
    }
}
