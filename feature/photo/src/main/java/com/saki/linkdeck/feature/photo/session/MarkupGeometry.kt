// Modified by saki-LinkDeck, 2026-12-08: 新增模块
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.session

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * 标记层几何：包围盒与命中测试（纯 Kotlin，便于 JVM 单测）。
 *
 * 全部在归一化坐标系里算，不碰平台字体度量：
 * 文字宽度按「字数 × 字号 × 0.6」估算。
 */
object MarkupGeometry {

    /** 命中容差（归一化）。 */
    const val DEFAULT_TOLERANCE = 0.02f

    private const val TEXT_WIDTH_FACTOR = 0.6f
    private const val EPSILON = 1e-6f

    fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)

    fun point(x: Float, y: Float): NormPoint = NormPoint(clamp01(x), clamp01(y))

    fun rectOf(x0: Float, y0: Float, x1: Float, y1: Float): NormalizedRect =
        NormalizedRect(min(x0, x1), min(y0, y1), max(x0, x1), max(y0, y1))

    /** 文字宽度估算（归一化）。 */
    fun textWidth(text: String, size: Float): Float = text.length * size * TEXT_WIDTH_FACTOR

    /** 归一化线宽换算成像素：stroke × 位图短边，至少 1 像素。 */
    fun strokePx(stroke: Float, width: Float, height: Float): Float =
        max(1f, stroke * min(width, height))

    /** 归一化字号换算成像素：size × 位图短边，至少 8 像素。 */
    fun textSizePx(size: Float, width: Float, height: Float): Float =
        max(8f, size * min(width, height))

    /** 包围盒（含线宽外扩；文字按基线与字号估算）。 */
    fun bounds(layer: MarkupLayer): NormalizedRect = when (layer) {
        is MarkupLayer.Stroke -> {
            if (layer.points.isEmpty()) {
                NormalizedRect(0f, 0f, 0f, 0f)
            } else {
                var left = Float.MAX_VALUE
                var top = Float.MAX_VALUE
                var right = -Float.MAX_VALUE
                var bottom = -Float.MAX_VALUE
                for (p in layer.points) {
                    left = min(left, p.x)
                    top = min(top, p.y)
                    right = max(right, p.x)
                    bottom = max(bottom, p.y)
                }
                val pad = layer.stroke / 2f
                NormalizedRect(left - pad, top - pad, right + pad, bottom + pad)
            }
        }
        is MarkupLayer.Text -> {
            val width = textWidth(layer.text, layer.size)
            NormalizedRect(
                layer.x,
                layer.y - layer.size,
                layer.x + width,
                layer.y + layer.size * 0.25f
            )
        }
        is MarkupLayer.Shape -> {
            val pad = layer.stroke / 2f
            val r = rectOf(layer.x0, layer.y0, layer.x1, layer.y1)
            NormalizedRect(r.left - pad, r.top - pad, r.right + pad, r.bottom + pad)
        }
        is MarkupLayer.Mosaic -> layer.rect.sanitized()
    }

    /** 点 (x, y) 是否命中该图层。 */
    fun hitTest(
        layer: MarkupLayer,
        x: Float,
        y: Float,
        tolerance: Float = DEFAULT_TOLERANCE
    ): Boolean = when (layer) {
        is MarkupLayer.Stroke -> {
            val reach = layer.stroke / 2f + tolerance
            var hit = false
            for (i in layer.points.indices) {
                val p = layer.points[i]
                val q = if (i == 0) p else layer.points[i - 1]
                if (distance(x, y, q.x, q.y, p.x, p.y) <= reach) {
                    hit = true
                    break
                }
            }
            hit
        }
        is MarkupLayer.Text -> contains(bounds(layer), x, y, tolerance)
        is MarkupLayer.Shape -> shapeHit(layer, x, y, tolerance)
        is MarkupLayer.Mosaic -> contains(layer.rect.sanitized(), x, y, tolerance)
    }

    /** 点到线段的距离。 */
    fun distance(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared <= EPSILON) return sqrt((px - ax) * (px - ax) + (py - ay) * (py - ay))
        val t = (((px - ax) * dx + (py - ay) * dy) / lengthSquared).coerceIn(0f, 1f)
        val cx = ax + t * dx
        val cy = ay + t * dy
        return sqrt((px - cx) * (px - cx) + (py - cy) * (py - cy))
    }

    /** 点到矩形边框的有符号距离：内部为负，外部为正。 */
    fun distanceToRect(x: Float, y: Float, rect: NormalizedRect): Float {
        val dx = max(max(rect.left - x, x - rect.right), 0f)
        val dy = max(max(rect.top - y, y - rect.bottom), 0f)
        if (dx > 0f || dy > 0f) return sqrt(dx * dx + dy * dy)
        val inner = min(min(x - rect.left, rect.right - x), min(y - rect.top, rect.bottom - y))
        return -inner
    }

    fun contains(rect: NormalizedRect, x: Float, y: Float, tolerance: Float = 0f): Boolean =
        x >= rect.left - tolerance && x <= rect.right + tolerance &&
            y >= rect.top - tolerance && y <= rect.bottom + tolerance

    private fun shapeHit(layer: MarkupLayer.Shape, x: Float, y: Float, tolerance: Float): Boolean {
        val reach = layer.stroke / 2f + tolerance
        val rect = rectOf(layer.x0, layer.y0, layer.x1, layer.y1)
        return when (layer.kind) {
            ShapeKind.Line, ShapeKind.Arrow ->
                distance(x, y, layer.x0, layer.y0, layer.x1, layer.y1) <= reach
            ShapeKind.Rect ->
                if (layer.filled) contains(rect, x, y, tolerance)
                else abs(distanceToRect(x, y, rect)) <= reach
            ShapeKind.Circle -> {
                val cx = (rect.left + rect.right) / 2f
                val cy = (rect.top + rect.bottom) / 2f
                val rx = max(rect.width / 2f, EPSILON)
                val ry = max(rect.height / 2f, EPSILON)
                val nx = (x - cx) / rx
                val ny = (y - cy) / ry
                val v = nx * nx + ny * ny
                if (layer.filled) {
                    v <= 1f + tolerance / max(rx, ry)
                } else {
                    abs(sqrt(v) - 1f) * min(rx, ry) <= reach
                }
            }
        }
    }
}
