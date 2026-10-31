package com.flexy.equalizer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.CornerRadius

/** A titled slider row with icon, live value label, and optional "unsupported" state. */
@Composable
fun EffectSlider(
    icon: ImageVector,
    title: String,
    valueLabel: String,
    value: Float,
    onChange: (Float) -> Unit,
    enabled: Boolean,
    supported: Boolean = true,
    subtitle: String? = null,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                val sub = if (!supported) "Not supported on this device" else subtitle
                if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                valueLabel, style = MaterialTheme.typography.labelLarge,
                color = if (enabled && supported) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = value, onValueChange = onChange, valueRange = 0f..1f,
            enabled = enabled && supported,
        )
    }
}

/** Vertical band slider: drag or tap anywhere on the track. Value is in [min, max]. */
@Composable
fun VerticalBand(
    value: Float, min: Float, max: Float, onChange: (Float) -> Unit,
    enabled: Boolean, modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val onChangeState by rememberUpdatedState(onChange)
    val trackColor = cs.surfaceVariant
    val accent = if (enabled) cs.primary else cs.outline
    val accent2 = if (enabled) cs.secondary else cs.outline
    Canvas(
        modifier
            .pointerInput(enabled, min, max) {
                if (!enabled) return@pointerInput
                fun toValue(y: Float) = (max - (y / size.height).coerceIn(0f, 1f) * (max - min))
                detectTapGestures { onChangeState(toValue(it.y)) }
            }
            .pointerInput(enabled, min, max) {
                if (!enabled) return@pointerInput
                fun toValue(y: Float) = (max - (y / size.height).coerceIn(0f, 1f) * (max - min))
                detectVerticalDragGestures(onDragStart = { onChangeState(toValue(it.y)) }) { change, _ ->
                    change.consume(); onChangeState(toValue(change.position.y))
                }
            },
    ) {
        val w = 6.dp.toPx()
        val x = size.width / 2
        val pad = 12.dp.toPx()
        val top = pad; val bottom = size.height - pad
        drawRoundRect(trackColor, Offset(x - w / 2, top), Size(w, bottom - top), CornerRadius(w / 2))
        val frac = ((value - min) / (max - min)).coerceIn(0f, 1f)
        val ky = bottom - frac * (bottom - top)
        val midY = (top + bottom) / 2
        // fill from the 0 dB centre line to the knob
        drawRoundRect(
            Brush.verticalGradient(listOf(accent, accent2), top, bottom),
            Offset(x - w / 2, minOf(ky, midY)), Size(w, kotlin.math.abs(ky - midY)), CornerRadius(w / 2),
        )
        drawLine(cs.outline, Offset(x - 12.dp.toPx(), midY), Offset(x + 12.dp.toPx(), midY), 1.dp.toPx())
        drawCircle(cs.surface, 11.dp.toPx(), Offset(x, ky))
        drawCircle(accent, 11.dp.toPx(), Offset(x, ky), style = Stroke(3.dp.toPx()))
    }
}

/** Smooth frequency-response curve drawn from the band levels. */
@Composable
fun ResponseCurve(levels: List<Int>, min: Int, max: Int, enabled: Boolean, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val line = if (enabled) cs.primary else cs.outline
    val fill = if (enabled) cs.secondary else cs.outline
    Canvas(modifier) {
        if (levels.size < 2) return@Canvas
        val n = levels.size
        fun px(i: Int) = size.width * (i + 0.5f) / n
        fun py(l: Int) = size.height * (1f - (l - min).toFloat() / (max - min))
        val path = Path().apply {
            moveTo(0f, py(levels[0])); lineTo(px(0), py(levels[0]))
            for (i in 1 until n) {
                val x0 = px(i - 1); val y0 = py(levels[i - 1]); val x1 = px(i); val y1 = py(levels[i])
                val mx = (x0 + x1) / 2
                cubicTo(mx, y0, mx, y1, x1, y1)
            }
            lineTo(size.width, py(levels[n - 1]))
        }
        val area = Path().apply { addPath(path); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
        drawPath(area, Brush.verticalGradient(listOf(fill.copy(alpha = 0.28f), fill.copy(alpha = 0f))))
        drawLine(cs.outline.copy(alpha = 0.6f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx())
        drawPath(path, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }
}
