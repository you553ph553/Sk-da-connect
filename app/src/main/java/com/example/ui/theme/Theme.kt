package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val OctaviaDarkColorScheme = darkColorScheme(
    primary = SkodaElectricGreen,
    onPrimary = SkodaEmeraldDeep,
    primaryContainer = SkodaEmerald,
    onPrimaryContainer = SkodaElectricGreen,
    secondary = SkodaClassicGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1A3814),
    onSecondaryContainer = Color(0xFFB7F29E),
    tertiary = StatusAmber,
    onTertiary = Color(0xFF2B1F00),
    tertiaryContainer = StatusAmberContainer,
    onTertiaryContainer = StatusAmber,
    error = StatusError,
    onError = Color(0xFF3A0000),
    errorContainer = StatusErrorContainer,
    onErrorContainer = StatusError,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)

private val OctaviaLightColorScheme = lightColorScheme(
    primary = SkodaEmerald,
    onPrimary = Color.White,
    primaryContainer = SkodaElectricGreen,
    onPrimaryContainer = SkodaEmeraldDeep,
    secondary = SkodaClassicGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6F2CA),
    onSecondaryContainer = Color(0xFF113008),
    tertiary = Color(0xFF8C6200),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEAB5),
    onTertiaryContainer = Color(0xFF3D2900),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFFCDDCD6),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
)

val OctaviaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun OctaviaDataTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) OctaviaDarkColorScheme else OctaviaLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = OctaviaTypography,
        shapes = OctaviaShapes,
        content = content,
    )
}
