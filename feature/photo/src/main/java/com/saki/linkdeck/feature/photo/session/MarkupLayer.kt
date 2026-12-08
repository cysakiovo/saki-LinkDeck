// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.session

/** 归一化点：0..1，相对标记层绘制时的位图。 */
data class NormPoint(val x: Float, val y: Float)

enum class ShapeKind(val label: String) {
    Line("直线"),
    Rect("矩形"),
    Circle("圆"),
    Arrow("箭头")
}

enum class MosaicMode(val label: String) {
    Pixelate("像素化"),
    Blur("模糊")
}

/**
 * 标记层（纯数据，无平台依赖）。
 *
 * 坐标、线宽、字号全部归一化到 0..1（线宽与字号相对位图短边），
 * 因此同一套标记可以在预览位图与全分辨率导出位图上重放。
 */
sealed interface MarkupLayer {
    /** ARGB 颜色；实际不透明度 = 颜色 alpha × [opacity]。 */
    val color: Int

    /** 归一化线宽（相对位图短边）。 */
    val stroke: Float

    /** 不透明度 0..1。 */
    val opacity: Float

    val label: String

    /** 涂鸦：一条折线。 */
    data class Stroke(
        val points: List<NormPoint>,
        override val color: Int,
        override val stroke: Float,
        override val opacity: Float = 1f
    ) : MarkupLayer {
        override val label: String get() = "涂鸦"
    }

    /** 文字：[x] [y] 为基线起点，[size] 为归一化字号；字体只用系统字体族名。 */
    data class Text(
        val text: String,
        val x: Float,
        val y: Float,
        val size: Float,
        val family: String = FONT_SANS,
        val bold: Boolean = false,
        override val color: Int,
        override val opacity: Float = 1f
    ) : MarkupLayer {
        override val label: String get() = "文字「" + text.take(6) + "」"
        override val stroke: Float get() = 0f
    }

    /** 形状：直线 / 矩形 / 圆（内接于拖拽矩形的椭圆）/ 箭头。 */
    data class Shape(
        val kind: ShapeKind,
        val x0: Float,
        val y0: Float,
        val x1: Float,
        val y1: Float,
        override val color: Int,
        override val stroke: Float,
        override val opacity: Float = 1f,
        val filled: Boolean = false
    ) : MarkupLayer {
        override val label: String get() = kind.label
    }

    /** 马赛克：[strength] 0..1 决定像素块大小或模糊半径。 */
    data class Mosaic(
        val rect: NormalizedRect,
        val mode: MosaicMode,
        val strength: Float
    ) : MarkupLayer {
        override val label: String get() = "马赛克·" + mode.label
        override val color: Int get() = 0
        override val stroke: Float get() = 0f
        override val opacity: Float get() = 1f
    }

    companion object {
        const val FONT_SANS = "sans-serif"
        const val FONT_SERIF = "serif"
        const val FONT_MONO = "monospace"
    }
}
