package com.shortsmaker.app.data.ai

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryboardParsingTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun `deserializes Gemini structured JSON storyboard output`() {
        val raw = """
            {
              "title": "3분 고단백 토스트",
              "hashtags": ["#Shorts", "#레시피", "#다이어트"],
              "scenes": [
                {
                  "mediaIndex": 0,
                  "startMs": 1000,
                  "durationMs": 3500,
                  "subtitleText": "바쁜 아침 3분 완성!",
                  "narrationText": "바쁜 아침에 딱 3분이면 끝나는 레시피입니다.",
                  "effectType": "ZOOM_IN",
                  "imagePrompt": "Vertical 9:16 overhead shot of crispy protein toast"
                },
                {
                  "mediaIndex": -1,
                  "startMs": 0,
                  "durationMs": 4000,
                  "subtitleText": "구독하고 더 많은 레시피 받기",
                  "narrationText": "구독과 좋아요로 다음 레시피도 만나보세요.",
                  "effectType": "KEN_BURNS",
                  "imagePrompt": "Warm sunlit kitchen counter with healthy breakfast plate"
                }
              ]
            }
        """.trimIndent()

        val dto = json.decodeFromString<AiStoryboardDto>(raw)
        assertEquals("3분 고단백 토스트", dto.title)
        assertEquals(3, dto.hashtags.size)
        assertEquals(2, dto.scenes.size)
        assertEquals(0, dto.scenes[0].mediaIndex)
        assertEquals(-1, dto.scenes[1].mediaIndex)
        assertEquals("ZOOM_IN", dto.scenes[0].effectType)
        assertTrue(dto.scenes[1].imagePrompt.contains("kitchen"))
    }
}
