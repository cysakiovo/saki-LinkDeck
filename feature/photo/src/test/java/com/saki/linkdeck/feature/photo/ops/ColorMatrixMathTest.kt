// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.ops

import com.saki.linkdeck.feature.photo.session.AdjustParams
import com.saki.linkdeck.feature.photo.session.FilterPreset
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** [ColorMatrixMath] 的纯数值单测：不依赖 Android SDK，可直接在 JVM 上跑。 */
class ColorMatrixMathTest {

    private val delta = 1e-4f
    private val lumaR = 0.2126f
    private val lumaG = 0.7152f
    private val lumaB = 0.0722f

    private fun apply(m: FloatArray, r: Float, g: Float, b: Float): FloatArray {
        val out = FloatArray(3)
        ColorMatrixMath.applyTo(m, r, g, b, out)
        return out
    }

    private fun assertClose(expected: Float, actual: Float) {
        assertEquals(expected, actual, delta)
    }

    private fun assertClose(expected: FloatArray, actual: FloatArray) {
        assertArrayEquals(expected, actual, delta)
    }

    @Test
    fun identityKeepsEveryPixel() {
        val m = ColorMatrixMath.identity()
        assertEquals(ColorMatrixMath.SIZE, m.size)
        assertTrue(ColorMatrixMath.isIdentity(m))
        assertClose(floatArrayOf(0.2f, 0.4f, 0.6f), apply(m, 0.2f, 0.4f, 0.6f))
    }

    @Test
    fun isIdentityRejectsWrongSizeAndDrift() {
        assertFalse(ColorMatrixMath.isIdentity(FloatArray(19)))
        val drift = ColorMatrixMath.identity()
        drift[0] = 1.01f
        assertFalse(ColorMatrixMath.isIdentity(drift))
        val tiny = ColorMatrixMath.identity()
        tiny[4] = 5e-7f
        assertTrue(ColorMatrixMath.isIdentity(tiny))
    }

    @Test
    fun scaleAndTranslateOnlyTouchTheirSlots() {
        val scaled = ColorMatrixMath.scale(2f, 3f, 4f)
        assertClose(floatArrayOf(0.2f, 0.3f, 0.4f), apply(scaled, 0.1f, 0.1f, 0.1f))
        val moved = ColorMatrixMath.translate(0.1f, 0.2f, 0.3f)
        assertClose(floatArrayOf(0.2f, 0.3f, 0.4f), apply(moved, 0.1f, 0.1f, 0.1f))
        assertClose(0.1f, moved[4])
        assertClose(0.2f, moved[9])
        assertClose(0.3f, moved[14])
    }

    @Test
    fun concatAppliesFirstThenSecond() {
        val scale = ColorMatrixMath.scale(2f, 2f, 2f)
        val move = ColorMatrixMath.translate(0.1f, 0.1f, 0.1f)
        val scaleThenMove = ColorMatrixMath.concat(scale, move)
        assertClose(floatArrayOf(0.5f, 0.5f, 0.5f), apply(scaleThenMove, 0.2f, 0.2f, 0.2f))
        val moveThenScale = ColorMatrixMath.concat(move, scale)
        assertClose(floatArrayOf(0.6f, 0.6f, 0.6f), apply(moveThenScale, 0.2f, 0.2f, 0.2f))
        assertTrue(ColorMatrixMath.isIdentity(ColorMatrixMath.concat(scale, ColorMatrixMath.scale(0.5f, 0.5f, 0.5f))))
    }

    @Test
    fun concatAllCompoundsInOrder() {
        val a = ColorMatrixMath.scale(2f, 2f, 2f)
        val b = ColorMatrixMath.translate(1f, 1f, 1f)
        val c = ColorMatrixMath.scale(0.5f, 0.5f, 0.5f)
        val all = ColorMatrixMath.concatAll(a, b, c)
        assertClose(ColorMatrixMath.concat(ColorMatrixMath.concat(a, b), c), all)
        assertClose(floatArrayOf(0.5f, 0.5f, 0.5f), apply(all, 0f, 0f, 0f))
    }

    @Test
    fun blendMixesTowardsIdentity() {
        val m = ColorMatrixMath.translate(0.4f, 0.4f, 0.4f)
        assertClose(floatArrayOf(0.1f, 0.1f, 0.1f), apply(ColorMatrixMath.blend(m, 0f), 0.1f, 0.1f, 0.1f))
        assertClose(floatArrayOf(0.5f, 0.5f, 0.5f), apply(ColorMatrixMath.blend(m, 1f), 0.1f, 0.1f, 0.1f))
        assertClose(floatArrayOf(0.3f, 0.3f, 0.3f), apply(ColorMatrixMath.blend(m, 0.5f), 0.1f, 0.1f, 0.1f))
        assertTrue(ColorMatrixMath.isIdentity(ColorMatrixMath.blend(m, 0f)))
        assertClose(ColorMatrixMath.blend(m, 1f), ColorMatrixMath.blend(m, 5f))
    }

