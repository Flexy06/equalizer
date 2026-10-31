package com.flexy.equalizer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flexy.equalizer.MainViewModel
import com.flexy.equalizer.audio.Presets
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerScreen(vm: MainViewModel) {
    val engine = vm.engine
    val state by engine.state.collectAsStateWithLifecycle()
    val caps by engine.capabilities.collectAsStateWithLifecycle()
    val custom by engine.customPresets.collectAsStateWithLifecycle()
    val volume by vm.volume.collectAsStateWithLifecycle()
    val themeMode by engine.themeMode.collectAsStateWithLifecycle()

    var menuOpen by remember { mutableStateOf(false) }
    var saveDialog by remember { mutableStateOf(false) }
    val on = state.enabled

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Equalizer", style = MaterialTheme.typography.titleLarge) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                actions = {
                    Switch(checked = on, onCheckedChange = engine::setEnabled)
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "Menu") }
                        DropdownMenu(menuOpen, { menuOpen = false }) {
                            Text("Theme", Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                            listOf("System default", "Light", "Dark").forEachIndexed { i, label ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    leadingIcon = { RadioButton(themeMode == i, null) },
                                    onClick = { engine.setThemeMode(i); menuOpen = false },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Reset all") },
                                leadingIcon = { Icon(Icons.Default.RestartAlt, null) },
                                onClick = { engine.reset(); menuOpen = false },
                            )
                        }
                    }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!caps.hasEqualizer && !caps.hasBassBoost && !caps.hasVirtualizer && !caps.hasLoudness) {
                Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
                    Text(
                        "This device doesn't expose system audio effects, so some controls may have no audible effect.",
                        Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            // ---- Presets
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Presets", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { saveDialog = true }) {
                        Icon(Icons.Default.Save, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Save")
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Presets.builtIn, key = { it.name }) { p ->
                        FilterChip(state.presetName == p.name, { engine.applyPreset(p) }, { Text(p.name) }, enabled = on)
                    }
                    items(custom, key = { "c" + it.name }) { p ->
                        FilterChip(
                            state.presetName == p.name, { engine.applyPreset(p) }, { Text(p.name) }, enabled = on,
                            leadingIcon = { Icon(Icons.Default.Person, null, Modifier.size(16.dp)) },
                        )
                    }
                }
                if (custom.any { it.name == state.presetName }) {
                    var toDelete by remember { mutableStateOf<String?>(null) }
                    TextButton(onClick = { toDelete = state.presetName }) { Text("Delete \"${state.presetName}\"") }
                    toDelete?.let { n ->
                        AlertDialog(
                            onDismissRequest = { toDelete = null },
                            title = { Text("Delete preset?") }, text = { Text("\"$n\" will be removed.") },
                            confirmButton = { TextButton({ engine.deleteCustomPreset(n); toDelete = null }) { Text("Delete") } },
                            dismissButton = { TextButton({ toDelete = null }) { Text("Cancel") } },
                        )
                    }
                }
            }

            // ---- EQ bands
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bands", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (caps.hasEqualizer) "${caps.minLevel / 100} … +${caps.maxLevel / 100} dB" else "Unavailable",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ResponseCurve(state.bandLevels, caps.minLevel, caps.maxLevel, on, Modifier.fillMaxWidth().height(70.dp))
                Row(Modifier.fillMaxWidth().height(200.dp)) {
                    state.bandLevels.forEachIndexed { i, level ->
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "%+.1f".format(level / 100f), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            VerticalBand(
                                value = level.toFloat(), min = caps.minLevel.toFloat(), max = caps.maxLevel.toFloat(),
                                onChange = { engine.setBand(i, (it / 50f).roundToInt() * 50) },
                                enabled = on && caps.hasEqualizer, modifier = Modifier.weight(1f).fillMaxWidth(),
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    caps.centerFreqsHz.forEach { hz ->
                        Text(
                            if (hz >= 1000) "${"%.1f".format(hz / 1000f).removeSuffix(".0")}k" else "$hz",
                            Modifier.weight(1f), textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            // ---- Effects
            SectionCard {
                Text("Effects", style = MaterialTheme.typography.titleMedium)
                EffectSlider(
                    Icons.Default.GraphicEq, "Bass boost", "${state.bass / 10}%", state.bass / 1000f,
                    { engine.setBass((it * 1000).roundToInt()) }, on, caps.hasBassBoost,
                )
                EffectSlider(
                    Icons.Default.Speaker, "Loudness booster", "+%.1f dB".format(state.loudness * 12f / 1000f), state.loudness / 1000f,
                    { engine.setLoudness((it * 1000).roundToInt()) }, on, caps.hasLoudness,
                    subtitle = if (state.loudness > 700) "High gain can cause distortion" else "Extra gain on top of system volume",
                )
                EffectSlider(
                    Icons.Default.Headphones, "Virtualizer", "${state.virtualizer / 10}%", state.virtualizer / 1000f,
                    { engine.setVirtualizer((it * 1000).roundToInt()) }, on, caps.hasVirtualizer,
                    subtitle = "Wider surround stage",
                )
            }

            // ---- Volume
            SectionCard {
                EffectSlider(
                    if (volume == 0f) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    "Media volume", "${(volume * 100).roundToInt()}%", volume, vm::setVolume, enabled = true,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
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
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}
