package bd.vidmax.app.ui.download

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import bd.vidmax.app.data.download.DownloadEntry
import bd.vidmax.app.data.download.DownloadRepository
import bd.vidmax.app.data.download.DownloadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DownloadsFeatureScreen(padding: androidx.compose.foundation.layout.PaddingValues) {
    val context = LocalContext.current
    val repository = remember(context) { DownloadRepository(context) }
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf(emptyList<DownloadEntry>()) }

    LaunchedEffect(repository) {
        while (true) {
            val updated = withContext(Dispatchers.IO) {
                runCatching { repository.refresh() }.getOrNull()
            }
            if (updated != null) entries = updated
            delay(1200)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Downloads",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(onClick = {
                scope.launch {
                    val updated = withContext(Dispatchers.IO) {
                        runCatching { repository.refresh() }.getOrNull()
                    }
                    if (updated != null) entries = updated
                }
            }) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Text(" Refresh")
            }
        }

        Text(
            "${entries.count { it.status == DownloadStatus.COMPLETED }} completed • " +
                "${entries.count { it.status == DownloadStatus.DOWNLOADING }} active",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )

        if (entries.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text("Nothing downloaded yet", fontWeight = FontWeight.Bold)
                    Text(
                        "Search for media from a source that explicitly permits downloading. " +
                            "Your download activity will appear here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(entries, key = { it.downloadId }) { entry ->
                    DownloadEntryCard(
                        entry = entry,
                        onPause = {
                            scope.launch {
                                val updated = withContext(Dispatchers.IO) {
                                    repository.pause(entry.downloadId)
                                    repository.refresh()
                                }
                                entries = updated
                            }
                        },
                        onResume = {
                            scope.launch {
                                val updated = withContext(Dispatchers.IO) {
                                    repository.resume(entry.downloadId)
                                    repository.refresh()
                                }
                                entries = updated
                            }
                        },
                        onCancel = {
                            scope.launch {
                                val updated = withContext(Dispatchers.IO) {
                                    repository.cancel(entry.downloadId)
                                    repository.refresh()
                                }
                                entries = updated
                            }
                        },
                        onRemove = {
                            scope.launch {
                                val updated = withContext(Dispatchers.IO) {
                                    repository.removeHistory(entry.downloadId)
                                    repository.refresh()
                                }
                                entries = updated
                            }
                        },
                        onOpen = {
                            scope.launch {
                                val fileInfo = withContext(Dispatchers.IO) {
                                    repository.getDownloadedUri(entry.downloadId) to
                                        repository.getMimeType(entry.downloadId)
                                }
                                val uri = fileInfo.first
                                if (uri != null) {
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, fileInfo.second ?: "*/*")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(intent) }
                                        .onFailure {
                                            android.widget.Toast.makeText(
                                                context,
                                                "No app found to open this file",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadEntryCard(
    entry: DownloadEntry,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit,
    onOpen: () -> Unit
) {
    val statusText = when (entry.status) {
        DownloadStatus.QUEUED -> "Queued"
        DownloadStatus.DOWNLOADING -> "Downloading"
        DownloadStatus.PAUSED -> "Paused"
        DownloadStatus.COMPLETED -> "Completed"
        DownloadStatus.FAILED -> entry.errorMessage?.let { "Failed • $it" } ?: "Failed (code ${entry.reason})"
        DownloadStatus.CANCELLED -> "Cancelled"
    }

    Card(shape = RoundedCornerShape(18.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(entry.title, fontWeight = FontWeight.SemiBold)
            Text(
                "${entry.sourceName} • $statusText",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (entry.status == DownloadStatus.DOWNLOADING ||
                entry.status == DownloadStatus.QUEUED ||
                entry.status == DownloadStatus.PAUSED
            ) {
                val progressText = if (entry.totalBytes > 0L) {
                    "${entry.progress}% • ${entry.downloadedBytes / 1024} / ${entry.totalBytes / 1024} KB"
                } else {
                    "${entry.downloadedBytes / 1024} KB downloaded"
                }
                Text(progressText, style = MaterialTheme.typography.labelSmall)
                LinearProgressIndicator(
                    progress = { entry.progress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (entry.status == DownloadStatus.COMPLETED) {
                    Button(onClick = onOpen) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null)
                        Text(" Open")
                    }
                }
                if (entry.engine == "resumable" &&
                    (entry.status == DownloadStatus.QUEUED || entry.status == DownloadStatus.DOWNLOADING)
                ) {
                    OutlinedButton(onClick = onPause) {
                        Icon(Icons.Default.Pause, contentDescription = null)
                        Text(" Pause")
                    }
                }
                if (entry.engine == "resumable" && entry.status == DownloadStatus.PAUSED) {
                    Button(onClick = onResume) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Text(" Resume")
                    }
                }
                if (entry.status == DownloadStatus.QUEUED ||
                    entry.status == DownloadStatus.DOWNLOADING ||
                    entry.status == DownloadStatus.PAUSED
                ) {
                    OutlinedButton(onClick = onCancel) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Text(" Cancel")
                    }
                }
                OutlinedButton(onClick = onRemove) {
                    Icon(Icons.Default.Delete, contentDescription = null)
                    Text(" Remove")
                }
            }
        }
    }
}
