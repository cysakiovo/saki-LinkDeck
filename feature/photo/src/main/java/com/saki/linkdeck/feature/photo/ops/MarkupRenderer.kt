// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ops

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.saki.linkdeck.feature.photo.session.MarkupGeometry
import com.saki.linkdeck.feature.photo.session.MarkupLayer
import com.saki.linkdeck.feature.photo.session.MosaicMode
import com.saki.linkdeck.feature.photo.session.ShapeKind
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 标记层渲染：把一个 [MarkupLayer] 画到源位图的拷贝上。
 *
 * 坐标、线宽、字号全部归一化（相对图片短边 / 宽高），所以同一份标记数据在预览位图
 * 与导出位图上画出来位置一致。
 *
 * 文字只用系统字体族名（sans-serif / serif / monospace），不内置字体文件。
 *
 * 所有权：不回收调用方传入的位图；返回值总是新位图（拷贝失败时返回源位图本身）。
 */
object MarkupRenderer {

    private const val ARROW_HEAD_RADIANS = 0.45f
    private const val ARROW_HEAD_FACTOR = 4f
    private const val MIN_ARROW_HEAD = 6f
    private const val BLUR_DIVISOR = 40f
    private const val MIN_BLOCK = 2

    fun render(
        source: Bitmap,
        layer: MarkupLayer,
        onProgress: (Float) -> Unit = {}
    ): Bitmap {
        val out = source.copy(Bitmap.Config.ARGB_8888, true) ?: return source
        val canvas = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        when (layer) {
            is MarkupLayer.Stroke -> drawStroke(canvas, layer, w, h)
            is MarkupLayer.Text -> drawText(canvas, layer, w, h)
            is MarkupLayer.Shape -> drawShape(canvas, layer, w, h)
            is MarkupLayer.Mosaic -> drawMosaic(canvas, source, layer)
        }
        onProgress(1f)
        return out
    }

