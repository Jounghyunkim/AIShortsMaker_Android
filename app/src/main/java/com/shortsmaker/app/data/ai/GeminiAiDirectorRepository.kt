package com.shortsmaker.app.data.ai

import android.content.Context
import android.net.Uri
import android.util.Log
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
import com.shortsmaker.app.domain.model.SubtitleStyle
import com.shortsmaker.app.domain.repository.AiDirectorRepository
import com.shortsmaker.app.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
internal data class AiStoryboardDto(
    val title: String,
    val hashtags: List<String> = emptyList(),
    val scenes: List<AiSceneDto> = emptyList()
)

@Serializable
internal data class AiSceneDto(
    val mediaIndex: Int = -1,
    val startMs: Long = 0L,
    val durationMs: Long = 3_500L,
    val subtitleText: String = "",
    val narrationText: String = "",
    val effectType: String = "ZOOM_IN",
    val imagePrompt: String = "",
    val imagePromptKo: String = ""
)

@Serializable
internal data class PromptTranslationDto(
    val korean: String = ""
)

@Serializable
internal data class AiResearchDto(
    val summary: String = "",
    val mustIncludeItems: List<String> = emptyList(),
    val keyFacts: List<String> = emptyList(),
    val actionableTips: List<String> = emptyList(),
    val hookIdeas: List<String> = emptyList(),
    val suggestedScenario: String = ""
)

