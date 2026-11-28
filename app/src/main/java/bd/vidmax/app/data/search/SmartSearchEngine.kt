package bd.vidmax.app.data.search

import java.text.Normalizer
import java.util.Locale

/**
 * Provider-agnostic search ranking for VidMax BD.
 *
 * This utility deliberately has no dependency on MediaItem so it can be added
 * without changing existing model classes. Wire it into SearchRepository using
 * the selector lambdas shown in README-PHASE3.1.txt.
 */
object SmartSearchEngine {

    data class Ranked<T>(
        val item: T,
        val score: Int,
        val matchedBy: MatchKind
    )

    enum class MatchKind {
        EXACT_TITLE,
        TITLE_PREFIX,
        TITLE_CONTAINS,
        DESCRIPTION,
        FUZZY_TOKEN
    }

    /**
     * Rank results by title relevance, then stable original order.
     * Duplicate identity is based on normalized title + media type + provider key.
     */
    fun <T> rank(
        query: String,
        items: List<T>,
        titleOf: (T) -> String,
        descriptionOf: (T) -> String = { "" },
        typeOf: (T) -> String = { "" },
        identityOf: (T) -> String = { "" },
        requestedType: String = "all"
    ): List<Ranked<T>> {
        val q = normalize(query)
        if (q.isBlank()) return emptyList()

        val queryTokens = q.split(' ').filter { it.isNotBlank() }.toSet()
        val seen = HashSet<String>()
        val ranked = ArrayList<Pair<Int, Ranked<T>>>()

        items.forEachIndexed { index, item ->
            val type = normalize(typeOf(item))
            if (requestedType != "all" && type != normalize(requestedType)) return@forEachIndexed

            val title = normalize(titleOf(item))
            val description = normalize(descriptionOf(item))
            if (title.isBlank()) return@forEachIndexed

            val identity = normalize(identityOf(item)).ifBlank { title }
            val dedupeKey = "$type|$identity|$title"
            if (!seen.add(dedupeKey)) return@forEachIndexed

            val titleTokens = title.split(' ').filter { it.isNotBlank() }.toSet()
            val scoreAndKind = when {
                title == q -> 1000 to MatchKind.EXACT_TITLE
                title.startsWith(q) -> 850 to MatchKind.TITLE_PREFIX
                title.contains(q) -> 700 to MatchKind.TITLE_CONTAINS
                queryTokens.isNotEmpty() && titleTokens.containsAll(queryTokens) ->
                    600 to MatchKind.FUZZY_TOKEN
                queryTokens.any { token -> titleTokens.any { it.startsWith(token) } } ->
                    450 to MatchKind.FUZZY_TOKEN
                description.contains(q) -> 250 to MatchKind.DESCRIPTION
                queryTokens.size > 1 &&
                    queryTokens.all { token -> description.contains(token) } ->
                    200 to MatchKind.DESCRIPTION
                queryTokens.size == 1 && description.contains(q) ->
                    100 to MatchKind.DESCRIPTION
                else -> return@forEachIndexed
            }

            ranked += index to Ranked(item, scoreAndKind.first, scoreAndKind.second)
        }

        return ranked.sortedWith(
            compareByDescending<Pair<Int, Ranked<T>>> { it.second.score }
                .thenBy { it.first }
        ).map { it.second }
    }

    fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{M}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
    }
}
