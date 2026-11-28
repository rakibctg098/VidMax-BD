package bd.vidmax.app.data.source

import android.net.Uri
import bd.vidmax.app.data.model.MediaItem
import bd.vidmax.app.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class InternetArchiveVideoSource : MediaSource {
    override val name: String = "Internet Archive"

    override suspend fun search(query: String, type: MediaType): List<MediaItem> {
        if (type == MediaType.MUSIC) return emptyList()
        return withContext(Dispatchers.IO) {
            val expression = "mediatype:movies AND (title:\"$query\" OR description:\"$query\")"
            val url = Uri.parse("https://archive.org/advancedsearch.php")
                .buildUpon()
                .appendQueryParameter("q", expression)
                .appendQueryParameter("fl[]", "identifier")
                .appendQueryParameter("fl[]", "title")
                .appendQueryParameter("fl[]", "description")
                .appendQueryParameter("rows", "25")
                .appendQueryParameter("page", "1")
                .appendQueryParameter("output", "json")
                .build().toString()
            val docs = HttpJson.get(url).optJSONObject("response")?.optJSONArray("docs")
                ?: return@withContext emptyList()
            buildList {
                for (index in 0 until docs.length()) {
                    val doc = docs.optJSONObject(index) ?: continue
                    val identifier = doc.optString("identifier")
                    if (identifier.isBlank()) continue
                    val page = "https://archive.org/details/${Uri.encode(identifier)}"
                    add(
                        MediaItem(
                            id = "archive-$identifier",
                            title = doc.optString("title", identifier),
                            subtitle = doc.optString("description", "Internet Archive item")
                                .replace(Regex("<[^>]*>"), "").take(140),
                            thumbnailUrl = "https://archive.org/services/img/${Uri.encode(identifier)}",
                            pageUrl = page,
                            previewUrl = null,
                            mediaType = MediaType.VIDEO,
                            sourceName = name,
                            downloadable = false
                        )
                    )
                }
            }
        }
    }
}
