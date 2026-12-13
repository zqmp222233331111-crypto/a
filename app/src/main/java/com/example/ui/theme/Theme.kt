package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class MayaExtendedColors(
    val accentGlow: Color,
    val cardBorder: Color,
    val softSurface: Color
)

val LocalMayaExtendedColors = staticCompositionLocalOf {
    MayaExtendedColors(
        accentGlow = MayaRose,
        cardBorder = NightBorder,
        softSurface = NightCard
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = MayaRose,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4B1531),
    onPrimaryContainer = MayaRoseSoft,
    secondary = MayaViolet,
    onSecondary = Color.White,
    tertiary = MayaCyan,
    onTertiary = Color(0xFF042524),
    background = NightCanvas,
    onBackground = Color(0xFFF3F5FC),
    surface = NightSurface,
    onSurface = Color(0xFFF3F5FC),
    surfaceVariant = NightCard,
    onSurfaceVariant = Color(0xFFAAB4D0),
    outline = NightBorder
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFFD92B6B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD8E7),
    onPrimaryContainer = Color(0xFF470421),
    secondary = Color(0xFF5D46E6),
    onSecondary = Color.White,
    tertiary = Color(0xFF008A85),
    onTertiary = Color.White,
    background = LightCanvas,
    onBackground = Color(0xFF1E1720),
    surface = LightSurface,
    onSurface = Color(0xFF1E1720),
    surfaceVariant = LightCard,
    onSurfaceVariant = Color(0xFF6B5966),
    outline = LightBorder
)

val MayaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun MayaTheme(
    darkThemeOverride: Boolean? = null,
    content: @Composable () -> Unit
) {
    val isDark = darkThemeOverride ?: isSystemInDarkTheme()
    val scheme = if (isDark) DarkColorScheme else LightColorScheme
    val extended = if (isDark) {
        MayaExtendedColors(accentGlow = MayaRose, cardBorder = NightBorder, softSurface = NightCard)
    } else {
        MayaExtendedColors(accentGlow = Color(0xFFD92B6B), cardBorder = LightBorder, softSurface = LightCard)
    }

    CompositionLocalProvider(LocalMayaExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = scheme,
            typography = MayaTypography,
            shapes = MayaShapes,
            content = content
        )
    }
}
