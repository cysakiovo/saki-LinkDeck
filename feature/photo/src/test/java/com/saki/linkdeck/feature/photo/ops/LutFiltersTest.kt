// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ops

import com.saki.linkdeck.feature.photo.session.FilterPreset
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** [LutFilters] 的 LUT 构建与缓存单测：纯 Kotlin，无 Android 依赖。 */
class LutFiltersTest {

    private val delta = 1e-4f

    private fun sample(lut: Lut3D, r: Float, g: Float, b: Float): FloatArray {
        val out = FloatArray(3)
        lut.sample(r, g, b, out)
        return out
    }

    @Test
    fun matrixPresetsFallBackToIdentityLut() {
        for (preset in FilterPreset.values()) {
            if (preset.lut) continue
            val lut = LutFilters.of(preset)
            assertEquals(preset.name, Lut3D.DEFAULT_SIZE, lut.size)
            assertArrayEquals(preset.name, floatArrayOf(0.25f, 0.6f, 0.9f), sample(lut, 0.25f, 0.6f, 0.9f), delta)
        }
    }

    @Test
    fun lutPresetsUseDefaultSizeAndAreCached() {
        val cross = LutFilters.of(FilterPreset.CrossProcess)
        val duo = LutFilters.of(FilterPreset.Duotone)
        assertEquals(Lut3D.DEFAULT_SIZE, cross.size)
        assertEquals(Lut3D.DEFAULT_SIZE, duo.size)
        assertSame(cross, LutFilters.of(FilterPreset.CrossProcess))
        assertSame(duo, LutFilters.of(FilterPreset.Duotone))
    }

    @Test
    fun crossProcessKeepsBlackAndWhite() {
        val lut = LutFilters.of(FilterPreset.CrossProcess)
        assertArrayEquals(floatArrayOf(0.02f, 0f, 0f), sample(lut, 0f, 0f, 0f), delta)
        assertArrayEquals(floatArrayOf(1f, 1f, 0.97f), sample(lut, 1f, 1f, 1f), delta)
    }

    @Test
    fun crossProcessRaisesContrastOnMidTones() {
        val lut = LutFilters.of(FilterPreset.CrossProcess)
        val low = sample(lut, 0.25f, 0.25f, 0.25f)
        val high = sample(lut, 0.75f, 0.75f, 0.75f)
        assertTrue(high[0] - low[0] > 0.5f)
        assertTrue(high[1] - low[1] > 0.5f)
        assertTrue(high[2] - low[2] > 0.5f)
    }

    @Test
    fun crossProcessShiftsMidGray() {
        val mid = sample(LutFilters.of(FilterPreset.CrossProcess), 0.5f, 0.5f, 0.5f)
        assertEquals(0.52f, mid[0], delta)
        assertEquals(0.5f, mid[1], delta)
        assertEquals(0.47f, mid[2], delta)
    }

    @Test
    fun duotoneMapsBlackAndWhiteToTwoTones() {
        val lut = LutFilters.of(FilterPreset.Duotone)
        assertArrayEquals(floatArrayOf(0.10f, 0.12f, 0.32f), sample(lut, 0f, 0f, 0f), delta)
        assertArrayEquals(floatArrayOf(0.98f, 0.86f, 0.60f), sample(lut, 1f, 1f, 1f), delta)
    }

    @Test
    fun duotoneDependsOnlyOnLuma() {
        val lut = LutFilters.of(FilterPreset.Duotone)
        val red = sample(lut, 1f, 0f, 0f)
        val green = sample(lut, 0f, 1f, 0f)
        assertEquals(0.2702f, red[0], delta)
        assertEquals(0.7448f, green[0], delta)
        assertTrue(green[0] > red[0])
        val dark = sample(lut, 0.2f, 0.2f, 0.2f)
        val bright = sample(lut, 0.8f, 0.8f, 0.8f)
        assertTrue(dark[0] < bright[0])
        assertTrue(dark[1] < bright[1])
        assertTrue(dark[2] < bright[2])
    }
}
