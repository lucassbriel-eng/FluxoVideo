package com.hdmedia.downloader.core.download

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.hdmedia.downloader.core.media.GallerySaver
import com.hdmedia.downloader.core.media.MediaQualitySelector
import com.hdmedia.downloader.data.model.Platform
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

object HttpPhotoDownloader {

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .followRedirects(true)
        .build()

    /**
     * Para X/Twitter testa automaticamente ?name=orig -> 4096x4096 -> large.
     * Salva o arquivo original sem recompressao na galeria (Pictures/HDMediaDownloader).
     */
    fun downloadBestPhoto(
        context: Context,
        rawUrl: String,
        platform: Platform,
        cookieHeader: String
    ): Result<Pair<Uri, String>> = runCatching {
        val candidates = if (platform == Platform.TWITTER) {
            MediaQualitySelector.buildTwitterPhotoCandidates(rawUrl)
        } else {
            listOf(rawUrl)
        }

        val tempFile = File.createTempFile("photo_",".tmp",context.cacheDir)
        var downloaded = false
        var detectedMime = "image/jpeg"

        try {
            for (candidateUrl in candidates) {
                val requestBuilder = Request.Builder()
                    .url(candidateUrl)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "image/avif,image/webp,image/png,image/jpeg,*/*")

                if (cookieHeader.isNotBlank()) {
                    requestBuilder.header("Cookie", cookieHeader)
                }
                if (platform == Platform.INSTAGRAM) {
                    requestBuilder.header("Referer", "https://www.instagram.com/")
                } else if (platform == Platform.TWITTER) {
                    requestBuilder.header("Referer", "https://x.com/")
                }

                val response = client.newCall(requestBuilder.build()).execute()
                response.use { res ->
                    if (!res.isSuccessful) return@use
                    val body = res.body ?: return@use
                    val contentType = res.header("Content-Type").orEmpty()
                    if (contentType.startsWith("text/html")) return@use

                    tempFile.outputStream().use { out ->
                        body.byteStream().copyTo(out, bufferSize = 64 * 1024)
                    }
                    if (tempFile.length() > 0) {
                        detectedMime = contentType.substringBefore(";").ifBlank { "image/jpeg" }
                        downloaded = true
                    }
                }
                if (downloaded) break
            }

            if (!downloaded) {
                error("Nao foi possivel baixar a imagem em alta resolucao.")
            }


            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
            check(bounds.outWidth > 0 && bounds.outHeight > 0) { "O endereço não devolveu uma imagem válida." }
            detectedMime = bounds.outMimeType ?: error("Imagem não reconhecida")
            val ext = extensionFromMime(detectedMime)
            val resLabel = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                "${bounds.outWidth}x${bounds.outHeight}"
            } else {
                "orig"
            }

            val finalName = "HD_${platform.name.lowercase()}_${resLabel}_${System.currentTimeMillis()}.$ext"
            val savedUri = tempFile.inputStream().use { input ->
                GallerySaver.saveStreamToGallery(context, input, finalName, detectedMime, isVideo = false)
            } ?: error("Falha ao gravar foto no MediaStore.")

            savedUri to resLabel
        } finally {
            tempFile.delete()
        }
    }

    private fun extensionFromMime(mime: String): String {
        return when (mime.lowercase()) {
            "image/gif" -> "gif"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/avif" -> "avif"
            else -> "jpg"
        }
    }
}
