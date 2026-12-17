package com.delfan.tv.data.tvdb

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Logcat helper. Tag is fixed; callers must never pass API keys or tokens. */
object TvdbLog {
    const val TAG = "DelfanTVDB"

    fun d(message: String) {
        runCatching { Log.d(TAG, message) }
    }
}

interface TvdbClientListener {
    fun onAuthResult(success: Boolean)
    fun onSearchResult(success: Boolean)
    fun onExtendedResult(success: Boolean)
}

/** Safe, non-secret TVDB diagnostics shown in Settings. */
data class TvdbDiagnosticsState(
    val enabled: Boolean = false,
    val authenticated: Boolean? = null,
    val authRequests: Int = 0,
    val authSuccesses: Int = 0,
    val authFailures: Int = 0,
    val searchRequests: Int = 0,
    val searchSuccesses: Int = 0,
    val searchFailures: Int = 0,
    val extendedRequests: Int = 0,
    val extendedSuccesses: Int = 0,
    val extendedFailures: Int = 0,
    val attemptedTitles: Int = 0,
    val matchedTitles: Int = 0,
    val failedTitles: Int = 0,
    val titlesWithLogo: Int = 0,
    val titlesWithBackdrop: Int = 0,
    val titlesWithPoster: Int = 0,
    val imageLoadSuccesses: Int = 0,
    val imageLoadFailures: Int = 0,
    val lastResult: String? = null,
)

/**
 * Counts and stores title-level diagnostics. Matched/attempted/failed IDs are
 * persisted so the Settings screen can show totals across app restarts.
 */
class TvdbDiagnosticsTracker(
    context: Context,
    private val enabled: Boolean,
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val attempted = loadSet(KEY_ATTEMPTED)
    private val matched = loadSet(KEY_MATCHED)
    private val failed = loadSet(KEY_FAILED)
    private val withLogo = loadSet(KEY_LOGO)
    private val withBackdrop = loadSet(KEY_BACKDROP)
    private val withPoster = loadSet(KEY_POSTER)

    private var authenticated: Boolean? = null
    private var authRequests = 0
    private var authSuccesses = 0
    private var authFailures = 0
    private var searchRequests = 0
    private var searchSuccesses = 0
    private var searchFailures = 0
    private var extendedRequests = 0
    private var extendedSuccesses = 0
    private var extendedFailures = 0
    private var imageLoadSuccesses = 0
    private var imageLoadFailures = 0
    private var lastResult: String? = null

    private val _state = MutableStateFlow(buildState())
    val state: StateFlow<TvdbDiagnosticsState> = _state.asStateFlow()

    @Synchronized
    fun recordAuth(success: Boolean) {
        authRequests++
        authenticated = success
        if (success) authSuccesses++ else authFailures++
        lastResult = if (success) "ورود به TVDB موفق بود." else "ورود به TVDB ناموفق بود."
        publish()
        TvdbLog.d("auth result=${if (success) "success" else "failure"}")
    }

    @Synchronized
    fun recordSearch(success: Boolean) {
        searchRequests++
        if (success) searchSuccesses++ else searchFailures++
        publish()
        TvdbLog.d("search result=${if (success) "success" else "failure"}")
    }

    @Synchronized
    fun recordExtended(success: Boolean) {
        extendedRequests++
        if (success) extendedSuccesses++ else extendedFailures++
        publish()
        TvdbLog.d("extended result=${if (success) "success" else "failure"}")
    }

    @Synchronized
    fun recordAttempt(mediaId: String) {
        if (attempted.add(mediaId)) saveSet(KEY_ATTEMPTED, attempted)
        publish()
    }

    @Synchronized
    fun recordMatch(mediaId: String, meta: TvdbMediaMetadata) {
        attempted.add(mediaId)
        matched.add(mediaId)
        failed.remove(mediaId)
        if (meta.logoUrl != null) withLogo.add(mediaId) else withLogo.remove(mediaId)
        if (meta.backdropUrl != null) withBackdrop.add(mediaId) else withBackdrop.remove(mediaId)
        if (meta.posterUrl != null) withPoster.add(mediaId) else withPoster.remove(mediaId)
        saveSet(KEY_ATTEMPTED, attempted)
        saveSet(KEY_MATCHED, matched)
        saveSet(KEY_FAILED, failed)
        saveSet(KEY_LOGO, withLogo)
        saveSet(KEY_BACKDROP, withBackdrop)
        saveSet(KEY_POSTER, withPoster)
        lastResult = "تطبیق موفق: $mediaId ← TVDB ${meta.tvdbId}"
        publish()
    }

    @Synchronized
    fun recordNoMatch(mediaId: String) {
        attempted.add(mediaId)
        failed.add(mediaId)
        matched.remove(mediaId)
        withLogo.remove(mediaId)
        withBackdrop.remove(mediaId)
        withPoster.remove(mediaId)
        saveSet(KEY_ATTEMPTED, attempted)
        saveSet(KEY_FAILED, failed)
        saveSet(KEY_MATCHED, matched)
        saveSet(KEY_LOGO, withLogo)
        saveSet(KEY_BACKDROP, withBackdrop)
        saveSet(KEY_POSTER, withPoster)
        lastResult = "تطبیق پیدا نشد: $mediaId"
        publish()
    }

    @Synchronized
    fun recordImage(success: Boolean) {
        if (success) imageLoadSuccesses++ else imageLoadFailures++
        publish()
        if (!success) TvdbLog.d("image result=failure totalFailures=$imageLoadFailures")
    }

    private fun publish() {
        _state.value = buildState()
    }

    private fun buildState(): TvdbDiagnosticsState = TvdbDiagnosticsState(
        enabled = enabled,
        authenticated = authenticated,
        authRequests = authRequests,
        authSuccesses = authSuccesses,
        authFailures = authFailures,
        searchRequests = searchRequests,
        searchSuccesses = searchSuccesses,
        searchFailures = searchFailures,
        extendedRequests = extendedRequests,
        extendedSuccesses = extendedSuccesses,
        extendedFailures = extendedFailures,
        attemptedTitles = attempted.size,
        matchedTitles = matched.size,
        failedTitles = failed.size,
        titlesWithLogo = withLogo.size,
        titlesWithBackdrop = withBackdrop.size,
        titlesWithPoster = withPoster.size,
        imageLoadSuccesses = imageLoadSuccesses,
        imageLoadFailures = imageLoadFailures,
        lastResult = lastResult,
    )

    private fun loadSet(key: String): MutableSet<String> =
        prefs.getStringSet(key, emptySet())?.toMutableSet() ?: mutableSetOf()

    private fun saveSet(key: String, values: Set<String>) {
        prefs.edit().putStringSet(key, values.toSet()).apply()
    }

    private companion object {
        const val PREFS_NAME = "delfan_tvdb_diagnostics"
        const val KEY_ATTEMPTED = "attempted_ids"
        const val KEY_MATCHED = "matched_ids"
        const val KEY_FAILED = "failed_ids"
        const val KEY_LOGO = "logo_ids"
        const val KEY_BACKDROP = "backdrop_ids"
        const val KEY_POSTER = "poster_ids"
    }
}
