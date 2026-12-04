package bd.vidmax.app.data.source

import android.net.Uri
import bd.vidmax.app.data.model.MediaItem
import bd.vidmax.app.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * Own catalog API contract:
 * GET {baseUrl}/search?q={query}&type=all|video|music
 * JSON: {"items":[{"id":"...","title":"...","description":"...","thumbnailUrl":"https://...",
 * "mediaUrl":"https://...","mediaType":"video|music","durationSeconds":123,
 * "downloadable":true,"downloadUrl":"https://..."}]}
 *
 * Only HTTPS URLs are accepted. Download links are exposed only when the API explicitly
 * marks an item downloadable and supplies a valid HTTPS downloadUrl.
 */
class OwnCatalogSource(private val baseUrlProvider: () -> String) : MediaSource {
    override val name: String = "My Media Catalog"

    override suspend fun search(query: String, type: MediaType): List<MediaItem> {
        val base = baseUrlProvider().trim().trimEnd('/')
        if (base.isBlank()) return emptyList()
        val parsed = runCatching { Uri.parse(base) }.getOrNull()
        require(parsed?.scheme == "https" && !parsed.host.isNullOrBlank() && parsed.userInfo == null) {
            "Own catalog URL must use HTTPS"
        }
        return withContext(Dispatchers.IO) {
            val url = Uri.parse("$base/search").buildUpon()
                .appendQueryParameter("q", query)
                .appendQueryParameter("type", type.apiValue)
                .build().toString()
            val array: JSONArray = HttpJson.get(url).optJSONArray("items") ?: JSONArray()
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val mediaType = when (item.optString("mediaType").lowercase()) {
                        "music", "audio" -> MediaType.MUSIC
                        else -> MediaType.VIDEO
                    }
                    val pageUrl = HttpJson.safeHttps(item.optString("mediaUrl"))
                        ?: HttpJson.safeHttps(item.optString("pageUrl"))
                        ?: continue
                    val isAllowedDownload = item.optBoolean("downloadable", false)
                    val downloadUrl = if (isAllowedDownload) {
                        HttpJson.safeHttps(item.optString("downloadUrl"))
                    } else null
                    add(
                        MediaItem(
                            id = "own-${item.optString("id", index.toString())}",
                            title = item.optString("title", "Untitled media"),
                            subtitle = item.optString("description", "My media catalog").take(160),
                            thumbnailUrl = HttpJson.safeHttps(item.optString("thumbnailUrl")),
                            pageUrl = pageUrl,
                            previewUrl = null,
                            mediaType = mediaType,
                            sourceName = name,
                            durationSeconds = item.optInt("durationSeconds", 0).takeIf { it > 0 },
                            downloadable = isAllowedDownload && downloadUrl != null,
                            downloadUrl = downloadUrl
                        )
                    )
                }
            }
        }
    }
}
