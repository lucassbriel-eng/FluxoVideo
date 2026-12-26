package com.hdmedia.downloader.data.model

import java.util.UUID

enum class MediaType {
    VIDEO_OR_POST,
    PHOTO
}

enum class Platform(val displayName: String) {
    INSTAGRAM("Instagram"),
    TIKTOK("TikTok"),
    TWITTER("X / Twitter"),
    GENERIC("Link Geral");

    companion object {
        fun detect(url: String): Platform {
            val host = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull() ?: return GENERIC
            fun matches(domain: String) = host == domain || host.endsWith(".$domain")
            return when {
                matches("instagram.com") || matches("cdninstagram.com") || matches("fbcdn.net") -> INSTAGRAM
                matches("tiktok.com") -> TIKTOK
                matches("twitter.com") || matches("x.com") || matches("twimg.com") -> TWITTER
                else -> GENERIC
            }
        }
    }
}

enum class DownloadStatus(val label: String) {
    QUEUED("Na fila"),
    RUNNING("Baixando"),
    MERGING("Agrupando / Validando"),
    COMPLETED("Concluido"),
    FAILED("Erro")
}

data class MediaFormat(
    val id: String,
    val url: String,
    val width: Int,
    val height: Int,
    val isVideo: Boolean,
    val ext: String,
    val hasAudio: Boolean = false
) {
    // Menor lado normaliza 16:9 e 9:16 (ex: 1080x1920 -> 1080p)
    val qualityP: Int
        get() = minOf(width, height)

    val totalPixels: Long
        get() = width.toLong() * height.toLong()
}

data class CapturedMediaItem(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val mediaType: MediaType,
    val platform: Platform = Platform.detect(url),
    val width: Int = 0,
    val height: Int = 0,
    val label: String = "",
    val selected: Boolean = true
) {
    val resolutionText: String
        get() = if (width > 0 && height > 0) "${width}x${height}" else "Auto (HD)"
}

data class DownloadTask(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val mediaType: MediaType,
    val platform: Platform = Platform.detect(url),
    val label: String = "",
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val progress: Float = 0f,
    val statusMessage: String = "Aguardando inicio",
    val savedFilesCount: Int = 0,
    val errorMessage: String? = null
)

data class Mp4Inspection(
    val hasVideo: Boolean,
    val hasAudio: Boolean,
    val videoMime: String?,
    val width: Int,
    val height: Int
) {
    val isH264: Boolean
        get() = videoMime.equals("video/avc", ignoreCase = true)
}
