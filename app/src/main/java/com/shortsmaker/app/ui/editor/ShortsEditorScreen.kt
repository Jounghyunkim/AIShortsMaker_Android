package com.shortsmaker.app.ui.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortsmaker.app.domain.model.ProjectMode
import com.shortsmaker.app.ui.editor.components.AddAiSceneDialog
import com.shortsmaker.app.ui.editor.components.FullscreenPreviewDialog
import com.shortsmaker.app.ui.editor.components.SceneInspectorPanel
import com.shortsmaker.app.ui.editor.components.ShortsPreviewPlayer
import com.shortsmaker.app.ui.editor.components.TimelineSceneStrip
import com.shortsmaker.app.ui.export.ExportSheet
import com.shortsmaker.app.ui.theme.ShortsCrimson

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortsEditorScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ShortsEditorViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddAiSceneDialog by remember { mutableStateOf(false) }
    var showFullscreenPreview by remember { mutableStateOf(false) }

    val addMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        viewModel.addMediaScenes(uris)
    }

    val replaceMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        viewModel.replaceSelectedSceneMedia(uri)
    }

    val bgmLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        viewModel.onBgmPicked(uri)
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "뒤로가기")
                    }
                },
                title = {
                    Text(
                        text = uiState.project?.title ?: "쇼츠 편집기",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "설정")
                    }
                    Button(
                        onClick = viewModel::startExport,
                        enabled = uiState.project?.scenes?.isNotEmpty() == true,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ShortsCrimson),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("MP4 내보내기", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            )
        }
    ) { innerPadding ->
        val project = uiState.project
        if (project == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = ShortsCrimson)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            if (uiState.isRegeneratingVisual) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LinearProgressIndicator(
                        color = ShortsCrimson,
                        modifier = Modifier.weight(1f).height(4.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "AI 장면 생성 중...",
                        style = MaterialTheme.typography.labelSmall,
                        color = ShortsCrimson
                    )
                }
            }

            // When the soft keyboard is up, collapse the tall preview & timeline so the
            // prompt/subtitle/narration text field stays 100% visible above the keypad.
            AnimatedVisibility(visible = !isImeVisible) {
                Column {
                    // 1. Top 9:16 Real-Time Preview Player
                    ShortsPreviewPlayer(
                        project = project,
                        selectedScene = uiState.selectedScene,
                        selectedSceneIndex = uiState.selectedSceneIndex,
                        isPlaying = uiState.isPlaying,
                        onPlayingChange = viewModel::setPlaying,
                        onSelectScene = viewModel::selectScene,
                        onFullscreenClick = {
                            viewModel.setPlaying(false)
                            showFullscreenPreview = true
                        }
                    )

                    Spacer(Modifier.height(4.dp))

                    // 2. Middle Drag-and-Drop Reorderable Timeline Strip
                    TimelineSceneStrip(
                        scenes = project.scenes,
                        selectedSceneId = uiState.selectedScene?.id,
                        isDirectMode = project.mode == ProjectMode.DIRECT_EDIT,
                        onSelectScene = viewModel::selectScene,
                        onMoveScene = viewModel::moveScene,
                        onDuplicateScene = viewModel::duplicateScene,
                        onDeleteScene = viewModel::deleteScene,
                        onAddMediaClick = {
                            addMediaLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        onAddAiSceneClick = { showAddAiSceneDialog = true }
                    )

                    Spacer(Modifier.height(6.dp))
                }
            }

            if (isImeVisible) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "클립 #${uiState.selectedSceneIndex + 1}/${project.scenes.size} 텍스트 입력 중",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Rounded.KeyboardHide, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("키보드 닫기", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // 3. Bottom Tabbed Scene & Audio Inspector
            uiState.selectedScene?.let { currentScene ->
                SceneInspectorPanel(
                    project = project,
                    scene = currentScene,
                    isRegeneratingVisual = uiState.isRegeneratingVisual,
                    isTranslatingPrompt = uiState.isTranslatingPrompt,
                    onUpdateScene = viewModel::updateScene,
                    onApplyStyleToAll = viewModel::applySubtitleStyleToAllScenes,
                    onApplyEffectsToAll = viewModel::applyEffectsToAllScenes,
                    onSplitSceneClick = viewModel::splitSelectedScene,
                    onResetTrimClick = viewModel::resetSelectedClipTrim,
                    onReplaceMediaClick = {
                        replaceMediaLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    onRegenerateAiVisualClick = viewModel::regenerateSelectedSceneVisual,
                    onTranslatePromptToKoreanClick = viewModel::translateSelectedScenePromptToKorean,
                    onPickBgmClick = { bgmLauncher.launch(arrayOf("audio/*")) },
                    onClearBgmClick = viewModel::clearBgm,
                    onBgmVolumeChange = viewModel::updateBgmVolume,
                    onOriginalVolumeChange = viewModel::updateOriginalAudioVolume,
                    onTtsEnabledChange = viewModel::updateTtsEnabled,
                    onTtsVolumeChange = viewModel::updateTtsVolume,
                    onPreviewTtsClick = viewModel::previewSelectedSceneTts,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Add AI Scene Dialog (inserts a brand-new AI clip without modifying existing clips)
    if (showAddAiSceneDialog) {
        val currentProject = uiState.project
        AddAiSceneDialog(
            selectedSceneNumber = uiState.selectedSceneIndex + 1,
            totalScenes = currentProject?.scenes?.size ?: 0,
            onDismiss = { showAddAiSceneDialog = false },
            onConfirm = { prompt, subtitle, durationMs, motionEffect, insertAfterSelected ->
                showAddAiSceneDialog = false
                viewModel.addAiScene(
                    promptInput = prompt,
                    subtitleInput = subtitle,
                    durationMs = durationMs,
                    motionEffect = motionEffect,
                    insertAfterSelected = insertAfterSelected
                )
            }
        )
    }

    // Fullscreen Real-Scale Shorts Preview Overlay (rendered in Activity window for exact insets)
    if (showFullscreenPreview) {
        uiState.project?.let { currentProject ->
            FullscreenPreviewDialog(
                project = currentProject,
                initialSceneIndex = uiState.selectedSceneIndex,
                onSpeakSceneTts = viewModel::speakSceneTts,
                onStopTts = viewModel::stopTtsPreview,
                onDismiss = { lastSceneId ->
                    showFullscreenPreview = false
                    lastSceneId?.let(viewModel::selectScene)
                }
            )
        }
    }
    }

    // Export Progress & YouTube Shorts Share Bottom Sheet
    ExportSheet(
        exportState = uiState.exportState,
        onCancel = viewModel::cancelExport,
        onDismiss = viewModel::dismissExportSheet,
        onShareYouTube = {
            viewModel.createShareIntent(preferYouTube = true)?.let { intent ->
                context.startActivity(intent)
            }
        },
        onShareOther = {
            viewModel.createShareIntent(preferYouTube = false)?.let { intent ->
                context.startActivity(intent)
            }
        },
        onRetry = viewModel::startExport
    )
}
