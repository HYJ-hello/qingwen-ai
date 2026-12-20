package com.qingwen.ai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// A warm paper + evergreen ink palette. Distinct from a default M3 template.
private val LightColors = lightColorScheme(
    primary = Color(0xFF0F6B5A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5EFE6),
    onPrimaryContainer = Color(0xFF053B32),
    secondary = Color(0xFFA95A2D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE2D1),
    onSecondaryContainer = Color(0xFF4B220B),
    tertiary = Color(0xFF58663D),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCE9B9),
    onTertiaryContainer = Color(0xFF1A2007),
    background = Color(0xFFF6F2E9),
    onBackground = Color(0xFF17201D),
    surface = Color(0xFFFFFBF4),
    onSurface = Color(0xFF17201D),
    surfaceVariant = Color(0xFFEDE8DC),
    onSurfaceVariant = Color(0xFF5B675F),
    outline = Color(0xFF87938A),
    outlineVariant = Color(0xFFD8D3C7),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAF7EF),
    surfaceContainer = Color(0xFFF2EEE4),
    surfaceContainerHigh = Color(0xFFECE7DB),
    surfaceContainerHighest = Color(0xFFE5E0D4),
    inverseSurface = Color(0xFF2A3330),
    inverseOnSurface = Color(0xFFECF1EC),
    inversePrimary = Color(0xFF7DD3B8),
    scrim = Color(0xFF000000),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7DD3B8),
    onPrimary = Color(0xFF043D33),
    primaryContainer = Color(0xFF1D5146),
    onPrimaryContainer = Color(0xFFC5F2E1),
    secondary = Color(0xFFFFB68D),
    onSecondary = Color(0xFF54280E),
    secondaryContainer = Color(0xFF6F3C22),
    onSecondaryContainer = Color(0xFFFFDCC7),
    tertiary = Color(0xFFC1D39D),
    onTertiary = Color(0xFF2B3613),
    tertiaryContainer = Color(0xFF414D28),
    onTertiaryContainer = Color(0xFFDCE9B9),
    background = Color(0xFF0D1614),
    onBackground = Color(0xFFE4EBE6),
    surface = Color(0xFF121D1A),
    onSurface = Color(0xFFE4EBE6),
    surfaceVariant = Color(0xFF24332E),
    onSurfaceVariant = Color(0xFFB8C6BF),
    outline = Color(0xFF83938C),
    outlineVariant = Color(0xFF364942),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    surfaceContainerLowest = Color(0xFF09100E),
    surfaceContainerLow = Color(0xFF15201D),
    surfaceContainer = Color(0xFF192521),
    surfaceContainerHigh = Color(0xFF20302B),
    surfaceContainerHighest = Color(0xFF293B35),
    inverseSurface = Color(0xFFE4EBE6),
    inverseOnSurface = Color(0xFF27332F),
    inversePrimary = Color(0xFF0F6B5A),
    scrim = Color(0xFF000000),
)

private val Serif = FontFamily.Serif
private val Sans = FontFamily.SansSerif

private val AppTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 42.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.2.sp,
    ),
    displayMedium = TextStyle(
        fontFamily = Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 34.sp,
        lineHeight = 43.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.6.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = Sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 23.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = Sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = Sans,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 27.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = Sans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = Sans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = Sans,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = Sans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = Sans,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
    ),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun QingwenTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
