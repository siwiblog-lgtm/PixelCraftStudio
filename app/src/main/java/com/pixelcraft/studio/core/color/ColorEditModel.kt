package com.pixelcraft.studio.core.color

/**
 * State of the colour editor: the colour itself plus the hue, which is kept
 * separately because grey and black colours have no hue of their own. Without
 * it the hue would jump to red every time the user passes through grey.
 */
data class ColorEditModel(val argb: Int, val hue: Float) {

    /** Alpha from 0 to 1. */
    val alpha: Float
        get() = Rgba.fromArgb(argb).a / 255f

    /** HSV view; the stored hue is used when the colour has no hue (grey, black). */
    val hsv: Hsv
        get() {
            val value = ColorConverter.toHsv(argb)
            return if (value.s < EPSILON || value.v < EPSILON) value.copy(h = hue) else value
        }

    /** HSL view; the stored hue is used when the colour has no hue (grey, black, white). */
    val hsl: Hsl
        get() {
            val value = ColorConverter.toHsl(argb)
            val hueless = value.s < EPSILON || value.l < EPSILON || value.l > 1f - EPSILON
            return if (hueless) value.copy(h = hue) else value
        }

    fun withArgb(newArgb: Int): ColorEditModel {
        val value = ColorConverter.toHsv(newArgb)
        val hueless = value.s < EPSILON || value.v < EPSILON
        return ColorEditModel(newArgb, if (hueless) hue else value.h)
    }

    fun withHsv(h: Float, s: Float, v: Float): ColorEditModel {
        val normalized = normalizeHue(h)
        return ColorEditModel(ColorConverter.fromHsv(normalized, s, v, alpha), normalized)
    }

    fun withHsl(h: Float, s: Float, l: Float): ColorEditModel {
        val normalized = normalizeHue(h)
        return ColorEditModel(ColorConverter.fromHsl(normalized, s, l, alpha), normalized)
    }

    fun withAlpha(newAlpha: Float): ColorEditModel =
        copy(argb = ColorConverter.withAlpha(argb, newAlpha.coerceIn(0f, 1f)))

    companion object {
        private const val EPSILON = 0.001f

        fun of(argb: Int): ColorEditModel =
            ColorEditModel(argb, ColorConverter.toHsv(argb).h)

        private fun normalizeHue(h: Float): Float = ((h % 360f) + 360f) % 360f
    }
}
