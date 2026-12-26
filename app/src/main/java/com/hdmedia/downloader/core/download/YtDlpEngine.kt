package com.hdmedia.downloader.core.download

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import com.hdmedia.downloader.HDDownloaderApp
import com.hdmedia.downloader.data.model.Mp4Inspection
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File

object YtDlpEngine {

    private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "mov")
    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "avif")

    fun ensureInitialized(context: Context) {
        if (!HDDownloaderApp.isEngineReady) {
            YoutubeDL.getInstance().init(context)
            FFmpeg.getInstance().init(context)
            HDDownloaderApp.isEngineReady = true
        }
    }

    fun updateExtractor(context: Context): Result<String> = runCatching {
        ensureInitialized(context)
        val status = YoutubeDL.getInstance().updateYoutubeDL(
            context,
            YoutubeDL.UpdateChannel.NIGHTLY
        )
        "Extrator atualizado: ${status?.name ?: "OK"}"
    }

    /**
     * Baixa videos (ou lotes como destaques e carrosseis de um unico link) com protecao contra tela preta:
     * 1) Usa -S "res:1440,vcodec:h264,acodec:m4a,ext:mp4:m4a"
     *    No yt-dlp, "res" avalia o menor lado, funcionando igualmente para 16:9 e 9:16 (Reels/TikTok).
     *    Resultado: 1440p se disponivel -> 1080p -> maior disponivel abaixo de 1080p.
     * 2) Faz merge automatico DASH via FFmpeg com audio AAC e -movflags +faststart.
     * 3) Verifica as faixas reais com MediaExtractor. Se vier AV1/VP9 ou sem compatibilidade H.264,
     *    executa re-encode seguro para libx264 + yuv420p + aac.
     */
    fun downloadAndVerify(
        context: Context,
        url: String,
        workDir: File,
        cookieFile: File?,
        forceH264Compat: Boolean,
        processId: String,
        onProgress: (progress: Float, message: String) -> Unit
    ): Result<List<File>> = runCatching {
        ensureInitialized(context)
        if (!workDir.exists()) workDir.mkdirs()

        // Limpa sobras de execucoes anteriores nessa pasta temporaria
        workDir.listFiles()?.forEach { it.delete() }

        val outputTemplate = "${workDir.absolutePath}/%(playlist_index|01)s_%(id)s.%(ext)s"
        val request = buildBaseRequest(url, outputTemplate, cookieFile)

        // Merge lossless de video + audio em AAC + faststart (evita tela preta por moov atom no final)
        request.addOption(
            "--postprocessor-args",
            "Merger+ffmpeg:-c:v copy -c:a aac -b:a 192k -movflags +faststart"
        )

        onProgress(0.05f, "Extraindo formatos em alta definicao")
        YoutubeDL.getInstance().execute(request, processId) { progress, eta, line ->
            val pct = (progress / 100f).coerceIn(0f, 1f)
            val msg = when {
                "Merger" in line || "Merging" in line -> "Agrupando video e audio (FFmpeg)"
                "Fixup" in line -> "Corrigindo cabecalho MP4"
                eta > 0 -> "Baixando ${progress.toInt()}% (ETA ${eta}s)"
                else -> "Baixando ${progress.toInt()}%"
            }
            onProgress(pct, msg)
        }

        val downloadedFiles = workDir.listFiles()
            ?.filter { it.isFile && it.length() > 0 }
            ?.sortedBy { it.name }
            .orEmpty()

        if (downloadedFiles.isEmpty()) {
            error("Nenhum arquivo foi baixado. Verifique se o link exige login ou se o extrator precisa ser atualizado.")
        }

        val verifiedFiles = mutableListOf<File>()
        val isSingleItem = downloadedFiles.size == 1

        for (file in downloadedFiles) {
            val ext = file.extension.lowercase()
            when {
                ext in IMAGE_EXTENSIONS -> verifiedFiles.add(file)
                ext in VIDEO_EXTENSIONS -> {
                    val inspection = inspectMp4(file)
                    if (!inspection.hasVideo) {
                        if (isSingleItem) {
                            onProgress(0.5f, "Faixa de video ausente; tentando fallback H.264")
                            val repaired = downloadWithH264Recode(
                                url = url,
                                workDir = workDir,
                                cookieFile = cookieFile,
                                processId = "${processId}_fix",
                                onProgress = onProgress
                            )
                            return@runCatching repaired
                        } else {
                            error("O arquivo ${file.name} foi baixado sem faixa de video.")
                        }
                    }

                    if (forceH264Compat && !inspection.isH264) {
                        onProgress(0.88f, "Codec ${inspection.videoMime} detectado; convertendo para H.264")
                        if (isSingleItem) {
                            val repaired = downloadWithH264Recode(
                                url = url,
                                workDir = workDir,
                                cookieFile = cookieFile,
                                processId = "${processId}_h264",
                                onProgress = onProgress
                            )
                            return@runCatching repaired
                        }
                    }
                    verifiedFiles.add(file)
                }
            }
        }

        if (verifiedFiles.isEmpty()) {
            error("Nenhum arquivo de foto ou video valido encontrado apos o download.")
        }

        verifiedFiles
    }

    private fun downloadWithH264Recode(
        url: String,
        workDir: File,
        cookieFile: File?,
        processId: String,
        onProgress: (Float, String) -> Unit
    ): List<File> {
        val retryDir = File(workDir, "h264_retry").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val outputTemplate = "${retryDir.absolutePath}/%(playlist_index|01)s_%(id)s.%(ext)s"
        val request = buildBaseRequest(url, outputTemplate, cookieFile).apply {
            addOption("--recode-video", "mp4")
            addOption(
                "--postprocessor-args",
                "VideoConvertor+ffmpeg:-c:v libx264 -preset veryfast -crf 20 -pix_fmt yuv420p -c:a aac -b:a 192k -movflags +faststart"
            )
        }

        YoutubeDL.getInstance().execute(request, processId) { progress, _, line ->
            val pct = (progress / 100f).coerceIn(0f, 1f)
            val msg = if ("VideoConvertor" in line) "Re-encodando para H.264 compativel" else "Rebaixando ${progress.toInt()}%"
            onProgress(pct, msg)
        }

        val files = retryDir.listFiles()
            ?.filter { it.isFile && it.length() > 0 && it.extension.lowercase() in (VIDEO_EXTENSIONS + IMAGE_EXTENSIONS) }
            ?.sortedBy { it.name }
            .orEmpty()

        if (files.isEmpty()) error("Falha na conversao para H.264 compativel.")
        val firstVideo = files.firstOrNull { it.extension.lowercase() in VIDEO_EXTENSIONS }
        if (firstVideo != null && !inspectMp4(firstVideo).hasVideo) {
            error("Arquivo convertido ainda nao possui faixa de video valida.")
        }
        return files
    }

    private fun buildBaseRequest(
        url: String,
        outputTemplate: String,
        cookieFile: File?
    ): YoutubeDLRequest {
        return YoutubeDLRequest(url).apply {
            // Prioridade automatica para 16:9 e 9:16:
            // 1440p -> 1080p -> maior disponivel abaixo de 1080p.
            // Prefere H.264 (avc1) + AAC (m4a) para evitar tela preta.
            addOption("-S", "res:1440,vcodec:h264,acodec:m4a,ext:mp4:m4a")
            addOption("-f", "bv*+ba/b")
            addOption("--merge-output-format", "mp4")
            addOption("--yes-playlist")
            addOption("--ignore-errors")
            addOption("--no-mtime")
            addOption("--retries", "3")
            addOption("--fragment-retries", "5")
            addOption("-o", outputTemplate)

            if (cookieFile != null && cookieFile.exists() && cookieFile.length() > 0) {
                addOption("--cookies", cookieFile.absolutePath)
            }
        }
    }

    fun inspectMp4(file: File): Mp4Inspection {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(file.absolutePath)
            var hasVideo = false
            var hasAudio = false
            var videoMime: String? = null
            var width = 0
            var height = 0

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/")) {
                    hasVideo = true
                    videoMime = mime
                    if (format.containsKey(MediaFormat.KEY_WIDTH)) {
                        width = format.getInteger(MediaFormat.KEY_WIDTH)
                    }
                    if (format.containsKey(MediaFormat.KEY_HEIGHT)) {
                        height = format.getInteger(MediaFormat.KEY_HEIGHT)
                    }
                } else if (mime.startsWith("audio/")) {
                    hasAudio = true
                }
            }
            Mp4Inspection(hasVideo, hasAudio, videoMime, width, height)
        } catch (e: Exception) {
            Mp4Inspection(false, false, null, 0, 0)
        } finally {
            runCatching { extractor.release() }
        }
    }
}
