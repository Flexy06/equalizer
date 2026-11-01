package com.flexy.equalizer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
    }
}

@Composable
fun PowerButton(on: Boolean, onToggle: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(if (on) c.primary else c.surfaceVariant).clickable { onToggle(!on) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Default.PowerSettingsNew, if (on) "Turn off" else "Turn on", tint = if (on) c.onPrimary else c.onSurfaceVariant, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun PresetPill(text: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (selected) c.primary else c.surface)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (selected) c.onPrimary else c.onSurface)
    }
}

/** Icon + title + value on one line, a slim slider underneath. */
@Composable
fun EffectRow(
    icon: ImageVector,
    title: String,
    valueText: String,
    fraction: Float,
    onChange: (Float) -> Unit,
    enabled: Boolean,
    supported: Boolean = true,
    hint: String? = null,
) {
    val c = MaterialTheme.colorScheme
    val active = enabled && supported
    Column(Modifier.fillMaxWidth().alpha(if (supported) 1f else 0.5f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(if (active) c.primaryContainer else c.surfaceVariant), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = if (active) c.primary else c.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                val sub = if (!supported) "Not supported on this device" else hint
                if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            Text(valueText, style = MaterialTheme.typography.titleMedium, color = if (active) c.primary else c.onSurfaceVariant)
        }
        Slider(
            value = fraction, onValueChange = onChange, enabled = active,
            colors = SliderDefaults.colors(
                thumbColor = c.primary, activeTrackColor = c.primary, inactiveTrackColor = c.surfaceVariant,
                disabledThumbColor = c.outline, disabledActiveTrackColor = c.outline, disabledInactiveTrackColor = c.surfaceVariant,
            ),
        )
    }
}

/** Vertical EQ band: thin track, fills from the 0 dB line to a round knob. */
@Composable
fun BandBar(
    value: Float, min: Float, max: Float, onChange: (Float) -> Unit,
    enabled: Boolean, modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val change by rememberUpdatedState(onChange)
    val accent = if (enabled) c.primary else c.outline
    Canvas(
        modifier
            .pointerInput(enabled, min, max) {
                if (!enabled) return@pointerInput
                detectTapGestures { change(max - (it.y / size.height).coerceIn(0f, 1f) * (max - min)) }
            }
            .pointerInput(enabled, min, max) {
                if (!enabled) return@pointerInput
                detectVerticalDragGestures(onDragStart = { change(max - (it.y / size.height).coerceIn(0f, 1f) * (max - min)) }) { ch, _ ->
                    ch.consume(); change(max - (ch.position.y / size.height).coerceIn(0f, 1f) * (max - min))
                }
            },
    ) {
        val w = 8.dp.toPx()
        val x = size.width / 2
        val knobR = 13.dp.toPx()
        val top = knobR; val bottom = size.height - knobR
        val mid = (top + bottom) / 2
        drawRoundRect(c.surfaceVariant, Offset(x - w / 2, top), Size(w, bottom - top), CornerRadius(w / 2))
        val frac = ((value - min) / (max - min)).coerceIn(0f, 1f)
        val ky = bottom - frac * (bottom - top)
        if (abs(ky - mid) > 0.5f) {
            drawRoundRect(accent, Offset(x - w / 2, minOf(ky, mid)), Size(w, abs(ky - mid)), CornerRadius(w / 2))
        }
        drawLine(c.onSurfaceVariant.copy(alpha = 0.6f), Offset(x - 9.dp.toPx(), mid), Offset(x + 9.dp.toPx(), mid), 1.5.dp.toPx())
        drawCircle(accent, knobR, Offset(x, ky))
        drawCircle(c.surface, 5.dp.toPx(), Offset(x, ky))
    }
}

/** Frequency-response curve: one clean line with a soft fill. */
@Composable
fun ResponseCurve(levels: List<Int>, min: Int, max: Int, enabled: Boolean, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val tint = if (enabled) c.primary else c.onSurfaceVariant.copy(alpha = 0.5f)
    Canvas(modifier) {
        if (levels.size < 2) return@Canvas
        val n = levels.size
        val padY = 8.dp.toPx()
        fun px(i: Int) = size.width * (i + 0.5f) / n
        fun py(l: Int) = padY + (size.height - 2 * padY) * (1f - (l - min).toFloat() / (max - min))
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
        drawPath(area, Brush.verticalGradient(listOf(tint.copy(alpha = 0.18f), Color.Transparent)))
        drawLine(c.outline, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx())
        drawPath(path, tint, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
