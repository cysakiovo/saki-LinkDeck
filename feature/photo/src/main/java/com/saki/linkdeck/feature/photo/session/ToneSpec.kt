// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.session

/**
 * 基础调色参数（纯数据，无平台依赖）。
 *
 * 除 [hue] 为角度（-180..180）外，其余都归一到 -1..1：
 * 0 表示不变，正负分别向两个方向推。
 */
data class AdjustParams(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val hue: Float = 0f,
    val exposure: Float = 0f,
    val temperature: Float = 0f,
    val tint: Float = 0f
) {
    val isNeutral: Boolean
        get() = brightness == 0f && contrast == 0f && saturation == 0f &&
            hue == 0f && exposure == 0f && temperature == 0f && tint == 0f

    fun clamped(): AdjustParams = copy(
        brightness = brightness.coerceIn(-1f, 1f),
        contrast = contrast.coerceIn(-1f, 1f),
        saturation = saturation.coerceIn(-1f, 1f),
        hue = hue.coerceIn(-180f, 180f),
        exposure = exposure.coerceIn(-1f, 1f),
        temperature = temperature.coerceIn(-1f, 1f),
        tint = tint.coerceIn(-1f, 1f)
    )

    companion object {
        val Neutral = AdjustParams()
    }
}

/** 调色链上的一步：基础调色或预设滤镜。 */
sealed interface ToneSpec {
    val label: String

    /** 基础调色：七项参数合成一个颜色矩阵。 */
    data class Adjust(val params: AdjustParams) : ToneSpec {
        override val label: String get() = "基础调色"
    }

    /** 预设滤镜：[intensity] 为强度 0..1。 */
    data class Preset(val filter: FilterPreset, val intensity: Float = 1f) : ToneSpec {
        override val label: String get() = filter.label
    }
}
