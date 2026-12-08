// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.perf

import android.app.ActivityManager
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

data class PerfResult(
    val durationMs: Long,
    val integerIterationsPerMs: Long,
    val sha256MBps: Double,
    val memAvailMB: Long,
)

/** 隐藏的性能跑分：纯本地 CPU 基准（整数运算 + SHA-256 吞吐），不联网、不写存储。 */
object PerfBenchmark {
    private const val INTEGER_ITERATIONS = 8_000_000L
    private const val HASH_MB = 24

    suspend fun run(context: Context): PerfResult = withContext(Dispatchers.Default) {
        val start = System.nanoTime()
        var value = 0x9E3779B97F4A7C15uL.toLong()
        val intStart = System.nanoTime()
        for (i in 0 until INTEGER_ITERATIONS) {
            value = value * 6364136223846793005L + 1442695040888963407L
            value = value xor (value ushr 29)
        }
        val intMs = ((System.nanoTime() - intStart) / 1_000_000L).coerceAtLeast(1L)
        if (value == 0L) {
            // 防止极端优化；结果不影响评分。
            return@withContext PerfResult(0L, 0L, 0.0, 0L)
        }
        val buffer = ByteArray(1024 * 1024)
        for (i in buffer.indices) {
            buffer[i] = (i * 31 + value.toInt()).toByte()
        }
        val digest = MessageDigest.getInstance("SHA-256")
        val hashStart = System.nanoTime()
        repeat(HASH_MB) { digest.update(buffer) }
        digest.digest()
        val hashSeconds = ((System.nanoTime() - hashStart) / 1_000_000_000.0).coerceAtLeast(0.001)
        val durationMs = (System.nanoTime() - start) / 1_000_000L
        val memory = runCatching {
            val manager = context.getSystemService(ActivityManager::class.java)
            val info = ActivityManager.MemoryInfo()
            manager?.getMemoryInfo(info)
            info.availMem / 1024 / 1024
        }.getOrDefault(0L)
        PerfResult(
            durationMs = durationMs,
            integerIterationsPerMs = INTEGER_ITERATIONS / intMs,
            sha256MBps = HASH_MB / hashSeconds,
            memAvailMB = memory,
        )
    }
}
