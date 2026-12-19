package com.glasstube.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.glasstube.app.ui.theme.MonochromeColors

/**
 * Shared ultra-smooth motion curves used across the redesigned app.
 */
object ConceptMotion {
    fun <T> snappySpring() = spring<T>(
        dampingRatio = 0.80f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> bouncySpring() = spring<T>(
        dampingRatio = 0.68f,
        stiffness = Spring.StiffnessMedium
    )
}

/**
 * Subtle tactile press-scale bounce applied to buttons, cards, and pills.
 */
fun Modifier.pressScale(targetScale: Float = 0.96f): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
        label = "pressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Signature thumbnail silhouette: rounded 16:9 rectangle with a smooth concave
 * circular cutout in the bottom-right corner cradling the red play triangle.
 */
class NotchedThumbnailShape(
    private val cornerRadius: Dp = 18.dp,
    private val notchDiameter: Dp = 38.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val r = with(density) { cornerRadius.toPx() }.coerceAtMost(size.minDimension / 3f)
        val notchR = with(density) { notchDiameter.toPx() / 2f }.coerceAtMost(size.minDimension * 0.36f)
        val outer = Path().apply {
            addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(r, r)))
        }
        val cutout = Path().apply {
            val cx = size.width - notchR * 0.72f
            val cy = size.height - notchR * 0.72f
            addOval(Rect(cx - notchR, cy - notchR, cx + notchR, cy + notchR))
        }
        val result = Path().apply {
            fillType = PathFillType.EvenOdd
            op(outer, cutout, androidx.compose.ui.graphics.PathOperation.Difference)
        }
        return Outline.Generic(result)
    }
}

/**
 * Full-bleed rounded-top bottom navigation sheet with a smooth U-shaped concave
 * cradle notch in the top center edge. [notchFraction] animates cleanly 1f -> 0f
 * when the mini-player expands upward inside the unified #242424 dock.
 */
