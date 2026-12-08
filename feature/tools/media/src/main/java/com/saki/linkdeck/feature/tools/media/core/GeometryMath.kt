// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 几何计算：裁切 NDC、旋转、目标高度、输出尺寸（全部偶数对齐）。 */
object GeometryMath {

    const val MIN_NDC_SPAN: Float = 0.02f

    fun even(value: Int): Int {
        val safe = value.coerceAtLeast(2)
        return if (safe % 2 == 0) safe else safe + 1
    }

    /** 返回 [left, right, bottom, top]（NDC），顺序与 Media3 Crop(left, right, bottom, top) 一致。 */
    fun cropToNdc(rect: CropRect): FloatArray {
        val rawLeft = (-1f + 2f * rect.left).coerceIn(-1f, 1f)
        val rawRight = (-1f + 2f * rect.right).coerceIn(-1f, 1f)
        val rawBottom = (1f - 2f * rect.bottom).coerceIn(-1f, 1f)
        val rawTop = (1f - 2f * rect.top).coerceIn(-1f, 1f)
        val l = min(rawLeft, rawRight)
        val r = max(rawLeft, rawRight)
        val b = min(rawBottom, rawTop)
        val t = max(rawBottom, rawTop)
        val spanH = r - l
        val spanV = t - b
        val outLeft: Float
        val outRight: Float
        val outBottom: Float
        val outTop: Float
        if (spanH < MIN_NDC_SPAN) {
            val mid = (l + r) / 2f
            outLeft = (mid - MIN_NDC_SPAN / 2f).coerceAtLeast(-1f)
            outRight = (mid + MIN_NDC_SPAN / 2f).coerceAtMost(1f)
        } else {
            outLeft = l
            outRight = r
        }
        if (spanV < MIN_NDC_SPAN) {
            val mid = (b + t) / 2f
            outBottom = (mid - MIN_NDC_SPAN / 2f).coerceAtLeast(-1f)
            outTop = (mid + MIN_NDC_SPAN / 2f).coerceAtMost(1f)
        } else {
            outBottom = b
            outTop = t
        }
        return floatArrayOf(outLeft, outRight, outBottom, outTop)
    }

    fun croppedSize(sourceWidth: Int, sourceHeight: Int, rect: CropRect): Pair<Int, Int> {
        val w = (sourceWidth * rect.widthFraction).roundToInt()
        val h = (sourceHeight * rect.heightFraction).roundToInt()
        return Pair(even(w), even(h))
    }

    fun applyRotation(width: Int, height: Int, quarterTurns: Int): Pair<Int, Int> {
        val turns = ((quarterTurns % 4) + 4) % 4
        return if (turns % 2 == 1) Pair(height, width) else Pair(width, height)
    }

    fun rotationDegrees(quarterTurns: Int): Float = (((quarterTurns % 4) + 4) % 4) * 90f

    fun scaledToHeight(width: Int, height: Int, targetHeight: Int): Pair<Int, Int> {
        if (targetHeight <= 0 || height <= 0 || width <= 0) return Pair(width, height)
        val scale = targetHeight.toFloat() / height.toFloat()
        val w = (width * scale).roundToInt()
        return Pair(even(w), even(targetHeight))
    }

    fun outputSize(sourceWidth: Int, sourceHeight: Int, spec: EditSpec): Pair<Int, Int> {
        val cropped = croppedSize(sourceWidth, sourceHeight, spec.crop)
        val rotated = applyRotation(cropped.first, cropped.second, spec.rotationQuarterTurns)
        return scaledToHeight(rotated.first, rotated.second, spec.targetHeight)
    }

    fun aspectRatio(width: Int, height: Int): Float =
        if (height <= 0) 0f else width.toFloat() / height.toFloat()
}
