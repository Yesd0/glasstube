package com.glasstube.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Palette matching the user's paper blueprint and YouTube reference screenshots:
 * Deep #0F0F0F canvas, #212121 / #272727 pills & cards, soft ice-white primary CTA pill (#E6ECF8),
 * subtle slate-blue profile top wash (#121926), crisp #FFFFFF primary, #AAAAAA muted, #FF0033 live/progress red.
 */
object MonochromeColors {
    val Obsidian = Color(0xFF0F0F0F)       // Main screen canvas
    val Charcoal = Color(0xFF161616)       // Subtle section lift
    val Graphite = Color(0xFF212121)       // Elevated cards, dark pills, menus
    val Smoke = Color(0xFF272727)          // Active chips, search bar fill
    val PureLight = Color(0xFFFFFFFF)      // Primary text & active icons
    val SoftIcePill = Color(0xFFE6ECF8)    // "View channel" soft light pill accent
    val ProfileGlowTop = Color(0xFF131B2A) // Subtle slate-blue top wash on Profile page
    val Silver = Color(0xFFAAAAAA)         // Secondary / muted text & inactive icons
    val Ash = Color(0xFF717171)            // Tertiary metadata & icons
    val LiveAccent = Color(0xFFFF0033)     // Live badge & video progress red
    val VerifiedBlue = Color(0xFF3EA6FF)   // Verified badge
    val OnlineGreen = Color(0xFF22C55E)    // Online/active dot
    val BorderHairline = Color(0xFF2E2E2E) // Crisp subtle border
    val GlassFillLow = Color(0x1FFFFFFF)
    val GlassFillMid = Color(0x28FFFFFF)
    val GlassFillHigh = Color(0x36FFFFFF)
    val SpecularBright = Color(0x4DFFFFFF)
    val SpecularMid = Color(0x26FFFFFF)
    val SpecularDim = Color(0x14FFFFFF)
}

private val BlueprintColorScheme = darkColorScheme(
    primary = MonochromeColors.PureLight,
    onPrimary = MonochromeColors.Obsidian,
    secondary = MonochromeColors.SoftIcePill,
    onSecondary = MonochromeColors.Obsidian,
    tertiary = MonochromeColors.LiveAccent,
    background = MonochromeColors.Obsidian,
    onBackground = MonochromeColors.PureLight,
    surface = MonochromeColors.Graphite,
    onSurface = MonochromeColors.PureLight,
    surfaceVariant = MonochromeColors.Smoke,
    onSurfaceVariant = MonochromeColors.Silver,
    outline = MonochromeColors.BorderHairline
)

private val BlueprintTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
        color = MonochromeColors.PureLight
    ),
    headlineSmall = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        color = MonochromeColors.PureLight
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
        color = MonochromeColors.PureLight
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.15).sp,
        color = MonochromeColors.PureLight
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.SemiBold,
        color = MonochromeColors.PureLight
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal,
        color = MonochromeColors.PureLight
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        color = MonochromeColors.Silver
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
        color = MonochromeColors.Silver
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        color = MonochromeColors.PureLight
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp,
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
        colorScheme = BlueprintColorScheme,
        typography = BlueprintTypography,
        content = content
    )
}
