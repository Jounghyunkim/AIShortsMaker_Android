package com.shortsmaker.app.domain.model

data class AiSettings(
    val geminiApiKey: String = "",
    val textModel: String = DEFAULT_TEXT_MODEL,
    val imageModel: String = DEFAULT_IMAGE_MODEL,
    val defaultTtsSpeechRate: Float = 1.08f
) {
    val hasApiKey: Boolean
        get() = geminiApiKey.isNotBlank()

    companion object {
        const val DEFAULT_TEXT_MODEL = "gemini-4-hydrogen"
        const val DEFAULT_IMAGE_MODEL = "gemini-nano-banana-2.1"
    }
}
