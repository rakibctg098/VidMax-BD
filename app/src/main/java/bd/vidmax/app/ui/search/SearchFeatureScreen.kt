package bd.vidmax.app.ui.search

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import bd.vidmax.app.data.download.DownloadRepository
import bd.vidmax.app.data.model.MediaItem
import bd.vidmax.app.data.model.MediaType

@Composable
fun SearchFeatureScreen(
    padding: PaddingValues,
    viewModel: SearchViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val downloadRepository = remember(context) { DownloadRepository(context) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Search", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::updateQuery,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search songs, videos and more") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            shape = RoundedCornerShape(18.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(state.selectedType == MediaType.ALL, { viewModel.selectType(MediaType.ALL) }, label = { Text("All") })
            FilterChip(state.selectedType == MediaType.VIDEO, { viewModel.selectType(MediaType.VIDEO) }, label = { Text("Videos") })
            FilterChip(state.selectedType == MediaType.MUSIC, { viewModel.selectType(MediaType.MUSIC) }, label = { Text("Music") })
        }
        Button(onClick = viewModel::search, modifier = Modifier.fillMaxWidth(), enabled = !state.isLoading) {
            Icon(Icons.Default.Search, contentDescription = null)
            Text("  Search sources")
        }
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (state.isLoading) {
            Box(Modifier.fillMaxWidth().padding(22.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        if (state.hasSearched && !state.isLoading) {
            Text("${state.items.size} results", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            state.sources.forEach { source ->
                val status = when {
                    source.error != null -> "${source.sourceName}: error — ${source.error.take(140)}"
                    source.items.isNotEmpty() -> "${source.sourceName}: ${source.items.size} found"
                    else -> "${source.sourceName}: no matches"
                }
                Text(
                    status,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (source.error != null) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.items.isEmpty()) {
                Text(
                    "No results found. Try another search or check your internet connection.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.items, key = { it.id }) { item ->
                        SearchResultCard(item) { selected ->
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching { downloadRepository.enqueue(selected) }
                                }
                                result.onSuccess {
                                    Toast.makeText(
                                        context,
                                        "Download added to queue",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        it.message ?: "Could not start download",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    }
                }
            }
        } else if (!state.hasSearched) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                    Text("Search connected sources", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Search music from Apple iTunes, public video records from Internet Archive, and your own HTTPS media catalog.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun OwnCatalogSettingsCard() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("vidmax_settings", android.content.Context.MODE_PRIVATE) }
    var endpoint by remember { mutableStateOf(prefs.getString("own_catalog_url", "").orEmpty()) }
    var saved by remember { mutableStateOf(false) }
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Your own media catalog", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Add your own HTTPS API endpoint. It must provide GET /search with the JSON format documented in README-PHASE3.txt.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = endpoint,
                onValueChange = { endpoint = it; saved = false },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("HTTPS API base URL") },
                placeholder = { Text("https://example.com/api") }
            )
            Button(
                onClick = {
                    val clean = endpoint.trim().trimEnd('/')
                    if (clean.isBlank() || clean.startsWith("https://", ignoreCase = true)) {
                        prefs.edit().putString("own_catalog_url", clean).apply()
                        endpoint = clean
                        saved = true
                    } else {
                        saved = false
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save catalog URL") }
            if (saved) Text("Catalog URL saved.", color = MaterialTheme.colorScheme.primary)
            else if (endpoint.isNotBlank() && !endpoint.trim().startsWith("https://", ignoreCase = true)) {
                Text("HTTPS is required for security.", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun SearchResultCard(item: MediaItem, onDownload: (MediaItem) -> Unit) {
    val context = LocalContext.current
    Card(shape = RoundedCornerShape(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (item.thumbnailUrl != null) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = item.title,
                    modifier = Modifier.size(88.dp).clip(RoundedCornerShape(12.dp))
                )
            } else {
                Surface(
                    modifier = Modifier.size(88.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(34.dp))
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "${item.sourceName} • ${item.mediaType.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (item.previewUrl != null) {
                    Text(
                        "30-second preview available • Open source for playback",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.pageUrl)))
                        }.onFailure {
                            Toast.makeText(context, "Unable to open source page", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null)
                        Text(" Open")
                    }
                    if (item.downloadable && !item.downloadUrl.isNullOrBlank()) {
                        Button(onClick = { onDownload(item) }) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Text(" Download")
                        }
                    }
                }
            }
        }
    }
}
