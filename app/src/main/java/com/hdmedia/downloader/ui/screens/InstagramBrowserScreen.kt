package com.hdmedia.downloader.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.hdmedia.downloader.core.browser.InstagramBatchBridge
import com.hdmedia.downloader.data.model.CapturedMediaItem
import kotlinx.coroutines.delay

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InstagramBrowserScreen(
    capturedCount: Int,
    onItemsCaptured: (List<CapturedMediaItem>) -> Unit,
    onOpenBatchSheet: () -> Unit
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var autoScrollActive by remember { mutableStateOf(false) }

    // Loop de auto-scroll + captura continua para coletar perfis e grades longas
    LaunchedEffect(autoScrollActive, webViewRef) {
        while (autoScrollActive && webViewRef != null) {
            webViewRef?.evaluateJavascript(InstagramBatchBridge.CAPTURE_SCRIPT, null)
            delay(1100)
            webViewRef?.evaluateJavascript(InstagramBatchBridge.AUTO_SCROLL_SCRIPT, null)
            delay(1400)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = { if (webViewRef?.canGoBack() == true) webViewRef?.goBack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                }
                IconButton(onClick = { webViewRef?.reload() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Recarregar")
                }

                OutlinedButton(
                    onClick = {
                        webViewRef?.evaluateJavascript(InstagramBatchBridge.CAPTURE_SCRIPT, null)
                    }
                ) {
                    Text("Capturar")
                }

                OutlinedButton(
                    onClick = { autoScrollActive = !autoScrollActive }
                ) {
                    Icon(
                        imageVector = if (autoScrollActive) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null
                    )
                    Text(if (autoScrollActive) "Parar" else "Auto")
                }

                Button(
                    onClick = {
                        onOpenBatchSheet()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    BadgedBox(
                        badge = {
                            if (capturedCount > 0) {
                                Badge { Text(capturedCount.toString()) }
                            }
                        }
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                    }
                    Text(" Lote", maxLines = 1)
                }
            }
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)
                    cookieManager.setAcceptThirdPartyCookies(this, true)

                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.userAgentString =
                        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

                    addJavascriptInterface(
                        InstagramBatchBridge(onItemsCaptured = onItemsCaptured),
                        InstagramBatchBridge.BRIDGE_NAME
                    )

                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            CookieManager.getInstance().flush()
                        }
                    }
                    webChromeClient = WebChromeClient()

                    loadUrl("https://www.instagram.com/")
                    webViewRef = this
                }
            }
        )
    }
}
