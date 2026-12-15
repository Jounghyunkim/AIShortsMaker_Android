package com.shortsmaker.app.domain.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class ProjectMode(val label: String) {
    AI_GENERATED("AI 자동 생성"),
    DIRECT_EDIT("직접 편집")
}

@Serializable
enum class VisualFilter(val label: String) {
    NONE("원본"),
    VIVID("선명하게"),
    WARM("따뜻함"),
    COOL("쿨 톤"),
    VINTAGE("빈티지"),
    MONO("흑백"),
    DRAMATIC("시네마")
}

@Serializable
enum class MotionEffect(val label: String) {
    NONE("없음"),
    ZOOM_IN("줌 인"),
    ZOOM_OUT("줌 아웃"),
    PAN_LEFT("좌 패닝"),
    PAN_RIGHT("우 패닝"),
    KEN_BURNS("켄 번즈")
}

@Serializable
enum class SubtitlePosition(val label: String, val normalizedY: Float) {
    TOP("상단", 0.18f),
    CENTER("중앙", 0.50f),
    BOTTOM("하단", 0.76f)
}

@Serializable
enum class SubtitleFontStyle(val label: String) {
    BOLD_SANS("고딕 굵게"),
    SERIF("명조 감성"),
    MONOSPACE("모노 테크"),
    IMPACT("임팩트")
}

@Serializable
data class SubtitleStyle(
    val fontStyle: SubtitleFontStyle = SubtitleFontStyle.BOLD_SANS,
    val fontSizeSp: Float = 26f,
    val textColorHex: Long = 0xFFFFFFFF,
    val strokeColorHex: Long = 0xFF000000,
    val backgroundBox: Boolean = true,
    val position: SubtitlePosition = SubtitlePosition.BOTTOM
)

@Serializable
data class SceneItem(
    val id: String = UUID.randomUUID().toString(),
    val mediaUri: String = "",
    val isImage: Boolean = true,
    val sourceDurationMs: Long = 10_000L,
    val startMs: Long = 0L,
    val durationMs: Long = 3_500L,
    val subtitleText: String = "",
    val narrationText: String = "",
    val ttsAudioPath: String? = null,
    val effectType: MotionEffect = MotionEffect.ZOOM_IN,
    val visualFilter: VisualFilter = VisualFilter.NONE,
    val playbackSpeed: Float = 1.0f,
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
    val imagePrompt: String = "",
    val imagePromptKo: String = "",
    val isAiGeneratedMedia: Boolean = false
) {
    val endMs: Long
        get() = if (isImage) durationMs else (startMs + durationMs).coerceAtMost(sourceDurationMs.coerceAtLeast(1_000L))

    val effectiveDurationMs: Long
        get() = if (isImage) {
            durationMs.coerceAtLeast(500L)
        } else {
            val safeSpeed = playbackSpeed.coerceIn(0.5f, 2.0f)
            (durationMs.coerceAtLeast(500L) / safeSpeed).toLong().coerceAtLeast(300L)
        }
}

@Serializable
data class ShortsProject(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "새 쇼츠 프로젝트",
    val mode: ProjectMode = ProjectMode.AI_GENERATED,
    val scenario: String = "",
    val tone: ShortsTone = ShortsTone.TRENDY,
    val targetDurationSec: Int = 30,
    val hashtags: List<String> = emptyList(),
    val scenes: List<SceneItem> = emptyList(),
    val bgmUri: String? = null,
    val bgmTitle: String? = null,
    val bgmVolume: Float = 0.35f,
    val originalAudioVolume: Float = 0.85f,
    val ttsVolume: Float = 1.0f,
    val enableTts: Boolean = true,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val totalDurationMs: Long
        get() = scenes.sumOf { it.effectiveDurationMs }
}

@Serializable
enum class ShortsTone(val label: String, val promptHint: String) {
    TRENDY("트렌디·유쾌", "빠른 템포, 밈/트렌드 감성, 3초 이내 강력한 훅(Hook), 짧은 문장"),
    INFO_TIPS("정보·꿀팁", "명확한 번호 매기기, 실용적 핵심 요약, 신뢰감 있는 정보 전달"),
    EMOTIONAL("감성·브이로그", "서정적이고 따뜻한 문체, 여유로운 호흡, 여운이 남는 마무리"),
    STORYTELLING("스토리텔링", "기승전결 구조, 호기심 유발 오프닝, 반전이나 교훈으로 마무리"),
    REVIEW("리뷰·프로모션", "장단점 핵심 포인트, 강력한 CTA(구독/좋아요/댓글 유도)")
}

