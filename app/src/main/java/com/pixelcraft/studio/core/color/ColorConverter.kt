package com.pixelcraft.studio.core.color

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Conversions between ARGB and HEX, RGB, HSL, HSV and (approximate) CMYK. */
object ColorConverter {

    // ---- HEX ----

    /** "#RRGGBB", or "#AARRGGBB" (Android order) when [withAlpha] is true. */
    fun toHex(argb: Int, withAlpha: Boolean = false): String {
        val c = Rgba.fromArgb(argb)
        val body = hex2(c.r) + hex2(c.g) + hex2(c.b)
        return if (withAlpha) "#" + hex2(c.a) + body else "#$body"
    }

    /**
     * Accepts "#RGB", "#RRGGBB" and "#AARRGGBB" (the leading # is optional and
     * spaces around the text are ignored). The 8-digit form follows the
     * Android order, alpha first. Returns null for anything else.
     */
    fun parseHex(text: String): Int? {
        var t = text.trim()
        if (t.startsWith("#")) t = t.substring(1)
        if (t.isEmpty()) return null
        if (!t.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null

        return when (t.length) {
            3 -> {
                val r = t.substring(0, 1).toInt(16) * 17
                val g = t.substring(1, 2).toInt(16) * 17
                val b = t.substring(2, 3).toInt(16) * 17
                Rgba(r, g, b).toArgb()
            }
            6 -> (0xFF000000L or t.toLong(16)).toInt()
            8 -> t.toLong(16).toInt()
            else -> null
        }
    }

    /** Parses a channel typed by the user, for example "128". Null when invalid. */
    fun parseChannel(text: String, maxValue: Int = 255): Int? {
        val value = text.trim().toIntOrNull() ?: return null
        return if (value in 0..maxValue) value else null
    }

    // ---- RGB / RGBA ----

    fun toRgba(argb: Int): Rgba = Rgba.fromArgb(argb)

    /** Same colour with a new alpha (0..1). */
    fun withAlpha(argb: Int, alpha: Float): Int {
        val a = to255(alpha.toDouble())
        return (a shl 24) or (argb and 0x00FFFFFF)
    }

    // ---- HSL ----

    fun toHsl(argb: Int): Hsl {
        val c = Rgba.fromArgb(argb)
        val r = c.r / 255.0
        val g = c.g / 255.0
        val b = c.b / 255.0
        val maxValue = max(r, max(g, b))
        val minValue = min(r, min(g, b))
        val delta = maxValue - minValue
        val l = (maxValue + minValue) / 2.0
        val s = if (delta == 0.0) 0.0 else delta / (1.0 - abs(2.0 * l - 1.0))
        return Hsl(
            h = hue(r, g, b, maxValue, delta).toFloat(),
            s = s.coerceIn(0.0, 1.0).toFloat(),
            l = l.toFloat(),
            a = c.a / 255f
        )
    }

    fun fromHsl(h: Float, s: Float, l: Float, alpha: Float = 1f): Int {
        val hh = normalizeHue(h.toDouble())
        val ss = s.toDouble().coerceIn(0.0, 1.0)
        val ll = l.toDouble().coerceIn(0.0, 1.0)
        val chroma = (1.0 - abs(2.0 * ll - 1.0)) * ss
        val m = ll - chroma / 2.0
        return fromHueChroma(hh, chroma, m, alpha)
    }

    fun fromHsl(hsl: Hsl): Int = fromHsl(hsl.h, hsl.s, hsl.l, hsl.a)

    // ---- HSV / HSB ----

    fun toHsv(argb: Int): Hsv {
        val c = Rgba.fromArgb(argb)
        val r = c.r / 255.0
        val g = c.g / 255.0
        val b = c.b / 255.0
        val maxValue = max(r, max(g, b))
        val minValue = min(r, min(g, b))
        val delta = maxValue - minValue
        val s = if (maxValue == 0.0) 0.0 else delta / maxValue
        return Hsv(
            h = hue(r, g, b, maxValue, delta).toFloat(),
            s = s.toFloat(),
            v = maxValue.toFloat(),
            a = c.a / 255f
        )
    }

    fun fromHsv(h: Float, s: Float, v: Float, alpha: Float = 1f): Int {
        val hh = normalizeHue(h.toDouble())
        val ss = s.toDouble().coerceIn(0.0, 1.0)
        val vv = v.toDouble().coerceIn(0.0, 1.0)
        val chroma = vv * ss
        val m = vv - chroma
        return fromHueChroma(hh, chroma, m, alpha)
    }

    fun fromHsv(hsv: Hsv): Int = fromHsv(hsv.h, hsv.s, hsv.v, hsv.a)

    // ---- CMYK (approximate) ----

    fun toCmyk(argb: Int): Cmyk {
        val c = Rgba.fromArgb(argb)
        val r = c.r / 255.0
        val g = c.g / 255.0
        val b = c.b / 255.0
        val k = 1.0 - max(r, max(g, b))
        if (k >= 1.0) return Cmyk(0f, 0f, 0f, 1f)
        val denominator = 1.0 - k
        return Cmyk(
            c = ((1.0 - r - k) / denominator).toFloat(),
            m = ((1.0 - g - k) / denominator).toFloat(),
            y = ((1.0 - b - k) / denominator).toFloat(),
            k = k.toFloat()
        )
    }

    fun fromCmyk(cmyk: Cmyk, alpha: Int = 255): Int {
        val k = cmyk.k.toDouble().coerceIn(0.0, 1.0)
        val r = 255.0 * (1.0 - cmyk.c.toDouble().coerceIn(0.0, 1.0)) * (1.0 - k)
        val g = 255.0 * (1.0 - cmyk.m.toDouble().coerceIn(0.0, 1.0)) * (1.0 - k)
        val b = 255.0 * (1.0 - cmyk.y.toDouble().coerceIn(0.0, 1.0)) * (1.0 - k)
        return Rgba(
            r = r.roundToInt().coerceIn(0, 255),
            g = g.roundToInt().coerceIn(0, 255),
            b = b.roundToInt().coerceIn(0, 255),
            a = alpha.coerceIn(0, 255)
        ).toArgb()
    }

    // ---- internals ----

    private fun hex2(value: Int): String =
        Integer.toHexString(value).uppercase().padStart(2, '0')

    private fun to255(value: Double): Int = (value * 255.0).roundToInt().coerceIn(0, 255)

    private fun normalizeHue(h: Double): Double = ((h % 360.0) + 360.0) % 360.0

    /** Hue in degrees (0..360) for a colour whose channels are 0..1. */
    private fun hue(r: Double, g: Double, b: Double, maxValue: Double, delta: Double): Double {
        if (delta == 0.0) return 0.0
        val sector = when (maxValue) {
            r -> ((g - b) / delta) % 6.0
            g -> (b - r) / delta + 2.0
            else -> (r - g) / delta + 4.0
        }
        val degrees = sector * 60.0
        return if (degrees < 0.0) degrees + 360.0 else degrees
    }

    /** Shared last step of HSL and HSV: hue sector, chroma and lightness offset. */
    private fun fromHueChroma(hue: Double, chroma: Double, m: Double, alpha: Float): Int {
        val x = chroma * (1.0 - abs((hue / 60.0) % 2.0 - 1.0))
        val r: Double
        val g: Double
        val b: Double
        when {
            hue < 60.0 -> { r = chroma; g = x; b = 0.0 }
            hue < 120.0 -> { r = x; g = chroma; b = 0.0 }
            hue < 180.0 -> { r = 0.0; g = chroma; b = x }
            hue < 240.0 -> { r = 0.0; g = x; b = chroma }
            hue < 300.0 -> { r = x; g = 0.0; b = chroma }
            else -> { r = chroma; g = 0.0; b = x }
        }
        return Rgba(
            r = to255(r + m),
            g = to255(g + m),
            b = to255(b + m),
            a = to255(alpha.toDouble())
        ).toArgb()
    }
}
