package com.glasstube.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassOptics
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.RefractionProfile
import dev.chrisbanes.haze.glass.hazeGlass

@Immutable
data class GlassConfig(
    val frostedBlurDp: Float = 12f,
    val opacity: Float = 0.42f,
    val refractionLevel: Float = 0.35f,
    val isMinimal: Boolean = false
)

val LocalGlassConfig = compositionLocalOf { GlassConfig() }

private val SubtleBorderBrush = Brush.linearGradient(
    colors = listOf(
        Color(0x52FFFFFF),
        Color(0x14FFFFFF),
        Color(0x36FFFFFF)
    )
)

private val CrispElevatedBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF141418),
        Color(0xFF0E0E12)
    )
)

/**
 * Clean OLED Obsidian canvas with ultra-subtle top luminance for depth without visual haze or clutter.
 */
@Composable
fun AmbientMonochromeBackdrop(modifier: Modifier = Modifier) {
    val cfg = LocalGlassConfig.current
    if (cfg.isMinimal || (cfg.frostedBlurDp < 0.5f && cfg.refractionLevel < 0.05f)) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MonochromeColors.Obsidian)
        )
        return
    }
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(MonochromeColors.Obsidian)
    ) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x14FFFFFF), Color.Transparent),
                center = Offset(size.width * 0.18f, size.height * 0.08f),
                radius = size.width * 0.72f
            ),
            radius = size.width * 0.72f,
            center = Offset(size.width * 0.18f, size.height * 0.08f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x0CFFFFFF), Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.55f),
                radius = size.width * 0.60f
            ),
            radius = size.width * 0.60f,
            center = Offset(size.width * 0.85f, size.height * 0.55f)
        )
    }
}

/**
 * Adaptive floating chrome surface supporting:
 *  - Pure OLED Minimal mode (zero blur shader — maximum frame rate & battery)
 *  - Smooth Frosted Glass blur (Haze 2.2.0 hazeBlur with tunable radius + dark tint opacity)
 *  - Liquid Glass optical edge refraction when refractionLevel > 0.05f
 */
@Composable
fun Modifier.liquidGlassOverlay(
    hazeState: HazeState,
    shape: Shape = RoundedCornerShape(24.dp),
    borderWidth: Dp = 0.85.dp,
    edgeRefractionWidth: Dp = 14.dp,
    refractionMultiplier: Float? = null,
    overrideBlurDp: Float? = null,
    overrideOpacity: Float? = null
): Modifier {
    val cfg = LocalGlassConfig.current
    val effRefraction = (refractionMultiplier ?: cfg.refractionLevel).coerceIn(0f, 1.4f)
    val effBlur = (overrideBlurDp ?: cfg.frostedBlurDp).coerceIn(0f, 28f)
    val effOpacity = (overrideOpacity ?: cfg.opacity).coerceIn(0.05f, 0.94f)
    val darkTint = Color(0xFF0A0A0E).copy(alpha = effOpacity)

    val usePureSolid = cfg.isMinimal || (effBlur < 0.8f && effRefraction < 0.06f)
    if (usePureSolid) {
        return this
            .clip(shape)
            .background(Color(0xFF101014).copy(alpha = effOpacity.coerceAtLeast(0.84f)))
            .border(width = borderWidth, color = MonochromeColors.SpecularMid, shape = shape)
    }

    val style = if (effRefraction >= 0.12f) {
        val safeEdgeWidth = (edgeRefractionWidth * (0.55f + effRefraction * 0.30f)).coerceIn(4.dp, 18.dp)
        val safeDisplacement = (4.dp + 9.dp * effRefraction).coerceIn(2.dp, 18.dp)
        val safeStrength = (0.18f + effRefraction * 0.45f).coerceIn(0.15f, 0.88f)
        GlassStyle.clear.then {
            tint(darkTint)
            optics(
                GlassOptics.clear.copy(
                    blurRadius = OpticalSizeValue.Fixed(effBlur.dp),
                    refractionProfile = RefractionProfile.Edge(safeEdgeWidth),
                    refractionStrength = safeStrength,
                    refractionDisplacement = safeDisplacement
                )
            )
        }
    } else {
        GlassStyle.clear.then {
            tint(darkTint)
            optics(
                GlassOptics.clear.copy(
                    blurRadius = OpticalSizeValue.Fixed(effBlur.dp),
                    refractionStrength = 0f,
                    refractionDisplacement = 0.dp
                )
            )
        }
    }
    return this
        .clip(shape)
        .hazeGlass(
            input = HazeInput.Sources(hazeState),
            style = style
        )
        .border(width = borderWidth, brush = SubtleBorderBrush, shape = shape)
}

/**
 * Floating circular glass action button (top Account & Search controls).
 */
@Composable
fun ClearGlassCircleButton(
    hazeState: HazeState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    refractionMultiplier: Float? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .liquidGlassOverlay(
                hazeState = hazeState,
                shape = CircleShape,
                borderWidth = 0.9.dp,
                edgeRefractionWidth = 12.dp,
                refractionMultiplier = refractionMultiplier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Clean, high-contrast elevated container for settings groups, dialogs, and empty states.
 * Deliberately uses tonal OLED contrast instead of expensive per-card blur shaders.
 */
@Composable
fun FrostedGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val cfg = LocalGlassConfig.current
    val bgBrush = if (cfg.isMinimal) {
        Brush.verticalGradient(listOf(Color(0xFF101014), Color(0xFF0C0C10)))
    } else {
        CrispElevatedBrush
    }
    val base = modifier
        .clip(shape)
        .background(bgBrush)
        .border(0.75.dp, MonochromeColors.SpecularMid, shape)
    val finalMod = if (onClick != null) base.clickable(onClick = onClick) else base
    Box(modifier = finalMod, content = content)
}

/**
 * Crisp YouTube-style tonal pill chip: high-contrast pure white when selected,
 * calm matte charcoal when idle (less visual noise than glass borders everywhere).
 */
@Composable
fun MonochromeGlassPill(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    val fill = if (selected) MonochromeColors.PureLight else Color(0xFF1A1A20)
    val textColor = if (selected) MonochromeColors.Obsidian else MonochromeColors.PureLight
    val borderColor = if (selected) Color.Transparent else Color(0x1FFFFFFF)

    Row(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .border(0.6.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelMedium.copy(
                color = textColor,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        )
    }
}
