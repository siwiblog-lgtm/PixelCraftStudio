package com.pixelcraft.studio.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoLogicTest {

    // ---- EditHistory ----

    @Test
    fun history_undoAndRedoWalkThroughStates() {
        val history = EditHistory("a")
        history.push("b")
        history.push("c")

        assertEquals("b", history.undo())
        assertEquals("a", history.undo())
        assertFalse(history.canUndo)

        assertEquals("b", history.redo())
        assertEquals("c", history.redo())
        assertFalse(history.canRedo)
    }

    @Test
    fun history_ignoresIdenticalState() {
        val history = EditHistory("a")
        history.push("a")
        assertFalse(history.canUndo)
    }

    @Test
    fun history_newPushClearsRedo() {
        val history = EditHistory("a")
        history.push("b")
        history.undo()
        assertTrue(history.canRedo)

        history.push("c")
        assertFalse(history.canRedo)
    }

    @Test
    fun history_respectsLimit() {
        val history = EditHistory(0, limit = 3)
        for (i in 1..6) history.push(i)

        assertEquals(5, history.undo())
        assertEquals(4, history.undo())
        assertEquals(3, history.undo())
        assertFalse(history.canUndo)
    }

    // ---- PhotoEditState ----

    @Test
    fun rotation_wrapsAroundFullTurn() {
        var state = PhotoEditState()
        repeat(4) { state = state.rotatedRight() }
        assertEquals(0, state.rotationQuarterTurns)
    }

    @Test
    fun rotateLeftFromZeroGoesToThreeQuarterTurns() {
        assertEquals(3, PhotoEditState().rotatedLeft().rotationQuarterTurns)
    }

    @Test
    fun flips_toggle() {
        val state = PhotoEditState().flippedHorizontally().flippedVertically()
        assertTrue(state.flipHorizontal)
        assertTrue(state.flipVertical)
        assertFalse(state.flippedHorizontally().flipHorizontal)
    }

    @Test
    fun cropAspect_ratiosAreCorrect() {
        assertEquals(null, CropAspect.ORIGINAL.ratio)
        assertEquals(1f, CropAspect.SQUARE.ratio!!, 0.0001f)
        assertEquals(0.8f, CropAspect.PORTRAIT_4_5.ratio!!, 0.0001f)
        assertEquals(16f / 9f, CropAspect.WIDE_16_9.ratio!!, 0.0001f)
    }
}
