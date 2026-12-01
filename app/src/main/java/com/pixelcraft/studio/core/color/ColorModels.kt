package com.pixelcraft.studio.core.color

/**
 * The single source of truth for a colour in the app is an ARGB Int
 * (0xAARRGGBB). The classes below are views of that value.
 */

/** 8-bit channels, 0..255, alpha included. */
data class Rgba(val r: Int, val g: Int, val b: Int, val a: Int = 255) {

    init {
        require(r in 0..255 && g in 0..255 && b in 0..255 && a in 0..255) {
            "Channels must be between 0 and 255"
        }
    }

    fun toArgb(): Int = (a shl 24) or (r shl 16) or (g shl 8) or b

    companion object {
        fun fromArgb(argb: Int): Rgba = Rgba(
            r = (argb shr 16) and 0xFF,
            g = (argb shr 8) and 0xFF,
            b = argb and 0xFF,
            a = (argb ushr 24) and 0xFF
        )
    }
}

/** Hue 0..360 degrees, saturation and lightness 0..1, alpha 0..1. */
data class Hsl(val h: Float, val s: Float, val l: Float, val a: Float = 1f)

/** Hue 0..360 degrees, saturation and value (brightness) 0..1, alpha 0..1. */
data class Hsv(val h: Float, val s: Float, val v: Float, val a: Float = 1f)

/**
 * Cyan, magenta, yellow and key (black), each 0..1.
 *
 * The conversion from and to RGB is an APPROXIMATION. Real print colours
 * depend on an ICC profile and the printer, which this app does not use.
 */
data class Cmyk(val c: Float, val m: Float, val y: Float, val k: Float)
