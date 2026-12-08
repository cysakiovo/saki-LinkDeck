// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.live.json

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class JsonTest {

    @Test
    fun parsesScalarsObjectsAndArrays() {
        val root = Json.parseObject("{\"a\":1,\"b\":\"x\",\"c\":[1,2],\"d\":null,\"e\":true,\"f\":1.5}")
        assertEquals(1L, root.long("a"))
        assertEquals("x", root.str("b"))
        assertEquals(2, root.arr("c")?.size)
        assertNull(root.str("d"))
        assertEquals(true, root.bool("e"))
        assertEquals(1.5, (root.entries["f"] as JsonValue.Num).value, 0.0)
    }

    @Test
    fun handlesEscapesAndUnicode() {
        val root = Json.parseObject("{\"s\":\"a\\\"b\\u4e2d\"}")
        assertEquals("a\"b中", root.str("s"))
    }

    @Test
    fun coercesNumericStringsAndNumbers() {
        val root = Json.parseObject("{\"n\":\"1000\",\"z\":0,\"t\":1}")
        assertEquals(1000L, root.long("n"))
        assertEquals(1000, root.int("n"))
        assertEquals(false, root.bool("z"))
        assertEquals(true, root.bool("t"))
        assertEquals(0L, root.longOrZero("missing"))
    }

    @Test
    fun rejectsMalformedInput() {
        try {
            Json.parse("{\"a\":")
            fail("应当抛出 JsonParseException")
        } catch (e: JsonParseException) {
            assertTrue(e.message!!.isNotEmpty())
        }
    }
}
