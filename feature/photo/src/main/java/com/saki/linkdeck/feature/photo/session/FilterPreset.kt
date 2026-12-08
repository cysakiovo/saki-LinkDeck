// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.session

/**
 * 预设滤镜（共 18 个，上限 20）。
 *
 * 矩阵类滤镜的矩阵在 ops/ColorMatrixMath.preset() 里给出；
 * [lut] 为 true 的滤镜用 3D LUT 实现（见 ops/LutFilters）。
 */
enum class FilterPreset(val label: String, val lut: Boolean = false) {
    Mono("黑白"),
    Sepia("复古"),
    Cool("冷调"),
    Warm("暖调"),
    Vivid("鲜艳"),
    Soft("柔和"),
    Film("胶片"),
    Punch("反差"),
    Fade("褪色"),
    Invert("负片"),
    Nostalgia("怀旧"),
    Sunset("日落"),
    Forest("森林"),
    Night("夜拍"),
    Yellowed("泛黄"),
    Teal("青橙"),
    CrossProcess("交叉冲印", lut = true),
    Duotone("双色调", lut = true)
}
