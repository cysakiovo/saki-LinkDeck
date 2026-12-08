// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.provider.mega.MegaLink
import com.saki.linkdeck.feature.files.provider.mega.MegaLinkParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MegaLinkParserTest {

    @Test
    fun newStyleFileLink() {
        val link = MegaLinkParser.parse("https://mega.nz/file/ABCDEFGH#abcdefghij")
        assertNotNull(link)
        assertEquals(MegaLink.Kind.FILE, link!!.kind)
        assertEquals("ABCDEFGH", link.handle)
        assertEquals("abcdefghij", link.keyBase64)
    }

    @Test
    fun newStyleFolderLink() {
        val link = MegaLinkParser.parse("https://mega.nz/folder/ABCDEFGH#abcdefghij")
        assertNotNull(link)
        assertEquals(MegaLink.Kind.FOLDER, link!!.kind)
        assertEquals("ABCDEFGH", link.handle)
    }

    @Test
    fun oldStyleLinks() {
        val file = MegaLinkParser.parse("https://mega.nz/#!ABCDEFGH!abcdefghij")
        assertNotNull(file)
        assertEquals(MegaLink.Kind.FILE, file!!.kind)
        assertEquals("ABCDEFGH", file.handle)
        assertEquals("abcdefghij", file.keyBase64)

        val folder = MegaLinkParser.parse("https://mega.nz/#F!ABCDEFGH!abcdefghij")
        assertNotNull(folder)
        assertEquals(MegaLink.Kind.FOLDER, folder!!.kind)
    }

    @Test
    fun coNzHostIsAccepted() {
        val link = MegaLinkParser.parse("https://mega.co.nz/file/ABCDEFGH#abcdefghij")
        assertNotNull(link)
        assertEquals(MegaLink.Kind.FILE, link!!.kind)
    }

    @Test
    fun normalizeKeepsFragmentAndAddsScheme() {
        val withScheme = MegaLinkParser.normalize("https://mega.nz/file/ABCDEFGH#abcdefghij")
        assertNotNull(withScheme)
        assertTrue(withScheme!!.startsWith("https://mega.nz/file/ABCDEFGH"))
        assertTrue(withScheme.endsWith("#abcdefghij"))

        val withoutScheme = MegaLinkParser.normalize("mega.nz/folder/ABCDEFGH#abcdefghij")
        assertNotNull(withoutScheme)
        assertTrue(withoutScheme!!.startsWith("https://mega.nz/folder/ABCDEFGH"))
        assertTrue(withoutScheme.endsWith("#abcdefghij"))
    }

    @Test
    fun normalizeDropsTrailingPunctuation() {
        val normalized = MegaLinkParser.normalize("mega.nz/file/ABCDEFGH#abcdefghij。")
        assertNotNull(normalized)
        assertFalse(normalized!!.contains("。"))
        assertTrue(normalized.endsWith("#abcdefghij"))
    }

    @Test
    fun nonMegaInputIsRejected() {
        assertNull(MegaLinkParser.parse("https://example.com/file/ABCDEFGH#abcdefghij"))
        assertNull(MegaLinkParser.parse("https://mega.nz/file/ABCDEFGH"))
        assertNull(MegaLinkParser.normalize("https://example.com/a"))
        assertFalse(MegaLinkParser.isMegaUrl("https://example.com/a"))
        assertTrue(MegaLinkParser.isMegaUrl("https://mega.nz/file/ABCDEFGH#abcdefghij"))
    }
}
