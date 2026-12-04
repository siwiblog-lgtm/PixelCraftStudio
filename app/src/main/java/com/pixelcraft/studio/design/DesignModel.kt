package com.pixelcraft.studio.design

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class ShapeKind { RECTANGLE, ELLIPSE, LINE }

/**
 * One brush stroke. Points are flattened x,y pairs in the drawing layer's
 * base pixel space, so strokes stay sharp and can be undone one by one.
 */
@Serializable
data class Stroke(
    val points: List<Float>,
    val colorArgb: Int,
    val widthPx: Float,
    val opacity: Float = 1f,
    val softness: Float = 0f,
    val erase: Boolean = false
)

/** What a layer draws. Pure data, so documents are cheap to copy and save. */
@Serializable
sealed interface LayerContent {

    /** A photo stored outside the document and referenced by [sourceId]. */
    @Serializable
    @SerialName("image")
    data class Image(val sourceId: String) : LayerContent

    @Serializable
    @SerialName("text")
    data class Text(
        val text: String,
        val sizePx: Float = 64f,
        val colorArgb: Int = 0xFFFFFFFF.toInt(),
        val bold: Boolean = false
    ) : LayerContent

    @Serializable
    @SerialName("shape")
    data class Shape(
        val kind: ShapeKind,
        val fillArgb: Int = 0xFF6366F1.toInt(),
        val strokeArgb: Int = 0,
        val strokeWidth: Float = 0f
    ) : LayerContent

    /** Free drawing. [baseWidth] x [baseHeight] is the pixel space of the strokes. */
    @Serializable
    @SerialName("drawing")
    data class Drawing(
        val baseWidth: Int,
        val baseHeight: Int,
        val strokes: List<Stroke> = emptyList()
    ) : LayerContent
}

/** A position inside a layer, measured from its top-left corner in layer pixels. */
data class LocalPoint(val x: Float, val y: Float)

/**
 * Position and size of a layer in canvas pixels. The anchor is the layer
 * centre, so scaling and rotating keep the layer in place.
 */
@Serializable
data class LayerTransform(
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val rotationDeg: Float = 0f
) {
    fun movedBy(dx: Float, dy: Float): LayerTransform =
        copy(centerX = centerX + dx, centerY = centerY + dy)

    /** Uniform scale that never shrinks the layer below [MIN_SIZE]. */
    fun scaledBy(factor: Float): LayerTransform {
        if (factor <= 0f) return this
        val smallest = minOf(width, height).coerceAtLeast(1f)
        val limited = maxOf(factor, MIN_SIZE / smallest)
        return copy(width = width * limited, height = height * limited)
    }

    fun rotatedBy(deg: Float): LayerTransform =
        copy(rotationDeg = (((rotationDeg + deg) % 360f) + 360f) % 360f)

    /** Canvas point converted to the layer's own pixels (top-left origin). */
    fun toLocal(px: Float, py: Float): LocalPoint {
        val dx = px - centerX
        val dy = py - centerY
        val rad = rotationDeg * PI / 180.0
        val localX = dx * cos(rad) + dy * sin(rad)
        val localY = -dx * sin(rad) + dy * cos(rad)
        return LocalPoint((localX + width / 2f).toFloat(), (localY + height / 2f).toFloat())
    }

    /** True when the canvas point lies inside the (possibly rotated) layer. */
    fun containsPoint(px: Float, py: Float): Boolean {
        val dx = px - centerX
        val dy = py - centerY
        val rad = rotationDeg * PI / 180.0
        val localX = dx * cos(rad) + dy * sin(rad)
        val localY = -dx * sin(rad) + dy * cos(rad)
        return abs(localX) <= width / 2f && abs(localY) <= height / 2f
    }

    companion object {
        const val MIN_SIZE = 8f
    }
}

@Serializable
data class Layer(
    val id: String,
    val name: String,
    val content: LayerContent,
    val transform: LayerTransform,
    val opacity: Float = 1f,
    val visible: Boolean = true,
    val locked: Boolean = false
)

/** Layers are ordered from bottom (index 0) to top. Background 0 = transparent. */
@Serializable
data class DesignDocument(
    val width: Int,
    val height: Int,
    val backgroundArgb: Int = 0,
        val layers: List<Layer> = emptyList(),
    val palette: List<Int> = emptyList()
) {
    init {
        require(width in 1..MAX_SIDE && height in 1..MAX_SIDE) {
            "Canvas size must be between 1 and $MAX_SIDE pixels"
        }
    }

    fun layerById(id: String): Layer? = layers.firstOrNull { it.id == id }

    fun indexOf(id: String): Int = layers.indexOfFirst { it.id == id }

    /**
     * Top-most visible layer under the given canvas point. Drawing layers
     * cover the whole canvas, so they are skipped (select them in the panel).
     */
    fun hitTest(x: Float, y: Float): Layer? =
        layers.lastOrNull {
            it.visible &&
                it.content !is LayerContent.Drawing &&
                it.transform.containsPoint(x, y)
        }

    companion object {
        const val MAX_SIDE = 8192

        /** Largest side of a drawing layer's pixel space (limits memory use). */
        const val MAX_DRAWING_SIDE = 4096
    }
}