    @Test
    fun saturationZeroCollapsesToLuma() {
        val m = ColorMatrixMath.saturation(0f)
        val out = apply(m, 1f, 0f, 0f)
        assertClose(lumaR, out[0])
        assertClose(lumaR, out[1])
        assertClose(lumaR, out[2])
        assertClose(floatArrayOf(0.3f, 0.3f, 0.3f), apply(m, 0.3f, 0.3f, 0.3f))
        assertTrue(ColorMatrixMath.isIdentity(ColorMatrixMath.saturation(1f)))
    }

    @Test
    fun saturationKeepsLumaAndScalesSpread() {
        val luma = lumaR * 0.8f + lumaG * 0.4f + lumaB * 0.2f
        val boost = apply(ColorMatrixMath.saturation(1.5f), 0.8f, 0.4f, 0.2f)
        assertClose(0.9f, boost[0] - boost[2])
        assertClose(luma, lumaR * boost[0] + lumaG * boost[1] + lumaB * boost[2])
        val flat = apply(ColorMatrixMath.saturation(0.5f), 0.8f, 0.4f, 0.2f)
        assertClose(0.3f, flat[0] - flat[2])
    }

    @Test
    fun hueRotateFullTurnIsIdentityAndGrayStaysGray() {
        assertTrue(ColorMatrixMath.isIdentity(ColorMatrixMath.hueRotate(0f)))
        assertTrue(ColorMatrixMath.isIdentity(ColorMatrixMath.hueRotate(360f)))
        assertClose(floatArrayOf(0.5f, 0.5f, 0.5f), apply(ColorMatrixMath.hueRotate(90f), 0.5f, 0.5f, 0.5f))
    }

    @Test
    fun hueRotateOppositeAnglesCancel() {
        val round = ColorMatrixMath.concat(ColorMatrixMath.hueRotate(37f), ColorMatrixMath.hueRotate(-37f))
        // 矩阵系数只保留三位小数，逆运算误差约 1e-4，放宽到 1e-3
        assertArrayEquals(ColorMatrixMath.identity(), round, 1e-3f)
    }

    @Test
    fun contrastPivotsAroundMidGray() {
        val up = ColorMatrixMath.contrast(0.5f)
        assertClose(0.5f, apply(up, 0.5f, 0.5f, 0.5f)[0])
        assertClose(1.25f, apply(up, 1f, 1f, 1f)[0])
        assertClose(-0.25f, apply(up, 0f, 0f, 0f)[0])
        val down = ColorMatrixMath.contrast(-0.5f)
        assertClose(0.5f, apply(down, 0.5f, 0.5f, 0.5f)[0])
        assertClose(0.75f, apply(down, 1f, 1f, 1f)[0])
        assertTrue(ColorMatrixMath.isIdentity(ColorMatrixMath.contrast(0f)))
    }

    @Test
    fun brightnessAndExposureScaleLuma() {
        assertClose(0.55f, apply(ColorMatrixMath.brightness(0.1f), 0.5f, 0.5f, 0.5f)[0])
        assertClose(0.8f, apply(ColorMatrixMath.exposure(1f), 0.2f, 0.2f, 0.2f)[0])
        assertClose(0.05f, apply(ColorMatrixMath.exposure(-1f), 0.2f, 0.2f, 0.2f)[0])
        assertClose(0.8f, apply(ColorMatrixMath.exposure(5f), 0.2f, 0.2f, 0.2f)[0])
        assertTrue(ColorMatrixMath.isIdentity(ColorMatrixMath.brightness(0f)))
        assertTrue(ColorMatrixMath.isIdentity(ColorMatrixMath.exposure(0f)))
    }

    @Test
    fun temperatureWarmsAndCools() {
        val warm = apply(ColorMatrixMath.temperature(1f), 0.5f, 0.5f, 0.5f)
        assertTrue(warm[0] > 0.5f)
        assertClose(0.5f, warm[1])
        assertTrue(warm[2] < 0.5f)
        val cool = apply(ColorMatrixMath.temperature(-1f), 0.5f, 0.5f, 0.5f)
        assertTrue(cool[0] < 0.5f)
        assertTrue(cool[2] > 0.5f)
        assertTrue(ColorMatrixMath.isIdentity(ColorMatrixMath.temperature(0f)))
        assertClose(ColorMatrixMath.temperature(1f), ColorMatrixMath.temperature(9f))
    }

    @Test
    fun tintShiftsGreenMagenta() {
        val magenta = apply(ColorMatrixMath.tint(1f), 0.5f, 0.5f, 0.5f)
        assertTrue(magenta[0] > 0.5f)
        assertTrue(magenta[1] < 0.5f)
        val green = apply(ColorMatrixMath.tint(-1f), 0.5f, 0.5f, 0.5f)
        assertTrue(green[0] < 0.5f)
        assertTrue(green[1] > 0.5f)
        assertTrue(ColorMatrixMath.isIdentity(ColorMatrixMath.tint(0f)))
    }

