package com.flexy.equalizer.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF6B4EFF), onPrimary = Color.White,
    secondary = Color(0xFF00A7C4), onSecondary = Color.White,
    primaryContainer = Color(0xFFE7E2FF), onPrimaryContainer = Color(0xFF1B0F6B),
    background = Color(0xFFF3F4FA), onBackground = Color(0xFF12141C),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF12141C),
    surfaceVariant = Color(0xFFE8EAF4), onSurfaceVariant = Color(0xFF5B6074),
    outline = Color(0xFFD3D6E4),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8E7BFF), onPrimary = Color.White,
    secondary = Color(0xFF22E0FF), onSecondary = Color(0xFF00252C),
    primaryContainer = Color(0xFF2A2366), onPrimaryContainer = Color(0xFFE7E2FF),
    background = Color(0xFF07080D), onBackground = Color(0xFFF1F2F8),
    surface = Color(0xFF12141C), onSurface = Color(0xFFF1F2F8),
    surfaceVariant = Color(0xFF1D2030), onSurfaceVariant = Color(0xFF9097AE),
    outline = Color(0xFF2A2E42),
)

/** [themeMode]: 0 = follow system, 1 = light, 2 = dark. */
@Composable
fun EqualizerTheme(themeMode: Int, content: @Composable () -> Unit) {
    val dark = when (themeMode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
