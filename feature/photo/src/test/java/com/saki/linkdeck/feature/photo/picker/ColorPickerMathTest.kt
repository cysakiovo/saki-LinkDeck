// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.picker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** [ColorPickerMath] 的纯数值单测：HEX / RGB / HSV 文案、3×3 均值与取色历史。 */
class ColorPickerMathTest {

    private val delta = 1e-4f

    private fun assertHsv(color: PickedColor, h: Float, s: Float, v: Float) {
        val out = ColorPickerMath.hsv(color)
        assertEquals(h, out.h, delta)
        assertEquals(s, out.s, delta)
        assertEquals(v, out.v, delta)
    }

    @Test
    fun argbRoundTripKeepsChannelsAndDropsAlpha() {
        val color = ColorPickerMath.fromArgb(0x8034C0FF.toInt())
        assertEquals(PickedColor(0x34, 0xC0, 0xFF), color)
        assertEquals(0xFF34C0FF.toInt(), ColorPickerMath.toArgb(color))
    }

    @Test
    fun hexIsUpperCaseAndPadded() {
        assertEquals("#000000", ColorPickerMath.hex(PickedColor(0, 0, 0)))
        assertEquals("#0A0B0C", ColorPickerMath.hex(PickedColor(10, 11, 12)))
        assertEquals("#FF8000", ColorPickerMath.hex(PickedColor(255, 128, 0)))
    }

    @Test
    fun channelsAreClamped() {
        assertEquals("#FF0000", ColorPickerMath.hex(PickedColor(300, -5, 0)))
        assertEquals("rgb(255, 0, 0)", ColorPickerMath.rgbText(PickedColor(300, -5, 0)))
    }

    @Test
    fun rgbTextFormat() {
        assertEquals("rgb(52, 192, 255)", ColorPickerMath.rgbText(PickedColor(52, 192, 255)))
    }

    @Test
    fun hsvOfPrimariesSecondariesAndGray() {
        assertHsv(PickedColor(255, 0, 0), 0f, 1f, 1f)
        assertHsv(PickedColor(255, 255, 0), 60f, 1f, 1f)
        assertHsv(PickedColor(0, 255, 0), 120f, 1f, 1f)
        assertHsv(PickedColor(0, 255, 255), 180f, 1f, 1f)
        assertHsv(PickedColor(0, 0, 255), 240f, 1f, 1f)
        assertHsv(PickedColor(255, 0, 255), 300f, 1f, 1f)
        assertHsv(PickedColor(0, 0, 0), 0f, 0f, 0f)
        assertHsv(PickedColor(128, 128, 128), 0f, 0f, 128f / 255f)
    }

    @Test
    fun hsvTextFormat() {
        assertEquals("hsv(0°, 100%, 100%)", ColorPickerMath.hsvText(PickedColor(255, 0, 0)))
        assertEquals("hsv(0°, 0%, 50%)", ColorPickerMath.hsvText(PickedColor(128, 128, 128)))
        assertEquals("hsv(210°, 67%, 12%)", ColorPickerMath.hsvText(PickedColor(10, 20, 30)))
    }

    @Test
    fun average3x3AveragesNeighbours() {
        val width = 3
        val height = 3
        val pixels = IntArray(9) { 0xFF000000.toInt() or ((it * 10) shl 16) }
        val color = ColorPickerMath.average3x3({ x, y -> pixels[y * width + x] }, 1, 1, width, height)
        assertEquals(PickedColor(40, 0, 0), color)
    }

    @Test
    fun average3x3ClampsToEdges() {
        val width = 2
        val height = 2
        val pixels = intArrayOf(
            0xFFFF0000.toInt(),
            0xFF00FF00.toInt(),
            0xFF0000FF.toInt(),
            0xFFFFFFFF.toInt()
        )
        val color = ColorPickerMath.average3x3({ x, y -> pixels[y * width + x] }, 0, 0, width, height)
        assertEquals(PickedColor(142, 85, 85), color)
    }

    @Test
    fun average3x3OfEmptyBitmapIsBlack() {
        assertEquals(PickedColor(0, 0, 0), ColorPickerMath.average3x3({ _, _ -> 0xFFFFFFFF.toInt() }, 0, 0, 0, 0))
    }

    @Test
    fun pushHistoryDeduplicatesAndKeepsNewestFirst() {
        val a = PickedColor(1, 1, 1)
        val b = PickedColor(2, 2, 2)
        var history = emptyList<PickedColor>()
        history = ColorPickerMath.pushHistory(history, a)
        history = ColorPickerMath.pushHistory(history, b)
        history = ColorPickerMath.pushHistory(history, a)
        assertEquals(listOf(a, b), history)
    }

    @Test
    fun pushHistoryKeepsAtMostEightEntries() {
        var history = emptyList<PickedColor>()
        for (i in 1..12) history = ColorPickerMath.pushHistory(history, PickedColor(i, i, i))
        assertEquals(ColorPickerMath.HISTORY_LIMIT, history.size)
        assertEquals(8, history.size)
        assertEquals(PickedColor(12, 12, 12), history.first())
        assertEquals(PickedColor(5, 5, 5), history.last())
        assertTrue(history.all { it.r in 5..12 })
    }
}
