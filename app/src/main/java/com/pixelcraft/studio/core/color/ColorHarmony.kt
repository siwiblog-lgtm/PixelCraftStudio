package com.pixelcraft.studio.core.color

enum class HarmonyType {
    COMPLEMENTARY,
    ANALOGOUS,
    TRIADIC,
    TETRADIC,
    SPLIT_COMPLEMENTARY,
    MONOCHROMATIC
}

/**
 * Builds matching colour sets from one base colour. The first colour of each
 * set is always the base colour itself. Grey colours have no hue, so hue-based
 * sets of a grey colour return the same grey repeatedly.
 */
object ColorHarmony {

    private val monochromeSteps = floatArrayOf(-0.30f, -0.15f, 0f, 0.15f, 0.30f)

    fun generate(argb: Int, type: HarmonyType): List<Int> {
        return when (type) {
            HarmonyType.COMPLEMENTARY -> rotated(argb, floatArrayOf(0f, 180f))
            HarmonyType.ANALOGOUS -> rotated(argb, floatArrayOf(0f, -30f, 30f))
            HarmonyType.TRIADIC -> rotated(argb, floatArrayOf(0f, 120f, 240f))
            HarmonyType.TETRADIC -> rotated(argb, floatArrayOf(0f, 90f, 180f, 270f))
            HarmonyType.SPLIT_COMPLEMENTARY -> rotated(argb, floatArrayOf(0f, 150f, 210f))
            HarmonyType.MONOCHROMATIC -> monochrome(argb)
        }
    }

    private fun rotated(argb: Int, offsets: FloatArray): List<Int> {
        val hsl = ColorConverter.toHsl(argb)
        return offsets.map { offset ->
            if (offset == 0f) argb else ColorConverter.fromHsl(hsl.h + offset, hsl.s, hsl.l, hsl.a)
        }
    }

    /** Same hue and saturation, lightness shifted in steps (darker to lighter). */
    private fun monochrome(argb: Int): List<Int> {
        val hsl = ColorConverter.toHsl(argb)
        return monochromeSteps.map { step ->
            if (step == 0f) argb else ColorConverter.fromHsl(hsl.h, hsl.s, hsl.l + step, hsl.a)
        }
    }
}
