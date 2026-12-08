// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (c) 2026 saki-LinkDeck contributors
package com.saki.linkdeck.feature.photo.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpLogTest {

    private val crop = PhotoOp.Crop(NormalizedRect.Full)
    private val rotate = PhotoOp.Rotate(90)
    private val flip = PhotoOp.Flip(horizontal = true, vertical = false)

    @Test
    fun emptyLogCannotUndoOrRedo() {
        val log = OpLog()
        assertFalse(log.canUndo)
        assertFalse(log.canRedo)
        assertNull(log.undo())
        assertNull(log.redo())
        assertTrue(log.ops.isEmpty())
    }

    @Test
    fun applyThenUndoThenRedo() {
        val log = OpLog()
        log.apply(rotate)
        log.apply(flip)
        assertEquals(listOf(rotate, flip), log.ops)
        assertTrue(log.canUndo)
        assertEquals(flip, log.undo())
        assertEquals(listOf(rotate), log.ops)
        assertTrue(log.canRedo)
        assertEquals(flip, log.redo())
        assertEquals(listOf(rotate, flip), log.ops)
    }

    @Test
    fun applyClearsRedoStack() {
        val log = OpLog()
        log.apply(rotate)
        log.undo()
        log.apply(flip)
        assertFalse(log.canRedo)
        assertEquals(listOf(flip), log.ops)
    }

    @Test
    fun historyIsBounded() {
        val log = OpLog(maxSize = 2)
        log.apply(rotate)
        log.apply(flip)
        log.apply(crop)
        assertEquals(listOf(flip, crop), log.ops)
    }

    @Test
    fun clearEmptiesEverything() {
        val log = OpLog()
        log.apply(rotate)
        log.undo()
        log.clear()
        assertFalse(log.canUndo)
        assertFalse(log.canRedo)
        assertTrue(log.ops.isEmpty())
    }
}
