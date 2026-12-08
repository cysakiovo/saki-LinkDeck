// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.provider.ProviderId
import com.saki.linkdeck.feature.files.provider.mega.MegaApiClient
import com.saki.linkdeck.feature.files.provider.mega.MegaProvider
import com.saki.linkdeck.feature.files.provider.model.ChecksumKind
import com.saki.linkdeck.feature.files.provider.model.DetectedLink
import com.saki.linkdeck.feature.files.provider.model.ShareRef
import com.saki.linkdeck.feature.files.provider.result.ProviderResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MegaProviderTest {

    private fun provider() = MegaProvider(MegaApiClient { throw UnsupportedOperationException("测试不发网络请求") })

    private fun link(provider: MegaProvider, url: String): DetectedLink =
        DetectedLink(provider.id, url, provider.normalize(url)!!, decryptionKey = provider.extractKey(url))

    @Test
    fun capabilitiesDeclareAnonymousFolderSupport() {
        val capabilities = provider().capabilities
        assertTrue(capabilities.implemented)
        assertFalse(capabilities.requiresLogin)
        assertTrue(capabilities.anonymousListDir)
        assertTrue(capabilities.supportsFolder)
        assertTrue(capabilities.supportsRange)
        assertEquals(ChecksumKind.MEGA_MAC, capabilities.checksumKind)
        assertEquals(4, capabilities.maxConnections)
    }

    @Test
    fun parseShareNeverTouchesNetwork() {
        runBlocking {
            val p = provider()
            val share = (p.parseShare(link(p, "https://mega.nz/file/ABCDEFGH#abcdefghij")) as? ProviderResult.Success<*>)
                ?.value as? ShareRef
            assertNotNull(share)
            assertEquals(ProviderId.MEGA, share!!.providerId)
            assertEquals("file", share.providerMeta["kind"])
            assertEquals("ABCDEFGH", share.providerMeta["handle"])
            assertEquals("abcdefghij", share.providerMeta["key"])
        }
    }

    @Test
    fun folderLinkKeepsFolderKind() {
        runBlocking {
            val p = provider()
            val share = (p.parseShare(link(p, "https://mega.nz/folder/ABCDEFGH#abcdefghij")) as? ProviderResult.Success<*>)
                ?.value as? ShareRef
            assertNotNull(share)
            assertEquals("folder", share!!.providerMeta["kind"])
        }
    }

    @Test
    fun brokenLinkFailsPermanently() {
        runBlocking {
            val p = provider()
            val bad = DetectedLink(p.id, "https://mega.nz/file/ABCDEFGH", "https://mega.nz/file/ABCDEFGH")
            val failure = p.parseShare(bad) as? ProviderResult.Failure
            assertNotNull(failure)
            assertEquals("MEGA_BAD_LINK", failure!!.code)
            assertFalse(failure.retryable)
        }
    }

    @Test
    fun matchesNormalizeAndExtractKey() {
        val p = provider()
        assertTrue(p.matches("https://mega.nz/file/ABCDEFGH#abcdefghij"))
        assertTrue(p.matches("mega.nz/folder/ABCDEFGH#abcdefghij"))
        assertFalse(p.matches("https://example.com/a"))
        assertEquals("abcdefghij", p.extractKey("https://mega.nz/file/ABCDEFGH#abcdefghij"))
        assertNull(p.extractKey("https://example.com/a"))
    }
}
