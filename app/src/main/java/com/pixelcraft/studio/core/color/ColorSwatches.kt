package com.pixelcraft.studio.core.color

/** The one place that defines the quick colours and the default tool colours. */
object ColorSwatches {

    val defaults: List<Int> = listOf(
        0xFFFFFFFF.toInt(), 0xFF111827.toInt(), 0xFFEF4444.toInt(), 0xFFF97316.toInt(),
        0xFFFACC15.toInt(), 0xFF22C55E.toInt(), 0xFF06B6D4.toInt(), 0xFF6366F1.toInt(),
        0xFFEC4899.toInt()
    )

    val defaultShapeFill: Int = 0xFF6366F1.toInt()
    val defaultText: Int = 0xFF111827.toInt()
    val defaultBrush: Int = 0xFF111827.toInt()
}