    private fun strokePaint(color: Int, opacity: Float, width: Float): Paint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.color = color
        alpha = (opacity.coerceIn(0f, 1f) * 255f).roundToInt()
    }

    private fun drawStroke(canvas: Canvas, layer: MarkupLayer.Stroke, w: Float, h: Float) {
        if (layer.points.isEmpty()) return
        val paint = strokePaint(layer.color, layer.opacity, MarkupGeometry.strokePx(layer.stroke, w, h))
        val first = layer.points.first()
        if (layer.points.size == 1) {
            canvas.drawPoint(first.x * w, first.y * h, paint)
            return
        }
        val path = Path()
        path.moveTo(first.x * w, first.y * h)
        for (i in 1 until layer.points.size) {
            val p = layer.points[i]
            path.lineTo(p.x * w, p.y * h)
        }
        canvas.drawPath(path, paint)
    }

    private fun drawText(canvas: Canvas, layer: MarkupLayer.Text, w: Float, h: Float) {
        if (layer.text.isEmpty()) return
        val size = MarkupGeometry.textSizePx(layer.size, w, h)
        val paint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
            color = layer.color
            alpha = (layer.opacity.coerceIn(0f, 1f) * 255f).roundToInt()
            textSize = size
            typeface = Typeface.create(layer.family, if (layer.bold) Typeface.BOLD else Typeface.NORMAL)
        }
        canvas.drawText(layer.text, layer.x * w, layer.y * h + size * 0.85f, paint)
    }

    private fun drawShape(canvas: Canvas, layer: MarkupLayer.Shape, w: Float, h: Float) {
        val x0 = layer.x0 * w
        val y0 = layer.y0 * h
        val x1 = layer.x1 * w
        val y1 = layer.y1 * h
        val paint = strokePaint(layer.color, layer.opacity, MarkupGeometry.strokePx(layer.stroke, w, h))
        when (layer.kind) {
            ShapeKind.Line -> canvas.drawLine(x0, y0, x1, y1, paint)
            ShapeKind.Arrow -> drawArrow(canvas, x0, y0, x1, y1, paint)
            ShapeKind.Rect, ShapeKind.Circle -> {
                val rect = RectF(min(x0, x1), min(y0, y1), max(x0, x1), max(y0, y1))
                if (layer.filled) paint.style = Paint.Style.FILL
                if (layer.kind == ShapeKind.Rect) {
                    canvas.drawRect(rect, paint)
                } else {
                    canvas.drawOval(rect, paint)
                }
            }
        }
    }

    private fun drawArrow(
        canvas: Canvas,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        paint: Paint
    ) {
        canvas.drawLine(x0, y0, x1, y1, paint)
        val dx = x1 - x0
        val dy = y1 - y0
        if (sqrt(dx * dx + dy * dy) < 1f) return
        val head = max(MIN_ARROW_HEAD, paint.strokeWidth * ARROW_HEAD_FACTOR)
        val angle = atan2(dy, dx)
        for (sign in intArrayOf(1, -1)) {
            val a = angle + sign * ARROW_HEAD_RADIANS
            canvas.drawLine(x1, y1, x1 - cos(a) * head, y1 - sin(a) * head, paint)
        }
    }

    private fun drawMosaic(canvas: Canvas, source: Bitmap, layer: MarkupLayer.Mosaic) {
        val rect = layer.rect.toPixelRect(source.width, source.height)
        val rw = rect.width
        val rh = rect.height
        val strength = layer.strength.coerceIn(0f, 1f)
        if (rw <= 0 || rh <= 0 || strength <= 0f) return
        val region = Bitmap.createBitmap(source, rect.left, rect.top, rw, rh)
        val shortSide = min(rw, rh)
        val dst = Rect(rect.left, rect.top, rect.right, rect.bottom)
        when (layer.mode) {
            MosaicMode.Pixelate -> {
                val block = max(MIN_BLOCK, (shortSide * strength / 8f).roundToInt())
                val sw = max(1, rw / block)
                val sh = max(1, rh / block)
                val small = Bitmap.createScaledBitmap(region, sw, sh, false)
                if (small !== region) region.recycle()
                val paint = Paint().apply {
                    isAntiAlias = false
                    isFilterBitmap = false
                }
                canvas.drawBitmap(small, Rect(0, 0, sw, sh), dst, paint)
                small.recycle()
            }
            MosaicMode.Blur -> {
                val factor = max(2f, shortSide * strength / BLUR_DIVISOR)
                val sw = max(1, (rw / factor).roundToInt())
                val sh = max(1, (rh / factor).roundToInt())
                val small = Bitmap.createScaledBitmap(region, sw, sh, true)
                if (small !== region) region.recycle()
                boxBlur(small, max(1, min(sw, sh) / 8))
                val paint = Paint().apply {
                    isAntiAlias = true
                    isFilterBitmap = true
                }
                canvas.drawBitmap(small, Rect(0, 0, sw, sh), dst, paint)
                small.recycle()
            }
        }
    }

    /** 一次横向 + 一次纵向的盒式模糊（滑动窗口和，O(w*h)）。 */
    private fun boxBlur(bitmap: Bitmap, radius: Int) {
        if (radius < 1) return
        val w = bitmap.width
        val h = bitmap.height
        if (w < 2 || h < 2) return
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        blurRows(pixels, tmp, w, h, radius)
        blurColumns(tmp, pixels, w, h, radius)
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    private fun blurRows(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
        val window = radius * 2 + 1
        for (y in 0 until h) {
            val base = y * w
            var sr = 0
            var sg = 0
            var sb = 0
            for (x in -radius..radius) {
                val c = src[base + x.coerceIn(0, w - 1)]
                sr += (c shr 16) and 0xFF
                sg += (c shr 8) and 0xFF
                sb += c and 0xFF
            }
            for (x in 0 until w) {
                dst[base + x] = (0xFF shl 24) or ((sr / window) shl 16) or
                    ((sg / window) shl 8) or (sb / window)
                val add = src[base + (x + radius + 1).coerceAtMost(w - 1)]
                val sub = src[base + (x - radius).coerceAtLeast(0)]
                sr += ((add shr 16) and 0xFF) - ((sub shr 16) and 0xFF)
                sg += ((add shr 8) and 0xFF) - ((sub shr 8) and 0xFF)
                sb += (add and 0xFF) - (sub and 0xFF)
            }
        }
    }

    private fun blurColumns(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
        val window = radius * 2 + 1
        for (x in 0 until w) {
            var sr = 0
            var sg = 0
            var sb = 0
            for (y in -radius..radius) {
                val c = src[y.coerceIn(0, h - 1) * w + x]
                sr += (c shr 16) and 0xFF
                sg += (c shr 8) and 0xFF
                sb += c and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] = (0xFF shl 24) or ((sr / window) shl 16) or
                    ((sg / window) shl 8) or (sb / window)
                val add = src[(y + radius + 1).coerceAtMost(h - 1) * w + x]
                val sub = src[(y - radius).coerceAtLeast(0) * w + x]
                sr += ((add shr 16) and 0xFF) - ((sub shr 16) and 0xFF)
                sg += ((add shr 8) and 0xFF) - ((sub shr 8) and 0xFF)
                sb += (add and 0xFF) - (sub and 0xFF)
            }
        }
    }
}
