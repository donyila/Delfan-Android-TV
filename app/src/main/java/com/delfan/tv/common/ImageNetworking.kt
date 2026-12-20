package com.delfan.tv.common

import android.content.Context
import coil.EventListener
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit

/**
 * Shared networking and ImageLoader policy for posters, backdrops, logos,
 * episode stills and cast photos.
 */
object ImageNetworking {
    const val MAX_RETRIES = 2
    const val CONNECT_TIMEOUT_SECONDS = 15L
    const val READ_TIMEOUT_SECONDS = 30L
    const val USER_AGENT = "DelfanTV/1.3.7 (Android)"
    private const val DISK_CACHE_BYTES = 150L * 1024 * 1024

    fun httpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .addInterceptor(ImageDiagnosticsInterceptor())
        .build()

    /**
     * Builds one shared ImageLoader. Hardware bitmaps are disabled because
     * some Android 13 TV/projector GPU drivers (notably Allwinner gralloc)
     * reject every hardware-bitmap allocation, causing all Coil images to fail
     * even when the network request succeeds.
     */
    fun imageLoader(
        context: Context,
        http: OkHttpClient,
        eventListener: EventListener? = null,
    ): ImageLoader {
        val imageCacheDir = context.cacheDir.resolve("image_cache")
        imageCacheDir.mkdirs()
        val diskCache = DiskCache.Builder()
            .directory(imageCacheDir)
            .maxSizeBytes(DISK_CACHE_BYTES)
            .build()
        val builder = ImageLoader.Builder(context)
            .okHttpClient(http)
            .allowHardware(false)
            .allowRgb565(false)
            .diskCache(diskCache)
            .memoryCache {
                MemoryCache.Builder(context)
                    .maxSizePercent(0.20)
                    .build()
            }
        if (eventListener != null) builder.eventListener(eventListener)
        return builder.build()
    }
}

/**
 * Application-level interceptor for image requests.
 *
 * - Adds a stable app User-Agent and Accept header.
 * - Follows redirects through OkHttp (already enabled on the client).
 * - Retries transient I/O, 429 and 5xx failures at most [ImageNetworking.MAX_RETRIES] times.
 * - Never retries TLS trust failures.
 * - Records sanitized host/status/content-type/size/stage/retry diagnostics.
 */
class ImageDiagnosticsInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val category = original.tag(ImageCategory::class.java) ?: ImageCategory.OTHER
        val host = ImageDiagnostics.hostOf(original.url.toString())
        val startedAt = System.nanoTime()
        var retries = 0

        while (true) {
            val request = original.newBuilder()
                .header("User-Agent", ImageNetworking.USER_AGENT)
                .header("Accept", "image/*,*/*;q=0.8")
                .build()
            try {
                val response = chain.proceed(request)
                val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
                val contentType = response.header("Content-Type")
                val contentLength = response.header("Content-Length")?.toLongOrNull()
                    ?: response.body?.contentLength()?.takeIf { it >= 0L }
                val finalHost = response.request.url.host.lowercase()

                if (response.isSuccessful) {
                    ImageDiagnostics.record(
                        ImageDiagnostic(
                            category = category,
                            host = host,
                            statusCode = response.code,
                            finalHost = finalHost,
                            contentType = contentType,
                            contentLength = contentLength,
                            retryCount = retries,
                            elapsedMs = elapsedMs,
                            success = true,
                        )
                    )
                    return response
                }

                val retryable = response.code == 429 || response.code in 500..599
                if (retryable && retries < ImageNetworking.MAX_RETRIES) {
                    response.close()
                    retries++
                    backoff(retries)
                    continue
                }

                ImageDiagnostics.record(
                    ImageDiagnostic(
                        category = category,
                        host = host,
                        statusCode = response.code,
                        finalHost = finalHost,
                        contentType = contentType,
                        contentLength = contentLength,
                        stage = ImageStage.HTTP,
                        message = "HTTP ${response.code}",
                        retryCount = retries,
                        elapsedMs = elapsedMs,
                        success = false,
                    )
                )
                return response
            } catch (error: IOException) {
                val cancelled = chain.call().isCanceled() ||
                    error.message?.contains("Canceled", ignoreCase = true) == true
                val stage = if (cancelled) ImageStage.CANCEL else ImageDiagnostics.classify(error)
                val retryable = stage != ImageStage.TLS &&
                    stage != ImageStage.CANCEL &&
                    retries < ImageNetworking.MAX_RETRIES
                if (retryable) {
                    retries++
                    backoff(retries)
                    continue
                }
                val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
                ImageDiagnostics.record(
                    ImageDiagnostic(
                        category = category,
                        host = host,
                        stage = stage,
                        exceptionClass = error.javaClass.simpleName,
                        message = ImageDiagnostics.sanitizeMessage(error.message),
                        retryCount = retries,
                        elapsedMs = elapsedMs,
                        success = false,
                    )
                )
                throw error
            }
        }
    }

    private fun backoff(retry: Int) {
        if (Thread.currentThread().isInterrupted) {
            throw InterruptedIOException("Image retry interrupted")
        }
        Thread.sleep(200L * retry)
    }
}
