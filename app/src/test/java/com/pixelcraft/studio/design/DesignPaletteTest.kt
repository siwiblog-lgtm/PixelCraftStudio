package com.pixelcraft.studio.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignPaletteTest {

    @Test
    fun setPalette_canBeUndoneAndRedone() {
        val editor = DesignEditor(DesignDocument(100, 100))

        assertTrue(editor.execute(SetPaletteCommand(listOf(1, 2, 3))))
        assertEquals(listOf(1, 2, 3), editor.document.palette)

        assertTrue(editor.undo())
        assertTrue(editor.document.palette.isEmpty())

        assertTrue(editor.redo())
        assertEquals(listOf(1, 2, 3), editor.document.palette)
    }

    @Test
    fun samePalette_changesNothing() {
        val editor = DesignEditor(DesignDocument(100, 100, palette = listOf(5)))
        assertFalse(editor.execute(SetPaletteCommand(listOf(5))))
        assertFalse(editor.canUndo)
    }

    @Test
    fun oldProjectFile_withoutPalette_stillOpens() {
        val oldFormat = """{"version":1,"name":"Old","updatedAtEpochMs":1,""" +
            """"document":{"width":100,"height":100,"backgroundArgb":0,"layers":[]}}"""

        val decoded = DesignSerializer.decode(oldFormat).getOrThrow()

        assertEquals("Old", decoded.name)
        assertEquals(100, decoded.document.width)
        assertTrue(decoded.document.palette.isEmpty())
    }

    @Test
    fun palette_survivesSaveAndLoad() {
        val document = DesignDocument(200, 100, palette = listOf(0xFF112233.toInt(), 0x80445566.toInt()))
        val encoded = DesignSerializer.encode(
            DesignProjectFile(name = "P", updatedAtEpochMs = 1L, document = document)
        )

        val decoded = DesignSerializer.decode(encoded).getOrThrow()

        assertEquals(document, decoded.document)
    }

    @Test
    fun resizingTheCanvas_keepsThePalette() {
        val editor = DesignEditor(DesignDocument(100, 100, palette = listOf(9)))
        editor.execute(ResizeCanvasCommand(200, 300))
        assertEquals(listOf(9), editor.document.palette)

        editor.undo()
        assertEquals(listOf(9), editor.document.palette)
    }
}
