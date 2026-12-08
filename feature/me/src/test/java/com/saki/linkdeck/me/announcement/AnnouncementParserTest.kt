// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.announcement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnouncementParserTest {
    private val json = """{"schemaVersion":1,"updatedAt":"2026-12-08","announcements":[{"id":"a1","date":"2026-12-01","title":"t1","body":"b1","important":true,"minVersion":"1.0.0","url":"https://example.invalid/1"},{"id":"a2","date":"2026-12-09","title":"t2","body":"b2","maxVersion":"0.9.9"},{"id":"","date":"2026-12-09","title":"bad","body":"x"}]}"""

    @Test
    fun parseReadsAllFields() {
        val items = AnnouncementParser.parse(json)
        assertEquals(2, items?.size)
        val first = items!![0]
        assertEquals("a1", first.id)
        assertEquals("2026-12-01", first.date)
        assertEquals("t1", first.title)
        assertEquals("b1", first.body)
        assertTrue(first.important)
        assertEquals("1.0.0", first.minVersion)
        assertNull(first.maxVersion)
        assertEquals("https://example.invalid/1", first.url)
        val second = items[1]
        assertFalse(second.important)
        assertNull(second.minVersion)
        assertEquals("0.9.9", second.maxVersion)
        assertNull(second.url)
    }

    @Test
    fun parseRejectsUnknownSchemaAndBrokenJson() {
        assertNull(AnnouncementParser.parse("""{"schemaVersion":2,"announcements":[]}"""))
        assertNull(AnnouncementParser.parse("""{"announcements":[]}"""))
        assertNull(AnnouncementParser.parse("not json"))
    }

    @Test
    fun parseReturnsEmptyListForNoAnnouncements() {
        assertEquals(emptyList<Announcement>(), AnnouncementParser.parse("""{"schemaVersion":1,"announcements":[]}"""))
        assertEquals(emptyList<Announcement>(), AnnouncementParser.parse("""{"schemaVersion":1}"""))
    }

    @Test
    fun filterByVersionKeepsOnlyInRange() {
        val items = AnnouncementParser.parse(json)!!
        // a1 区间 [1.0.0, ∞)，a2 区间 (-∞, 0.9.9]，边界含等号，两段不重叠。
        val visible = AnnouncementParser.filterByVersion(items, "1.0.0")
        assertEquals(1, visible.size)
        assertEquals("a1", visible[0].id)
        val older = AnnouncementParser.filterByVersion(items, "0.9.0")
        assertEquals(1, older.size)
        assertEquals("a2", older[0].id)
        assertEquals(1, AnnouncementParser.filterByVersion(items, "0.9.9").size)
        assertEquals(1, AnnouncementParser.filterByVersion(items, "2.0.0").size)
    }

    @Test
    fun sortByDateDesc() {
        val items = AnnouncementParser.parse(json)!!
        val sorted = AnnouncementParser.sortByDateDesc(items)
        assertEquals("a2", sorted[0].id)
        assertEquals("a1", sorted[1].id)
    }
}
