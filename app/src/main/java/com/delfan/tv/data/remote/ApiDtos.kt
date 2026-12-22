package com.delfan.tv.data.remote

import com.delfan.tv.data.remote.JsonSupport.array
import com.delfan.tv.data.remote.JsonSupport.boolFlag
import com.delfan.tv.data.remote.JsonSupport.doubleOrNull
import com.delfan.tv.data.remote.JsonSupport.intOrNull
import com.delfan.tv.data.remote.JsonSupport.objectOrNull
import com.delfan.tv.data.remote.JsonSupport.string
import com.delfan.tv.data.remote.JsonSupport.stringOrNull
import com.delfan.tv.domain.model.CastMember
import com.delfan.tv.domain.model.Collection
import com.delfan.tv.domain.model.ContentRow
import com.delfan.tv.domain.model.Episode
import com.delfan.tv.domain.model.Genre
import com.delfan.tv.domain.model.HomeContent
import com.delfan.tv.domain.model.MediaAvailability
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.model.NewsItem
import com.delfan.tv.domain.model.Season
import com.delfan.tv.domain.model.StreamOption
import org.json.JSONArray
import org.json.JSONObject
import java.util.LinkedHashMap

data class BootstrapDto(
    val login: Boolean = false,
    val message: String = "",
    val auth: String = "",
    val protocol: String = "",
    val dtile: String = "",
    val sim: String = "",
    val chart: String = "",
    val forse: String = "",
    val allow: Boolean = false,
    val q1: Int = 0,
    val q2: Int = 0,
    val txSize: Int = 0,
    val nightMode: String = "",
    val userName: String = "",
    val token: String = "",
    val displayName: String = "",
    val subscriptionStatus: String = "",
    val subscriptionActive: Boolean = false,
)

data class LoginInfoDto(
    val login: String = "",
    val message: String = "",
    val userName: String = "",
    val token: String = "",
    val displayName: String = "",
    val subscriptionStatus: String = "",
    val subscriptionActive: Boolean = false,
    val stateUser: String = "",
    val uptime: String = "",
)

data class ApiError(val stateAll: Boolean, val message: String)

object DtoParser {

    data class DescriptionMeta(
        val originalTitle: String? = null,
        val genres: List<String> = emptyList(),
        val countries: List<String> = emptyList(),
        val contentRating: String? = null,
        val cast: List<String> = emptyList(),
        val directors: List<String> = emptyList(),
        val summary: String? = null,
        val englishTitle: String? = null,
    )

