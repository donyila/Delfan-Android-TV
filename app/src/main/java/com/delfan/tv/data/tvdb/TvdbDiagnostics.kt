package com.delfan.tv.data.tvdb

import android.graphics.drawable.BitmapDrawable
import com.delfan.tv.common.ImageCategory
import com.delfan.tv.common.ImageDiagnostic
import com.delfan.tv.common.ImageDiagnostics
import com.delfan.tv.common.ImageStage
import com.delfan.tv.common.tr
import com.delfan.tv.common.trf

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import coil.EventListener
import coil.decode.DecodeResult
import coil.decode.Decoder
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.Options
import coil.request.SuccessResult
import coil.network.HttpException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.IdentityHashMap
import java.util.Locale

/** Logcat helper. Tag is fixed; callers must never pass API keys or tokens. */
object TvdbLog {
    const val TAG = "DelfanTVDB"

    fun d(message: String) {
        runCatching { Log.d(TAG, message) }
    }
}

interface TvdbClientListener {
    fun onAuthResult(success: Boolean, error: String? = null)
    fun onSearchResult(success: Boolean, error: String? = null)
    fun onExtendedResult(success: Boolean, error: String? = null)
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
    /** Images delivered to Compose by Coil. */
    val imageLoadSuccesses: Int = 0,
    val imageLoadFailures: Int = 0,
    /** Coil network/cache fetch outcomes (bytes loaded). */
    val imageFetchSuccesses: Int = 0,
    val imageFetchFailures: Int = 0,
    /** Coil bitmap decode outcomes. */
    val imageDecodeSuccesses: Int = 0,
    val imageDecodeFailures: Int = 0,
    val imageCancelled: Int = 0,
    val lastTvdbError: String? = null,
    val lastImageError: String? = null,
    val lastSuccessAt: Long? = null,
    val lastResult: String? = null,
)

/**
 * Counts and stores title-level diagnostics. Matched/attempted/failed IDs are
 * persisted so the Settings screen can show totals across app restarts.
 * No API key, token, or full image URL is stored in diagnostics.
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
    private var imageFetchSuccesses = 0
    private var imageFetchFailures = 0
    private var imageDecodeSuccesses = 0
    private var imageDecodeFailures = 0
    private var imageCancelled = 0
    private var lastTvdbError: String? = null
    private var lastImageError: String? = null
    private var lastSuccessAt: Long? =
        prefs.getLong(KEY_LAST_SUCCESS_AT, 0L).takeIf { it > 0L }
    private var lastResult: String? = null

    private val _state = MutableStateFlow(buildState())
    val state: StateFlow<TvdbDiagnosticsState> = _state.asStateFlow()

    @Synchronized
    fun recordAuth(success: Boolean, error: String? = null) {
        authRequests++
        authenticated = success
        if (success) {
            authSuccesses++
            touchSuccess()
        } else {
            authFailures++
            lastTvdbError = tr("ورود به TVDB ناموفق بود") + errorSuffix(error)
        }
        lastResult = if (success) tr("ورود به TVDB موفق بود.") else tr("ورود به TVDB ناموفق بود.")
        publish()
        TvdbLog.d("auth result=${if (success) "success" else "failure"} error=${error ?: "-"}")
    }

    @Synchronized
    fun recordSearch(success: Boolean, error: String? = null) {
        searchRequests++
        if (success) {
            searchSuccesses++
            touchSuccess()
        } else {
            searchFailures++
            lastTvdbError = tr("جست‌وجوی TVDB ناموفق بود") + errorSuffix(error)
        }
        publish()
        TvdbLog.d("search result=${if (success) "success" else "failure"} error=${error ?: "-"}")
    }

    @Synchronized
    fun recordExtended(success: Boolean, error: String? = null) {
        extendedRequests++
        if (success) {
            extendedSuccesses++
            touchSuccess()
        } else {
            extendedFailures++
            lastTvdbError = tr("دریافت اطلاعات کامل TVDB ناموفق بود") + errorSuffix(error)
        }
        publish()
        TvdbLog.d("extended result=${if (success) "success" else "failure"} error=${error ?: "-"}")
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
        lastResult = trf("تطبیق موفق: {0} ← TVDB {1}", mediaId, meta.tvdbId)
        touchSuccess()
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
        lastResult = trf("تطبیق پیدا نشد: {0}", mediaId)
        publish()
    }

    @Synchronized
    fun recordImage(success: Boolean, error: Throwable? = null) {
        if (success) {
            imageLoadSuccesses++
            touchSuccess()
        } else {
            imageLoadFailures++
            lastImageError = safeError(error)
            TvdbLog.d("image display=failure error=${lastImageError ?: "-"}")
        }
        publish()
    }

    @Synchronized
    fun recordImageFetch(success: Boolean) {
        if (success) {
            imageFetchSuccesses++
            touchSuccess()
        } else {
            imageFetchFailures++
        }
        publish()
    }

    @Synchronized
    fun recordImageDecode(success: Boolean) {
        if (success) {
            imageDecodeSuccesses++
            touchSuccess()
        } else {
            imageDecodeFailures++
        }
        publish()
    }

    @Synchronized
    fun recordImageError(error: Throwable?, atDecode: Boolean) {
        lastImageError = safeError(error)
        if (atDecode) imageDecodeFailures++ else imageFetchFailures++
        TvdbLog.d(
            "image stage=${if (atDecode) "decode" else "fetch"} result=failure error=${lastImageError ?: "-"}"
        )
        publish()
    }

    @Synchronized
    fun recordImageCancel() {
        imageCancelled++
        publish()
    }

    private fun touchSuccess() {
        val now = System.currentTimeMillis()
        lastSuccessAt = now
        prefs.edit().putLong(KEY_LAST_SUCCESS_AT, now).apply()
    }

    private fun errorSuffix(error: String?): String =
        error?.takeIf { it.isNotBlank() }?.let { " ($it)." } ?: "."

    private fun safeError(error: Throwable?): String {
        if (error == null) return "خطای نامشخص"
        val raw = buildString {
            append(error.javaClass.simpleName)
            error.message?.takeIf { it.isNotBlank() }?.let { append(": ").append(it) }
        }
        val withoutUrls = raw
            .replace(Regex("https?://\\S+"), "<url>")
            .replace(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F-]{27,}"), "<redacted>")
            .replace(Regex("\\s+"), " ")
            .trim()
        return withoutUrls.take(160)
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
        imageFetchSuccesses = imageFetchSuccesses,
        imageFetchFailures = imageFetchFailures,
        imageDecodeSuccesses = imageDecodeSuccesses,
        imageDecodeFailures = imageDecodeFailures,
        imageCancelled = imageCancelled,
        lastTvdbError = lastTvdbError,
        lastImageError = lastImageError,
        lastSuccessAt = lastSuccessAt,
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
        const val KEY_LAST_SUCCESS_AT = "last_success_at"
    }
}

/**
 * Coil event listener shared by every image in the app. It counts fetch and
 * decode separately from the Compose display callback, and records the last
 * Coil error without logging image URLs or secrets.
 */