@Singleton
class GeminiAiDirectorRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val geminiClient: GeminiInteractionsClient,
    private val settingsRepository: SettingsRepository,
    private val proceduralCardGenerator: ProceduralCardGenerator,
    private val json: Json
) : AiDirectorRepository {

    private val cacheMutex = Mutex()
    private val generatedMediaDir: File by lazy {
        File(context.filesDir, "generated_media").apply { mkdirs() }
    }
    private val cacheIndexFile: File by lazy {
        File(generatedMediaDir, "prompt_image_cache.json")
    }

    override suspend fun researchTopic(
        topic: String,
        tone: ShortsTone,
        targetDurationSec: Int,
        onStatusUpdate: (String) -> Unit
    ): Result<ResearchResult> = runCatching {
        val cleanTopic = topic.trim()
        require(cleanTopic.isNotEmpty()) { "리써치할 주제를 입력해 주세요." }

        val settings = settingsRepository.getSettings()
        if (settings.hasApiKey) {
            onStatusUpdate("Google 검색 기반으로 최신 지식·꿀팁·기술 자료를 리써치 중...")
            val prompt = buildResearchPrompt(cleanTopic, tone, targetDurationSec)
            val schema = researchJsonSchema()

            // Try real-time Google Search grounded structured output first; fall back to standard LLM if tool unsupported
            val grounded = runCatching {
                geminiClient.generateStructuredJsonWithSearch(
                    apiKey = settings.geminiApiKey,
                    model = settings.textModel,
                    prompt = prompt,
                    schema = schema
                )
            }

            if (grounded.isSuccess) {
                val resp = grounded.getOrThrow()
                val dto = json.decodeFromString<AiResearchDto>(sanitizeJson(resp.jsonText))
                Log.i(
                    "ShortsResearch",
                    "Google Search research succeeded! mustInclude=${dto.mustIncludeItems.size}, facts=${dto.keyFacts.size}, sources=${resp.citations.size}"
                )
                return@runCatching ResearchResult(
                    topic = cleanTopic,
                    summary = dto.summary.trim(),
                    mustIncludeItems = dto.mustIncludeItems.map { it.trim() }.filter { it.isNotEmpty() },
                    keyFacts = dto.keyFacts.map { it.trim() }.filter { it.isNotEmpty() },
                    actionableTips = dto.actionableTips.map { it.trim() }.filter { it.isNotEmpty() },
                    hookIdeas = dto.hookIdeas.map { it.trim() }.filter { it.isNotEmpty() },
                    suggestedScenario = dto.suggestedScenario.trim(),
                    sources = resp.citations,
                    usedGoogleSearch = true
                )
            } else {
                Log.w("ShortsResearch", "Google Search tool failed, falling back to plain Gemini: ${grounded.exceptionOrNull()?.message}")
            }

            onStatusUpdate("Gemini 지식 베이스로 주제를 심층 정리하는 중...")
            val plain = runCatching {
                val raw = geminiClient.generateStructuredJson(
                    apiKey = settings.geminiApiKey,
                    model = settings.textModel,
                    prompt = prompt,
                    schema = schema
                )
                json.decodeFromString<AiResearchDto>(sanitizeJson(raw))
            }.onFailure { err ->
                Log.e("ShortsResearch", "Plain Gemini research also failed: ${err.message}", err)
            }.getOrNull()

            if (plain != null) {
                return@runCatching ResearchResult(
                    topic = cleanTopic,
                    summary = plain.summary.trim(),
                    mustIncludeItems = plain.mustIncludeItems.map { it.trim() }.filter { it.isNotEmpty() },
                    keyFacts = plain.keyFacts.map { it.trim() }.filter { it.isNotEmpty() },
                    actionableTips = plain.actionableTips.map { it.trim() }.filter { it.isNotEmpty() },
                    hookIdeas = plain.hookIdeas.map { it.trim() }.filter { it.isNotEmpty() },
                    suggestedScenario = plain.suggestedScenario.trim(),
                    sources = emptyList(),
                    usedGoogleSearch = false
                )
            }
        }

        // Local structured fallback when API key is not configured
        onStatusUpdate("로컬 리써치 구조화 가이드를 생성하는 중...")
        buildLocalResearchFallback(cleanTopic, tone, targetDurationSec)
    }

    override suspend fun generateStoryboardDraft(
        request: GenerationRequest,
        previousDraft: StoryboardDraft?,
        revisionFeedback: String,
        onStatusUpdate: (String) -> Unit
    ): Result<StoryboardDraft> = runCatching {
        val settings = settingsRepository.getSettings()
        var usedGemini = false

        val dto: AiStoryboardDto = if (settings.hasApiKey) {
            onStatusUpdate(
                if (previousDraft == null) {
                    "Gemini AI가 텍스트 스토리보드와 이미지 프롬프트를 기획하는 중..."
                } else {
                    "수정 요청을 반영해 텍스트 스토리보드를 다시 기획하는 중..."
                }
            )
            runCatching {
                val prompt = buildDirectorPrompt(request, previousDraft, revisionFeedback)
                val rawJson = geminiClient.generateStructuredJson(
                    apiKey = settings.geminiApiKey,
                    model = settings.textModel,
                    prompt = prompt,
                    schema = storyboardJsonSchema()
                )
                usedGemini = true
                json.decodeFromString<AiStoryboardDto>(sanitizeJson(rawJson))
            }.getOrElse { error ->
                onStatusUpdate("Gemini 응답 오류로 로컬 스토리보드 기획기로 전환합니다 (${error.message?.take(40)})")
                buildSmartLocalStoryboard(request, revisionFeedback)
            }
        } else {
            onStatusUpdate("로컬 스마트 AI 기획기가 텍스트 스토리보드를 구성하는 중...")
            buildSmartLocalStoryboard(request, revisionFeedback)
        }

        val modelKey = if (settings.hasApiKey) settings.imageModel else "local_card"
        val sceneDrafts = dto.scenes.mapIndexed { index, sceneDto ->
            val cleanSubtitle = sceneDto.subtitleText.trim().ifBlank { "장면 ${index + 1}" }
            val cleanNarration = sceneDto.narrationText.trim().ifBlank { cleanSubtitle }
            val validMediaIndex = if (sceneDto.mediaIndex in request.attachedMedia.indices) {
                sceneDto.mediaIndex
            } else {
                -1
            }
            val cleanPrompt = sceneDto.imagePrompt.trim().ifBlank {
                "Vertical 9:16 cinematic YouTube Shorts visual for: $cleanSubtitle, vibrant lighting, ultra crisp, no text"
            }
            val cleanPromptKo = sceneDto.imagePromptKo.trim().ifBlank {
                "9:16 세로 시네마틱 화면: $cleanSubtitle (선명한 스튜디오 조명, 텍스트 없음)"
            }

            // Automatically attach any previously generated image for the exact same prompt
            val cachedUri = if (validMediaIndex == -1) {
                findCachedImageUri(cleanPrompt, modelKey)
            } else {
                null
            }

            StoryboardSceneDraft(
                id = UUID.randomUUID().toString(),
                mediaIndex = validMediaIndex,
                startMs = sceneDto.startMs.coerceAtLeast(0L),
                durationMs = sceneDto.durationMs.coerceIn(1_500L, 12_000L),
                subtitleText = cleanSubtitle,
                narrationText = cleanNarration,
                effectType = parseMotionEffect(sceneDto.effectType),
                imagePrompt = cleanPrompt,
                imagePromptKo = cleanPromptKo,
                useAiImage = (validMediaIndex == -1) && request.autoFillMissingVisuals,
                previewImageUri = cachedUri,
                previewGeneratedForPrompt = if (cachedUri != null) cleanPrompt else null
            )
        }

        val resolvedTitle = dto.title.trim().ifBlank {
            request.scenario.trim().lines().firstOrNull()?.take(24).orEmpty().ifBlank { "AI 쇼츠 프로젝트" }
        }

        StoryboardDraft(
            title = resolvedTitle,
            hashtags = dto.hashtags.map { it.trim() }.filter { it.isNotEmpty() }
                .ifEmpty { listOf("#Shorts", "#AI쇼츠", "#ShortsMaker") },
            scenes = sceneDrafts,
            revisionCount = (previousDraft?.revisionCount ?: 0) + 1,
            usedGeminiApi = usedGemini
        )
    }

    override suspend fun materializeProjectFromDraft(
        draft: StoryboardDraft,
        request: GenerationRequest,
        onStatusUpdate: (String) -> Unit
    ): Result<ShortsProject> = runCatching {
        require(draft.scenes.isNotEmpty()) { "최소 1개 이상의 스토리보드 컷이 필요합니다." }

        val newImagesToGenerate = draft.estimatedAiImageCount(request.attachedMedia.size)
        var generatedAiIndex = 0
        val resolvedScenes = mutableListOf<SceneItem>()

        draft.scenes.forEachIndexed { index, sceneDraft ->
            val clampedDuration = sceneDraft.durationMs.coerceIn(1_000L, 15_000L)
            val attached = sceneDraft.mediaIndex.takeIf { it in request.attachedMedia.indices }
                ?.let { request.attachedMedia[it] }

            val cleanSubtitle = sceneDraft.subtitleText.trim()
            val cleanNarration = sceneDraft.narrationText.trim().ifBlank { cleanSubtitle }

            if (attached != null) {
                val sourceDuration = if (attached.isImage) {
                    15_000L
                } else {
                    attached.durationMs.coerceAtLeast(1_500L)
                }
                val safeStart = if (attached.isImage) {
                    0L
                } else {
                    sceneDraft.startMs.coerceIn(0L, (sourceDuration - 1_000L).coerceAtLeast(0L))
                }
                val safeDuration = if (attached.isImage) {
                    clampedDuration
                } else {
                    clampedDuration.coerceAtMost((sourceDuration - safeStart).coerceAtLeast(1_000L))
                }

                resolvedScenes += SceneItem(
                    id = UUID.randomUUID().toString(),
                    mediaUri = attached.uri,
                    isImage = attached.isImage,
                    sourceDurationMs = sourceDuration,
                    startMs = safeStart,
                    durationMs = safeDuration,
                    subtitleText = cleanSubtitle,
                    narrationText = cleanNarration,
                    effectType = sceneDraft.effectType,
                    subtitleStyle = SubtitleStyle(),
                    imagePrompt = sceneDraft.imagePrompt,
                    imagePromptKo = sceneDraft.imagePromptKo,
                    isAiGeneratedMedia = false
                )
            } else {
                val promptToUse = sceneDraft.imagePrompt.trim().ifBlank {
                    "Vertical 9:16 cinematic YouTube Shorts visual for: ${cleanSubtitle.ifBlank { draft.title }}, vibrant lighting, ultra crisp, no text"
                }

                val mediaUri = when {
                    !sceneDraft.useAiImage -> {
                        onStatusUpdate("컷 #${index + 1} 스튜디오 배경 생성 중...")
                        proceduralCardGenerator.generateBackdropImage(index, cleanSubtitle.ifBlank { promptToUse }).toString()
                    }
                    sceneDraft.hasReusablePreview && isLocalUriExisting(sceneDraft.previewImageUri) -> {
                        onStatusUpdate("컷 #${index + 1} 미리 생성된 이미지 재사용 중 (중복 생성 생략)...")
                        sceneDraft.previewImageUri!!
                    }
                    else -> {
                        generatedAiIndex++
                        val totalDenom = maxOf(newImagesToGenerate, generatedAiIndex)
                        onStatusUpdate("AI 이미지 생성 중 ($generatedAiIndex/$totalDenom) · 컷 #${index + 1}...")
                        generateSceneVisual(
                            prompt = promptToUse,
                            sceneIndex = index,
                            fallbackSubtitle = cleanSubtitle.ifBlank { draft.title },
                            forceRegenerate = false
                        ).getOrElse {
                            proceduralCardGenerator.generateBackdropImage(index, cleanSubtitle).toString()
                        }
                    }
                }

                resolvedScenes += SceneItem(
                    id = UUID.randomUUID().toString(),
                    mediaUri = mediaUri,
                    isImage = true,
                    sourceDurationMs = 15_000L,
                    startMs = 0L,
                    durationMs = clampedDuration,
                    subtitleText = cleanSubtitle,
                    narrationText = cleanNarration,
                    effectType = sceneDraft.effectType,
                    subtitleStyle = SubtitleStyle(),
                    imagePrompt = promptToUse,
                    imagePromptKo = sceneDraft.imagePromptKo,
                    isAiGeneratedMedia = sceneDraft.useAiImage
                )
            }
        }

        ShortsProject(
            id = UUID.randomUUID().toString(),
            title = draft.title.trim().ifBlank { request.scenario.take(22).ifBlank { "AI 쇼츠 프로젝트" } },
            mode = ProjectMode.AI_GENERATED,
            scenario = request.scenario,
            tone = request.tone,
            targetDurationSec = request.targetDurationSec,
            hashtags = draft.hashtags.ifEmpty { listOf("#Shorts", "#AI쇼츠", "#ShortsMaker") },
            scenes = resolvedScenes,
            bgmUri = request.bgmUri,
            bgmTitle = request.bgmTitle,
            enableTts = request.enableTts,
            updatedAtEpochMs = System.currentTimeMillis()
        )
    }

    override suspend fun generateProject(
        request: GenerationRequest,
        onStatusUpdate: (String) -> Unit
    ): Result<ShortsProject> {
        val draftResult = generateStoryboardDraft(request = request, onStatusUpdate = onStatusUpdate)
        val draft = draftResult.getOrElse { return Result.failure(it) }
        return materializeProjectFromDraft(draft = draft, request = request, onStatusUpdate = onStatusUpdate)
    }

    override suspend fun generateSceneVisual(
        prompt: String,
        sceneIndex: Int,
        fallbackSubtitle: String,
        forceRegenerate: Boolean
    ): Result<String> = runCatching {
        val settings = settingsRepository.getSettings()
        val modelKey = if (settings.hasApiKey) settings.imageModel else "local_card"

        // Deduplication check: reuse previously generated image for the same prompt & model
        if (!forceRegenerate) {
            val cached = findCachedImageUri(prompt, modelKey)
            if (cached != null) {
                return@runCatching cached
            }
        }

        val generatedUri = if (settings.hasApiKey) {
            val imageBytes = geminiClient.generatePortraitImageBytes(
                apiKey = settings.geminiApiKey,
                model = settings.imageModel,
                prompt = "$prompt. Vertical 9:16 composition, high-contrast studio lighting, no watermark, no embedded text."
            )
            saveImageBytesAndCache(imageBytes, prompt, modelKey, sceneIndex).toString()
        } else {
            val uri = proceduralCardGenerator.generateBackdropImage(sceneIndex, fallbackSubtitle.ifBlank { prompt })
            uri.path?.let { putCacheEntry(computePromptHash(prompt, modelKey), it) }
            uri.toString()
        }
        generatedUri
    }

    override suspend fun translatePromptToKorean(prompt: String): Result<String> = runCatching {
        val clean = prompt.trim()
        if (clean.isEmpty()) return@runCatching ""
        if (isMostlyKorean(clean)) return@runCatching clean

        val settings = settingsRepository.getSettings()
        if (!settings.hasApiKey) {
            return@runCatching "9:16 세로 영상 장면 설명(원문): $clean"
        }

        val schema = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                put("korean", buildJsonObject {
                    put("type", "string")
                    put("description", "자연스럽고 이해하기 쉬운 한국어 장면 묘사")
                })
            })
            put("required", buildJsonArray { add("korean") })
        }

        val translatePrompt = """
다음 AI 이미지 생성용 영문 프롬프트를 한국 사용자가 장면을 한눈에 이해할 수 있도록 자연스럽고 구체적인 한국어로 번역해 주세요.
불필요한 부가 설명 없이 번역된 장면 묘사만 JSON의 korean 필드에 담아 주세요.

원문 프롬프트:
$clean
        """.trimIndent()

        val rawJson = geminiClient.generateStructuredJson(
            apiKey = settings.geminiApiKey,
            model = settings.textModel,
            prompt = translatePrompt,
            schema = schema
        )
        val parsed = json.decodeFromString<PromptTranslationDto>(sanitizeJson(rawJson))
        parsed.korean.trim().ifBlank { clean }
    }

    private suspend fun saveImageBytesAndCache(
        bytes: ByteArray,
        prompt: String,
        modelKey: String,
        sceneIndex: Int
    ): Uri = withContext(Dispatchers.IO) {
        val hash = computePromptHash(prompt, modelKey)
        val outFile = File(generatedMediaDir, "ai_${hash.take(12)}_${sceneIndex}_${System.currentTimeMillis()}.png")
        outFile.writeBytes(bytes)
        putCacheEntry(hash, outFile.absolutePath)
        Uri.fromFile(outFile)
    }

    private suspend fun findCachedImageUri(prompt: String, modelKey: String): String? = withContext(Dispatchers.IO) {
        val hash = computePromptHash(prompt, modelKey)
        cacheMutex.withLock {
            val map = readCacheMapLocked()
            val path = map[hash] ?: return@withLock null
            val file = File(path)
            if (file.exists() && file.length() > 0L) {
                Uri.fromFile(file).toString()
            } else {
                null
            }
        }
    }

    private suspend fun putCacheEntry(hash: String, absolutePath: String) = withContext(Dispatchers.IO) {
        cacheMutex.withLock {
            val map = readCacheMapLocked().toMutableMap()
            map[hash] = absolutePath
            runCatching { cacheIndexFile.writeText(json.encodeToString(map)) }
        }
    }

    private fun readCacheMapLocked(): Map<String, String> {
        if (!cacheIndexFile.exists()) return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, String>>(cacheIndexFile.readText())
        }.getOrDefault(emptyMap())
    }

    private fun isLocalUriExisting(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        val uri = Uri.parse(uriString)
        return if (uri.scheme == "file") {
            val path = uri.path ?: return false
            val f = File(path)
            f.exists() && f.length() > 0L
        } else {
            true
        }
    }

    internal fun computePromptHash(prompt: String, modelKey: String): String {
        val normalized = "${modelKey.trim().lowercase()}|${prompt.trim().replace(Regex("\\s+"), " ").lowercase()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun isMostlyKorean(text: String): Boolean {
        val letters = text.filter { it.isLetter() }
        if (letters.isEmpty()) return false
        val hangulCount = letters.count { it in '\uAC00'..'\uD7A3' }
        return hangulCount.toFloat() / letters.length.toFloat() >= 0.5f
    }

    private fun buildDirectorPrompt(
        request: GenerationRequest,
        previousDraft: StoryboardDraft?,
        revisionFeedback: String
    ): String {
        val mediaSummary = if (request.attachedMedia.isEmpty()) {
            "첨부된 로컬 미디어 없음 (모든 씬의 mediaIndex를 -1로 설정하고 영문 imagePrompt와 한글 imagePromptKo를 구체적으로 작성)"
        } else {
            request.attachedMedia.mapIndexed { idx, media ->
                val typeStr = if (media.isImage) "IMAGE" else "VIDEO(${media.durationMs}ms)"
                "[$idx] $typeStr - ${media.displayName} (${media.width}x${media.height})"
            }.joinToString("\n")
        }

        val mustCount = request.researchContext?.mustIncludeItems?.size ?: 0
        val baseSceneCount = (request.targetDurationSec / 4).coerceIn(3, 12)
        val desiredSceneCount = if (mustCount >= 5) {
            maxOf(baseSceneCount, minOf(mustCount + 2, 12))
        } else {
            baseSceneCount
        }

        val revisionSection = if (previousDraft != null) {
            val prevLines = previousDraft.scenes.mapIndexed { idx, s ->
                "컷 #${idx + 1} (${s.durationMs}ms, ${s.effectType.name}, media=${s.mediaIndex}): 자막=\"${s.subtitleText}\" | 내레이션=\"${s.narrationText}\" | 프롬프트=\"${s.imagePrompt}\""
            }.joinToString("\n")

            val feedbackText = revisionFeedback.trim().ifBlank {
                "이전 초안과 중복되지 않는 더 신선하고 임팩트 있는 새로운 구성과 훅으로 다시 기획해 주세요."
            }

            """

[이전 1차 스토리보드 초안 (제목: ${previousDraft.title})]
$prevLines

[사용자 수정 및 재생성 요청사항]
$feedbackText
위 사용자 수정 요청사항을 최우선으로 반영하여 전체 스토리보드를 개선해 주세요.
            """.trimIndent()
        } else {
            ""
        }

        val researchSection = request.researchContext?.let { research ->
            """

[사전 리써치 결과 (이 검증된 지식·팩트·꿀팁을 스토리보드와 이미지 프롬프트의 핵심 근거로 반드시 반영하세요)]
${research.toPromptContextBlock()}
            """.trimIndent()
        }.orEmpty()

        return """
당신은 조회수 100만 회를 만드는 한국어 YouTube Shorts 전문 PD이자 영상 편집 감독입니다.
아래 사용자 시나리오와 첨부 미디어 목록을 바탕으로 9:16 세로 쇼츠 타임라인 JSON을 설계하세요.

[입력 정보]
- 시나리오/주제: ${request.scenario}
- 톤앤매너: ${request.tone.label} (${request.tone.promptHint})
- 목표 총 길이: 약 ${request.targetDurationSec}초 (권장 씬 수: ${desiredSceneCount}개 내외)
- 첨부 미디어 목록:
$mediaSummary$researchSection$revisionSection

[편집 규칙]
1. 첫 번째 씬(3초 내외)은 시청자의 스크롤을 멈추게 하는 강력한 훅(Hook) 자막으로 시작하세요.
2. **★ 핵심 정보·순위 자막 필수 표기 규칙 (매우 중요)**:
   - 시나리오나 리써치 결과에 **순위(예: 1위~10위, TOP 5), 번호 목록, 고유명사(프로젝트명·도구명·제품명), 핵심 수치**가 포함되어 있다면 **단 1개도 생략하지 말고 반드시 각 컷의 `subtitleText`에 명확히 표기**하세요! (예: `"1위 freeCodeCamp ⭐415k\n무료 코딩 교육"`, `"10위 OOO\n9위 OOO\n8위 OOO"`)
   - "다양한 프로젝트가 있습니다" 같은 추상적 문구로 실제 순위나 이름을 뭉개지 마세요.
   - 항목이 많을 경우(예: 1위~10위) 한 컷에 1순위씩 빠르게(2~2.5초) 배치하거나, 2~3개 순위를 `\n` 줄바꿈으로 깔끔히 묶어 모든 순위가 화면 자막에 반드시 나타나도록 구성하세요.
3. 일반 자막은 모바일 세로 화면에서 한눈에 읽히도록 1~2줄로 임팩트 있게 작성하되, 순위/리스트 컷은 최대 3~4줄(`\n` 줄바꿈)까지 허용해 가독성 있게 표시하세요.
4. 각 씬의 `narrationText`는 화면 자막의 순위·이름·핵심 정보를 자연스럽게 읽어주는 한국어 음성 내레이션으로 작성하세요.
5. 첨부 미디어를 최대한 적재적소에 배치(`mediaIndex`: 0부터 시작)하고, 영상 미디어의 경우 하이라이트 구간을 `startMs`와 `durationMs`로 지정하세요.
6. 첨부 미디어가 부족하거나 어울리는 장면이 없으면 `mediaIndex`를 `-1`로 설정하고, 9:16 AI 이미지 생성을 위한 고품질 영문 `imagePrompt`와 그 내용을 한국어로 알기 쉽게 풀어쓴 `imagePromptKo`를 모두 작성하세요.
7. `effectType`은 반드시 `NONE`, `ZOOM_IN`, `ZOOM_OUT`, `PAN_LEFT`, `PAN_RIGHT`, `KEN_BURNS` 중 하나만 사용하세요.
8. 마지막 씬은 여운 또는 구독/좋아요 CTA로 마무리하세요.
        """.trimIndent()
    }

    private fun buildResearchPrompt(
        topic: String,
        tone: ShortsTone,
        targetDurationSec: Int
    ): String = """
당신은 지식·꿀팁·기술 분야 YouTube Shorts 전문 리서처이자 콘텐츠 전략가입니다.
사용자가 입력한 주제를 최신 정확 정보를 바탕으로 조사하고, ${targetDurationSec}초짜리 YouTube Shorts 기획에 바로 활용할 수 있도록 구조화해 주세요.

[리써치 요청 정보]
- 주제/아이디어: $topic
- 목표 톤앤매너: ${tone.label} (${tone.promptHint})
- 목표 쇼츠 길이: 약 ${targetDurationSec}초

[출력 작성 원칙]
1. `summary`: 핵심 개념·배경·왜 지금 중요한지를 2~3문장으로 명쾌하게 요약하세요.
2. `mustIncludeItems` (★ 자막 필수 표기 항목):
   - 주제가 **순위/랭킹/TOP N**(예: GitHub 1위~10위, 추천 TOP 5, 필수 툴 7가지)이라면 **1위부터 끝 순위까지 단 1개도 빠뜨리지 말고** `"1위 [정확한 이름] — [핵심 특징/수치]"`, `"2위 [정확한 이름] — ..."` 형식으로 전부 나열하세요!
   - 순위가 아닌 지식·꿀팁·기술 주제라도 영상 자막에 반드시 들어가야 할 핵심 번호 목록, 도구명, 핵심 수치/공식을 3~10개 항목으로 간결하게 정리하세요.
3. `keyFacts`: 시청자가 "오, 이건 몰랐네!" 할 만한 검증된 핵심 지식, 원리, 최신 수치·트렌드 3~5개를 항목별로 정리하세요.
4. `actionableTips`: 시청자가 당장 따라 할 수 있는 실전 꿀팁·핵심 요약 포인트 2~4개를 작성하세요.
5. `hookIdeas`: 첫 3초 안에 스크롤을 멈추게 하는 강력한 질문·충격 팩트 오프닝 훅 2~3개를 제안하세요.
6. `suggestedScenario`: 위 `mustIncludeItems`(모든 순위·고유명사·핵심 수치 포함)와 리써치 결과를 종합해 바로 쇼츠 스토리보드 생성에 입력할 수 있는 완성도 높은 한국어 시나리오 초안을 작성하세요.
    """.trimIndent()

    private fun researchJsonSchema(): JsonObject = buildJsonObject {
        put("type", "object")
        put("properties", buildJsonObject {
            put("summary", buildJsonObject {
                put("type", "string")
                put("description", "주제 핵심 요약 (한국어 2~3문장)")
            })
            put("mustIncludeItems", buildJsonObject {
                put("type", "array")
                put("items", buildJsonObject { put("type", "string") })
                put("description", "자막에 반드시 표기해야 할 순위(예: 1위 OOO ~ 10위 OOO), 핵심 도구명, 필수 수치/항목 전체 리스트")
            })
            put("keyFacts", buildJsonObject {
                put("type", "array")
                put("items", buildJsonObject { put("type", "string") })
                put("description", "검증된 핵심 지식, 원리, 수치, 최신 사실 3~5개")
            })
            put("actionableTips", buildJsonObject {
                put("type", "array")
                put("items", buildJsonObject { put("type", "string") })
                put("description", "바로 실천 가능한 꿀팁/적용 포인트 2~4개")
            })
            put("hookIdeas", buildJsonObject {
                put("type", "array")
                put("items", buildJsonObject { put("type", "string") })
                put("description", "3초 스크롤 정지 오프닝 훅 문구 2~3개")
            })
            put("suggestedScenario", buildJsonObject {
                put("type", "string")
                put("description", "mustIncludeItems의 모든 순위/항목과 리써치 결과를 반영한 완성형 한국어 쇼츠 시나리오 초안")
            })
        })
        put("required", buildJsonArray {
            add("summary")
            add("mustIncludeItems")
            add("keyFacts")
            add("actionableTips")
            add("hookIdeas")
            add("suggestedScenario")
        })
    }

    private fun buildLocalResearchFallback(
        topic: String,
        tone: ShortsTone,
        targetDurationSec: Int
    ): ResearchResult {
        val shortTopic = topic.take(32)
        val hooks = listOf(
            "아직도 '$shortTopic' 모르고 계셨나요?",
            "${targetDurationSec}초 만에 끝내는 $shortTopic 핵심 정리!",
            "전문가들이 꼭 챙기는 $shortTopic 핵심 리스트"
        )
        val mustItems = listOf(
            "1위 핵심 항목 — $shortTopic 대표 포인트",
            "2위 실전 항목 — 효율을 높이는 핵심 요소",
            "3위 추천 항목 — 입문자도 바로 활용 가능"
        )
        val facts = listOf(
            "핵심 원리: $shortTopic 의 기본 구조와 가장 자주 놓치는 포인트를 짚어줍니다.",
            "최신 트렌드: 복잡한 이론보다 실제 체감 효과가 큰 핵심 변화 위주로 구성합니다.",
            "비교 포인트: 기존 방식 대비 시간·비용·효율이 어떻게 달라지는지 명확히 보여줍니다."
        )
        val tips = listOf(
            "실전 팁 ①: 오늘 당장 1분 안에 적용할 수 있는 첫 단계부터 시작하세요.",
            "실전 팁 ②: 자주 하는 실수 1가지만 피해도 결과가 크게 달라집니다."
        )
        val scenario = buildString {
            appendLine(hooks.first())
            mustItems.forEach { appendLine(it) }
            append("도움이 되셨다면 저장하고 구독 눌러 다음 꿀팁도 받아보세요!")
        }

        return ResearchResult(
            topic = topic,
            summary = "'$shortTopic' 주제를 ${tone.label} 톤의 ${targetDurationSec}초 쇼츠로 구성하기 위한 핵심 구조화 리써치 초안입니다. (설정에서 Gemini API 키를 연결하면 실시간 Google 검색 기반 팩트·순위 리써치가 활성화됩니다.)",
            mustIncludeItems = mustItems,
            keyFacts = facts,
            actionableTips = tips,
            hookIdeas = hooks,
            suggestedScenario = scenario,
            sources = emptyList(),
            usedGoogleSearch = false
        )
    }

    private fun storyboardJsonSchema(): JsonObject = buildJsonObject {
        put("type", "object")
        put("properties", buildJsonObject {
            put("title", buildJsonObject {
                put("type", "string")
                put("description", "쇼츠 프로젝트 제목 (한국어, 25자 이내)")
            })
            put("hashtags", buildJsonObject {
                put("type", "array")
                put("items", buildJsonObject { put("type", "string") })
                put("description", "추천 해시태그 3~5개 (# 포함)")
            })
            put("scenes", buildJsonObject {
                put("type", "array")
                put("items", buildJsonObject {
                    put("type", "object")
                    put("properties", buildJsonObject {
                        put("mediaIndex", buildJsonObject {
                            put("type", "integer")
                            put("description", "첨부 미디어 인덱스 (0-based), AI 이미지 생성 필요 시 -1")
                        })
                        put("startMs", buildJsonObject {
                            put("type", "integer")
                            put("description", "영상 트리밍 시작 시간(ms), 이미지는 0")
                        })
                        put("durationMs", buildJsonObject {
                            put("type", "integer")
                            put("description", "씬 재생 길이(ms), 2000~8000 권장")
                        })
                        put("subtitleText", buildJsonObject {
                            put("type", "string")
                            put("description", "화면 자막 텍스트 (짧고 임팩트 있게)")
                        })
                        put("narrationText", buildJsonObject {
                            put("type", "string")
                            put("description", "TTS 음성 내레이션 문장")
                        })
                        put("effectType", buildJsonObject {
                            put("type", "string")
                            put("enum", buildJsonArray {
                                add("NONE")
                                add("ZOOM_IN")
                                add("ZOOM_OUT")
                                add("PAN_LEFT")
                                add("PAN_RIGHT")
                                add("KEN_BURNS")
                            })
                        })
                        put("imagePrompt", buildJsonObject {
                            put("type", "string")
                            put("description", "9:16 세로 이미지 생성용 상세 영문 프롬프트")
                        })
                        put("imagePromptKo", buildJsonObject {
                            put("type", "string")
                            put("description", "imagePrompt의 내용을 한국어로 자연스럽게 풀어쓴 장면 묘사")
                        })
                    })
                    put("required", buildJsonArray {
                        add("mediaIndex")
                        add("startMs")
                        add("durationMs")
                        add("subtitleText")
                        add("narrationText")
                        add("effectType")
                        add("imagePrompt")
                        add("imagePromptKo")
                    })
                })
            })
        })
        put("required", buildJsonArray {
            add("title")
            add("hashtags")
            add("scenes")
        })
    }

    internal fun buildSmartLocalStoryboard(
        request: GenerationRequest,
        revisionFeedback: String = ""
    ): AiStoryboardDto {
        val mustItems = request.researchContext?.mustIncludeItems.orEmpty()
        val combinedScenario = listOf(request.scenario.trim(), revisionFeedback.trim())
            .filter { it.isNotEmpty() }
            .joinToString(". ")

        val rawSentences = combinedScenario
            .split(Regex("[\\n.!?]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val targetCount = (request.targetDurationSec / 5).coerceIn(3, 8)
        val lines: List<String> = when {
            mustItems.isNotEmpty() -> {
                val hook = request.researchContext?.hookIdeas?.firstOrNull()
                    ?: "🔥 ${request.scenario.take(24)} 핵심 정리!"
                val grouped = if (mustItems.size <= 6) {
                    mustItems
                } else {
                    mustItems.chunked(2).map { it.joinToString("\n") }
                }
                listOf(hook) + grouped + listOf("저장하고 구독 눌러 다음 정보도 받아보세요 👇")
            }
            rawSentences.size >= 3 -> rawSentences.take(targetCount)
            rawSentences.isNotEmpty() -> {
                val core = rawSentences.joinToString(" ")
                listOf(
                    "🔥 ${core.take(24)} — 지금 바로 확인!",
                    "핵심 포인트 ①: ${core.take(30)}",
                    "핵심 포인트 ②: 누구나 1분 만에 실천 가능",
                    "지금 저장하고 다음 쇼츠도 만나보세요 👇"
                )
            }
            else -> listOf(
                "✨ 단 30초 만에 완성하는 AI 쇼츠",
                "사진과 아이디어만 넣으면 자동 컷 편집",
                "자막과 배경음악까지 한 번에 완성!",
                "구독과 좋아요로 다음 팁도 받아보세요!"
            )
        }

        val perSceneMs = ((request.targetDurationSec * 1000L) / lines.size.coerceAtLeast(1))
            .coerceIn(2_500L, 6_000L)
        val effects = listOf("ZOOM_IN", "PAN_RIGHT", "KEN_BURNS", "ZOOM_OUT", "PAN_LEFT")

        val scenes = lines.mapIndexed { idx, line ->
            val mediaIdx = if (idx < request.attachedMedia.size) idx else -1
            val startOffset = computeSuggestedVideoStartMs(request.attachedMedia.getOrNull(mediaIdx), perSceneMs)
            AiSceneDto(
                mediaIndex = mediaIdx,
                startMs = startOffset,
                durationMs = perSceneMs,
                subtitleText = formatPunchySubtitle(line),
                narrationText = line,
                effectType = effects[idx % effects.size],
                imagePrompt = "Cinematic vertical 9:16 scene illustrating: $line, modern moody studio lighting, sharp focus",
                imagePromptKo = "9:16 세로 시네마틱 장면: '$line'을 표현하는 감각적인 스튜디오 조명과 선명한 구도"
            )
        }

        val title = request.scenario.trim().lines().firstOrNull()?.take(24).orEmpty()
            .ifBlank { "AI 자동 생성 쇼츠" }

        return AiStoryboardDto(
            title = title,
            hashtags = listOf("#Shorts", "#유튜브쇼츠", "#${request.tone.label.replace("·", "")}", "#AI편집"),
            scenes = scenes
        )
    }

    private fun computeSuggestedVideoStartMs(media: AttachedMedia?, desiredDurationMs: Long): Long {
        if (media == null || media.isImage || media.durationMs <= desiredDurationMs) return 0L
        return ((media.durationMs - desiredDurationMs) / 4L).coerceAtLeast(0L)
    }

    private fun formatPunchySubtitle(text: String): String {
        val clean = text.trim()
        if (clean.contains('\n') || clean.length <= 22) return clean
        val mid = clean.length / 2
        val splitIdx = clean.indexOf(' ', startIndex = (mid - 4).coerceAtLeast(0))
        return if (splitIdx in 4..(clean.length - 4)) {
            clean.substring(0, splitIdx) + "\n" + clean.substring(splitIdx + 1)
        } else {
            clean.take(44)
        }
    }

    private fun parseMotionEffect(raw: String): MotionEffect =
        MotionEffect.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
            ?: MotionEffect.ZOOM_IN

    internal fun sanitizeJson(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("```")) {
            trimmed.removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
        } else {
            trimmed
        }
    }
}
