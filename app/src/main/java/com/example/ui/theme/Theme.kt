package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = DeepTeal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2E7F0),
    onPrimaryContainer = Color(0xFF0B2531),
    secondary = WarmTerracotta,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDBD3),
    onSecondaryContainer = Color(0xFF420D05),
    tertiary = WarmAmber,
    onTertiary = Color(0xFF2E1D00),
    tertiaryContainer = Color(0xFFFFE5B4),
    onTertiaryContainer = Color(0xFF3E2800),
    background = ParlorCream,
    onBackground = EspressoInk,
    surface = ParlorSurface,
    onSurface = EspressoInk,
    surfaceVariant = ParlorSurfaceContainer,
    onSurfaceVariant = EspressoMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = ParlorSurface,
    surfaceContainer = ParlorSurfaceContainer,
    surfaceContainerHigh = ParlorSurfaceContainerHigh,
    surfaceContainerHighest = ParlorSurfaceContainerHighest,
    outline = ParlorOutline,
    outlineVariant = ParlorOutlineVariant,
)

// True AMOLED Black dark theme for maximum battery savings
private val AmoledDarkColorScheme = darkColorScheme(
    primary = TealBright,
    onPrimary = Color(0xFF001F29),
    primaryContainer = Color(0xFF0F2D3A),
    onPrimaryContainer = Color(0xFFD4EEF8),
    secondary = CoralBright,
    onSecondary = Color(0xFF3B0903),
    secondaryContainer = Color(0xFF4A1811),
    onSecondaryContainer = Color(0xFFFFDBD3),
    tertiary = GoldBright,
    onTertiary = Color(0xFF2B1B00),
    tertiaryContainer = Color(0xFF3B2804),
    onTertiaryContainer = Color(0xFFFFE5B4),
    background = Color.Black,
    onBackground = Color(0xFFF4F1EC),
    surface = Color(0xFF0B0B0B),
    onSurface = Color(0xFFF4F1EC),
    surfaceVariant = Color(0xFF141414),
    onSurfaceVariant = Color(0xFFB3B0AA),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF080808),
    surfaceContainer = Color(0xFF111111),
    surfaceContainerHigh = Color(0xFF1A1A1A),
    surfaceContainerHighest = Color(0xFF242424),
    outline = Color(0xFF333333),
    outlineVariant = Color(0xFF1F1F1F),
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun LudoLaddersTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) AmoledDarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    LudoLaddersTheme(darkTheme = darkTheme, content = content)
}
