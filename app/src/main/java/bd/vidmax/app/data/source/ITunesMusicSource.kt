package bd.vidmax.app.data.source

import android.net.Uri
import bd.vidmax.app.data.model.MediaItem
import bd.vidmax.app.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ITunesMusicSource : MediaSource {
    override val name: String = "Apple iTunes"

    override suspend fun search(query: String, type: MediaType): List<MediaItem> {
        if (type == MediaType.VIDEO) return emptyList()
        return withContext(Dispatchers.IO) {
            val url = Uri.parse("https://itunes.apple.com/search")
                .buildUpon()
                .appendQueryParameter("term", query)
                .appendQueryParameter("media", "music")
                .appendQueryParameter("entity", "song")
                .appendQueryParameter("limit", "25")
                .build().toString()
            val results = HttpJson.get(url).optJSONArray("results") ?: return@withContext emptyList()
            buildList {
                for (index in 0 until results.length()) {
                    val item = results.optJSONObject(index) ?: continue
                    val trackId = item.optLong("trackId", -1L)
                    val page = HttpJson.safeHttps(item.optString("trackViewUrl")) ?: continue
                    add(
                        MediaItem(
                            id = "itunes-$trackId",
                            title = item.optString("trackName", "Unknown track"),
                            subtitle = listOf(item.optString("artistName"), item.optString("collectionName"))
                                .filter { it.isNotBlank() }.joinToString(" • "),
                            thumbnailUrl = HttpJson.safeHttps(item.optString("artworkUrl100")),
                            pageUrl = page,
                            previewUrl = HttpJson.safeHttps(item.optString("previewUrl")),
                            mediaType = MediaType.MUSIC,
                            sourceName = name,
                            durationSeconds = item.optInt("trackTimeMillis", 0).takeIf { it > 0 }?.div(1000),
                            downloadable = false
                        )
                    )
                }
            }
        }
    }
}
