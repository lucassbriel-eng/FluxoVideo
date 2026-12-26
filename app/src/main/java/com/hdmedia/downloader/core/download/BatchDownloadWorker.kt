package com.hdmedia.downloader.core.download

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hdmedia.downloader.HDDownloaderApp
import com.hdmedia.downloader.core.media.GallerySaver
import com.hdmedia.downloader.data.model.DownloadStatus
import com.hdmedia.downloader.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File

class BatchDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val videoExtensions = setOf("mp4", "mkv", "webm", "mov")

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return createForegroundInfo("Preparando fila de downloads...", 0, 1)
    }

    override suspend fun doWork(): Result = coroutineScope {
        val taskIds = inputData.getStringArray(KEY_TASK_IDS)?.toList().orEmpty()
        val forceH264 = inputData.getBoolean(KEY_FORCE_H264, true)
        if (taskIds.isEmpty()) return@coroutineScope Result.success()

        setForeground(createForegroundInfo("Iniciando ${taskIds.size} item(ns)...", 0, taskIds.size))


        // Limita a 2 downloads simultaneos para evitar bloqueio de rate limit e estouro de RAM

        var finishedCount = 0

        val jobs = taskIds.map { taskId ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val target = DownloadQueueStore.getTask(taskId) ?: return@withPermit
                    if (target.status == DownloadStatus.COMPLETED || target.status == DownloadStatus.FAILED) return@withPermit
                    var session: File? = null
                    try {
                        if (target.mediaType != MediaType.PHOTO)
                            session = com.hdmedia.downloader.core.browser.Session.forPost(applicationContext, target.url)
                        processSingleTask(taskId, session, forceH264)
                    } catch (cancel: kotlinx.coroutines.CancellationException) {
                        throw cancel
                    } catch (error: Exception) {
                        DownloadQueueStore.updateTask(taskId, DownloadStatus.FAILED, 0f,
                            "Falha ao processar. Confira a conexão, o espaço e as permissões.")
                    } finally {
                        session?.delete()
                        File(applicationContext.cacheDir,"dl_$taskId").deleteRecursively()
                    }
                    synchronized(this@BatchDownloadWorker) {
                        finishedCount++
                    }
                    setForeground(
                        createForegroundInfo(
                            "Concluidos $finishedCount de ${taskIds.size}",
                            finishedCount,
                            taskIds.size
                        )
                    )
                }
            }
        }

        jobs.awaitAll()
        Result.success()
    }

    private fun processSingleTask(taskId: String, cookieFile: File?, forceH264: Boolean) {
        val task = DownloadQueueStore.getTask(taskId) ?: return

        DownloadQueueStore.updateTask(
            id = taskId,
            status = DownloadStatus.RUNNING,
            progress = 0.05f,
            statusMessage = "Iniciando download..."
        )

        if (task.mediaType == MediaType.PHOTO) {
            val cookieHeader = ""
            val result = HttpPhotoDownloader.downloadBestPhoto(
                context = applicationContext,
                rawUrl = task.url,
                platform = task.platform,
                cookieHeader = cookieHeader
            )
            result.onSuccess { (_, resLabel) ->
                DownloadQueueStore.updateTask(
                    id = taskId,
                    status = DownloadStatus.COMPLETED,
                    progress = 1f,
                    statusMessage = "Foto salva ($resLabel)",
                    savedFilesCount = 1
                )
            }.onFailure { err ->
                DownloadQueueStore.updateTask(
                    id = taskId,
                    status = DownloadStatus.FAILED,
                    progress = 0f,
                    statusMessage = "Falha ao baixar foto",
                    errorMessage = err.message ?: "Erro desconhecido"
                )
            }
            return
        }

        val workDir = File(applicationContext.cacheDir, "dl_$taskId")
        val result = YtDlpEngine.downloadAndVerify(
            context = applicationContext,
            url = task.url,
            workDir = workDir,
            cookieFile = cookieFile,
            forceH264Compat = forceH264,
            processId = taskId,
            onProgress = { pct, msg ->
                val st = if ("Agrupando" in msg || "Re-encodando" in msg || "Corrigindo" in msg) {
                    DownloadStatus.MERGING
                } else {
                    DownloadStatus.RUNNING
                }
                DownloadQueueStore.updateTask(
                    id = taskId,
                    status = st,
                    progress = pct,
                    statusMessage = msg
                )
            }
        )

        result.onSuccess { files ->
            var saved = 0
            files.forEach { file ->
                val isVideo = file.extension.lowercase() in videoExtensions
                val savedUri = GallerySaver.saveFileToGallery(
                    context = applicationContext,
                    sourceFile = file,
                    isVideo = isVideo,
                    customName = "HD_${task.platform.name.lowercase()}_${file.nameWithoutExtension}"
                )
                if (savedUri != null) saved++
            }
            workDir.deleteRecursively()

            if (saved == files.size) {
                DownloadQueueStore.updateTask(
                    id = taskId,
                    status = DownloadStatus.COMPLETED,
                    progress = 1f,
                    statusMessage = "$saved arquivo(s) salvo(s) na galeria",
                    savedFilesCount = saved
                )
            } else {
                DownloadQueueStore.updateTask(
                    id = taskId,
                    status = DownloadStatus.FAILED,
                    progress = 0f,
                    statusMessage = "Falha ao salvar no MediaStore",
                    errorMessage = "Somente $saved de ${files.size} arquivos foram salvos. Confira o espaço livre."
                )
            }
        }.onFailure { err ->
            workDir.deleteRecursively()
            DownloadQueueStore.updateTask(
                id = taskId,
                status = DownloadStatus.FAILED,
                progress = 0f,
                statusMessage = "Erro no processamento",
                errorMessage = if (err is IllegalStateException) err.message else "Confira o link, a autorização de acesso e o extrator."
            )
        }
    }

    private fun createForegroundInfo(text: String, progress: Int, max: Int): ForegroundInfo {
        val notification = NotificationCompat.Builder(
            applicationContext,
            HDDownloaderApp.DOWNLOAD_CHANNEL_ID
        )
            .setContentTitle("HD Media Downloader")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setProgress(max.coerceAtLeast(1), progress, max == 0)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                id.hashCode() or 1,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(id.hashCode() or 1, notification)
        }
    }

    companion object {
        const val KEY_TASK_IDS = "task_ids"
        const val KEY_FORCE_H264 = "force_h264"
        private val semaphore = Semaphore(2)

        fun enqueueTasks(context: Context, taskIds: List<String>, forceH264: Boolean) {
            if (taskIds.isEmpty()) return
            if (taskIds.size > 80) {
                taskIds.chunked(80).forEach { enqueueTasks(context,it,forceH264) }
                return
            }
            val data = Data.Builder()
                .putStringArray(KEY_TASK_IDS, taskIds.toTypedArray())
                .putBoolean(KEY_FORCE_H264, forceH264)
                .build()

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<BatchDownloadWorker>()
                .setInputData(data)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
