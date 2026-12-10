package com.glasstube.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object MonochromeColors {
    val Obsidian = Color(0xFF000000)
    val Charcoal = Color(0xFF0A0A0C)
    val Graphite = Color(0xFF141418)
    val Smoke = Color(0xFF1E1E24)
    val PureLight = Color(0xFFF5F5F7)
    val Silver = Color(0xFFA2A2AC)
    val Ash = Color(0xFF6A6A74)
    val GlassFillLow = Color(0x12FFFFFF)
    val GlassFillMid = Color(0x1EFFFFFF)
    val GlassFillHigh = Color(0x2EFFFFFF)
    val SpecularBright = Color(0x4DFFFFFF)
    val SpecularMid = Color(0x1FFFFFFF)
    val SpecularDim = Color(0x0DFFFFFF)
}

private val MonochromeColorScheme = darkColorScheme(
    primary = MonochromeColors.PureLight,
    onPrimary = MonochromeColors.Obsidian,
    secondary = MonochromeColors.Silver,
    onSecondary = MonochromeColors.Obsidian,
    tertiary = MonochromeColors.Ash,
    background = MonochromeColors.Obsidian,
    onBackground = MonochromeColors.PureLight,
    surface = MonochromeColors.Charcoal,
    onSurface = MonochromeColors.PureLight,
    surfaceVariant = MonochromeColors.Graphite,
    onSurfaceVariant = MonochromeColors.Silver,
    outline = MonochromeColors.SpecularMid
)

private val GlassTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp,
        color = MonochromeColors.PureLight
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.2).sp,
        color = MonochromeColors.PureLight
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        color = MonochromeColors.Silver
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
        color = MonochromeColors.PureLight
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        color = MonochromeColors.Silver
    )
)

@Composable
fun GlassTubeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MonochromeColorScheme,
        typography = GlassTypography,
        content = content
    )
}
