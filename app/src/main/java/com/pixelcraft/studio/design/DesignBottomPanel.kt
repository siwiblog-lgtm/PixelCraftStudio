package com.pixelcraft.studio.design

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pixelcraft.studio.R
import com.pixelcraft.studio.core.theme.StudioCanvasBackdrop
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import com.pixelcraft.studio.core.color.ColorSwatchRow

@Composable
internal fun BottomPanel(
    viewModel: DesignViewModel,
    onAddImage: () -> Unit,
    onAddText: () -> Unit,
    onEditText: () -> Unit,
    onRenameLayer: () -> Unit,
    onOpenCanvas: () -> Unit
) {
    val layer = viewModel.selectedLayer
    val background = viewModel.document.backgroundArgb
    var showLayers by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 300.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (viewModel.drawMode) {
            BrushControls(viewModel)
        } else {
            // Add tools
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolButton(Icons.Filled.Brush, stringResource(R.string.design_draw)) {
                    viewModel.enterDrawMode()
                }
                ToolButton(Icons.Filled.AddPhotoAlternate, stringResource(R.string.tool_add_image), onAddImage)
                ToolButton(Icons.Filled.TextFields, stringResource(R.string.tool_add_text), onAddText)
                ToolButton(Icons.Filled.CropSquare, stringResource(R.string.shape_rect)) {
                    viewModel.addShape(ShapeKind.RECTANGLE)
                }
                ToolButton(Icons.Filled.RadioButtonUnchecked, stringResource(R.string.shape_circle)) {
                    viewModel.addShape(ShapeKind.ELLIPSE)
                }
                ToolButton(Icons.Filled.Remove, stringResource(R.string.shape_line)) {
                    viewModel.addShape(ShapeKind.LINE)
                }
                ToolButton(Icons.Filled.Layers, stringResource(R.string.design_layers)) {
                    showLayers = !showLayers
                }
                ToolButton(Icons.Filled.AspectRatio, stringResource(R.string.design_canvas), onOpenCanvas)
            }

            if (showLayers) {
                val layers = viewModel.document.layers
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    layers.asReversed().forEach { item ->
                        LayerRow(
                            layer = item,
                            selected = item.id == viewModel.selectedId,
                            onSelect = { viewModel.select(item.id) },
                            onToggleVisible = { viewModel.toggleVisibleOf(item.id) },
                            onToggleLock = { viewModel.toggleLockOf(item.id) },
                            onForward = { viewModel.moveLayer(item.id, 1) },
                            onBackward = { viewModel.moveLayer(item.id, -1) }
                        )
                    }
                }
            }

            if (layer != null) {
                // Actions for the selected layer
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (layer.content is LayerContent.Drawing) {
                        ActionIcon(Icons.Filled.Brush, stringResource(R.string.design_draw)) {
                            viewModel.enterDrawMode()
                        }
                    }
                    ActionIcon(Icons.Filled.ContentCopy, stringResource(R.string.duplicate)) {
                        viewModel.duplicateSelected()
                    }
                    ActionIcon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.move_up)) {
                        viewModel.bringForward()
                    }
                    ActionIcon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.move_down)) {
                        viewModel.sendBackward()
                    }
                    ActionIcon(
                        if (layer.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        stringResource(R.string.lock)
                    ) { viewModel.toggleLock() }
                    ActionIcon(
                        if (layer.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        stringResource(R.string.visibility)
                    ) { viewModel.toggleVisible() }
                    ActionIcon(
                        Icons.Filled.DriveFileRenameOutline,
                        stringResource(R.string.design_rename_layer),
                        onRenameLayer
                    )
                    if (layer.content is LayerContent.Text) {
                        ActionIcon(Icons.Filled.Edit, stringResource(R.string.design_edit_text), onEditText)
                    }
                    ActionIcon(Icons.Filled.Delete, stringResource(R.string.delete)) {
                        viewModel.deleteSelected()
                    }
                }

                // Opacity
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.opacity), style = MaterialTheme.typography.bodyMedium)
                    Text("${(layer.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.bodyMedium)
                }
                Slider(
                    value = layer.opacity,
                    onValueChange = { viewModel.setOpacityLive(it) },
                    onValueChangeFinished = { viewModel.finishEdit() },
                    valueRange = 0f..1f,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )

                // Colour (shapes and text only)
                if (layer.content is LayerContent.Shape || layer.content is LayerContent.Text) {
                    Text(stringResource(R.string.fill_color), style = MaterialTheme.typography.labelMedium)
                    ColorSwatchRow(
                        selected = when (val content = layer.content) {
                            is LayerContent.Shape -> content.fillArgb
                            is LayerContent.Text -> content.colorArgb
                            else -> null
                        },
                        onPick = { viewModel.setColor(it) }
                    )
                }
            } else {
                // Canvas background
                Text(stringResource(R.string.canvas_bg), style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = background == 0,
                        onClick = { viewModel.setBackground(0) },
                        label = { Text(stringResource(R.string.transparent)) }
                    )
                    FilterChip(
                        selected = background == 0xFFFFFFFF.toInt(),
                        onClick = { viewModel.setBackground(0xFFFFFFFF.toInt()) },
                        label = { Text(stringResource(R.string.design_bg_white)) }
                    )
                    FilterChip(
                        selected = background == 0xFF000000.toInt(),
                        onClick = { viewModel.setBackground(0xFF000000.toInt()) },
                        label = { Text(stringResource(R.string.design_bg_black)) }
                    )
                }
            }

            Text(
                text = stringResource(R.string.design_hint),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
