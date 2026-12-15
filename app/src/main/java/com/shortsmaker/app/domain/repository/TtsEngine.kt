package com.shortsmaker.app.domain.repository

import java.io.File

/**
 * Abstraction over Android TextToSpeech or any external AI TTS provider.
 */
interface TtsEngine {
    suspend fun synthesizeToFile(
        text: String,
        outputFile: File,
        speechRate: Float = 1.08f
    ): Result<File>

    fun speakPreview(text: String, speechRate: Float = 1.08f)
    fun stopPreview()
    fun release()
}
