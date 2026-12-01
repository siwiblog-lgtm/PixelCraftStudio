package com.pixelcraft.studio.core.color

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.abs

class ColorConverterTest {

    private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

    private fun assertClose(expected: Int, actual: Int, tolerance: Int = 1, label: String = "") {
        val e = Rgba.fromArgb(expected)
        val a = Rgba.fromArgb(actual)
        assertTrue("red $label $e vs $a", abs(e.r - a.r) <= tolerance)
        assertTrue("green $label $e vs $a", abs(e.g - a.g) <= tolerance)
        assertTrue("blue $label $e vs $a", abs(e.b - a.b) <= tolerance)
        assertTrue("alpha $label $e vs $a", abs(e.a - a.a) <= tolerance)
    }

    // ---- HEX ----

    @Test
    fun parseHex_acceptsThreeSixAndEightDigits() {
        assertEquals(argb(255, 255, 0, 0), ColorConverter.parseHex("#FF0000"))
        assertEquals(argb(255, 255, 0, 0), ColorConverter.parseHex("f00"))
        assertEquals(argb(255, 17, 34, 51), ColorConverter.parseHex("#123"))
        assertEquals(argb(128, 255, 0, 0), ColorConverter.parseHex("#80FF0000"))
        assertEquals(argb(255, 0, 255, 0), ColorConverter.parseHex("  #00ff00  "))
    }

    @Test
    fun parseHex_rejectsInvalidText() {
        for (text in listOf("", "#", "#12", "#1234", "#12345", "#1234567", "#GG0000", "red", "#12 456")) {
            assertNull("should reject '$text'", ColorConverter.parseHex(text))
        }
    }

    @Test
    fun toHex_usesUppercaseAndOptionalAlpha() {
        assertEquals("#FF0000", ColorConverter.toHex(argb(255, 255, 0, 0)))
        assertEquals("#000000", ColorConverter.toHex(argb(255, 0, 0, 0)))
        assertEquals("#80FF0000", ColorConverter.toHex(argb(128, 255, 0, 0), withAlpha = true))
        assertEquals("#0A0B0C", ColorConverter.toHex(argb(255, 10, 11, 12)))
    }

    @Test
    fun hex_roundTripsAnyColour() {
        val random = Random(1)
        repeat(2000) {
            val color = random.nextInt()
            assertEquals(color, ColorConverter.parseHex(ColorConverter.toHex(color, withAlpha = true)))
        }
    }

    @Test
    fun parseChannel_acceptsOnlyValidNumbers() {
        assertEquals(255, ColorConverter.parseChannel("255"))
        assertEquals(0, ColorConverter.parseChannel("0"))
        assertEquals(12, ColorConverter.parseChannel(" 12 "))
        assertNull(ColorConverter.parseChannel("256"))
        assertNull(ColorConverter.parseChannel("-1"))
        assertNull(ColorConverter.parseChannel("abc"))
        assertNull(ColorConverter.parseChannel(""))
    }

    // ---- HSL / HSV known values ----

    @Test
    fun hsl_ofPrimaryColours() {
        val red = ColorConverter.toHsl(argb(255, 255, 0, 0))
        assertEquals(0f, red.h, 0.01f)
        assertEquals(1f, red.s, 0.001f)
        assertEquals(0.5f, red.l, 0.001f)

        assertEquals(120f, ColorConverter.toHsl(argb(255, 0, 255, 0)).h, 0.01f)
        assertEquals(240f, ColorConverter.toHsl(argb(255, 0, 0, 255)).h, 0.01f)
    }

    @Test
    fun hsl_ofWhiteBlackAndGrey() {
        val white = ColorConverter.toHsl(argb(255, 255, 255, 255))
        assertEquals(0f, white.s, 0.001f)
        assertEquals(1f, white.l, 0.001f)

        val black = ColorConverter.toHsl(argb(255, 0, 0, 0))
        assertEquals(0f, black.s, 0.001f)
        assertEquals(0f, black.l, 0.001f)

        val grey = ColorConverter.toHsl(argb(255, 128, 128, 128))
        assertEquals(0f, grey.s, 0.001f)
        assertEquals(0.502f, grey.l, 0.001f)
    }

