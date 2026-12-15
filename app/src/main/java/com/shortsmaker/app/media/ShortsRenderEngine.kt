package com.shortsmaker.app.media

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SpeedChangingAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.shortsmaker.app.domain.model.ExportUiState
import com.shortsmaker.app.domain.model.MotionEffect
import com.shortsmaker.app.domain.model.SceneItem
import com.shortsmaker.app.domain.model.ShortsProject
import com.shortsmaker.app.domain.model.SubtitlePosition
import com.shortsmaker.app.domain.repository.SettingsRepository
import com.shortsmaker.app.domain.repository.TtsEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Jetpack Media3 Transformer-based 9:16 (1080x1920, 30fps, H.264/AAC) Shorts synthesis engine.
 */
@OptIn(UnstableApi::class)
@Singleton
class ShortsRenderEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val subtitleBitmapRenderer: SubtitleBitmapRenderer,
    private val ttsEngine: TtsEngine,
    private val settingsRepository: SettingsRepository,
    private val mediaExporter: ShortsMediaExporter
) {
    companion object {
        private const val TAG = "ShortsRenderEngine"
        const val OUTPUT_WIDTH = 1080
        const val OUTPUT_HEIGHT = 1920
        const val OUTPUT_FPS = 30
        private const val MUXER_STALL_TIMEOUT_MS = 20_000L
    }

    private data class ParsedWav(
        val sampleRate: Int,
        val numChannels: Int,
        val bitsPerSample: Int,
        val pcmBytes: ByteArray
    )

    fun exportShorts(project: ShortsProject): Flow<ExportUiState> = callbackFlow {
        val producerScope = this
        if (project.scenes.isEmpty()) {
            trySend(ExportUiState.Failed("내보낼 씬이 없습니다. 최소 1개 이상의 씬을 추가해 주세요."))
            close()
            return@callbackFlow
        }

        val allocatedBitmaps = mutableListOf<Bitmap>()
        val tempDirsAndFiles = mutableListOf<File>()
        val mainHandler = Handler(Looper.getMainLooper())
        var activeTransformer: Transformer? = null
        var isFinished = false

        try {
            trySend(ExportUiState.Preparing("자막 레이어 및 타임라인 구성을 준비하는 중..."))

            val speechRate = settingsRepository.getSettings().defaultTtsSpeechRate
            val ttsFilesBySceneId = mutableMapOf<String, File>()

            if (project.enableTts && project.ttsVolume > 0.01f) {
                trySend(ExportUiState.Preparing("AI 내레이션(TTS) 음성을 합성하는 중..."))
                val ttsDir = File(context.cacheDir, "tts_export_${UUID.randomUUID()}").apply { mkdirs() }
                tempDirsAndFiles += ttsDir
                project.scenes.forEachIndexed { idx, scene ->
                    val script = scene.narrationText.ifBlank { scene.subtitleText }.trim()
                    if (script.isNotEmpty()) {
                        val wavFile = File(ttsDir, "scene_$idx.wav")
                        val result = ttsEngine.synthesizeToFile(script, wavFile, speechRate)
                        if (result.isSuccess && wavFile.exists() && wavFile.length() > 44) {
                            ttsFilesBySceneId[scene.id] = wavFile
                        }
                    }
                }
            }

            // Build primary visual sequence (images & trimmed videos cropped to 1080x1920)
            val primaryItems = withContext(Dispatchers.Default) {
                project.scenes.map { scene ->
                    buildVisualEditedItem(
                        scene = scene,
                        originalAudioVolume = project.originalAudioVolume,
                        allocatedBitmaps = allocatedBitmaps
                    )
                }
            }

            val sequences = mutableListOf<EditedMediaItemSequence>()
            sequences += EditedMediaItemSequence.Builder(primaryItems).build()

            // Merge all scene TTS audio into ONE single unified WAV file with gain baked in.
            // Avoiding multiple sequential WAV items & shared AudioProcessor instances prevents
            // Media3 SequenceAssetLoader/AudioMixer end-of-stream deadlocks at 99%.
            if (ttsFilesBySceneId.isNotEmpty()) {
                val unifiedTtsWav = withContext(Dispatchers.IO) {
                    buildUnifiedTtsWav(
                        scenes = project.scenes,
                        ttsFilesBySceneId = ttsFilesBySceneId,
                        ttsVolume = project.ttsVolume
                    )
                }
                if (unifiedTtsWav != null && unifiedTtsWav.exists()) {
                    tempDirsAndFiles += unifiedTtsWav
                    val ttsItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(unifiedTtsWav)))
                        .setRemoveVideo(true)
                        .build()
                    sequences += EditedMediaItemSequence.Builder(listOf(ttsItem)).build()
                }
            }

            // Add looping BGM audio track if configured
            val bgmUriStr = project.bgmUri
            if (!bgmUriStr.isNullOrBlank() && project.bgmVolume > 0.01f) {
                val bgmProcessors: List<AudioProcessor> =
                    if (project.bgmVolume < 0.99f) listOf(GainAudioProcessor(project.bgmVolume)) else emptyList()
                val bgmItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(bgmUriStr)))
                    .setRemoveVideo(true)
                    .setEffects(Effects(bgmProcessors, emptyList()))
                    .build()
                val bgmSequence = EditedMediaItemSequence.Builder(listOf(bgmItem))
                    .setIsLooping(true)
                    .build()
                sequences += bgmSequence
            }

            val composition = Composition.Builder(sequences).build()

            val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
            val safeName = project.title
                .replace(Regex("[^a-zA-Z0-9가-힣_-]"), "_")
                .take(28)
                .ifBlank { "Shorts" }
            val outputFile = File(exportsDir, "${safeName}_${System.currentTimeMillis()}.mp4")

            Log.i(
                TAG,
                "Starting Media3 export: scenes=${project.scenes.size}, sequences=${sequences.size}, " +
                    "totalDurationMs=${project.totalDurationMs}, out=${outputFile.name}"
            )
            trySend(ExportUiState.Exporting(progressPercent = 0, stage = "9:16 MP4 인코딩 시작..."))

            val progressJob = launch {
                val progressHolder = ProgressHolder()
                while (isActive && !isFinished) {
                    delay(250L)
                    val transformer = activeTransformer ?: continue
                    val stateAndPercent = withContext(Dispatchers.Main) {
                        val state = transformer.getProgress(progressHolder)
                        state to progressHolder.progress
                    }
                    if (!isFinished && stateAndPercent.first == Transformer.PROGRESS_STATE_AVAILABLE) {
                        val pct = stateAndPercent.second.coerceIn(0, 99)
                        val stage = if (pct >= 99) {
                            "MP4 파일 마무리 중..."
                        } else {
                            "1080×1920 H.264 렌더링 중 ($pct%)"
                        }
                        trySend(ExportUiState.Exporting(pct, stage))
                    }
                }
            }

            withContext(Dispatchers.Main) {
                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setMaxDelayBetweenMuxerSamplesMs(MUXER_STALL_TIMEOUT_MS)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            isFinished = true
                            progressJob.cancel()
                            Log.i(
                                TAG,
                                "Media3 export completed! durationMs=${exportResult.durationMs}, " +
                                    "fileSize=${outputFile.length()}, videoFrames=${exportResult.videoFrameCount}"
                            )
                            producerScope.launch(Dispatchers.IO) {
                                val galleryUri = mediaExporter.saveVideoToGallery(outputFile, project.title)
                                Log.i(TAG, "Gallery export result: uri=$galleryUri")
                                trySend(
                                    ExportUiState.Completed(
                                        outputFilePath = outputFile.absolutePath,
                                        galleryUriString = galleryUri?.toString(),
                                        durationMs = if (exportResult.durationMs > 0L) {
                                            exportResult.durationMs
                                        } else {
                                            project.totalDurationMs
                                        },
                                        fileSizeBytes = outputFile.length()
                                    )
                                )
                                close()
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            isFinished = true
                            progressJob.cancel()
                            Log.e(
                                TAG,
                                "Media3 export failed: code=${exportException.errorCodeName} (${exportException.errorCode})",
                                exportException
                            )
                            trySend(
                                ExportUiState.Failed(
                                    exportException.localizedMessage
                                        ?: "영상 렌더링 중 오류가 발생했습니다 (${exportException.errorCodeName})."
                                )
                            )
                            close()
                        }
                    })
                    .build()

                activeTransformer = transformer
                transformer.start(composition, outputFile.absolutePath)
            }
        } catch (t: Throwable) {
            isFinished = true
            Log.e(TAG, "Export setup exception", t)
            trySend(ExportUiState.Failed(t.localizedMessage ?: "렌더링 초기화에 실패했습니다."))
            close()
        }

        awaitClose {
            mainHandler.post {
                if (!isFinished) {
                    runCatching { activeTransformer?.cancel() }
                }
                activeTransformer = null
                allocatedBitmaps.forEach { bmp ->
                    if (!bmp.isRecycled) bmp.recycle()
                }
                allocatedBitmaps.clear()
            }
            tempDirsAndFiles.forEach { file ->
                runCatching { file.deleteRecursively() }
            }
        }
    }

    private fun buildVisualEditedItem(
        scene: SceneItem,
        originalAudioVolume: Float,
        allocatedBitmaps: MutableList<Bitmap>
    ): EditedMediaItem {
        val safeDurationMs = scene.durationMs.coerceAtLeast(500L)
        val mediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(scene.mediaUri))

        if (scene.isImage) {
            mediaItemBuilder.setImageDurationMs(safeDurationMs)
        } else {
            val safeStart = scene.startMs.coerceAtLeast(0L)
            val safeEnd = (safeStart + safeDurationMs)
                .coerceAtMost(scene.sourceDurationMs.coerceAtLeast(safeStart + 500L))
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(safeStart)
                    .setEndPositionMs(safeEnd)
                    .build()
            )
        }

        val videoEffects = mutableListOf<Effect>()
        val audioProcessors = mutableListOf<AudioProcessor>()

        // 1. Force 9:16 YouTube Shorts 1080x1920 center-crop
        videoEffects += Presentation.createForWidthAndHeight(
            OUTPUT_WIDTH,
            OUTPUT_HEIGHT,
            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
        )

        // 2. Playback speed adjustment for video clips (0.5x ~ 2.0x)
        val safeSpeed = scene.playbackSpeed.coerceIn(0.5f, 2.0f)
        if (!scene.isImage && kotlin.math.abs(safeSpeed - 1.0f) > 0.01f) {
            val speedProvider = object : SpeedProvider {
                override fun getSpeed(timeUs: Long): Float = safeSpeed
                override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
            }
            videoEffects += SpeedChangeEffect(speedProvider)
            if (originalAudioVolume > 0.01f) {
                audioProcessors += SpeedChangingAudioProcessor(speedProvider)
            }
        }

        // 3. GPU visual color filter (Vivid, Warm, Cool, Vintage, Mono, Dramatic)
        videoEffects += VisualFilterEffects.toMedia3Effects(scene.visualFilter)

        // 4. GPU camera motion (Zoom In/Out, Pan Left/Right, Ken Burns)
        if (scene.effectType != MotionEffect.NONE) {
            videoEffects += MotionMatrixTransformation(scene.effectType, scene.effectiveDurationMs)
        }

        // 5. Styled Korean/CJK subtitle bitmap overlay
        if (scene.subtitleText.isNotBlank()) {
            val subtitleBitmap = subtitleBitmapRenderer.renderSubtitleBitmap(
                text = scene.subtitleText,
                style = scene.subtitleStyle
            )
            allocatedBitmaps += subtitleBitmap

            val anchorY = when (scene.subtitleStyle.position) {
                SubtitlePosition.TOP -> 0.62f
                SubtitlePosition.CENTER -> 0.0f
                SubtitlePosition.BOTTOM -> -0.52f
            }
            val overlaySettings = StaticOverlaySettings.Builder()
                .setOverlayFrameAnchor(0f, 0f)
                .setBackgroundFrameAnchor(0f, anchorY)
                .build()

            val bitmapOverlay = BitmapOverlay.createStaticBitmapOverlay(subtitleBitmap, overlaySettings)
            videoEffects += OverlayEffect(listOf(bitmapOverlay))
        }

        // Always create a dedicated AudioProcessor instance per EditedMediaItem
        if (!scene.isImage && originalAudioVolume in 0.01f..1.99f && originalAudioVolume != 1.0f) {
            audioProcessors += GainAudioProcessor(originalAudioVolume)
        }

        val itemBuilder = EditedMediaItem.Builder(mediaItemBuilder.build())
            .setEffects(Effects(audioProcessors, videoEffects))

        if (scene.isImage) {
            itemBuilder
                .setDurationUs(safeDurationMs * 1_000L)
                .setFrameRate(OUTPUT_FPS)
                .setRemoveAudio(true)
        } else if (originalAudioVolume <= 0.01f) {
            itemBuilder.setRemoveAudio(true)
        }

        return itemBuilder.build()
    }

    /**
     * Concatenates all scenes' TTS WAV files into a single 16-bit PCM WAV file aligned
     * frame-accurately to each scene's duration, with [ttsVolume] gain applied directly.
     */
    private fun buildUnifiedTtsWav(
        scenes: List<SceneItem>,
        ttsFilesBySceneId: Map<String, File>,
        ttsVolume: Float
    ): File? {
        val parsedMap = mutableMapOf<String, ParsedWav>()
        var targetSampleRate = 24_000
        var targetChannels = 1

        for ((sceneId, file) in ttsFilesBySceneId) {
            val parsed = parsePcm16Wav(file)
            if (parsed != null) {
                if (parsedMap.isEmpty()) {
                    targetSampleRate = parsed.sampleRate
                    targetChannels = parsed.numChannels
                }
                parsedMap[sceneId] = parsed
            }
        }
        if (parsedMap.isEmpty()) return null

        val bytesPerFrame = targetChannels * 2 // 16-bit PCM
        val clampedGain = ttsVolume.coerceIn(0f, 2.0f)
        val totalBytes = scenes.sumOf { scene ->
            val durMs = scene.effectiveDurationMs
            ((targetSampleRate.toLong() * durMs) / 1000L).toInt().coerceAtLeast(1) * bytesPerFrame
        }
        if (totalBytes <= 0) return null

        val outDir = File(context.cacheDir, "tts_merged").apply { mkdirs() }
        val outFile = File(outDir, "narration_${UUID.randomUUID()}.wav")

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + totalBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(targetChannels.toShort())
            putInt(targetSampleRate)
            putInt(targetSampleRate * bytesPerFrame)
            putShort(bytesPerFrame.toShort())
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(totalBytes)
        }

        FileOutputStream(outFile).use { fos ->
            fos.write(header.array())
            for (scene in scenes) {
                val durMs = scene.effectiveDurationMs
                val targetFrames = ((targetSampleRate.toLong() * durMs) / 1000L).toInt().coerceAtLeast(1)
                val sceneBuf = ByteArray(targetFrames * bytesPerFrame)

                val parsed = parsedMap[scene.id]
                if (parsed != null && parsed.sampleRate == targetSampleRate && parsed.numChannels == targetChannels) {
                    val copyLen = minOf(parsed.pcmBytes.size, sceneBuf.size)
                    System.arraycopy(parsed.pcmBytes, 0, sceneBuf, 0, copyLen)
                    if (clampedGain != 1.0f) {
                        applyGainPcm16(sceneBuf, copyLen, clampedGain)
                    }
                }
                fos.write(sceneBuf)
            }
        }
        Log.i(TAG, "Built unified TTS WAV: ${outFile.name}, rate=$targetSampleRate, ch=$targetChannels, bytes=$totalBytes")
        return outFile
    }

    private fun parsePcm16Wav(file: File): ParsedWav? = runCatching {
        val bytes = file.readBytes()
        if (bytes.size < 44) return null
        val header = ByteBuffer.wrap(bytes, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
        val audioFormat = header.getShort(20).toInt()
        if (audioFormat != 1) return null
        val numChannels = header.getShort(22).toInt().coerceAtLeast(1)
        val sampleRate = header.getInt(24).coerceAtLeast(8000)
        val bitsPerSample = header.getShort(34).toInt()
        if (bitsPerSample != 16) return null

        var offset = 12
        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(bytes, offset + 4, 4)
                .order(ByteOrder.LITTLE_ENDIAN).int
            if (chunkId == "data") {
                val dataStart = offset + 8
                val dataLength = chunkSize.coerceIn(0, bytes.size - dataStart)
                val pcm = bytes.copyOfRange(dataStart, dataStart + dataLength)
                return ParsedWav(sampleRate, numChannels, bitsPerSample, pcm)
            }
            val step = 8 + chunkSize.coerceAtLeast(0)
            if (step <= 8) break
            offset += step
        }
        null
    }.getOrNull()

    private fun applyGainPcm16(pcm: ByteArray, length: Int, gain: Float) {
        val buf = ByteBuffer.wrap(pcm, 0, length).order(ByteOrder.LITTLE_ENDIAN)
        var i = 0
        while (i + 1 < length) {
            val sample = buf.getShort(i).toInt()
            val scaled = (sample * gain).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            buf.putShort(i, scaled.toShort())
            i += 2
        }
    }
}
