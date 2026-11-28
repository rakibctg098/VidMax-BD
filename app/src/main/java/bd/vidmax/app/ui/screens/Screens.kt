package bd.vidmax.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
private fun BaseScreen(title: String, subtitle: String, padding: PaddingValues) {
    Column(
        modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
        verticalArrangement = Arrangement.Top
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(18.dp)) {
                Text("Coming in the next development phase",
                    style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text("This screen foundation is ready. Features will be connected step by step.")
            }
        }
    }
}

@Composable fun HomeScreen(padding: PaddingValues) =
    BaseScreen("VidMax BD", "Video • Music • Download", padding)

@Composable fun SearchScreen(padding: PaddingValues) =
    BaseScreen("Search", "Find music and videos from connected sources", padding)

@Composable fun DownloadsScreen(padding: PaddingValues) =
    BaseScreen("Downloads", "Manage your download queue and files", padding)

@Composable fun LibraryScreen(padding: PaddingValues) =
    BaseScreen("My Library", "Your offline media, favorites and playlists", padding)

@Composable fun SettingsScreen(padding: PaddingValues) =
    BaseScreen("Settings", "Language, appearance, storage and privacy", padding)
