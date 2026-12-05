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
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val subtleFill: Color,
    val accentGlow: Color,
    val romanticAccent: Color,
    val romanticContainer: Color,
    val venomAccent: Color,
    val venomContainer: Color,
    val jarvisAccent: Color,
    val jarvisContainer: Color,
    val fridayAccent: Color,
    val fridayContainer: Color,
    val successAccent: Color,
    val successContainer: Color,
    val warningAccent: Color,
    val warningContainer: Color
)

private val LightExtendedColors = MayaExtendedColors(
    backgroundTop = IceBackgroundTop,
    backgroundBottom = IceBackgroundBottom,
    cardSurface = FrostedSurface,
    cardBorder = FrostedBorder,
    subtleFill = FrostedSurfaceVariant,
    accentGlow = SkyCobaltBright,
    romanticAccent = RomanticRose,
    romanticContainer = RomanticRoseSoft,
    venomAccent = VenomViolet,
    venomContainer = VenomVioletSoft,
    jarvisAccent = JarvisTeal,
    jarvisContainer = JarvisTealSoft,
    fridayAccent = FridayIndigo,
    fridayContainer = FridayIndigoSoft,
    successAccent = EmeraldSuccess,
    successContainer = EmeraldSuccessSoft,
    warningAccent = WarmAmber,
    warningContainer = WarmAmberSoft
)

private val DarkExtendedColors = MayaExtendedColors(
    backgroundTop = DarkBackgroundTop,
    backgroundBottom = DarkBackgroundBottom,
    cardSurface = DarkSurface,
    cardBorder = DarkBorder,
    subtleFill = DarkSurfaceVariant,
    accentGlow = SkyCobaltBright,
    romanticAccent = Color(0xFFFF7AA6),
    romanticContainer = Color(0xFF3E1929),
    venomAccent = Color(0xFFA78BFA),
    venomContainer = Color(0xFF281D4D),
    jarvisAccent = Color(0xFF34D399),
    jarvisContainer = Color(0xFF10362F),
    fridayAccent = Color(0xFF818CF8),
    fridayContainer = Color(0xFF1E2352),
    successAccent = Color(0xFF34D399),
    successContainer = Color(0xFF11382A),
    warningAccent = Color(0xFFFBBF24),
    warningContainer = Color(0xFF3D2A0C)
)

val LocalMayaColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = SkyCobalt,
    onPrimary = Color.White,
    primaryContainer = SkyIceTint,
    onPrimaryContainer = MidnightInk,
    secondary = FridayIndigo,
    onSecondary = Color.White,
    secondaryContainer = FridayIndigoSoft,
    onSecondaryContainer = MidnightInk,
    tertiary = RomanticRose,
    onTertiary = Color.White,
    tertiaryContainer = RomanticRoseSoft,
    onTertiaryContainer = MidnightInk,
    background = IceBackgroundTop,
    onBackground = MidnightInk,
    surface = FrostedSurface,
    onSurface = MidnightInk,
    surfaceVariant = FrostedSurfaceVariant,
    onSurfaceVariant = SlateSecondary,
    outline = FrostedBorder,
    error = CoralError,
    onError = Color.White,
    errorContainer = CoralErrorSoft,
    onErrorContainer = CoralError
)

private val DarkColorScheme = darkColorScheme(
    primary = SkyCobaltBright,
    onPrimary = DarkBackgroundTop,
    primaryContainer = Color(0xFF1B3A70),
    onPrimaryContainer = DarkTextPrimary,
    secondary = Color(0xFF818CF8),
    onSecondary = DarkBackgroundTop,
    secondaryContainer = Color(0xFF1E2352),
    onSecondaryContainer = DarkTextPrimary,
    tertiary = Color(0xFFFF7AA6),
    onTertiary = DarkBackgroundTop,
    tertiaryContainer = Color(0xFF3E1929),
    onTertiaryContainer = DarkTextPrimary,
    background = DarkBackgroundTop,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    error = Color(0xFFF87171),
    onError = DarkBackgroundTop,
    errorContainer = Color(0xFF451619),
    onErrorContainer = Color(0xFFFECACA)
)

val MayaShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MayaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalMayaColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MayaTypography,
            shapes = MayaShapes,
            content = content
        )
    }
}
