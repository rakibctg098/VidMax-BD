package bd.vidmax.app.data.source

import bd.vidmax.app.data.model.MediaItem
import bd.vidmax.app.data.model.MediaType

interface MediaSource {
    val name: String
    suspend fun search(query: String, type: MediaType): List<MediaItem>
}
