// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** [MarkupGeometry] 的归一化坐标、像素换算与命中判定单测：纯 Kotlin，无 Android 依赖。 */
class MarkupGeometryTest {

    private val delta = 1e-4f
    private val red = 0xFFFF0000.toInt()

    private fun stroke(points: List<NormPoint>, width: Float = 0.02f) =
        MarkupLayer.Stroke(points, red, width)

    @Test
    fun clamp01AndPointKeepCoordinatesInRange() {
        assertEquals(0f, MarkupGeometry.clamp01(-0.5f), 0f)
        assertEquals(1f, MarkupGeometry.clamp01(1.5f), 0f)
        assertEquals(0.25f, MarkupGeometry.clamp01(0.25f), 0f)
        assertEquals(NormPoint(0f, 1f), MarkupGeometry.point(-1f, 2f))
        assertEquals(NormPoint(0.5f, 0.5f), MarkupGeometry.point(0.5f, 0.5f))
    }

    @Test
    fun rectOfNormalisesReversedCorners() {
        val rect = MarkupGeometry.rectOf(0.8f, 0.6f, 0.2f, 0.1f)
        assertEquals(0.2f, rect.left, delta)
        assertEquals(0.1f, rect.top, delta)
        assertEquals(0.8f, rect.right, delta)
        assertEquals(0.6f, rect.bottom, delta)
        assertEquals(0.6f, rect.width, delta)
        assertEquals(0.5f, rect.height, delta)
    }

    @Test
    fun strokeAndTextSizeScaleWithShortEdge() {
        assertEquals(16f, MarkupGeometry.strokePx(0.02f, 1000f, 800f), delta)
        assertEquals(4f, MarkupGeometry.strokePx(0.02f, 300f, 200f), delta)
        assertEquals(1f, MarkupGeometry.strokePx(0.0001f, 1000f, 800f), delta)
        assertEquals(30f, MarkupGeometry.strokePx(0.05f, 600f, 1200f), delta)
        assertEquals(40f, MarkupGeometry.textSizePx(0.05f, 1000f, 800f), delta)
        assertEquals(8f, MarkupGeometry.textSizePx(0.05f, 100f, 80f), delta)
    }

    @Test
    fun textWidthUsesFixedFactor() {
        assertEquals(0.6f * 0.05f * 4, MarkupGeometry.textWidth("abcd", 0.05f), delta)
        assertEquals(0f, MarkupGeometry.textWidth("", 0.05f), 0f)
    }

    @Test
    fun distanceHandlesDegenerateAndClampedSegments() {
        assertEquals(1f, MarkupGeometry.distance(0f, 0f, 1f, 0f, 1f, 0f), delta)
        assertEquals(0.5f, MarkupGeometry.distance(0.4f, 0.3f, 0f, 0f, 0f, 0f), delta)
        assertEquals(0.5f, MarkupGeometry.distance(0.5f, 0.5f, 0f, 0f, 1f, 0f), delta)
        assertEquals(2f, MarkupGeometry.distance(3f, 0f, 0f, 0f, 1f, 0f), delta)
        assertEquals(3f, MarkupGeometry.distance(-3f, 0f, 0f, 0f, 1f, 0f), delta)
    }

    @Test
    fun distanceToRectIsNegativeInside() {
        val rect = NormalizedRect(0.2f, 0.2f, 0.8f, 0.8f)
        assertEquals(0.1f, MarkupGeometry.distanceToRect(0.1f, 0.5f, rect), delta)
        assertEquals(-0.1f, MarkupGeometry.distanceToRect(0.3f, 0.5f, rect), delta)
        assertEquals(0f, MarkupGeometry.distanceToRect(0.2f, 0.5f, rect), delta)
    }

    @Test
    fun containsHonoursTolerance() {
        val rect = NormalizedRect(0.2f, 0.2f, 0.8f, 0.8f)
        assertTrue(MarkupGeometry.contains(rect, 0.5f, 0.5f))
        assertFalse(MarkupGeometry.contains(rect, 0.1f, 0.5f))
        assertTrue(MarkupGeometry.contains(rect, 0.1f, 0.5f, tolerance = 0.15f))
        assertFalse(MarkupGeometry.contains(rect, 0.01f, 0.5f, tolerance = 0.15f))
    }

    @Test
    fun boundsOfStrokeIsPaddedByHalfStroke() {
        val b = MarkupGeometry.bounds(stroke(listOf(NormPoint(0.2f, 0.3f), NormPoint(0.6f, 0.5f)), width = 0.04f))
        assertEquals(0.18f, b.left, delta)
        assertEquals(0.28f, b.top, delta)
        assertEquals(0.62f, b.right, delta)
        assertEquals(0.52f, b.bottom, delta)
    }

