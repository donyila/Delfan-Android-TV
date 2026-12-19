package com.delfan.tv.data.tvdb

import android.content.Context
import android.content.SharedPreferences
import com.delfan.tv.BuildConfig
import com.delfan.tv.common.AppLocale
import com.delfan.tv.common.OverviewSelection
import com.delfan.tv.domain.model.CastMember
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.repository.UiLanguage
import coil.EventListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

enum class TvdbPriority { HIGH, NORMAL, LOW }

/**
 * Matches Delfan items with TVDB, caches the result (positive or negative),
 * and applies artwork/metadata without touching Delfan stream links.
 *
 * Performance rules:
 * - Memory + disk cache (7 days positive, 24 hours negative).
 * - At most MAX_CONCURRENT network enrichments.
 * - Single-flight per cache key so the same title is never fetched twice.
 * - Search results are cached in memory for repeated titles.
 * - Loading a poster never waits for the episode list.
 * - Exceptions are recorded in diagnostics; they never block playback.
 */
class TvdbRepository(
    context: Context,
    http: OkHttpClient,
    apiKey: String = BuildConfig.TVDB_API_KEY,
    pin: String = BuildConfig.TVDB_PIN,
    private val detailProvider: (suspend (String) -> MediaItem?)? = null,
    baseUrl: String = DEFAULT_TVDB_BASE_URL,
) {
    private data class CacheEntry(
        val key: String,
        val fetchedAt: Long,
        val meta: TvdbMediaMetadata?,
        val delfanPosterUrl: String? = null,
        val delfanArtworkUrl: String? = null,
        val score: Double? = null,
        val reason: String? = null,
        val query: String? = null,
    ) {
        fun isExpired(now: Long): Boolean =
            now - fetchedAt > if (meta == null) NEGATIVE_TTL_MS else POSITIVE_TTL_MS
    }

    private data class Outcome(
        val meta: TvdbMediaMetadata,
        val score: Double,
        val reason: String,
        val query: String,
    )

    private data class SearchCacheEntry(
        val fetchedAt: Long,
        val results: List<TvdbSearchResult>,
    )

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val diagnosticsTracker = TvdbDiagnosticsTracker(appContext, enabled = apiKey.isNotBlank())
    val diagnostics: StateFlow<TvdbDiagnosticsState> = diagnosticsTracker.state

    private val client = TvdbClient(
        http = http,
        apiKey = apiKey,
        pin = pin,
        baseUrl = baseUrl,
        listener = object : TvdbClientListener {
            override fun onAuthResult(success: Boolean, error: String?) =
                diagnosticsTracker.recordAuth(success, error)
            override fun onSearchResult(success: Boolean, error: String?) =
                diagnosticsTracker.recordSearch(success, error)
            override fun onExtendedResult(success: Boolean, error: String?) =
                diagnosticsTracker.recordExtended(success, error)
        },
    )

    val enabled: Boolean get() = client.enabled
    val coilEventListener: EventListener = TvdbImageEventListener(diagnosticsTracker)

    init {
        TvdbLog.d("config enabled=$enabled pinConfigured=${pin.isNotBlank()}")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gate = Semaphore(MAX_CONCURRENT)
    private val memory = ConcurrentHashMap<String, CacheEntry>()
    private val inFlight = ConcurrentHashMap<String, Deferred<CacheEntry?>>()
    private val episodeInFlight = ConcurrentHashMap<String, Deferred<CacheEntry?>>()
    private val searchCache = ConcurrentHashMap<String, SearchCacheEntry>()

    /**
     * Enriches one item. Returns the original item on no match or error.
     * Set includeEpisodes=true only for the Details screen; Home rows skip the
     * heavier episode request.
     */
    suspend fun enrich(
        item: MediaItem,
        includeEpisodes: Boolean = false,
        priority: TvdbPriority = TvdbPriority.NORMAL,
        language: UiLanguage = AppLocale.current,
    ): MediaItem {
        if (item.isSample) return item
        if (!enabled && detailProvider == null) return item
        // Priority is advisory: high-priority callers are launched before
        // prefetch callers by the UI, and the gate bounds network concurrency.
        val key = cacheKey(item, language)
        return withContext(Dispatchers.IO) {
            var entry = resolveEntry(item, key, priority, language)
            if (includeEpisodes && item.type == MediaType.SERIES && entry?.meta != null) {
                val withEpisodes = ensureEpisodes(item, key, entry, priority, language)
                if (withEpisodes != null) entry = withEpisodes
            }
            val meta = entry?.meta
            val applied = if (meta != null) TvdbApplier.apply(item, meta, language) else item
            // Delfan list rows only carry the old thumbnail host. The detail
            // endpoint returns the working Delfan poster; apply it even when
            // TVDB has no match so posters never depend on a dead CDN.
            TvdbApplier.applyDelfanArtwork(
                applied,
                entry?.delfanPosterUrl,
                entry?.delfanArtworkUrl,
            )
        }
    }

    /** Starts a low-priority background lookup for an off-screen item. */
    fun prefetch(item: MediaItem, language: UiLanguage = AppLocale.current) {
        if (item.isSample) return
        if (!enabled && detailProvider == null) return
        scope.launch {
            runCatching { enrich(item, includeEpisodes = false, priority = TvdbPriority.LOW, language = language) }
        }
    }

    /** Called from image composables to count Coil success/failure without logging URLs. */
    fun recordImageLoad(success: Boolean, error: Throwable? = null) {
        diagnosticsTracker.recordImage(success, error)
    }

    private suspend fun resolveEntry(
        item: MediaItem,
        key: String,
        priority: TvdbPriority,
        language: UiLanguage,
    ): CacheEntry? {
        cachedEntry(key, System.currentTimeMillis())?.let { return it }
        val deferred = synchronized(inFlight) {
            inFlight[key] ?: scope.async(start = CoroutineStart.LAZY) {
                try {
                    val fresh = cachedEntry(key, System.currentTimeMillis())
                    if (fresh != null) {
                        fresh
                    } else {
                        gate.withPermit { fetchAndStore(item, key, language) }
                    }
                } catch (error: Exception) {
                    TvdbLog.d("item mediaId=${item.id} result=exception type=${error.javaClass.simpleName}")
                    null
                } finally {
                    inFlight.remove(key)
                }
            }.also { inFlight[key] = it }
        }
        deferred.start()
        return deferred.await()
    }

    private suspend fun ensureEpisodes(
        item: MediaItem,
        key: String,
        entry: CacheEntry,
        priority: TvdbPriority,
        language: UiLanguage,
    ): CacheEntry? {
        val meta = entry.meta ?: return entry
        if (meta.episodes.isNotEmpty()) return entry
        val episodeKey = "eps:${meta.tvdbId}:${languageCode(language)}"
        val deferred = synchronized(episodeInFlight) {
            episodeInFlight[episodeKey] ?: scope.async(start = CoroutineStart.LAZY) {
                try {
                    val episodes = gate.withPermit {
                        client.episodes(meta.tvdbId, if (language == UiLanguage.ENGLISH) "eng" else null)
                    }
                    if (episodes.isEmpty()) {
                        entry
                    } else {
                        val updatedMeta = meta.copy(episodes = episodes)
                        val updated = entry.copy(meta = updatedMeta)
                        memory[key] = updated
                        writeCache(key, updated)
                        updated
                    }
                } catch (error: Exception) {
                    TvdbLog.d("item mediaId=${item.id} episodes=exception type=${error.javaClass.simpleName}")
                    entry
                } finally {
                    episodeInFlight.remove(episodeKey)
                }
            }.also { episodeInFlight[episodeKey] = it }
        }
        deferred.start()
        return deferred.await()
    }

    private suspend fun fetchAndStore(item: MediaItem, key: String, language: UiLanguage): CacheEntry {
        diagnosticsTracker.recordAttempt(item.id)
        // Home/list rows lack the original title and sometimes the movie/series type.
        // Fetch Delfan detail once for matching; Details/Hero already pass detailLoaded=true.
        val needsDetail = !item.detailLoaded || item.originalTitle.isNullOrBlank()
        val provider = detailProvider
        val detail = if (needsDetail && provider != null) {
            runCatching { provider(item.id) }.getOrNull()
        } else null
        if (needsDetail && provider != null && detail == null) {
            TvdbLog.d("item mediaId=${item.id} detail=unavailable; trying title-only match")
        }
        val base = detail ?: item
        val searchItem = base.copy(
            title = item.title.ifBlank { base.title },
            originalTitle = base.originalTitle?.takeIf { it.isNotBlank() }
                ?: item.originalTitle?.takeIf { it.isNotBlank() },
            englishTitle = base.englishTitle?.takeIf { it.isNotBlank() }
                ?: item.englishTitle?.takeIf { it.isNotBlank() },
            year = base.year.takeIf { it > 0 } ?: item.year,
            description = base.description.ifBlank { item.description },
            genres = base.genres.ifEmpty { item.genres },
            countries = base.countries.ifEmpty { item.countries },
            cast = base.cast.ifEmpty { item.cast },
            contentRating = base.contentRating?.takeIf { it.isNotBlank() } ?: item.contentRating,
        )
        val outcome = runCatching { findMatch(searchItem, language) }.getOrNull()
        val now = System.currentTimeMillis()
        val delfanPoster = base.delfanPosterUrl?.takeIf { it.startsWith("http") }
            ?: base.posterUrl?.takeIf { it.startsWith("http") }
            ?: item.delfanPosterUrl?.takeIf { it.startsWith("http") }
            ?: item.posterUrl?.takeIf { it.startsWith("http") }
        val delfanArtwork = base.delfanArtworkUrl?.takeIf { it.startsWith("http") }
            ?: base.artworkUrl?.takeIf { it.startsWith("http") }
            ?: item.delfanArtworkUrl?.takeIf { it.startsWith("http") }
            ?: item.artworkUrl?.takeIf { it.startsWith("http") }
        val entry = CacheEntry(
            key = key,
            fetchedAt = now,
            meta = outcome?.meta,
            delfanPosterUrl = delfanPoster,
            delfanArtworkUrl = delfanArtwork,
            score = outcome?.score,
            reason = outcome?.reason,
            query = outcome?.query,
        )
        memory[key] = entry
        writeCache(key, entry)
        val meta = outcome?.meta
        if (meta != null) {
            diagnosticsTracker.recordMatch(item.id, meta)
            TvdbLog.d(
                "item mediaId=${item.id} title=${safe(item.title)} original=${safe(searchItem.originalTitle)} " +
                    "result=match tvdbId=${meta.tvdbId} matchedName=${safe(meta.name)} " +
                    "score=${"%.2f".format(outcome.score)} reason=${outcome.reason} query=${safe(outcome.query)} " +
                    "logo=${meta.logoUrl != null} backdrop=${meta.backdropUrl != null} poster=${meta.posterUrl != null}"
            )
        } else {
            diagnosticsTracker.recordNoMatch(item.id)
            TvdbLog.d(
                "item mediaId=${item.id} title=${safe(item.title)} original=${safe(searchItem.originalTitle)} " +
                    "result=no_match logo=false backdrop=false poster=false"
            )
        }
        return entry
    }

    private suspend fun findMatch(item: MediaItem, language: UiLanguage): Outcome? {
        val directId = item.tvdbId?.trim()?.takeIf { it.isNotBlank() }
        if (directId != null) {
            val direct = client.extended(item.type, directId)
            if (direct != null) {
                val localized = localizeOverview(direct, item.type, directId, null, language)
                return Outcome(localized, 1.0, "delfan-tvdb-id", directId)
            }
        }
        val queries = buildList {
            item.originalTitle?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
            item.englishTitle?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
            item.title.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
        }.distinctBy { TvdbMatcher.normalizeTitle(it) }
        for (query in queries) {
            val results = searchCached(query, item.type)
            val match = TvdbMatcher.findBest(
                itemTitle = item.title,
                originalTitle = item.originalTitle,
                englishTitle = item.englishTitle,
                year = item.year.takeIf { it > 0 },
                type = item.type,
                results = results,
            ) ?: continue
            val meta = client.extended(item.type, match.result.id) ?: continue
            val localized = localizeOverview(meta, item.type, match.result.id, match.result.overview, language)
            return Outcome(localized, match.score, match.reason, query)
        }
        return null
    }

    /**
     * For English UI, replace the overview with the TVDB English translation.
     * Fallbacks are the TVDB search overview and the extended overview, but only
     * when they contain no Persian text. Persian UI keeps the TVDB default data.
     */
    private suspend fun localizeOverview(
        meta: TvdbMediaMetadata,
        type: MediaType,
        tvdbId: String,
        searchOverview: String?,
        language: UiLanguage,
    ): TvdbMediaMetadata {
        if (language != UiLanguage.ENGLISH) return meta
        val english = runCatching { client.translation(type, tvdbId, "eng") }.getOrNull()
        val overview = listOf(english?.overview, searchOverview, meta.overview)
            .mapNotNull { it?.trim() }
            .firstOrNull { it.isNotEmpty() && !OverviewSelection.containsPersian(it) }
        return meta.copy(overview = overview)
    }

    private suspend fun searchCached(query: String, type: MediaType): List<TvdbSearchResult> {
        val key = "${type.name}:${TvdbMatcher.normalizeTitle(query)}"
        val now = System.currentTimeMillis()
        searchCache[key]?.takeIf { now - it.fetchedAt < SEARCH_CACHE_TTL_MS }?.let { return it.results }
        val results = client.search(query, type)
        // Do not cache empty results: they may be a transient login/network failure.
        if (results.isNotEmpty()) {
            if (searchCache.size > MAX_SEARCH_CACHE) searchCache.clear()
            searchCache[key] = SearchCacheEntry(now, results)
        }
        return results
    }

    // Keyed by Delfan media id and UI language: English and Persian entries
    // never overwrite each other and each language reuses its own cache.
    private fun cacheKey(item: MediaItem, language: UiLanguage): String =
        "${item.id}|${languageCode(language)}"

    private fun languageCode(language: UiLanguage): String =
        if (language == UiLanguage.ENGLISH) "en" else "fa"

    private fun cachedEntry(key: String, now: Long): CacheEntry? {
        memory[key]?.takeIf { it.key == key && !it.isExpired(now) }?.let { return it }
        val disk = readCache(key)?.takeIf { it.key == key && !it.isExpired(now) }
        if (disk != null) memory[key] = disk
        return disk
    }

    private fun readCache(cacheKey: String): CacheEntry? = synchronized(CACHE_LOCK) {
        val raw = prefs.getString(CACHE_PREFIX + cacheKey, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val key = obj.optString("key")
            val fetchedAt = obj.optLong("fetchedAt")
            val matched = obj.optBoolean("matched", false)
            val meta = if (matched) metaFromJson(obj.optJSONObject("meta")) else null
            CacheEntry(
                key = key,
                fetchedAt = fetchedAt,
                meta = meta,
                delfanPosterUrl = obj.stringOrNull("delfanPosterUrl"),
                delfanArtworkUrl = obj.stringOrNull("delfanArtworkUrl"),
                score = if (obj.has("score")) obj.optDouble("score") else null,
                reason = obj.stringOrNull("reason"),
                query = obj.stringOrNull("query"),
            )
        }.getOrNull()
    }

    private fun writeCache(cacheKey: String, entry: CacheEntry) {
        synchronized(CACHE_LOCK) {
            prefs.edit().putString(CACHE_PREFIX + cacheKey, encodeEntry(entry)).apply()
        }
    }

    private fun encodeEntry(entry: CacheEntry): String = JSONObject().apply {
        put("key", entry.key)
        put("fetchedAt", entry.fetchedAt)
        put("matched", entry.meta != null)
        entry.delfanPosterUrl?.let { put("delfanPosterUrl", it) }
        entry.delfanArtworkUrl?.let { put("delfanArtworkUrl", it) }
        entry.score?.let { put("score", it) }
        entry.reason?.let { put("reason", it) }
        entry.query?.let { put("query", it) }
        entry.meta?.let { put("meta", metaToJson(it)) }
    }.toString()

    private fun metaToJson(meta: TvdbMediaMetadata): JSONObject = JSONObject().apply {
        put("tvdbId", meta.tvdbId)
        put("type", meta.type)
        put("name", meta.name)
        put("year", meta.year ?: JSONObject.NULL)
        put("overview", meta.overview ?: JSONObject.NULL)
        put("logoUrl", meta.logoUrl ?: JSONObject.NULL)
        put("backdropUrl", meta.backdropUrl ?: JSONObject.NULL)
        put("posterUrl", meta.posterUrl ?: JSONObject.NULL)
        put("genres", JSONArray(meta.genres))
        put("countries", JSONArray(meta.countries))
        put("actors", JSONArray(meta.actors))
        put("castMembers", JSONArray().apply {
            meta.castMembers.forEach { cast ->
                put(JSONObject().apply {
                    put("id", cast.id)
                    put("name", cast.name)
                    put("role", cast.role)
                    put("imageUrl", cast.imageUrl ?: JSONObject.NULL)
                })
            }
        })
        put("contentRating", meta.contentRating ?: JSONObject.NULL)
        put("runtimeMinutes", meta.runtimeMinutes ?: JSONObject.NULL)
        put("seasonCount", meta.seasonCount ?: JSONObject.NULL)
        put("trailerUrl", meta.trailerUrl ?: JSONObject.NULL)
        put("seasonPosters", JSONObject().apply {
            meta.seasonPosters.forEach { (number, url) -> put(number.toString(), url) }
        })
        put("episodes", JSONArray().apply {
            meta.episodes.forEach { episode ->
                put(JSONObject().apply {
                    put("seasonNumber", episode.seasonNumber)
                    put("number", episode.number)
                    put("name", episode.name)
                    put("overview", episode.overview)
                    put("imageUrl", episode.imageUrl ?: JSONObject.NULL)
                    put("runtimeMinutes", episode.runtimeMinutes ?: JSONObject.NULL)
                })
            }
        })
    }

    private fun metaFromJson(obj: JSONObject?): TvdbMediaMetadata? {
        if (obj == null) return null
        val episodes = ArrayList<TvdbEpisodeInfo>()
        obj.optJSONArray("episodes")?.let { array ->
            for (i in 0 until array.length()) {
                val row = array.optJSONObject(i) ?: continue
                episodes += TvdbEpisodeInfo(
                    seasonNumber = row.optInt("seasonNumber"),
                    number = row.optInt("number"),
                    name = row.optString("name"),
                    overview = row.optString("overview"),
                    imageUrl = row.stringOrNull("imageUrl"),
                    runtimeMinutes = row.optInt("runtimeMinutes").takeIf { it > 0 && !row.isNull("runtimeMinutes") },
                )
            }
        }
        val castMembers = ArrayList<CastMember>()
        obj.optJSONArray("castMembers")?.let { array ->
            for (i in 0 until array.length()) {
                val row = array.optJSONObject(i) ?: continue
                val name = row.optString("name").trim()
                if (name.isBlank()) continue
                castMembers += CastMember(
                    id = row.optString("id").trim(),
                    name = name,
                    role = row.optString("role").trim(),
                    imageUrl = row.stringOrNull("imageUrl"),
                )
            }
        }
        val seasonPosters = LinkedHashMap<Int, String>()
        obj.optJSONObject("seasonPosters")?.let { posters ->
            posters.keys().forEach { key ->
                val number = key.toIntOrNull() ?: return@forEach
                val url = posters.optString(key)
                if (url.startsWith("http")) seasonPosters[number] = url
            }
        }
        return TvdbMediaMetadata(
            tvdbId = obj.optString("tvdbId"),
            type = obj.optString("type"),
            name = obj.optString("name"),
            year = obj.optInt("year").takeIf { it > 0 && !obj.isNull("year") },
            overview = obj.stringOrNull("overview"),
            logoUrl = obj.stringOrNull("logoUrl"),
            backdropUrl = obj.stringOrNull("backdropUrl"),
            posterUrl = obj.stringOrNull("posterUrl"),
            genres = obj.optJSONArray("genres").strings(),
            countries = obj.optJSONArray("countries").strings(),
            actors = obj.optJSONArray("actors").strings(),
            castMembers = castMembers,
            contentRating = obj.stringOrNull("contentRating"),
            runtimeMinutes = obj.optInt("runtimeMinutes").takeIf { it > 0 && !obj.isNull("runtimeMinutes") },
            seasonCount = obj.optInt("seasonCount").takeIf { it > 0 && !obj.isNull("seasonCount") },
            trailerUrl = obj.stringOrNull("trailerUrl"),
            episodes = episodes,
            seasonPosters = seasonPosters,
        )
    }

    private fun JSONObject.stringOrNull(name: String): String? =
        if (!has(name) || isNull(name)) null else optString(name).takeIf { it.isNotBlank() }

    private fun JSONArray?.strings(): List<String> {
        if (this == null) return emptyList()
        val result = ArrayList<String>(length())
        for (i in 0 until length()) {
            val value = optString(i)
            if (value.isNotBlank()) result += value
        }
        return result
    }

    private fun safe(value: String?): String =
        value.orEmpty().replace('\n', ' ').replace('\r', ' ').take(80)

    private companion object {
        const val DEFAULT_TVDB_BASE_URL = "https://api4.thetvdb.com/v4"
        // New file name invalidates old cache entries that lacked TVDB cast images.
        const val PREFS_NAME = "delfan_tvdb_cache_v4"
        const val CACHE_PREFIX = "entry_"
        const val POSITIVE_TTL_MS = 7L * 24 * 60 * 60 * 1000
        const val NEGATIVE_TTL_MS = 24L * 60 * 60 * 1000
        const val SEARCH_CACHE_TTL_MS = 30L * 60 * 1000
        const val MAX_SEARCH_CACHE = 200
        const val MAX_CONCURRENT = 4
        val CACHE_LOCK = Any()
    }
}
