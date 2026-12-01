package com.pixelcraft.studio.core.color

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pixelcraft.studio.R
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The one colour picker of the whole app. [onConfirm] receives an ARGB colour
 * (alpha included). Nothing changes until the user confirms.
 */
@Composable
fun ColorPickerDialog(
    initialColor: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val context = LocalContext.current
    var model by remember { mutableStateOf(ColorEditModel.of(initialColor)) }
    var tab by remember { mutableIntStateOf(0) }
    var showAdvanced by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 660.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.color_picker_title),
                    style = MaterialTheme.typography.titleMedium
                )

                // Before and after, over a checkerboard so transparency is visible.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlphaSwatch(initialColor, Modifier.weight(1f).height(36.dp))
                    AlphaSwatch(model.argb, Modifier.weight(1f).height(36.dp))
                }

                ColorWheel(
                    model = model,
                    onChange = { model = it },
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .align(Alignment.CenterHorizontally)
                )

                LabeledSlider(
                    label = stringResource(R.string.brightness),
                    valueText = "${(model.hsv.v * 100).roundToInt()}%",
                    value = model.hsv.v,
                    onChange = { model = model.withHsv(model.hsv.h, model.hsv.s, it) }
                )
                LabeledSlider(
                    label = stringResource(R.string.opacity),
                    valueText = "${(model.alpha * 100).roundToInt()}%",
                    value = model.alpha,
                    onChange = { model = model.withAlpha(it) }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(R.string.color_hex, R.string.color_rgb, R.string.color_hsl)
                        .forEachIndexed { index, label ->
                            FilterChip(
                                selected = tab == index,
                                onClick = { tab = index },
                                label = { Text(stringResource(label)) }
                            )
                        }
                }

                when (tab) {
                    0 -> {
                        val hasAlpha = Rgba.fromArgb(model.argb).a < 255
                        ValueField(
                            label = stringResource(R.string.color_hex),
                            derived = ColorConverter.toHex(model.argb, withAlpha = hasAlpha),
                            modifier = Modifier.fillMaxWidth(),
                            keyboardType = KeyboardType.Ascii,
                            maxLength = 9
                        ) { text ->
                            val parsed = ColorConverter.parseHex(text)
                            if (parsed != null) {
                                model = model.withArgb(parsed)
                                true
                            } else {
                                false
                            }
                        }
                    }

                    1 -> {
                        val c = Rgba.fromArgb(model.argb)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NumberField("R", c.r, 255, Modifier.weight(1f)) {
                                model = model.withArgb(c.copy(r = it).toArgb())
                            }
                            NumberField("G", c.g, 255, Modifier.weight(1f)) {
                                model = model.withArgb(c.copy(g = it).toArgb())
                            }
                            NumberField("B", c.b, 255, Modifier.weight(1f)) {
                                model = model.withArgb(c.copy(b = it).toArgb())
                            }
                            NumberField("A", c.a, 255, Modifier.weight(1f)) {
                                model = model.withArgb(c.copy(a = it).toArgb())
                            }
                        }
                    }

                    else -> {
                        val hsl = model.hsl
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NumberField("H", hsl.h.roundToInt(), 360, Modifier.weight(1f)) {
                                model = model.withHsl(it.toFloat(), hsl.s, hsl.l)
                            }
                            NumberField("S %", (hsl.s * 100).roundToInt(), 100, Modifier.weight(1f)) {
                                model = model.withHsl(hsl.h, it / 100f, hsl.l)
                            }
                            NumberField("L %", (hsl.l * 100).roundToInt(), 100, Modifier.weight(1f)) {
                                model = model.withHsl(hsl.h, hsl.s, it / 100f)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            copyColor(context, ColorConverter.toHex(model.argb, Rgba.fromArgb(model.argb).a < 255))
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.color_copy)) }

                    OutlinedButton(
                        onClick = {
                            val parsed = pasteColor(context)
                            if (parsed != null) {
                                model = model.withArgb(parsed)
                            } else {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.color_invalid),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.color_paste)) }
                }

                TextButton(onClick = { showAdvanced = !showAdvanced }) {
                    Text(stringResource(R.string.color_advanced))
                }

                if (showAdvanced) {
                    val hsv = model.hsv
                    Text(
                        text = stringResource(R.string.color_hsv),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("H", hsv.h.roundToInt(), 360, Modifier.weight(1f)) {
                            model = model.withHsv(it.toFloat(), hsv.s, hsv.v)
                        }
                        NumberField("S %", (hsv.s * 100).roundToInt(), 100, Modifier.weight(1f)) {
                            model = model.withHsv(hsv.h, it / 100f, hsv.v)
                        }
                        NumberField("V %", (hsv.v * 100).roundToInt(), 100, Modifier.weight(1f)) {
                            model = model.withHsv(hsv.h, hsv.s, it / 100f)
                        }
                    }

                    val cmyk = ColorConverter.toCmyk(model.argb)
                    val alpha = Rgba.fromArgb(model.argb).a
                    Text(
                        text = stringResource(R.string.color_cmyk),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("C", (cmyk.c * 100).roundToInt(), 100, Modifier.weight(1f)) {
                            model = model.withArgb(ColorConverter.fromCmyk(cmyk.copy(c = it / 100f), alpha))
                        }
                        NumberField("M", (cmyk.m * 100).roundToInt(), 100, Modifier.weight(1f)) {
                            model = model.withArgb(ColorConverter.fromCmyk(cmyk.copy(m = it / 100f), alpha))
                        }
                        NumberField("Y", (cmyk.y * 100).roundToInt(), 100, Modifier.weight(1f)) {
                            model = model.withArgb(ColorConverter.fromCmyk(cmyk.copy(y = it / 100f), alpha))
                        }
                        NumberField("K", (cmyk.k * 100).roundToInt(), 100, Modifier.weight(1f)) {
                            model = model.withArgb(ColorConverter.fromCmyk(cmyk.copy(k = it / 100f), alpha))
                        }
                    }
                    Text(
                        text = stringResource(R.string.color_cmyk_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.cancel))
                    }
                    Button(onClick = { onConfirm(model.argb) }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.done))
                    }
                }
            }
        }
    }
}

