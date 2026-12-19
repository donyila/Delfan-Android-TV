package com.delfan.tv.data.tvdb

import com.delfan.tv.common.isPlayableTrailerUrl
import com.delfan.tv.domain.model.CastMember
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
                aliases = parseAliases(obj.opt("aliases")),
            )
        }
        return result
    }

    fun parseTranslation(raw: String): TvdbTranslation? {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val data = root.optJSONObject("data") ?: return null
        val language = data.optString("language").trim()
        val name = data.optString("name").trim().takeIf { it.isNotBlank() }
        val overview = data.optString("overview").trim().takeIf { it.isNotBlank() }
        if (name == null && overview == null) return null
        return TvdbTranslation(language = language, name = name, overview = overview)
    }

    fun parseExtended(raw: String, type: MediaType): TvdbMediaMetadata? {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val data = root.optJSONObject("data") ?: return null
        val id = data.optString("id").ifBlank { return null }
        val name = data.optString("name").trim()
        val artworks = parseArtworks(data.optJSONArray("artworks"))
        val isSeries = type == MediaType.SERIES

        // Official TVDB v4 artwork type ids (from /artworks/types):
        // series ClearLogo=23, Background=3, Poster=2, Season poster=7, ClearArt=22, Banner=1
        // movie  ClearLogo=25, Background=15, Poster=14, ClearArt=24, Banner=16
        val originalLanguage = data.optString("originalLanguage")
            .trim()
            .takeIf { it.isNotBlank() && it != "null" }
        val logo = pickArtwork(
            artworks = artworks,
            typeOrder = if (isSeries) listOf(23) else listOf(25),
            preferText = true,
            // English or the title's own original language; never an unrelated
            // translated logo (for example a Chinese logo for an English film).
            allowedLanguages = setOf("eng", null, originalLanguage),
        )
        val backdrop = pickArtwork(
            artworks = artworks,
            typeOrder = if (isSeries) listOf(3) else listOf(15),
            preferLandscape = true,
            preferNoText = true,
        )
        val poster = pickArtwork(
            artworks = artworks,
            typeOrder = if (isSeries) listOf(2) else listOf(14),
            preferEnglish = true,
        ) ?: data.optString("image").takeIf { it.startsWith("http") }

        val genres = data.optJSONArray("genres").names()
        val castMembers = parseCastMembers(data.optJSONArray("characters"))
        val actors = castMembers.map { it.name }.ifEmpty {
            parseCharacters(data.optJSONArray("characters"))
        }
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
        val seasonPosters = if (isSeries) parseSeasonPosters(data.optJSONArray("seasons")) else emptyMap()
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
            castMembers = castMembers,
            contentRating = rating,
            runtimeMinutes = runtime?.takeIf { it > 0 },
            seasonCount = seasonCount,
            trailerUrl = trailer,
            seasonPosters = seasonPosters,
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

    private fun parseAliases(value: Any?): List<String> = when (value) {
        is JSONArray -> buildList {
            for (i in 0 until value.length()) {
                val alias = value.optString(i).trim()
                if (alias.isNotBlank()) add(alias)
            }
        }
        is String -> value.split('|', ',')
            .map { it.trim() }
            .filter { it.isNotBlank() }
        else -> emptyList()
    }

    private fun parseSeasonPosters(array: JSONArray?): Map<Int, String> {
        if (array == null) return emptyMap()
        val result = LinkedHashMap<Int, String>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val number = obj.optString("number").toIntOrNull() ?: continue
            if (number <= 0) continue
            val image = obj.optString("image")
            if (image.startsWith("http") && !result.containsKey(number)) result[number] = image
        }
        return result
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
        preferNoText: Boolean = false,
        preferEnglish: Boolean = false,
        allowedLanguages: Set<String?>? = null,
    ): String? {
        for (type in typeOrder) {
            val candidates = artworks.filter { artwork ->
                artwork.type == type && (allowedLanguages == null || artwork.language in allowedLanguages)
            }
            if (candidates.isEmpty()) continue
            val best = candidates.sortedWith(
                compareByDescending<TvdbArtwork> {
                    when {
                        preferEnglish && it.language.equals("eng", ignoreCase = true) -> 3
                        preferEnglish && it.language == null -> 2
                        preferEnglish -> 1
                        allowedLanguages != null && it.language.equals("eng", ignoreCase = true) -> 3
                        allowedLanguages != null && it.language == null -> 2
                        else -> 1
                    }
                }
                    .thenByDescending { if (preferText) it.includesText else true }
                    .thenByDescending { if (preferNoText) !it.includesText else true }
                    .thenByDescending { if (preferLandscape) it.width >= 1280 && it.width >= it.height else true }
                    .thenByDescending { it.score }
                    .thenByDescending { it.width.toLong() * it.height.toLong() }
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

    private fun parseCharacters(array: JSONArray?): List<String> =
        parseCastMembers(array).map { it.name }

    /**
     * TVDB characters expose the person name in personName, the role/character
     * in name, and person photos in personImgURL / image. Crew rows use
     * peopleType (for example Director or Writer) as the role.
     */
    private fun parseCastMembers(array: JSONArray?): List<CastMember> {
        if (array == null) return emptyList()
        data class Row(
            val order: Int,
            val name: String,
            val role: String,
            val imageUrl: String?,
        )
        val rows = ArrayList<Row>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val personName = obj.optString("personName").trim()
            val character = obj.optString("name").trim()
            val displayName = personName.ifBlank { character }
            if (displayName.isBlank()) continue
            val peopleType = obj.optString("peopleType").trim()
            val role = when {
                personName.isNotBlank() && character.isNotBlank() && character != personName -> character
                peopleType.isNotBlank() -> peopleType
                else -> obj.optString("type").trim()
            }
            val rawImage = listOf("personImgURL", "image")
                .asSequence()
                .map { obj.optString(it).trim() }
                .firstOrNull { it.startsWith("http://") || it.startsWith("https://") }
            val featured = if (obj.optBoolean("isFeatured", false)) 0 else 1
            val sort = obj.optString("sort").toIntOrNull() ?: 9999
            rows += Row(
                order = featured * 100000 + sort,
                name = displayName,
                role = role.takeIf { it != displayName }.orEmpty(),
                imageUrl = rawImage,
            )
        }
        return rows
            .sortedWith(compareBy<Row> { it.order }.thenByDescending { it.imageUrl != null })
            .distinctBy { it.name.lowercase() }
            .take(MAX_CAST_MEMBERS)
            .map { row ->
                CastMember(
                    // TVDB people ids are not Delfan cast ids; leave the id empty
                    // so the cast screen falls back to a name search.
                    id = "",
                    name = row.name,
                    role = row.role,
                    imageUrl = row.imageUrl,
                )
            }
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

    private const val MAX_CAST_MEMBERS = 24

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