class NotchedBottomNavBarShape(
    private val topCornerRadius: Dp = 26.dp,
    private val fabRadius: Dp = 29.dp,
    private val notchPadding: Dp = 8.dp,
    private val notchFraction: Float = 1f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val cr = with(density) { topCornerRadius.toPx() }.coerceAtMost(size.height / 2f)
        val nr = with(density) { (fabRadius + notchPadding).toPx() }
        val depth = nr * 0.88f * notchFraction.coerceIn(0f, 1f)
        val cx = size.width / 2f
        val shoulder = nr * 1.45f * notchFraction.coerceIn(0f, 1f)

        val path = Path().apply {
            moveTo(0f, cr)
            quadraticTo(0f, 0f, cr, 0f)

            if (depth > 1f) {
                lineTo(cx - shoulder, 0f)
                cubicTo(
                    cx - shoulder * 0.65f, 0f,
                    cx - nr * 0.90f, depth,
                    cx, depth
                )
                cubicTo(
                    cx + nr * 0.90f, depth,
                    cx + shoulder * 0.65f, 0f,
                    cx + shoulder, 0f
                )
            }

            lineTo(size.width - cr, 0f)
            quadraticTo(size.width, 0f, size.width, cr)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Signature YouTube-concept notched video thumbnail with bottom-right red play triangle
 * and optional top-left solid red "Live" pill.
 */
@Composable
fun NotchedVideoThumbnail(
    thumbnailUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    isLive: Boolean = false,
    cornerRadius: Dp = 18.dp,
    notchDiameter: Dp = 38.dp,
    playIconSize: Dp = 15.dp,
    watchedProgress: Float = 0f,
    aspectRatioValue: Float = 16f / 9f
) {
    val shape = remember(cornerRadius, notchDiameter) {
        NotchedThumbnailShape(cornerRadius = cornerRadius, notchDiameter = notchDiameter)
    }
    Box(
        modifier = modifier.aspectRatio(aspectRatioValue)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(MonochromeColors.Graphite)
        ) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            if (isLive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MonochromeColors.LiveAccent)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Live",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MonochromeColors.PureLight,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            if (watchedProgress > 0.02f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color(0x66000000))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(watchedProgress.coerceIn(0f, 1f))
                            .background(MonochromeColors.LiveAccent)
                    )
                }
            }
        }

        // Solid YouTube-red play triangle nestled right inside the concave cutout notch
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 3.dp, bottom = 3.dp)
                .size(playIconSize)
        ) {
            val w = size.width
            val h = size.height
            val tri = Path().apply {
                moveTo(w * 0.22f, h * 0.14f)
                lineTo(w * 0.88f, h * 0.50f)
                lineTo(w * 0.22f, h * 0.86f)
                close()
            }
            drawPath(tri, color = MonochromeColors.LiveAccent, style = Fill)
            drawPath(
                tri,
                color = MonochromeColors.LiveAccent,
                style = Stroke(width = w * 0.16f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * Brand wordmark matching the concept header: solid red rounded rectangle play badge + crisp white condensed wordmark.
 */
@Composable
fun PixcleTubeBrandLogo(
    modifier: Modifier = Modifier,
    iconSize: Dp = 28.dp,
    showText: Boolean = true
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .width(iconSize * 1.32f)
                .height(iconSize * 0.92f)
                .clip(RoundedCornerShape(iconSize * 0.28f))
                .background(MonochromeColors.LiveAccent),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(iconSize * 0.48f)) {
                val w = size.width
                val h = size.height
                val p = Path().apply {
                    moveTo(w * 0.20f, h * 0.10f)
                    lineTo(w * 0.88f, h * 0.50f)
                    lineTo(w * 0.20f, h * 0.90f)
                    close()
                }
                drawPath(p, color = Color.White, style = Fill)
            }
        }
        if (showText) {
            Text(
                text = "PixcleTube",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 19.sp,
                    letterSpacing = (-0.6).sp,
                    color = MonochromeColors.PureLight
                )
            )
        }
    }
}

@Composable
fun VerifiedBadge(modifier: Modifier = Modifier, size: Dp = 14.dp) {
    Icon(
        imageVector = Icons.Rounded.CheckCircle,
        contentDescription = "Verified",
        tint = MonochromeColors.VerifiedBlue,
        modifier = modifier.size(size)
    )
}

/**
 * Concept tab item with animated short red pill underline indicator below.
 */
@Composable
fun SlidingUnderlineTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) MonochromeColors.PureLight else MonochromeColors.Silver,
        animationSpec = tween(200),
        label = "tabColor"
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) 22.dp else 0.dp,
        animationSpec = ConceptMotion.snappySpring(),
        label = "tabUnderline"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = contentColor,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            maxLines = 1,
            softWrap = false
        )
        Box(
            modifier = Modifier
                .width(indicatorWidth)
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(MonochromeColors.LiveAccent)
        )
    }
}

/**
 * Signature Subscribe pill: vibrant YouTube Red (#E62117) when unsubscribed,
 * smoothly morphing into a calm dark outlined pill when subscribed.
 */
@Composable
fun SubscribeRedButton(
    isSubscribed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 38.dp
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSubscribed) Color.Transparent else MonochromeColors.LiveAccent,
        animationSpec = tween(220),
        label = "subBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSubscribed) Color(0xFF424242) else MonochromeColors.LiveAccent,
        animationSpec = tween(220),
        label = "subBorder"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSubscribed) MonochromeColors.Silver else MonochromeColors.PureLight,
        animationSpec = tween(220),
        label = "subText"
    )

    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSubscribed) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = labelColor,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
        }
        Text(
            text = if (isSubscribed) "Subscribed" else "Subscribe",
            style = MaterialTheme.typography.labelLarge.copy(
                color = labelColor,
                fontWeight = FontWeight.SemiBold
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}
