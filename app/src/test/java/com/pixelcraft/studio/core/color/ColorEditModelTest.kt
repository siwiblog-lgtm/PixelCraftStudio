package com.pixelcraft.studio.core.color

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ColorEditModelTest {

    private val red = 0xFFFF0000.toInt()

    @Test
    fun hueIsKeptWhileTheColourIsGrey() {
        val model = ColorEditModel.of(red).withHsv(200f, 0f, 0.5f)
        assertEquals(200f, model.hsv.h, 0.01f)
        assertEquals(200f, model.hsl.h, 0.01f)
    }

    @Test
    fun hueIsKeptWhenTheColourIsBlack() {
        val model = ColorEditModel.of(red).withHsv(120f, 1f, 0f)
        assertEquals(0xFF000000.toInt(), model.argb)
        assertEquals(120f, model.hsv.h, 0.01f)
    }

    @Test
    fun hueIsKeptWhenSettingAGreyFromHex() {
        val coloured = ColorEditModel.of(red).withHsv(210f, 1f, 1f)
        val grey = coloured.withArgb(0xFF808080.toInt())
        assertEquals(210f, grey.hsv.h, 0.01f)
    }

    @Test
    fun alphaChangeKeepsTheRgbValues() {
        val base = ColorEditModel.of(0xFF336699.toInt())
        val faded = base.withAlpha(0.5f)

        val a = Rgba.fromArgb(base.argb)
        val b = Rgba.fromArgb(faded.argb)
        assertEquals(a.r, b.r)
        assertEquals(a.g, b.g)
        assertEquals(a.b, b.b)
        assertTrue(abs(b.a - 128) <= 1)
    }

    @Test
    fun editingHsvKeepsTheAlpha() {
        val model = ColorEditModel.of(0x80FF0000.toInt()).withHsv(120f, 1f, 1f)
        assertTrue(abs(Rgba.fromArgb(model.argb).a - 128) <= 1)
    }

    @Test
    fun hexUpdatesEveryOtherFormat() {
        val argb = ColorConverter.parseHex("#336699")!!
        val model = ColorEditModel.of(0xFFFF0000.toInt()).withArgb(argb)

        assertEquals("#336699", ColorConverter.toHex(model.argb))
        assertEquals(Rgba(0x33, 0x66, 0x99), Rgba.fromArgb(model.argb).copy(a = 255))
        assertEquals(210f, model.hsv.h, 0.5f)
        assertEquals(210f, model.hsl.h, 0.5f)
    }

    @Test
    fun hueWrapsWhenGivenAnAngleOutsideTheCircle() {
        // The colour is stored as 8-bit channels, so the hue read back from it
        // can differ from the requested angle by a fraction of a degree.
        assertEquals(10f, ColorEditModel.of(red).withHsv(370f, 1f, 1f).hsv.h, 0.5f)
        assertEquals(350f, ColorEditModel.of(red).withHsv(-10f, 1f, 1f).hsv.h, 0.5f)
    }
}
