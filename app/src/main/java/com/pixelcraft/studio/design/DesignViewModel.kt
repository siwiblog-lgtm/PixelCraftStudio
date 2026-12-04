package com.pixelcraft.studio.design

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixelcraft.studio.core.color.ColorSwatches
import com.pixelcraft.studio.photo.ExportFormat
import com.pixelcraft.studio.photo.PhotoIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.min

/** Bridges the pure [DesignEditor] to Compose state and project storage. */
class DesignViewModel : ViewModel() {

    private var editor = DesignEditor(blankDocument())

    var document by mutableStateOf(editor.document)
        private set

    var selectedId by mutableStateOf<String?>(null)
        private set

    var canUndo by mutableStateOf(false)
        private set

    var canRedo by mutableStateOf(false)
        private set

    var isLoading by mutableStateOf(false)
        private set

    var isSaving by mutableStateOf(false)
        private set

    var projectName by mutableStateOf(defaultName())
        private set

    // ---- Drawing state ----

    var drawMode by mutableStateOf(false)
        private set

    var brushSize by mutableFloatStateOf(24f)
        private set

    var brushOpacity by mutableFloatStateOf(1f)
        private set

    var brushSoftness by mutableFloatStateOf(0.2f)
        private set

        var brushColor by mutableIntStateOf(ColorSwatches.defaultBrush)
        private set

    var eraser by mutableStateOf(false)
        private set

    /** The stroke being drawn right now (shown live, not yet in the document). */
    var liveStroke by mutableStateOf<LiveStroke?>(null)
        private set

    private val livePoints = ArrayList<Float>()
    private var liveLayer: Layer? = null
    private var liveContent: LayerContent.Drawing? = null

    /** Decoded bitmaps of image layers, keyed by [LayerContent.Image.sourceId]. */
    val images = HashMap<String, Bitmap>()

    val selectedLayer: Layer?
        get() = selectedId?.let { document.layerById(it) }

    private val measurer = DesignRenderer()
    private var layerCounter = 0
    private var editActive = false

    private var store: DesignProjectStore? = null
    private var projectId: String? = null
    private var autosaveJob: Job? = null
    private val saveMutex = Mutex()

    private fun sync(autosave: Boolean = true) {
        document = editor.document
        selectedId = editor.selectedId
        canUndo = editor.canUndo
        canRedo = editor.canRedo
        if (autosave) scheduleAutosave()
    }

    private fun newId(): String = UUID.randomUUID().toString()

    private fun nextName(): String {
        layerCounter++
        return "Layer $layerCounter"
    }

    // ---- Projects ----

    /**
     * Opens a saved project, or starts a new blank one when [id] has no file.
     * Calling it again with the same id (for example after rotation) does nothing.
     */
    fun openProject(projectStore: DesignProjectStore, id: String) {
        store = projectStore
        if (projectId == id) return
        autosaveJob?.cancel()
        projectId = id

        viewModelScope.launch {
            isLoading = true
            val loaded = withContext(Dispatchers.IO) {
                try {
                    projectStore.load(id)
                } catch (e: Exception) {
                    null
                } catch (e: OutOfMemoryError) {
                    null
                }
            }

            images.clear()
            editActive = false
            drawMode = false
            cancelStroke()
            if (loaded != null) {
                editor = DesignEditor(loaded.document)
                images.putAll(loaded.images)
                projectName = loaded.name
                layerCounter = loaded.document.layers.size
            } else {
                editor = DesignEditor(blankDocument())
                projectName = defaultName()
                layerCounter = 0
            }
            sync(autosave = false)
            isLoading = false
        }
    }

    fun renameProject(newName: String) {
        val clean = newName.trim().take(60)
        if (clean.isNotEmpty() && clean != projectName) {
            projectName = clean
            scheduleAutosave()
        }
    }

    /** Writes the project to disk now (call when the screen goes to background). */
    fun saveNow() {
        val id = projectId ?: return
        val projectStore = store ?: return
        val snapshot = editor.document
        // Do not create files for projects the user never touched.
        if (snapshot.layers.isEmpty() && !projectStore.exists(id)) return

        val imageSnapshot = HashMap(images)
        val name = projectName
        viewModelScope.launch(Dispatchers.IO) {
            saveMutex.withLock {
                runCatching { projectStore.save(id, name, snapshot, imageSnapshot) }
            }
        }
    }

