// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ops

import com.saki.linkdeck.feature.photo.session.FilterPreset

/**
 * LUT 类滤镜：把非线性 / 跨通道效果烘成 3D LUT（默认 17^3）。
 *
 * 每个 LUT 只烘一次，之后缓存复用（预览与导出共用同一张表）。
 */
object LutFilters {

    private val cache = HashMap<FilterPreset, Lut3D>()

    /** 取（或烘）某个 LUT 类滤镜的查找表；非 LUT 类返回单位表。 */
    fun of(preset: FilterPreset): Lut3D = synchronized(cache) {
        cache.getOrPut(preset) {
            if (!preset.lut) {
                Lut3D.identity()
            } else {
                Lut3D.build { r, g, b, out ->
                    when (preset) {
                        FilterPreset.CrossProcess -> crossProcess(r, g, b, out)
                        else -> duotone(r, g, b, out)
                    }
                }
            }
        }
    }

    /**
     * 交叉冲印：各通道各自走 S 曲线，再做少量跨通道偏移（高光偏暖、暗部偏青）。
     */
    fun crossProcess(r: Float, g: Float, b: Float, out: FloatArray) {
        val nr = sCurve(r, 1.18f)
        val ng = sCurve(g, 1.05f)
        val nb = sCurve(b, 1.25f)
        out[0] = clamp(nr + 0.06f * (ng - nb) + 0.02f)
        out[1] = clamp(ng + 0.03f * (nb - nr))
        out[2] = clamp(nb - 0.05f * (nr - ng) - 0.03f)
    }

    /** 双色调：按亮度在「深海军蓝 → 暖奶油色」之间插值。 */
    fun duotone(r: Float, g: Float, b: Float, out: FloatArray) {
        val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val t = sCurve(luma, 1.20f)
        out[0] = 0.10f + (0.98f - 0.10f) * t
        out[1] = 0.12f + (0.86f - 0.12f) * t
        out[2] = 0.32f + (0.60f - 0.32f) * t
    }

    /** smoothstep 与线性按 gain 混合；gain = 1 时是线性，gain > 1 加重 S 形。 */
    private fun sCurve(v: Float, gain: Float): Float {
        val x = v.coerceIn(0f, 1f)
        val smooth = x * x * (3f - 2f * x)
        val k = (gain - 1f).coerceIn(0f, 1f)
        return clamp(x + (smooth - x) * k)
    }

    private fun clamp(v: Float): Float = v.coerceIn(0f, 1f)
}
