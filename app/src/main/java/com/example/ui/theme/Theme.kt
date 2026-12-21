package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MeyDarkColorScheme = darkColorScheme(
    primary = ActivePillBg,
    onPrimary = ActivePillText,
    primaryContainer = GlassSurfaceElevated,
    onPrimaryContainer = TextPrimary,
    secondary = TextDimmed,
    onSecondary = SmokedBase,
    secondaryContainer = GlassSurface,
    onSecondaryContainer = TextPrimary,
    tertiary = SignalReady,
    onTertiary = SmokedBase,
    background = SmokedBase,
    onBackground = TextPrimary,
    surface = SmokedElevated,
    onSurface = TextPrimary,
    surfaceVariant = GlassSurface,
    onSurfaceVariant = TextDimmed,
    outline = GlassBorder,
    outlineVariant = GlassBorderStrong,
    error = SignalDanger,
    onError = SmokedBase
)

val MeyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MeyStudioTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MeyDarkColorScheme,
        typography = MeyTypography,
        shapes = MeyShapes,
        content = content
    )
}
