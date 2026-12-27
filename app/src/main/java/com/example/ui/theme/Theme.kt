package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CadenceDarkColorScheme = darkColorScheme(
    primary = ElectricMint,
    onPrimary = OnElectricMint,
    primaryContainer = MintContainer,
    onPrimaryContainer = OnMintContainer,
    secondary = CoralPop,
    onSecondary = OnCoralPop,
    secondaryContainer = CoralContainer,
    onSecondaryContainer = OnCoralContainer,
    tertiary = VioletPulse,
    onTertiary = OnVioletPulse,
    tertiaryContainer = VioletContainer,
    onTertiaryContainer = OnVioletContainer,
    background = ObsidianBg,
    onBackground = CrispWhite,
    surface = StudioSurface,
    onSurface = CrispWhite,
    surfaceVariant = StudioSurfaceContainer,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = StudioSurfaceLow,
    surfaceContainer = StudioSurfaceContainer,
    surfaceContainerHigh = StudioSurfaceHigh,
    surfaceContainerHighest = StudioSurfaceHighest,
    outline = OutlineSubtle,
    outlineVariant = OutlineFaint,
    error = ErrorCoral
)

private val CadenceLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightSurface,
    primaryContainer = OnMintContainer,
    onPrimaryContainer = OnElectricMint,
    secondary = LightSecondary,
    onSecondary = LightSurface,
    secondaryContainer = OnCoralContainer,
    onSecondaryContainer = OnCoralPop,
    tertiary = LightTertiary,
    onTertiary = LightSurface,
    tertiaryContainer = OnVioletContainer,
    onTertiaryContainer = OnVioletPulse,
    background = LightBg,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightMuted,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHigh,
    outline = MutedSlate,
    outlineVariant = LightSurfaceHigh,
    error = ErrorCoral
)

val CadenceShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(30.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun CadenceTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CadenceDarkColorScheme else CadenceLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CadenceTypography,
        shapes = CadenceShapes,
        content = content
    )
}
