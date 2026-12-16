package com.delfan.tv.data.remote

import com.delfan.tv.data.remote.DtoParser.DetailResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DelfanRemoteStreamResolverTest {

    private fun detailJson(btnOnline: String, end: String = "?&t=movie&i=1&m="): String = """
        {
          "state_all":"T","q1":"1","q2":"2","tx_size":"1",
          "detiles":[{
            "id":1,"title":"تست","is_movie":"1","StatePlay":"F","StateDownload":"T",
            "year":"2025","imdb_rating":"7.0","poster_url":"http://img/p.jpg","thumbnail_url":"http://img/t.jpg",
            "description":"desc",
            "download_link":[
              {"id":1,"name":"480p","link":"http://play/link1","end":"$end","subtitle":"","video_size":"100","BtnPlayOnline":"$btnOnline","BtnDownloaderInner":"FTF"}
            ]
          }],
          "comments":"[]","casts":"[]","related_movie":"[]"
        }
    """.trimIndent()

    private fun resolverFor(btnOnline: String): DelfanRemoteStreamResolver {
        val detail = DtoParser.detail(detailJson(btnOnline))!!
        return DelfanRemoteStreamResolver { detail }
    }

    @Test
    fun guestMoviePlaybackResolvesDirectUrlForTFF() = runBlocking {
        val result = resolverFor("TFF").resolve("1", null)
        assertTrue(result.isSuccess)
        assertEquals("http://play/link1", (result.getOrNull() as com.delfan.tv.domain.repository.StreamSource.Remote).url)
    }

    @Test
    fun transformedModeAppendsEndAndSMpp() = runBlocking {
        for (mode in listOf("TFT", "TTT")) {
            val result = resolverFor(mode).resolve("1", null)
            assertTrue(result.isSuccess)
            val url = (result.getOrNull() as com.delfan.tv.domain.repository.StreamSource.Remote).url
            assertEquals("http://play/link1?&t=movie&i=1&m=&s=mpp", url)
        }
    }

    @Test
    fun deniedWhenButtonModeDisabled() = runBlocking {
        val result = resolverFor("FFF").resolve("1", null)
        assertTrue(result.isFailure)
    }

    @Test
    fun seriesEpisodePlaybackResolves() = runBlocking {
        val raw = """
            {
              "state_all":"T","q1":"1","q2":"2","tx_size":"1",
              "detiles":[{
                "id":2,"title":"سریال","is_movie":"0","state_serie":"در حال پخش","StatePlay":"F","StateDownload":"T",
                "year":"2026","imdb_rating":"8.0","poster_url":"http://img/p.jpg","thumbnail_url":"http://img/t.jpg",
                "download_link":[
                  {"session_title":"قسمت 1","links":[{"id":10,"name":"720p","link":"http://play/ep1","end":"?e=1","BtnPlayOnline":"TFF","BtnDownloaderInner":"FTF"}]}
                ]
              }],
              "comments":"[]","casts":"[]","related_movie":"[]"
            }
        """.trimIndent()
        val detail = DtoParser.detail(raw)!!
        val resolver = DelfanRemoteStreamResolver { detail }
        val episodeId = detail.item.seasons[0].episodes[0].id
        val result = resolver.resolve("2", episodeId)
        assertTrue(result.isSuccess)
        assertEquals("http://play/ep1", (result.getOrNull() as com.delfan.tv.domain.repository.StreamSource.Remote).url)
    }

    @Test
    fun twoQualityIdsResolveToDifferentUrls() = runBlocking {
        val raw = """
            {
              "state_all":"T","q1":"1","q2":"2","tx_size":"1",
              "detiles":[{
                "id":1,"title":"تست","is_movie":"1","StatePlay":"F","StateDownload":"T",
                "year":"2025","imdb_rating":"7.0","poster_url":"http://img/p.jpg","thumbnail_url":"http://img/t.jpg",
                "description":"desc",
                "download_link":[
                  {"id":1,"name":"480p","link":"http://play/q480","end":"","subtitle":"","video_size":"100","BtnPlayOnline":"TFF","BtnDownloaderInner":"FTF"},
                  {"id":2,"name":"720p","link":"http://play/q720","end":"","subtitle":"","video_size":"200","BtnPlayOnline":"TFF","BtnDownloaderInner":"FTF"}
                ]
              }],
              "comments":"[]","casts":"[]","related_movie":"[]"
            }
        """.trimIndent()
        val detail = DtoParser.detail(raw)!!
        val resolver = DelfanRemoteStreamResolver { detail }
        val r1 = resolver.resolve("1", null, "1")
        val r2 = resolver.resolve("1", null, "2")
        assertTrue(r1.isSuccess)
        assertTrue(r2.isSuccess)
        assertEquals("http://play/q480", (r1.getOrNull() as com.delfan.tv.domain.repository.StreamSource.Remote).url)
        assertEquals("http://play/q720", (r2.getOrNull() as com.delfan.tv.domain.repository.StreamSource.Remote).url)
    }
}