package com.pixelcraft.studio.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignDrawingTest {

    private fun drawingLayer(id: String = "d") = Layer(
        id = id,
        name = id,
        content = LayerContent.Drawing(1080, 1080),
        transform = LayerTransform(540f, 540f, 1080f, 1080f)
    )

    private fun stroke(vararg xy: Float) = Stroke(
        points = xy.toList(),
        colorArgb = 0xFF112233.toInt(),
        widthPx = 12f,
        opacity = 0.8f,
        softness = 0.3f
    )

    private fun editorWithDrawing() = DesignEditor(
        DesignDocument(1080, 1080, layers = listOf(drawingLayer()))
    )

    private fun strokesOf(editor: DesignEditor): List<Stroke> =
        (editor.document.layerById("d")!!.content as LayerContent.Drawing).strokes

    @Test
    fun addStroke_canBeUndoneAndRedone() {
        val editor = editorWithDrawing()

        assertTrue(editor.execute(AddStrokeCommand("d", stroke(1f, 2f, 3f, 4f))))
        assertEquals(1, strokesOf(editor).size)

        assertTrue(editor.undo())
        assertEquals(0, strokesOf(editor).size)

        assertTrue(editor.redo())
        assertEquals(1, strokesOf(editor).size)
    }

    @Test
    fun eachStroke_isItsOwnUndoStep() {
        val editor = editorWithDrawing()
        editor.execute(AddStrokeCommand("d", stroke(1f, 1f, 2f, 2f)))
        editor.execute(AddStrokeCommand("d", stroke(5f, 5f, 6f, 6f)))
        editor.execute(AddStrokeCommand("d", stroke(9f, 9f, 8f, 8f)))

        editor.undo()
        assertEquals(2, strokesOf(editor).size)
        editor.undo()
        assertEquals(1, strokesOf(editor).size)
    }

    @Test
    fun earlierStrokes_keepTheSameInstances() {
        // The renderer relies on this to draw only the newest stroke.
        val editor = editorWithDrawing()
        editor.execute(AddStrokeCommand("d", stroke(1f, 1f, 2f, 2f)))
        val first = strokesOf(editor)[0]

        editor.execute(AddStrokeCommand("d", stroke(5f, 5f, 6f, 6f)))

        assertSame(first, strokesOf(editor)[0])
    }

    @Test
    fun addStroke_onNonDrawingLayer_changesNothing() {
        val shape = Layer(
            id = "d",
            name = "shape",
            content = LayerContent.Shape(ShapeKind.RECTANGLE),
            transform = LayerTransform(10f, 10f, 20f, 20f)
        )
        val editor = DesignEditor(DesignDocument(100, 100, layers = listOf(shape)))

        assertFalse(editor.execute(AddStrokeCommand("d", stroke(1f, 1f, 2f, 2f))))
        assertFalse(editor.canUndo)
    }

    @Test
    fun removeLastStroke_onEmptyLayer_changesNothing() {
        val editor = editorWithDrawing()
        assertFalse(editor.execute(RemoveLastStrokeCommand("d")))
        assertFalse(editor.canUndo)
    }

    @Test
    fun drawingLayer_survivesSaveAndLoad() {
        val layer = drawingLayer().copy(
            content = LayerContent.Drawing(
                baseWidth = 800,
                baseHeight = 600,
                strokes = listOf(
                    stroke(1f, 2f, 3f, 4f, 5f, 6f),
                    stroke(7f, 8f).copy(erase = true, opacity = 0.5f)
                )
            )
        )
        val document = DesignDocument(800, 600, layers = listOf(layer))
        val encoded = DesignSerializer.encode(
            DesignProjectFile(name = "Sketch", updatedAtEpochMs = 1L, document = document)
        )

        val decoded = DesignSerializer.decode(encoded).getOrThrow()

        assertEquals(document, decoded.document)
    }

    @Test
    fun hitTest_ignoresDrawingLayers() {
        val document = DesignDocument(1080, 1080, layers = listOf(drawingLayer()))
        assertNull(document.hitTest(500f, 500f))
    }

    @Test
    fun toLocal_unrotatedLayer_usesTopLeftOrigin() {
        val transform = LayerTransform(100f, 100f, 200f, 100f)

        val centre = transform.toLocal(100f, 100f)
        assertEquals(100f, centre.x, 0.001f)
        assertEquals(50f, centre.y, 0.001f)

        val topLeft = transform.toLocal(0f, 50f)
        assertEquals(0f, topLeft.x, 0.001f)
        assertEquals(0f, topLeft.y, 0.001f)
    }

    @Test
    fun toLocal_rotatedLayer_followsTheRotation() {
        // Rotated 90 degrees: the layer's own x axis points down on the canvas.
        val transform = LayerTransform(0f, 0f, 100f, 20f, rotationDeg = 90f)

        val point = transform.toLocal(0f, 40f)

        assertEquals(90f, point.x, 0.001f)
        assertEquals(10f, point.y, 0.001f)
    }
}
