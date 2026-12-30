package com.kennyc.solarviewer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AuroraColorScheme = darkColorScheme(
    primary = Production,
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF0F4A41),
    onPrimaryContainer = Color(0xFFB4FBE1),
    secondary = Exported,
    onSecondary = Color(0xFF00344E),
    secondaryContainer = Color(0xFF12405C),
    onSecondaryContainer = Color(0xFFCBE8FF),
    tertiary = NetEnergy,
    onTertiary = Color(0xFF35176B),
    tertiaryContainer = Color(0xFF47307A),
    onTertiaryContainer = Color(0xFFEADDFF),
    background = Aurora_Background,
    onBackground = Aurora_Text,
    surface = Aurora_Background,
    onSurface = Aurora_Text,
    surfaceVariant = Aurora_Surface_Highest,
    onSurfaceVariant = Aurora_Text_Muted,
    surfaceDim = Aurora_Background,
    surfaceBright = Aurora_Surface_Highest,
    surfaceContainerLowest = Aurora_Surface_Lowest,
    surfaceContainerLow = Aurora_Surface_Low,
    surfaceContainer = Aurora_Surface,
    surfaceContainerHigh = Aurora_Surface_High,
    surfaceContainerHighest = Aurora_Surface_Highest,
    outline = Aurora_Outline,
    outlineVariant = Aurora_Outline_Variant
)

/** The app is always dark, whatever the phone's theme or wallpaper colors are. */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AuroraColorScheme, content = content)
}
