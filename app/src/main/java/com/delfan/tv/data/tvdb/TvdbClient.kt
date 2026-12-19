package com.delfan.tv.data.tvdb

import com.delfan.tv.domain.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.io.IOException

/**
 * Minimal TVDB v4 client.
 *
 * - Logs in with the official `/login` endpoint (API key + optional PIN).
 * - Keeps the bearer token in memory, renews it before expiry and on HTTP 401.
 * - Throttles requests, retries HTTP 429 once with Retry-After, and returns
 *   null on network/parse errors so missing artwork never blocks playback.
 * - Never logs the API key or the bearer token.
 */
class TvdbClient(
    private val http: OkHttpClient,
    private val apiKey: String,
    private val pin: String = "",
    private val listener: TvdbClientListener? = null,
    baseUrl: String = DEFAULT_BASE_URL,
) {
    val enabled: Boolean = apiKey.isNotBlank()

    private val base = baseUrl.trimEnd('/')
    private val authMutex = Mutex()
    private val throttleMutex = Mutex()

    @Volatile
    private var token: String? = null

    @Volatile
    private var tokenExpiresAt: Long = 0L

    @Volatile
    private var lastRequestAt: Long = 0L

    @Volatile
    private var lastFailure: String = "request_failed"

    private data class HttpResult(
        val code: Int,
        val body: String,
        val retryAfterSeconds: Long,
    )

    private suspend fun ensureToken(force: Boolean = false): String? = authMutex.withLock {
        if (!enabled) return@withLock null
        val now = System.currentTimeMillis()
        val cached = token
        if (!force && !cached.isNullOrBlank() && now < tokenExpiresAt - RENEW_BEFORE_MS) {
            return@withLock cached
        }
        val payload = JSONObject().put("apikey", apiKey).apply {
            if (pin.isNotBlank()) put("pin", pin)
        }
        val request = Request.Builder()
            .url("$base/login")
            .header("Accept", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()
        val response = executeRaw(request)
        if (response == null || response.code !in 200..299) {
            lastFailure = if (response == null) "network" else "http_${response.code}"
            token = null
            tokenExpiresAt = 0L
            runCatching { listener?.onAuthResult(false, lastFailure) }
            return@withLock null
        }
        val newToken = runCatching {
            JSONObject(response.body).optJSONObject("data")?.optString("token").orEmpty()
        }.getOrDefault("")
        if (newToken.isBlank()) {
            lastFailure = "invalid_login_response"
            token = null
            tokenExpiresAt = 0L
            runCatching { listener?.onAuthResult(false, lastFailure) }
            return@withLock null
        }
        token = newToken
        tokenExpiresAt = now + TOKEN_LIFETIME_MS
        lastFailure = ""
        runCatching { listener?.onAuthResult(true) }
        newToken
    }

    private suspend fun throttle() = throttleMutex.withLock {
        val waitMs = MIN_REQUEST_INTERVAL_MS - (System.currentTimeMillis() - lastRequestAt)
        if (waitMs > 0) delay(waitMs)
        lastRequestAt = System.currentTimeMillis()
    }

    private suspend fun getObject(
        path: String,
        query: Map<String, String> = emptyMap(),
        allowRetry: Boolean = true,
    ): JSONObject? {
        val bearer = ensureToken() ?: return null
        throttle()
        val url = ("$base$path").toHttpUrlOrNull()?.newBuilder()?.apply {
            query.forEach { (key, value) -> addQueryParameter(key, value) }
        }?.build() ?: return null
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Authorization", "Bearer $bearer")
            .get()
            .build()
        val response = executeRaw(request)
        if (response == null) {
            lastFailure = "network"
            return null
        }
        if (response.code == 401 && allowRetry) {
            token = null
            tokenExpiresAt = 0L
            ensureToken(force = true)
            return getObject(path, query, allowRetry = false)
        }
        if (response.code == 429 && allowRetry) {
            val waitSeconds = (response.retryAfterSeconds.takeIf { it > 0 } ?: 2L).coerceAtMost(10L)
            delay(waitSeconds * 1000L)
            return getObject(path, query, allowRetry = false)
        }
        if (response.code !in 200..299) {
            lastFailure = "http_${response.code}"
            return null
        }
        val parsed = runCatching { JSONObject(response.body) }.getOrNull()
        if (parsed == null) {
            lastFailure = "invalid_json"
            return null
        }
        lastFailure = ""
        return parsed
    }

    private suspend fun executeRaw(request: Request): HttpResult? = withContext(Dispatchers.IO) {
        try {
            http.newCall(request).execute().use { response ->
                HttpResult(
                    code = response.code,
                    body = response.body?.string().orEmpty(),
                    retryAfterSeconds = response.header("Retry-After")?.toLongOrNull() ?: 0L,
                )
            }
        } catch (_: IOException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun search(query: String, type: MediaType): List<TvdbSearchResult> {
        if (query.isBlank()) return emptyList()
        val json = getObject(
            path = "/search",
            query = mapOf(
                "query" to query.trim(),
                "type" to if (type == MediaType.SERIES) "series" else "movie",
            ),
        )
        runCatching { listener?.onSearchResult(json != null, if (json == null) lastFailure else null) }
        if (json == null) return emptyList()
        return TvdbParser.parseSearch(json.toString())
    }

    suspend fun extended(type: MediaType, tvdbId: String): TvdbMediaMetadata? {
        val path = if (type == MediaType.SERIES) {
            "/series/$tvdbId/extended"
        } else {
            "/movies/$tvdbId/extended"
        }
        val json = getObject(path)
        runCatching { listener?.onExtendedResult(json != null, if (json == null) lastFailure else null) }
        if (json == null) return null
        return TvdbParser.parseExtended(json.toString(), type)
    }

    /** English (or another language) translation record for a movie or series. */
    suspend fun translation(
        type: MediaType,
        tvdbId: String,
        language: String = "eng",
    ): TvdbTranslation? {
        val path = if (type == MediaType.SERIES) {
            "/series/$tvdbId/translations/$language"
        } else {
            "/movies/$tvdbId/translations/$language"
        }
        val json = getObject(path) ?: return null
        return TvdbParser.parseTranslation(json.toString())
    }

    suspend fun episodes(seriesId: String, language: String? = null): List<TvdbEpisodeInfo> {
        val result = ArrayList<TvdbEpisodeInfo>()
        var page = 0
        val path = if (language.isNullOrBlank()) {
            "/series/$seriesId/episodes/default"
        } else {
            "/series/$seriesId/episodes/default/$language"
        }
        while (page < MAX_EPISODE_PAGES) {
            val json = getObject(
                path = path,
                query = mapOf("page" to page.toString()),
            ) ?: break
            val (episodes, hasNext) = TvdbParser.parseEpisodesPage(json.toString())
            result += episodes
            if (!hasNext) break
            page++
        }
        return result.distinctBy { it.seasonNumber to it.number }
            .sortedWith(compareBy<TvdbEpisodeInfo> { it.seasonNumber }.thenBy { it.number })
    }

    private companion object {
        const val DEFAULT_BASE_URL = "https://api4.thetvdb.com/v4"
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        const val TOKEN_LIFETIME_MS = 29L * 24 * 60 * 60 * 1000
        const val RENEW_BEFORE_MS = 24L * 60 * 60 * 1000
        const val MIN_REQUEST_INTERVAL_MS = 220L
        const val MAX_EPISODE_PAGES = 10
    }
}
