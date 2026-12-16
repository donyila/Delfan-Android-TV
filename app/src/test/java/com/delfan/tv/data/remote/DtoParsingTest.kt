package com.delfan.tv.data.remote

import com.delfan.tv.domain.model.MediaType
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DtoParsingTest {

    @Test
    fun bootstrapParsesPersianMessageAndInfosJsonString() {
        val raw = """
            {
              "allow":"T",
              "protocol":"http://tahl",
              "dtile":"il",
              "sim":"ga",
              "chart":"raan.ir",
              "forse":"TF",
              "login":"F",
              "q1":"12",
              "q2":"34",
              "tx_size":"1",
              "night_mode":"61c6087f08b98289886c989e51e68495",
              "msg":"نام کاربری یا رمز ورود اشتباه می باشد!",
              "infos":"[{\"auth\":\"AUTH123\",\"login\":\"F\",\"tosal\":\"F\",\"stete_account\":\"غیرفعال\",\"name\":\"کاربر نمونه\",\"user_name\":\"\",\"token\":\"\"}]"
            }
        """.trimIndent()
        val dto = DtoParser.bootstrap(raw)
        assertTrue(dto.allow)
        assertFalse(dto.login)
        assertEquals("AUTH123", dto.auth)
        assertEquals("نام کاربری یا رمز ورود اشتباه می باشد!", dto.message)
        assertEquals("http://tahlilgaraan.ir", DelfanProtocol.buildBaseUrl(dto.protocol, dto.dtile, dto.sim, dto.chart, dto.forse, "http://bootstrap"))
        assertEquals(12, dto.q1)
        assertEquals(34, dto.q2)
        assertEquals(1, dto.txSize)
    }

    @Test
    fun bootstrapAcceptsInfosArrayAndMissingFields() {
        val raw = """{"allow":"T","infos":[{"auth":"A1","login":"T","name":"علی","tosal":"T"}],"q1":"47","q2":"47"}"""
        val dto = DtoParser.bootstrap(raw)
        assertTrue(dto.login)
        assertEquals("A1", dto.auth)
        assertEquals("علی", dto.displayName)
        assertTrue(dto.subscriptionActive)
        assertEquals(0, dto.txSize)
    }

    @Test
    fun loginInfoParsesPersianNameAndToken() {
        val raw = """{"infos":[{"login":"T","msg":"خوش آمدید","user_name":"09120000000","token":"tok","name":"کاربر دلفان","tosal":"T","stete_account":"فعال"}]}"""
        val info = DtoParser.loginInfo(raw)
        assertTrue(info.login == "T")
        assertEquals("09000000000".length, info.userName.length)
        assertEquals("tok", info.token)
        assertEquals("کاربر دلفان", info.displayName)
        assertTrue(info.subscriptionActive)
    }

    @Test
    fun apiErrorPreservesPersianServerMessage() {
        val err = DtoParser.apiError("""{"state_all":"F","msg":"نام کاربری یا رمز ورود اشتباه می باشد!"}""")
        assertFalse(err.stateAll)
        assertEquals("نام کاربری یا رمز ورود اشتباه می باشد!", err.message)
    }

    @Test
    fun mediaItemUsesVideosIdAndRemotePoster() {
        val obj = JSONObject(
            """{"id":"1","videos_id":"36970","title":"مارسوپیلامی","thumbnail_url":"http://img/thumb.jpg","year":"2025","imdb":"6.3","is_movie":"1"}"""
        )
        val item = DtoParser.mediaItem(obj)
        assertEquals("36970", item.id)
        assertEquals("مارسوپیلامی", item.title)
        assertEquals(2025, item.year)
        assertEquals(6.3, item.imdb!!, 0.001)
        assertEquals(MediaType.MOVIE, item.type)
        assertEquals("http://img/thumb.jpg", item.posterUrl)
        assertFalse(item.isSample)
    }

    @Test
    fun movieDetailParsesStreamLinksAndButtonMode() {
        val raw = movieDetailJson(statePlay = "F", btnOnline = "TFF", subtitle = "")
        val result = DtoParser.detail(raw)
        assertNotNull(result)
        val item = result!!.item
        assertEquals(MediaType.MOVIE, item.type)
        assertEquals("مارسوپیلامی", item.title)
        assertEquals(2, item.streams.size)
        assertFalse(item.statePlay)
        // Guest playback is allowed by the BtnPlayOnline flag even when StatePlay=F.
        assertTrue(item.streams[0].playAllowed)
        assertEquals("TFF", item.streams[0].playMode)
        assertEquals("http://play/link1", item.streams[0].url)
    }

    @Test
    fun movieDetailDeniesStreamWhenButtonModeDisabled() {
        val raw = movieDetailJson(statePlay = "F", btnOnline = "FFF", subtitle = "")
        val item = DtoParser.detail(raw)!!.item
        assertFalse(item.streams[0].playAllowed)
    }

    @Test
    fun movieDetailAllowsStreamOnlyWhenServerStatePlayIsTrue() {
        val raw = movieDetailJson(statePlay = "T", btnOnline = "TFF", subtitle = "http://sub/fa.srt")
        val item = DtoParser.detail(raw)!!.item
        assertTrue(item.statePlay)
        assertTrue(item.streams[0].playAllowed)
        assertEquals("http://sub/fa.srt", item.streams[0].subtitleUrl)
    }

    @Test
    fun seriesDetailParsesSessionsIntoEpisodes() {
        val raw = """
            {
              "state_all":"T","q1":"1","q2":"2","tx_size":"1",
              "detiles":[{
                "id":36670,"title":"عاشقان گنج","is_movie":"0","state_serie":"در حال پخش",
                "year":"2026","imdb_rating":"7.8","StatePlay":"T","StateDownload":"F",
                "poster_url":"http://img/p.jpg","thumbnail_url":"http://img/t.jpg",
                "download_link":[
                  {"session_title":"قسمت 1","links":[{"id":1,"name":"480p","link":"http://play/e1","end":"?x=1","BtnPlayOnline":"TFF","BtnDownloaderInner":"FTF"}]},
                  {"session_title":"قسمت 2","links":[{"id":2,"name":"720p","link":"http://play/e2","end":"?x=2","BtnPlayOnline":"TFF","BtnDownloaderInner":"FTF"}]}
                ]
              }],
              "comments":"[]","casts":"[]","related_movie":"[]"
            }
        """.trimIndent()
        val item = DtoParser.detail(raw)!!.item
        assertEquals(MediaType.SERIES, item.type)
        assertEquals(2, item.seasons.size)
        assertEquals(1, item.seasons[0].episodes.size)
        assertEquals("قسمت ۱", item.seasons[0].episodes[0].title)
        assertEquals("36670-s2-e1", item.seasons[1].episodes[0].id)
        assertTrue(item.seasons[1].episodes[0].streams[0].playAllowed)
    }

    @Test
    fun homeParsesVitrinArraysIncludingPersianTitles() {
        val raw = """
            {
              "state_all":"T","q1":"47","q2":"47","tx_size":"1",
              "NewMovie":[{"id":"36970","videos_id":"36970","title":"مارسوپیلامی","thumbnail_url":"http://img/1.jpg","year":"2025","imdb":"6.3"}],
              "NewSerie":[{"id":"36670","videos_id":"36670","title":"عاشقان گنج","thumbnail_url":"http://img/2.jpg","year":"2026","imdb":"7.8"}],
              "updated_serie":[{"id":"36670","videos_id":"36670","title":"عاشقان گنج","year":"2026","imdb":"7.8"}],
              "all":"[]","Nostalgy":"[]","vige":"[]","iran":"[]","nasnal":"[]"
            }
        """.trimIndent()
        val home = DtoParser.home(raw)
        assertTrue(home.hero.isNotEmpty())
        assertTrue(home.rows.any { it.id == "new-movies" })
        assertEquals("مارسوپیلامی", home.rows.first { it.id == "new-movies" }.items[0].title)
    }

    @Test
    fun jsonSupportHandlesMalformedAndMissingValuesSafely() {
        val obj = JSONObject("""{"all":"[{\"id\":\"1\",\"title\":\"فیلم\"}]","genre":"not json","nil":null}""")
        with(JsonSupport) {
            assertEquals(1, obj.array("all").length())
            assertEquals(0, obj.array("genre").length())
            assertEquals(0, obj.array("missing").length())
            assertEquals(null, obj.stringOrNull("nil"))
        }
    }

    @Test
    fun cleanDescriptionConvertsHtmlAndEntities() {
        val raw = "نام اصلی : Marsupilami<br>محصول : 2025<br />&nbsp;&amp; &quot;ok&quot; &#39;x&#39; &#65;"
        val cleaned = DtoParser.cleanDescription(raw)
        assertTrue(cleaned.contains("\n"))
        assertFalse(cleaned.contains("<br"))
        assertTrue(cleaned.contains("&"))
        assertTrue(cleaned.contains("\"ok\""))
        assertTrue(cleaned.contains("'x'"))
        assertTrue(cleaned.contains("A"))
    }

    private fun movieDetailJson(statePlay: String, btnOnline: String, subtitle: String): String = """
        {
          "state_all":"T","q1":"1","q2":"2","tx_size":"1",
          "detiles":[{
            "id":36970,"title":"مارسوپیلامی","is_movie":"1","StatePlay":"$statePlay","StateDownload":"T",
            "year":"2025","imdb_rating":"6.3","poster_url":"http://img/p.jpg","thumbnail_url":"http://img/t.jpg",
            "description":"نام اصلی : Marsupilami<br>محصول : 2025",
            "download_link":[
              {"id":73368,"name":"کیفیت 480 دوبله","link":"http://play/link1","end":"?&t=movie&i=73368&m=","subtitle":"$subtitle","video_size":"624 مگابایت","BtnPlayOnline":"$btnOnline","BtnDownloaderInner":"FTF"},
              {"id":73369,"name":"کیفیت 720 دوبله","link":"http://play/link2","end":"?&t=movie&i=73369&m=","subtitle":"","video_size":"1087 مگابایت","BtnPlayOnline":"$btnOnline","BtnDownloaderInner":"FTF"}
            ],
            "fav":"F"
          }],
          "comments":"[]","casts":"[]","related_movie":"[]"
        }
    """.trimIndent()
}
