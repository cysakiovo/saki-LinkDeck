// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

/** 时间范围规范化：越界夹取、起止颠倒纠正、最短时长保护。 */
object TimeRangeMath {

    const val MIN_DURATION_MS: Long = 100L

    fun normalize(startMs: Long, endMs: Long, durationMs: Long): TimeRange {
        if (durationMs <= 0L) {
            return TimeRange(startMs.coerceAtLeast(0L), endMs)
        }
        var begin = startMs.coerceIn(0L, durationMs)
        val rawEnd = if (endMs <= 0L) durationMs else endMs
        var end = rawEnd.coerceIn(0L, durationMs)
        if (end < begin) {
            val swap = begin
            begin = end
            end = swap
        }
        if (end - begin < MIN_DURATION_MS) {
            end = (begin + MIN_DURATION_MS).coerceAtMost(durationMs)
            if (end - begin < MIN_DURATION_MS) {
                begin = (end - MIN_DURATION_MS).coerceAtLeast(0L)
            }
        }
        return TimeRange(begin, end)
    }

    fun normalize(range: TimeRange, durationMs: Long): TimeRange =
        normalize(range.startMs, range.endMs, durationMs)

    fun durationMs(range: TimeRange, sourceDurationMs: Long): Long {
        if (sourceDurationMs <= 0L) return 0L
        val normalized = normalize(range, sourceDurationMs)
        val end = if (normalized.endMs <= 0L) sourceDurationMs else normalized.endMs
        return (end - normalized.startMs).coerceAtLeast(0L)
    }

    fun toUs(ms: Long): Long = ms * 1000L
}
