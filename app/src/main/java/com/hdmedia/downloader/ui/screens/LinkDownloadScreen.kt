package com.hdmedia.downloader.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hdmedia.downloader.data.model.Platform

@Composable
fun LinkDownloadScreen(
    urlInput: String,
    forceH264Compat: Boolean,
    updatingExtractor: Boolean,
    onUrlChange: (String) -> Unit,
    onToggleH264: (Boolean) -> Unit,
    onDownloadClick: () -> Unit,
    onUpdateExtractorClick: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val detected = if (urlInput.isNotBlank()) Platform.detect(urlInput) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Download por Link",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = urlInput,
            onValueChange = onUrlChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Instagram, TikTok ou X / Twitter") },
            placeholder = { Text("https://www.instagram.com/reel/...") },
            singleLine = false,
            maxLines = 4
        )

        if (detected != null) {
            Text(
                text = "Plataforma detectada: ${detected.displayName}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val clip = clipboard.getText()?.text.orEmpty()
                    if (clip.isNotBlank()) onUrlChange(clip.trim())
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.ContentPaste, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Colar")
            }

            Button(
                onClick = onDownloadClick,
                modifier = Modifier.weight(1.4f)
            ) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Baixar HD")
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Regras de Qualidade Ativas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text("Videos: 1440p (se original) -> 1080p -> maior disponivel abaixo de 1080p")
                Text("Fotos: 3840p -> 2880p -> 1440p -> maior resolucao original")
                Text("Suporte: Posts, Carrosseis, Reels, Stories, Destaques inteiros, TikTok e X")
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Blindagem H.264 (anti tela preta)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Converte automaticamente se vier em AV1/VP9 ou codec incompativel",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = forceH264Compat,
                    onCheckedChange = onToggleH264
                )
            }
        }

        OutlinedButton(
            onClick = onUpdateExtractorClick,
            enabled = !updatingExtractor,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (updatingExtractor) {
                CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.Refresh, contentDescription = null)
            }
            Spacer(Modifier.width(8.dp))
            Text(if (updatingExtractor) "Atualizando extrator..." else "Atualizar extrator (yt-dlp)")
        }

        Text(
            text = "Dica: para Stories, Destaques inteiros e perfis privados do Instagram, faca login uma vez na aba Navegador. Os cookies sao exportados automaticamente.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
        )
    }
}
