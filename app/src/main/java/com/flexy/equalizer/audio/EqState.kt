package com.flexy.equalizer.audio

import kotlin.math.log10

/** What the device's audio effects can actually do. */
data class EqCapabilities(
    val bandCount: Int = 5,
    val minLevel: Int = -1500, // millibels
    val maxLevel: Int = 1500,
    val centerFreqsHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val hasEqualizer: Boolean = false,
    val hasBassBoost: Boolean = false,
    val hasVirtualizer: Boolean = false,
    val hasLoudness: Boolean = false,
)

/** User-facing settings. All strengths are 0..1000 (BassBoost / Virtualizer scale); loudness is 0..1000 too. */
data class EqState(
    val enabled: Boolean = true,
    val bandLevels: List<Int> = List(5) { 0 }, // millibels
    val bass: Int = 0,
    val virtualizer: Int = 0,
    val loudness: Int = 0,
    val presetName: String = "Flat",
)

data class Preset(val name: String, val levelsDb: List<Float>, val bass: Int = 0, val virtualizer: Int = 0, val loudness: Int = 0)

object Presets {
    /** Curves defined at 5 reference frequencies, resampled to however many bands the device has. */
    private val refHz = listOf(60f, 230f, 910f, 3600f, 14000f)

    val builtIn = listOf(
        Preset("Flat", listOf(0f, 0f, 0f, 0f, 0f)),
        Preset("Bass Boost", listOf(6f, 4f, 0f, 0f, 0f), bass = 500),
        Preset("Bass Reducer", listOf(-5f, -3f, 0f, 0f, 0f)),
        Preset("Treble Boost", listOf(0f, 0f, 0f, 3f, 6f)),
        Preset("Vocal", listOf(-3f, 0f, 4f, 3f, -1f)),
        Preset("Rock", listOf(5f, 3f, -2f, 3f, 5f)),
        Preset("Pop", listOf(-1f, 3f, 5f, 2f, -1f)),
        Preset("Jazz", listOf(4f, 2f, -2f, 2f, 5f)),
        Preset("Classical", listOf(4f, 3f, -1f, 3f, 4f)),
        Preset("Electronic", listOf(5f, 3f, 0f, 3f, 5f), virtualizer = 300),
        Preset("Hip-Hop", listOf(6f, 4f, 0f, 1f, 3f), bass = 400),
        Preset("Acoustic", listOf(4f, 3f, 2f, 3f, 3f)),
        Preset("Late Night", listOf(2f, 1f, 0f, -1f, -2f), loudness = 300),
    )

    /** Resample a 5-point dB curve onto the device's real band centres (log-frequency interpolation). */
    fun levelsFor(preset: Preset, caps: EqCapabilities): List<Int> = caps.centerFreqsHz.map { hz ->
        val x = log10(hz.toFloat().coerceIn(refHz.first(), refHz.last()))
        var i = 0
        while (i < refHz.size - 2 && x > log10(refHz[i + 1])) i++
        val x0 = log10(refHz[i]); val x1 = log10(refHz[i + 1])
        val t = ((x - x0) / (x1 - x0)).coerceIn(0f, 1f)
        val db = preset.levelsDb[i] + (preset.levelsDb[i + 1] - preset.levelsDb[i]) * t
        (db * 100).toInt().coerceIn(caps.minLevel, caps.maxLevel)
    }
}