class TvdbImageEventListener(
    private val tracker: TvdbDiagnosticsTracker,
) : EventListener {
    private enum class Stage { FETCHING, DECODING }

    private val stages: MutableMap<ImageRequest, Stage> =
        Collections.synchronizedMap(IdentityHashMap())

    override fun onStart(request: ImageRequest) {
        stages[request] = Stage.FETCHING
    }

    override fun fetchStart(request: ImageRequest, fetcher: Fetcher, options: Options) {
        stages[request] = Stage.FETCHING
    }

    override fun fetchEnd(request: ImageRequest, fetcher: Fetcher, options: Options, result: FetchResult?) {
        tracker.recordImageFetch(result != null)
    }

    override fun decodeStart(request: ImageRequest, decoder: Decoder, options: Options) {
        stages[request] = Stage.DECODING
    }

    override fun decodeEnd(request: ImageRequest, decoder: Decoder, options: Options, result: DecodeResult?) {
        tracker.recordImageDecode(result != null)
    }

    override fun onSuccess(request: ImageRequest, result: SuccessResult) {
        stages.remove(request)
        val category = categoryOf(request)
        val host = hostOf(request)
        val drawable = result.drawable
        val width = (drawable as? BitmapDrawable)?.bitmap?.width ?: drawable.intrinsicWidth.takeIf { it > 0 }
        val height = (drawable as? BitmapDrawable)?.bitmap?.height ?: drawable.intrinsicHeight.takeIf { it > 0 }
        val previous = ImageDiagnostics.last(category)
        val sameHost = previous?.host == host
        ImageDiagnostics.record(
            ImageDiagnostic(
                category = category,
                host = host,
                statusCode = previous?.takeIf { sameHost }?.statusCode,
                finalHost = previous?.takeIf { sameHost }?.finalHost,
                contentType = previous?.takeIf { sameHost }?.contentType,
                contentLength = previous?.takeIf { sameHost }?.contentLength,
                retryCount = previous?.takeIf { sameHost }?.retryCount ?: 0,
                elapsedMs = previous?.takeIf { sameHost }?.elapsedMs ?: 0L,
                success = true,
                width = width,
                height = height,
            )
        )
    }

    override fun onCancel(request: ImageRequest) {
        val previousStage = stages.remove(request)
        tracker.recordImageCancel()
        ImageDiagnostics.record(
            ImageDiagnostic(
                category = categoryOf(request),
                host = hostOf(request),
                stage = ImageStage.CANCEL,
                message = "cancelled during ${previousStage?.name ?: "fetch"}",
                success = false,
            )
        )
    }

    override fun onError(request: ImageRequest, result: ErrorResult) {
        val previousStage = stages.remove(request)
        val error = result.throwable
        val category = categoryOf(request)
        val host = hostOf(request)
        val previous = ImageDiagnostics.last(category)
        val sameHost = previous?.host == host
        val http = error as? HttpException
        val stage = when {
            ImageDiagnostics.isCancellation(error) -> ImageStage.CANCEL
            http != null -> ImageStage.HTTP
            previousStage == Stage.DECODING -> ImageStage.DECODE
            else -> ImageDiagnostics.classify(error).let {
                if (it == ImageStage.UNKNOWN) ImageStage.DECODE else it
            }
        }
        tracker.recordImageError(error, atDecode = stage == ImageStage.DECODE)
        ImageDiagnostics.record(
            ImageDiagnostic(
                category = category,
                host = host,
                statusCode = http?.response?.code ?: previous?.takeIf { sameHost }?.statusCode,
                finalHost = http?.response?.request?.url?.host ?: previous?.takeIf { sameHost }?.finalHost,
                contentType = http?.response?.header("Content-Type") ?: previous?.takeIf { sameHost }?.contentType,
                contentLength = http?.response?.header("Content-Length")?.toLongOrNull()
                    ?: previous?.takeIf { sameHost }?.contentLength,
                stage = stage,
                exceptionClass = error.javaClass.simpleName,
                message = ImageDiagnostics.sanitizeMessage(error.message),
                retryCount = previous?.takeIf { sameHost }?.retryCount ?: 0,
                elapsedMs = previous?.takeIf { sameHost }?.elapsedMs ?: 0L,
                success = false,
            )
        )
    }

    private fun categoryOf(request: ImageRequest): ImageCategory =
        request.tags.tag(ImageCategory::class.java) ?: ImageCategory.OTHER

    private fun hostOf(request: ImageRequest): String {
        val url = when (val data = request.data) {
            is String -> data
            is android.net.Uri -> data.toString()
            else -> null
        }
        return ImageDiagnostics.hostOf(url)
    }
}

