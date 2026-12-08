// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import kotlin.math.cos
import kotlin.math.sin

/**
 * 调色矩阵（列主序 4x4，与 android.opengl.Matrix / Media3 GlMatrixTransformation 约定一致）。
 * 组合顺序：先亮度、再对比度、再饱和度、最后色相，即 M = H * S * C * B。
 */
object ColorMatrix {

    private const val LR = 0.299f
    private const val LG = 0.587f
    private const val LB = 0.114f

    fun identity(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f,
        0f, 0f, 1f, 0f,
        0f, 0f, 0f, 1f,
    )

    /** result = a * b（先应用 b，再应用 a），列主序。 */
    fun multiply(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(16)
        for (col in 0 until 4) {
            for (row in 0 until 4) {
                var sum = 0f
                for (k in 0 until 4) {
                    sum += a[row + 4 * k] * b[k + 4 * col]
                }
                out[row + 4 * col] = sum
            }
        }
        return out
    }

    /** 亮度：[-1, 1] 的加性偏移，映射到 ±0.5。 */
    fun brightness(value: Float): FloatArray {
        val m = identity()
        val offset = value.coerceIn(-1f, 1f) * 0.5f
        m[12] = offset
        m[13] = offset
        m[14] = offset
        return m
    }

    /** 对比度：围绕 0.5 的缩放。 */
    fun contrast(value: Float): FloatArray {
        val c = value.coerceIn(0f, 2f)
        val m = identity()
        m[0] = c
        m[5] = c
        m[10] = c
        m[12] = 0.5f * (1f - c)
        m[13] = 0.5f * (1f - c)
        m[14] = 0.5f * (1f - c)
        return m
    }

    /** 饱和度：1 为原样，0 为灰度。 */
    fun saturation(value: Float): FloatArray {
        val s = value.coerceIn(0f, 2f)
        val inv = 1f - s
        val m = identity()
        m[0] = LR * inv + s
        m[4] = LG * inv
        m[8] = LB * inv
        m[1] = LR * inv
        m[5] = LG * inv + s
        m[9] = LB * inv
        m[2] = LR * inv
        m[6] = LG * inv
        m[10] = LB * inv + s
        return m
    }

    /** 色相旋转（度），YIQ 空间旋转，灰度保持不变。 */
    fun hueRotation(degrees: Float): FloatArray {
        val rad = Math.toRadians(degrees.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        val m = identity()
        m[0] = LR + 0.701f * c + 0.168f * s
        m[1] = LR - LR * c - 0.328f * s
        m[2] = LR - LR * c + 1.250f * s
        m[4] = LG - LG * c + 0.330f * s
        m[5] = LG + 0.413f * c + 0.035f * s
        m[6] = LG - LG * c - 1.050f * s
        m[8] = LB - LB * c - 0.497f * s
        m[9] = LB - LB * c + 0.292f * s
        m[10] = LB + 0.886f * c - 0.203f * s
        return m
    }

    fun build(spec: ColorSpec): FloatArray {
        val b = brightness(spec.brightness)
        val c = contrast(spec.contrast)
        val s = saturation(spec.saturation)
        val h = hueRotation(spec.hueDegrees)
        return multiply(h, multiply(s, multiply(c, b)))
    }

    /** 把矩阵应用到不透明颜色，返回 [r, g, b]，供单测与预览使用。 */
    fun applyToRgb(m: FloatArray, r: Float, g: Float, b: Float): FloatArray = floatArrayOf(
        m[0] * r + m[4] * g + m[8] * b + m[12],
        m[1] * r + m[5] * g + m[9] * b + m[13],
        m[2] * r + m[6] * g + m[10] * b + m[14],
    )
}
