package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LyricWallColorScheme = darkColorScheme(
    primary = CyanPulse,
    onPrimary = ObsidianNight,
    primaryContainer = CyanDeep,
    onPrimaryContainer = CyanGlow,
    secondary = AmberWarm,
    onSecondary = ObsidianNight,
    secondaryContainer = AmberDeep,
    onSecondaryContainer = AmberWarm,
    tertiary = VioletBeam,
    onTertiary = ObsidianNight,
    tertiaryContainer = VioletDeep,
    onTertiaryContainer = TextPrimary,
    background = ObsidianNight,
    onBackground = TextPrimary,
    surface = DeepSlate,
    onSurface = TextPrimary,
    surfaceVariant = MidnightSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianNight,
    surfaceContainerLow = DeepSlate,
    surfaceContainer = MidnightSurface,
    surfaceContainerHigh = ElevatedStage,
    surfaceContainerHighest = StageBorder,
    outline = StageBorder,
    outlineVariant = MidnightSurface,
    error = ErrorCoral,
    onError = ObsidianNight
)

val LyricWallShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun LyricWallTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LyricWallColorScheme,
        typography = AppTypography,
        shapes = LyricWallShapes,
        content = content
    )
}
