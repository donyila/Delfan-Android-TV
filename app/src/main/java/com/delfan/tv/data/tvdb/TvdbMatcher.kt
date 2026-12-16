package com.delfan.tv.data.tvdb

import com.delfan.tv.domain.model.MediaType
import java.text.Normalizer
import kotlin.math.abs

/**
 * Conservative title matcher. It never picks the first search result blindly:
 * a candidate must have the right media type, the same normalised title, and a
 * compatible release year. Ambiguous results are rejected.
 */
object TvdbMatcher {

    fun normalizeTitle(raw: String): String {
        var value = raw.lowercase()
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace('\u200c', ' ')
            .replace("&", " and ")
        value = value.replace(Regex("[\\p{Punct}«»؟?،؛:!…_\\-–—'\"()\\[\\]{}]"), " ")
        // Fold Latin diacritics so "Eşref Tek" matches "Esref Tek".
        value = Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace('ø', 'o')
            .replace('Ø', 'o')
            .replace('ß', 's')
            .replace('ł', 'l')
        return value.replace(Regex("\\s+"), " ").trim()
    }

    fun choose(
        itemTitle: String,
        originalTitle: String?,
        year: Int?,
        type: MediaType,
        results: List<TvdbSearchResult>,
    ): TvdbSearchResult? {
        val expectedType = if (type == MediaType.SERIES) "series" else "movie"
        val typed = results.filter {
            it.type.isBlank() || it.type.equals(expectedType, ignoreCase = true)
        }
        val queries = listOfNotNull(originalTitle, itemTitle)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val validYear = year?.takeIf { it > 0 }

        for (query in queries) {
            val normalizedQuery = normalizeTitle(query)
            if (normalizedQuery.isBlank()) continue

            val exact = typed.filter { normalizeTitle(it.name) == normalizedQuery }
            pickUnique(exact, validYear)?.let { return it }

            // Conservative prefix fallback for titles such as
            // "Avengers Endgame Encore" -> "Avengers: Endgame".
            // It requires an exact year and at least a two-word candidate name.
            if (validYear != null) {
                val prefix = typed.filter { candidate ->
                    val normalizedName = normalizeTitle(candidate.name)
                    normalizedName.split(' ').size >= 2 &&
                        normalizedQuery.startsWith("$normalizedName ") &&
                        candidate.year == validYear
                }
                if (prefix.size == 1) return prefix.first()
            }
        }
        return null
    }

    private fun pickUnique(candidates: List<TvdbSearchResult>, year: Int?): TvdbSearchResult? {
        if (candidates.isEmpty()) return null
        if (year == null) return candidates.singleOrNull()

        val yearMatches = candidates.filter { it.year != null && abs(it.year - year) <= 1 }
        if (yearMatches.size == 1) return yearMatches.first()
        if (yearMatches.size > 1) return null

        // A single exact title with no year in TVDB is acceptable only when it
        // is the only candidate at all.
        val withoutYear = candidates.filter { it.year == null }
        return if (candidates.size == 1 && withoutYear.size == 1) withoutYear.first() else null
    }
}
