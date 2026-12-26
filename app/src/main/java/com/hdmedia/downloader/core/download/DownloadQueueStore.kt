package com.hdmedia.downloader.core.download

import com.hdmedia.downloader.data.model.MediaType
import com.hdmedia.downloader.data.model.DownloadStatus
import com.hdmedia.downloader.data.model.DownloadTask
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import android.content.Context
import org.json.JSONArray

object DownloadQueueStore {

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private val _forceH264Compat = MutableStateFlow(true)
    val forceH264Compat: StateFlow<Boolean> = _forceH264Compat.asStateFlow()

    private lateinit var prefs: android.content.SharedPreferences
    fun init(context: Context) {
        prefs = context.getSharedPreferences("queue", Context.MODE_PRIVATE)
        _forceH264Compat.value = prefs.getBoolean("h264", true)
        _tasks.value = prefs.all.filterKeys { it.startsWith("item_") }.values.mapNotNull { raw ->
            runCatching {
                val data = JSONArray(raw as String)
                val state = DownloadStatus.valueOf(data.getString(4))
                DownloadTask(id = data.getString(0), url = data.getString(1),
                    mediaType = MediaType.valueOf(data.getString(2)), label = data.getString(3),
                    status = state, statusMessage = data.getString(5), savedFilesCount = data.optInt(6),
                    progress = if (state == DownloadStatus.COMPLETED) 1f else 0f,
                    errorMessage = data.optString(7).ifBlank { null })
            }.getOrNull()
        }.sortedByDescending { prefs.getLong("time_"+it.id, 0L) }
    }
    private fun save(task: DownloadTask) {
        val row = JSONArray().put(task.id).put(task.url).put(task.mediaType.name).put(task.label)
            .put(task.status.name).put(task.statusMessage).put(task.savedFilesCount).put(task.errorMessage.orEmpty())
        prefs.edit().putString("item_"+task.id, row.toString()).putLong("time_"+task.id,System.currentTimeMillis()).apply()
    }

    fun setForceH264Compat(enabled: Boolean) {
        _forceH264Compat.value = enabled
        prefs.edit().putBoolean("h264",enabled).apply()
    }

    @Synchronized fun addTasks(newTasks: List<DownloadTask>): List<String> {
        val addedIds = mutableListOf<String>()
        _tasks.update { current ->
            val activeUrls = current
                .filter { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.MERGING }
                .map { it.url }
                .toSet()

            val uniqueToAdd = newTasks.distinctBy { it.url }.filter { it.url !in activeUrls }
            uniqueToAdd.forEach(::save)
            addedIds.addAll(uniqueToAdd.map { it.id })
            uniqueToAdd + current
        }
        return addedIds
    }

    fun getTask(id: String): DownloadTask? {
        return _tasks.value.firstOrNull { it.id == id }
    }

    @Synchronized fun updateTask(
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
        if (status == DownloadStatus.COMPLETED || status == DownloadStatus.FAILED)
            getTask(id)?.let(::save)
    }

    @Synchronized fun resetForRetry(id: String): DownloadTask? {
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
        found?.let(::save)
        return found
    }

    @Synchronized fun clearFinished() {
        val edit = prefs.edit()
        _tasks.value.filter { it.status == DownloadStatus.COMPLETED || it.status == DownloadStatus.FAILED }
            .forEach { edit.remove("item_"+it.id).remove("time_"+it.id) }
        edit.apply()
        _tasks.update { list ->
            list.filter { it.status != DownloadStatus.COMPLETED && it.status != DownloadStatus.FAILED }
        }
    }
}
