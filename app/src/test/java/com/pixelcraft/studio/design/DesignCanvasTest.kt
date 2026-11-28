package com.pixelcraft.studio.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignCanvasTest {

    private fun layerAt(id: String, x: Float, y: Float) = Layer(
        id = id,
        name = id,
        content = LayerContent.Shape(ShapeKind.RECTANGLE),
        transform = LayerTransform(x, y, 100f, 50f)
    )

    private fun editorWithLayer() = DesignEditor(
        DesignDocument(1080, 1080, layers = listOf(layerAt("a", 540f, 540f)))
    )

    @Test
    fun resize_keepsContentCentered() {
        val editor = editorWithLayer()

        assertTrue(editor.execute(ResizeCanvasCommand(1080, 1920)))

        assertEquals(1080, editor.document.width)
        assertEquals(1920, editor.document.height)
        val transform = editor.document.layers[0].transform
        assertEquals(540f, transform.centerX, 0.001f)
        assertEquals(960f, transform.centerY, 0.001f)
    }

    @Test
    fun resize_undoRestoresTheExactDocument() {
        val editor = editorWithLayer()
        val before = editor.document

        assertTrue(editor.execute(ResizeCanvasCommand(1920, 1080)))
        assertTrue(editor.undo())

        assertEquals(before, editor.document)
    }

    @Test
    fun resize_isOneUndoStepAndCanBeRedone() {
        val editor = editorWithLayer()

        editor.execute(ResizeCanvasCommand(2480, 3508))
        val resized = editor.document

        assertTrue(editor.undo())
        assertFalse(editor.canUndo)
        assertTrue(editor.redo())
        assertEquals(resized, editor.document)
    }

    @Test
    fun resize_withInvalidOrSameSize_changesNothing() {
        val editor = editorWithLayer()

        assertFalse(editor.execute(ResizeCanvasCommand(0, 100)))
        assertFalse(editor.execute(ResizeCanvasCommand(100, DesignDocument.MAX_SIDE + 1)))
        assertFalse(editor.execute(ResizeCanvasCommand(1080, 1080)))
        assertFalse(editor.canUndo)
    }
}
