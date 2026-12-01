package com.pixelcraft.studio.core.color

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ColorHarmonyTest {

    private val red = 0xFFFF0000.toInt()

    private fun assertClose(expected: Int, actual: Int, tolerance: Int = 1) {
        val e = Rgba.fromArgb(expected)
        val a = Rgba.fromArgb(actual)
        assertTrue("$e vs $a", abs(e.r - a.r) <= tolerance)
        assertTrue("$e vs $a", abs(e.g - a.g) <= tolerance)
        assertTrue("$e vs $a", abs(e.b - a.b) <= tolerance)
    }

    @Test
    fun complementaryOfRedIsCyan() {
        val set = ColorHarmony.generate(red, HarmonyType.COMPLEMENTARY)
        assertEquals(2, set.size)
        assertEquals(red, set[0])
        assertClose(0xFF00FFFF.toInt(), set[1])
    }

    @Test
    fun triadicOfRedIsRedGreenBlue() {
        val set = ColorHarmony.generate(red, HarmonyType.TRIADIC)
        assertEquals(3, set.size)
        assertEquals(red, set[0])
        assertClose(0xFF00FF00.toInt(), set[1])
        assertClose(0xFF0000FF.toInt(), set[2])
    }

    @Test
    fun setsHaveTheExpectedSizes() {
        assertEquals(3, ColorHarmony.generate(red, HarmonyType.ANALOGOUS).size)
        assertEquals(4, ColorHarmony.generate(red, HarmonyType.TETRADIC).size)
        assertEquals(3, ColorHarmony.generate(red, HarmonyType.SPLIT_COMPLEMENTARY).size)
        assertEquals(5, ColorHarmony.generate(red, HarmonyType.MONOCHROMATIC).size)
    }

    @Test
    fun firstColourIsAlwaysTheBaseColour() {
        val base = 0xFF3366CC.toInt()
        for (type in HarmonyType.values()) {
            val set = ColorHarmony.generate(base, type)
            if (type == HarmonyType.MONOCHROMATIC) {
                assertEquals(base, set[2])
            } else {
                assertEquals(base, set[0])
            }
        }
    }

    @Test
    fun alphaIsPreserved() {
        val translucent = 0x80FF0000.toInt()
        for (type in HarmonyType.values()) {
            for (color in ColorHarmony.generate(translucent, type)) {
                assertTrue(abs(Rgba.fromArgb(color).a - 128) <= 1)
            }
        }
    }

    @Test
    fun monochromaticGoesFromDarkToLight() {
        val set = ColorHarmony.generate(0xFF3366CC.toInt(), HarmonyType.MONOCHROMATIC)
        val lightness = set.map { ColorConverter.toHsl(it).l }
        for (i in 1 until lightness.size) {
            assertTrue("step $i", lightness[i] > lightness[i - 1])
        }
    }

    @Test
    fun greyHasNoHueSoTheSetRepeatsTheGrey() {
        val grey = 0xFF808080.toInt()
        for (color in ColorHarmony.generate(grey, HarmonyType.TRIADIC)) {
            assertClose(grey, color)
        }
    }
}
