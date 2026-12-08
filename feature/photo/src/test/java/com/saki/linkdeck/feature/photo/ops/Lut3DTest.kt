// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ops

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** [Lut3D] 的构建与三线性采样单测：纯 Kotlin，无 Android 依赖。 */
class Lut3DTest {

    private val delta = 1e-4f

    private fun sample(lut: Lut3D, r: Float, g: Float, b: Float): FloatArray {
        val out = FloatArray(3)
        lut.sample(r, g, b, out)
        return out
    }

    private fun assertRejected(block: () -> Unit) {
        var thrown = false
        try {
            block()
        } catch (e: IllegalArgumentException) {
            thrown = true
        }
        assertTrue(thrown)
    }

    @Test
    fun defaultSizeAndDataLength() {
        val lut = Lut3D.identity()
        assertEquals(17, Lut3D.DEFAULT_SIZE)
        assertEquals(17, lut.size)
        assertEquals(17 * 17 * 17 * 3, lut.data.size)
    }

    @Test
    fun rejectsTooSmallSizeAndMismatchedData() {
        assertRejected { Lut3D(1, FloatArray(3)) }
        assertRejected { Lut3D(2, FloatArray(10)) }
    }

    @Test
    fun identityLutReproducesInput() {
        val lut = Lut3D.identity()
        val probes = listOf(
            floatArrayOf(0f, 0f, 0f),
            floatArrayOf(1f, 1f, 1f),
            floatArrayOf(0.5f, 0.5f, 0.5f),
            floatArrayOf(0.25f, 0.6f, 0.9f)
        )
        for (p in probes) {
            assertArrayEquals(p, sample(lut, p[0], p[1], p[2]), delta)
        }
    }

    @Test
    fun sampleClampsInputOutsideUnitRange() {
        val lut = Lut3D.identity()
        assertArrayEquals(floatArrayOf(0f, 0f, 0f), sample(lut, -0.5f, -1f, -2f), delta)
        assertArrayEquals(floatArrayOf(1f, 1f, 1f), sample(lut, 1.5f, 2f, 9f), delta)
    }

    @Test
    fun builtLutHitsGridCorners() {
        val lut = Lut3D.build(2) { r, g, b, out ->
            out[0] = 1f - r
            out[1] = 1f - g
            out[2] = 1f - b
        }
        assertEquals(2, lut.size)
        assertArrayEquals(floatArrayOf(1f, 1f, 1f), sample(lut, 0f, 0f, 0f), delta)
        assertArrayEquals(floatArrayOf(0f, 0f, 0f), sample(lut, 1f, 1f, 1f), delta)
        assertArrayEquals(floatArrayOf(1f, 0f, 0f), sample(lut, 0f, 1f, 1f), delta)
        assertArrayEquals(floatArrayOf(0f, 1f, 0f), sample(lut, 1f, 0f, 1f), delta)
        assertArrayEquals(floatArrayOf(0f, 0f, 1f), sample(lut, 1f, 1f, 0f), delta)
    }

    @Test
    fun trilinearInterpolationBlendsNeighbours() {
        val lut = Lut3D.build(2) { r, g, b, out ->
            out[0] = r
            out[1] = g
            out[2] = b
        }
        assertArrayEquals(floatArrayOf(0.5f, 0.5f, 0.5f), sample(lut, 0.5f, 0.5f, 0.5f), delta)
        assertArrayEquals(floatArrayOf(0.25f, 0.75f, 0.5f), sample(lut, 0.25f, 0.75f, 0.5f), delta)
    }

    @Test
    fun channelsAreIndependent() {
        val lut = Lut3D.build(3) { r, g, b, out ->
            out[0] = r * r
            out[1] = g
            out[2] = 0.5f
        }
        val out = sample(lut, 0.5f, 0.25f, 1f)
        assertEquals(0.25f, out[0], delta)
        assertEquals(0.25f, out[1], delta)
        assertEquals(0.5f, out[2], delta)
    }

    @Test
    fun gridOrderIsRedFastest() {
        val lut = Lut3D.build(2) { r, g, b, out ->
            out[0] = r
            out[1] = g
            out[2] = b
        }
        // index = ((b * size + g) * size + r) * 3
        assertEquals(0f, lut.data[0], 0f)
        assertEquals(0f, lut.data[1], 0f)
        assertEquals(0f, lut.data[2], 0f)
        // r1 g0 b0
        assertEquals(1f, lut.data[3], 0f)
        assertEquals(0f, lut.data[4], 0f)
        assertEquals(0f, lut.data[5], 0f)
        // r0 g1 b0
        assertEquals(0f, lut.data[6], 0f)
        assertEquals(1f, lut.data[7], 0f)
        assertEquals(0f, lut.data[8], 0f)
        // r0 g0 b1
        assertEquals(0f, lut.data[12], 0f)
        assertEquals(0f, lut.data[13], 0f)
        assertEquals(1f, lut.data[14], 0f)
        // r1 g1 b1
        assertEquals(1f, lut.data[21], 0f)
        assertEquals(1f, lut.data[22], 0f)
        assertEquals(1f, lut.data[23], 0f)
    }
}
