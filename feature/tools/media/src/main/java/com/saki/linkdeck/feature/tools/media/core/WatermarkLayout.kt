// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import kotlin.math.min

/**
 * 文字水印布局。Media3 的 TextOverlay 固定以 TEXT_SIZE_PIXELS 排版，
 * 这里按输出高度换算缩放系数，修复旧项目固定 100px 字号在不同分辨率下失衡的问题。
 */
object WatermarkLayout {

    const val TEXT_SIZE_PIXELS: Float = 100f
    const val FRAME_MARGIN: Float = 0.94f
    const val MAX_WIDTH_FRACTION: Float = 0.9f
    const val MIN_SCALE: Float = 0.02f

    fun scale(sizeFraction: Float, outputHeight: Int, naturalTextWidthPx: Float, outputWidth: Int): Float {
        if (outputHeight <= 0) return MIN_SCALE
        val fraction = sizeFraction.coerceIn(0.01f, 0.5f)
        val base = fraction * outputHeight.toFloat() / TEXT_SIZE_PIXELS
        val limit = if (naturalTextWidthPx > 0f && outputWidth > 0) {
            MAX_WIDTH_FRACTION * outputWidth.toFloat() / naturalTextWidthPx
        } else {
            base
        }
        return min(base, limit).coerceAtLeast(MIN_SCALE)
    }

    /** 返回 [backgroundX, backgroundY, overlayX, overlayY]，均为 NDC（y 向上，(1,1) 为右上角）。 */
    fun anchors(position: WatermarkPosition, margin: Float = FRAME_MARGIN): FloatArray {
        return when (position) {
            WatermarkPosition.TOP_LEFT -> floatArrayOf(-margin, margin, -1f, 1f)
            WatermarkPosition.TOP_RIGHT -> floatArrayOf(margin, margin, 1f, 1f)
            WatermarkPosition.BOTTOM_LEFT -> floatArrayOf(-margin, -margin, -1f, -1f)
            WatermarkPosition.BOTTOM_RIGHT -> floatArrayOf(margin, -margin, 1f, -1f)
            WatermarkPosition.CENTER -> floatArrayOf(0f, 0f, 0f, 0f)
        }
    }
}