/** Hue is the angle, saturation is the distance from the centre. */
@Composable
private fun ColorWheel(
    model: ColorEditModel,
    onChange: (ColorEditModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestModel by rememberUpdatedState(model)
    val latestOnChange by rememberUpdatedState(onChange)
    val hsv = model.hsv

    Canvas(
        modifier = modifier
            .aspectRatio(1f)
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun update(position: Offset) {
                        val centerX = size.width / 2f
                        val centerY = size.height / 2f
                        val radius = min(centerX, centerY)
                        val dx = position.x - centerX
                        val dy = position.y - centerY
                        var degrees = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                        if (degrees < 0f) degrees += 360f
                        val saturation = (sqrt(dx * dx + dy * dy) / radius).coerceIn(0f, 1f)
                        val current = latestModel
                        latestOnChange(current.withHsv(degrees, saturation, current.hsv.v))
                    }

                    val down = awaitFirstDown()
                    update(down.position)
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (change.pressed) {
                            update(change.position)
                            change.consume()
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val hueColors = listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f)
            .map { Color(ColorConverter.fromHsv(it, 1f, 1f)) }

        drawCircle(brush = Brush.sweepGradient(hueColors, center), radius = radius, center = center)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, Color.Transparent),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
        drawCircle(
            color = Color.Black.copy(alpha = 1f - hsv.v),
            radius = radius,
            center = center
        )

        val angle = Math.toRadians(hsv.h.toDouble())
        val markerDistance = hsv.s * radius
        val marker = Offset(
            center.x + (cos(angle) * markerDistance).toFloat(),
            center.y + (sin(angle) * markerDistance).toFloat()
        )
        drawCircle(color = Color.White, radius = 10.dp.toPx(), center = marker, style = Stroke(3.dp.toPx()))
        drawCircle(color = Color(model.argb or 0xFF000000.toInt()), radius = 7.dp.toPx(), center = marker)
    }
}

@Composable
private fun AlphaSwatch(argb: Int, modifier: Modifier) {
    Canvas(modifier = modifier.clip(RoundedCornerShape(8.dp))) {
        val cell = 8.dp.toPx()
        val columns = ceil(size.width / cell).toInt()
        val rows = ceil(size.height / cell).toInt()
        for (row in 0 until rows) {
            for (column in 0 until columns) {
                drawRect(
                    color = if ((row + column) % 2 == 0) Color(0xFFF1F5F9) else Color(0xFFCBD5E1),
                    topLeft = Offset(column * cell, row * cell),
                    size = Size(cell, cell)
                )
            }
        }
        drawRect(color = Color(argb))
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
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
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        )
    }
}

@Composable
private fun NumberField(
    label: String,
    value: Int,
    maxValue: Int,
    modifier: Modifier = Modifier,
    onValue: (Int) -> Unit
) {
    ValueField(
        label = label,
        derived = value.toString(),
        modifier = modifier,
        keyboardType = KeyboardType.Number,
        maxLength = 3
    ) { text ->
        val parsed = ColorConverter.parseChannel(text, maxValue)
        if (parsed != null) {
            onValue(parsed)
            true
        } else {
            false
        }
    }
}

/**
 * Shows the value derived from the colour, except while the user is typing in
 * this field: then it shows exactly what was typed. [onCommit] returns true when
 * the typed text is valid and was applied.
 */
@Composable
private fun ValueField(
    label: String,
    derived: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Number,
    maxLength: Int = 9,
    onCommit: (String) -> Boolean
) {
    var raw by remember { mutableStateOf<String?>(null) }
    var invalid by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = raw ?: derived,
        onValueChange = { typed ->
            val text = typed.take(maxLength)
            raw = text
            invalid = !onCommit(text)
        },
        label = { Text(label) },
        isError = invalid,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier.onFocusChanged { state ->
            if (!state.isFocused) {
                raw = null
                invalid = false
            }
        }
    )
}

private fun copyColor(context: Context, hex: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("color", hex))
    Toast.makeText(context, context.getString(R.string.color_copied), Toast.LENGTH_SHORT).show()
}

private fun pasteColor(context: Context): Int? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    val text = clip.getItemAt(0)?.text?.toString() ?: return null
    return ColorConverter.parseHex(text)
}