    @Test
    fun adjustNeutralIsIdentity() {
        assertTrue(ColorMatrixMath.isIdentity(ColorMatrixMath.adjust(AdjustParams.Neutral)))
    }

    @Test
    fun adjustCompoundsAllSevenStages() {
        val p = AdjustParams(
            brightness = 0.2f,
            contrast = 0.1f,
            saturation = 0.3f,
            hue = 20f,
            exposure = 0.5f,
            temperature = 0.4f,
            tint = -0.3f
        )
        val q = p.clamped()
        val expected = ColorMatrixMath.concatAll(
            ColorMatrixMath.exposure(q.exposure),
            ColorMatrixMath.brightness(q.brightness),
            ColorMatrixMath.contrast(q.contrast),
            ColorMatrixMath.temperature(q.temperature),
            ColorMatrixMath.tint(q.tint),
            ColorMatrixMath.saturation(1f + q.saturation),
            ColorMatrixMath.hueRotate(q.hue)
        )
        assertClose(expected, ColorMatrixMath.adjust(p))
    }

    @Test
    fun adjustClampsOutOfRangeParams() {
        val wild = AdjustParams(
            brightness = 9f,
            contrast = -9f,
            saturation = 9f,
            hue = 900f,
            exposure = 9f,
            temperature = 9f,
            tint = -9f
        )
        val clamped = wild.clamped()
        assertClose(ColorMatrixMath.adjust(clamped), ColorMatrixMath.adjust(wild))
        assertEquals(1f, clamped.brightness, 0f)
        assertEquals(-1f, clamped.contrast, 0f)
        assertEquals(180f, clamped.hue, 0f)
    }

    @Test
    fun matrixPresetsAreNullOnlyForLutPresets() {
        assertNull(ColorMatrixMath.preset(FilterPreset.CrossProcess))
        assertNull(ColorMatrixMath.preset(FilterPreset.Duotone))
        for (preset in FilterPreset.values()) {
            if (preset.lut) continue
            val m = ColorMatrixMath.preset(preset)
            assertNotNull(preset.name, m)
            assertEquals(preset.name, ColorMatrixMath.SIZE, m!!.size)
            for (v in m) assertTrue(preset.name, v.isFinite())
        }
    }

    @Test
    fun matrixPresetsAllChangeTheProbe() {
        val probes = listOf(
            floatArrayOf(0.25f, 0.5f, 0.75f),
            floatArrayOf(1f, 1f, 1f),
            floatArrayOf(0.1f, 0.9f, 0.3f)
        )
        for (preset in FilterPreset.values()) {
            if (preset.lut) continue
            val m = ColorMatrixMath.preset(preset)!!
            val changed = probes.any { probe ->
                val out = apply(m, probe[0], probe[1], probe[2])
                abs(out[0] - probe[0]) > 1e-3f || abs(out[1] - probe[1]) > 1e-3f || abs(out[2] - probe[2]) > 1e-3f
            }
            assertTrue(preset.name, changed)
        }
    }

    @Test
    fun knownPresetMatrices() {
        val mono = apply(ColorMatrixMath.preset(FilterPreset.Mono)!!, 1f, 0f, 0f)
        val monoExpected = lumaR * 1.1f - 0.05f
        assertClose(monoExpected, mono[0])
        assertClose(monoExpected, mono[1])
        assertClose(monoExpected, mono[2])
        val invert = apply(ColorMatrixMath.preset(FilterPreset.Invert)!!, 0.2f, 0.4f, 0.6f)
        assertClose(floatArrayOf(0.8f, 0.6f, 0.4f), invert)
        assertClose(floatArrayOf(0.465f, 0.5f, 0.56f), apply(ColorMatrixMath.preset(FilterPreset.Cool)!!, 0.5f, 0.5f, 0.5f))
        assertClose(floatArrayOf(0.56f, 0.5f, 0.44f), apply(ColorMatrixMath.preset(FilterPreset.Warm)!!, 0.5f, 0.5f, 0.5f))
        assertClose(floatArrayOf(0.58f, 0.49f, 0.405f), apply(ColorMatrixMath.preset(FilterPreset.Sunset)!!, 0.5f, 0.5f, 0.5f))
        assertClose(floatArrayOf(0.46f, 0.54f, 0.45f), apply(ColorMatrixMath.preset(FilterPreset.Forest)!!, 0.5f, 0.5f, 0.5f))
    }

    @Test
    fun applyToReadsRowMajorSlots() {
        val m = ColorMatrixMath.identity()
        m[0] = 0f
        m[1] = 1f
        m[2] = 0f
        m[5] = 0f
        m[6] = 0f
        m[7] = 1f
        m[10] = 1f
        m[11] = 0f
        m[12] = 0f
        assertClose(floatArrayOf(0.4f, 0.6f, 0.2f), apply(m, 0.2f, 0.4f, 0.6f))
    }
}
