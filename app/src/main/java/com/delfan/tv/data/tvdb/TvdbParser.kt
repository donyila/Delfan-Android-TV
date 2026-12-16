package com.delfan.tv.data.tvdb

import com.delfan.tv.common.isPlayableTrailerUrl
import com.delfan.tv.domain.model.MediaType
import org.json.JSONArray
import org.json.JSONObject

/** Pure JSON parsing for TVDB v4 responses. Kept free of Android APIs for unit tests. */
object TvdbParser {

    fun parseSearch(raw: String): List<TvdbSearchResult> {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyList()
        val data = root.optJSONArray("data") ?: return emptyList()
        val result = ArrayList<TvdbSearchResult>(data.length())
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optString("tvdb_id").ifBlank {
                obj.optString("objectID").substringAfter('-', "")
            }
            val name = obj.optString("name").trim()
            if (id.isBlank() || name.isBlank()) continue
            result += TvdbSearchResult(
                id = id,
                name = name,
                year = obj.optString("year").trim().toIntOrNull(),
                type = obj.optString("type").ifBlank { obj.optString("primary_type") },
                imageUrl = obj.optString("image_url").takeIf { it.startsWith("http") },
                overview = obj.optString("overview").takeIf { it.isNotBlank() },
            )
        }
        return result
    }

    fun parseExtended(raw: String, type: MediaType): TvdbMediaMetadata? {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val data = root.optJSONObject("data") ?: return null
        val id = data.optString("id").ifBlank { return null }
        val name = data.optString("name").trim()
        val artworks = parseArtworks(data.optJSONArray("artworks"))
        val isSeries = type == MediaType.SERIES
        val logo = pickArtwork(artworks, if (isSeries) listOf(23, 22, 1) else listOf(23, 22, 1), preferText = true)
        val backdrop = pickArtwork(artworks, if (isSeries) listOf(3) else listOf(15, 3), preferLandscape = true)
        val poster = pickArtwork(artworks, if (isSeries) listOf(2) else listOf(14, 2))
            ?: data.optString("image").takeIf { it.startsWith("http") }

        val genres = data.optJSONArray("genres").names()
        val actors = parseCharacters(data.optJSONArray("characters"))
        val countries = buildList {
            addAll(parseCountries(data.opt("production_countries")))
            val original = data.optString("originalCountry").trim()
            if (original.isNotBlank()) add(localizeCountry(original))
        }.distinct()
        val rating = parseContentRating(data.optJSONArray("contentRatings"))
        val runtime = data.optString("averageRuntime").toIntOrNull()
            ?: data.optString("runtime").toIntOrNull()
            ?: data.optString("duration").toIntOrNull()
        val seasonCount = if (isSeries) {
            val seasons = data.optJSONArray("seasons")
            if (seasons == null) null else {
                var count = 0
                for (i in 0 until seasons.length()) {
                    val number = seasons.optJSONObject(i)?.optString("number")?.toIntOrNull() ?: 0
                    if (number > 0) count++
                }
                count.takeIf { it > 0 }
            }
        } else null
        val trailer = parseTrailer(data.optJSONArray("trailers"))

        return TvdbMediaMetadata(
            tvdbId = id,
            type = if (isSeries) "series" else "movie",
            name = name,
            year = data.optString("year").trim().toIntOrNull(),
            overview = data.optString("overview").takeIf { it.isNotBlank() },
            logoUrl = logo,
            backdropUrl = backdrop,
            posterUrl = poster,
            genres = genres,
            countries = countries,
            actors = actors,
            contentRating = rating,
            runtimeMinutes = runtime?.takeIf { it > 0 },
            seasonCount = seasonCount,
            trailerUrl = trailer,
        )
    }

    /** Returns the episodes of one page and whether another page exists. */
    fun parseEpisodesPage(raw: String): Pair<List<TvdbEpisodeInfo>, Boolean> {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyList<TvdbEpisodeInfo>() to false
        val data = root.optJSONObject("data") ?: return emptyList<TvdbEpisodeInfo>() to false
        val array = data.optJSONArray("episodes") ?: JSONArray()
        val result = ArrayList<TvdbEpisodeInfo>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val season = obj.optString("seasonNumber").toIntOrNull() ?: continue
            val number = obj.optString("number").toIntOrNull() ?: continue
            if (number <= 0) continue
            result += TvdbEpisodeInfo(
                seasonNumber = season,
                number = number,
                name = obj.optString("name").trim(),
                overview = obj.optString("overview").trim(),
                imageUrl = obj.optString("image").takeIf { it.startsWith("http") },
                runtimeMinutes = obj.optString("runtime").toIntOrNull()?.takeIf { it > 0 },
            )
        }
        val hasNext = root.optJSONObject("links")?.optString("next").orEmpty().let {
            it.isNotBlank() && it != "null"
        }
        return result to hasNext
    }

    private fun parseArtworks(array: JSONArray?): List<TvdbArtwork> {
        if (array == null) return emptyList()
        val result = ArrayList<TvdbArtwork>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val image = obj.optString("image")
            if (!image.startsWith("http")) continue
            result += TvdbArtwork(
                image = image,
                type = obj.optString("type").toIntOrNull() ?: -1,
                language = obj.optString("language").takeIf { it.isNotBlank() && it != "null" },
                score = obj.optString("score").toDoubleOrNull() ?: 0.0,
                width = obj.optString("width").toIntOrNull() ?: 0,
                height = obj.optString("height").toIntOrNull() ?: 0,
                includesText = obj.optBoolean("includesText", false),
            )
        }
        return result
    }

    private fun pickArtwork(
        artworks: List<TvdbArtwork>,
        typeOrder: List<Int>,
        preferText: Boolean = false,
        preferLandscape: Boolean = false,
    ): String? {
        for (type in typeOrder) {
            val candidates = artworks.filter { it.type == type }
            if (candidates.isEmpty()) continue
            val best = candidates.sortedWith(
                compareByDescending<TvdbArtwork> { it.language.equals("eng", ignoreCase = true) }
                    .thenByDescending { it.language == null }
                    .thenByDescending { if (preferText) it.includesText else true }
                    .thenByDescending { if (preferLandscape) it.width >= 1280 else true }
                    .thenByDescending { it.score }
            ).firstOrNull()
            if (best != null) return best.image
        }
        return null
    }

    private fun JSONArray?.names(): List<String> {
        if (this == null) return emptyList()
        val result = ArrayList<String>(length())
        for (i in 0 until length()) {
            val name = optJSONObject(i)?.optString("name")?.trim().orEmpty()
            if (name.isNotBlank()) result += name
        }
        return result.distinct()
    }

    private fun parseCharacters(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val rows = ArrayList<Pair<Int, String>>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            if (name.isBlank()) continue
            val featured = if (obj.optBoolean("isFeatured", false)) 0 else 1
            val sort = obj.optString("sort").toIntOrNull() ?: 9999
            rows += (featured * 100000 + sort) to name
        }
        return rows.sortedBy { it.first }.map { it.second }.distinct().take(12)
    }

    private fun parseCountries(value: Any?): List<String> {
        val result = ArrayList<String>()
        when (value) {
            is JSONArray -> for (i in 0 until value.length()) {
                when (val item = value.opt(i)) {
                    is String -> if (item.isNotBlank()) result += localizeCountry(item)
                    is JSONObject -> {
                        val name = item.optString("name").ifBlank { item.optString("country") }
                        if (name.isNotBlank()) result += localizeCountry(name)
                    }
                }
            }
            is String -> if (value.isNotBlank()) result += localizeCountry(value)
        }
        return result
    }

    private fun parseContentRating(array: JSONArray?): String? {
        if (array == null || array.length() == 0) return null
        val rows = ArrayList<Pair<Int, String>>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            if (name.isBlank()) continue
            val country = obj.optString("country").lowercase()
            val priority = when (country) {
                "usa", "us" -> 0
                "gbr", "uk" -> 1
                else -> 2
            }
            rows += priority to name
        }
        return rows.sortedBy { it.first }.firstOrNull()?.second
    }

    private fun parseTrailer(array: JSONArray?): String? {
        if (array == null) return null
        for (i in 0 until array.length()) {
            val url = array.optJSONObject(i)?.optString("url").orEmpty()
            if (isPlayableTrailerUrl(url)) return url
        }
        return null
    }

    private fun localizeCountry(raw: String): String {
        val code = raw.trim().lowercase()
        return when (code) {
            "usa", "us", "united states", "united states of america" -> "آمریکا"
            "gbr", "uk", "united kingdom" -> "انگلستان"
            "can", "canada" -> "کانادا"
            "aus", "australia" -> "استرالیا"
            "fra", "france" -> "فرانسه"
            "deu", "germany" -> "آلمان"
            "jpn", "japan" -> "ژاپن"
            "kor", "south korea", "korea" -> "کره جنوبی"
            "chn", "china" -> "چین"
            "ind", "india" -> "هند"
            "ita", "italy" -> "ایتالیا"
            "esp", "spain" -> "اسپانیا"
            "tur", "turkey" -> "ترکیه"
            "irn", "iran" -> "ایران"
            "swe", "sweden" -> "سوئد"
            "nor", "norway" -> "نروژ"
            "dnk", "denmark" -> "دانمارک"
            "mex", "mexico" -> "مکزیک"
            "bra", "brazil" -> "برزیل"
            "rus", "russia" -> "روسیه"
            "pol", "poland" -> "لهستان"
            "nld", "netherlands" -> "هلند"
            "bel", "belgium" -> "بلژیک"
            "che", "switzerland" -> "سوئیس"
            "aut", "austria" -> "اتریش"
            "irl", "ireland" -> "ایرلند"
            "nzl", "new zealand" -> "نیوزیلند"
            "arg", "argentina" -> "آرژانتین"
            "tha", "thailand" -> "تایلند"
            "hkg", "hong kong" -> "هنگ‌کنگ"
            "twn", "taiwan" -> "تایوان"
            else -> raw.trim()
        }
    }
}
