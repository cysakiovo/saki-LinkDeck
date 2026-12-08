// Modified by saki-LinkDeck, 2026-12-08: M3 dataSync 前台预算（ADR-003 §3.7 / N1）
package com.saki.linkdeck.feature.files.work

/**
 * targetSdk 37 下 Android 15 的 dataSync 前台服务 24 小时内累计 6 小时上限。
 *
 * Worker 无法直接收到 Service.onTimeout 回调（用的是 WorkManager 托管的 SystemForegroundService），
 * 因此在 Worker 侧主动计量：达到阈值（默认 5 小时 45 分）就降级为普通后台 Work 续传，
 * 进度不丢、通知文案改为后台模式。真机 6 小时上限仍列入待验证清单。
 */
class ForegroundBudget(
    private val enabled: Boolean,
    private val limitMillis: Long = DEFAULT_LIMIT_MILLIS,
    private val now: () -> Long = { System.currentTimeMillis() },
) {
    private val startedAt: Long = now()

    fun elapsedMillis(): Long = now() - startedAt

    fun exhausted(): Boolean = enabled && elapsedMillis() >= limitMillis

    companion object {
        const val DEFAULT_LIMIT_MILLIS: Long = 5L * 60L * 60L * 1000L + 45L * 60L * 1000L
    }
}