    /**
     * Delfan detail descriptions mix labelled metadata (original title, genres,
     * country, age rating, cast, directors) with the story summary. Extract the
     * labelled values so the UI can show clean metadata and a clean overview.
     */
    fun parseDescription(raw: String): DescriptionMeta {
        val cleaned = cleanDescription(raw)
        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotEmpty() }
        var originalTitle: String? = null
        var englishTitle: String? = null
        var genres: List<String> = emptyList()
        var countries: List<String> = emptyList()
        var contentRating: String? = null
        var cast: List<String> = emptyList()
        var directors: List<String> = emptyList()
        var summary: String? = null
        val labelRegex = Regex("^([^:：»]{1,40})\\s*[:：»]\\s*(.*)$")
        for ((index, line) in lines.withIndex()) {
            val match = labelRegex.find(line) ?: continue
            val label = match.groupValues[1]
                .replace("\u200c", " ")
                .replace('ي', 'ی')
                .replace('ك', 'ک')
                .trim()
            val value = match.groupValues[2].trim()
            when {
                label == "نام اصلی" -> if (originalTitle == null) {
                    originalTitle = value.takeIf { it.isNotBlank() }
                }
                label == "نام انگلیسی" || label == "عنوان انگلیسی" ||
                    label.equals("english title", ignoreCase = true) ||
                    label.equals("original title", ignoreCase = true) ||
                    label.equals("english name", ignoreCase = true) -> if (englishTitle == null) {
                    englishTitle = value.takeIf { it.isNotBlank() }
                }
                label.startsWith("ژانر") -> if (genres.isEmpty()) genres = splitMetaList(value)
                label.startsWith("محصول") -> if (countries.isEmpty()) countries = parseCountries(value)
                label.startsWith("رده سنی") -> if (contentRating == null) {
                    contentRating = value.takeIf { it.isNotBlank() }
                }
                label == "بازیگران" || label == "ستارگان" -> if (cast.isEmpty()) cast = splitMetaList(value)
                label == "کارگردان" -> if (directors.isEmpty()) directors = splitMetaList(value)
                label.startsWith("خلاصه داستان") -> if (summary == null) {
                    val rest = buildString {
                        append(value)
                        if (index + 1 < lines.size) {
                            append('\n')
                            append(lines.drop(index + 1).joinToString("\n"))
                        }
                    }.trim()
                    summary = rest.takeIf { it.isNotBlank() }
                }
            }
        }
        return DescriptionMeta(
            originalTitle = originalTitle,
            genres = genres,
            countries = countries,
            contentRating = contentRating,
            cast = cast,
            directors = directors,
            summary = summary,
            englishTitle = englishTitle,
        )
    }

    private fun splitMetaList(value: String): List<String> =
        value.split(Regex("[,،/]|\\s+-\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

    private fun parseCountries(value: String): List<String> {
        val withoutYear = value.replace(Regex("^\\d{4}\\s*"), "").trim()
        return splitMetaList(withoutYear)
    }

    fun bootstrap(raw: String): BootstrapDto {
        val root = JsonSupport.parseObject(raw)
        val infos = firstInfo(root)
        val login = root.stringOrNull("login") ?: infos?.stringOrNull("login") ?: "F"
        return BootstrapDto(
            login = login.equals("T", ignoreCase = true),
            message = root.string("msg").ifBlank { infos?.string("msg").orEmpty() },
            auth = infos?.string("auth").orEmpty(),
            protocol = root.string("protocol"),
            dtile = root.string("dtile"),
            sim = root.string("sim"),
            chart = root.string("chart"),
            forse = root.string("forse"),
            allow = root.string("allow") == "T",
            q1 = root.intOrNull("q1") ?: 0,
            q2 = root.intOrNull("q2") ?: 0,
            txSize = root.intOrNull("tx_size") ?: 0,
            nightMode = root.string("night_mode"),
            userName = infos?.string("user_name").orEmpty(),
            token = infos?.string("token").orEmpty(),
            displayName = infos?.string("name").orEmpty(),
            subscriptionStatus = infos?.string("stete_account").orEmpty(),
            subscriptionActive = infos?.string("tosal") == "T" || infos?.string("state_user") == "T",
        )
    }

    fun loginInfo(raw: String): LoginInfoDto {
        val root = JsonSupport.parseObject(raw)
        val info = firstInfo(root) ?: JSONObject()
        return LoginInfoDto(
            login = info.string("login", root.string("login")),
            message = info.string("msg").ifBlank { root.string("msg") },
            userName = info.string("user_name"),
            token = info.string("token"),
            displayName = info.string("name"),
            subscriptionStatus = info.string("stete_account"),
            subscriptionActive = info.string("tosal") == "T" || info.string("state_user") == "T",
            stateUser = info.string("state_user"),
            uptime = info.string("uptime"),
        )
    }

    private fun firstInfo(root: JSONObject): JSONObject? {
        val array = root.array("infos")
        if (array.length() > 0) return array.optJSONObject(0)
        return root.objectOrNull("infos")
    }

    fun apiError(raw: String): ApiError {
        return runCatching {
            val root = JsonSupport.parseObject(raw)
            ApiError(
                stateAll = root.stringOrNull("state_all") != "F",
                message = root.string("msg").ifBlank { root.string("message") },
            )
        }.getOrElse { ApiError(false, "") }
    }

    fun mediaItem(obj: JSONObject, typeHint: MediaType? = null): MediaItem {
        val id = obj.string("videos_id").ifBlank { obj.string("id") }
        val type = when (obj.string("is_movie").lowercase()) {
            "1", "movie", "true" -> MediaType.MOVIE
            "0", "serie", "series", "false" -> MediaType.SERIES
            else -> typeHint ?: if (obj.string("type").contains("serie", ignoreCase = true)) {
                MediaType.SERIES
            } else {
                MediaType.MOVIE
            }
        }
        val year = obj.intOrNull("year") ?: obj.intOrNull("year_from") ?: 0
        val poster = obj.stringOrNull("poster_url") ?: obj.stringOrNull("thumbnail_url")
        val artwork = obj.stringOrNull("thumbnail_url") ?: obj.stringOrNull("poster_url")
        val rawDesc = obj.string("description").ifBlank { obj.string("des") }
        val descMeta = rawDesc.takeIf { it.isNotBlank() }?.let { parseDescription(it) }
        return MediaItem(
            id = id,
            title = obj.string("title").ifBlank { "بدون عنوان" },
            originalTitle = obj.stringOrNull("original_title") ?: obj.stringOrNull("original_name")
                ?: descMeta?.originalTitle,
            englishTitle = descMeta?.englishTitle,
            type = type,
            year = year,
            imdb = obj.doubleOrNull("imdb") ?: obj.doubleOrNull("imdb_rating"),
            genres = descMeta?.genres.orEmpty(),
            countries = descMeta?.countries.orEmpty(),
            description = descMeta?.summary ?: rawDesc.takeIf { it.isNotBlank() }?.let { cleanDescription(it) }.orEmpty(),
            cast = descMeta?.cast.orEmpty(),
            delfanPosterUrl = poster,
            delfanArtworkUrl = artwork,
            posterUrl = poster,
            artworkUrl = artwork,
            isSample = false,
            contentRating = obj.stringOrNull("content_rating") ?: obj.stringOrNull("age_rating")
                ?: descMeta?.contentRating,
            tvdbId = obj.stringOrNull("tvdb_id"),
        )
    }

    fun mediaList(array: JSONArray, typeHint: MediaType? = null): List<MediaItem> {
        val result = ArrayList<MediaItem>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val item = mediaItem(obj, typeHint)
            if (item.id.isNotBlank()) result += item
        }
        return result
    }

    fun genreList(obj: JSONObject, key: String = "genre"): List<Genre> {
        val array = obj.array(key)
        val result = ArrayList<Genre>(array.length())
        for (i in 0 until array.length()) {
            val row = array.optJSONObject(i) ?: continue
            val id = row.string("genre_id").ifBlank { row.string("id") }
            val name = row.string("name")
            if (id.isNotBlank() && name.isNotBlank()) result += Genre(id, name)
        }
        return result
    }

    fun collectionList(obj: JSONObject, key: String = "list"): List<Collection> {
        return arrayToCollections(obj.array(key))
    }

    fun arrayToCollections(array: JSONArray): List<Collection> {
        val result = ArrayList<Collection>(array.length())
        for (i in 0 until array.length()) {
            val row = array.optJSONObject(i) ?: continue
            val id = row.string("id")
            if (id.isBlank()) continue
            result += Collection(
                id = id,
                title = row.string("title").ifBlank { "مجموعه" },
                description = row.string("description"),
                itemIds = emptyList(),
                posterUrl = row.stringOrNull("thumbnail_url"),
            )
        }
        return result
    }

    fun castList(array: JSONArray): List<CastMember> {
        val result = ArrayList<CastMember>(array.length())
        for (i in 0 until array.length()) {
            val row = array.optJSONObject(i) ?: continue
            val id = row.string("id").ifBlank { row.string("cast_id") }
                .ifBlank { row.string("person_id") }
                .ifBlank { row.string("actor_id") }
                .ifBlank { row.string("people_id") }
                .ifBlank { row.string("celebrity_id") }
                .ifBlank { row.string("castId") }
            val name = row.string("name").ifBlank { row.string("full_name") }
                .ifBlank { row.string("title") }
                .ifBlank { row.string("person_name") }
                .ifBlank { row.string("actor_name") }
            if (name.isBlank()) continue
            val role = row.string("action_user").ifBlank { row.string("role") }
                .ifBlank { row.string("character") }
                .ifBlank { row.string("job") }
                .ifBlank { row.string("character_name") }
            val imageUrl = row.stringOrNull("pic_url")?.takeIf { it.isNotBlank() }
                ?: row.stringOrNull("pic")?.takeIf { it.isNotBlank() }
                ?: row.stringOrNull("image")?.takeIf { it.isNotBlank() }
                ?: row.stringOrNull("image_url")?.takeIf { it.isNotBlank() }
                ?: row.stringOrNull("photo")?.takeIf { it.isNotBlank() }
                ?: row.stringOrNull("thumbnail_url")?.takeIf { it.isNotBlank() }
                ?: row.stringOrNull("profile_path")?.takeIf { it.isNotBlank() }
            result += CastMember(
                id = id,
                name = name,
                role = role,
                imageUrl = imageUrl,
            )
        }
        return result
    }

    fun newsList(obj: JSONObject): List<NewsItem> {
        val array = obj.array("all")
        val result = ArrayList<NewsItem>(array.length())
        for (i in 0 until array.length()) {
            val row = array.optJSONObject(i) ?: continue
            val id = row.string("id")
            result += NewsItem(
                id = id.ifBlank { i.toString() },
                title = row.string("title").ifBlank { "اطلاعیه" },
                body = row.string("des").ifBlank { row.string("description") },
                date = row.string("sal").ifBlank { row.string("date") },
            )
        }
        return result
    }

    data class DetailResult(
        val item: MediaItem,
        val comments: List<Map<String, String>>,
        val related: List<MediaItem>,
        val cast: List<CastMember>,
    )

    fun detail(raw: String): DetailResult? {
        val root = JsonSupport.parseObject(raw)
        val details = root.array("detiles")
        val det = details.optJSONObject(0) ?: root.array("details").optJSONObject(0) ?: return null
        val id = det.string("id")
        val type = if (det.string("is_movie") == "0" || det.string("state_serie").isNotBlank()) {
            MediaType.SERIES
        } else {
            MediaType.MOVIE
        }
        val statePlay = det.boolFlag("StatePlay")
        val stateDownload = det.boolFlag("StateDownload")
        val linksArray = det.array("download_link")
        val streams = ArrayList<StreamOption>()
        val seasons = ArrayList<Season>()
        val rawDescription = det.string("description")
        val meta = parseDescription(rawDescription)
        val cleanedDescription = meta.summary ?: cleanDescription(rawDescription)
        val castsArray = root.array("casts").let { if (it.length() > 0) it else root.array("cast") }
            .let { if (it.length() > 0) it else root.array("cast_list") }
        val apiCast = castList(castsArray)
        val mergedCast = (apiCast.map { it.name } + meta.cast + meta.directors)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        if (type == MediaType.SERIES) {
            for (i in 0 until linksArray.length()) {
                val session = linksArray.optJSONObject(i) ?: continue
                val sessionLinks = session.array("links")
                if (sessionLinks.length() == 0) continue
                val sessionTitle = session.string("session_title").ifBlank { "فصل ${(i + 1).toPersianDigitsSimple()}" }
                // Group the flat link list into episodes by the episode number
                // embedded in each link name ("قسمت N - کیفیت : ...").
                val groups = LinkedHashMap<Int, MutableList<org.json.JSONObject>>()
                for (j in 0 until sessionLinks.length()) {
                    val link = sessionLinks.optJSONObject(j) ?: continue
                    if (link.string("link").isBlank()) continue
                    val epNum = parseEpisodeNumber(link.string("name")) ?: (groups.size + 1)
                    groups.getOrPut(epNum) { mutableListOf() }.add(link)
                }
                if (groups.isEmpty()) continue
                val episodes = groups.map { (epNum, links) ->
                    val arr = org.json.JSONArray()
                    links.forEach { arr.put(it) }
                    val options = parseStreamLinks(arr, statePlay, stateDownload)
                    Episode(
                        id = "$id-s${i + 1}-e$epNum",
                        number = epNum,
                        title = "قسمت ${epNum.toPersianDigitsSimple()}",
                        description = "",
                        durationMinutes = 0,
                        streams = options,
                        thumbnailUrl = null,
                    )
                }
                seasons += Season(
                    number = i + 1,
                    title = sessionTitle,
                    episodes = episodes,
                )
            }
            val item = MediaItem(
                id = id,
                title = det.string("title").ifBlank { "بدون عنوان" },
                originalTitle = meta.originalTitle,
                englishTitle = meta.englishTitle,
                type = type,
                year = det.intOrNull("year") ?: 0,
                imdb = det.doubleOrNull("imdb_rating"),
                genres = meta.genres,
                countries = meta.countries,
                description = cleanedDescription,
                cast = mergedCast,
                seasons = seasons,
                streams = emptyList(),
                status = det.string("state_serie").ifBlank { null },
                dubbing = det.stringOrNull("is_duble"),
                availability = MediaAvailability.fromDelfanStatus(det.stringOrNull("is_duble")),
                posterUrl = det.stringOrNull("poster_url") ?: det.stringOrNull("thumbnail_url"),
                artworkUrl = det.stringOrNull("thumbnail_url") ?: det.stringOrNull("poster_url"),
                delfanPosterUrl = det.stringOrNull("poster_url") ?: det.stringOrNull("thumbnail_url"),
                delfanArtworkUrl = det.stringOrNull("thumbnail_url") ?: det.stringOrNull("poster_url"),
                trailerUrl = det.stringOrNull("trailer_url"),
                statePlay = statePlay,
                stateDownload = stateDownload,
                isFavorite = det.string("fav") == "T",
                isSample = false,
                detailLoaded = true,
                contentRating = meta.contentRating,
                tvdbId = det.stringOrNull("tvdb_id"),
            )
            return DetailResult(item, comments(root.array("comments")), mediaList(root.array("related_movie")), apiCast)
        }

        val options = parseStreamLinks(linksArray, statePlay, stateDownload)
        val item = MediaItem(
            id = id,
            title = det.string("title").ifBlank { "بدون عنوان" },
            originalTitle = meta.originalTitle,
            englishTitle = meta.englishTitle,
            type = MediaType.MOVIE,
            year = det.intOrNull("year") ?: 0,
            imdb = det.doubleOrNull("imdb_rating"),
            genres = meta.genres,
            countries = meta.countries,
            description = cleanedDescription,
            cast = mergedCast,
            streams = options,
            dubbing = det.stringOrNull("is_duble"),
            availability = MediaAvailability.fromDelfanStatus(det.stringOrNull("is_duble")),
            posterUrl = det.stringOrNull("poster_url") ?: det.stringOrNull("thumbnail_url"),
            artworkUrl = det.stringOrNull("thumbnail_url") ?: det.stringOrNull("poster_url"),
            delfanPosterUrl = det.stringOrNull("poster_url") ?: det.stringOrNull("thumbnail_url"),
            delfanArtworkUrl = det.stringOrNull("thumbnail_url") ?: det.stringOrNull("poster_url"),
            trailerUrl = det.stringOrNull("trailer_url"),
            statePlay = statePlay,
            stateDownload = stateDownload,
            isFavorite = det.string("fav") == "T",
            isSample = false,
            detailLoaded = true,
            contentRating = meta.contentRating,
            tvdbId = det.stringOrNull("tvdb_id"),
        )
        return DetailResult(item, comments(root.array("comments")), mediaList(root.array("related_movie")), apiCast)
    }

    private fun parseEpisodeNumber(name: String): Int? {
        val regex = Regex("قسمت\\s*([0-9۰-۹]+)")
        val match = regex.find(name) ?: return null
        val digits = match.groupValues.getOrNull(1).orEmpty()
        val normalized = digits.map { ch ->
            when (ch) {
                in '0'..'9' -> ch
                in '۰'..'۹' -> ('0' + (ch - '۰')).toChar()
                else -> return null
            }
        }.joinToString("")
        return normalized.toIntOrNull()
    }

    private fun parseStreamLinks(array: JSONArray, statePlay: Boolean, stateDownload: Boolean): List<StreamOption> {
        val result = ArrayList<StreamOption>(array.length())
        for (i in 0 until array.length()) {
            val row = array.optJSONObject(i) ?: continue
            val url = row.string("link")
            if (url.isBlank()) continue
            val playMode = row.string("BtnPlayOnline")
            val onlineButton = playMode.startsWith("T")
            val id = row.string("id")
            val subtitle = row.stringOrNull("subtitle")
            result += StreamOption(
                id = id.ifBlank { "stream-${i + 1}" },
                name = row.string("name").ifBlank { "کیفیت ${(i + 1).toPersianDigitsSimple()}" },
                url = url,
                end = row.string("end"),
                subtitleUrl = subtitle,
                videoSize = row.stringOrNull("video_size"),
                playMode = playMode.ifBlank { null },
                // The original app shows the online play button from the BtnPlayOnline
                // flag (first character T). Server StatePlay is a global/account
                // flag and does not gate guest playback in the original client.
                playAllowed = onlineButton,
                downloadAllowed = stateDownload && row.string("BtnDownloaderInner").startsWith("T"),
            )
        }
        return result
    }

    private fun comments(array: JSONArray): List<Map<String, String>> {
        val result = ArrayList<Map<String, String>>()
        for (i in 0 until array.length()) {
            val row = array.optJSONObject(i) ?: continue
            result += mapOf(
                "id" to row.string("id"),
                "name" to row.string("name"),
                "des" to row.string("des"),
                "des_admin" to row.string("des_admin"),
                "sal" to row.string("sal"),
            )
        }
        return result
    }

    fun home(raw: String): HomeContent {
        val root = JsonSupport.parseObject(raw)
        val newMovies = mediaList(root.array("NewMovie"), MediaType.MOVIE)
        val newSeries = mediaList(root.array("NewSerie"), MediaType.SERIES)
        val updatedSeries = mediaList(root.array("updated_serie"), MediaType.SERIES)
        val all = mediaList(root.array("all"))
        val nostalgy = mediaList(root.array("Nostalgy"))
        val vige = mediaList(root.array("vige"))
        val iran = mediaList(root.array("iran"))
        val nasnal = mediaList(root.array("nasnal"))
        val rows = buildList {
            if (newMovies.isNotEmpty()) add(ContentRow("new-movies", "فیلم‌های سینمایی تازه", newMovies))
            if (newSeries.isNotEmpty()) add(ContentRow("new-series", "سریال‌های تازه", newSeries))
            if (updatedSeries.isNotEmpty()) add(ContentRow("updated-series", "سریال‌های بروز شده", updatedSeries))
            if (all.isNotEmpty()) add(ContentRow("all", "همه عنوان‌ها", all))
            if (iran.isNotEmpty()) add(ContentRow("iran", "فیلم و سریال ایرانی", iran))
            if (nasnal.isNotEmpty()) add(ContentRow("international", "فیلم و سریال خارجی", nasnal))
            if (nostalgy.isNotEmpty()) add(ContentRow("nostalgia", "نوستالژی", nostalgy))
            if (vige.isNotEmpty()) add(ContentRow("vige", "ویژه‌های دلفان", vige))
        }
        val hero = (vige + newMovies + newSeries + all).distinctBy { it.id }.take(6)
        return HomeContent(hero, rows)
    }

    fun cleanDescription(raw: String): String {
        var text = raw
        text = Regex("(?i)<br\\s*/?>").replace(text, "\n")
        text = Regex("(?i)</p>").replace(text, "\n")
        text = Regex("(?i)</div>").replace(text, "\n")
        text = Regex("(?i)</li>").replace(text, "\n")
        text = Regex("(?i)<li[^>]*>").replace(text, "• ")
        text = Regex("<[^>]+>").replace(text, "")
        text = decodeEntities(text)
        text = text.replace("\r\n", "\n").replace('\r', '\n')
        text = Regex("\n{3,}").replace(text, "\n\n")
        text = text.lines().joinToString("\n") { it.trim() }
        return text.trim()
    }

    private fun decodeEntities(text: String): String {
        val named = mapOf(
            "&nbsp;" to " ", "&amp;" to "&", "&quot;" to "\"",
            "&#39;" to "'", "&lt;" to "<", "&gt;" to ">",
            "&apos;" to "'",
        )
        var result = text
        named.forEach { (k, v) -> result = result.replace(k, v, ignoreCase = true) }
        result = Regex("&#(\\d+);").replace(result) { m ->
            m.groupValues[1].toIntOrNull()?.let { code -> if (code in 0..0x10FFFF) code.toChar().toString() else m.value } ?: m.value
        }
        result = Regex("&#x([0-9a-fA-F]+);").replace(result) { m ->
            m.groupValues[1].toIntOrNull(16)?.let { code -> if (code in 0..0x10FFFF) code.toChar().toString() else m.value } ?: m.value
        }
        return result
    }

    private fun Int.toPersianDigitsSimple(): String = toString().map {
        if (it in '0'..'9') '۰' + (it - '0') else it
    }.joinToString("")
}
