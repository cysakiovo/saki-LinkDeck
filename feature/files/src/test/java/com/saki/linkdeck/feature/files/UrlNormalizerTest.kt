// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.provider.detect.UrlNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlNormalizerTest {
    private val data = TestFixtures.obj("fixtures/direct/url-normalize.json")

    @Test
    fun normalizeFollowsFixture() {
        val cases = TestFixtures.items(data, "cases")
        assertEquals(13, cases.size)
        for (case in cases) {
            val name = case.str("name")
            val actual = UrlNormalizer.normalizeHttp(case.str("input"))
            val accepted = actual != null
            assertEquals(name + ": accepted", case.bool("expectAccepted"), accepted)
            if (case.bool("expectAccepted")) {
                assertEquals(name + ": normalized", case.str("expectNormalized"), actual)
            } else {
                assertNull(name, actual)
            }
        }
    }

    @Test
    fun hostMatchesIncludesSubdomainsOnly() {
        assertTrue(UrlNormalizer.hostMatches("https://pan.123865.com/s/abc", listOf("123865.com")))
        assertTrue(UrlNormalizer.hostMatches("https://123865.com/s/abc", listOf("123865.com")))
        assertFalse(UrlNormalizer.hostMatches("https://evil-123865.com/s/abc", listOf("123865.com")))
        assertFalse(UrlNormalizer.hostMatches("https://example.com/a", listOf("123865.com")))
    }

    @Test
    fun privateHostsAreRejected() {
        val hosts = listOf(
            "localhost", "printer.localhost", "foo.local", "foo.internal",
            "127.0.0.1", "10.0.0.5", "192.168.1.10", "169.254.1.1", "100.64.0.1",
            "[::1]", "::1", "0:0:0:0:0:0:0:1", "fd00::1"
        )
        for (host in hosts) {
            assertTrue(host, UrlNormalizer.isPrivateHost(host))
        }
        assertFalse(UrlNormalizer.isPrivateHost("example.com"))
        assertFalse(UrlNormalizer.isPrivateHost("8.8.8.8"))
    }

    @Test
    fun looksLikeLinkRules() {
        assertTrue(UrlNormalizer.looksLikeLink("https://example.com/a.bin"))
        assertTrue(UrlNormalizer.looksLikeLink("mega.nz/file/ABC"))
        assertTrue(UrlNormalizer.looksLikeLink("localhost"))
        assertFalse(UrlNormalizer.looksLikeLink("ftp://example.com/x"))
        assertFalse(UrlNormalizer.looksLikeLink("1.2.3.4"))
        assertFalse(UrlNormalizer.looksLikeLink(""))
    }

    @Test
    fun schemeAndHostExtraction() {
        assertEquals("https", UrlNormalizer.schemeOf("https://example.com/a"))
        assertEquals("ftp", UrlNormalizer.schemeOf("ftp://example.com/a"))
        assertNull(UrlNormalizer.schemeOf("example.com/a"))
        assertEquals("example.com", UrlNormalizer.hostOf("https://user:pw@example.com:8443/a?b=1#c"))
        assertNull(UrlNormalizer.hostOf(""))
    }
}
