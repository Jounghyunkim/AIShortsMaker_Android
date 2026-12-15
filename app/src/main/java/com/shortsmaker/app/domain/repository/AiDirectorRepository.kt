package com.shortsmaker.app.domain.repository

import com.shortsmaker.app.domain.model.GenerationRequest
import com.shortsmaker.app.domain.model.ResearchResult
import com.shortsmaker.app.domain.model.ShortsProject
import com.shortsmaker.app.domain.model.ShortsTone
import com.shortsmaker.app.domain.model.StoryboardDraft

interface AiDirectorRepository {
    /**
     * Stage 0 (Research-First):
     * Performs web-grounded research (via Gemini Google Search tool) on knowledge, tips,
     * or technical topics before drafting the storyboard and image prompts.
     */
    suspend fun researchTopic(
        topic: String,
        tone: ShortsTone,
        targetDurationSec: Int,
        onStatusUpdate: (String) -> Unit = {}
    ): Result<ResearchResult>

    /**
     * Stage 1 (Text-only, zero image generation cost):
     * Generates or revises a structured text storyboard (scenes, subtitles, narrations,
     * camera motion, and 9:16 image prompts in both English and Korean) for user review.
     */
    suspend fun generateStoryboardDraft(
        request: GenerationRequest,
        previousDraft: StoryboardDraft? = null,
        revisionFeedback: String = "",
        onStatusUpdate: (String) -> Unit = {}
    ): Result<StoryboardDraft>

    /**
     * Stage 2 (After user confirmation):
     * Materializes the confirmed [draft] into a playable [ShortsProject], reusing any
     * already-previewed or prompt-cached images so duplicate AI images are never generated.
     */
    suspend fun materializeProjectFromDraft(
        draft: StoryboardDraft,
        request: GenerationRequest,
        onStatusUpdate: (String) -> Unit = {}
    ): Result<ShortsProject>

    /**
     * One-shot convenience combining Stage 1 + Stage 2.
     */
    suspend fun generateProject(
        request: GenerationRequest,
        onStatusUpdate: (String) -> Unit = {}
    ): Result<ShortsProject>

    /**
     * Generates (or returns a cached) 9:16 image file URI for a single scene prompt.
     * Set [forceRegenerate] = true only when the user explicitly requests a fresh variation.
     */
    suspend fun generateSceneVisual(
        prompt: String,
        sceneIndex: Int,
        fallbackSubtitle: String = "",
        forceRegenerate: Boolean = false
    ): Result<String>

    /**
     * Translates an English image prompt into natural Korean for easy user inspection.
     */
    suspend fun translatePromptToKorean(prompt: String): Result<String>
}
