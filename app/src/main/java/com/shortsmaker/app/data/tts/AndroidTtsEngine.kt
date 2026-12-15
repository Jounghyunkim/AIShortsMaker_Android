package com.shortsmaker.app.data.tts

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.shortsmaker.app.domain.repository.TtsEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class AndroidTtsEngine @Inject constructor(
    @ApplicationContext private val context: Context
) : TtsEngine {

    private val mutex = Mutex()
    @Volatile
    private var tts: TextToSpeech? = null
    private var initDeferred: CompletableDeferred<Boolean>? = null

    private suspend fun ensureInitialized(): TextToSpeech = mutex.withLock {
        val existing = tts
        val existingInit = initDeferred
        if (existing != null && existingInit != null && existingInit.isCompleted && existingInit.await()) {
            return existing
        }

        val deferred = CompletableDeferred<Boolean>()
        initDeferred = deferred
        val instance = withContext(Dispatchers.Main) {
            TextToSpeech(context) { status ->
                deferred.complete(status == TextToSpeech.SUCCESS)
            }
        }
        val ok = withTimeout(8_000L) { deferred.await() }
        if (!ok) {
            instance.shutdown()
            throw IllegalStateException("Android TTS 엔진을 초기화할 수 없습니다.")
        }

        val koreanResult = instance.setLanguage(Locale.KOREA)
        if (koreanResult == TextToSpeech.LANG_MISSING_DATA || koreanResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            instance.setLanguage(Locale.getDefault())
        }
        tts = instance
        instance
    }

    override suspend fun synthesizeToFile(
        text: String,
        outputFile: File,
        speechRate: Float
    ): Result<File> = runCatching {
        val cleanText = text.trim()
        require(cleanText.isNotEmpty()) { "합성할 TTS 텍스트가 비어 있습니다." }

        val engine = ensureInitialized()
        mutex.withLock {
            outputFile.parentFile?.mkdirs()
            val utteranceId = "shorts_tts_${UUID.randomUUID()}"

            withTimeout(20_000L) {
                suspendCancellableCoroutine { cont ->
                    engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.8f))
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) = Unit

                        override fun onDone(id: String?) {
                            if (id == utteranceId && cont.isActive) {
                                cont.resume(Unit)
                            }
                        }

                        @Deprecated("Deprecated in Android API")
                        override fun onError(id: String?) {
                            if (id == utteranceId && cont.isActive) {
                                cont.cancel(IllegalStateException("TTS 오디오 합성에 실패했습니다."))
                            }
                        }

                        override fun onError(id: String?, errorCode: Int) {
                            if (id == utteranceId && cont.isActive) {
                                cont.cancel(IllegalStateException("TTS 합성 오류 코드: $errorCode"))
                            }
                        }
                    })

                    val params = Bundle()
                    val status = engine.synthesizeToFile(cleanText, params, outputFile, utteranceId)
                    if (status != TextToSpeech.SUCCESS && cont.isActive) {
                        cont.cancel(IllegalStateException("TTS synthesizeToFile 요청 실패 ($status)"))
                    }
                }
            }
            outputFile
        }
    }

    override fun speakPreview(text: String, speechRate: Float) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return

        val engine = tts
        if (engine != null) {
            engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.8f))
            engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "preview_${UUID.randomUUID()}")
        } else {
            lateinit var lazyTts: TextToSpeech
            lazyTts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val res = lazyTts.setLanguage(Locale.KOREA)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        lazyTts.setLanguage(Locale.getDefault())
                    }
                    tts = lazyTts
                    initDeferred = CompletableDeferred(true)
                    lazyTts.setSpeechRate(speechRate.coerceIn(0.6f, 1.8f))
                    lazyTts.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "preview_${UUID.randomUUID()}")
                }
            }
        }
    }

    override fun stopPreview() {
        tts?.stop()
    }

    override fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        initDeferred = null
    }
}
