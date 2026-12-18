package com.delfan.tv.data.tvdb

import android.graphics.drawable.BitmapDrawable
import android.os.Looper
import coil.Coil
import coil.request.ImageRequest
import coil.request.ImageResult
import coil.request.SuccessResult
import com.delfan.tv.DelfanTvApplication
import com.delfan.tv.common.ArtworkSelection
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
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
 * Uses the real TVDB parser, applier, artwork selection and the app's Coil
 * image loader to fetch and decode selected TVDB backdrop, logo and cast image.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TvdbArtworkDecodeTest {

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

    private fun jpegResponse() = MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "image/jpeg")
        .setBody(Buffer().write(jpeg))

    private fun load(app: DelfanTvApplication, url: String): ImageResult {
        val latch = CountDownLatch(1)
        val result = AtomicReference<ImageResult?>()
        val request = ImageRequest.Builder(app)
            .data(url)
            .listener(
                onSuccess = { _, success -> result.set(success); latch.countDown() },
                onError = { _, error -> result.set(error); latch.countDown() },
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
    fun tvdbBackdropLogoAndCastImageFetchAndDecodeThroughAppLoader() {
        val bgUrl = server.url("/banners/v4/movie/113/backgrounds/bg.jpg").toString()
        val logoUrl = server.url("/banners/v4/movie/113/logos/logo.jpg").toString()
        val castUrl = server.url("/banners/v4/actor/282014/photo/leo.jpg").toString()

        // One response for each image request made by Coil.
        repeat(3) { server.enqueue(jpegResponse()) }

        val raw = """
            {"data":{
              "id":113,"name":"Inception","year":"2010",
              "characters":[
                {"personName":"Leonardo DiCaprio","name":"Cobb","peopleType":"Actor","isFeatured":true,"sort":1,"personImgURL":"$castUrl"}
              ],
              "artworks":[
                {"image":"$bgUrl","type":15,"language":null,"score":10,"width":1920,"height":1080,"includesText":false},
                {"image":"$logoUrl","type":25,"language":"eng","score":10,"width":800,"height":310,"includesText":true}
              ]
            }}
        """.trimIndent()
        val meta = TvdbParser.parseExtended(raw, MediaType.MOVIE)!!
        val applied = TvdbApplier.apply(
            MediaItem(
                id = "113",
                title = "Inception",
                originalTitle = "Inception",
                type = MediaType.MOVIE,
                year = 2010,
                posterUrl = "http://delfan.example/poster.jpg",
                delfanPosterUrl = "http://delfan.example/poster.jpg",
                isSample = false,
            ),
            meta,
        )

        val selected = listOf(
            ArtworkSelection.backdrop(applied).first(),
            ArtworkSelection.logo(applied).first(),
            applied.tvdbCast.first().imageUrl!!,
        )
        assertTrue(selected.contains(bgUrl))
        assertTrue(selected.contains(logoUrl))
        assertTrue(selected.contains(castUrl))

        val app = RuntimeEnvironment.getApplication() as DelfanTvApplication
        for (url in selected) {
            val result = load(app, url)
            assertTrue("Expected decoded TVDB image for $url, got $result", result is SuccessResult)
            val drawable = (result as SuccessResult).drawable
            assertTrue("Expected bitmap drawable for $url", drawable is BitmapDrawable)
            val bitmap = drawable as BitmapDrawable
            assertTrue("Decoded image has no pixels", bitmap.bitmap.width > 0 && bitmap.bitmap.height > 0)
        }
    }
}
