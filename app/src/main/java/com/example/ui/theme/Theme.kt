package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TacticalColorScheme = darkColorScheme(
    primary = TacticalAmber,
    onPrimary = TacticalBg,
    primaryContainer = TacticalAmberDark,
    onPrimaryContainer = TacticalBone,
    secondary = TacticalCyan,
    onSecondary = TacticalBg,
    secondaryContainer = TacticalSurfaceElevated,
    onSecondaryContainer = TacticalBone,
    tertiary = TacticalEmerald,
    onTertiary = TacticalBg,
    background = TacticalBg,
    onBackground = TacticalBone,
    surface = TacticalSurface,
    onSurface = TacticalBone,
    surfaceVariant = TacticalSurfaceElevated,
    onSurfaceVariant = TacticalMuted,
    error = TacticalCrimson,
    onError = TacticalBone,
    outline = TacticalBorder
)

private val TacticalShapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun RhdTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TacticalColorScheme,
        typography = Typography,
        shapes = TacticalShapes,
        content = content
    )
}
