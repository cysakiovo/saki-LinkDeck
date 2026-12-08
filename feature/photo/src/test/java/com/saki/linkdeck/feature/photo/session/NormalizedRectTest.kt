// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NormalizedRectTest {

    @Test
    fun fullMapsToWholeImage() {
        val rect = NormalizedRect.Full.toPixelRect(100, 50)
        assertEquals(0, rect.left)
        assertEquals(0, rect.top)
        assertEquals(100, rect.right)
        assertEquals(50, rect.bottom)
    }

    @Test
    fun subRectRoundsAndStaysInside() {
        val rect = NormalizedRect(0.1f, 0.2f, 0.5f, 0.8f).toPixelRect(200, 100)
        assertEquals(20, rect.left)
        assertEquals(20, rect.top)
        assertEquals(100, rect.right)
        assertEquals(80, rect.bottom)
    }

    @Test
    fun invertedRectIsNormalized() {
        val rect = NormalizedRect(0.8f, 0.9f, 0.2f, 0.1f).sanitized()
        assertEquals(0.2f, rect.left, 0f)
        assertEquals(0.1f, rect.top, 0f)
        assertEquals(0.8f, rect.right, 0f)
        assertEquals(0.9f, rect.bottom, 0f)
    }

    @Test
    fun nonFiniteFallsBackToFull() {
        val rect = NormalizedRect(Float.NaN, 0f, 1f, 1f).sanitized()
        assertEquals(NormalizedRect.Full, rect)
    }

    @Test
    fun tinyRectGetsAtLeastOnePixel() {
        val rect = NormalizedRect(0.5f, 0.5f, 0.5f, 0.5f).toPixelRect(10, 10)
        assertTrue(rect.width >= 1)
        assertTrue(rect.height >= 1)
        assertTrue(rect.right <= 10)
        assertTrue(rect.bottom <= 10)
    }

    @Test
    fun zeroSizeImageGivesEmptyRect() {
        val rect = NormalizedRect.Full.toPixelRect(0, 0)
        assertEquals(0, rect.width)
        assertEquals(0, rect.height)
    }

    @Test
    fun fromPixelRectDividesBySize() {
        val normalized = NormalizedRect.fromPixelRect(PixelRect(10, 20, 30, 40), 100, 200)
        assertEquals(0.1f, normalized.left, 1e-6f)
        assertEquals(0.1f, normalized.top, 1e-6f)
        assertEquals(0.3f, normalized.right, 1e-6f)
        assertEquals(0.2f, normalized.bottom, 1e-6f)
    }
}
