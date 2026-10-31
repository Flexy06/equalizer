package com.flexy.equalizer.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Violet = Color(0xFF6C5CE7)
private val Cyan = Color(0xFF00B8D4)

private val Light = lightColorScheme(
    primary = Violet, onPrimary = Color.White,
    secondary = Cyan, onSecondary = Color.White,
    primaryContainer = Color(0xFFE6E2FF), onPrimaryContainer = Color(0xFF1E1470),
    background = Color(0xFFF7F8FC), onBackground = Color(0xFF14161D),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF14161D),
    surfaceVariant = Color(0xFFE9EBF3), onSurfaceVariant = Color(0xFF5A5F70),
    outline = Color(0xFFC5C9D8),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF9D92FF), onPrimary = Color(0xFF1A1250),
    secondary = Color(0xFF38D5EC), onSecondary = Color(0xFF00363F),
    primaryContainer = Color(0xFF2B2565), onPrimaryContainer = Color(0xFFE6E2FF),
    background = Color(0xFF0D0F14), onBackground = Color(0xFFEDEEF4),
    surface = Color(0xFF171A22), onSurface = Color(0xFFEDEEF4),
    surfaceVariant = Color(0xFF232733), onSurfaceVariant = Color(0xFF9BA1B5),
    outline = Color(0xFF3A4052),
)

/** [themeMode]: 0 = follow system, 1 = light, 2 = dark. */
@Composable
fun EqualizerTheme(themeMode: Int, content: @Composable () -> Unit) {
    val dark = when (themeMode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
