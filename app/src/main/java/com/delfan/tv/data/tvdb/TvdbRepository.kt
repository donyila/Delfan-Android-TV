package com.delfan.tv.data.tvdb

import android.content.Context
import android.content.SharedPreferences
import com.delfan.tv.BuildConfig
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Matches Delfan items with TVDB, caches the result (positive or negative),
 * and applies artwork/metadata without touching Delfan stream links.
 */
class TvdbRepository(
    context: Context,
    http: OkHttpClient,
    apiKey: String = BuildConfig.TVDB_API_KEY,
    pin: String = BuildConfig.TVDB_PIN,
) {
    private data class CacheEntry(
        val key: String,
        val fetchedAt: Long,
        val meta: TvdbMediaMetadata?,
    ) {
        fun isExpired(now: Long): Boolean =
            now - fetchedAt > if (meta == null) NEGATIVE_TTL_MS else POSITIVE_TTL_MS
    }

    private val client = TvdbClient(http, apiKey, pin)
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val memory = ConcurrentHashMap<String, CacheEntry>()
    private val lock = Any()

    val enabled: Boolean get() = client.enabled

    suspend fun enrich(item: MediaItem): MediaItem {
        if (item.isSample || !enabled) return item
        return withContext(Dispatchers.IO) {
            val key = cacheKey(item)
            val now = System.currentTimeMillis()
            val cached = memory[item.id]?.takeIf { it.key == key && !it.isExpired(now) }
                ?: readCache(item.id)?.takeIf { it.key == key && !it.isExpired(now) }
            if (cached != null) {
                memory[item.id] = cached
                return@withContext applyMetadata(item, cached.meta)
            }
            val meta = runCatching { fetch(item) }.getOrNull()
            val entry = CacheEntry(key, now, meta)
            memory[item.id] = entry
            writeCache(item.id, entry)
            applyMetadata(item, meta)
        }
    }

    private suspend fun fetch(item: MediaItem): TvdbMediaMetadata? {
        val type = item.type
        val match: TvdbSearchResult? = if (!item.tvdbId.isNullOrBlank()) {
            TvdbSearchResult(
                id = item.tvdbId,
                name = item.originalTitle ?: item.title,
                year = item.year.takeIf { it > 0 },
                type = if (type == MediaType.SERIES) "series" else "movie",
            )
        } else {
            val queries = buildList {
                item.originalTitle?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
                item.title.trim().takeIf { it.isNotEmpty() && it != item.originalTitle?.trim() }?.let { add(it) }
            }
            var found: TvdbSearchResult? = null
            for (query in queries) {
                val results = client.search(query, type)
                found = TvdbMatcher.choose(
                    itemTitle = item.title,
                    originalTitle = item.originalTitle,
                    year = item.year.takeIf { it > 0 },
                    type = type,
                    results = results,
                )
                if (found != null) break
            }
            found
        }
        val selected = match ?: return null
        val extended = client.extended(type, selected.id) ?: return null
        return if (type == MediaType.SERIES) {
            extended.copy(episodes = client.episodes(selected.id))
        } else {
            extended
        }
    }

    private fun applyMetadata(item: MediaItem, meta: TvdbMediaMetadata?): MediaItem {
        if (meta == null) return item
        val seasons = if (item.type == MediaType.SERIES && meta.episodes.isNotEmpty()) {
            val byKey = meta.episodes.associateBy { it.seasonNumber to it.number }
            item.seasons.map { season ->
                season.copy(
                    episodes = season.episodes.map { episode ->
                        val enriched = byKey[season.number to episode.number] ?: return@map episode
                        episode.copy(
                            title = enriched.name.ifBlank { episode.title },
                            description = enriched.overview.ifBlank { episode.description },
                            durationMinutes = enriched.runtimeMinutes ?: episode.durationMinutes,
                            thumbnailUrl = enriched.imageUrl ?: episode.thumbnailUrl,
                        )
                    }
                )
            }
        } else {
            item.seasons
        }
        return item.copy(
            originalTitle = item.originalTitle ?: meta.name.takeIf { it.isNotBlank() && it != item.title },
            year = item.year.takeIf { it > 0 } ?: meta.year ?: 0,
            genres = item.genres.ifEmpty { meta.genres },
            countries = item.countries.ifEmpty { meta.countries },
            cast = item.cast.ifEmpty { meta.actors },
            durationMinutes = item.durationMinutes ?: meta.runtimeMinutes.takeIf { item.type == MediaType.MOVIE },
            seasons = seasons,
            posterUrl = item.posterUrl ?: meta.posterUrl,
            artworkUrl = item.artworkUrl ?: meta.backdropUrl ?: meta.posterUrl,
            logoUrl = meta.logoUrl ?: item.logoUrl,
            backdropUrl = meta.backdropUrl ?: item.backdropUrl,
            contentRating = item.contentRating ?: meta.contentRating,
            tvdbId = meta.tvdbId,
            tvdbOverview = meta.overview,
            tvdbGenres = meta.genres,
            tvdbCountries = meta.countries,
            tvdbActors = meta.actors,
            tvdbSeasonCount = meta.seasonCount,
            tvdbRuntimeMinutes = meta.runtimeMinutes,
        )
    }

    private fun cacheKey(item: MediaItem): String =
        "${item.id}|${item.type.name}|${item.originalTitle ?: item.title}|${item.year}"

    private fun readCache(mediaId: String): CacheEntry? = synchronized(lock) {
        val raw = prefs.getString(CACHE_PREFIX + mediaId, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val key = obj.optString("key")
            val fetchedAt = obj.optLong("fetchedAt")
            val matched = obj.optBoolean("matched", false)
            val meta = if (matched) metaFromJson(obj.optJSONObject("meta")) else null
            CacheEntry(key, fetchedAt, meta)
        }.getOrNull()
    }

    private fun writeCache(mediaId: String, entry: CacheEntry) {
        synchronized(lock) {
            prefs.edit().putString(CACHE_PREFIX + mediaId, encodeEntry(entry)).apply()
        }
    }

    private fun encodeEntry(entry: CacheEntry): String = JSONObject().apply {
        put("key", entry.key)
        put("fetchedAt", entry.fetchedAt)
        put("matched", entry.meta != null)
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
        put("contentRating", meta.contentRating ?: JSONObject.NULL)
        put("runtimeMinutes", meta.runtimeMinutes ?: JSONObject.NULL)
        put("seasonCount", meta.seasonCount ?: JSONObject.NULL)
        put("trailerUrl", meta.trailerUrl ?: JSONObject.NULL)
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
            contentRating = obj.stringOrNull("contentRating"),
            runtimeMinutes = obj.optInt("runtimeMinutes").takeIf { it > 0 && !obj.isNull("runtimeMinutes") },
            seasonCount = obj.optInt("seasonCount").takeIf { it > 0 && !obj.isNull("seasonCount") },
            trailerUrl = obj.stringOrNull("trailerUrl"),
            episodes = episodes,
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

    private companion object {
        const val PREFS_NAME = "delfan_tvdb_cache"
        const val CACHE_PREFIX = "entry_"
        const val POSITIVE_TTL_MS = 7L * 24 * 60 * 60 * 1000
        const val NEGATIVE_TTL_MS = 24L * 60 * 60 * 1000
    }
}
