// Modified by saki-LinkDeck, 2026-12-08: M3 单元测试（不发网络请求）
package com.saki.linkdeck.feature.files

import com.saki.linkdeck.feature.files.data.SegmentState
import com.saki.linkdeck.feature.files.download.DownloadPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPlannerTest {
    private val mb = 1024L * 1024L

    @Test
    fun unknownSizeUsesSingleOpenEndedSegment() {
        val plan = DownloadPlanner.fresh(0L, true, 4)
        assertEquals(1, plan.size)
        assertEquals(0L, plan[0].start)
        assertEquals(-1L, plan[0].end)
        assertTrue(plan[0].openEnded)
    }

    @Test
    fun noRangeSupportForcesSingleSegment() {
        val plan = DownloadPlanner.fresh(10L * mb, false, 8)
        assertEquals(1, plan.size)
        assertEquals(0L, plan[0].start)
        assertEquals(10L * mb - 1L, plan[0].end)
    }

    @Test
    fun splitsContiguouslyWithMinimumSegmentSize() {
        val size = 8L * mb
        val plan = DownloadPlanner.fresh(size, true, 4)
        assertEquals(4, plan.size)
        assertEquals(0L, plan.first().start)
        assertEquals(size - 1L, plan.last().end)
        for (i in plan.indices) {
            assertEquals(i, plan[i].index)
            if (i > 0) assertEquals(plan[i - 1].end + 1L, plan[i].start)
            assertTrue(plan[i].length >= DownloadPlanner.MIN_SEGMENT)
        }
    }

    @Test
    fun connectionCountIsCappedBySizeAndHardLimit() {
        assertEquals(2, DownloadPlanner.fresh(2L * mb, true, 8).size)
        assertEquals(1, DownloadPlanner.fresh(1000L, true, 4).size)
        assertEquals(DownloadPlanner.HARD_MAX_CONNECTIONS, DownloadPlanner.fresh(100L * mb, true, 32).size)
    }

    @Test
    fun planReusesValidLayoutAndRejectsBrokenOne() {
        val size = 8L * mb
        val existing = DownloadPlanner.fresh(size, true, 4)
        assertEquals(existing, DownloadPlanner.plan(size, true, 4, existing))

        val broken = listOf(SegmentState(0, 5L, 10L, 0L, false))
        val replanned = DownloadPlanner.plan(size, true, 4, broken)
        assertEquals(4, replanned.size)
        assertEquals(0L, replanned.first().start)
        assertEquals(size - 1L, replanned.last().end)
    }

    @Test
    fun validLayoutMustCoverWholeFile() {
        val size = 8L * mb
        assertTrue(DownloadPlanner.valid(DownloadPlanner.fresh(size, true, 4), size))
        assertTrue(!DownloadPlanner.valid(emptyList(), size))
        assertTrue(!DownloadPlanner.valid(listOf(SegmentState(0, 0L, 10L, 0L, false)), size))
    }
}
