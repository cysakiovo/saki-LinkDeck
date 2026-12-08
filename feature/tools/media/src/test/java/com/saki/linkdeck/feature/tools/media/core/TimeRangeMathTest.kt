// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeRangeMathTest {

    @Test
    fun unsetEndFallsBackToDuration() {
        val range = TimeRangeMath.normalize(0L, TimeRange.END_UNSET, 10_000L)
        assertEquals(0L, range.startMs)
        assertEquals(10_000L, range.endMs)
    }

    @Test
    fun outOfBoundsValuesAreClamped() {
        val range = TimeRangeMath.normalize(-500L, 20_000L, 10_000L)
        assertEquals(0L, range.startMs)
        assertEquals(10_000L, range.endMs)
    }

    @Test
    fun reversedRangeIsSwapped() {
        val range = TimeRangeMath.normalize(5_000L, 2_000L, 10_000L)
        assertEquals(2_000L, range.startMs)
        assertEquals(5_000L, range.endMs)
    }

    @Test
    fun tooShortRangeIsExtendedForward() {
        val range = TimeRangeMath.normalize(0L, 50L, 10_000L)
        assertEquals(0L, range.startMs)
        assertEquals(TimeRangeMath.MIN_DURATION_MS, range.endMs)
    }

    @Test
    fun tooShortRangeAtTailIsExtendedBackward() {
        val range = TimeRangeMath.normalize(9_990L, 10_000L, 10_000L)
        assertEquals(10_000L - TimeRangeMath.MIN_DURATION_MS, range.startMs)
        assertEquals(10_000L, range.endMs)
    }

    @Test
    fun unknownDurationKeepsInput() {
        val range = TimeRangeMath.normalize(1_000L, 2_000L, 0L)
        assertEquals(1_000L, range.startMs)
        assertEquals(2_000L, range.endMs)
    }

    @Test
    fun durationOfRange() {
        assertEquals(2_000L, TimeRangeMath.durationMs(TimeRange(1_000L, 3_000L), 10_000L))
        assertEquals(10_000L, TimeRangeMath.durationMs(TimeRange.FULL, 10_000L))
        assertEquals(0L, TimeRangeMath.durationMs(TimeRange(1_000L, 3_000L), 0L))
    }

    @Test
    fun millisToMicros() {
        assertEquals(1_500_000L, TimeRangeMath.toUs(1_500L))
    }
}
