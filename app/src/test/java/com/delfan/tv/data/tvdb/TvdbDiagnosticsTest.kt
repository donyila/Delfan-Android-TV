package com.delfan.tv.data.tvdb

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvdbDiagnosticsTest {

    @Test
    fun reportIncludesAllRequiredCountersAndNeverSecrets() {
        val state = TvdbDiagnosticsState(
            enabled = true,
            authenticated = true,
            authRequests = 1,
            authSuccesses = 1,
            searchRequests = 4,
            searchSuccesses = 4,
            extendedRequests = 3,
            extendedSuccesses = 3,
            attemptedTitles = 5,
            matchedTitles = 4,
            failedTitles = 1,
            titlesWithPoster = 4,
            titlesWithBackdrop = 3,
            titlesWithLogo = 2,
            imageFetchSuccesses = 10,
            imageFetchFailures = 1,
            imageDecodeSuccesses = 10,
            imageDecodeFailures = 0,
            imageLoadSuccesses = 10,
            imageLoadFailures = 1,
            imageCancelled = 2,
            lastTvdbError = "جست‌وجوی TVDB ناموفق بود (http_429).",
            lastImageError = "HttpException: HTTP 404",
            lastSuccessAt = 1_700_000_000_000L,
            lastResult = "تطبیق موفق: 100 ← TVDB 555",
        )

        val report = state.toReport("1.1.0")

        assertTrue(report.contains("tvdbEnabled=true"))
        assertTrue(report.contains("authenticated=success"))
        assertTrue(report.contains("titlesMatched=4"))
        assertTrue(report.contains("imagesFetched=10"))
        assertTrue(report.contains("imagesDecoded=10"))
        assertTrue(report.contains("lastTvdbError="))
        assertTrue(report.contains("http_429"))
        assertTrue(report.contains("lastCoilError=HttpException"))
        assertTrue(report.contains("lastSuccessAt="))
        assertFalse(report.contains("https://"))
        assertFalse(report.contains("apikey", ignoreCase = true))
        assertFalse(report.contains("bearer", ignoreCase = true))
    }

    @Test
    fun disabledReportShowsNotAttemptedState() {
        val report = TvdbDiagnosticsState(enabled = false).toReport("1.1.0")

        assertTrue(report.contains("tvdbEnabled=false"))
        assertTrue(report.contains("authenticated=not_attempted"))
        assertTrue(report.contains("lastSuccessAt=-"))
    }
}
