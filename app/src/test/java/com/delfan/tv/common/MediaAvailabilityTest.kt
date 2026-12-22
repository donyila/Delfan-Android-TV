package com.delfan.tv.common

import com.delfan.tv.data.remote.DtoParser
import com.delfan.tv.domain.model.MediaAvailability
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.repository.UiLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaAvailabilityTest {

    private fun detailJson(
        isMovie: Boolean,
        status: String? = null,
        subtitleUrl: String = "",
        series: Boolean = !isMovie,
    ): String {
        val statusField = status?.let { ",\"is_duble\":\"$it\"" } ?: ""
        val links = if (series) {
            """[{"session_title":"S1","links":[{"id":1,"name":"قسمت 1 - کیفیت : 720","link":"http://play/e1","end":"","subtitle":"$subtitleUrl","BtnPlayOnline":"TFF","BtnDownloaderInner":"FTF"}]}]"""
        } else {
            """[{"id":1,"name":"720p","link":"http://play/m1","end":"","subtitle":"$subtitleUrl","BtnPlayOnline":"TFF","BtnDownloaderInner":"FTF"}]"""
        }
        return """{"state_all":"T","detiles":[{"id":1,"title":"Title","is_movie":"${if (isMovie) "1" else "0"}","state_serie":"${if (series) "در حال پخش" else ""}","year":"2024","StatePlay":"T","StateDownload":"T","description":"","download_link":$links$statusField}],"comments":"[]","casts":"[]","related_movie":"[]"}"""
    }

    private fun parse(isMovie: Boolean, status: String?, subtitleUrl: String = "", series: Boolean = !isMovie): MediaAvailability {
        val item = DtoParser.detail(detailJson(isMovie, status, subtitleUrl, series))!!.item
        assertEquals(if (isMovie) MediaType.MOVIE else MediaType.SERIES, item.type)
        return item.availability
    }

    @Test
    fun movieAvailabilityMapsAllDelfanStatuses() {
        assertEquals(MediaAvailability.DUBBED, parse(true, "T"))
        assertEquals(MediaAvailability.SUBTITLED, parse(true, "F"))
        assertEquals(MediaAvailability.BOTH, parse(true, "A"))
        assertEquals(MediaAvailability.NONE, parse(true, "B"))
        assertEquals(MediaAvailability.NONE, parse(true, null))
        assertEquals(MediaAvailability.NONE, parse(true, ""))
        assertEquals(MediaAvailability.NONE, parse(true, "X"))

        assertTrue(parse(true, "T").hasDubbing)
        assertFalse(parse(true, "T").hasSubtitles)
        assertTrue(parse(true, "F").hasSubtitles)
        assertFalse(parse(true, "F").hasDubbing)
        assertTrue(parse(true, "A").hasDubbing)
        assertTrue(parse(true, "A").hasSubtitles)
        assertFalse(parse(true, "B").hasDubbing)
        assertFalse(parse(true, "B").hasSubtitles)
    }

    @Test
    fun seriesAvailabilityUsesSeriesStatusAndDoesNotOverclaimFromOneEpisode() {
        assertEquals(MediaAvailability.DUBBED, parse(false, "T"))
        assertEquals(MediaAvailability.SUBTITLED, parse(false, "F"))
        assertEquals(MediaAvailability.BOTH, parse(false, "A"))
        assertEquals(MediaAvailability.NONE, parse(false, "B"))
        assertEquals(MediaAvailability.NONE, parse(false, null))

        // One episode reports a subtitle URL, but the series status says B (neither).
        // The series indicator stays NONE: availability is not claimed for the whole series.
        val withEpisodeSubtitle = parse(false, "B", subtitleUrl = "http://sub/e1.srt")
        assertEquals(MediaAvailability.NONE, withEpisodeSubtitle)
    }

    @Test
    fun availabilityLabelsAreCorrectInPersianAndEnglish() {
        assertEquals("دوبله", mediaAvailabilityLabel(MediaAvailabilityFeature.DUBBED, UiLanguage.PERSIAN))
        assertEquals("زیرنویس", mediaAvailabilityLabel(MediaAvailabilityFeature.SUBTITLED, UiLanguage.PERSIAN))
        assertEquals("Dubbed", mediaAvailabilityLabel(MediaAvailabilityFeature.DUBBED, UiLanguage.ENGLISH))
        assertEquals("Subtitled", mediaAvailabilityLabel(MediaAvailabilityFeature.SUBTITLED, UiLanguage.ENGLISH))
    }
}
