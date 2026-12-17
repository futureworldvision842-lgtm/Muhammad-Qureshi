package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GaigsDarkColorScheme = darkColorScheme(
    primary = GaigsCyan,
    onPrimary = GaigsBg,
    primaryContainer = GaigsCyanContainer,
    onPrimaryContainer = GaigsText,
    secondary = GaigsGreen,
    onSecondary = GaigsBg,
    secondaryContainer = GaigsGreenContainer,
    onSecondaryContainer = GaigsGreen,
    tertiary = GaigsGold,
    onTertiary = GaigsBg,
    tertiaryContainer = GaigsGoldContainer,
    onTertiaryContainer = GaigsGold,
    background = GaigsBg,
    onBackground = GaigsText,
    surface = GaigsPanel,
    onSurface = GaigsText,
    surfaceVariant = GaigsPanel2,
    onSurfaceVariant = GaigsMuted,
    surfaceContainerLow = GaigsPanel,
    surfaceContainer = GaigsPanel2,
    surfaceContainerHigh = GaigsPanel3,
    outline = GaigsLine,
    outlineVariant = GaigsLine,
    error = GaigsRed,
    onError = GaigsBg,
    errorContainer = GaigsRedContainer,
    onErrorContainer = GaigsRed
)

val GaigsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GaigsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GaigsDarkColorScheme,
        typography = GaigsTypography,
        shapes = GaigsShapes,
        content = content
    )
}
