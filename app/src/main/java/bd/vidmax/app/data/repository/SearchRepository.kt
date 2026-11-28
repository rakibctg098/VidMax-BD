package bd.vidmax.app.data.repository

import bd.vidmax.app.data.model.MediaItem
import bd.vidmax.app.data.model.MediaType
import bd.vidmax.app.data.model.SourceSearchResult
import bd.vidmax.app.data.source.ITunesMusicSource
import bd.vidmax.app.data.source.InternetArchiveVideoSource
import bd.vidmax.app.data.source.MediaSource
import bd.vidmax.app.data.source.OwnCatalogSource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class SearchRepository(
    private val ownCatalogUrl: () -> String
) {
    private val sources: List<MediaSource> = listOf(
        ITunesMusicSource(),
        InternetArchiveVideoSource(),
        OwnCatalogSource(ownCatalogUrl)
    )

    suspend fun search(query: String, type: MediaType): Pair<List<MediaItem>, List<SourceSearchResult>> =
        coroutineScope {
            val jobs = sources.map { source ->
                async {
                    runCatching { source.search(query, type) }
                        .fold(
                            onSuccess = { SourceSearchResult(it, source.name) },
                            onFailure = { SourceSearchResult(emptyList(), source.name, it.message ?: "Source unavailable") }
                        )
                }
            }
            val sourceResults = jobs.map { it.await() }
            val merged = sourceResults.flatMap { it.items }
                .distinctBy { it.id }
                .sortedBy { it.title.lowercase() }
            merged to sourceResults
        }
}
