package com.hdmedia.downloader.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hdmedia.downloader.data.model.CapturedMediaItem
import com.hdmedia.downloader.data.model.MediaType

private enum class BatchFilter(val label: String) {
    ALL("Tudo"),
    VIDEOS("Posts / Videos"),
    PHOTOS("Fotos")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchSelectionSheet(
    items: List<CapturedMediaItem>,
    onToggleItem: (String) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onClearAll: () -> Unit,
    onConfirmDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    var filter by remember { mutableStateOf(BatchFilter.ALL) }

    val filteredItems = remember(items, filter) {
        when (filter) {
            BatchFilter.ALL -> items
            BatchFilter.VIDEOS -> items.filter { it.mediaType == MediaType.VIDEO_OR_POST }
            BatchFilter.PHOTOS -> items.filter { it.mediaType == MediaType.PHOTO }
        }
    }
    val selectedCount = items.count { it.selected }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Lote Capturado (${items.size})",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BatchFilter.entries.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(option.label) }
                    )
                }
            }

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onSelectAll(true) }) { Text("Marcar todos") }
                OutlinedButton(onClick = { onSelectAll(false) }) { Text("Desmarcar") }
                OutlinedButton(onClick = onClearAll) { Text("Limpar") }
            }

            HorizontalDivider()

            if (filteredItems.isEmpty()) {
                Text(
                    text = "Nenhum item capturado neste filtro. Role a pagina no navegador e toque em Capturar.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    items(filteredItems, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleItem(item.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.selected,
                                onCheckedChange = { onToggleItem(item.id) }
                            )
                            Icon(
                                imageVector = if (item.mediaType == MediaType.PHOTO) Icons.Default.Photo else Icons.Default.PlayArrow,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.label.ifBlank { item.platform.displayName }} - ${item.resolutionText}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = item.url.substringBefore("?"),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onConfirmDownload,
                enabled = selectedCount > 0,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Baixar selecionados ($selectedCount)")
            }
        }
    }
}