@Serializable
data class AttachedMedia(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val isImage: Boolean,
    val displayName: String,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val mimeType: String = ""
)

@Serializable
data class ResearchSource(
    val title: String = "",
    val url: String = ""
)

@Serializable
data class ResearchResult(
    val topic: String = "",
    val summary: String = "",
    val mustIncludeItems: List<String> = emptyList(),
    val keyFacts: List<String> = emptyList(),
    val actionableTips: List<String> = emptyList(),
    val hookIdeas: List<String> = emptyList(),
    val suggestedScenario: String = "",
    val sources: List<ResearchSource> = emptyList(),
    val usedGoogleSearch: Boolean = false
) {
    /**
     * Compact, structured context block passed to Stage-1 storyboard & image prompt generation.
     */
    fun toPromptContextBlock(): String = buildString {
        appendLine("- 리써치 주제: $topic")
        if (summary.isNotBlank()) appendLine("- 핵심 요약: $summary")
        if (mustIncludeItems.isNotEmpty()) {
            appendLine("- [★ 자막 필수 표기 항목 (순위·고유명사·핵심 수치 — 단 1개도 누락하지 말고 반드시 각 컷의 subtitleText에 그대로 표기!)]:")
            mustIncludeItems.forEach { item -> appendLine("  * $item") }
        }
        if (keyFacts.isNotEmpty()) {
            appendLine("- 검증된 핵심 지식/팩트:")
            keyFacts.forEachIndexed { i, f -> appendLine("  ${i + 1}. $f") }
        }
        if (actionableTips.isNotEmpty()) {
            appendLine("- 실전 꿀팁/포인트:")
            actionableTips.forEachIndexed { i, t -> appendLine("  ${i + 1}. $t") }
        }
        if (hookIdeas.isNotEmpty()) {
            appendLine("- 추천 오프닝 훅: ${hookIdeas.joinToString(" / ")}")
        }
    }.trim()
}

data class GenerationRequest(
    val scenario: String,
    val tone: ShortsTone,
    val targetDurationSec: Int,
    val attachedMedia: List<AttachedMedia>,
    val bgmUri: String? = null,
    val bgmTitle: String? = null,
    val autoFillMissingVisuals: Boolean = true,
    val enableTts: Boolean = true,
    val researchContext: ResearchResult? = null
)

/**
 * Stage 1 (Text-only) storyboard draft reviewed and edited by the user
 * BEFORE triggering expensive AI image generation in Stage 2.
 */
@Serializable
data class StoryboardSceneDraft(
    val id: String = UUID.randomUUID().toString(),
    val mediaIndex: Int = -1,
    val startMs: Long = 0L,
    val durationMs: Long = 3_500L,
    val subtitleText: String = "",
    val narrationText: String = "",
    val effectType: MotionEffect = MotionEffect.ZOOM_IN,
    val imagePrompt: String = "",
    val imagePromptKo: String = "",
    val useAiImage: Boolean = true,
    val previewImageUri: String? = null,
    val previewGeneratedForPrompt: String? = null
) {
    /**
     * True when a preview image was already generated for the current prompt so Stage 2
     * can reuse it without making a duplicate image-generation API call.
     */
    val hasReusablePreview: Boolean
        get() = !previewImageUri.isNullOrBlank() &&
            previewGeneratedForPrompt?.trim() == imagePrompt.trim()
}

@Serializable
data class StoryboardDraft(
    val title: String = "",
    val hashtags: List<String> = emptyList(),
    val scenes: List<StoryboardSceneDraft> = emptyList(),
    val revisionCount: Int = 1,
    val usedGeminiApi: Boolean = false
) {
    val totalDurationMs: Long
        get() = scenes.sumOf { it.durationMs.coerceAtLeast(1_000L) }

    fun reusablePreviewCount(attachedMediaCount: Int): Int = scenes.count { scene ->
        val hasAttached = scene.mediaIndex in 0 until attachedMediaCount
        !hasAttached && scene.useAiImage && scene.hasReusablePreview
    }

    fun estimatedAiImageCount(attachedMediaCount: Int): Int = scenes.count { scene ->
        val hasAttached = scene.mediaIndex in 0 until attachedMediaCount
        !hasAttached && scene.useAiImage && !scene.hasReusablePreview
    }
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Preparing(val message: String) : ExportUiState
    data class Exporting(val progressPercent: Int, val stage: String) : ExportUiState
    data class Completed(
        val outputFilePath: String,
        val galleryUriString: String?,
        val durationMs: Long,
        val fileSizeBytes: Long
    ) : ExportUiState
    data class Failed(val message: String) : ExportUiState
}
