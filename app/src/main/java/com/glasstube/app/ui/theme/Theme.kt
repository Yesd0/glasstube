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
 * Palette modeled directly on the YouTube App Redesign Concept:
 * Deep matte #121212 canvas, #242424 elevated surfaces, #E62117 YouTube red accent,
 * #2196F3 verified checkmark blue, #22C55E active Shorts dot green, crisp #FFFFFF / #8E8E8E type.
 */
object MonochromeColors {
    val Obsidian = Color(0xFF121212)       // Main screen canvas
    val Charcoal = Color(0xFF181818)       // Subtle section base
    val Graphite = Color(0xFF242424)       // Elevated cards, bottom bar, mini-player, action panel
    val Smoke = Color(0xFF282828)          // Active chips, subtle raised fills
    val PureLight = Color(0xFFFFFFFF)      // Primary text & active icons
    val Silver = Color(0xFF9E9E9E)         // Secondary / muted text & inactive icons
    val Ash = Color(0xFF707070)            // Subtle tertiary labels & dividers
    val LiveAccent = Color(0xFFE62117)     // Primary YouTube Red accent
    val VerifiedBlue = Color(0xFF2196F3)   // Verified channel checkmark
    val OnlineGreen = Color(0xFF22C55E)    // Active dot on Shorts avatars
    val BorderHairline = Color(0xFF2E2E2E) // Crisp 1dp hairline outline
    val GlassFillLow = Color(0xFF1E1E1E)
    val GlassFillMid = Color(0xFF282828)
    val GlassFillHigh = Color(0xFF333333)
    val SpecularBright = Color(0xFF3A3A3A)
    val SpecularMid = Color(0xFF2E2E2E)
    val SpecularDim = Color(0xFF222222)
}

private val ConceptColorScheme = darkColorScheme(
    primary = MonochromeColors.LiveAccent,
    onPrimary = MonochromeColors.PureLight,
    secondary = MonochromeColors.PureLight,
    onSecondary = MonochromeColors.Obsidian,
    tertiary = MonochromeColors.VerifiedBlue,
    background = MonochromeColors.Obsidian,
    onBackground = MonochromeColors.PureLight,
    surface = MonochromeColors.Graphite,
    onSurface = MonochromeColors.PureLight,
    surfaceVariant = MonochromeColors.Smoke,
    onSurfaceVariant = MonochromeColors.Silver,
    outline = MonochromeColors.BorderHairline
)

private val ConceptTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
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
        fontWeight = FontWeight.SemiBold,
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
        lineHeight = 22.sp,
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
        colorScheme = ConceptColorScheme,
        typography = ConceptTypography,
        content = content
    )
}
