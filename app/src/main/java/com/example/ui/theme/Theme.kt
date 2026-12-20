package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PulseWireDarkColorScheme = darkColorScheme(
    primary = EmeraldBull,
    onPrimary = InkOnAccent,
    primaryContainer = EmeraldBullMuted,
    onPrimaryContainer = EmeraldGlow,
    secondary = IceCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = IceCyanMuted,
    onSecondaryContainer = IceCyan,
    tertiary = AmberAlert,
    onTertiary = ObsidianBg,
    tertiaryContainer = AmberAlertMuted,
    onTertiaryContainer = AmberAlert,
    error = CrimsonBear,
    onError = InkPrimary,
    errorContainer = CrimsonBearMuted,
    onErrorContainer = CrimsonBear,
    background = ObsidianBg,
    onBackground = InkPrimary,
    surface = ObsidianSurface,
    onSurface = InkPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderSubtle,
)

private val PulseWireShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun PulseWireTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = PulseWireDarkColorScheme,
        typography = PulseWireTypography,
        shapes = PulseWireShapes,
        content = content,
    )
}
