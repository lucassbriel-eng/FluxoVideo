package com.hdmedia.downloader.core.download

import com.hdmedia.downloader.data.model.DownloadStatus
import com.hdmedia.downloader.data.model.DownloadTask
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object DownloadQueueStore {

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private val _forceH264Compat = MutableStateFlow(true)
    val forceH264Compat: StateFlow<Boolean> = _forceH264Compat.asStateFlow()

    fun setForceH264Compat(enabled: Boolean) {
        _forceH264Compat.value = enabled
    }

    fun addTasks(newTasks: List<DownloadTask>): List<String> {
        val addedIds = mutableListOf<String>()
        _tasks.update { current ->
            val activeUrls = current
                .filter { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.MERGING }
                .map { it.url }
                .toSet()

            val uniqueToAdd = newTasks.filter { it.url !in activeUrls }
            addedIds.addAll(uniqueToAdd.map { it.id })
            uniqueToAdd + current
        }
        return addedIds
    }

    fun getTask(id: String): DownloadTask? {
        return _tasks.value.firstOrNull { it.id == id }
    }

    fun updateTask(
        id: String,
        status: DownloadStatus? = null,
        progress: Float? = null,
        statusMessage: String? = null,
        savedFilesCount: Int? = null,
        errorMessage: String? = null
    ) {
        _tasks.update { list ->
            list.map { task ->
                if (task.id != id) task
                else task.copy(
                    status = status ?: task.status,
                    progress = progress ?: task.progress,
                    statusMessage = statusMessage ?: task.statusMessage,
                    savedFilesCount = savedFilesCount ?: task.savedFilesCount,
                    errorMessage = errorMessage
                )
            }
        }
    }

    fun resetForRetry(id: String): DownloadTask? {
        var found: DownloadTask? = null
        _tasks.update { list ->
            list.map { task ->
                if (task.id != id) task
                else {
                    val reset = task.copy(
                        status = DownloadStatus.QUEUED,
                        progress = 0f,
                        statusMessage = "Na fila para nova tentativa",
                        errorMessage = null
                    )
                    found = reset
                    reset
                }
            }
        }
        return found
    }

    fun clearFinished() {
        _tasks.update { list ->
            list.filter { it.status != DownloadStatus.COMPLETED && it.status != DownloadStatus.FAILED }
        }
    }
}
