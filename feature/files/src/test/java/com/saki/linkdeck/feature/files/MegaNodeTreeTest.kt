// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（自生成 fixture，不依赖外部资源，不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.provider.mega.MegaNodeTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MegaNodeTreeTest {
    private val data = TestFixtures.obj("fixtures/mega/folder-nodes.json")
    private val rootHandle = data.str("rootHandle")

    private fun build() = MegaNodeTree.build(
        rootHandle,
        data.bytes("shareKeyBase64"),
        TestFixtures.jsonArray(data, "nodes")
    )

    @Test
    fun buildsEveryNodeFromFixture() {
        val folder = build()
        val expected = TestFixtures.items(data, "expect")
        assertEquals(5, expected.size)
        for (item in expected) {
            val handle = item.str("handle")
            val entry = folder.entries[handle]
            assertNotNull(handle, entry)
            assertEquals(handle + ": parent", item.strOrNull("parentHandle"), entry!!.parentHandle)
            assertEquals(handle + ": type", item.int("type"), entry.type)
            assertEquals(handle + ": name", item.strOrNull("name"), entry.name)
            assertEquals(handle + ": size", item.long("size"), entry.size)
            assertEquals(handle + ": mtime", item.long("mtime"), entry.mtime)
            assertEquals(handle + ": key", item.strOrNull("keyBase64"), entry.keyBase64)
        }
        assertNotNull(folder.root())
    }

    @Test
    fun childrenAreScopedToParent() {
        val folder = build()
        assertEquals(3, folder.children(rootHandle).size)
        assertEquals(1, folder.children("DIR00001B").size)
        assertEquals(0, folder.children("FILE0001C").size)
    }

    @Test
    fun decoyNodeWithWrongKeyIsRejected() {
        val entry = build().entries["DECOY0001E"]
        assertNotNull(entry)
        assertNull(entry!!.keyBase64)
        assertNull(entry.name)
    }
}
