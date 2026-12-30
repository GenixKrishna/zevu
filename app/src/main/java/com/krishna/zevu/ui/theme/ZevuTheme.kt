package com.krishna.zevu.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object ZevuColors {
    val Background = Color(0xFF050608)
    val Surface = Color(0xFF11141B)
    val Elevated = Color(0xFF1D2330)
    val Border = Color(0x22FFFFFF)
    val BorderAccent = Color(0x44A78BFA)
    val TextPrimary = Color(0xFFF5F7FF)
    val TextSecondary = Color(0xFFA0A7B5)
    val Violet = Color(0xFFA78BFA)
    val Cyan = Color(0xFF36D9FF)
    val Green = Color(0xFF35E6A5)
    val Red = Color(0xFFFF5578)
    val Orange = Color(0xFFFFAD42)
    val Blue = Color(0xFF4F8CFF)
}

private val ZevuDarkScheme = darkColorScheme(
    primary = ZevuColors.Violet,
    onPrimary = ZevuColors.Background,
    secondary = ZevuColors.Cyan,
    onSecondary = ZevuColors.Background,
    tertiary = ZevuColors.Green,
    background = ZevuColors.Background,
    onBackground = ZevuColors.TextPrimary,
    surface = ZevuColors.Surface,
    onSurface = ZevuColors.TextPrimary,
    surfaceVariant = ZevuColors.Elevated,
    onSurfaceVariant = ZevuColors.TextSecondary,
    error = ZevuColors.Red
)

// Clean geometric sans with Roboto fallback; Inter-proportioned scale + tabular numerals helper
private val DisplayFamily = FontFamily.SansSerif

private val ZevuTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
        color = ZevuColors.TextPrimary
    ),
    headlineSmall = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
        color = ZevuColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        color = ZevuColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        color = ZevuColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.3.sp,
        color = ZevuColors.TextSecondary
    )
)

@Composable
fun ZevuTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ZevuDarkScheme,
        typography = ZevuTypography,
        content = content
    )
}
