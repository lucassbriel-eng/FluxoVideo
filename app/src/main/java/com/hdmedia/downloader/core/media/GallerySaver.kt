package com.hdmedia.downloader.core.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

object GallerySaver {

    private const val APP_FOLDER = "HDMediaDownloader"

    fun saveFileToGallery(
        context: Context,
        sourceFile: File,
        isVideo: Boolean,
        customName: String? = null
    ): Uri? {
        val ext = sourceFile.extension.lowercase().ifBlank { if (isVideo) "mp4" else "jpg" }
        val mimeType = guessMimeType(ext, isVideo)
        val safeName = sanitizeFileName(customName ?: sourceFile.nameWithoutExtension) + ".$ext"

        return FileInputStream(sourceFile).use { input ->
            saveStreamToGallery(context, input, safeName, mimeType, isVideo)
        }
    }

    fun saveStreamToGallery(
        context: Context,
        inputStream: InputStream,
        fileName: String,
        mimeType: String,
        isVideo: Boolean
    ): Uri? {
        val resolver = context.contentResolver
        val collection = if (isVideo) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
        }

        val relativeRoot = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$relativeRoot/$APP_FOLDER")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val uri = resolver.insert(collection, values) ?: return null

        return try {
            resolver.openOutputStream(uri)?.use { output ->
                inputStream.copyTo(output, bufferSize = 64 * 1024)
            } ?: error("Falha ao abrir OutputStream para $uri")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80).trim('_')
        return cleaned.ifBlank { "media_${System.currentTimeMillis()}" }
    }

    fun guessMimeType(ext: String, isVideo: Boolean): String {
        return when (ext.lowercase()) {
            "mp4" -> "video/mp4"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            "mov" -> "video/quicktime"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "avif" -> "image/avif"
            else -> if (isVideo) "video/mp4" else "image/jpeg"
        }
    }
}
