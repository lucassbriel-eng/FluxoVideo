package com.hdmedia.downloader

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.hdmedia.downloader.ui.MainViewModel
import com.hdmedia.downloader.ui.screens.BatchSelectionSheet
import com.hdmedia.downloader.ui.screens.InstagramBrowserScreen
import com.hdmedia.downloader.ui.screens.LinkDownloadScreen
import com.hdmedia.downloader.ui.screens.QueueScreen
import com.hdmedia.downloader.ui.theme.HDMediaDownloaderTheme

class MainActivity : ComponentActivity() {

    private var shared by mutableIntStateOf(0)
    private val viewModel: MainViewModel by viewModels()

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Apenas solicita permissao para exibir notificacoes de progresso */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (Build.VERSION.SDK_INT <= 28) {
            requestNotificationPermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        if (savedInstanceState == null) handleShareIntent(intent)

        setContent {
            HDMediaDownloaderTheme {
                var currentTab by rememberSaveable { mutableIntStateOf(0) }
                LaunchedEffect(shared) { if (shared > 0) currentTab = 0 }
                val snackbarHostState = remember { SnackbarHostState() }

                val urlInput by viewModel.urlInput.collectAsState()
                val forceH264 by viewModel.forceH264Compat.collectAsState()
                val updating by viewModel.updatingExtractor.collectAsState()
                val capturedItems by viewModel.capturedItems.collectAsState()
                val showBatchSheet by viewModel.showBatchSheet.collectAsState()
                val tasks by viewModel.tasks.collectAsState()
                val banner by viewModel.statusBanner.collectAsState()

                LaunchedEffect(banner) {
                    banner?.let {
                        snackbarHostState.showSnackbar(it)
                        viewModel.clearBanner()
                    }
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = currentTab == 0,
                                onClick = { currentTab = 0 },
                                icon = { Icon(Icons.Default.Link, contentDescription = null) },
                                label = { Text("Link") }
                            )
                            NavigationBarItem(
                                selected = currentTab == 1,
                                onClick = { currentTab = 1 },
                                icon = { Icon(Icons.Default.Language, contentDescription = null) },
                                label = { Text("Navegador") }
                            )
                            NavigationBarItem(
                                selected = currentTab == 2,
                                onClick = { currentTab = 2 },
                                icon = { Icon(Icons.Default.List, contentDescription = null) },
                                label = { Text("Fila (${tasks.size})") }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (currentTab) {
                            0 -> LinkDownloadScreen(
                                urlInput = urlInput,
                                forceH264Compat = forceH264,
                                updatingExtractor = updating,
                                onUrlChange = viewModel::updateUrlInput,
                                onToggleH264 = viewModel::toggleH264Compat,
                                onDownloadClick = {
                                    if (viewModel.enqueueFromLinkInput()) currentTab = 2
                                },
                                onUpdateExtractorClick = viewModel::updateYtDlp
                            )
                            1 -> InstagramBrowserScreen(
                                capturedCount = capturedItems.size,
                                onItemsCaptured = viewModel::addCapturedBatch,
                                onOpenBatchSheet = { viewModel.openBatchSheet(true) }
                            )
                            2 -> QueueScreen(
                                tasks = tasks,
                                onRetryTask = viewModel::retryTask,
                                onClearFinished = viewModel::clearFinishedTasks
                            )
                        }

                        if (showBatchSheet) {
                            BatchSelectionSheet(
                                items = capturedItems,
                                onToggleItem = viewModel::toggleCapturedSelection,
                                onSelectAll = viewModel::selectAllCaptured,
                                onClearAll = viewModel::clearCapturedBatch,
                                onConfirmDownload = {
                                    viewModel.downloadSelectedBatch()
                                    currentTab = 2
                                },
                                onDismiss = { viewModel.openBatchSheet(false) }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            val urlRegex = Regex("https?://\\S+")
            val match = urlRegex.find(sharedText)?.value
            if (!match.isNullOrBlank()) {
                viewModel.updateUrlInput(match)
                shared++
            }
        }
    }
}
