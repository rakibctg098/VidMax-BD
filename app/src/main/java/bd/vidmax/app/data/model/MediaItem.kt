package bd.vidmax.app.data.model

data class MediaItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val pageUrl: String,
    val previewUrl: String?,
    val mediaType: MediaType,
    val sourceName: String,
    val durationSeconds: Int? = null,
    val downloadable: Boolean = false,
    val downloadUrl: String? = null
)

enum class MediaType(val apiValue: String, val label: String) {
    ALL("all", "All"),
    VIDEO("video", "Videos"),
    MUSIC("music", "Music")
}

data class SourceSearchResult(
    val items: List<MediaItem>,
    val sourceName: String,
    val error: String? = null
)
