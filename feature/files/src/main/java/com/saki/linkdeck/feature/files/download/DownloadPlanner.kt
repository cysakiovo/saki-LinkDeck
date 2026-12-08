// Modified by saki-LinkDeck, 2026-12-08: M3 分片规划（ADR-003 §3.2）
package com.saki.linkdeck.feature.files.download

import com.saki.linkdeck.feature.files.data.SegmentState

/** 分片规划：均分、每片不小于 1 MB、连接数硬上限 8。 */
object DownloadPlanner {

    const val MIN_SEGMENT = 1L * 1024L * 1024L
    const val HARD_MAX_CONNECTIONS = 8

    /** 优先复用已落盘的分片布局；布局与当前大小不符时重新规划。 */
    fun plan(size: Long, supportsRange: Boolean, wanted: Int, existing: List<SegmentState>): List<SegmentState> {
        if (existing.isNotEmpty() && valid(existing, size)) return existing
        return fresh(size, supportsRange, wanted)
    }

    fun fresh(size: Long, supportsRange: Boolean, wanted: Int): List<SegmentState> {
        if (size <= 0L) return listOf(SegmentState(0, 0L, -1L, 0L, false))
        if (!supportsRange) return listOf(SegmentState(0, 0L, size - 1L, 0L, false))
        val bySize = (size / MIN_SEGMENT).toInt().coerceAtLeast(1)
        val count = wanted.coerceIn(1, HARD_MAX_CONNECTIONS).coerceAtMost(bySize)
        val per = size / count
        val out = ArrayList<SegmentState>(count)
        var start = 0L
        for (i in 0 until count) {
            val end = if (i == count - 1) size - 1L else start + per - 1L
            out.add(SegmentState(i, start, end, 0L, false))
            start = end + 1L
        }
        return out
    }

    fun valid(existing: List<SegmentState>, size: Long): Boolean {
        if (existing.isEmpty()) return false
        if (size > 0L) {
            if (existing.first().start != 0L) return false
            if (existing.last().end != size - 1L) return false
            for (i in 1 until existing.size) {
                if (existing[i].start != existing[i - 1].end + 1L) return false
            }
        }
        return existing.all { it.downloaded in 0L..it.length }
    }
}
