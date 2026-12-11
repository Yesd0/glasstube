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

private val GlassBorderBrush = Brush.linearGradient(
    colors = listOf(
        Color(0x99FFFFFF),
        Color(0x18FFFFFF),
        Color(0x55FFFFFF)
    )
)

private val ClearCardBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0x08FFFFFF),
        Color(0x02FFFFFF)
    )
)

/**
 * Ambient monochrome radial glows behind scrollable content so liquid-glass overlays
 * have subtle luminance gradients to bend cleanly along their edges.
 */
@Composable
fun AmbientMonochromeBackdrop(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(MonochromeColors.Obsidian)
    ) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x26FFFFFF), Color.Transparent),
                center = Offset(size.width * 0.15f, size.height * 0.12f),
                radius = size.width * 0.75f
            ),
            radius = size.width * 0.75f,
            center = Offset(size.width * 0.15f, size.height * 0.12f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x18FFFFFF), Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.48f),
                radius = size.width * 0.65f
            ),
            radius = size.width * 0.65f,
            center = Offset(size.width * 0.88f, size.height * 0.48f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x14FFFFFF), Color.Transparent),
                center = Offset(size.width * 0.35f, size.height * 0.88f),
                radius = size.width * 0.7f
            ),
            radius = size.width * 0.7f,
            center = Offset(size.width * 0.35f, size.height * 0.88f)
        )
    }
}

/**
 * Pure crystal-clear liquid glass overlay (no gray wash) with amplified
 * perimeter/side optical light bending powered by Haze 2.2.0 GlassStyle.clear.
 */
fun Modifier.liquidGlassOverlay(
    hazeState: HazeState,
    shape: Shape = RoundedCornerShape(24.dp),
    borderWidth: Dp = 1.dp,
    edgeRefractionWidth: Dp = 16.dp,
    refractionMultiplier: Float = 1.0f
): Modifier {
    val clampedScale = refractionMultiplier.coerceIn(0.4f, 1.4f)
    val safeEdgeWidth = (edgeRefractionWidth * (0.65f + clampedScale * 0.25f)).coerceIn(4.dp, 18.dp)
    val safeDisplacement = (10.dp + 7.dp * clampedScale).coerceIn(4.dp, 20.dp)
    val safeStrength = (0.35f + clampedScale * 0.42f).coerceIn(0.25f, 0.94f)
    val style = GlassStyle.clear.then {
        tint(Color.Transparent)
        optics(
            GlassOptics.clear.copy(
                blurRadius = OpticalSizeValue.Fixed(1.5.dp),
                refractionProfile = RefractionProfile.Edge(safeEdgeWidth),
                refractionStrength = safeStrength,
                refractionDisplacement = safeDisplacement
            )
        )
    }
    return this
        .clip(shape)
        .hazeGlass(
            input = HazeInput.Sources(hazeState),
            style = style
        )
        .border(width = borderWidth, brush = GlassBorderBrush, shape = shape)
}

/**
 * Floating crystal-clear circular liquid-glass button with concentrated rim refraction.
 */
@Composable
fun ClearGlassCircleButton(
    hazeState: HazeState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    refractionMultiplier: Float = 1.0f,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .liquidGlassOverlay(
                hazeState = hazeState,
                shape = CircleShape,
                borderWidth = 1.1.dp,
                edgeRefractionWidth = 14.dp,
                refractionMultiplier = refractionMultiplier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Pure transparent bordered glass container used inside scrollable views without dull gray wash.
 */
@Composable
fun FrostedGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val clickableMod = if (onClick != null) {
        modifier
            .clip(shape)
            .background(ClearCardBrush)
            .border(1.dp, GlassBorderBrush, shape)
            .clickable(onClick = onClick)
    } else {
        modifier
            .clip(shape)
            .background(ClearCardBrush)
            .border(1.dp, GlassBorderBrush, shape)
    }
    Box(modifier = clickableMod, content = content)
}

@Composable
fun MonochromeGlassPill(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    val fill = if (selected) MonochromeColors.PureLight else Color.Transparent
    val textColor = if (selected) MonochromeColors.Obsidian else MonochromeColors.PureLight
    val border = if (selected) {
        Brush.linearGradient(listOf(MonochromeColors.PureLight, MonochromeColors.Silver))
    } else {
        GlassBorderBrush
    }

    Row(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = textColor,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        )
    }
}
