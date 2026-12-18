package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val PulseDarkColorScheme =
  darkColorScheme(
    primary = ElectricCyan,
    onPrimary = StudioObsidian,
    primaryContainer = StudioModuleElevated,
    onPrimaryContainer = ElectricCyan,
    secondary = StudioAmber,
    onSecondary = StudioObsidian,
    secondaryContainer = StudioModuleElevated,
    onSecondaryContainer = StudioAmber,
    tertiary = SignalEmerald,
    onTertiary = StudioObsidian,
    background = StudioObsidian,
    onBackground = TextPrimary,
    surface = StudioRackSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioModuleSurface,
    onSurfaceVariant = TextSecondary,
    outline = StudioBorder,
    outlineVariant = StudioBorderSubtle,
    error = SignalCrimson,
    onError = TextPrimary,
  )

@Composable
fun PulseDspTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = PulseDarkColorScheme,
    typography = PulseTypography,
    content = content,
  )
}
