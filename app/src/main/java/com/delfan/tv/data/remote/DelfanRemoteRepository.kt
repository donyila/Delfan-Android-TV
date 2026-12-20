package com.delfan.tv.data.remote

import com.delfan.tv.data.remote.DtoParser.DetailResult
import com.delfan.tv.data.remote.JsonSupport.array
import com.delfan.tv.domain.model.CastMember
import com.delfan.tv.domain.model.Collection
import com.delfan.tv.domain.model.Genre
import com.delfan.tv.domain.model.HomeContent
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.model.NewsItem
import com.delfan.tv.domain.repository.AuthState
import com.delfan.tv.domain.repository.DelfanRepository
import com.delfan.tv.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/** API-backed catalogue using the endpoints extracted from the original APK. */
class DelfanRemoteRepository(
    private val context: android.content.Context,
    private val client: DelfanApiClient,
    private val store: SecureSessionStore,
    private val settings: SettingsRepository,
    private val authState: () -> AuthState,
) : DelfanRepository {

    private val prefs = context.getSharedPreferences("delfan_remote_cache", android.content.Context.MODE_PRIVATE)
    private val detailCache = ConcurrentHashMap<String, DetailResult>()
    private val metadataCache = ConcurrentHashMap<String, Pair<Long, DetailResult>>()

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    private val apiCache = ConcurrentHashMap<String, Pair<Long, String>>()
    private val apiInFlight = ConcurrentHashMap<String, kotlinx.coroutines.Deferred<org.json.JSONObject>>()

    @Volatile
    private var homeCache: Pair<Long, HomeContent>? = null

    @Volatile
    private var cachedShowEnglishTitles: Boolean = settings.showEnglishTitles.value

    private fun syncTitleLanguageCache() {
        val current = settings.showEnglishTitles.value
        if (current != cachedShowEnglishTitles) {
            cachedShowEnglishTitles = current
            homeCache = null
            detailCache.clear()
            metadataCache.clear()
            apiCache.clear()
            apiInFlight.clear()
        }
    }

    private suspend fun api(
        file: String,
        action: String,
        params: List<Pair<String, String>> = emptyList(),
        page: Int? = null,
    ): JSONObject {
        syncTitleLanguageCache()
        val langKey = if (settings.showEnglishTitles.value) "en" else "fa"
        val key = "$file|$action|$page|$params|$langKey"
        val now = System.currentTimeMillis()
        // Memory cache.
        apiCache[key]?.let { (t, raw) ->
            if (now - t < apiTtl(action)) {
                return withContext(Dispatchers.Default) { org.json.JSONObject(raw) }
            }
        }
        // Disk cache (not expired).
        val diskRaw = prefs.getString("api_$key", null)
        val diskTime = prefs.getLong("api_${key}_t", 0L)
        if (diskRaw != null && now - diskTime < apiTtl(action)) {
            val parsed = runCatching { withContext(Dispatchers.Default) { org.json.JSONObject(diskRaw) } }.getOrNull()
            if (parsed != null) {
                apiCache[key] = diskTime to diskRaw
                return parsed
            }
        }
        // Single-flight network fetch.
        val deferred = apiInFlight.computeIfAbsent(key) {
            scope.async {
                try {
                    val obj = client.postApi(file, action, params, page)
                    val raw = obj.toString()
                    val t2 = System.currentTimeMillis()
                    apiCache[key] = t2 to raw
                    prefs.edit().putString("api_$key", raw).putLong("api_${key}_t", t2).apply()
                    obj
                } finally {
                    apiInFlight.remove(key)
                }
            }
        }
        return try {
            deferred.await()
        } catch (e: Exception) {
            // Offline / failure fallback to any cached version (even expired).
            val fallbackRaw = apiCache[key]?.second ?: prefs.getString("api_$key", null)
            if (fallbackRaw != null) {
                val parsed = runCatching { withContext(Dispatchers.Default) { org.json.JSONObject(fallbackRaw) } }.getOrNull()
                if (parsed != null) return parsed
            }
            throw e
        }
    }

    private suspend fun apiRaw(
        file: String,
        action: String,
        params: List<Pair<String, String>> = emptyList(),
        page: Int? = null,
    ): String = withContext(Dispatchers.IO) {
        client.postApiRaw(file, action, params, page)
    }

    override suspend fun home(): HomeContent {
        syncTitleLanguageCache()
        val now = System.currentTimeMillis()
        val langKey = if (settings.showEnglishTitles.value) "en" else "fa"
        val diskKey = "home_json_$langKey"
        // In-memory cache first.
        val cached = homeCache
        if (cached != null && now - cached.first < HOME_CACHE_TTL_MS) return cached.second
        // Disk cache next (survives restart).
        val diskRaw = prefs.getString(diskKey, null)
        val diskTime = prefs.getLong("${diskKey}_t", 0L)
        if (diskRaw != null && now - diskTime < HOME_CACHE_TTL_MS) {
            val parsed = runCatching { withContext(Dispatchers.Default) { DtoParser.home(diskRaw) } }.getOrNull()
            if (parsed != null) {
                homeCache = diskTime to parsed
                return parsed
            }
        }
        val obj = api(DelfanProtocol.FILE_VIDEOS, "vitrin")
        val raw = obj.toString()
        val content = withContext(Dispatchers.Default) { DtoParser.home(raw) }
        homeCache = now to content
        prefs.edit().putString(diskKey, raw).putLong("${diskKey}_t", now).apply()
        return content
    }

    override suspend fun allMovies(): List<MediaItem> = moviesPage(1).items

    override suspend fun allSeries(): List<MediaItem> = seriesPage(1).items

    override suspend fun moviesPage(page: Int): com.delfan.tv.domain.model.PageResult<MediaItem> {
        val obj = api(
            file = DelfanProtocol.FILE_VIDEOS,
            action = "movie_list",
            params = listOf(
                "c" to "2",
                "select_dub" to "",
                "unselected_genres" to "",
                "unselected_countryes" to "",
                "is_movie" to "movie",
            ),
            page = page,
        )
        val items = DtoParser.mediaList(obj.array("all"), MediaType.MOVIE)
        val totalRaw = obj.optString("total_page").trim()
        val total = totalRaw.toIntOrNull()
        val hasMore = items.isNotEmpty() && (total == null || page < total)
        return com.delfan.tv.domain.model.PageResult(items, page, hasMore)
    }

    override suspend fun seriesPage(page: Int): com.delfan.tv.domain.model.PageResult<MediaItem> {
        val obj = api(
            file = DelfanProtocol.FILE_VIDEOS,
            action = "movie_list",
            params = listOf(
                "c" to "2",
                "select_dub" to "",
                "unselected_genres" to "",
                "unselected_countryes" to "",
                "is_movie" to "serie",
            ),
            page = page,
        )
        val items = DtoParser.mediaList(obj.array("all"), MediaType.SERIES)
        val totalRaw = obj.optString("total_page").trim()
        val total = totalRaw.toIntOrNull()
        val hasMore = items.isNotEmpty() && (total == null || page < total)
        return com.delfan.tv.domain.model.PageResult(items, page, hasMore)
    }

    override suspend fun genres(): List<Genre> {
        val obj = api(DelfanProtocol.FILE_VIDEOS, "list_genre_country")
        return DtoParser.genreList(obj)
    }

    override suspend fun collections(): List<Collection> = collectionsPage(1).items

    override suspend fun collectionsPage(page: Int): com.delfan.tv.domain.model.PageResult<Collection> {
        val obj = api(DelfanProtocol.FILE_VIDEOS, "collection_list", page = page)
        val items = DtoParser.collectionList(obj)
        val totalRaw = obj.optString("total_page").trim()
        val total = totalRaw.toIntOrNull()
        val hasMore = items.isNotEmpty() && (total == null || page < total)
        return com.delfan.tv.domain.model.PageResult(items, page, hasMore)
    }

    override suspend fun collection(id: String): Collection? = collections().firstOrNull { it.id == id }

    override suspend fun collectionItems(id: String): List<MediaItem> {
        val obj = api(
            file = DelfanProtocol.FILE_VIDEOS,
            action = "collection_show",
            params = listOf("video_id" to id),
            page = 1,
        )
        return DtoParser.mediaList(obj.array("list"))
    }

    suspend fun playbackDetail(id: String): DetailResult? {
        syncTitleLanguageCache()
        val langKey = if (settings.showEnglishTitles.value) "en" else "fa"
        val diskKey = "detail_json_${id}_$langKey"
        // In-memory cache first.
        detailCache[id]?.let { return it }
        // Disk cache next.
        val diskRaw = prefs.getString(diskKey, null)
        val diskTime = prefs.getLong("${diskKey}_t", 0L)
        if (diskRaw != null && System.currentTimeMillis() - diskTime < METADATA_CACHE_TTL_MS * 6L) {
            val parsed = runCatching { withContext(Dispatchers.Default) { DtoParser.detail(diskRaw) } }.getOrNull()
            if (parsed != null) {
                detailCache[id] = parsed
                return parsed
            }
        }
        val obj = api(
            file = DelfanProtocol.FILE_VIDEOS,
            action = "detials",
            params = listOf("id" to id, "is_mobile" to "1"),
        )
        val raw = obj.toString()
        val result = withContext(Dispatchers.Default) { DtoParser.detail(raw) }
        if (result != null) {
            detailCache[id] = result
            prefs.edit().putString(diskKey, raw).putLong("${diskKey}_t", System.currentTimeMillis()).apply()
        }
        return result
    }

    override suspend fun item(id: String): MediaItem? = playbackDetail(id)?.item

    /**
     * Short-lived detail lookup for supplementing list items (original title,
     * description metadata). It never replaces playbackDetail for stream links.
     */
    suspend fun metadataDetail(id: String): MediaItem? {
        syncTitleLanguageCache()
        val now = System.currentTimeMillis()
        metadataCache[id]?.takeIf { now - it.first < METADATA_CACHE_TTL_MS }?.let { return it.second.item }
        val detail = playbackDetail(id) ?: return null
        if (metadataCache.size > MAX_METADATA_CACHE) metadataCache.clear()
        metadataCache[id] = now to detail
        return detail.item
    }

    override suspend fun related(mediaId: String): List<MediaItem> {
        detailCache[mediaId]?.let { return it.related }
        return playbackDetail(mediaId)?.related.orEmpty()
    }

    override suspend fun titleCast(mediaId: String): List<com.delfan.tv.domain.model.CastMember> {
        return playbackDetail(mediaId)?.cast.orEmpty()
    }

    override suspend fun castWorks(castId: String): List<MediaItem> {
        if (castId.isBlank()) return emptyList()
        val obj = api(
            file = DelfanProtocol.FILE_VIDEOS,
            action = "show_movie_cast",
            params = listOf("cast_id" to castId, "cast_type" to "cast"),
            page = 1,
        )
        return DtoParser.mediaList(obj.array("movie_list"))
    }

    override suspend fun byGenre(genreId: String): List<MediaItem> = byGenrePage(genreId, 1, null).items

    override suspend fun byGenrePage(genreId: String, page: Int, typeHint: com.delfan.tv.domain.model.MediaType?): com.delfan.tv.domain.model.PageResult<MediaItem> {
        val stateSerie = when (typeHint) {
            com.delfan.tv.domain.model.MediaType.SERIES -> "1"
            com.delfan.tv.domain.model.MediaType.MOVIE -> "0"
            null -> ""
        }
        val obj = api(
            file = DelfanProtocol.FILE_VIDEOS,
            action = "filter_search",
            params = listOf(
                "type" to when (typeHint) {
                    com.delfan.tv.domain.model.MediaType.MOVIE -> "movie"
                    com.delfan.tv.domain.model.MediaType.SERIES -> "serie"
                    null -> ""
                },
                "dub" to "",
                "genre" to genreId,
                "country" to "",
                "imdb" to "",
                "sort_by" to "",
                "year_from" to "",
                "year_to" to "",
                "StateSerie" to stateSerie,
                "search_text" to "",
            ),
            page = page,
        )
        val rawItems = DtoParser.mediaList(obj.array("all"), typeHint)
        val items = if (typeHint != null) rawItems.filter { it.type == typeHint } else rawItems
        val isEndRaw = obj.optString("is_end").trim()
        val isEnd = isEndRaw.equals("1", ignoreCase = true) ||
            isEndRaw.equals("true", ignoreCase = true) ||
            isEndRaw.equals("t", ignoreCase = true) ||
            isEndRaw.equals("yes", ignoreCase = true)
        val hasMore = !isEnd && items.isNotEmpty()
        return com.delfan.tv.domain.model.PageResult(items, page, hasMore)
    }

    override suspend fun search(query: String): List<MediaItem> {
        if (query.isBlank()) return emptyList()
        return searchPage(query, 1).items
    }

    override suspend fun searchPage(query: String, page: Int): com.delfan.tv.domain.model.PageResult<MediaItem> {
        if (query.isBlank()) return com.delfan.tv.domain.model.PageResult(emptyList(), page, false)
        val obj = api(
            file = DelfanProtocol.FILE_VIDEOS,
            action = "filter_search",
            params = listOf(
                "type" to "",
                "dub" to "",
                "genre" to "",
                "country" to "",
                "imdb" to "",
                "sort_by" to "",
                "year_from" to "",
                "year_to" to "",
                "StateSerie" to "",
                "search_text" to query.trim(),
            ),
            page = page,
        )
        val items = DtoParser.mediaList(obj.array("all"))
        val isEndRaw = obj.optString("is_end").trim()
        val isEnd = isEndRaw.equals("1", ignoreCase = true) ||
            isEndRaw.equals("true", ignoreCase = true) ||
            isEndRaw.equals("t", ignoreCase = true) ||
            isEndRaw.equals("yes", ignoreCase = true)
        val hasMore = !isEnd && items.isNotEmpty()
        return com.delfan.tv.domain.model.PageResult(items, page, hasMore)
    }

    override suspend fun cast(): List<CastMember> {
        val obj = api(
            file = DelfanProtocol.FILE_VIDEOS,
            action = "cast_list",
            params = listOf("cast_type" to "cast"),
            page = 1,
        )
        return DtoParser.castList(obj.array("movie_list"))
    }

    override suspend fun news(): List<NewsItem> {
        val obj = api(DelfanProtocol.FILE_VIDEOS, "mazamin")
        return DtoParser.newsList(obj)
    }

    override suspend fun isRemoteAccount(): Boolean =
        authState() is AuthState.Authenticated && settings.insecureLoginAllowed.value

    override suspend fun setFavorite(mediaId: String, favorite: Boolean): Result<Unit> = runCatching {
        if (!isRemoteAccount()) throw DelfanApiException.NotAuthenticated()
        val action = if (favorite) "new" else "del"
        apiRaw(DelfanProtocol.FILE_FAVS, action, params = listOf("id" to mediaId))
        onFavoriteChanged(mediaId, favorite)
        Unit
    }

    override fun onFavoriteChanged(mediaId: String, favorite: Boolean) {
        detailCache.computeIfPresent(mediaId) { _, detail ->
            detail.copy(item = detail.item.copy(isFavorite = favorite))
        }
        metadataCache.replaceAll { _, pair ->
            if (pair.second.item.id == mediaId) {
                pair.first to pair.second.copy(item = pair.second.item.copy(isFavorite = favorite))
            } else {
                pair
            }
        }
        homeCache = homeCache?.let { (time, home) ->
            fun MediaItem.withFavorite(): MediaItem =
                if (id == mediaId) copy(isFavorite = favorite) else this
            time to home.copy(
                hero = home.hero.map { it.withFavorite() },
                rows = home.rows.map { row -> row.copy(items = row.items.map { it.withFavorite() }) },
            )
        }
    }

    override suspend fun favoriteItems(): List<MediaItem> {
        if (!isRemoteAccount()) return emptyList()
        return withContext(Dispatchers.IO) {
            val raw = client.postApiRaw(DelfanProtocol.FILE_FAVS, "show", page = 1)
            val trimmed = raw.trim()
            val array = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    obj.array("all").let { if (it.length() > 0) it else obj.array("list") }
                }
                else -> JSONArray()
            }
            DtoParser.mediaList(array)
        }
    }

    private companion object {
        const val HOME_CACHE_TTL_MS = 60_000L
        const val METADATA_CACHE_TTL_MS = 10 * 60_000L
        const val MAX_METADATA_CACHE = 300

        fun apiTtl(action: String): Long = when (action) {
            "vitrin" -> 60_000L
            "list_genre_country" -> 6L * 60 * 60 * 1000
            "collection_list", "collection_show" -> 10L * 60 * 1000
            "filter_search" -> 2L * 60 * 1000
            "movie_list" -> 5L * 60 * 1000
            "detials" -> 10L * 60 * 1000
            "cast_list", "mazamin", "show_movie_cast" -> 10L * 60 * 1000
            else -> 5L * 60 * 1000
        }
    }
}