    @Test
    fun boundsOfEmptyStrokeIsZero() {
        val b = MarkupGeometry.bounds(stroke(emptyList()))
        assertEquals(0f, b.left, 0f)
        assertEquals(0f, b.top, 0f)
        assertEquals(0f, b.right, 0f)
        assertEquals(0f, b.bottom, 0f)
    }

    @Test
    fun boundsOfTextUsesBaselineBox() {
        val b = MarkupGeometry.bounds(MarkupLayer.Text(text = "abcd", x = 0.2f, y = 0.5f, size = 0.05f, color = red))
        assertEquals(0.2f, b.left, delta)
        assertEquals(0.45f, b.top, delta)
        assertEquals(0.32f, b.right, delta)
        assertEquals(0.5125f, b.bottom, delta)
    }

    @Test
    fun boundsOfShapeAndMosaic() {
        val shape = MarkupGeometry.bounds(MarkupLayer.Shape(ShapeKind.Rect, 0.8f, 0.6f, 0.2f, 0.1f, red, 0.02f))
        assertEquals(0.19f, shape.left, delta)
        assertEquals(0.09f, shape.top, delta)
        assertEquals(0.81f, shape.right, delta)
        assertEquals(0.61f, shape.bottom, delta)
        val mosaic = MarkupGeometry.bounds(
            MarkupLayer.Mosaic(NormalizedRect(0.3f, 0.7f, 0.1f, 0.2f), MosaicMode.Blur, 0.05f)
        )
        assertEquals(0.1f, mosaic.left, delta)
        assertEquals(0.2f, mosaic.top, delta)
        assertEquals(0.3f, mosaic.right, delta)
        assertEquals(0.7f, mosaic.bottom, delta)
    }

    @Test
    fun hitTestStrokeUsesHalfStrokePlusTolerance() {
        val layer = stroke(listOf(NormPoint(0.1f, 0.5f), NormPoint(0.9f, 0.5f)), width = 0.04f)
        assertTrue(MarkupGeometry.hitTest(layer, 0.5f, 0.5f))
        assertTrue(MarkupGeometry.hitTest(layer, 0.5f, 0.51f))
        assertFalse(MarkupGeometry.hitTest(layer, 0.5f, 0.6f))
        assertTrue(MarkupGeometry.hitTest(layer, 0.5f, 0.6f, tolerance = 0.1f))
    }

    @Test
    fun hitTestSinglePointStroke() {
        val layer = stroke(listOf(NormPoint(0.5f, 0.5f)), width = 0.02f)
        assertTrue(MarkupGeometry.hitTest(layer, 0.52f, 0.5f))
        assertFalse(MarkupGeometry.hitTest(layer, 0.6f, 0.5f))
    }

    @Test
    fun hitTestTextAndMosaic() {
        val text = MarkupLayer.Text(text = "abcd", x = 0.2f, y = 0.5f, size = 0.05f, color = red)
        assertTrue(MarkupGeometry.hitTest(text, 0.25f, 0.48f))
        assertFalse(MarkupGeometry.hitTest(text, 0.6f, 0.48f))
        val mosaic = MarkupLayer.Mosaic(NormalizedRect(0.2f, 0.2f, 0.8f, 0.8f), MosaicMode.Pixelate, 0.03f)
        assertTrue(MarkupGeometry.hitTest(mosaic, 0.5f, 0.5f))
        assertFalse(MarkupGeometry.hitTest(mosaic, 0.95f, 0.5f))
    }

    @Test
    fun hitTestShapes() {
        val line = MarkupLayer.Shape(ShapeKind.Line, 0.1f, 0.5f, 0.9f, 0.5f, red, 0.02f)
        assertTrue(MarkupGeometry.hitTest(line, 0.5f, 0.51f))
        assertFalse(MarkupGeometry.hitTest(line, 0.5f, 0.6f))
        val rect = MarkupLayer.Shape(ShapeKind.Rect, 0.2f, 0.2f, 0.8f, 0.8f, red, 0.02f)
        assertFalse(MarkupGeometry.hitTest(rect, 0.5f, 0.5f))
        assertTrue(MarkupGeometry.hitTest(rect, 0.2f, 0.5f))
        val filled = MarkupLayer.Shape(ShapeKind.Rect, 0.2f, 0.2f, 0.8f, 0.8f, red, 0.02f, filled = true)
        assertTrue(MarkupGeometry.hitTest(filled, 0.5f, 0.5f))
        val circle = MarkupLayer.Shape(ShapeKind.Circle, 0.2f, 0.2f, 0.8f, 0.8f, red, 0.02f)
        assertFalse(MarkupGeometry.hitTest(circle, 0.5f, 0.5f))
        assertTrue(MarkupGeometry.hitTest(circle, 0.8f, 0.5f))
        val arrow = MarkupLayer.Shape(ShapeKind.Arrow, 0.1f, 0.1f, 0.9f, 0.9f, red, 0.02f)
        assertTrue(MarkupGeometry.hitTest(arrow, 0.5f, 0.5f))
    }
}
