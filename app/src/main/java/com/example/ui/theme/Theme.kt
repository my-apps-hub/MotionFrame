package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val KineticDarkColorScheme = darkColorScheme(
    primary = KineticCyan,
    onPrimary = StudioObsidian,
    primaryContainer = KineticCyanDim,
    onPrimaryContainer = TextPrimary,
    secondary = KineticCoral,
    onSecondary = StudioObsidian,
    secondaryContainer = StudioSurfaceHighest,
    onSecondaryContainer = TextPrimary,
    tertiary = KineticAmber,
    onTertiary = StudioObsidian,
    background = StudioObsidian,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceHigh,
    surfaceContainerHigh = StudioSurfaceHighest,
    outline = StudioBorder,
    outlineVariant = StudioSurfaceHighest
)

@Composable
fun KineticStudioTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = KineticDarkColorScheme,
        typography = StudioTypography,
        content = content
    )
}
