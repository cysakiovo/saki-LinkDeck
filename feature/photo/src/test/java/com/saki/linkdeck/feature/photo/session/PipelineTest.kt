// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** [Pipeline] 步骤顺序单测：标记层恒排最后、编辑 / 删除 / 移动步骤的语义。 */
class PipelineTest {

    private fun tone(id: Long, enabled: Boolean = true) =
        PhotoOp.Tone(id, ToneSpec.Adjust(AdjustParams(brightness = 0.1f)), enabled)

    private fun markup(id: Long) =
        PhotoOp.Markup(id, MarkupLayer.Mosaic(NormalizedRect(0.1f, 0.1f, 0.9f, 0.9f), MosaicMode.Pixelate, 0.02f))

    @Test
    fun geometryOpsKeepInsertionOrder() {
        val ops = listOf(
            PhotoOp.Crop(NormalizedRect(0f, 0f, 0.5f, 0.5f)),
            PhotoOp.Rotate(90),
            PhotoOp.Flip(horizontal = true, vertical = false),
            PhotoOp.Resize(640, 480)
        )
        assertEquals(ops, Pipeline.steps(ops))
    }

    @Test
    fun markupLayersAlwaysComeLast() {
        val ops = listOf(markup(1L), tone(2L), PhotoOp.Rotate(90), markup(3L), tone(4L))
        assertEquals(
            listOf(tone(2L), PhotoOp.Rotate(90), tone(4L), markup(1L), markup(3L)),
            Pipeline.steps(ops)
        )
    }

    @Test
    fun editToneReplacesSpecAndEnabled() {
        val ops = listOf(
            tone(1L),
            PhotoOp.EditTone(1L, spec = ToneSpec.Preset(FilterPreset.Mono), enabled = false)
        )
        val steps = Pipeline.steps(ops)
        assertEquals(1, steps.size)
        val step = steps[0] as PhotoOp.Tone
        assertEquals(ToneSpec.Preset(FilterPreset.Mono), step.spec)
        assertFalse(step.enabled)
    }

    @Test
    fun editToneKeepsUnsetFieldsAndIgnoresUnknownIds() {
        val ops = listOf(tone(1L, enabled = false), PhotoOp.EditTone(1L), PhotoOp.EditTone(99L, enabled = true))
        val steps = Pipeline.steps(ops)
        assertEquals(1, steps.size)
        val step = steps[0] as PhotoOp.Tone
        assertEquals(ToneSpec.Adjust(AdjustParams(brightness = 0.1f)), step.spec)
        assertFalse(step.enabled)
    }

    @Test
    fun removeStepDropsToneAndMarkup() {
        val ops = listOf(tone(1L), markup(2L), PhotoOp.RemoveStep(1L), PhotoOp.RemoveStep(2L))
        assertTrue(Pipeline.steps(ops).isEmpty())
    }

    @Test
    fun moveStepSwapsWithNeighbourAndIgnoresOutOfRange() {
        val moved = Pipeline.steps(listOf(tone(1L), tone(2L), PhotoOp.MoveStep(1L, 1)))
        assertEquals(listOf(2L, 1L), moved.map { it.stepId() })
        val up = Pipeline.steps(listOf(tone(1L), tone(2L), PhotoOp.MoveStep(1L, -1)))
        assertEquals(listOf(1L, 2L), up.map { it.stepId() })
        val pastEnd = Pipeline.steps(listOf(tone(1L), tone(2L), PhotoOp.MoveStep(2L, 1)))
        assertEquals(listOf(1L, 2L), pastEnd.map { it.stepId() })
    }

    @Test
    fun moveStepSkipsGeometryWhenReorderingIdSteps() {
        val steps = Pipeline.steps(listOf(tone(1L), PhotoOp.Rotate(90), tone(2L), PhotoOp.MoveStep(1L, 1)))
        assertEquals(listOf(PhotoOp.Rotate(90), tone(2L), tone(1L)), steps)
    }

    @Test
    fun renderableDropsDisabledToneSteps() {
        val renderable = Pipeline.renderable(listOf(tone(1L), tone(2L, enabled = false), markup(3L)))
        assertEquals(listOf(tone(1L), markup(3L)), renderable)
        assertFalse(renderable.any { it is PhotoOp.Tone && !it.enabled })
    }

    @Test
    fun toneStepsAndMarkupLayersAreTypedViews() {
        val ops = listOf(tone(1L), markup(2L), PhotoOp.Rotate(90), tone(3L), markup(4L))
        assertEquals(listOf(tone(1L), tone(3L)), Pipeline.toneSteps(ops))
        assertEquals(listOf(markup(2L), markup(4L)), Pipeline.markupLayers(ops))
    }

    @Test
    fun opSummariesAndFlags() {
        assertEquals("裁剪", PhotoOp.Crop(NormalizedRect.Full).summary())
        assertEquals("旋转 90 度", PhotoOp.Rotate(90).summary())
        assertEquals("水平翻转", PhotoOp.Flip(true, false).summary())
        assertEquals("垂直翻转", PhotoOp.Flip(false, true).summary())
        assertEquals("水平+垂直翻转", PhotoOp.Flip(true, true).summary())
        assertEquals("尺寸 640x480", PhotoOp.Resize(640, 480).summary())
        assertEquals("基础调色", tone(1L).summary())
        assertEquals("（关）基础调色", tone(1L, enabled = false).summary())
        assertEquals("调整 开关", PhotoOp.EditTone(1L).summary())
        assertEquals("删除步骤", PhotoOp.RemoveStep(1L).summary())
        assertEquals("下移步骤", PhotoOp.MoveStep(1L, 1).summary())
        assertEquals("上移步骤", PhotoOp.MoveStep(1L, -1).summary())
        assertNull(PhotoOp.Rotate(90).stepId())
        assertEquals(1L, tone(1L).stepId())
        assertEquals(2L, markup(2L).stepId())
        assertTrue(PhotoOp.Rotate(90).isRenderable())
        assertFalse(tone(1L, enabled = false).isRenderable())
        assertTrue(markup(2L).isRenderable())
    }
}
