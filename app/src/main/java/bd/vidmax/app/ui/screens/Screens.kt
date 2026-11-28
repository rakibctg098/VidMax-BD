package bd.vidmax.app.ui.screens
import bd.vidmax.app.ui.search.OwnCatalogSettingsCard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val AccentRed = Color(0xFFFF3948)

@Composable
fun HomeScreen(padding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(19.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("VIDMAX BD", color = AccentRed, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                    Text("Discover your next favorite", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                    Icon(Icons.Default.PlayCircle, null, Modifier.padding(10.dp).size(28.dp), tint = AccentRed)
                }
            }
        }
        item { SearchField("Search songs, videos and more") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("For you", "Videos", "Music", "Movies", "Podcasts")) {
                    FilterChip(selected = it == "For you", onClick = {}, label = { Text(it) })
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
                Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF8D2035), Color(0xFF251A29), Color(0xFF171923)))).padding(20.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("FEATURED", color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text("Your entertainment,\none place.", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                        Text("Discover music and videos from connected sources.", color = Color.White.copy(alpha = .82f))
                        Button(onClick = {}) {
                            Icon(Icons.Default.PlayArrow, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Explore now")
                        }
                    }
                }
            }
        }
        item { SectionTitle("Trending now") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                item { MediaCard("Discover videos", "Explore available sources", Icons.Default.PlayArrow, Color(0xFFB52B43)) }
                item { MediaCard("Music collection", "Find your sound", Icons.Default.MusicNote, Color(0xFF6044A5)) }
                item { MediaCard("Your library", "Play saved media", Icons.Default.VideoLibrary, Color(0xFF237C79)) }
            }
        }
        item { SectionTitle("Quick access") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickCard("Downloads", Icons.Default.Download, Modifier.weight(1f))
                QuickCard("Favorites", Icons.Default.Favorite, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickCard("History", Icons.Default.History, Modifier.weight(1f))
                QuickCard("Library", Icons.Default.VideoLibrary, Modifier.weight(1f))
            }
        }
        item {
            Text("Content availability depends on each connected source and its permissions.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SearchScreen(padding: PaddingValues) {
    var query by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(padding).padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("Search", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("Search music or videos") }, leadingIcon = { Icon(Icons.Default.Search, null) },
            shape = RoundedCornerShape(18.dp))
        Text("Explore categories", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(true, {}, label = { Text("Videos") })
            FilterChip(false, {}, label = { Text("Music") })
            FilterChip(false, {}, label = { Text("Movies") })
        }
        InfoCard(Icons.Default.Search, "Search connected sources",
            "Search providers will appear here when source adapters are added in Phase 3.")
    }
}

@Composable
fun DownloadsScreen(padding: PaddingValues) {
    Column(Modifier.fillMaxSize().padding(padding).padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Downloads", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(true, {}, label = { Text("All") })
            FilterChip(false, {}, label = { Text("Downloading") })
            FilterChip(false, {}, label = { Text("Completed") })
        }
        EmptyState(Icons.Default.Download, "Nothing downloaded yet", "Your authorized downloads will appear here.")
    }
}

@Composable
fun LibraryScreen(padding: PaddingValues) {
    Column(Modifier.fillMaxSize().padding(padding).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("My Library", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        QuickCard("Favorites", Icons.Default.Favorite, Modifier.fillMaxWidth())
        QuickCard("Recently played", Icons.Default.History, Modifier.fillMaxWidth())
        QuickCard("Offline media", Icons.Default.VideoLibrary, Modifier.fillMaxWidth())
        EmptyState(Icons.Default.MusicNote, "Your library is waiting", "Saved music and videos will be organized here.")
    }
}

@Composable
fun SettingsScreen(padding: PaddingValues) {
    var darkMode by remember { mutableStateOf(true) }
    var notifications by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxSize().padding(padding).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        SettingRow(Icons.Default.Language, "Language", "English")
        SettingToggle(Icons.Default.DarkMode, "Dark appearance", darkMode) { darkMode = it }
        SettingToggle(Icons.Default.Notifications, "Notifications", notifications) { notifications = it }
        SettingRow(Icons.Default.Storage, "Storage", "Manage app storage")
        OwnCatalogSettingsCard()
        Text("VidMax BD • Version 1.0.0", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SearchField(hint: String) {
    var query by remember { mutableStateOf("") }
    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
        placeholder = { Text(hint) }, leadingIcon = { Icon(Icons.Default.Search, null) },
        shape = RoundedCornerShape(18.dp))
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
}

@Composable
private fun MediaCard(title: String, subtitle: String, icon: ImageVector, color: Color) {
    Column(Modifier.width(155.dp)) {
        Box(Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(color, color.copy(alpha = .45f)))),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(42.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun QuickCard(title: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = AccentRed)
            Spacer(Modifier.width(9.dp))
            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun InfoCard(icon: ImageVector, title: String, description: String) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = AccentRed, modifier = Modifier.size(30.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyState(icon: ImageVector, title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
            Icon(icon, null, Modifier.padding(22.dp).size(34.dp), tint = AccentRed)
        }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, value: String) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = AccentRed)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, null)
        }
    }
}

@Composable
private fun SettingToggle(icon: ImageVector, title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = AccentRed)
            Spacer(Modifier.width(14.dp))
            Text(title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Switch(checked, onChange)
        }
    }
}
