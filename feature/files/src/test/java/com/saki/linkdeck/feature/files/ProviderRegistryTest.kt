// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.provider.ProviderId
import com.saki.linkdeck.feature.files.provider.ProviderRegistry
import com.saki.linkdeck.feature.files.provider.model.DetectedLink
import com.saki.linkdeck.feature.files.provider.model.RemoteNode
import com.saki.linkdeck.feature.files.provider.model.ShareRef
import com.saki.linkdeck.feature.files.provider.result.ProviderResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderRegistryTest {
    private val registry = ProviderRegistry.default { throw UnsupportedOperationException("测试不发网络请求") }

    @Test
    fun registrationOrderIsFixed() {
        assertEquals(
            listOf("pan123", "baidu", "quark", "mega", "direct-http"),
            registry.all.map { it.id.value }
        )
    }

    @Test
    fun matchesPickTheRightProvider() {
        assertEquals("mega", registry.match("https://mega.nz/file/ABCDEFGH#abcdefghij")?.id?.value)
        assertEquals("mega", registry.match("https://mega.co.nz/#F!ABCDEFGH!abcdefghij")?.id?.value)
        assertEquals("pan123", registry.match("https://pan.123865.com/s/abc")?.id?.value)
        assertEquals("baidu", registry.match("https://pan.baidu.com/s/1abc")?.id?.value)
        assertEquals("quark", registry.match("https://pan.quark.cn/s/abc")?.id?.value)
        assertEquals("direct-http", registry.match("https://example.com/a.bin")?.id?.value)
        assertNull(registry.match("ftp://example.com/x"))
    }

    @Test
    fun plannedProvidersDeclareLoginOnly() {
        for (id in listOf("pan123", "baidu", "quark")) {
            val provider = registry.byId(id)
            assertTrue(id, provider != null)
            assertFalse(id, provider!!.capabilities.implemented)
            assertTrue(id, provider.capabilities.requiresLogin)
        }
    }

    @Test
    fun plannedProvidersReturnUnsupported() {
        runBlocking {
            val provider = registry.byId("quark")!!
            val link = DetectedLink(provider.id, "https://pan.quark.cn/s/abc", "https://pan.quark.cn/s/abc")
            val share = ShareRef(provider.id, "abc", null, "root", "quark")
            val node = RemoteNode("n1", "a.bin", false, 0L, 0L, "/a.bin")
            assertTrue(provider.parseShare(link) is ProviderResult.Unsupported)
            assertTrue(provider.listDir(share, null, null) is ProviderResult.Unsupported)
            assertTrue(provider.resolveDownload(share, node) is ProviderResult.Unsupported)
        }
    }

    @Test
    fun byIdAcceptsProviderIdAndValue() {
        assertEquals("mega", registry.byId(ProviderId.MEGA)?.id?.value)
        assertEquals("mega", registry.byId("mega")?.id?.value)
        assertNull(registry.byId("nope"))
    }
}
