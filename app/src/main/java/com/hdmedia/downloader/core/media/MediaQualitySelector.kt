package com.hdmedia.downloader.core.media

import com.hdmedia.downloader.data.model.MediaFormat

object MediaQualitySelector {

    val PHOTO_TARGET_RESOLUTIONS = listOf(3840, 2880, 1440)

    /**
     * Video:
     * 1. 1440p (se for original / disponivel)
     * 2. 1080p
     * 3. Maior resolucao disponivel abaixo de 1080p
     */
    fun selectBestVideo(formats: List<MediaFormat>): MediaFormat? {
        val videos = formats.filter { it.isVideo && it.width > 0 && it.height > 0 }
        if (videos.isEmpty()) return null

        val p1440 = videos.filter { it.qualityP in 1400..1500 }
        if (p1440.isNotEmpty()) return pickBestCodec(p1440)

        val p1080 = videos.filter { it.qualityP in 1050..1120 }
        if (p1080.isNotEmpty()) return pickBestCodec(p1080)

        return videos
            .filter { it.qualityP < 1050 }
            .sortedWith(
                compareByDescending<MediaFormat> { it.qualityP }
                    .thenByDescending { it.ext.equals("mp4", ignoreCase = true) }
                    .thenByDescending { it.hasAudio }
            )
            .firstOrNull()
            ?: pickBestCodec(videos)
    }

    /**
     * Foto:
     * Prioriza 3840p -> 2880p -> 1440p (medido pelo maior lado).
     * Se nao houver nenhuma dessas, pega a maior quantidade real de pixels disponivel.
     */
    fun selectBestPhoto(formats: List<MediaFormat>): MediaFormat? {
        val photos = formats.filter { !it.isVideo && it.width > 0 && it.height > 0 }
        if (photos.isEmpty()) return null

        for (target in PHOTO_TARGET_RESOLUTIONS) {
            val match = photos
                .filter { maxOf(it.width, it.height) >= target }
                .maxByOrNull { it.totalPixels }
            if (match != null) return match
        }

        return photos.maxByOrNull { it.totalPixels }
    }

    /**
     * Gera candidatos para imagens do X/Twitter em resolucao maxima.
     */
    fun buildTwitterPhotoCandidates(rawUrl: String): List<String> {
        if ("pbs.twimg.com/media/" !in rawUrl) return listOf(rawUrl)
        val base = rawUrl.substringBefore("?")
        val ext = base.substringAfterLast(".", "jpg")
        val formatParam = Regex("format=([a-zA-Z0-9]+)").find(rawUrl)?.groupValues?.get(1) ?: ext
        return listOf(
            "$base?format=$formatParam&name=orig",
            "$base?format=$formatParam&name=4096x4096",
            "$base?format=$formatParam&name=large",
            rawUrl
        ).distinct()
    }

    private fun pickBestCodec(candidates: List<MediaFormat>): MediaFormat {
        return candidates
            .sortedWith(
                compareByDescending<MediaFormat> { it.ext.equals("mp4", ignoreCase = true) }
                    .thenByDescending { it.hasAudio }
                    .thenByDescending { it.totalPixels }
            )
            .first()
    }
}
