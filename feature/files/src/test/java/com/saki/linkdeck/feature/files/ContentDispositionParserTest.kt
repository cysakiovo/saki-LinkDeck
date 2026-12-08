// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.provider.direct.ContentDispositionParser
import org.junit.Assert.assertEquals
import org.junit.Test

class ContentDispositionParserTest {
    private val data = TestFixtures.obj("fixtures/direct/probe-headers.json")

    @Test
    fun dispositionHeadersFollowFixture() {
        val cases = TestFixtures.items(data, "dispositionCases")
        assertEquals(7, cases.size)
        for (case in cases) {
            assertEquals(
                case.str("name"),
                case.strOrNull("expect"),
                ContentDispositionParser.fileName(case.strOrNull("input"))
            )
        }
    }

    @Test
    fun sanitizeFollowsFixture() {
        val cases = TestFixtures.items(data, "sanitizeCases")
        assertEquals(4, cases.size)
        for (case in cases) {
            assertEquals(case.str("name"), case.str("expect"), ContentDispositionParser.sanitize(case.str("input")))
        }
    }

    @Test
    fun urlNamesFollowFixture() {
        val cases = TestFixtures.items(data, "urlNameCases")
        assertEquals(4, cases.size)
        for (case in cases) {
            assertEquals(
                case.str("name"),
                case.strOrNull("expect"),
                ContentDispositionParser.fromUrl(case.str("input"))
            )
        }
    }
}
