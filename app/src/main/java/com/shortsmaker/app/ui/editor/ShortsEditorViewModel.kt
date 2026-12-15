package com.shortsmaker.app.ui.editor

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shortsmaker.app.domain.model.ExportUiState
import com.shortsmaker.app.domain.model.MotionEffect
import com.shortsmaker.app.domain.model.ProjectMode
import com.shortsmaker.app.domain.model.SceneItem
import com.shortsmaker.app.domain.model.ShortsProject
import com.shortsmaker.app.domain.model.SubtitleStyle
import com.shortsmaker.app.domain.model.VisualFilter
import com.shortsmaker.app.domain.repository.AiDirectorRepository
import com.shortsmaker.app.domain.repository.ProjectRepository
import com.shortsmaker.app.domain.repository.SettingsRepository
import com.shortsmaker.app.domain.repository.TtsEngine
import com.shortsmaker.app.media.MediaMetadataExtractor
import com.shortsmaker.app.media.ShortsMediaExporter
import com.shortsmaker.app.media.ShortsRenderEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class ShortsEditorUiState(
    val project: ShortsProject? = null,
    val selectedSceneId: String? = null,
    val isPlaying: Boolean = false,
    val isRegeneratingVisual: Boolean = false,
    val isTranslatingPrompt: Boolean = false,
    val exportState: ExportUiState = ExportUiState.Idle,
    val snackbarMessage: String? = null
) {
    val selectedScene: SceneItem?
        get() = project?.scenes?.firstOrNull { it.id == selectedSceneId }
            ?: project?.scenes?.firstOrNull()

    val selectedSceneIndex: Int
        get() = project?.scenes?.indexOfFirst { it.id == selectedScene?.id }?.coerceAtLeast(0) ?: 0
}

