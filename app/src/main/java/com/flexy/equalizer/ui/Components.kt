package com.flexy.equalizer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun accentBrush(horizontal: Boolean = true, alpha: Float = 1f): Brush {
    val c = MaterialTheme.colorScheme
    val colors = listOf(c.primary.copy(alpha = alpha), c.secondary.copy(alpha = alpha))
    return if (horizontal) Brush.horizontalGradient(colors) else Brush.verticalGradient(colors.reversed())
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun PowerButton(on: Boolean, onToggle: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .background(if (on) accentBrush(false) else Brush.linearGradient(listOf(c.surfaceVariant, c.surfaceVariant)))
            .clickable { onToggle(!on) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Default.PowerSettingsNew, if (on) "Turn off" else "Turn on", tint = if (on) Color.White else c.onSurfaceVariant)
    }
}

@Composable
fun PresetPill(text: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (selected) accentBrush() else Brush.linearGradient(listOf(c.surfaceVariant, c.surfaceVariant)))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            text, style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else c.onSurface,
        )
    }
}

/**
 * Chunky "fill bar" control: drag or tap anywhere to set the value. Title/value sit on top of the track.
 */
@Composable
fun FillBar(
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
    val change by rememberUpdatedState(onChange)
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier.fillMaxWidth().height(68.dp).clip(shape).background(c.surfaceVariant)
            .alpha(if (supported) 1f else 0.5f)
            .pointerInput(active) {
                if (!active) return@pointerInput
                detectTapGestures { change((it.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(active) {
                if (!active) return@pointerInput
                detectHorizontalDragGestures(onDragStart = { change((it.x / size.width).coerceIn(0f, 1f)) }) { ch, _ ->
                    ch.consume(); change((ch.position.x / size.width).coerceIn(0f, 1f))
                }
            },
    ) {
        val f = fraction.coerceIn(0f, 1f)
        val fill = if (active) accentBrush(alpha = 0.55f) else Brush.linearGradient(listOf(c.outline, c.outline))
        Canvas(Modifier.matchParentSize()) {
            val w = size.width * f
            if (w > 0f) drawRect(fill, size = Size(w, size.height))
            if (active && f > 0f) {
                val hw = 4.dp.toPx()
                drawRoundRect(
                    c.onSurface.copy(alpha = 0.9f),
                    Offset((w - hw - 6.dp.toPx()).coerceAtLeast(6.dp.toPx()), size.height * 0.25f),
                    Size(hw, size.height * 0.5f), CornerRadius(hw / 2),
                )
            }
        }
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = c.onSurface, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                val sub = if (!supported) "Not supported on this device" else hint
                if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            Text(valueText, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
        }
    }
}

/** Vertical EQ band: pill track, fills from the 0 dB centre line towards the knob. */
@Composable
fun BandBar(
    value: Float, min: Float, max: Float, onChange: (Float) -> Unit,
    enabled: Boolean, modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val change by rememberUpdatedState(onChange)
    val accent = if (enabled) c.primary else c.outline
    val accent2 = if (enabled) c.secondary else c.outline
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
        val w = 34.dp.toPx()
        val x = (size.width - w) / 2
        val r = CornerRadius(w / 2)
        drawRoundRect(c.surfaceVariant, Offset(x, 0f), Size(w, size.height), r)
        val frac = ((value - min) / (max - min)).coerceIn(0f, 1f)
        val ky = size.height - frac * size.height
        val mid = size.height / 2
        val top = minOf(ky, mid); val h = abs(ky - mid)
        if (h > 0f) {
            drawRoundRect(
                Brush.verticalGradient(listOf(accent, accent2), 0f, size.height),
                Offset(x, top), Size(w, h), r,
            )
        }
        drawLine(c.onSurfaceVariant.copy(alpha = 0.5f), Offset(x + 6.dp.toPx(), mid), Offset(x + w - 6.dp.toPx(), mid), 2.dp.toPx(), StrokeCap.Round)
        // knob
        val kh = 8.dp.toPx()
        val kyc = ky.coerceIn(kh / 2 + 2.dp.toPx(), size.height - kh / 2 - 2.dp.toPx())
        drawRoundRect(
            if (enabled) Color.White else c.outline, Offset(x - 4.dp.toPx(), kyc - kh / 2), Size(w + 8.dp.toPx(), kh), CornerRadius(kh / 2),
        )
    }
}

/** Glowing frequency-response curve. */
@Composable
fun ResponseCurve(levels: List<Int>, min: Int, max: Int, enabled: Boolean, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val brush = accentBrush()
    Canvas(modifier) {
        if (levels.size < 2) return@Canvas
        val n = levels.size
        val padY = 10.dp.toPx()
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
        val tint = if (enabled) c.primary else c.outline
        drawPath(area, Brush.verticalGradient(listOf(tint.copy(alpha = 0.32f), Color.Transparent)))
        drawLine(c.outline, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx())
        if (enabled) {
            drawPath(path, c.secondary.copy(alpha = 0.18f), style = Stroke(12.dp.toPx(), cap = StrokeCap.Round))
            drawPath(path, brush, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
        } else {
            drawPath(path, c.outline, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}
