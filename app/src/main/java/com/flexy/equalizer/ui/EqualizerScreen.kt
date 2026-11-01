package com.flexy.equalizer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flexy.equalizer.MainViewModel
import com.flexy.equalizer.audio.Presets
import kotlin.math.roundToInt

@Composable
fun EqualizerScreen(vm: MainViewModel) {
    val engine = vm.engine
    val state by engine.state.collectAsStateWithLifecycle()
    val caps by engine.capabilities.collectAsStateWithLifecycle()
    val custom by engine.customPresets.collectAsStateWithLifecycle()
    val volume by vm.volume.collectAsStateWithLifecycle()
    val themeMode by engine.themeMode.collectAsStateWithLifecycle()
    val sessions by engine.sessions.collectAsStateWithLifecycle()

    var saveDialog by remember { mutableStateOf(false) }
    var deleteDialog by remember { mutableStateOf(false) }
    var diagnostics by remember { mutableStateOf<String?>(null) }
    val on = state.enabled
    val c = MaterialTheme.colorScheme

    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ---- Header
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Equalizer", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (!on) "Off" else if (sessions > 0) "${state.presetName} · $sessions app${if (sessions > 1) "s" else ""} connected" else state.presetName,
                        style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { engine.setThemeMode((themeMode + 1) % 3) }) {
                    Icon(
                        when (themeMode) { 1 -> Icons.Default.LightMode; 2 -> Icons.Default.DarkMode; else -> Icons.Default.BrightnessAuto },
                        "Theme", tint = c.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(4.dp))
                PowerButton(on, engine::setEnabled)
            }

            if (!caps.hasEqualizer && !caps.hasBassBoost && !caps.hasVirtualizer && !caps.hasLoudness) {
                Card {
                    Text(
                        "This device doesn't expose system audio effects, so some controls may have no audible effect.",
                        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                    )
                }
            }

            if (on && sessions == 0) {
                Card {
                    Text("Waiting for audio", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Start playing music. The equalizer attaches to playing apps automatically. If you hear no change, " +
                            "your player may not support system equalizers (try Spotify, YouTube Music, VLC or Poweramp).",
                        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                    )
                }
            }

            // ---- Hero curve
            Card {
                ResponseCurve(state.bandLevels, caps.minLevel, caps.maxLevel, on, Modifier.fillMaxWidth().height(120.dp))
            }

            // ---- Presets
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Presets", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (custom.any { it.name == state.presetName }) {
                        TextButton({ deleteDialog = true }) { Icon(Icons.Default.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Delete") }
                    }
                    TextButton({ saveDialog = true }) { Icon(Icons.Default.Save, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Save") }
                    TextButton({ engine.reset() }) { Icon(Icons.Default.RestartAlt, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Reset") }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(custom, key = { "c" + it.name }) { p -> PresetPill(p.name, state.presetName == p.name, on) { engine.applyPreset(p) } }
                    items(Presets.builtIn, key = { it.name }) { p -> PresetPill(p.name, state.presetName == p.name, on) { engine.applyPreset(p) } }
                }
            }

            // ---- Bands
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bands", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (caps.hasEqualizer) "±${caps.maxLevel / 100} dB" else "Unavailable",
                        style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant,
                    )
                }
                Row(Modifier.fillMaxWidth().height(230.dp).alpha(if (on) 1f else 0.5f)) {
                    state.bandLevels.forEachIndexed { i, level ->
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("%+.0f".format(level / 100f), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            BandBar(
                                level.toFloat(), caps.minLevel.toFloat(), caps.maxLevel.toFloat(),
                                { engine.setBand(i, (it / 50f).roundToInt() * 50) },
                                on && caps.hasEqualizer, Modifier.weight(1f).fillMaxWidth(),
                            )
                            Spacer(Modifier.height(6.dp))
                            val hz = caps.centerFreqsHz.getOrElse(i) { 0 }
                            Text(
                                if (hz >= 1000) "${"%.1f".format(hz / 1000f).removeSuffix(".0")}k" else "$hz",
                                style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            // ---- Effects
            Card {
            EffectRow(
                Icons.Default.Waves, "Bass boost", "${state.bass / 10}%", state.bass / 1000f,
                { engine.setBass((it * 1000).roundToInt()) }, on, caps.hasBassBoost || caps.hasEqualizer,
                hint = "Deep low-end punch",
            )
            EffectRow(
                Icons.Default.Campaign, "Loudness", "+%.1f dB".format(state.loudness * 12f / 1000f), state.loudness / 1000f,
                { engine.setLoudness((it * 1000).roundToInt()) }, on, caps.hasLoudness,
                hint = if (state.loudness > 700) "High gain may distort" else "Extra gain on top of volume",
            )
            EffectRow(
                Icons.Default.Headphones, "Virtualizer", "${state.virtualizer / 10}%", state.virtualizer / 1000f,
                { engine.setVirtualizer((it * 1000).roundToInt()) }, on, caps.hasVirtualizer,
                hint = "Works best with headphones",
            )
            }

            // ---- Volume
            Card {
            EffectRow(
                if (volume == 0f) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                "Media volume", "${(volume * 100).roundToInt()}%", volume, vm::setVolume, enabled = true,
            )
            }
            TextButton({ diagnostics = engine.diagnostics() }, Modifier.align(Alignment.CenterHorizontally)) {
                Text("Diagnostics", color = c.onSurfaceVariant)
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    diagnostics?.let { text ->
        AlertDialog(
            onDismissRequest = { diagnostics = null },
            title = { Text("Diagnostics") },
            text = { Text(text, Modifier.verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodySmall) },
            confirmButton = { TextButton({ diagnostics = null }) { Text("Close") } },
        )
    }
    if (saveDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { saveDialog = false },
            title = { Text("Save preset") },
            text = { OutlinedTextField(name, { name = it.take(24) }, singleLine = true, label = { Text("Name") }) },
            confirmButton = { TextButton({ engine.saveCustomPreset(name); saveDialog = false }, enabled = name.isNotBlank()) { Text("Save") } },
            dismissButton = { TextButton({ saveDialog = false }) { Text("Cancel") } },
        )
    }
    if (deleteDialog) {
        AlertDialog(
            onDismissRequest = { deleteDialog = false },
            title = { Text("Delete preset?") }, text = { Text("\"${state.presetName}\" will be removed.") },
            confirmButton = { TextButton({ engine.deleteCustomPreset(state.presetName); deleteDialog = false }) { Text("Delete") } },
            dismissButton = { TextButton({ deleteDialog = false }) { Text("Cancel") } },
        )
    }
}
