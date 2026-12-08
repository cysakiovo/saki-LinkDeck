// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.provider.mega.MegaErrorMapper
import com.saki.linkdeck.feature.files.provider.result.ProviderResult
import com.saki.linkdeck.feature.files.provider.result.isRetryable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MegaErrorMapperTest {
    private val data = TestFixtures.obj("fixtures/mega/error-codes.json")

    @Test
    fun everyFixtureCodeMapsToExpectedResult() {
        val cases = TestFixtures.items(data, "cases")
        assertEquals(16, cases.size)
        for (case in cases) {
            val code = case.int("code")
            val label = "code " + code
            val result = MegaErrorMapper.toResult(code)
            when (case.str("expectKind")) {
                "Failure" -> {
                    val failure = result as? ProviderResult.Failure
                    assertNotNull(label, failure)
                    assertEquals(label, case.str("expectCode"), failure!!.code)
                    assertEquals(label, case.bool("expectRetryable"), failure.retryable)
                }
                "Expired" -> assertTrue(label, result is ProviderResult.Expired)
                "NeedsLogin" -> assertTrue(label, result is ProviderResult.NeedsLogin)
                "RateLimited" -> assertTrue(label, result is ProviderResult.RateLimited)
                else -> throw AssertionError("未知 expectKind: " + case.str("expectKind"))
            }
            assertEquals(label + ": retryable", case.bool("expectRetryable"), result.isRetryable())
        }
    }

    @Test
    fun retryableCodeSetIsStable() {
        for (code in listOf(-1, -3, -4, -6, -18, -24)) {
            assertTrue("code " + code, MegaErrorMapper.isRetryable(code))
        }
        for (code in listOf(-2, -8, -9, -10, -11, -14, -15, -16, -17, -99)) {
            assertFalse("code " + code, MegaErrorMapper.isRetryable(code))
        }
    }
}
