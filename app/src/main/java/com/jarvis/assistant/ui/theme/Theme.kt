package com.jarvis.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val PureBlack = Color(0xFF000000)
val ObsidianSurface = Color(0xFF0E0E11)
val ObsidianCard = Color(0xFF151519)
val PureWhite = Color(0xFFFFFFFF)
val AlabasterSurface = Color(0xFFF5F5F7)
val AlabasterCard = Color(0xFFFFFFFF)
val MidGray = Color(0xFF8A8A93)
val DividerDark = Color(0xFF26262C)
val DividerLight = Color(0xFFE0E0E5)
val StatusGreenDark = Color(0xFF34D399)
val StatusGreenLight = Color(0xFF059669)
val StatusAmberDark = Color(0xFFFBBF24)
val StatusAmberLight = Color(0xFFD97706)

@Immutable
data class JarvisPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val card: Color,
    val foreground: Color,
    val secondary: Color,
    val divider: Color,
    val activeAccent: Color,
    val warningAccent: Color
)

val LocalJarvisPalette = staticCompositionLocalOf {
    JarvisPalette(
        isDark = true,
        background = PureBlack,
        surface = ObsidianSurface,
        card = ObsidianCard,
        foreground = PureWhite,
        secondary = MidGray,
        divider = DividerDark,
        activeAccent = StatusGreenDark,
        warningAccent = StatusAmberDark
    )
}

private val JarvisDarkColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = PureBlack,
    background = PureBlack,
    onBackground = PureWhite,
    surface = ObsidianSurface,
    onSurface = PureWhite,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = MidGray,
    outline = DividerDark
)

private val JarvisLightColorScheme = lightColorScheme(
    primary = PureBlack,
    onPrimary = PureWhite,
    background = AlabasterSurface,
    onBackground = PureBlack,
    surface = AlabasterSurface,
    onSurface = PureBlack,
    surfaceVariant = AlabasterCard,
    onSurfaceVariant = MidGray,
    outline = DividerLight
)

val JarvisTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        letterSpacing = 1.6.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        letterSpacing = 1.2.sp
    )
)

@Composable
fun JarvisTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) {
        JarvisPalette(
            isDark = true,
            background = PureBlack,
            surface = ObsidianSurface,
            card = ObsidianCard,
            foreground = PureWhite,
            secondary = MidGray,
            divider = DividerDark,
            activeAccent = StatusGreenDark,
            warningAccent = StatusAmberDark
        )
    } else {
        JarvisPalette(
            isDark = false,
            background = AlabasterSurface,
            surface = AlabasterSurface,
            card = AlabasterCard,
            foreground = PureBlack,
            secondary = MidGray,
            divider = DividerLight,
            activeAccent = StatusGreenLight,
            warningAccent = StatusAmberLight
        )
    }

    val colorScheme = if (darkTheme) JarvisDarkColorScheme else JarvisLightColorScheme

    CompositionLocalProvider(LocalJarvisPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = JarvisTypography,
            content = content
        )
    }
}
