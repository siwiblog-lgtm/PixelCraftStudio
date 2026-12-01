package com.pixelcraft.studio.core.color

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DominantColorsTest {

    private val red = 0xFFFF0000.toInt()
    private val green = 0xFF00FF00.toInt()
    private val blue = 0xFF0000FF.toInt()

    private fun pixels(vararg groups: Pair<Int, Int>): IntArray {
        val list = ArrayList<Int>()
        for ((color, count) in groups) repeat(count) { list.add(color) }
        return list.toIntArray()
    }

    @Test
    fun emptyInput_givesNoColours() {
        assertTrue(DominantColors.extract(IntArray(0)).isEmpty())
        assertTrue(DominantColors.extract(pixels(red to 10), maxColors = 0).isEmpty())
    }

    @Test
    fun mostCommonColourComesFirst() {
        val result = DominantColors.extract(pixels(red to 60, blue to 30, green to 10), maxColors = 3)
        assertEquals(listOf(red, blue, green), result)
    }

    @Test
    fun respectsTheRequestedCount() {
        val result = DominantColors.extract(pixels(red to 60, blue to 30, green to 10), maxColors = 2)
        assertEquals(listOf(red, blue), result)
    }

    @Test
    fun transparentPixelsAreIgnored() {
        val transparent = 0x00112233
        val result = DominantColors.extract(pixels(transparent to 100, red to 10))
        assertEquals(listOf(red), result)
    }

    @Test
    fun nearlyIdenticalColoursAreNotRepeated() {
        val darkRed = 0xFFE60000.toInt() // 25 steps away from pure red
        val result = DominantColors.extract(pixels(red to 50, darkRed to 30), maxColors = 2)
        assertEquals(listOf(red), result)
    }

    @Test
    fun resultsAreOpaque() {
        val result = DominantColors.extract(pixels(0xFF336699.toInt() to 20))
        for (color in result) assertEquals(255, Rgba.fromArgb(color).a)
    }
}
