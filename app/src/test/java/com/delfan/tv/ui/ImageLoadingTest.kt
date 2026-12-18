package com.delfan.tv.ui

import android.graphics.drawable.BitmapDrawable
import android.os.Looper
import coil.Coil
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.ImageResult
import coil.request.SuccessResult
import com.delfan.tv.DelfanTvApplication
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Exercises the real app Coil ImageLoader, real OkHttp fetch, redirect
 * following, JPEG decode and HTTP error handling against a local server.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageLoadingTest {

    private lateinit var server: MockWebServer

    private val jpeg: ByteArray = Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAP//////////////////////////////////////////////////////////////////////////////////////2wBDAf//////////////////////////////////////////////////////////////////////////////////////wAARCAABAAEDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAX/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIQAxAAAAF//8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABBQJ//8QAFBEBAAAAAAAAAAAAAAAAAAAAAP/aAAgBAwEBPwF//8QAFBEBAAAAAAAAAAAAAAAAAAAAAP/aAAgBAgEBPwF//8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQAGPwJ//8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABPyF//9oADAMBAAIAAwAAABD/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oACAEDAQE/EH//xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oACAECAQE/EH//xAAUEAEAAAAAAAAAAAAAAAAAAAAA/9oACAEBAAE/EH//2Q=="
    )

    @Before
    fun startServer() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun stopServer() {
        server.shutdown()
    }

    private fun url(path: String) = server.url(path).toString()

    private fun jpegResponse() = MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "image/jpeg")
        .setBody(Buffer().write(jpeg))

    private fun app(): DelfanTvApplication =
        RuntimeEnvironment.getApplication() as DelfanTvApplication

    private fun load(app: DelfanTvApplication, url: String): ImageResult {
        val latch = CountDownLatch(1)
        val result = AtomicReference<ImageResult?>()
        val request = ImageRequest.Builder(app)
            .data(url)
            .listener(
                onSuccess = { _, success ->
                    result.set(success)
                    latch.countDown()
                },
                onError = { _, error ->
                    result.set(error)
                    latch.countDown()
                },
            )
            .build()
        Coil.imageLoader(app).enqueue(request)
        val deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(20)
        while (latch.count > 0 && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        return result.get() ?: error("Image load did not finish in time for $url")
    }

    @Test
    fun appImageLoaderFetchesAndDecodesJpeg() {
        server.enqueue(jpegResponse())
        val app = app()
        val result = load(app, url("/image.jpg"))
        assertTrue("Expected success, got $result", result is SuccessResult)
        val drawable = (result as SuccessResult).drawable
        assertTrue("Expected decoded bitmap drawable", drawable is BitmapDrawable)
        val bitmap = drawable as BitmapDrawable
        assertTrue("Expected decoded width", bitmap.bitmap.width > 0)
        assertTrue("Expected decoded height", bitmap.bitmap.height > 0)
    }

    @Test
    fun appImageLoaderFollowsRedirectAndDecodesJpeg() {
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .setHeader("Location", "/image.jpg")
        )
        server.enqueue(jpegResponse())
        val app = app()
        val result = load(app, url("/redirect"))
        assertTrue("Expected redirect followed, got $result", result is SuccessResult)
        assertTrue((result as SuccessResult).drawable is BitmapDrawable)
    }

    @Test
    fun appImageLoaderReportsHttpErrorInsteadOfShowingBrokenImage() {
        server.enqueue(
            MockResponse()
                .setResponseCode(404)
                .setHeader("Content-Type", "text/html")
                .setBody("<html>not found</html>")
        )
        val app = app()
        val result = load(app, url("/missing"))
        assertTrue("Expected ErrorResult, got $result", result is ErrorResult)
    }
}
