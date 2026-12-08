// Modified by saki-LinkDeck, 2026-12-08: M3 重试与卡死判定（ADR-003 §3.5）
package com.saki.linkdeck.feature.files.download

import java.io.IOException
import kotlin.random.Random

/** 票据过期或鉴权失效：必须刷新票据，已落盘分片保留。 */
class TicketExpiredException(message: String) : IOException(message)

/** 429 / 503 / 509：退避并遵守 Retry-After。 */
class RateLimitedException(val retryAfterMillis: Long?) : IOException("rate limited")

/** 网络抖动、5xx、提前 EOF、卡死：可重试。 */
class RetryableFetchException(message: String) : IOException(message)

/** 其它 4xx：永久失败，不重试。 */
class PermanentFetchException(val code: String, message: String) : IOException(message)

/** 服务端忽略 Range：引擎降级为单连接重新规划。 */
class RangeIgnoredException : IOException("server ignored Range")

/** Provider 刷新票据失败。 */
class ProviderResultException(val code: String, message: String) : IOException(message)

/** 指数退避 + 抖动；单片与整任务各自计数。 */
class RetryController(
    private val maxAttempts: Int = 6,
    private val baseDelayMillis: Long = 800L,
    private val maxDelayMillis: Long = 30_000L,
    private val random: Random = Random.Default,
) {
    fun shouldRetry(attempt: Int): Boolean = attempt < maxAttempts

    fun delayFor(attempt: Int): Long {
        val shift = attempt.coerceIn(0, 10)
        val raw = baseDelayMillis shl shift
        val capped = raw.coerceAtMost(maxDelayMillis)
        val jitter = random.nextLong(0L, capped / 2L + 1L)
        return capped + jitter
    }

    fun delayForRateLimit(retryAfterMillis: Long?): Long {
        val base = retryAfterMillis ?: baseDelayMillis
        return base.coerceIn(0L, maxDelayMillis) + random.nextLong(0L, 500L)
    }
}

/** 卡死判定：超过阈值没有任何字节进展就断开重连该片。 */
class StallDetector(
    private val stallMillis: Long = 30_000L,
    private val now: () -> Long = { System.currentTimeMillis() },
) {
    private var lastProgressAt = now()

    fun onBytes() {
        lastProgressAt = now()
    }

    fun check() {
        if (now() - lastProgressAt > stallMillis) throw RetryableFetchException("stalled")
    }
}

/** 可选全局限速（token bucket），v1.0.0 默认关闭。 */
class SpeedLimiter(private val bytesPerSecond: Long) {
    private var tokens = bytesPerSecond.toDouble()
    private var last = System.nanoTime()

    fun consume(bytes: Int) {
        if (bytesPerSecond <= 0L) return
        while (true) {
            val now = System.nanoTime()
            val elapsed = (now - last) / 1_000_000_000.0
            last = now
            tokens = (tokens + elapsed * bytesPerSecond).coerceAtMost(bytesPerSecond.toDouble())
            if (tokens >= bytes) {
                tokens -= bytes
                return
            }
            val waitMillis = ((bytes - tokens) / bytesPerSecond * 1000.0).toLong().coerceAtLeast(1L)
            try {
                Thread.sleep(waitMillis)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                return
            }
        }
    }
}
