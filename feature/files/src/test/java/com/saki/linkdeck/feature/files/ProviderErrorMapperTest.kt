// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.provider.result.ProviderErrorMapper
import com.saki.linkdeck.feature.files.provider.result.ProviderResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderErrorMapperTest {

    @Test
    fun authAndNotFoundArePermanent() {
        for (status in listOf(401, 403)) {
            val failure = ProviderErrorMapper.fromHttpStatus(status) as ProviderResult.Failure
            assertEquals("HTTP_AUTH_" + status, failure.code)
            assertFalse(failure.retryable)
        }
        val notFound = ProviderErrorMapper.fromHttpStatus(404) as ProviderResult.Failure
        assertEquals("HTTP_NOT_FOUND", notFound.code)
        assertFalse(notFound.retryable)
    }

    @Test
    fun goneIsExpired() {
        assertTrue(ProviderErrorMapper.fromHttpStatus(410) is ProviderResult.Expired)
    }

    @Test
    fun throttlingIsRateLimited() {
        for (status in listOf(429, 503, 509)) {
            val result = ProviderErrorMapper.fromHttpStatus(status, 1500L)
            assertTrue("status " + status, result is ProviderResult.RateLimited)
            assertEquals(1500L, (result as ProviderResult.RateLimited).retryAfterMillis)
        }
    }

    @Test
    fun serverErrorsRetryAndOtherClientErrorsDoNot() {
        val server = ProviderErrorMapper.fromHttpStatus(500) as ProviderResult.Failure
        assertEquals("HTTP_SERVER_500", server.code)
        assertTrue(server.retryable)

        val client = ProviderErrorMapper.fromHttpStatus(418) as ProviderResult.Failure
        assertEquals("HTTP_CLIENT_418", client.code)
        assertFalse(client.retryable)

        val other = ProviderErrorMapper.fromHttpStatus(302) as ProviderResult.Failure
        assertEquals("HTTP_302", other.code)
        assertFalse(other.retryable)
    }

    @Test
    fun retryAfterParsing() {
        assertEquals(2000L, ProviderErrorMapper.parseRetryAfterMillis("2"))
        assertEquals(0L, ProviderErrorMapper.parseRetryAfterMillis("0"))
        assertNull(ProviderErrorMapper.parseRetryAfterMillis(null))
        assertNull(ProviderErrorMapper.parseRetryAfterMillis("  "))
        assertNull(ProviderErrorMapper.parseRetryAfterMillis("-1"))
        assertNull(ProviderErrorMapper.parseRetryAfterMillis("Wed, 21 Oct 2015 07:28:00 GMT"))
    }
}
