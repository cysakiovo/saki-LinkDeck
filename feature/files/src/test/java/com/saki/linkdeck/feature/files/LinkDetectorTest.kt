// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.provider.ProviderRegistry
import com.saki.linkdeck.feature.files.provider.detect.LinkDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkDetectorTest {
    private val registry = ProviderRegistry.default { throw UnsupportedOperationException("测试不发网络请求") }

    @Test
    fun detectsMultipleLinksInTextOrder() {
        val text = "先看这个 https://mega.nz/file/ABCDEFGH#abcdefghij 再看 https://example.com/a.bin，好了"
        val links = LinkDetector.detect(text, registry)
        assertEquals(2, links.size)
        assertEquals("mega", links[0].providerId.value)
        assertTrue(links[0].normalizedUrl.startsWith("https://mega.nz/file/ABCDEFGH"))
        assertTrue(links[0].normalizedUrl.endsWith("#abcdefghij"))
        assertEquals("abcdefghij", links[0].decryptionKey)
        assertEquals("direct-http", links[1].providerId.value)
        assertEquals("https://example.com/a.bin", links[1].normalizedUrl)
        assertNull(links[1].decryptionKey)
        assertTrue(links[0].sourceOffset < links[1].sourceOffset)
    }

    @Test
    fun associatesPasscodeWithNearestLink() {
        val after = LinkDetector.detect("https://example.com/a.bin 提取码：wxyz", registry)
        assertEquals(1, after.size)
        assertEquals("wxyz", after[0].passcode)

        val before = LinkDetector.detect("提取码：wxyz https://example.com/a.bin", registry)
        assertEquals(1, before.size)
        assertEquals("wxyz", before[0].passcode)
    }

    @Test
    fun skipsNonHttpSchemeTokensAndDuplicates() {
        val text = "ftp://example.com/x https://example.com/a.bin https://example.com/a.bin 1.2.3.4"
        val links = LinkDetector.detect(text, registry)
        assertEquals(1, links.size)
        assertEquals("https://example.com/a.bin", links[0].normalizedUrl)
    }

    @Test
    fun oldStyleMegaLinkIsDetected() {
        val links = LinkDetector.detect("https://mega.nz/#F!ABCDEFGH!abcdefghij", registry)
        assertEquals(1, links.size)
        assertEquals("mega", links[0].providerId.value)
        assertEquals("abcdefghij", links[0].decryptionKey)
        assertTrue(links[0].normalizedUrl.contains("#F!ABCDEFGH!abcdefghij"))
    }

    @Test
    fun candidatesKeepRawTokensWithoutProviderMatching() {
        val text = "https://example.com/a.bin https://mega.nz/folder/ABCDEFGH#abcdefghij"
        val candidates = LinkDetector.candidates(text)
        assertEquals(2, candidates.size)
        for (candidate in candidates) {
            assertTrue(candidate, candidate.contains("://"))
        }
    }
}