    @Test
    fun hsv_ofOrange() {
        val orange = ColorConverter.toHsv(argb(255, 255, 128, 0))
        assertEquals(30.12f, orange.h, 0.05f)
        assertEquals(1f, orange.s, 0.001f)
        assertEquals(1f, orange.v, 0.001f)
    }

    @Test
    fun hue_wrapsAroundThe360DegreeCircle() {
        assertEquals(
            ColorConverter.fromHsl(0f, 1f, 0.5f),
            ColorConverter.fromHsl(360f, 1f, 0.5f)
        )
        assertEquals(
            ColorConverter.fromHsl(240f, 1f, 0.5f),
            ColorConverter.fromHsl(-120f, 1f, 0.5f)
        )
        assertEquals(
            ColorConverter.fromHsv(120f, 1f, 1f),
            ColorConverter.fromHsv(480f, 1f, 1f)
        )
    }

    // ---- CMYK (approximate) ----

    @Test
    fun cmyk_ofPrimaryColours() {
        val red = ColorConverter.toCmyk(argb(255, 255, 0, 0))
        assertEquals(0f, red.c, 0.001f)
        assertEquals(1f, red.m, 0.001f)
        assertEquals(1f, red.y, 0.001f)
        assertEquals(0f, red.k, 0.001f)

        val black = ColorConverter.toCmyk(argb(255, 0, 0, 0))
        assertEquals(1f, black.k, 0.001f)
        assertEquals(0f, black.c, 0.001f)

        val white = ColorConverter.toCmyk(argb(255, 255, 255, 255))
        assertEquals(0f, white.k, 0.001f)
    }

    // ---- Round trips (the guarantee: at most 1 step of error per channel) ----

    @Test
    fun roundTrips_hsl_hsv_cmyk_stayWithinOneStep() {
        val random = Random(42)
        repeat(20000) { index ->
            val color = random.nextInt() or (0xFF shl 24).let { 0 }
            assertClose(color, ColorConverter.fromHsl(ColorConverter.toHsl(color)), label = "hsl#$index")
            assertClose(color, ColorConverter.fromHsv(ColorConverter.toHsv(color)), label = "hsv#$index")

            val rgbOnly = Rgba.fromArgb(color).copy(a = 255).toArgb()
            assertClose(
                rgbOnly,
                ColorConverter.fromCmyk(ColorConverter.toCmyk(rgbOnly)),
                label = "cmyk#$index"
            )
        }
    }

    @Test
    fun roundTrips_cornerColours() {
        val corners = listOf(
            argb(255, 0, 0, 0), argb(255, 255, 255, 255), argb(255, 255, 0, 0),
            argb(255, 0, 255, 0), argb(255, 0, 0, 255), argb(255, 1, 1, 1),
            argb(255, 254, 254, 254), argb(0, 12, 200, 33), argb(1, 250, 0, 250)
        )
        for (color in corners) {
            assertClose(color, ColorConverter.fromHsl(ColorConverter.toHsl(color)))
            assertClose(color, ColorConverter.fromHsv(ColorConverter.toHsv(color)))
        }
    }

    @Test
    fun withAlpha_changesOnlyTheAlpha() {
        val color = argb(255, 10, 20, 30)
        val faded = ColorConverter.withAlpha(color, 0.5f)
        val rgba = Rgba.fromArgb(faded)
        assertEquals(10, rgba.r)
        assertEquals(20, rgba.g)
        assertEquals(30, rgba.b)
        assertTrue(abs(rgba.a - 128) <= 1)
        assertNotNull(rgba)
    }
}
