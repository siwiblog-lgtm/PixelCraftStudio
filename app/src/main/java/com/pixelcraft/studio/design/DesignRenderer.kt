package com.pixelcraft.studio.design

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlin.math.max
import kotlin.math.roundToInt

/** A stroke still being drawn by the finger (not yet part of the document). */
class LiveStroke(val layerId: String, val stroke: Stroke)

/**
 * Draws a [DesignDocument] on an Android canvas. One instance must be used
 * from one thread at a time (it reuses paints and caches text layouts and
 * the pixels of drawing layers).
 */
class DesignRenderer {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val rect = RectF()
    private val textLayouts = HashMap<TextKey, StaticLayout>()

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val strokePath = Path()
    private val eraseMode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)

    private class DrawingCache(val bitmap: Bitmap, var strokes: List<Stroke>)

    private val drawingCaches = HashMap<String, DrawingCache>()
    private val scratchBitmaps = arrayOfNulls<Bitmap>(2)
    private var scratchIndex = 0

    private data class TextKey(val content: LayerContent.Text, val width: Int)

    private val checkerPaint: Paint by lazy {
        val tile = 32
        val bitmap = Bitmap.createBitmap(tile * 2, tile * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFFFFFFFF.toInt())
        val gray = Paint().apply { color = 0xFFE2E8F0.toInt() }
        canvas.drawRect(0f, 0f, tile.toFloat(), tile.toFloat(), gray)
        canvas.drawRect(tile.toFloat(), tile.toFloat(), tile * 2f, tile * 2f, gray)
        Paint().apply { shader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
    }

    /**
     * Draws the background and every visible layer. The canvas must already
     * be in document pixel space. Set [showTransparencyGrid] only for the
     * on-screen view, never for export. [live] is the stroke being drawn.
     */
    fun draw(
        canvas: Canvas,
        document: DesignDocument,
        images: Map<String, Bitmap>,
        showTransparencyGrid: Boolean,
        live: LiveStroke? = null
    ) {
        if (document.backgroundArgb != 0) {
            canvas.drawColor(document.backgroundArgb)
        } else if (showTransparencyGrid) {
            canvas.drawRect(0f, 0f, document.width.toFloat(), document.height.toFloat(), checkerPaint)
        }

        for (layer in document.layers) {
            if (layer.visible) drawLayer(canvas, layer, images, live)
        }

        pruneCaches(document)
    }

    /**
     * Frees the pixel caches. Only call this for a renderer used with a
     * software canvas (export), never for the one drawing on screen.
     */
    fun release() {
        drawingCaches.values.forEach { it.bitmap.recycle() }
        drawingCaches.clear()
        for (i in scratchBitmaps.indices) {
            scratchBitmaps[i]?.recycle()
            scratchBitmaps[i] = null
        }
    }

    fun measureTextHeight(content: LayerContent.Text, width: Int): Float =
        buildLayout(content, width.coerceAtLeast(1)).height.toFloat()

    private fun drawLayer(
        canvas: Canvas,
        layer: Layer,
        images: Map<String, Bitmap>,
        live: LiveStroke?
    ) {
        val t = layer.transform
        val saved = canvas.save()
        canvas.translate(t.centerX, t.centerY)
        canvas.rotate(t.rotationDeg)
        rect.set(-t.width / 2f, -t.height / 2f, t.width / 2f, t.height / 2f)

        when (val content = layer.content) {
            is LayerContent.Image -> drawImage(canvas, content, layer.opacity, images)
            is LayerContent.Shape -> drawShape(canvas, content, layer.opacity)
            is LayerContent.Text -> drawText(canvas, content, t.width, layer.opacity)
            is LayerContent.Drawing -> drawDrawing(canvas, layer, content, live)
        }
        canvas.restoreToCount(saved)
    }

    private fun drawImage(
        canvas: Canvas,
        content: LayerContent.Image,
        opacity: Float,
        images: Map<String, Bitmap>
    ) {
        val bitmap = images[content.sourceId] ?: return
        paint.style = Paint.Style.FILL
        paint.alpha = (opacity.coerceIn(0f, 1f) * 255f).roundToInt()
        canvas.drawBitmap(bitmap, null, rect, paint)
    }

    private fun drawShape(canvas: Canvas, content: LayerContent.Shape, opacity: Float) {
        paint.style = Paint.Style.FILL
        paint.color = withOpacity(content.fillArgb, opacity)
        when (content.kind) {
            ShapeKind.RECTANGLE -> canvas.drawRect(rect, paint)
            ShapeKind.ELLIPSE -> canvas.drawOval(rect, paint)
            ShapeKind.LINE -> {
                val radius = rect.height() / 2f
                canvas.drawRoundRect(rect, radius, radius, paint)
            }
        }

        if (content.kind != ShapeKind.LINE &&
            content.strokeWidth > 0f &&
            Color.alpha(content.strokeArgb) > 0
        ) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = content.strokeWidth
            paint.color = withOpacity(content.strokeArgb, opacity)
            if (content.kind == ShapeKind.RECTANGLE) canvas.drawRect(rect, paint)
            else canvas.drawOval(rect, paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawText(
        canvas: Canvas,
        content: LayerContent.Text,
        widthPx: Float,
        opacity: Float
    ) {
        val layout = layoutFor(content, widthPx.roundToInt().coerceAtLeast(1))
        layout.paint.color = withOpacity(content.colorArgb, opacity)
        val saved = canvas.save()
        canvas.translate(-widthPx / 2f, -layout.height / 2f)
        layout.draw(canvas)
        canvas.restoreToCount(saved)
    }

    // ---- Drawing layers ----

    private fun drawDrawing(
        canvas: Canvas,
        layer: Layer,
        content: LayerContent.Drawing,
        live: LiveStroke?
    ) {
        val cache = cacheFor(layer.id, content) ?: return
        val liveStroke = if (live != null && live.layerId == layer.id) live.stroke else null

        paint.style = Paint.Style.FILL
        paint.alpha = (layer.opacity.coerceIn(0f, 1f) * 255f).roundToInt()

        if (liveStroke == null || !liveStroke.erase) {
            canvas.drawBitmap(cache.bitmap, null, rect, paint)
            if (liveStroke != null) {
                // A brush stroke in progress is drawn directly on top (cheap).
                val saved = canvas.save()
                canvas.translate(rect.left, rect.top)
                canvas.scale(
                    rect.width() / content.baseWidth.coerceAtLeast(1),
                    rect.height() / content.baseHeight.coerceAtLeast(1)
                )
                drawStroke(canvas, liveStroke, layer.opacity)
                canvas.restoreToCount(saved)
            }
        } else {
            // An eraser in progress needs a temporary copy to erase from.
            val temp = nextScratch(cache.bitmap) ?: return
            temp.eraseColor(Color.TRANSPARENT)
            val scratchCanvas = Canvas(temp)
            scratchCanvas.drawBitmap(cache.bitmap, 0f, 0f, null)
            drawStroke(scratchCanvas, liveStroke, 1f)
            canvas.drawBitmap(temp, null, rect, paint)
        }
    }

    /** Returns the pixels of a drawing layer, drawing only what is new. */
    private fun cacheFor(layerId: String, content: LayerContent.Drawing): DrawingCache? {
        val width = content.baseWidth.coerceIn(1, DesignDocument.MAX_DRAWING_SIDE)
        val height = content.baseHeight.coerceIn(1, DesignDocument.MAX_DRAWING_SIDE)

        var cache = drawingCaches[layerId]
        if (cache != null && (cache.bitmap.width != width || cache.bitmap.height != height)) {
            // Not recycled on purpose: the screen may still be drawing it.
            drawingCaches.remove(layerId)
            cache = null
        }
        if (cache == null) {
            val bitmap = try {
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            } catch (e: OutOfMemoryError) {
                return null
            }
            cache = DrawingCache(bitmap, emptyList())
            drawingCaches[layerId] = cache
        }

        val target = content.strokes
        if (cache.strokes !== target) {
            val old = cache.strokes
            val canAppend = old.size <= target.size && old.indices.all { old[it] === target[it] }
            val start = if (canAppend) {
                old.size
            } else {
                cache.bitmap.eraseColor(Color.TRANSPARENT)
                0
            }
            val bitmapCanvas = Canvas(cache.bitmap)
            for (i in start until target.size) {
                drawStroke(bitmapCanvas, target[i], 1f)
            }
            cache.strokes = target
        }
        return cache
    }

    private fun nextScratch(source: Bitmap): Bitmap? {
        scratchIndex = (scratchIndex + 1) % scratchBitmaps.size
        var temp = scratchBitmaps[scratchIndex]
        if (temp == null || temp.width != source.width || temp.height != source.height) {
            temp = try {
                Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            } catch (e: OutOfMemoryError) {
                return null
            }
            scratchBitmaps[scratchIndex] = temp
        }
        return temp
    }

    private fun pruneCaches(document: DesignDocument) {
        if (drawingCaches.isEmpty()) return
        val alive = document.layers.map { it.id }.toSet()
        drawingCaches.keys.retainAll(alive)
    }

    /** Draws one smoothed stroke in the pixel space of its drawing layer. */
    private fun drawStroke(canvas: Canvas, stroke: Stroke, opacityMultiplier: Float) {
        val points = stroke.points
        if (points.size < 2) return

        val alpha = (stroke.opacity * opacityMultiplier).coerceIn(0f, 1f)
        strokePaint.xfermode = if (stroke.erase) eraseMode else null
        strokePaint.color = if (stroke.erase) {
            Color.argb((alpha * 255f).roundToInt(), 0, 0, 0)
        } else {
            withOpacity(stroke.colorArgb, alpha)
        }
        strokePaint.maskFilter = if (stroke.softness > 0.02f) {
            BlurMaskFilter(
                max(0.5f, stroke.widthPx * stroke.softness * 0.5f),
                BlurMaskFilter.Blur.NORMAL
            )
        } else {
            null
        }

        if (points.size < 4) {
            strokePaint.style = Paint.Style.FILL
            canvas.drawCircle(points[0], points[1], stroke.widthPx / 2f, strokePaint)
            return
        }

        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = stroke.widthPx
        strokePath.reset()
        strokePath.moveTo(points[0], points[1])
        var i = 2
        while (i + 3 < points.size) {
            val midX = (points[i] + points[i + 2]) / 2f
            val midY = (points[i + 1] + points[i + 3]) / 2f
            strokePath.quadTo(points[i], points[i + 1], midX, midY)
            i += 2
        }
        strokePath.lineTo(points[points.size - 2], points[points.size - 1])
        canvas.drawPath(strokePath, strokePaint)
    }

    // ---- Text ----

    private fun layoutFor(content: LayerContent.Text, width: Int): StaticLayout {
        val key = TextKey(content, width)
        textLayouts[key]?.let { return it }
        if (textLayouts.size > MAX_CACHED_LAYOUTS) textLayouts.clear()
        val layout = buildLayout(content, width)
        textLayouts[key] = layout
        return layout
    }

    private fun buildLayout(content: LayerContent.Text, width: Int): StaticLayout {
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = content.sizePx
            color = content.colorArgb
            typeface = if (content.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        return StaticLayout.Builder
            .obtain(content.text, 0, content.text.length, textPaint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .build()
    }

    private fun withOpacity(argb: Int, opacity: Float): Int {
        val alpha = (Color.alpha(argb) * opacity.coerceIn(0f, 1f)).roundToInt()
        return (alpha shl 24) or (argb and 0x00FFFFFF)
    }

    private companion object {
        const val MAX_CACHED_LAYOUTS = 64
    }
}
