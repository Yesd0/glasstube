package com.glasstube.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur

@Immutable
data class GlassConfig(
    val frostedBlurDp: Float = 24f,
    val opacity: Float = 0.60f,
    val refractionLevel: Float = 0.35f,
    val isMinimal: Boolean = false
)

val LocalGlassConfig = compositionLocalOf { GlassConfig() }

/**
 * Clean OLED Obsidian canvas.
 */
@Composable
fun AmbientMonochromeBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MonochromeColors.Obsidian)
    )
}

/**
 * Completely rebuilt artifact-free frosted glass modifier:
 * - Uses Haze 2.2.0 `hazeBlur` (NOT `hazeGlass` with `RefractionProfile.Edge`, which drew an
 *   internal rectangular seam/line inside rounded & custom shapes).
 * - Applies true GPU Gaussian blur clipped cleanly to [shape].
 * - Overlays a smooth translucent frosted tint + delicate top-edge light sheen.
 * - Draws a single continuous outer rim stroke directly along [shape]'s true outline via
 *   `drawOutline` so both rounded rectangles AND custom generic silhouettes (like the dock with
 *   centered mini-tab) render with zero inner rectangle line or seam.
 */
@Composable
fun Modifier.liquidGlassOverlay(
    hazeState: HazeState,
    shape: Shape = RoundedCornerShape(18.dp),
    borderWidth: Dp = 0.85.dp,
    edgeRefractionWidth: Dp = 14.dp,
    refractionMultiplier: Float? = null,
    overrideBlurDp: Float? = null,
    overrideOpacity: Float? = null
): Modifier {
    val cfg = LocalGlassConfig.current
    val effRimStrength = (refractionMultiplier ?: cfg.refractionLevel).coerceIn(0f, 1.4f)
    val effBlur = (overrideBlurDp ?: cfg.frostedBlurDp).coerceIn(0f, 28f)
    val effOpacity = (overrideOpacity ?: cfg.opacity).coerceIn(0.08f, 0.94f)

    val usePureSolid = cfg.isMinimal || effBlur < 0.8f
    val topAlpha = (0.14f + 0.22f * effRimStrength).coerceIn(0.10f, 0.50f)
    val midAlpha = (0.05f + 0.08f * effRimStrength).coerceIn(0.03f, 0.20f)
    val botAlpha = (0.10f + 0.16f * effRimStrength).coerceIn(0.07f, 0.36f)
    val rimWidthDp = (borderWidth.value + effRimStrength * 0.22f).coerceIn(0.55f, 1.4f).dp

    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = topAlpha),
            Color.White.copy(alpha = midAlpha),
            Color.White.copy(alpha = botAlpha)
        )
    )

    val sheenBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = (0.06f + 0.05f * effRimStrength).coerceAtMost(0.14f)),
            Color.Transparent
        )
    )

    val tintColor = if (usePureSolid) {
        Color(0xFF141418).copy(alpha = effOpacity.coerceAtLeast(0.88f))
    } else {
        Color(0xFF101015).copy(alpha = effOpacity)
    }

    val blurStyle = remember(effBlur) {
        HazeBlurStyle {
            blurRadius(effBlur.dp)
        }
    }

    val base = this
        .clip(shape)
        .let { m ->
            if (usePureSolid) {
                m.background(tintColor)
            } else {
                m.hazeBlur(
                    input = HazeInput.Sources(hazeState),
                    style = blurStyle
                ).background(tintColor)
            }
        }
        .background(sheenBrush)

    return base.drawWithContent {
        drawContent()
        val strokePx = rimWidthDp.toPx()
        val outline = shape.createOutline(size, layoutDirection, this)
        drawOutline(
            outline = outline,
            brush = rimBrush,
            style = Stroke(width = strokePx)
        )
    }
}

/**
 * Clean rounded-corner glass container used for the top-right Search + Settings capsule
 * directly matching the user's blueprint.
 */
@Composable
fun GlassActionBox(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val styled = if (hazeState != null) {
        modifier.liquidGlassOverlay(
            hazeState = hazeState,
            shape = shape,
            borderWidth = 0.85.dp
        )
    } else {
        val cfg = LocalGlassConfig.current
        val rimAlpha = (0.18f + 0.16f * cfg.refractionLevel).coerceIn(0.14f, 0.42f)
        val fillBrush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF23232A).copy(alpha = 0.78f),
                Color(0xFF15151B).copy(alpha = 0.84f)
            )
        )
        val rimBrush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = rimAlpha),
                Color.White.copy(alpha = rimAlpha * 0.35f),
                Color.White.copy(alpha = rimAlpha * 0.65f)
            )
        )
        modifier
            .clip(shape)
            .background(fillBrush)
            .border(0.85.dp, rimBrush, shape)
    }
    Box(
        modifier = styled,
        contentAlignment = Alignment.Center,
        content = content
    )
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
                refractionMultiplier = refractionMultiplier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Clean, high-contrast elevated container for settings groups, dialogs, and empty states.
 */
@Composable
fun FrostedGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val bgBrush = Brush.verticalGradient(
        listOf(MonochromeColors.Graphite, Color(0xFF1C1C20))
    )
    val base = modifier
        .clip(shape)
        .background(bgBrush)
        .border(0.75.dp, MonochromeColors.BorderHairline, shape)
    val finalMod = if (onClick != null) base.clickable(onClick = onClick) else base
    Box(modifier = finalMod, content = content)
}

/**
 * Crisp tonal pill chip: matte charcoal when selected, transparent when idle.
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
    val fill = if (selected) MonochromeColors.Smoke else Color.Transparent
    val textColor = if (selected) MonochromeColors.PureLight else MonochromeColors.Silver
    val borderColor = if (selected) MonochromeColors.BorderHairline else Color.Transparent

    Row(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .border(if (selected) 0.8.dp else 0.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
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