    private fun scheduleAutosave() {
        if (projectId == null || store == null) return
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(AUTOSAVE_DELAY_MS)
            saveNow()
        }
    }

    // ---- Adding layers ----

    fun addShape(kind: ShapeKind) {
        val doc = editor.document
        val (width, height) = when (kind) {
            ShapeKind.RECTANGLE -> 400f to 300f
            ShapeKind.ELLIPSE -> 360f to 360f
            ShapeKind.LINE -> 500f to 14f
        }
        editor.addLayer(
            Layer(
                id = newId(),
                name = nextName(),
                                content = LayerContent.Shape(kind, fillArgb = ColorSwatches.defaultShapeFill),
                transform = LayerTransform(doc.width / 2f, doc.height / 2f, width, height)
            )
        )
        sync()
    }

    fun addText(text: String) {
        val doc = editor.document
        val content = LayerContent.Text(
            text = text,
            sizePx = doc.width * 0.08f,
                        colorArgb = ColorSwatches.defaultText,
            bold = true
        )
        val width = doc.width * 0.7f
        val height = measurer.measureTextHeight(content, width.toInt()) + TEXT_PADDING
        editor.addLayer(
            Layer(
                id = newId(),
                name = nextName(),
                content = content,
                transform = LayerTransform(doc.width / 2f, doc.height / 2f, width, height)
            )
        )
        sync()
    }

    fun addImage(resolver: ContentResolver, uri: Uri, onError: () -> Unit) {
        viewModelScope.launch {
            isLoading = true
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    PhotoIO.load(resolver, uri, IMAGE_MAX_SIDE)
                }
                val doc = editor.document
                val scale = min(
                    doc.width * 0.6f / bitmap.width,
                    doc.height * 0.6f / bitmap.height
                )
                val id = newId()
                images[id] = bitmap
                editor.addLayer(
                    Layer(
                        id = newId(),
                        name = nextName(),
                        content = LayerContent.Image(id),
                        transform = LayerTransform(
                            doc.width / 2f,
                            doc.height / 2f,
                            bitmap.width * scale,
                            bitmap.height * scale
                        )
                    )
                )
                sync()
            } catch (e: Exception) {
                onError()
            } catch (e: OutOfMemoryError) {
                onError()
            } finally {
                isLoading = false
            }
        }
    }

    // ---- Drawing ----

    /** Starts drawing on the selected drawing layer, or on a new one. */
    fun enterDrawMode() {
        val current = editor.selectedLayer
        val usable = current != null &&
            current.content is LayerContent.Drawing &&
            !current.locked &&
            current.visible
        if (!usable) {
            val doc = editor.document
            editor.addLayer(
                Layer(
                    id = newId(),
                    name = nextName(),
                    content = LayerContent.Drawing(
                        baseWidth = min(doc.width, DesignDocument.MAX_DRAWING_SIDE),
                        baseHeight = min(doc.height, DesignDocument.MAX_DRAWING_SIDE)
                    ),
                    transform = LayerTransform(
                        doc.width / 2f,
                        doc.height / 2f,
                        doc.width.toFloat(),
                        doc.height.toFloat()
                    )
                )
            )
        }
        drawMode = true
        sync()
    }

    fun exitDrawMode() {
        cancelStroke()
        drawMode = false
    }

    // @JvmName avoids a clash with the private property setters generated by Kotlin.

    @JvmName("applyBrushSize")
    fun setBrushSize(value: Float) {
        brushSize = value.coerceIn(MIN_BRUSH, MAX_BRUSH)
    }

    @JvmName("applyBrushOpacity")
    fun setBrushOpacity(value: Float) {
        brushOpacity = value.coerceIn(0.05f, 1f)
    }

    @JvmName("applyBrushSoftness")
    fun setBrushSoftness(value: Float) {
        brushSoftness = value.coerceIn(0f, 1f)
    }

    @JvmName("applyBrushColor")
    fun setBrushColor(argb: Int) {
        brushColor = argb
        eraser = false
    }

    @JvmName("applyEraser")
    fun setEraser(enabled: Boolean) {
        eraser = enabled
    }

    fun beginStroke(docX: Float, docY: Float) {
        if (!drawMode) return
        val layer = editor.selectedLayer ?: return
        val content = layer.content as? LayerContent.Drawing ?: return
        if (layer.locked || !layer.visible) return

        liveLayer = layer
        liveContent = content
        livePoints.clear()
        appendPoint(layer, content, docX, docY, force = true)
        publishLiveStroke()
    }

    fun extendStroke(docX: Float, docY: Float) {
        val layer = liveLayer ?: return
        val content = liveContent ?: return
        if (appendPoint(layer, content, docX, docY, force = false)) {
            publishLiveStroke()
        }
    }

    fun endStroke() {
        val live = liveStroke
        liveStroke = null
        liveLayer = null
        liveContent = null
        livePoints.clear()
        if (live != null && live.stroke.points.size >= 2) {
            editor.execute(AddStrokeCommand(live.layerId, live.stroke))
            sync()
        }
    }

    /** Throws the stroke away (used when a second finger touches the screen). */
    fun cancelStroke() {
        liveStroke = null
        liveLayer = null
        liveContent = null
        livePoints.clear()
    }

    private fun appendPoint(
        layer: Layer,
        content: LayerContent.Drawing,
        docX: Float,
        docY: Float,
        force: Boolean
    ): Boolean {
        val local = layer.transform.toLocal(docX, docY)
        val baseX = local.x * content.baseWidth / layer.transform.width
        val baseY = local.y * content.baseHeight / layer.transform.height

        if (!force && livePoints.size >= 2) {
            val dx = baseX - livePoints[livePoints.size - 2]
            val dy = baseY - livePoints[livePoints.size - 1]
            if (dx * dx + dy * dy < MIN_POINT_DISTANCE_SQ) return false
        }
        livePoints.add(baseX)
        livePoints.add(baseY)
        return true
    }

    private fun publishLiveStroke() {
        val layer = liveLayer ?: return
        val content = liveContent ?: return
        // Brush size is in canvas pixels; strokes are stored in layer pixels.
        val widthInLayerPixels = brushSize * content.baseWidth / layer.transform.width
        liveStroke = LiveStroke(
            layerId = layer.id,
            stroke = Stroke(
                points = livePoints.toList(),
                colorArgb = brushColor,
                widthPx = widthInLayerPixels,
                opacity = brushOpacity,
                softness = brushSoftness,
                erase = eraser
            )
        )
    }

    // ---- Selection ----

    fun select(id: String?) {
        editor.select(id)
        sync(autosave = false)
    }

    // ---- Live edits (gestures and sliders): many updates, one undo step ----

    fun transformSelected(dx: Float, dy: Float, zoom: Float, rotationDeg: Float) {
        editLive { layer ->
            var t = layer.transform.movedBy(dx, dy)
            if (zoom != 1f) t = t.scaledBy(zoom)
            if (rotationDeg != 0f) t = t.rotatedBy(rotationDeg)
            layer.copy(transform = t)
        }
    }

    fun setOpacityLive(value: Float) {
        editLive { it.copy(opacity = value.coerceIn(0f, 1f)) }
    }

    fun editLive(change: (Layer) -> Layer) {
        if (!editActive) editActive = editor.beginGesture()
        if (editActive) {
            editor.updateGesture(change)
            sync()
        }
    }

    fun finishEdit() {
        if (editActive) {
            editor.endGesture()
            editActive = false
            sync()
        }
    }

    // ---- One-shot edits ----

    fun undo() {
        editor.undo()
        sync()
    }

    fun redo() {
        editor.redo()
        sync()
    }

    fun deleteSelected() {
        editor.deleteSelected()
        sync()
    }

    fun duplicateSelected() {
        editor.duplicateSelected(newId())
        sync()
    }

    fun bringForward() {
        editor.bringSelectedForward()
        sync()
    }

    fun sendBackward() {
        editor.sendSelectedBackward()
        sync()
    }

    fun toggleLock() {
        editor.toggleLockSelected()
        sync()
    }

    fun toggleVisible() {
        val layer = editor.selectedLayer ?: return
        toggleVisibleOf(layer.id)
    }

    // ---- Layers panel: actions on any layer, not only the selected one ----

    fun toggleVisibleOf(id: String) {
        val layer = editor.document.layerById(id) ?: return
        // Visibility is allowed even when the layer is locked.
        editor.execute(UpdateLayerCommand(layer.copy(visible = !layer.visible)))
        sync()
    }

    fun toggleLockOf(id: String) {
        val layer = editor.document.layerById(id) ?: return
        editor.execute(UpdateLayerCommand(layer.copy(locked = !layer.locked)))
        sync()
    }

    /** [delta] +1 moves the layer one step towards the top, -1 towards the bottom. */
    fun moveLayer(id: String, delta: Int) {
        val index = editor.document.indexOf(id)
        if (index < 0) return
        editor.execute(ReorderLayerCommand(id, index + delta))
        sync()
    }

    fun renameLayer(id: String, newName: String) {
        val clean = newName.trim().take(40)
        if (clean.isEmpty()) return
        val layer = editor.document.layerById(id) ?: return
        editor.execute(UpdateLayerCommand(layer.copy(name = clean)))
        sync()
    }

    fun resizeCanvas(width: Int, height: Int) {
        editor.execute(ResizeCanvasCommand(width, height))
        sync()
    }

    fun setColor(argb: Int) {
        editor.updateSelected { layer ->
            when (val content = layer.content) {
                is LayerContent.Shape -> layer.copy(content = content.copy(fillArgb = argb))
                is LayerContent.Text -> layer.copy(content = content.copy(colorArgb = argb))
                is LayerContent.Image -> layer
                is LayerContent.Drawing -> layer
            }
        }
        sync()
    }

    fun updateText(newText: String) {
        editor.updateSelected { layer ->
            val content = layer.content as? LayerContent.Text ?: return@updateSelected layer
            val updated = content.copy(text = newText)
            val height = measurer.measureTextHeight(updated, layer.transform.width.toInt()) + TEXT_PADDING
            layer.copy(
                content = updated,
                transform = layer.transform.copy(height = height)
            )
        }
        sync()
    }

        // ---- Project colour palette (saved with the project) ----

    fun addToProjectPalette(argb: Int) {
        val current = editor.document.palette
        val limit = com.pixelcraft.studio.core.color.ColorLibrary.MAX_PROJECT_COLORS
        if (argb in current || current.size >= limit) return
        editor.execute(SetPaletteCommand(current + argb))
        sync()
    }

    fun removeFromProjectPalette(argb: Int) {
        val current = editor.document.palette
        if (argb !in current) return
        editor.execute(SetPaletteCommand(current.filter { it != argb }))
        sync()
    }

    // ---- Export ----

    fun export(
        resolver: ContentResolver,
        format: ExportFormat,
        quality: Int,
        onResult: (Result<Uri>) -> Unit
    ) {
        val doc = editor.document
        val imageSnapshot = HashMap(images)

        viewModelScope.launch {
            isSaving = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bitmap = Bitmap.createBitmap(doc.width, doc.height, Bitmap.Config.ARGB_8888)
                    val renderer = DesignRenderer()
                    try {
                        renderer.draw(Canvas(bitmap), doc, imageSnapshot, showTransparencyGrid = false)
                        PhotoIO.save(resolver, bitmap, format, quality, fileName())
                    } finally {
                        renderer.release()
                        bitmap.recycle()
                    }
                }
            }
            isSaving = false
            onResult(result)
        }
    }

    private fun fileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "PixelCraft_Design_$stamp"
    }

    private companion object {
        const val TEXT_PADDING = 24f
        const val IMAGE_MAX_SIDE = 2048
        const val AUTOSAVE_DELAY_MS = 1500L
        const val MIN_BRUSH = 2f
        const val MAX_BRUSH = 200f
        const val MIN_POINT_DISTANCE_SQ = 2.25f

        fun blankDocument() =
            DesignDocument(width = 1080, height = 1080, backgroundArgb = 0xFFFFFFFF.toInt())

        fun defaultName(): String {
            val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            return "Design $stamp"
        }
    }
}
