package com.delfan.tv.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DelfanProtocolTest {

    @Test
    fun baseUrlUsesConcatenationWhenForseIsTfOrTt() {
        assertEquals(
            "http://tahlilgaraan.ir",
            DelfanProtocol.buildBaseUrl("http://tahl", "il", "ga", "raan.ir", "TF", "http://bootstrap.example"),
        )
        assertEquals(
            "https://api.example.ir",
            DelfanProtocol.buildBaseUrl("https://api", ".example", ".ir", "", "TT", "http://bootstrap.example"),
        )
    }

    @Test
    fun baseUrlFallsBackToBootstrapHostWhenForseDisablesIt() {
        assertEquals(
            "http://bootstrap.example",
            DelfanProtocol.buildBaseUrl("http://tahl", "il", "ga", "raan.ir", "FF", "http://bootstrap.example/"),
        )
    }

    @Test
    fun apiUrlBuildsOriginalAppPathAndAction() {
        val url = DelfanProtocol.apiUrl("http://tahlilgaraan.ir/", "vp1.php", "detials", page = 2)
        assertTrue(url.startsWith("http://tahlilgaraan.ir/app-plus/vp1.php?"))
        assertFalse(url.contains("//app-plus"))
        assertTrue(url.contains("action=detials"))
        assertTrue(url.endsWith("&pageno=2"))
        assertTrue(url.contains("key="))
    }

    @Test
    fun apiUrlOmitsPageWhenNull() {
        val url = DelfanProtocol.apiUrl("http://x.ir", "users.php", "login")
        assertTrue(url.contains("action=login"))
        assertFalse(url.contains("pageno"))
    }

    @Test
    fun challengeHashMatchesKnownMd5Vectors() {
        assertEquals("0336dcbab05b9d5ad24f4333c7658a0e", DelfanProtocol.computeAn(47, 47))
        assertEquals("8d5e957f297893487bd98fa830fa6413", DelfanProtocol.computeAn(12, 34))
    }

    @Test
    fun signedBodyMatchesExtractedAlgorithm() {
        val body = DelfanProtocol.signBody(
            auth = "AUTH",
            random = 42,
            dateString = "Wed Dec 16 04:49:22 UTC 2026",
        )
        assertEquals(
            "cddc51c3c1705c24612b8b53e844d9ddAUTHfdaa94a151e2c5d474a290e8AUTHy87mdjsodonc215sfxd545fgsdb6f20ab65c30725c9a2c6f7b8c4671b",
            body,
        )
    }

    @Test
    fun fallbackBaseParserAcceptsOnlyHttpUrl() {
        assertEquals("http://new.example", DelfanProtocol.parseFallbackBase("  http://new.example/  \n"))
        assertNull(DelfanProtocol.parseFallbackBase(""))
        assertNull(DelfanProtocol.parseFallbackBase("\n"))
        assertNull(DelfanProtocol.parseFallbackBase("ftp://new.example"))
        assertNull(DelfanProtocol.parseFallbackBase("not a url"))
    }
}
