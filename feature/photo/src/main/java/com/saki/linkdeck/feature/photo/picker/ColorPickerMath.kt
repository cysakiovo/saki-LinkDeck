// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.picker

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 一个取色结果（sRGB 8 位，不带 alpha）。 */
data class PickedColor(val r: Int, val g: Int, val b: Int)

/** HSV 表示：h 0..360，s / v 0..1。 */
data class Hsv(val h: Float, val s: Float, val v: Float)

/**
 * 取色器的纯数值层（不依赖 Android SDK，可在 JVM 单测里直接验证）。
 */
object ColorPickerMath {

    /** 最近取色记录的条数上限。 */
    const val HISTORY_LIMIT = 8

    fun fromArgb(argb: Int): PickedColor = PickedColor(
        (argb shr 16) and 0xFF,
        (argb shr 8) and 0xFF,
        argb and 0xFF
    )

    fun toArgb(color: PickedColor): Int =
        (0xFF shl 24) or (clamp8(color.r) shl 16) or (clamp8(color.g) shl 8) or clamp8(color.b)

    fun hex(color: PickedColor): String {
        val value = (clamp8(color.r) shl 16) or (clamp8(color.g) shl 8) or clamp8(color.b)
        return "#" + value.toString(16).uppercase().padStart(6, '0')
    }

    fun rgbText(color: PickedColor): String =
        "rgb(" + clamp8(color.r) + ", " + clamp8(color.g) + ", " + clamp8(color.b) + ")"

    fun hsv(color: PickedColor): Hsv {
        val r = clamp8(color.r) / 255f
        val g = clamp8(color.g) / 255f
        val b = clamp8(color.b) / 255f
        val maxV = max(r, max(g, b))
        val minV = min(r, min(g, b))
        val delta = maxV - minV
        val raw = when {
            delta == 0f -> 0f
            maxV == r -> 60f * (((g - b) / delta) % 6f)
            maxV == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        val hue = if (raw < 0f) raw + 360f else raw
        val saturation = if (maxV == 0f) 0f else delta / maxV
        return Hsv(hue, saturation, maxV)
    }

    fun hsvText(color: PickedColor): String {
        val value = hsv(color)
        return "hsv(" + value.h.roundToInt() + "°, " +
            (value.s * 100).roundToInt() + "%, " +
            (value.v * 100).roundToInt() + "%)"
    }

    /**
     * 以 (x, y) 为中心的 3×3 均值（长按取色用）。
     * [pixel] 读单个像素的 ARGB；越界坐标裁剪到边缘。
     */
    fun average3x3(pixel: (Int, Int) -> Int, x: Int, y: Int, width: Int, height: Int): PickedColor {
        if (width <= 0 || height <= 0) return PickedColor(0, 0, 0)
        var r = 0
        var g = 0
        var b = 0
        for (dy in -1..1) {
            for (dx in -1..1) {
                val argb = pixel((x + dx).coerceIn(0, width - 1), (y + dy).coerceIn(0, height - 1))
                r += (argb shr 16) and 0xFF
                g += (argb shr 8) and 0xFF
                b += argb and 0xFF
            }
        }
        return PickedColor((r / 9f).roundToInt(), (g / 9f).roundToInt(), (b / 9f).roundToInt())
    }

    /** 把新取到的颜色压进历史：去重后置顶，最多保留 [HISTORY_LIMIT] 条。 */
    fun pushHistory(history: List<PickedColor>, color: PickedColor): List<PickedColor> =
        (listOf(color) + history.filter { it != color }).take(HISTORY_LIMIT)

    private fun clamp8(value: Int): Int = value.coerceIn(0, 255)
}
