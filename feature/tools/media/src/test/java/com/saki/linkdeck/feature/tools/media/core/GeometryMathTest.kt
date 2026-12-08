// Modified by saki-LinkDeck, 2026-12-08: 新增模块
package com.saki.linkdeck.feature.tools.media.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometryMathTest {

    @Test
    fun evenAlignment() {
        assertEquals(2, GeometryMath.even(1))
        assertEquals(2, GeometryMath.even(2))
        assertEquals(4, GeometryMath.even(3))
        assertEquals(2, GeometryMath.even(0))
        assertEquals(2, GeometryMath.even(-5))
    }

    @Test
    fun fullCropMapsToFullNdc() {
        val ndc = GeometryMath.cropToNdc(CropRect())
        assertEquals(-1f, ndc[0], 0.0001f)
        assertEquals(1f, ndc[1], 0.0001f)
        assertEquals(-1f, ndc[2], 0.0001f)
        assertEquals(1f, ndc[3], 0.0001f)
    }

    @Test
    fun quarterCropMapsToHalfNdc() {
        val ndc = GeometryMath.cropToNdc(CropRect(0.25f, 0.25f, 0.75f, 0.75f))
        assertEquals(-0.5f, ndc[0], 0.0001f)
        assertEquals(0.5f, ndc[1], 0.0001f)
        assertEquals(-0.5f, ndc[2], 0.0001f)
        assertEquals(0.5f, ndc[3], 0.0001f)
    }

    @Test
    fun degenerateCropKeepsMinimalSpan() {
        val ndc = GeometryMath.cropToNdc(CropRect(0.5f, 0.5f, 0.5f, 0.5f))
        val half = GeometryMath.MIN_NDC_SPAN / 2f
        assertEquals(-half, ndc[0], 0.0001f)
        assertEquals(half, ndc[1], 0.0001f)
        assertEquals(-half, ndc[2], 0.0001f)
        assertEquals(half, ndc[3], 0.0001f)
    }

    @Test
    fun croppedSizeUsesFractions() {
        assertEquals(Pair(1920, 1080), GeometryMath.croppedSize(1920, 1080, CropRect()))
        assertEquals(Pair(960, 540), GeometryMath.croppedSize(1920, 1080, CropRect(0f, 0f, 0.5f, 0.5f)))
    }

    @Test
    fun rotationSwapsSidesOnOddTurns() {
        assertEquals(Pair(1080, 1920), GeometryMath.applyRotation(1920, 1080, 1))
        assertEquals(Pair(1920, 1080), GeometryMath.applyRotation(1920, 1080, 2))
        assertEquals(Pair(1080, 1920), GeometryMath.applyRotation(1920, 1080, -1))
        assertEquals(Pair(1920, 1080), GeometryMath.applyRotation(1920, 1080, 4))
    }

    @Test
    fun rotationDegreesNormalizesTurns() {
        assertEquals(90f, GeometryMath.rotationDegrees(1), 0.0001f)
        assertEquals(270f, GeometryMath.rotationDegrees(-1), 0.0001f)
        assertEquals(90f, GeometryMath.rotationDegrees(5), 0.0001f)
    }

    @Test
    fun scaleToTargetHeightKeepsAspect() {
        assertEquals(Pair(1280, 720), GeometryMath.scaledToHeight(1920, 1080, 720))
        assertEquals(Pair(1920, 1080), GeometryMath.scaledToHeight(1920, 1080, 0))
        assertEquals(Pair(722, 722), GeometryMath.scaledToHeight(1000, 1000, 721))
    }

    @Test
    fun outputSizeCombinesCropRotationAndHeight() {
        assertEquals(Pair(1920, 1080), GeometryMath.outputSize(1920, 1080, EditSpec.DEFAULT))
        assertEquals(
            Pair(1080, 1920),
            GeometryMath.outputSize(1920, 1080, EditSpec(rotationQuarterTurns = 1)),
        )
        assertEquals(
            Pair(640, 720),
            GeometryMath.outputSize(
                1920,
                1080,
                EditSpec(crop = CropRect(0f, 0f, 0.5f, 1f), targetHeight = 720),
            ),
        )
    }

    @Test
    fun aspectRatio() {
        assertEquals(16f / 9f, GeometryMath.aspectRatio(1920, 1080), 0.0001f)
        assertEquals(0f, GeometryMath.aspectRatio(1920, 0), 0.0001f)
        assertTrue(GeometryMath.aspectRatio(1080, 1920) < 1f)
    }
}
