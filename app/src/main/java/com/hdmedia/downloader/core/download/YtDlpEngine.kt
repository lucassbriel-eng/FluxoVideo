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

    @Synchronized fun ensureInitialized(context: Context) {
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
            YoutubeDL.UpdateChannel.STABLE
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
        for (file in downloadedFiles) {
            when (file.extension.lowercase()) {
                in IMAGE_EXTENSIONS -> {
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeFile(file.path, bounds)
                    check(bounds.outWidth > 0 && bounds.outHeight > 0) { "Imagem inválida" }
                    verifiedFiles.add(file)
                }
                in VIDEO_EXTENSIONS -> {
                    val before = inspectMp4(file)
                    val convert = !before.hasVideo || (forceH264Compat && !before.isH264)
                    val out = if (convert) {
                        onProgress(0.90f, "Convertendo para H.264")
                        transcode(context,file)
                    } else file
                    val after = if (convert) inspectMp4(out) else before
                    check(after.hasVideo && after.width > 0 && after.height > 0 &&
                        (!forceH264Compat || after.isH264) && (!before.hasAudio || after.hasAudio)) {
                        "Vídeo incompatível ou incompleto. Confira o formato de origem."
                    }
                    verifiedFiles.add(out)
                }
            }
        }
        check(verifiedFiles.isNotEmpty()) { "O link não retornou mídia compatível." }
        verifiedFiles
    }

    fun transcode(context: Context, source: File): File {
        val bin = File(context.applicationInfo.nativeLibraryDir, "libffmpeg.so")
        val packages = File(context.noBackupFilesDir,"youtubedl-android/packages")
        val target = File(source.parentFile, source.nameWithoutExtension + "_avc.mp4")
        val pb = ProcessBuilder(bin.absolutePath, "-nostdin", "-loglevel","error", "-y", "-i",source.path,
            "-map","0:v:0","-map","0:a:0?", "-vf","scale=trunc(iw/2)*2:trunc(ih/2)*2",
            "-c:v","libx264","-threads","2","-preset","veryfast","-pix_fmt","yuv420p","-crf","20",
            "-c:a","aac","-b:a","192k","-movflags","+faststart",target.path)
        pb.environment()["LD_LIBRARY_PATH"] = listOf("python","ffmpeg").joinToString(":") {
            File(packages,"$it/usr/lib").path
        }
        val proc = pb.redirectErrorStream(true).start()
        try {
            proc.inputStream.bufferedReader().useLines { lines -> lines.forEach { _ -> } }
            check(proc.waitFor() == 0 && target.length() > 0) {
                "Falha na conversão H.264. Tente a opção de formato original."
            }
            return target
        } finally { proc.destroy() }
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
            addOption("-f", "bv*+ba/b/bv")
            addOption("--merge-output-format", "mp4")
            addOption("--yes-playlist")
            addOption("--abort-on-error")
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
