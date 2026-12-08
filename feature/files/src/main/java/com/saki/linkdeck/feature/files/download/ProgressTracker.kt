// Modified by saki-LinkDeck, 2026-12-08: M3 分片进度内存表（ADR-003 §3.3）
package com.saki.linkdeck.feature.files.download

import com.saki.linkdeck.feature.files.data.SegmentState
import java.util.concurrent.atomic.AtomicIntegerArray
import java.util.concurrent.atomic.AtomicLongArray

/** 分片进度的内存真相；每隔 2 秒与任务 JSON 同步一次。 */
class ProgressTracker(initial: List<SegmentState>) {

    private var segments: List<SegmentState> = initial
    private var downloaded = AtomicLongArray(initial.size)
    private var done = AtomicIntegerArray(initial.size)

    init {
        for (i in initial.indices) {
            downloaded.set(i, initial[i].downloaded)
            done.set(i, if (initial[i].done) 1 else 0)
        }
    }

    val size: Int get() = segments.size

    fun addBytes(index: Int, bytes: Long) {
        downloaded.addAndGet(index, bytes)
    }

    fun isDone(index: Int): Boolean = done.get(index) != 0

    fun markDone(index: Int) {
        done.set(index, 1)
    }

    fun snapshot(index: Int): SegmentState =
        segments[index].copy(downloaded = downloaded.get(index), done = done.get(index) != 0)

    fun snapshotAll(): List<SegmentState> = segments.indices.map { snapshot(it) }

    fun totalDownloaded(): Long {
        var sum = 0L
        for (i in segments.indices) sum += downloaded.get(i)
        return sum
    }

    fun allDone(): Boolean {
        for (i in segments.indices) if (done.get(i) == 0) return false
        return true
    }

    /** 服务端忽略 Range 时降级为单连接：从 0 重新写，已落盘内容作废。 */
    fun resetToSingle(totalSize: Long) {
        segments = DownloadPlanner.fresh(totalSize, false, 1)
        downloaded = AtomicLongArray(1)
        done = AtomicIntegerArray(1)
    }
}
