package com.delfan.tv.data.tvdb

import com.delfan.tv.domain.model.MediaType
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Scored title matcher.
 *
 * A candidate must have the right media type and a compatible release year.
 * Exact titles, TVDB aliases, English titles parsed from Delfan, and careful
 * prefix/subtitle rules are scored. Ambiguous top results are rejected so a
 * wrong poster is never shown.
 */
object TvdbMatcher {

    data class Match(
        val result: TvdbSearchResult,
        val score: Double,
        val reason: String,
    )

    private data class Scored(
        val result: TvdbSearchResult,
        val score: Double,
        val reason: String,
    )

    private val punctuation = Regex("[\\p{Punct}«»؟?،؛:!…_\\-–—\"“”()\\[\\]{}]")
    private val apostrophe = Regex("['’`]")
    private val digits = mapOf(
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9',
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
    )

    fun normalizeTitle(raw: String): String {
        var value = raw.lowercase()
        value = buildString(value.length) {
            value.forEach { append(digits[it] ?: it) }
        }
        value = value
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace('ة', 'ه')
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ؤ', 'و')
            .replace('ئ', 'ی')
            .replace('\u200c', ' ')
            .replace("&", " and ")
        // Apostrophes are removed, not turned into spaces: "Mickey's" == "Mickeys".
        value = apostrophe.replace(value, "")
        value = punctuation.replace(value, " ")
        value = Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace('ø', 'o')
            .replace('ß', 's')
            .replace('ł', 'l')
        return value.replace(Regex("\\s+"), " ").trim()
    }

    /** Converts a Persian year to an approximate Gregorian year; leaves others unchanged. */
    fun normalizeYear(year: Int?): Int? {
        val value = year?.takeIf { it > 0 } ?: return null
        return if (value in 1200..1600) value + 621 else value
    }

    fun findBest(
        itemTitle: String,
        originalTitle: String?,
        year: Int?,
        type: MediaType,
        results: List<TvdbSearchResult>,
        englishTitle: String? = null,
        alternativeTitles: List<String> = emptyList(),
    ): Match? {
        if (results.isEmpty()) return null
        val expectedType = if (type == MediaType.SERIES) "series" else "movie"
        val typed = results.filter {
            it.type.isBlank() || it.type.equals(expectedType, ignoreCase = true)
        }
        if (typed.isEmpty()) return null
        val validYear = normalizeYear(year)

        // Query variants and their confidence weight. Subtitle-only matches are
        // handled by the prefix rule, which always requires an exact year.
        val queries = LinkedHashMap<String, Double>()
        fun addQuery(raw: String?, weight: Double) {
            val clean = raw?.trim().orEmpty()
            if (clean.isEmpty()) return
            val full = normalizeTitle(clean)
            if (full.isBlank()) return
            queries[full] = max(queries[full] ?: 0.0, weight)
            if (full.startsWith("the ")) {
                val withoutThe = full.removePrefix("the ")
                if (withoutThe.isNotBlank()) {
                    queries[withoutThe] = max(queries[withoutThe] ?: 0.0, weight * 0.93)
                }
            }
        }
        addQuery(originalTitle, 1.0)
        addQuery(englishTitle, 0.98)
        addQuery(itemTitle, 0.97)
        alternativeTitles.forEach { addQuery(it, 0.94) }
        if (queries.isEmpty()) return null

        val scored = typed.mapNotNull { candidate -> score(candidate, queries, validYear, expectedType) }
        if (scored.isEmpty()) return null
        val sorted = scored.sortedWith(
            compareByDescending<Scored> { it.score }
                .thenBy { it.result.id }
        )
        val best = sorted.first()
        if (best.score < MIN_SCORE) return null

        // Reject a close tie between two different TVDB entries.
        val runnerUp = sorted.drop(1).firstOrNull { it.result.id != best.result.id }
        if (runnerUp != null && abs(best.score - runnerUp.score) < 0.03) return null
        return Match(best.result, best.score, best.reason)
    }

    fun choose(
        itemTitle: String,
        originalTitle: String?,
        year: Int?,
        type: MediaType,
        results: List<TvdbSearchResult>,
        englishTitle: String? = null,
        alternativeTitles: List<String> = emptyList(),
    ): TvdbSearchResult? = findBest(
        itemTitle = itemTitle,
        originalTitle = originalTitle,
        year = year,
        type = type,
        results = results,
        englishTitle = englishTitle,
        alternativeTitles = alternativeTitles,
    )?.result

    private fun score(
        candidate: TvdbSearchResult,
        queries: Map<String, Double>,
        validYear: Int?,
        expectedType: String,
    ): Scored? {
        if (validYear != null && candidate.year != null && abs(candidate.year - validYear) > 1) {
            return null
        }
        val names = buildList {
            add(candidate.name to false)
            candidate.aliases.forEach { add(it to true) }
        }
        var best: Scored? = null
        for ((query, queryWeight) in queries) {
            for ((nameRaw, isAlias) in names) {
                val name = normalizeTitle(nameRaw)
                if (name.isBlank()) continue
                val exact = name == query
                val prefix = !exact && isWordPrefixMatch(name, query)
                if (!exact && !prefix) {
                    // A high similarity typo is accepted only with an exact release year.
                    if (validYear == null || candidate.year != validYear) continue
                    if (similarity(name, query) < 0.90) continue
                }
                if (prefix) {
                    // Prefix matches need an exact year and a multi-word TVDB title.
                    if (validYear == null || candidate.year != validYear) continue
                    if (name.split(' ').size < 2) continue
                }
                if (!exact && validYear != null && candidate.year == null) continue

                val titleScore = when {
                    exact -> if (isAlias) 0.95 else 1.0
                    prefix -> 0.86
                    else -> 0.84
                }
                var score = titleScore * queryWeight
                if (validYear != null) {
                    when {
                        candidate.year == null -> Unit
                        candidate.year == validYear -> score += 0.08
                        abs(candidate.year - validYear) == 1 -> score += 0.04
                    }
                }
                if (candidate.type.isBlank()) score -= 0.03
                if (candidate.type.isNotBlank() && !candidate.type.equals(expectedType, ignoreCase = true)) {
                    return null
                }
                val reason = when {
                    exact && isAlias -> "alias-exact"
                    exact && queryWeight >= 0.999 -> "title-exact"
                    exact && queryWeight >= 0.975 -> "english-title-exact"
                    exact -> "title-exact"
                    prefix -> "title-prefix"
                    else -> "title-similar"
                }
                val item = Scored(candidate, score, reason)
                if (best == null || item.score > best.score) best = item
            }
        }
        return best
    }

    /** True when one normalized title is a word-boundary prefix of the other with 1..3 extra words. */
    private fun isWordPrefixMatch(name: String, query: String): Boolean {
        val short: String
        val long: String
        if (query.startsWith("$name ")) {
            short = name
            long = query
        } else if (name.startsWith("$query ")) {
            short = query
            long = name
        } else {
            return false
        }
        val extra = long.removePrefix(short).trim().split(' ').filter { it.isNotBlank() }
        return extra.isNotEmpty() && extra.size <= 3 && short.split(' ').size >= 2
    }

    private fun similarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val maxLen = max(a.length, b.length)
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = min(
                    min(current[j - 1] + 1, previous[j] + 1),
                    previous[j - 1] + cost,
                )
            }
            val swap = previous
            previous = current
            current = swap
        }
        return 1.0 - previous[b.length].toDouble() / maxLen
    }

    private const val MIN_SCORE = 0.90
}
