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
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass

private val GlassBorderBrush = Brush.linearGradient(
    colors = listOf(
        MonochromeColors.SpecularBright,
        MonochromeColors.SpecularDim,
        MonochromeColors.SpecularMid
    )
)

private val CardFrostBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0x1AFFFFFF),
        Color(0x0AFFFFFF)
    )
)

/**
 * Ambient monochrome radial glows behind scrollable content so liquid-glass overlays
 * refract subtle depth gradients over pure obsidian.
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
 * Applies real hardware-accelerated liquid glass backdrop refraction (Haze 2.2.0)
 * plus a crisp monochromatic specular rim border for floating overlay surfaces.
 */
fun Modifier.liquidGlassOverlay(
    hazeState: HazeState,
    shape: Shape = RoundedCornerShape(24.dp),
    tintAlpha: Float = 0.14f,
    borderWidth: Dp = 1.dp
): Modifier {
    val style = GlassStyle.regular.then {
        tint(Color(0xFF141418).copy(alpha = 0.48f))
    }
    return this
        .clip(shape)
        .hazeGlass(
            input = HazeInput.Sources(hazeState),
            style = style
        )
        .background(Color.White.copy(alpha = tintAlpha))
        .border(width = borderWidth, brush = GlassBorderBrush, shape = shape)
}

/**
 * Translucent frosted surface used inside scrolling lists where recursive backdrop capture
 * is avoided while preserving the liquid-glass monochrome sheen.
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
            .background(CardFrostBrush)
            .border(1.dp, GlassBorderBrush, shape)
            .clickable(onClick = onClick)
    } else {
        modifier
            .clip(shape)
            .background(CardFrostBrush)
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
    val fill = if (selected) MonochromeColors.PureLight else MonochromeColors.GlassFillMid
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
