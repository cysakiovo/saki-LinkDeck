// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.core.theme

import android.graphics.Bitmap

/**
 * 离线预模糊（docs/ADR-theme-background.md §3.4）。
 * 纯 Kotlin 盒式模糊：不用 RenderScript（已废弃）与 RenderEffect（无法离线落盘）。
 */
object ImageBlur {

    private const val MAX_RADIUS_PX = 48

    /** radiusPx <= 0 时原样返回源位图。 */
    fun blur(src: Bitmap, radiusPx: Int, passes: Int = 3): Bitmap {
        val radius = radiusPx.coerceIn(0, MAX_RADIUS_PX)
        if (radius == 0) return src
        val width = src.width
        val height = src.height
        if (width <= 0 || height <= 0) return src
        val pixels = IntArray(width * height)
        src.getPixels(pixels, 0, width, 0, 0, width, height)
        val scratch = IntArray(width * height)
        repeat(passes.coerceAtLeast(1)) {
            boxBlurHorizontal(pixels, scratch, width, height, radius)
            boxBlurVertical(scratch, pixels, width, height, radius)
        }
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, width, 0, 0, width, height)
        return out
    }

    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
        val window = 2 * radius + 1
        for (y in 0 until height) {
            val row = y * width
            var a = 0
            var r = 0
            var g = 0
            var b = 0
            for (i in -radius..radius) {
                val p = src[row + i.coerceIn(0, width - 1)]
                a += (p ushr 24) and 0xFF
                r += (p shr 16) and 0xFF
                g += (p shr 8) and 0xFF
                b += p and 0xFF
            }
            for (x in 0 until width) {
                dst[row + x] = pack(a / window, r / window, g / window, b / window)
                val outPixel = src[row + (x - radius).coerceIn(0, width - 1)]
                val inPixel = src[row + (x + radius + 1).coerceIn(0, width - 1)]
                a += ((inPixel ushr 24) and 0xFF) - ((outPixel ushr 24) and 0xFF)
                r += ((inPixel shr 16) and 0xFF) - ((outPixel shr 16) and 0xFF)
                g += ((inPixel shr 8) and 0xFF) - ((outPixel shr 8) and 0xFF)
                b += (inPixel and 0xFF) - (outPixel and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
        val window = 2 * radius + 1
        for (x in 0 until width) {
            var a = 0
            var r = 0
            var g = 0
            var b = 0
            for (i in -radius..radius) {
                val p = src[i.coerceIn(0, height - 1) * width + x]
                a += (p ushr 24) and 0xFF
                r += (p shr 16) and 0xFF
                g += (p shr 8) and 0xFF
                b += p and 0xFF
            }
            for (y in 0 until height) {
                dst[y * width + x] = pack(a / window, r / window, g / window, b / window)
                val outPixel = src[(y - radius).coerceIn(0, height - 1) * width + x]
                val inPixel = src[(y + radius + 1).coerceIn(0, height - 1) * width + x]
                a += ((inPixel ushr 24) and 0xFF) - ((outPixel ushr 24) and 0xFF)
                r += ((inPixel shr 16) and 0xFF) - ((outPixel shr 16) and 0xFF)
                g += ((inPixel shr 8) and 0xFF) - ((outPixel shr 8) and 0xFF)
                b += (inPixel and 0xFF) - (outPixel and 0xFF)
            }
        }
    }

    private fun pack(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
}
