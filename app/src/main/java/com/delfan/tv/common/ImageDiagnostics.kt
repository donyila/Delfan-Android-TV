package com.delfan.tv.common

import coil.request.ImageRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** Logical image category used for request tags and diagnostics. */
enum class ImageCategory {
    POSTER,
    BACKDROP,
    LOGO,
    CAST,
    EPISODE,
    OTHER,
}

/** Stage where an image request or decode failed. */
enum class ImageStage {
    DNS,
    CONNECT,
    TLS,
    HTTP,
    DECODE,
    RENDER,
    CANCEL,
    UNKNOWN,
}

/**
 * One sanitized image diagnostic record. It never stores a full URL, query
 * string, header value, API key or token.
 */
data class ImageDiagnostic(
    val category: ImageCategory = ImageCategory.OTHER,
    val host: String = "-",
    val statusCode: Int? = null,
    val finalHost: String? = null,
    val contentType: String? = null,
    val contentLength: Long? = null,
    val stage: ImageStage? = null,
    val exceptionClass: String? = null,
    val message: String? = null,
    val retryCount: Int = 0,
    val elapsedMs: Long = 0L,
    val success: Boolean = false,
    val width: Int? = null,
    val height: Int? = null,
) {
    fun summary(): String = buildString {
        append(category.name)
        append(" host=").append(host)
        append(" success=").append(success)
        stage?.let { append(" stage=").append(it.name) }
        statusCode?.let { append(" status=").append(it) }
        contentType?.let { append(" contentType=").append(it.substringBefore(';').trim().take(40)) }
        contentLength?.let { append(" bytes=").append(it) }
        exceptionClass?.let { append(" error=").append(it) }
        message?.takeIf { it.isNotBlank() }?.let { append(" message=").append(it) }
        append(" retries=").append(retryCount)
        append(" elapsedMs=").append(elapsedMs)
        width?.let { w -> height?.let { h -> append(" size=${w}x$h") } }
    }
}

/** Thread-safe, app-wide last image diagnostic per category. */
object ImageDiagnostics {
    private val _lastByCategory =
        MutableStateFlow<Map<ImageCategory, ImageDiagnostic>>(emptyMap())
    val lastByCategory: StateFlow<Map<ImageCategory, ImageDiagnostic>> =
        _lastByCategory.asStateFlow()

    @Synchronized
    fun record(diagnostic: ImageDiagnostic) {
        _lastByCategory.value = _lastByCategory.value + (diagnostic.category to diagnostic)
    }

    @Synchronized
    fun last(category: ImageCategory): ImageDiagnostic? = _lastByCategory.value[category]

    @Synchronized
    fun clear() {
        _lastByCategory.value = emptyMap()
    }

    /** Returns a hostname only. Path, query and credentials are discarded. */
    fun hostOf(url: String?): String {
        val value = url?.trim().orEmpty()
        if (value.isEmpty()) return "-"
        return runCatching {
            val uri = URI(value)
            uri.host?.lowercase()?.takeIf { it.isNotBlank() }
                ?: "-"
        }.getOrDefault("-")
    }

    /** Removes URLs, query-like tokens, UUIDs and long hex secrets from messages. */
    fun sanitizeMessage(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        var value = raw
            .replace(Regex("https?://\\S+"), "<url>")
            .replace(Regex("\\?[^\\s]+"), "?<redacted>")
            .replace(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F-]{27,}"), "<redacted>")
            .replace(Regex("[0-9a-fA-F]{24,}"), "<redacted>")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (value.length > 160) value = value.take(160)
        return value.ifBlank { null }
    }

    /** True for coroutine or OkHttp cancellation, including wrapped causes. */
    fun isCancellation(error: Throwable): Boolean {
        var cause: Throwable? = error
        val seen = HashSet<Throwable>()
        while (cause != null && seen.add(cause)) {
            if (cause is kotlinx.coroutines.CancellationException) return true
            val message = cause.message?.lowercase().orEmpty()
            if (message.contains("canceled") || message.contains("cancelled")) return true
            cause = cause.cause
        }
        return false
    }

    /** Classifies a network exception by walking its cause chain. */
    fun classify(error: Throwable): ImageStage {
        if (isCancellation(error)) return ImageStage.CANCEL
        var cause: Throwable? = error
        val seen = HashSet<Throwable>()
        while (cause != null && seen.add(cause)) {
            when (cause) {
                is SSLException -> return ImageStage.TLS
                is UnknownHostException -> return ImageStage.DNS
                is ConnectException,
                is NoRouteToHostException,
                is SocketTimeoutException -> return ImageStage.CONNECT
            }
            cause = cause.cause
        }
        return if (error is IOException) ImageStage.HTTP else ImageStage.UNKNOWN
    }
}

/** Tags an ImageRequest with its logical category for shared diagnostics. */
fun ImageRequest.Builder.imageCategory(category: ImageCategory): ImageRequest.Builder =
    tag(ImageCategory::class.java, category)
