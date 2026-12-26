package com.hdmedia.downloader

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HDDownloaderApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        com.hdmedia.downloader.core.download.DownloadQueueStore.init(this)
        cacheDir.listFiles()?.filter { it.name.startsWith("ig_session_") }?.forEach { it.delete() }
        createNotificationChannel()
        initExtractors()
    }

    private fun initExtractors() {
        appScope.launch {
            runCatching {
                com.hdmedia.downloader.core.download.YtDlpEngine.ensureInitialized(this@HDDownloaderApp)
                isEngineReady = true
            }.onFailure { error ->
                Log.e("HDDownloaderApp", "Falha ao inicializar YoutubeDL/FFmpeg", error)
                initError = error.message
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                DOWNLOAD_CHANNEL_ID,
                "Downloads em Alta Definicao",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Progresso dos downloads de fotos e videos em lote"
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val DOWNLOAD_CHANNEL_ID = "hd_media_downloads"

        @Volatile
        var isEngineReady: Boolean = false

        @Volatile
        var initError: String? = null
    }
}
