package com.pixelcraft.studio.design

/**
 * Every edit is a command. Executing a command returns the new document and
 * the command that exactly undoes it, so history stores only small objects.
 */
interface DesignCommand {
    fun execute(document: DesignDocument): CommandResult
}

/** [inverse] is null when the command changed nothing. */
class CommandResult(val document: DesignDocument, val inverse: DesignCommand?)

class AddLayerCommand(
    private val layer: Layer,
    private val index: Int? = null
) : DesignCommand {
    override fun execute(document: DesignDocument): CommandResult {
        if (document.indexOf(layer.id) >= 0) return CommandResult(document, null)
        val position = (index ?: document.layers.size).coerceIn(0, document.layers.size)
        val updated = document.layers.toMutableList().apply { add(position, layer) }
        return CommandResult(document.copy(layers = updated), RemoveLayerCommand(layer.id))
    }
}

class RemoveLayerCommand(private val id: String) : DesignCommand {
    override fun execute(document: DesignDocument): CommandResult {
        val position = document.indexOf(id)
        if (position < 0) return CommandResult(document, null)
        val removed = document.layers[position]
        val updated = document.layers.toMutableList().apply { removeAt(position) }
        return CommandResult(
            document.copy(layers = updated),
            AddLayerCommand(removed, position)
        )
    }
}

/** Replaces the layer having the same id (move, resize, opacity, text, lock...). */
class UpdateLayerCommand(private val newLayer: Layer) : DesignCommand {
    override fun execute(document: DesignDocument): CommandResult {
        val position = document.indexOf(newLayer.id)
        if (position < 0) return CommandResult(document, null)
        val old = document.layers[position]
        if (old == newLayer) return CommandResult(document, null)
        val updated = document.layers.toMutableList().apply { set(position, newLayer) }
        return CommandResult(document.copy(layers = updated), UpdateLayerCommand(old))
    }
}

class ReorderLayerCommand(
    private val id: String,
    private val toIndex: Int
) : DesignCommand {
    override fun execute(document: DesignDocument): CommandResult {
        val from = document.indexOf(id)
        if (from < 0) return CommandResult(document, null)
        val target = toIndex.coerceIn(0, document.layers.lastIndex)
        if (from == target) return CommandResult(document, null)
        val updated = document.layers.toMutableList()
        val moved = updated.removeAt(from)
        updated.add(target, moved)
        return CommandResult(
            document.copy(layers = updated),
            ReorderLayerCommand(id, from)
        )
    }
}

class SetBackgroundCommand(private val argb: Int) : DesignCommand {
    override fun execute(document: DesignDocument): CommandResult {
        if (document.backgroundArgb == argb) return CommandResult(document, null)
        return CommandResult(
            document.copy(backgroundArgb = argb),
            SetBackgroundCommand(document.backgroundArgb)
        )
    }
}

/**
 * Changes the canvas size and keeps every layer centred, so the composition
 * does not drift to a corner. The inverse restores the old document exactly.
 */
class ResizeCanvasCommand(
    private val width: Int,
    private val height: Int
) : DesignCommand {
    override fun execute(document: DesignDocument): CommandResult {
        val valid = width in 1..DesignDocument.MAX_SIDE && height in 1..DesignDocument.MAX_SIDE
        if (!valid) return CommandResult(document, null)
        if (document.width == width && document.height == height) {
            return CommandResult(document, null)
        }

        val dx = (width - document.width) / 2f
        val dy = (height - document.height) / 2f
        val resized = document.copy(
            width = width,
            height = height,
            layers = document.layers.map { layer ->
                layer.copy(transform = layer.transform.movedBy(dx, dy))
            }
        )
        return CommandResult(resized, ReplaceDocumentCommand(document))
    }
}

/** Swaps the whole document. Used as an exact inverse for big changes. */
class ReplaceDocumentCommand(private val target: DesignDocument) : DesignCommand {
    override fun execute(document: DesignDocument): CommandResult {
        if (document == target) return CommandResult(document, null)
        return CommandResult(target, ReplaceDocumentCommand(document))
    }
}

/** Appends one brush stroke to a drawing layer. Undo removes exactly that stroke. */
class AddStrokeCommand(
    private val layerId: String,
    private val stroke: Stroke
) : DesignCommand {
    override fun execute(document: DesignDocument): CommandResult {
        val position = document.indexOf(layerId)
        if (position < 0) return CommandResult(document, null)
        val layer = document.layers[position]
        val content = layer.content as? LayerContent.Drawing ?: return CommandResult(document, null)

        val updatedLayer = layer.copy(content = content.copy(strokes = content.strokes + stroke))
        val updated = document.layers.toMutableList().apply { set(position, updatedLayer) }
        return CommandResult(document.copy(layers = updated), RemoveLastStrokeCommand(layerId))
    }
}

/** Removes the most recent stroke of a drawing layer (the inverse of adding one). */
class RemoveLastStrokeCommand(private val layerId: String) : DesignCommand {
    override fun execute(document: DesignDocument): CommandResult {
        val position = document.indexOf(layerId)
        if (position < 0) return CommandResult(document, null)
        val layer = document.layers[position]
        val content = layer.content as? LayerContent.Drawing ?: return CommandResult(document, null)
        if (content.strokes.isEmpty()) return CommandResult(document, null)

        val removed = content.strokes.last()
        val updatedLayer = layer.copy(content = content.copy(strokes = content.strokes.dropLast(1)))
        val updated = document.layers.toMutableList().apply { set(position, updatedLayer) }
        return CommandResult(document.copy(layers = updated), AddStrokeCommand(layerId, removed))
    }
}

/** Runs several commands as one undo step (used later for merge layers). */
class CompositeCommand(private val commands: List<DesignCommand>) : DesignCommand {
    override fun execute(document: DesignDocument): CommandResult {
        var current = document
        val inverses = ArrayList<DesignCommand>()
        for (command in commands) {
            val result = command.execute(current)
            current = result.document
            result.inverse?.let { inverses.add(it) }
        }
        if (inverses.isEmpty()) return CommandResult(document, null)
        return CommandResult(current, CompositeCommand(inverses.reversed()))
    }
}
