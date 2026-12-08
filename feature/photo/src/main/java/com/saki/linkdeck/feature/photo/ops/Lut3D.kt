// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ops

import kotlin.math.floor

/**
 * 3D 查找表（三线性插值）。
 *
 * 布局：index = ((b * size + g) * size + r) * 3，值域 0..1。
 * 用来烘焙无法用 4x5 矩阵表达的非线性 / 跨通道效果。
 */
class Lut3D(val size: Int, val data: FloatArray) {

    init {
        require(size >= 2) { "LUT size must be >= 2" }
        require(data.size == size * size * size * 3) { "LUT data size mismatch" }
    }

    /** 三线性插值采样，(r, g, b) 与结果都在 0..1。 */
    fun sample(r: Float, g: Float, b: Float, out: FloatArray) {
        val n = size
        val max = (n - 1).toFloat()
        val fr = r.coerceIn(0f, 1f) * max
        val fg = g.coerceIn(0f, 1f) * max
        val fb = b.coerceIn(0f, 1f) * max
        val r0 = floor(fr).toInt().coerceIn(0, n - 2)
        val g0 = floor(fg).toInt().coerceIn(0, n - 2)
        val b0 = floor(fb).toInt().coerceIn(0, n - 2)
        val dr = fr - r0
        val dg = fg - g0
        val db = fb - b0
        val r1 = r0 + 1
        val g1 = g0 + 1
        val b1 = b0 + 1
        var or = 0f
        var og = 0f
        var ob = 0f
        for (i in 0 until 8) {
            val ri = if (i and 1 == 0) r0 else r1
            val gi = if (i and 2 == 0) g0 else g1
            val bi = if (i and 4 == 0) b0 else b1
            val wr = if (i and 1 == 0) 1f - dr else dr
            val wg = if (i and 2 == 0) 1f - dg else dg
            val wb = if (i and 4 == 0) 1f - db else db
            val w = wr * wg * wb
            if (w == 0f) continue
            val base = ((bi * n + gi) * n + ri) * 3
            or += data[base] * w
            og += data[base + 1] * w
            ob += data[base + 2] * w
        }
        out[0] = or
        out[1] = og
        out[2] = ob
    }

    companion object {
        const val DEFAULT_SIZE = 17

        /** 用 [fn]（r, g, b, out）逐格烘焙一张表。 */
        fun build(
            size: Int = DEFAULT_SIZE,
            fn: (Float, Float, Float, FloatArray) -> Unit
        ): Lut3D {
            require(size >= 2) { "LUT size must be >= 2" }
            val data = FloatArray(size * size * size * 3)
            val out = FloatArray(3)
            val divisor = (size - 1).toFloat()
            var index = 0
            for (bi in 0 until size) {
                for (gi in 0 until size) {
                    for (ri in 0 until size) {
                        fn(ri / divisor, gi / divisor, bi / divisor, out)
                        data[index] = out[0]
                        data[index + 1] = out[1]
                        data[index + 2] = out[2]
                        index += 3
                    }
                }
            }
            return Lut3D(size, data)
        }

        fun identity(size: Int = DEFAULT_SIZE): Lut3D =
            build(size) { r, g, b, out ->
                out[0] = r
                out[1] = g
                out[2] = b
            }
    }
}
