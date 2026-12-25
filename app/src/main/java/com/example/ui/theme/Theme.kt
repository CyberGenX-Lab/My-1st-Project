package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PakStreetColorScheme = darkColorScheme(
    primary = MarigoldGold,
    onPrimary = EmeraldVoid,
    primaryContainer = MarigoldDark,
    onPrimaryContainer = MarigoldBright,
    secondary = PakGreen,
    onSecondary = EmeraldVoid,
    secondaryContainer = PakGreenDark,
    onSecondaryContainer = PakGreenBright,
    tertiary = MultanCyan,
    onTertiary = EmeraldVoid,
    background = EmeraldVoid,
    onBackground = CreamText,
    surface = EmeraldDeep,
    onSurface = CreamText,
    surfaceVariant = EmeraldSurface,
    onSurfaceVariant = SandText,
    surfaceContainerHigh = EmeraldSurfaceHigh,
    outline = EmeraldBorder,
    error = TruckCrimson,
    onError = CreamText,
)

private val PakStreetShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun PakStreetTheme(
    isRtlScript: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = PakStreetColorScheme,
        typography = buildAppTypography(isRtlScript),
        shapes = PakStreetShapes,
        content = content,
    )
}
