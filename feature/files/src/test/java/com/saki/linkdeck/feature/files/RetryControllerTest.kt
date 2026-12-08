// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.download.RetryController
import com.saki.linkdeck.feature.files.download.RetryableFetchException
import com.saki.linkdeck.feature.files.download.StallDetector
import kotlin.random.Random
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RetryControllerTest {

    @Test
    fun backoffIsExponentialWithJitterAndCapped() {
        val controller = RetryController(
            maxAttempts = 3,
            baseDelayMillis = 100L,
            maxDelayMillis = 1000L,
            random = Random(42)
        )
        assertTrue(controller.shouldRetry(0))
        assertTrue(controller.shouldRetry(2))
        assertFalse(controller.shouldRetry(3))

        val first = controller.delayFor(0)
        assertTrue("first=" + first, first >= 100L && first <= 150L)
        val second = controller.delayFor(1)
        assertTrue("second=" + second, second >= 200L && second <= 300L)
        val capped = controller.delayFor(9)
        assertTrue("capped=" + capped, capped >= 1000L && capped <= 1500L)
    }

    @Test
    fun rateLimitDelayRespectsRetryAfterAndCap() {
        val controller = RetryController(
            maxAttempts = 3,
            baseDelayMillis = 100L,
            maxDelayMillis = 1000L,
            random = Random(7)
        )
        val capped = controller.delayForRateLimit(5000L)
        assertTrue("capped=" + capped, capped >= 1000L && capped <= 1500L)
        val fallback = controller.delayForRateLimit(null)
        assertTrue("fallback=" + fallback, fallback >= 100L && fallback <= 600L)
    }

    @Test
    fun stallDetectorRaisesAfterSilence() {
        var now = 0L
        val detector = StallDetector(stallMillis = 1000L) { now }
        detector.check()
        now = 999L
        detector.check()
        now = 1001L
        assertThrows(RetryableFetchException::class.java) { detector.check() }
        now = 5000L
        detector.onBytes()
        detector.check()
    }
}
