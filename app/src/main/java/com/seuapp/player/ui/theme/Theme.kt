package com.seuapp.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object OndaColors {
    val Surface = Color(0xFF0E1014)
    val SurfaceContainer = Color(0xFF181B22)
    val SurfaceContainerHigh = Color(0xFF232834)
    val OnSurface = Color(0xFFF2F4F8)
    val OnSurfaceVariant = Color(0xFF9BA3B4)
    val Primary = Color(0xFF7C9CFF)
    val OnPrimary = Color(0xFF0E1014)
    val PrimaryContainer = Color(0xFF163F9E)
    val OnPrimaryContainer = Color(0xFFDBE1FF)
    val Outline = Color(0xFF5B5E6A)
    val OutlineVariant = Color(0xFF2D303B)
    val Error = Color(0xFFFF897D)
    val OnError = Color(0xFF410002)
}

private val OndaDarkColorScheme = darkColorScheme(
    primary = OndaColors.Primary,
    onPrimary = OndaColors.OnPrimary,
    primaryContainer = OndaColors.PrimaryContainer,
    onPrimaryContainer = OndaColors.OnPrimaryContainer,
    secondary = OndaColors.OnSurfaceVariant,
    onSecondary = OndaColors.Surface,
    secondaryContainer = OndaColors.SurfaceContainerHigh,
    onSecondaryContainer = OndaColors.OnSurface,
    background = OndaColors.Surface,
    onBackground = OndaColors.OnSurface,
    surface = OndaColors.Surface,
    onSurface = OndaColors.OnSurface,
    surfaceVariant = OndaColors.SurfaceContainer,
    onSurfaceVariant = OndaColors.OnSurfaceVariant,
    surfaceContainerLowest = OndaColors.Surface,
    surfaceContainerLow = OndaColors.SurfaceContainer,
    surfaceContainer = OndaColors.SurfaceContainer,
    surfaceContainerHigh = OndaColors.SurfaceContainerHigh,
    surfaceContainerHighest = OndaColors.SurfaceContainerHigh,
    outline = OndaColors.Outline,
    outlineVariant = OndaColors.OutlineVariant,
    error = OndaColors.Error,
    onError = OndaColors.OnError,
)

private val OndaTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
)

@Composable
fun PlayerTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = OndaDarkColorScheme,
        typography = OndaTypography,
        content = content,
    )
}
