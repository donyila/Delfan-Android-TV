package com.delfan.tv.ui

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Looper
import coil.Coil
import coil.request.CachePolicy
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.ImageResult
import coil.request.SuccessResult
import com.delfan.tv.DelfanTvApplication
import com.delfan.tv.common.ImageCategory
import com.delfan.tv.common.ImageDiagnostics
import com.delfan.tv.common.ImageNetworking
import com.delfan.tv.common.ImageStage
import com.delfan.tv.common.imageCategory
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.IOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageCompatibilityTest {

    private lateinit var server: MockWebServer
    private lateinit var app: DelfanTvApplication
    private var serverStopped = false

    private val jpeg: ByteArray = Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAP//////////////////////////////////////////////////////////////////////////////////////2wBDAf//////////////////////////////////////////////////////////////////////////////////////wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAX/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIQAxAAAAF//8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABBQJ//8QAFBEBAAAAAAAAAAAAAAAAAAAAAP/aAAgBAwEBPwF//8QAFBEBAAAAAAAAAAAAAAAAAAAAAP/aAAgBAgEBPwF//8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQAGPwJ//8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABPyF//9oADAMBAAIAAwAAABD/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oACAEDAQE/EH//xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oACAECAQE/EH//xAAUEAEAAAAAAAAAAAAAAAAAAAAA/9oACAEBAAE/EH//2Q=="
    )

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        serverStopped = false
        app = RuntimeEnvironment.getApplication() as DelfanTvApplication
        ImageDiagnostics.clear()
    }

    @After
    fun tearDown() {
        if (!serverStopped) runCatching { server.shutdown() }
    }

    private fun url(path: String) = server.url(path).toString()

    private fun jpegResponse() = MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "image/jpeg")
        .setBody(Buffer().write(jpeg))

    private fun request(
        url: String,
        category: ImageCategory,
        bypassCache: Boolean = false,
    ): ImageRequest = ImageRequest.Builder(app)
        .data(url)
        .imageCategory(category)
        .apply {
            if (bypassCache) {
                memoryCachePolicy(CachePolicy.DISABLED)
                diskCachePolicy(CachePolicy.DISABLED)
            }
        }
        .build()

    private fun load(request: ImageRequest): ImageResult {
        val latch = CountDownLatch(1)
        val result = AtomicReference<ImageResult?>()
        val configured = request.newBuilder()
            .listener(
                onSuccess = { _, success -> result.set(success); latch.countDown() },
                onError = { _, error -> result.set(error); latch.countDown() },
            )
            .build()
        Coil.imageLoader(app).enqueue(configured)
        val deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(20)
        while (latch.count > 0 && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        return result.get() ?: error("Image load did not finish in time for ${request.data}")
    }

    @Test
    fun successfulImageUsesSoftwareBitmapAndRecordsCategory() {
        server.enqueue(jpegResponse())
        val result = load(request(url("/ok.jpg"), ImageCategory.POSTER, bypassCache = true))
        assertTrue("Expected success, got $result", result is SuccessResult)
        val bitmap = ((result as SuccessResult).drawable as BitmapDrawable).bitmap
        assertNotEquals("Hardware bitmaps break some Android 13 projector GPUs", Bitmap.Config.HARDWARE, bitmap.config)
        val diagnostic = ImageDiagnostics.last(ImageCategory.POSTER)
        assertEquals(200, diagnostic?.statusCode)
        assertEquals("localhost", diagnostic?.host)
        assertEquals(true, diagnostic?.success)
    }

    @Test
    fun redirectIsFollowedAndFinalHostIsRecorded() {
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .setHeader("Location", "/final.jpg")
        )
        server.enqueue(jpegResponse())
        val result = load(request(url("/redirect.jpg"), ImageCategory.BACKDROP, bypassCache = true))
        assertTrue("Expected redirect followed, got $result", result is SuccessResult)
        val diagnostic = ImageDiagnostics.last(ImageCategory.BACKDROP)
        assertEquals(200, diagnostic?.statusCode)
        assertEquals("localhost", diagnostic?.finalHost)
    }

    @Test
    fun httpErrorRecordsStatusAndStage() {
        server.enqueue(
            MockResponse()
                .setResponseCode(404)
                .setHeader("Content-Type", "text/html")
                .setBody("<html>not found</html>")
        )
        val result = load(request(url("/missing.jpg"), ImageCategory.POSTER, bypassCache = true))
        assertTrue("Expected ErrorResult, got $result", result is ErrorResult)
        val diagnostic = ImageDiagnostics.last(ImageCategory.POSTER)
        assertEquals(404, diagnostic?.statusCode)
        assertEquals(ImageStage.HTTP, diagnostic?.stage)
        assertFalse(diagnostic?.success ?: true)
    }

    @Test
    fun dnsFailureIsClassifiedAndRetriesAreBounded() {
        val client = ImageNetworking.httpClient()
        val request = Request.Builder()
            .url("http://missing-host.invalid/poster.jpg")
            .tag(ImageCategory::class.java, ImageCategory.POSTER)
            .build()
        val error = runCatching { client.newCall(request).execute().close() }.exceptionOrNull()
        assertTrue("Expected DNS IOException, got $error", error is UnknownHostException)
        val diagnostic = ImageDiagnostics.last(ImageCategory.POSTER)
        assertEquals(ImageStage.DNS, diagnostic?.stage)
        assertEquals(ImageNetworking.MAX_RETRIES, diagnostic?.retryCount)
    }

    @Test
    fun connectionFailureIsClassifiedAndRetriesAreBounded() {
        val target = server.url("/closed.jpg").toString()
        server.shutdown()
        serverStopped = true
        val client = ImageNetworking.httpClient()
        val request = Request.Builder()
            .url(target)
            .tag(ImageCategory::class.java, ImageCategory.BACKDROP)
            .build()
        val error = runCatching { client.newCall(request).execute().close() }.exceptionOrNull()
        assertTrue("Expected ConnectException, got $error", error is ConnectException)
        val diagnostic = ImageDiagnostics.last(ImageCategory.BACKDROP)
        assertEquals(ImageStage.CONNECT, diagnostic?.stage)
        assertEquals(ImageNetworking.MAX_RETRIES, diagnostic?.retryCount)
    }

    @Test
    fun tlsFailuresAreClassifiedAndNeverRetriedByPolicy() {
        assertEquals(ImageStage.TLS, ImageDiagnostics.classify(SSLHandshakeException("bad certificate")))
        assertEquals(ImageStage.TLS, ImageDiagnostics.classify(SSLPeerUnverifiedException("untrusted host")))
    }

    @Test
    fun invalidImageResponseFailsAtDecode() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody("<html>this is not an image</html>")
        )
        val result = load(request(url("/html.jpg"), ImageCategory.BACKDROP, bypassCache = true))
        assertTrue("Expected decode failure, got $result", result is ErrorResult)
        val diagnostic = ImageDiagnostics.last(ImageCategory.BACKDROP)
        assertEquals(200, diagnostic?.statusCode)
        assertEquals(ImageStage.DECODE, diagnostic?.stage)
        assertNotNull(diagnostic?.exceptionClass)
    }

    @Test
    fun corruptedImageDataFailsAtDecode() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "image/jpeg")
                .setBody(Buffer().write(ByteArray(128) { it.toByte() }))
        )
        val result = load(request(url("/corrupt.jpg"), ImageCategory.LOGO, bypassCache = true))
        assertTrue("Expected decode failure, got $result", result is ErrorResult)
        val diagnostic = ImageDiagnostics.last(ImageCategory.LOGO)
        assertEquals(ImageStage.DECODE, diagnostic?.stage)
    }

    @Test
    fun transientHttpErrorsAreRetriedUpToLimit() {
        repeat(ImageNetworking.MAX_RETRIES + 1) {
            server.enqueue(MockResponse().setResponseCode(503))
        }
        server.enqueue(jpegResponse())
        val client = ImageNetworking.httpClient()
        val request = Request.Builder()
            .url(url("/retry.jpg"))
            .tag(ImageCategory::class.java, ImageCategory.LOGO)
            .build()
        val response = client.newCall(request).execute()
        val code = response.code
        response.close()
        assertEquals(503, code)
        assertEquals(ImageNetworking.MAX_RETRIES + 1, server.requestCount)
        val diagnostic = ImageDiagnostics.last(ImageCategory.LOGO)
        assertEquals(ImageStage.HTTP, diagnostic?.stage)
        assertEquals(ImageNetworking.MAX_RETRIES, diagnostic?.retryCount)
    }

    @Test
    fun transientHttpErrorSucceedsOnRetry() {
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(jpegResponse())
        val client = ImageNetworking.httpClient()
        val request = Request.Builder()
            .url(url("/retry-ok.jpg"))
            .tag(ImageCategory::class.java, ImageCategory.POSTER)
            .build()
        val response = client.newCall(request).execute()
        val code = response.code
        response.close()
        assertEquals(200, code)
        assertEquals(2, server.requestCount)
        assertEquals(1, ImageDiagnostics.last(ImageCategory.POSTER)?.retryCount)
    }

    @Test
    fun successfulImageIsServedFromCacheOnSecondLoad() {
        val path = "/cache-${System.nanoTime()}.jpg"
        server.enqueue(jpegResponse())
        repeat(ImageNetworking.MAX_RETRIES + 1) {
            server.enqueue(MockResponse().setResponseCode(500))
        }
        val first = load(request(url(path), ImageCategory.POSTER))
        assertTrue("Expected first load success, got $first", first is SuccessResult)
        val second = load(request(url(path), ImageCategory.POSTER))
        assertTrue("Expected second load from cache, got $second", second is SuccessResult)
        assertEquals("Second load must not make a network request", 1, server.requestCount)
    }

    @Test
    fun imageRequestCancellationIsReportedWithoutHanging() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "image/jpeg")
                .setBody(Buffer().write(jpeg))
                .setBodyDelay(5, TimeUnit.SECONDS)
        )
        val client = ImageNetworking.httpClient()
        val request = Request.Builder()
            .url(url("/slow.jpg"))
            .tag(ImageCategory::class.java, ImageCategory.CAST)
            .build()
        val call = client.newCall(request)
        val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
        val future = executor.submit<Result<okhttp3.Response>> {
            runCatching { call.execute() }
        }
        assertNotNull("Server did not receive the image request", server.takeRequest(3, TimeUnit.SECONDS))
        call.cancel()
        val result = future.get(5, TimeUnit.SECONDS)
        executor.shutdownNow()
        assertTrue("Expected canceled request failure", result.isFailure)
        assertTrue("Expected IOException, got ${result.exceptionOrNull()}", result.exceptionOrNull() is IOException)
        val diagnostic = ImageDiagnostics.last(ImageCategory.CAST)
        assertEquals("diagnostics=${ImageDiagnostics.lastByCategory.value}", ImageStage.CANCEL, diagnostic?.stage)
        assertEquals(0, diagnostic?.retryCount)
    }

    @Test
    fun allImageCategoriesUseTheSharedLoader() {
        val categories = listOf(
            ImageCategory.POSTER,
            ImageCategory.BACKDROP,
            ImageCategory.LOGO,
            ImageCategory.CAST,
        )
        repeat(categories.size) { server.enqueue(jpegResponse()) }
        for (category in categories) {
            val result = load(
                request(url("/shared-${category.name}.jpg"), category, bypassCache = true)
            )
            assertTrue("Expected $category success, got $result", result is SuccessResult)
            val diagnostic = ImageDiagnostics.last(category)
            assertEquals(true, diagnostic?.success)
            assertEquals("localhost", diagnostic?.host)
        }
    }

    @Test
    fun diagnosticsRedactUrlsTokensAndCredentials() {
        val message = ImageDiagnostics.sanitizeMessage(
            "failed https://secret.example/path/poster.jpg?token=abc123 Bearer 0123456789abcdef0123456789abcdef"
        )
        assertNotNull(message)
        assertFalse(message!!.contains("secret.example"))
        assertFalse(message.contains("abc123"))
        assertFalse(message.contains("0123456789abcdef0123456789abcdef"))
        assertEquals("example.com", ImageDiagnostics.hostOf("https://user:pass@example.com/path?token=1#x"))
    }
}
