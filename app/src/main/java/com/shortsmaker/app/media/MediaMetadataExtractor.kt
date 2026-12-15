package com.shortsmaker.app.media

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.shortsmaker.app.domain.model.AttachedMedia
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaMetadataExtractor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    /**
     * Imports a user-selected Photo Picker / Document URI into app-managed storage so
     * Media3 Transformer and saved projects retain reliable read access across restarts.
     */
    suspend fun importVisualMedia(sourceUri: Uri): AttachedMedia = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(sourceUri).orEmpty()
        val displayName = queryDisplayName(sourceUri) ?: "media_${System.currentTimeMillis()}"
        val isImage = mimeType.startsWith("image/") ||
            displayName.endsWith(".jpg", ignoreCase = true) ||
            displayName.endsWith(".jpeg", ignoreCase = true) ||
            displayName.endsWith(".png", ignoreCase = true) ||
            displayName.endsWith(".webp", ignoreCase = true)

        val localUri = copyToLocalStorage(sourceUri, displayName, isImage) ?: sourceUri

        var width = 0
        var height = 0
        var durationMs = 0L

        if (isImage) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(localUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
                width = opts.outWidth.coerceAtLeast(0)
                height = opts.outHeight.coerceAtLeast(0)
            }
        } else {
            val retriever = MediaMetadataRetriever()
            runCatching {
                retriever.setDataSource(context, localUri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 5_000L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 1080
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 1920
            }
            runCatching { retriever.release() }
        }

        AttachedMedia(
            id = UUID.randomUUID().toString(),
            uri = localUri.toString(),
            isImage = isImage,
            displayName = displayName,
            durationMs = durationMs,
            width = width,
            height = height,
            mimeType = mimeType
        )
    }

    suspend fun importAudioMedia(sourceUri: Uri): Pair<String, String> = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(sourceUri) ?: "bgm_${System.currentTimeMillis()}.mp3"
        val localUri = copyToLocalStorage(sourceUri, displayName, isImage = false, subFolder = "imported_audio")
            ?: sourceUri
        localUri.toString() to displayName
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    private fun copyToLocalStorage(
        uri: Uri,
        displayName: String,
        isImage: Boolean,
        subFolder: String = "imported_media"
    ): Uri? {
        if (uri.scheme == "file") return uri
        return runCatching {
            val dir = File(context.filesDir, subFolder).apply { mkdirs() }
            val ext = displayName.substringAfterLast('.', "").takeIf { it.length in 2..5 }
                ?: if (isImage) "jpg" else "mp4"
            val target = File(dir, "${UUID.randomUUID()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: return null
            Uri.fromFile(target)
        }.getOrNull()
    }
}
