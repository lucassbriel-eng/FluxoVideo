package com.hdmedia.downloader.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hdmedia.downloader.core.download.BatchDownloadWorker
import com.hdmedia.downloader.core.download.DownloadQueueStore
import com.hdmedia.downloader.core.download.YtDlpEngine
import com.hdmedia.downloader.data.model.CapturedMediaItem
import com.hdmedia.downloader.data.model.DownloadTask
import com.hdmedia.downloader.data.model.MediaType
import com.hdmedia.downloader.data.model.Platform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val tasks: StateFlow<List<DownloadTask>> = DownloadQueueStore.tasks
    val forceH264Compat: StateFlow<Boolean> = DownloadQueueStore.forceH264Compat

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _capturedItems = MutableStateFlow<List<CapturedMediaItem>>(emptyList())
    val capturedItems: StateFlow<List<CapturedMediaItem>> = _capturedItems.asStateFlow()

    private val _showBatchSheet = MutableStateFlow(false)
    val showBatchSheet: StateFlow<Boolean> = _showBatchSheet.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _updatingExtractor = MutableStateFlow(false)
    val updatingExtractor: StateFlow<Boolean> = _updatingExtractor.asStateFlow()

    fun updateUrlInput(value: String) {
        _urlInput.value = value
    }

    fun toggleH264Compat(enabled: Boolean) {
        DownloadQueueStore.setForceH264Compat(enabled)
    }

    fun enqueueFromLinkInput(): Boolean {
        val raw = Regex("""https://[^\s<>"']+""").find(_urlInput.value)?.value?.trimEnd('.',',',')').orEmpty()
        val valid = runCatching {
            val uri = java.net.URI(raw)
            raw.length <= 4096 && uri.host != null && uri.rawUserInfo == null && uri.port in listOf(-1,443)
        }.getOrDefault(false)
        if (!valid) {
            _statusBanner.value = "Cole um link HTTPS válido."
            return false
        }

        val isDirectImage = raw.substringBefore("?").lowercase().let {
            it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".webp")
        } || "pbs.twimg.com/media/" in raw.lowercase()

        val task = DownloadTask(
            url = raw,
            mediaType = if (isDirectImage) MediaType.PHOTO else MediaType.VIDEO_OR_POST,
            platform = Platform.detect(raw),
            label = if (isDirectImage) "Foto direta" else "Link direto"
        )
        val addedIds = DownloadQueueStore.addTasks(listOf(task))
        if (addedIds.isNotEmpty()) {
            BatchDownloadWorker.enqueueTasks(
                getApplication(),
                addedIds,
                forceH264Compat.value
            )
            _urlInput.value = ""
            _statusBanner.value = "Item enviado para a fila (${task.platform.displayName})"
        } else {
            _statusBanner.value = "Esse link ja esta ativo na fila."
        }
        return addedIds.isNotEmpty()
    }

    fun addCapturedBatch(newItems: List<CapturedMediaItem>) {
        _capturedItems.update { existing ->
            val seen = existing.map { it.url }.toSet()
            val fresh = newItems.filter { it.url !in seen }
            (existing + fresh).distinctBy { it.url }.take(500)
        }
        _statusBanner.value = "${_capturedItems.value.size} item(ns) no lote capturado"
    }

    fun clearCapturedBatch() {
        _capturedItems.value = emptyList()
    }

    fun toggleCapturedSelection(id: String) {
        _capturedItems.update { list ->
            list.map { if (it.id == id) it.copy(selected = !it.selected) else it }
        }
    }

    fun selectAllCaptured(selected: Boolean) {
        _capturedItems.update { list -> list.map { it.copy(selected = selected) } }
    }

    fun openBatchSheet(open: Boolean) {
        _showBatchSheet.value = open
    }

    fun downloadSelectedBatch() {
        val selected = _capturedItems.value.filter { it.selected }
        if (selected.isEmpty()) {
            _statusBanner.value = "Selecione pelo menos 1 item para baixar."
            return
        }

        val tasksToAdd = selected.map { item ->
            DownloadTask(
                url = item.url,
                mediaType = item.mediaType,
                platform = item.platform,
                label = item.label.ifBlank { item.resolutionText }
            )
        }
        val addedIds = DownloadQueueStore.addTasks(tasksToAdd)
        if (addedIds.isNotEmpty()) {
            BatchDownloadWorker.enqueueTasks(
                getApplication(),
                addedIds,
                forceH264Compat.value
            )
            _statusBanner.value = "${addedIds.size} item(ns) adicionados a fila."
        } else {
            _statusBanner.value = "Todos os itens selecionados ja estavam na fila."
        }
        _showBatchSheet.value = false
    }

    fun retryTask(taskId: String) {
        val reset = DownloadQueueStore.resetForRetry(taskId) ?: return
        BatchDownloadWorker.enqueueTasks(
            getApplication(),
            listOf(reset.id),
            forceH264Compat.value
        )
    }

    fun clearFinishedTasks() {
        DownloadQueueStore.clearFinished()
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun updateYtDlp() {
        if (_updatingExtractor.value) return
        _updatingExtractor.value = true
        _statusBanner.value = "Atualizando extrator yt-dlp..."
        viewModelScope.launch(Dispatchers.IO) {
            val res = YtDlpEngine.updateExtractor(getApplication())
            _updatingExtractor.value = false
            _statusBanner.value = res.getOrElse { "Erro ao atualizar: ${it.message}" }
        }
    }
}
