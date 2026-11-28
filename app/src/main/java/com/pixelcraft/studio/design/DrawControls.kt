package com.pixelcraft.studio.design

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pixelcraft.studio.R
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val BrushColors = listOf(
    0xFFFFFFFF.toInt(), 0xFF111827.toInt(), 0xFFEF4444.toInt(), 0xFFF97316.toInt(),
    0xFFFACC15.toInt(), 0xFF22C55E.toInt(), 0xFF06B6D4.toInt(), 0xFF6366F1.toInt(),
    0xFFEC4899.toInt()
)

private val OpacityPresets = listOf(0.25f, 0.5f, 0.75f, 1f)

/** Brush and eraser settings shown while the draw mode is active. */
@Composable
fun BrushControls(viewModel: DesignViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = !viewModel.eraser,
            onClick = { viewModel.setEraser(false) },
            label = { Text(stringResource(R.string.design_brush)) }
        )
        FilterChip(
            selected = viewModel.eraser,
            onClick = { viewModel.setEraser(true) },
            label = { Text(stringResource(R.string.design_eraser)) }
        )
        Spacer(modifier = Modifier.weight(1f))
        Button(onClick = { viewModel.exitDrawMode() }) {
            Text(stringResource(R.string.done))
        }
    }

    BrushPreview(
        brushSize = viewModel.brushSize,
        opacity = viewModel.brushOpacity,
        softness = viewModel.brushSoftness,
        colorArgb = viewModel.brushColor,
        eraser = viewModel.eraser
    )

    BrushSlider(
        label = stringResource(R.string.font_size),
        valueText = "${viewModel.brushSize.roundToInt()} px",
        value = viewModel.brushSize,
        range = 2f..200f,
        onChange = { viewModel.setBrushSize(it) }
    )

    // Quick opacity buttons: one tap instead of dragging.
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OpacityPresets.forEach { preset ->
            FilterChip(
                selected = abs(viewModel.brushOpacity - preset) < 0.02f,
                onClick = { viewModel.setBrushOpacity(preset) },
                label = { Text("${(preset * 100).roundToInt()}%") }
            )
        }
    }
    BrushSlider(
        label = stringResource(R.string.opacity),
        valueText = "${(viewModel.brushOpacity * 100).roundToInt()}%",
        value = viewModel.brushOpacity,
        range = 0.05f..1f,
        onChange = { viewModel.setBrushOpacity(it) }
    )

    BrushSlider(
        label = stringResource(R.string.design_softness),
        valueText = "${(viewModel.brushSoftness * 100).roundToInt()}%",
        value = viewModel.brushSoftness,
        range = 0f..1f,
        onChange = { viewModel.setBrushSoftness(it) }
    )

    if (!viewModel.eraser) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BrushColors.forEach { argb ->
                val selected = viewModel.brushColor == argb
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .clickable { viewModel.setBrushColor(argb) }
                )
            }
        }
    }

    Text(
        text = stringResource(R.string.design_draw_hint),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun BrushSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(valueText, style = MaterialTheme.typography.bodyMedium)
        }
        // Extra side padding keeps the thumb away from the screen edge.
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        )
    }
}

/** A sample stroke that shows the current brush settings. */
@Composable
private fun BrushPreview(
    brushSize: Float,
    opacity: Float,
    softness: Float,
    colorArgb: Int,
    eraser: Boolean
) {
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
    val path = remember { Path() }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(8.dp))
    ) {
        // Checkerboard, so transparency is easy to see.
        val cell = 16.dp.toPx()
        val columns = ceil(size.width / cell).toInt()
        val rows = ceil(size.height / cell).toInt()
        for (row in 0 until rows) {
            for (column in 0 until columns) {
                val light = (row + column) % 2 == 0
                drawRect(
                    color = if (light) Color(0xFFF1F5F9) else Color(0xFFCBD5E1),
                    topLeft = Offset(column * cell, row * cell),
                    size = Size(cell, cell)
                )
            }
        }

        val width = min(brushSize, size.height * 0.8f)
        val base = if (eraser) 0xFF64748B.toInt() else colorArgb
        val alpha = (android.graphics.Color.alpha(base) * opacity.coerceIn(0f, 1f)).roundToInt()

        paint.strokeWidth = width
        paint.color = (alpha shl 24) or (base and 0x00FFFFFF)
        paint.maskFilter = if (softness > 0.02f) {
            BlurMaskFilter(max(0.5f, width * softness * 0.5f), BlurMaskFilter.Blur.NORMAL)
        } else {
            null
        }

        path.reset()
        val startX = size.width * 0.12f
        val endX = size.width * 0.88f
        val midY = size.height / 2f
        val amplitude = size.height * 0.12f
        path.moveTo(startX, midY)
        val steps = 24
        for (i in 1..steps) {
            val t = i / steps.toFloat()
            path.lineTo(startX + (endX - startX) * t, midY + amplitude * sin(t * 6.2832f * 1.5f))
        }

        drawIntoCanvas { canvas -> canvas.nativeCanvas.drawPath(path, paint) }
    }
}
