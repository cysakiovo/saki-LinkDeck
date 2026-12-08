// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.download.DownloadPlanner
import com.saki.linkdeck.feature.files.download.ProgressTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressTrackerTest {
    private val mb = 1024L * 1024L

    @Test
    fun tracksBytesAndCompletion() {
        val tracker = ProgressTracker(DownloadPlanner.fresh(8L * mb, true, 2))
        assertEquals(2, tracker.size)
        assertEquals(0L, tracker.totalDownloaded())
        assertFalse(tracker.allDone())

        tracker.addBytes(0, 100L)
        tracker.addBytes(0, 50L)
        assertEquals(150L, tracker.totalDownloaded())
        assertEquals(150L, tracker.snapshot(0).downloaded)
        assertFalse(tracker.isDone(0))

        tracker.markDone(0)
        assertTrue(tracker.isDone(0))
        assertFalse(tracker.allDone())

        tracker.addBytes(1, 10L)
        tracker.markDone(1)
        assertTrue(tracker.allDone())

        val all = tracker.snapshotAll()
        assertEquals(2, all.size)
        assertTrue(all[0].done)
        assertTrue(all[1].done)
        assertEquals(160L, all.sumOf { it.downloaded })
    }

    @Test
    fun resetsToSingleSegment() {
        val tracker = ProgressTracker(DownloadPlanner.fresh(8L * mb, true, 4))
        tracker.addBytes(2, 999L)
        tracker.resetToSingle(1234L)
        assertEquals(1, tracker.size)
        assertEquals(0L, tracker.totalDownloaded())
        assertFalse(tracker.allDone())
        assertEquals(1233L, tracker.snapshot(0).end)
    }
}
