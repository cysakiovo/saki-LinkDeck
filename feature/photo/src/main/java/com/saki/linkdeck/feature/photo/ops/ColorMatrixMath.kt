// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ops

import com.saki.linkdeck.feature.photo.session.AdjustParams
import com.saki.linkdeck.feature.photo.session.FilterPreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * 纯 Kotlin 的 4x5 颜色矩阵（行主序，20 个 float）。
 *
 * 通道与平移都用 0..1 的非预乘浮点表示，避免平台滤镜在「平移列是 0..1 还是 0..255」
 * 上的歧义；预览与导出走同一套代码，结果确定、可单测。
 */
object ColorMatrixMath {

    const val SIZE = 20

    private const val LUMA_R = 0.2126f
    private const val LUMA_G = 0.7152f
    private const val LUMA_B = 0.0722f
    private const val EPSILON = 1e-6f

    fun identity(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    /** 先应用 [first]、再应用 [second] 的复合矩阵。 */
    fun concat(first: FloatArray, second: FloatArray): FloatArray {
        val out = FloatArray(SIZE)
        for (row in 0 until 4) {
            val r = row * 5
            for (col in 0 until 5) {
                var sum = if (col == 4) second[r + 4] else 0f
                for (j in 0 until 4) sum += second[r + j] * first[j * 5 + col]
                out[r + col] = sum
            }
        }
        return out
    }

    /** 按顺序复合（先 [matrices] 的第 0 个，最后一个）。 */
    fun concatAll(vararg matrices: FloatArray): FloatArray {
        var acc = identity()
        for (m in matrices) acc = concat(acc, m)
        return acc
    }

    /** 强度：identity 与 [m] 按 [t]（0..1）线性混合。 */
    fun blend(m: FloatArray, t: Float): FloatArray {
        val k = t.coerceIn(0f, 1f)
        val out = FloatArray(SIZE)
        for (i in 0 until SIZE) out[i] = identity()[i] * (1f - k) + m[i] * k
        return out
    }

    fun isIdentity(m: FloatArray): Boolean {
        if (m.size != SIZE) return false
        val id = identity()
        for (i in 0 until SIZE) if (kotlin.math.abs(m[i] - id[i]) > EPSILON) return false
        return true
    }

    fun scale(r: Float, g: Float, b: Float): FloatArray {
        val out = identity()
        out[0] = r
        out[6] = g
        out[12] = b
        return out
    }

    fun translate(r: Float, g: Float, b: Float): FloatArray {
        val out = identity()
        out[4] = r
        out[9] = g
        out[14] = b
        return out
    }

    /** 饱和度：s = 0 灰度，s = 1 原样，s > 1 更鲜艳。 */
    fun saturation(s: Float): FloatArray {
        val inv = 1f - s
        return floatArrayOf(
            LUMA_R * inv + s, LUMA_G * inv, LUMA_B * inv, 0f, 0f,
            LUMA_R * inv, LUMA_G * inv + s, LUMA_B * inv, 0f, 0f,
            LUMA_R * inv, LUMA_G * inv, LUMA_B * inv + s, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    }

    /**
     * 色相旋转：绕灰轴转 [degrees] 度（保留灰阶，每行系数和为 1）。
     */
    fun hueRotate(degrees: Float): FloatArray {
        val rad = degrees * PI / 180.0
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        val out = identity()
        out[0] = 0.213f + c * 0.787f - s * 0.213f
        out[1] = 0.715f - c * 0.715f - s * 0.715f
        out[2] = 0.072f - c * 0.072f + s * 0.928f
        out[5] = 0.213f - c * 0.213f + s * 0.143f
        out[6] = 0.715f + c * 0.285f + s * 0.140f
        out[7] = 0.072f - c * 0.072f - s * 0.283f
        out[10] = 0.213f - c * 0.213f - s * 0.787f
        out[11] = 0.715f - c * 0.715f + s * 0.715f
        out[12] = 0.072f + c * 0.928f + s * 0.072f
        return out
    }

    /** 对比度：围绕中灰 0.5 缩放，c = 0 原样。 */
    fun contrast(c: Float): FloatArray {
        val k = 1f + c
        val t = -0.5f * c
        return concat(scale(k, k, k), translate(t, t, t))
    }

    /** 亮度：整体平移，b = 0 原样，b = 1 约 +0.5。 */
    fun brightness(b: Float): FloatArray = translate(b * 0.5f, b * 0.5f, b * 0.5f)

    /** 曝光：2^(2e) 倍缩放，e = 0 原样。 */
    fun exposure(e: Float): FloatArray {
        val k = 2f.pow(2f * e.coerceIn(-1f, 1f))
        return scale(k, k, k)
    }

    /** 色温：t > 0 偏暖（红升蓝降），t < 0 偏冷。 */
    fun temperature(t: Float): FloatArray {
        val v = t.coerceIn(-1f, 1f)
        return concat(
            scale(1f + 0.10f * v, 1f, 1f - 0.10f * v),
            translate(0.03f * v, 0f, -0.03f * v)
        )
    }

    /** 色调：t > 0 偏品红，t < 0 偏绿。 */
    fun tint(t: Float): FloatArray {
        val v = t.coerceIn(-1f, 1f)
        return translate(0.04f * v, -0.06f * v, 0.02f * v)
    }

    /**
     * 基础调色合成：曝光 → 亮度 → 对比度 → 色温 → 色调 → 饱和度 → 色相。
     * 全部为中性值时返回单位矩阵。
     */
    fun adjust(p: AdjustParams): FloatArray {
        if (p.isNeutral) return identity()
        val q = p.clamped()
        return concatAll(
            exposure(q.exposure),
            brightness(q.brightness),
            contrast(q.contrast),
            temperature(q.temperature),
            tint(q.tint),
            saturation(1f + q.saturation),
            hueRotate(q.hue)
        )
    }

    /**
     * 预设滤镜的矩阵；LUT 类（[FilterPreset.lut] 为 true）返回 null，由 [LutFilters] 处理。
     */
    fun preset(preset: FilterPreset): FloatArray? {
        if (preset.lut) return null
        return when (preset) {
            FilterPreset.Mono -> concat(saturation(0f), contrast(0.1f))
            FilterPreset.Sepia -> sepia()
            FilterPreset.Cool -> concat(
                scale(0.95f, 1f, 1.08f),
                translate(-0.01f, 0f, 0.02f)
            )
            FilterPreset.Warm -> concat(
                scale(1.08f, 1f, 0.92f),
                translate(0.02f, 0f, -0.02f)
            )
            FilterPreset.Vivid -> concat(saturation(0.35f), contrast(0.15f))
            FilterPreset.Soft -> concat(saturation(-0.15f), contrast(-0.10f))
            FilterPreset.Film -> concatAll(
                saturation(-0.10f),
                contrast(0.12f),
                translate(0.01f, 0f, 0.02f)
            )
            FilterPreset.Punch -> concat(contrast(0.25f), saturation(0.20f))
            FilterPreset.Fade -> concat(contrast(-0.20f), translate(0.06f, 0.06f, 0.06f))
            FilterPreset.Invert -> floatArrayOf(
                -1f, 0f, 0f, 0f, 1f,
                0f, -1f, 0f, 0f, 1f,
                0f, 0f, -1f, 0f, 1f,
                0f, 0f, 0f, 1f, 0f
            )
            FilterPreset.Nostalgia -> concatAll(sepia(), contrast(0.10f), saturation(0.85f))
            FilterPreset.Sunset -> concat(
                scale(1.10f, 0.98f, 0.85f),
                translate(0.03f, 0f, -0.02f)
            )
            FilterPreset.Forest -> concat(
                scale(0.92f, 1.06f, 0.90f),
                translate(0f, 0.01f, 0f)
            )
            FilterPreset.Night -> concatAll(
                scale(0.88f, 0.94f, 1.12f),
                translate(-0.02f, -0.01f, 0.03f),
                contrast(0.05f)
            )
            FilterPreset.Yellowed -> concatAll(
                scale(1.06f, 1.02f, 0.82f),
                translate(0.02f, 0.01f, -0.03f),
                saturation(-0.15f)
            )
            FilterPreset.Teal -> concatAll(
                scale(1.06f, 0.98f, 1.05f),
                contrast(0.08f),
                saturation(0.10f)
            )
            FilterPreset.CrossProcess, FilterPreset.Duotone -> null
        }
    }

    private fun sepia(): FloatArray = floatArrayOf(
        0.393f, 0.769f, 0.189f, 0f, 0f,
        0.349f, 0.686f, 0.168f, 0f, 0f,
        0.272f, 0.534f, 0.131f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    /**
     * 把矩阵作用到 (r, g, b)（0..1）上，结果写进 [out] 的前 3 位。
     * [out] 至少 3 个元素；alpha 不参与。
     */
    fun applyTo(m: FloatArray, r: Float, g: Float, b: Float, out: FloatArray) {
        out[0] = m[0] * r + m[1] * g + m[2] * b + m[4]
        out[1] = m[5] * r + m[6] * g + m[7] * b + m[9]
        out[2] = m[10] * r + m[11] * g + m[12] * b + m[14]
    }
}
