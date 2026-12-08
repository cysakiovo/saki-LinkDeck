// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ops

import android.graphics.Bitmap
import kotlinx.coroutines.yield
import kotlin.math.min

/**
 * 调色渲染：纯 Kotlin 逐行处理。
 *
 * 预览（≤2MP）与导出（全分辨率）走同一套代码；每 [ROWS_PER_CHUNK] 行让出一次协程，
 * 进度按行上报、取消在行间生效。
 *
 * 所有权：不回收调用方传入的位图，只回收自己创建的中间位图。
 */
object ToneRenderer {

    private const val ROWS_PER_CHUNK = 32

    suspend fun render(
        source: Bitmap,
        passes: List<TonePass>,
        onProgress: (Float) -> Unit = {}
    ): Bitmap {
        if (passes.isEmpty()) return source
        var current = source
        var owned = false
        passes.forEachIndexed { index, pass ->
            val next = renderPass(current, pass) { step ->
                onProgress((index + step) / passes.size)
            }
            if (next !== current) {
                if (owned) current.recycle()
                current = next
                owned = true
            }
            yield()
        }
        onProgress(1f)
        return current
    }

    private suspend fun renderPass(
        source: Bitmap,
        pass: TonePass,
        onProgress: (Float) -> Unit
    ): Bitmap {
        if (pass is MatrixPass && ColorMatrixMath.isIdentity(pass.matrix)) {
            onProgress(1f)
            return source
        }
        val width = source.width
        val height = source.height
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val row = IntArray(width)
        val rgb = FloatArray(3)
        val lut = FloatArray(3)
        var y = 0
        while (y < height) {
            val end = min(height, y + ROWS_PER_CHUNK)
            for (line in y until end) {
                source.getPixels(row, 0, width, 0, line, width, 1)
                for (x in 0 until width) {
                    val c = row[x]
                    val a = c ushr 24
                    var r = ((c shr 16) and 0xFF) / 255f
                    var g = ((c shr 8) and 0xFF) / 255f
                    var b = (c and 0xFF) / 255f
                    when (pass) {
                        is MatrixPass -> {
                            ColorMatrixMath.applyTo(pass.matrix, r, g, b, rgb)
                            r = rgb[0]
                            g = rgb[1]
                            b = rgb[2]
                        }
                        is LutPass -> {
                            pass.lut.sample(r, g, b, lut)
                            val t = pass.intensity.coerceIn(0f, 1f)
                            r += (lut[0] - r) * t
                            g += (lut[1] - g) * t
                            b += (lut[2] - b) * t
                        }
                    }
                    row[x] = (a shl 24) or (toByte(r) shl 16) or (toByte(g) shl 8) or toByte(b)
                }
                out.setPixels(row, 0, width, 0, line, width, 1)
            }
            onProgress(end.toFloat() / height)
            yield()
        }
        return out
    }

    private fun toByte(v: Float): Int = (v * 255f + 0.5f).toInt().coerceIn(0, 255)
}
