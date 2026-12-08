// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ops

import com.saki.linkdeck.feature.photo.session.AdjustParams
import com.saki.linkdeck.feature.photo.session.FilterPreset
import com.saki.linkdeck.feature.photo.session.PhotoOp
import com.saki.linkdeck.feature.photo.session.ToneSpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** [ToneProgram] 编译单测：相邻矩阵步合并、LUT 步分段、关闭与强度处理。 */
class ToneProgramTest {

    private val delta = 1e-4f

    private fun adjust(id: Long, brightness: Float, enabled: Boolean = true) =
        PhotoOp.Tone(id, ToneSpec.Adjust(AdjustParams(brightness = brightness)), enabled)

    private fun assertMatrix(expected: FloatArray, actual: TonePass) {
        assertTrue(actual is MatrixPass)
        assertArrayEquals(expected, (actual as MatrixPass).matrix, delta)
    }

    @Test
    fun emptyAndDisabledStepsCompileToNothing() {
        assertTrue(ToneProgram.compile(emptyList()).isEmpty())
        assertTrue(ToneProgram.compile(listOf(adjust(1L, 0.2f, enabled = false))).isEmpty())
    }

    @Test
    fun neutralAdjustIsDropped() {
        assertTrue(ToneProgram.compile(listOf(PhotoOp.Tone(1L, ToneSpec.Adjust(AdjustParams.Neutral)))).isEmpty())
    }

    @Test
    fun adjacentMatrixStepsMergeIntoOnePass() {
        val passes = ToneProgram.compile(listOf(adjust(1L, 0.2f), adjust(2L, 0.4f)))
        assertEquals(1, passes.size)
        assertMatrix(ColorMatrixMath.concat(ColorMatrixMath.brightness(0.2f), ColorMatrixMath.brightness(0.4f)), passes[0])
    }

    @Test
    fun neutralStepBetweenMatrixStepsKeepsSinglePass() {
        val passes = ToneProgram.compile(
            listOf(
                adjust(1L, 0.2f),
                PhotoOp.Tone(2L, ToneSpec.Adjust(AdjustParams.Neutral)),
                adjust(3L, 0.4f)
            )
        )
        assertEquals(1, passes.size)
        assertMatrix(ColorMatrixMath.concat(ColorMatrixMath.brightness(0.2f), ColorMatrixMath.brightness(0.4f)), passes[0])
    }

    @Test
    fun disabledStepInTheMiddleIsSkippedWithoutSplitting() {
        val passes = ToneProgram.compile(listOf(adjust(1L, 0.2f), adjust(2L, 0.4f, enabled = false), adjust(3L, 0.1f)))
        assertEquals(1, passes.size)
        assertMatrix(ColorMatrixMath.concat(ColorMatrixMath.brightness(0.2f), ColorMatrixMath.brightness(0.1f)), passes[0])
    }

    @Test
    fun lutStepSplitsMatrixPasses() {
        val passes = ToneProgram.compile(
            listOf(
                adjust(1L, 0.2f),
                PhotoOp.Tone(2L, ToneSpec.Preset(FilterPreset.CrossProcess, intensity = 0.5f)),
                adjust(3L, 0.4f)
            )
        )
        assertEquals(3, passes.size)
        assertMatrix(ColorMatrixMath.brightness(0.2f), passes[0])
        assertTrue(passes[1] is LutPass)
        val lutPass = passes[1] as LutPass
        assertEquals(0.5f, lutPass.intensity, delta)
        assertSame(LutFilters.of(FilterPreset.CrossProcess), lutPass.lut)
        assertMatrix(ColorMatrixMath.brightness(0.4f), passes[2])
    }

    @Test
    fun lutIntensityIsClampedAndZeroDropsPass() {
        val high = ToneProgram.compile(listOf(PhotoOp.Tone(1L, ToneSpec.Preset(FilterPreset.Duotone, intensity = 3f))))
        assertEquals(1, high.size)
        assertEquals(1f, (high[0] as LutPass).intensity, delta)
        assertTrue(ToneProgram.compile(listOf(PhotoOp.Tone(1L, ToneSpec.Preset(FilterPreset.Duotone, intensity = 0f)))).isEmpty())
        assertTrue(ToneProgram.compile(listOf(PhotoOp.Tone(1L, ToneSpec.Preset(FilterPreset.Duotone, intensity = -1f)))).isEmpty())
    }

    @Test
    fun matrixPresetRespectsIntensity() {
        val half = ToneProgram.compile(listOf(PhotoOp.Tone(1L, ToneSpec.Preset(FilterPreset.Invert, intensity = 0.5f))))
        assertEquals(1, half.size)
        assertMatrix(ColorMatrixMath.blend(ColorMatrixMath.preset(FilterPreset.Invert)!!, 0.5f), half[0])
    }

    @Test
    fun fullIntensityPresetEqualsRawMatrix() {
        val full = ToneProgram.compile(listOf(PhotoOp.Tone(1L, ToneSpec.Preset(FilterPreset.Mono))))
        assertEquals(1, full.size)
        assertMatrix(ColorMatrixMath.preset(FilterPreset.Mono)!!, full[0])
    }
}
