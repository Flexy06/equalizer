package com.flexy.equalizer.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// One accent colour, neutral surfaces: calm, high-contrast, no gradients.
private val Light = lightColorScheme(
    primary = Color(0xFF0B8F63), onPrimary = Color.White,
    secondary = Color(0xFF0B8F63), onSecondary = Color.White,
    primaryContainer = Color(0xFFD7F3E8), onPrimaryContainer = Color(0xFF053D2A),
    background = Color(0xFFF2F2F5), onBackground = Color(0xFF111113),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF111113),
    surfaceVariant = Color(0xFFE8E8ED), onSurfaceVariant = Color(0xFF6B6B75),
    outline = Color(0xFFDADAE1),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF3DDC97), onPrimary = Color(0xFF03210F),
    secondary = Color(0xFF3DDC97), onSecondary = Color(0xFF03210F),
    primaryContainer = Color(0xFF123D2B), onPrimaryContainer = Color(0xFFBDF5DC),
    background = Color(0xFF000000), onBackground = Color(0xFFEDEDF0),
    surface = Color(0xFF151517), onSurface = Color(0xFFEDEDF0),
    surfaceVariant = Color(0xFF242427), onSurfaceVariant = Color(0xFF8F8F99),
    outline = Color(0xFF2E2E33),
)

/** [themeMode]: 0 = follow system, 1 = light, 2 = dark. */
@Composable
fun EqualizerTheme(themeMode: Int, content: @Composable () -> Unit) {
    val dark = when (themeMode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