@HiltViewModel
class ShortsEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val projectRepository: ProjectRepository,
    private val aiDirectorRepository: AiDirectorRepository,
    private val mediaMetadataExtractor: MediaMetadataExtractor,
    private val renderEngine: ShortsRenderEngine,
    private val mediaExporter: ShortsMediaExporter,
    private val ttsEngine: TtsEngine,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val projectId: String = checkNotNull(savedStateHandle["projectId"])

    private val _uiState = MutableStateFlow(ShortsEditorUiState())
    val uiState: StateFlow<ShortsEditorUiState> = _uiState.asStateFlow()

    private var exportJob: Job? = null

    init {
        viewModelScope.launch {
            val loaded = projectRepository.getProjectById(projectId)
            if (loaded != null) {
                _uiState.update {
                    it.copy(
                        project = loaded,
                        selectedSceneId = loaded.scenes.firstOrNull()?.id
                    )
                }
            }
        }
    }

    fun selectScene(sceneId: String) {
        _uiState.update { it.copy(selectedSceneId = sceneId) }
    }

    fun setPlaying(playing: Boolean) {
        _uiState.update { it.copy(isPlaying = playing) }
        if (!playing) {
            ttsEngine.stopPreview()
        }
    }

    fun updateProjectTitle(title: String) {
        mutateProject { it.copy(title = title) }
    }

    fun updateScene(updated: SceneItem) {
        mutateProject { project ->
            project.copy(
                scenes = project.scenes.map { if (it.id == updated.id) updated else it }
            )
        }
    }

    fun applySubtitleStyleToAllScenes(style: SubtitleStyle) {
        mutateProject { project ->
            project.copy(
                scenes = project.scenes.map { it.copy(subtitleStyle = style) }
            )
        }
        showMessage("현재 자막 스타일을 모든 씬에 적용했습니다.")
    }

    fun applyEffectsToAllScenes(effectType: MotionEffect, visualFilter: VisualFilter) {
        mutateProject { project ->
            project.copy(
                scenes = project.scenes.map {
                    it.copy(effectType = effectType, visualFilter = visualFilter)
                }
            )
        }
        showMessage("현재 모션(${effectType.label})과 필터(${visualFilter.label})를 모든 클립에 적용했습니다.")
    }

    fun splitSelectedScene() {
        val current = _uiState.value.project ?: return
        val scene = _uiState.value.selectedScene ?: return
        val index = current.scenes.indexOfFirst { it.id == scene.id }
        if (index < 0) return

        if (scene.durationMs < 1_600L) {
            showMessage("분할하려면 클립 길이가 최소 1.6초 이상이어야 합니다.")
            return
        }

        val firstHalfMs = scene.durationMs / 2L
        val secondHalfMs = scene.durationMs - firstHalfMs

        val firstPart = scene.copy(durationMs = firstHalfMs)
        val secondPart = scene.copy(
            id = UUID.randomUUID().toString(),
            startMs = if (scene.isImage) 0L else scene.startMs + firstHalfMs,
            durationMs = secondHalfMs
        )

        val updatedList = current.scenes.toMutableList().apply {
            set(index, firstPart)
            add(index + 1, secondPart)
        }
        persistAndEmit(current.copy(scenes = updatedList), selectId = secondPart.id)
        showMessage("클립을 2개 구간으로 분할했습니다.")
    }

    fun resetSelectedClipTrim() {
        val scene = _uiState.value.selectedScene ?: return
        if (scene.isImage) return
        updateScene(
            scene.copy(
                startMs = 0L,
                durationMs = scene.sourceDurationMs.coerceAtLeast(1_000L)
            )
        )
        showMessage("원본 영상 전체 길이로 복원했습니다.")
    }

    fun moveScene(fromIndex: Int, toIndex: Int) {
        mutateProject { project ->
            val list = project.scenes.toMutableList()
            if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
                return@mutateProject project
            }
            val item = list.removeAt(fromIndex)
            list.add(toIndex, item)
            project.copy(scenes = list)
        }
    }

    fun duplicateScene(sceneId: String) {
        val current = _uiState.value.project ?: return
        val index = current.scenes.indexOfFirst { it.id == sceneId }
        if (index < 0) return
        val clone = current.scenes[index].copy(id = UUID.randomUUID().toString())
        val updatedList = current.scenes.toMutableList().apply { add(index + 1, clone) }
        persistAndEmit(current.copy(scenes = updatedList), selectId = clone.id)
    }

    fun deleteScene(sceneId: String) {
        val current = _uiState.value.project ?: return
        if (current.scenes.size <= 1) {
            showMessage("최소 1개의 씬은 유지되어야 합니다.")
            return
        }
        val idx = current.scenes.indexOfFirst { it.id == sceneId }
        val remaining = current.scenes.filterNot { it.id == sceneId }
        val nextSelected = remaining.getOrNull(idx.coerceAtMost(remaining.lastIndex))?.id
        persistAndEmit(current.copy(scenes = remaining), selectId = nextSelected)
    }

    fun addMediaScenes(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val current = _uiState.value.project ?: return@launch
            val isDirect = current.mode == ProjectMode.DIRECT_EDIT
            val newScenes = uris.mapNotNull { uri ->
                runCatching { mediaMetadataExtractor.importVisualMedia(uri) }.getOrNull()?.let { media ->
                    val defaultDuration = if (media.isImage) {
                        3_000L
                    } else if (isDirect) {
                        media.durationMs.coerceAtLeast(1_000L)
                    } else {
                        media.durationMs.coerceIn(2_000L, 6_000L)
                    }
                    SceneItem(
                        id = UUID.randomUUID().toString(),
                        mediaUri = media.uri,
                        isImage = media.isImage,
                        sourceDurationMs = if (media.isImage) 15_000L else media.durationMs.coerceAtLeast(1_000L),
                        startMs = 0L,
                        durationMs = defaultDuration,
                        subtitleText = if (isDirect) "" else "새 장면 자막을 입력하세요",
                        narrationText = "",
                        effectType = if (isDirect) MotionEffect.NONE else MotionEffect.ZOOM_IN
                    )
                }
            }
            if (newScenes.isNotEmpty()) {
                val updated = current.copy(scenes = current.scenes + newScenes)
                persistAndEmit(updated, selectId = newScenes.first().id)
            }
        }
    }

    fun addAiScene(
        promptInput: String,
        subtitleInput: String = "",
        durationMs: Long = 3_000L,
        motionEffect: MotionEffect = MotionEffect.KEN_BURNS,
        insertAfterSelected: Boolean = true
    ) {
        val current = _uiState.value.project ?: return
        val anchorIndex = _uiState.value.selectedSceneIndex
        val insertIndex = if (insertAfterSelected && current.scenes.isNotEmpty()) {
            (anchorIndex + 1).coerceIn(0, current.scenes.size)
        } else {
            current.scenes.size
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isRegeneratingVisual = true) }
            val userPrompt = promptInput.trim()
            val finalPrompt = if (userPrompt.isNotEmpty()) {
                "Vertical 9:16 cinematic YouTube Shorts visual: $userPrompt, ultra crisp, vibrant studio lighting, no embedded text"
            } else {
                "Vertical 9:16 dynamic YouTube Shorts visual matching: ${current.title}, cinematic lighting, no embedded text"
            }

            aiDirectorRepository.generateSceneVisual(
                prompt = finalPrompt,
                sceneIndex = insertIndex,
                fallbackSubtitle = subtitleInput.ifBlank { userPrompt.ifBlank { "AI 장면 ${insertIndex + 1}" } }
            ).onSuccess { uri ->
                val latestProject = _uiState.value.project ?: current
                val safeInsertIndex = insertIndex.coerceIn(0, latestProject.scenes.size)
                val newScene = SceneItem(
                    id = UUID.randomUUID().toString(),
                    mediaUri = uri,
                    isImage = true,
                    sourceDurationMs = 15_000L,
                    startMs = 0L,
                    durationMs = durationMs.coerceIn(1_000L, 15_000L),
                    subtitleText = subtitleInput.trim(),
                    narrationText = subtitleInput.trim(),
                    effectType = motionEffect,
                    imagePrompt = userPrompt.ifBlank { finalPrompt },
                    isAiGeneratedMedia = true
                )
                val updatedScenes = latestProject.scenes.toMutableList().apply {
                    add(safeInsertIndex, newScene)
                }
                persistAndEmit(latestProject.copy(scenes = updatedScenes), selectId = newScene.id)
                showMessage("새 AI 장면을 #${safeInsertIndex + 1} 위치에 끼워 넣었습니다.")
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "AI 장면 생성에 실패했습니다.")
            }
            _uiState.update { it.copy(isRegeneratingVisual = false) }
        }
    }

    fun replaceSelectedSceneMedia(uri: Uri?) {
        if (uri == null) return
        val scene = _uiState.value.selectedScene ?: return
        viewModelScope.launch {
            runCatching { mediaMetadataExtractor.importVisualMedia(uri) }
                .onSuccess { media ->
                    val newDuration = if (media.isImage) {
                        scene.durationMs
                    } else {
                        scene.durationMs.coerceAtMost(media.durationMs.coerceAtLeast(1_500L))
                    }
                    updateScene(
                        scene.copy(
                            mediaUri = media.uri,
                            isImage = media.isImage,
                            sourceDurationMs = if (media.isImage) 15_000L else media.durationMs.coerceAtLeast(1_500L),
                            startMs = 0L,
                            durationMs = newDuration,
                            isAiGeneratedMedia = false
                        )
                    )
                }
                .onFailure {
                    showMessage("미디어를 교체하지 못했습니다.")
                }
        }
    }

    fun regenerateSelectedSceneVisual() {
        val project = _uiState.value.project ?: return
        val scene = _uiState.value.selectedScene ?: return
        val idx = _uiState.value.selectedSceneIndex

        viewModelScope.launch {
            _uiState.update { it.copy(isRegeneratingVisual = true) }
            val prompt = scene.imagePrompt.ifBlank {
                "Vertical 9:16 modern YouTube Shorts illustration for: ${scene.subtitleText}"
            }
            aiDirectorRepository.generateSceneVisual(
                prompt = prompt,
                sceneIndex = idx,
                fallbackSubtitle = scene.subtitleText,
                forceRegenerate = true
            ).onSuccess { newUri ->
                updateScene(
                    scene.copy(
                        mediaUri = newUri,
                        isImage = true,
                        startMs = 0L,
                        isAiGeneratedMedia = true
                    )
                )
                showMessage("씬 ${idx + 1}의 비주얼을 새로 생성했습니다.")
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "AI 이미지 생성에 실패했습니다.")
            }
            _uiState.update { it.copy(isRegeneratingVisual = false) }
        }
    }

    fun translateSelectedScenePromptToKorean() {
        val scene = _uiState.value.selectedScene ?: return
        val source = scene.imagePrompt.trim()
        if (source.isEmpty() || _uiState.value.isTranslatingPrompt) return

        viewModelScope.launch {
            _uiState.update { it.copy(isTranslatingPrompt = true) }
            aiDirectorRepository.translatePromptToKorean(source)
                .onSuccess { ko ->
                    val latest = _uiState.value.project?.scenes?.firstOrNull { it.id == scene.id } ?: scene
                    updateScene(latest.copy(imagePromptKo = ko))
                }
                .onFailure { err ->
                    showMessage(err.localizedMessage ?: "프롬프트 한글 번역에 실패했습니다.")
                }
            _uiState.update { it.copy(isTranslatingPrompt = false) }
        }
    }

    fun onBgmPicked(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            runCatching { mediaMetadataExtractor.importAudioMedia(uri) }
                .onSuccess { (localUri, name) ->
                    mutateProject { it.copy(bgmUri = localUri, bgmTitle = name) }
                    showMessage("BGM 설정됨: $name")
                }
                .onFailure {
                    showMessage("BGM 파일을 불러오지 못했습니다.")
                }
        }
    }

    fun clearBgm() {
        mutateProject { it.copy(bgmUri = null, bgmTitle = null) }
    }

    fun updateBgmVolume(volume: Float) {
        mutateProject { it.copy(bgmVolume = volume.coerceIn(0f, 1f)) }
    }

    fun updateOriginalAudioVolume(volume: Float) {
        mutateProject { it.copy(originalAudioVolume = volume.coerceIn(0f, 1f)) }
    }

    fun updateTtsEnabled(enabled: Boolean) {
        mutateProject { it.copy(enableTts = enabled) }
    }

    fun updateTtsVolume(volume: Float) {
        mutateProject { it.copy(ttsVolume = volume.coerceIn(0f, 1f)) }
    }

    fun previewSelectedSceneTts() {
        val scene = _uiState.value.selectedScene ?: return
        val script = scene.narrationText.ifBlank { scene.subtitleText }
        if (script.isBlank()) {
            showMessage("미리 들을 내레이션 텍스트가 없습니다.")
            return
        }
        speakSceneTts(scene)
    }

    fun speakSceneTts(scene: SceneItem) {
        val script = scene.narrationText.ifBlank { scene.subtitleText }.trim()
        if (script.isEmpty()) {
            ttsEngine.stopPreview()
            return
        }
        viewModelScope.launch {
            val rate = settingsRepository.getSettings().defaultTtsSpeechRate
            ttsEngine.speakPreview(script, rate)
        }
    }

    fun stopTtsPreview() {
        ttsEngine.stopPreview()
    }

    fun startExport() {
        val project = _uiState.value.project ?: return
        setPlaying(false)
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            projectRepository.saveProject(project)
            renderEngine.exportShorts(project).collect { state ->
                _uiState.update { it.copy(exportState = state) }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _uiState.update { it.copy(exportState = ExportUiState.Idle) }
    }

    fun dismissExportSheet() {
        if (_uiState.value.exportState is ExportUiState.Exporting ||
            _uiState.value.exportState is ExportUiState.Preparing
        ) {
            return
        }
        _uiState.update { it.copy(exportState = ExportUiState.Idle) }
    }

    fun createShareIntent(preferYouTube: Boolean): Intent? {
        val completed = _uiState.value.exportState as? ExportUiState.Completed ?: return null
        val project = _uiState.value.project ?: return null
        return mediaExporter.buildShareIntent(
            outputFilePath = completed.outputFilePath,
            galleryUriString = completed.galleryUriString,
            title = project.title,
            hashtags = project.hashtags,
            preferYouTube = preferYouTube
        )
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    private fun mutateProject(transform: (ShortsProject) -> ShortsProject) {
        val current = _uiState.value.project ?: return
        val updated = transform(current)
        persistAndEmit(updated)
    }

    private fun persistAndEmit(project: ShortsProject, selectId: String? = _uiState.value.selectedSceneId) {
        _uiState.update {
            it.copy(
                project = project,
                selectedSceneId = selectId ?: project.scenes.firstOrNull()?.id
            )
        }
        viewModelScope.launch {
            projectRepository.saveProject(project)
        }
    }

    override fun onCleared() {
        super.onCleared()
        exportJob?.cancel()
        ttsEngine.stopPreview()
    }
}
