package com.pixelcraft.studio.core.color

/**
 * Finds the main colours of an image from its pixels (ARGB ints).
 *
 * Colours are grouped into 4096 buckets (4 bits per channel); the most common
 * buckets win, and a bucket is skipped when its average colour is too close to
 * a colour already chosen. Pass a SMALL copy of the image (about 128 px) so the
 * work stays fast; this class has no Android dependency.
 */
object DominantColors {

    private const val BUCKETS = 4096
    private const val MIN_ALPHA = 128

    /** Up to [maxColors] opaque colours, most common first. */
    fun extract(pixels: IntArray, maxColors: Int = 6, minDistance: Int = 48): List<Int> {
        if (pixels.isEmpty() || maxColors <= 0) return emptyList()

        val counts = IntArray(BUCKETS)
        val sumR = LongArray(BUCKETS)
        val sumG = LongArray(BUCKETS)
        val sumB = LongArray(BUCKETS)

        for (pixel in pixels) {
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha < MIN_ALPHA) continue
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
            counts[key]++
            sumR[key] += r.toLong()
            sumG[key] += g.toLong()
            sumB[key] += b.toLong()
        }

        val order = (0 until BUCKETS)
            .filter { counts[it] > 0 }
            .sortedByDescending { counts[it] }

        val limitSquared = minDistance.toLong() * minDistance.toLong()
        val result = ArrayList<Int>()
        for (key in order) {
            if (result.size >= maxColors) break
            val n = counts[key].toLong()
            val r = (sumR[key] / n).toInt()
            val g = (sumG[key] / n).toInt()
            val b = (sumB[key] / n).toInt()

            val tooClose = result.any { chosen ->
                val dr = ((chosen shr 16) and 0xFF) - r
                val dg = ((chosen shr 8) and 0xFF) - g
                val db = (chosen and 0xFF) - b
                (dr * dr + dg * dg + db * db).toLong() < limitSquared
            }
            if (!tooClose) result.add(Rgba(r, g, b).toArgb())
        }
        return result
    }
}
