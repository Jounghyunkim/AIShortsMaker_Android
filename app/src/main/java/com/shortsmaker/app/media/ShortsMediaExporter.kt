package com.shortsmaker.app.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles saving exported 9:16 MP4 files to the Android Gallery (MediaStore)
 * and sharing directly to YouTube Shorts or the Android Share Sheet.
 */
@Singleton
class ShortsMediaExporter @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun saveVideoToGallery(sourceFile: File, title: String): Uri? {
        if (!sourceFile.exists()) return null

        val cleanName = title
            .replace(Regex("[^a-zA-Z0-9가-힣 _-]"), "")
            .trim()
            .take(32)
            .ifBlank { "ShortsMaker_${System.currentTimeMillis()}" }
        val fileName = "${cleanName}_${System.currentTimeMillis()}.mp4"

        return runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ShortsMaker")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }

            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }

            val targetUri = resolver.insert(collection, values) ?: return null
            resolver.openOutputStream(targetUri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val completeValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(targetUri, completeValues, null, null)
            }
            targetUri
        }.getOrNull()
    }

    fun buildShareIntent(
        outputFilePath: String,
        galleryUriString: String?,
        title: String,
        hashtags: List<String>,
        preferYouTube: Boolean = false
    ): Intent {
        val shareUri: Uri = galleryUriString?.let { Uri.parse(it) } ?: run {
            val file = File(outputFilePath)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }

        val caption = buildString {
            append(title)
            if (hashtags.isNotEmpty()) {
                append("\n")
                append(hashtags.joinToString(" "))
            }
        }

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        if (preferYouTube) {
            val ytPackage = "com.google.android.youtube"
            val ytIntent = Intent(sendIntent).setPackage(ytPackage)
            if (ytIntent.resolveActivity(context.packageManager) != null) {
                return ytIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        return Intent.createChooser(sendIntent, "YouTube Shorts로 공유")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