internal fun formatDiagnosticsTime(epochMs: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(epochMs))

/** Plain-text, copyable diagnostic report. It never contains keys or tokens. */
fun TvdbDiagnosticsState.toReport(versionName: String): String = buildString {
    appendLine("Delfan Android TV — TVDB diagnostics")
    appendLine("appVersion=$versionName")
    appendLine("tvdbEnabled=$enabled")
    appendLine("authenticated=${authenticated?.let { if (it) "success" else "failure" } ?: "not_attempted"}")
    appendLine("authRequests=$authRequests authSuccesses=$authSuccesses authFailures=$authFailures")
    appendLine("searchRequests=$searchRequests searchSuccesses=$searchSuccesses searchFailures=$searchFailures")
    appendLine("extendedRequests=$extendedRequests extendedSuccesses=$extendedSuccesses extendedFailures=$extendedFailures")
    appendLine("titlesAttempted=$attemptedTitles titlesMatched=$matchedTitles titlesNoMatch=$failedTitles")
    appendLine("titlesWithPoster=$titlesWithPoster titlesWithBackdrop=$titlesWithBackdrop titlesWithLogo=$titlesWithLogo")
    appendLine("imagesFetched=$imageFetchSuccesses imageFetchFailures=$imageFetchFailures")
    appendLine("imagesDecoded=$imageDecodeSuccesses imageDecodeFailures=$imageDecodeFailures")
    appendLine("imagesShown=$imageLoadSuccesses imageDisplayFailures=$imageLoadFailures imageCancelled=$imageCancelled")
    appendLine("lastTvdbError=${lastTvdbError ?: "-"}")
    appendLine("lastCoilError=${lastImageError ?: "-"}")
    ImageDiagnostics.lastByCategory.value.values.forEach { diagnostic ->
        appendLine("image[${diagnostic.category.name}]=${diagnostic.summary()}")
    }
    appendLine("lastSuccessAt=${lastSuccessAt?.let { formatDiagnosticsTime(it) } ?: "-"}")
    appendLine("lastResult=${lastResult ?: "-"}")
}
