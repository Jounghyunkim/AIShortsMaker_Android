package com.shortsmaker.app.domain.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortsModelsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `project totalDurationMs sums all scene durations`() {
        val project = ShortsProject(
            title = "테스트 쇼츠",
            scenes = listOf(
                SceneItem(durationMs = 3_000L, subtitleText = "씬 1"),
                SceneItem(durationMs = 4_500L, subtitleText = "씬 2"),
                SceneItem(durationMs = 2_500L, subtitleText = "씬 3")
            )
        )
        assertEquals(10_000L, project.totalDurationMs)
    }

    @Test
    fun `video scene endMs clamps to sourceDurationMs`() {
        val scene = SceneItem(
            isImage = false,
            sourceDurationMs = 5_000L,
            startMs = 3_500L,
            durationMs = 4_000L
        )
        assertEquals(5_000L, scene.endMs)
    }

    @Test
    fun `project serializes and deserializes cleanly`() {
        val original = ShortsProject(
            title = "AI 30초 꿀팁",
            scenario = "직장인 생산성 팁 3가지",
            tone = ShortsTone.INFO_TIPS,
            targetDurationSec = 30,
            hashtags = listOf("#Shorts", "#꿀팁"),
            scenes = listOf(
                SceneItem(
                    mediaUri = "file:///tmp/a.png",
                    isImage = true,
                    durationMs = 4_000L,
                    subtitleText = "하루 1시간 아끼는 법",
                    narrationText = "하루 한 시간을 아끼는 비결을 알려드립니다.",
                    effectType = MotionEffect.KEN_BURNS,
                    subtitleStyle = SubtitleStyle(
                        fontStyle = SubtitleFontStyle.IMPACT,
                        position = SubtitlePosition.TOP,
                        textColorHex = 0xFFFFD166
                    )
                )
            ),
            bgmVolume = 0.4f,
            enableTts = true
        )

        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<ShortsProject>(encoded)

        assertEquals(original.title, decoded.title)
        assertEquals(original.tone, decoded.tone)
        assertEquals(1, decoded.scenes.size)
        assertEquals(MotionEffect.KEN_BURNS, decoded.scenes.first().effectType)
        assertEquals(SubtitlePosition.TOP, decoded.scenes.first().subtitleStyle.position)
        assertTrue(decoded.enableTts)
    }

    @Test
    fun `direct edit project calculates effectiveDurationMs with playbackSpeed and visualFilter`() {
        val videoClip = SceneItem(
            isImage = false,
            sourceDurationMs = 12_000L,
            startMs = 2_000L,
            durationMs = 6_000L,
            playbackSpeed = 2.0f,
            visualFilter = VisualFilter.VINTAGE
        )
        val imageClip = SceneItem(
            isImage = true,
            durationMs = 3_000L,
            visualFilter = VisualFilter.VIVID
        )
        val project = ShortsProject(
            title = "직접 편집 테스트",
            mode = ProjectMode.DIRECT_EDIT,
            enableTts = false,
            scenes = listOf(videoClip, imageClip)
        )

        assertEquals(3_000L, videoClip.effectiveDurationMs)
        assertEquals(6_000L, project.totalDurationMs)

        val encoded = json.encodeToString(project)
        val decoded = json.decodeFromString<ShortsProject>(encoded)
        assertEquals(ProjectMode.DIRECT_EDIT, decoded.mode)
        assertEquals(VisualFilter.VINTAGE, decoded.scenes[0].visualFilter)
        assertEquals(2.0f, decoded.scenes[0].playbackSpeed, 0.001f)
    }

    @Test
    fun `storyboard draft estimates AI image count accurately before generation`() {
        val draft = StoryboardDraft(
            title = "1차 검토 테스트",
            scenes = listOf(
                StoryboardSceneDraft(mediaIndex = 0, durationMs = 3_000L, useAiImage = true),
                StoryboardSceneDraft(mediaIndex = -1, durationMs = 4_000L, useAiImage = true),
                StoryboardSceneDraft(mediaIndex = -1, durationMs = 3_000L, useAiImage = false),
                StoryboardSceneDraft(mediaIndex = -1, durationMs = 5_000L, useAiImage = true)
            )
        )

        assertEquals(15_000L, draft.totalDurationMs)
        assertEquals(2, draft.estimatedAiImageCount(attachedMediaCount = 1))
        assertEquals(3, draft.estimatedAiImageCount(attachedMediaCount = 0))
    }

    @Test
    fun `storyboard draft reuses already previewed images without duplicate generation`() {
        val reusedScene = StoryboardSceneDraft(
            mediaIndex = -1,
            imagePrompt = "Sunset over Han River",
            imagePromptKo = "한강 위 노을",
            useAiImage = true,
            previewImageUri = "file:///tmp/preview1.png",
            previewGeneratedForPrompt = "Sunset over Han River"
        )
        val editedPromptScene = StoryboardSceneDraft(
            mediaIndex = -1,
            imagePrompt = "Night neon street in Seoul",
            useAiImage = true,
            previewImageUri = "file:///tmp/old.png",
            previewGeneratedForPrompt = "Old prompt"
        )
        val draft = StoryboardDraft(
            title = "중복 방지 테스트",
            scenes = listOf(reusedScene, editedPromptScene)
        )

        assertEquals(true, reusedScene.hasReusablePreview)
        assertEquals(false, editedPromptScene.hasReusablePreview)
        assertEquals(1, draft.reusablePreviewCount(attachedMediaCount = 0))
        assertEquals(1, draft.estimatedAiImageCount(attachedMediaCount = 0))
    }

    @Test
    fun `research result formats prompt context block with facts and tips`() {
        val research = ResearchResult(
            topic = "GitHub 스타 1위부터 10위",
            summary = "전 세계 개발자들이 가장 많이 별을 준 오픈소스 TOP 10입니다.",
            mustIncludeItems = listOf(
                "1위 freeCodeCamp — 무료 코딩 교육",
                "2위 build-your-own-x — 직접 구현 튜토리얼",
                "10위 tensorflow — 머신러닝 프레임워크"
            ),
            keyFacts = listOf("20~80% 구간 유지가 리튬이온 열화를 줄입니다."),
            actionableTips = listOf("고속충전 중 고사양 게임을 피하세요."),
            hookIdeas = listOf("배터리 수명 2배 늘리는 숨은 습관!"),
            usedGoogleSearch = true
        )

        val block = research.toPromptContextBlock()
        assertTrue(block.contains("자막 필수 표기 항목"))
        assertTrue(block.contains("1위 freeCodeCamp"))
        assertTrue(block.contains("2위 build-your-own-x"))
        assertTrue(block.contains("10위 tensorflow"))
    }
}
