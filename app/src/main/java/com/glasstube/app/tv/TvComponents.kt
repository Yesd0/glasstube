package com.glasstube.app.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.account.AccountSession
import com.glasstube.app.data.extractor.ChannelAvatarCache
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.shorts.ShortItem
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.util.Formatters

enum class TvDestination(val label: String, val icon: ImageVector) {
    SEARCH("Search", Icons.Rounded.Search),
    HOME("Home", Icons.Rounded.Home),
    SHORTS("Shorts", Icons.Rounded.PlayCircleOutline),
    SUBSCRIPTIONS("Subscriptions", Icons.Rounded.Subscriptions),
    LIBRARY("Library", Icons.Rounded.VideoLibrary)
}

/**
 * Shared D-pad focus helper supporting remote Center/Enter/NumPadEnter clicks
 * alongside visual focus feedback on Android TV.
 */
fun Modifier.tvActivateOnCenter(onClick: () -> Unit): Modifier = this.onKeyEvent { event ->
    if (event.type == KeyEventType.KeyUp &&
        (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
    ) {
        onClick()
        true
    } else {
        false
    }
}

@Composable
fun TvPillButton(
    label: String,
    icon: ImageVector? = null,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        animationSpec = tween(140),
        label = "tvPillScale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            focused -> MonochromeColors.PureLight
            selected -> MonochromeColors.GlassFillHigh
            else -> MonochromeColors.GlassFillLow
        },
        label = "tvPillBg"
    )
    val fgColor = if (focused) MonochromeColors.Obsidian else MonochromeColors.PureLight
    val borderColor = when {
        focused -> MonochromeColors.PureLight
        selected -> MonochromeColors.SpecularBright
        else -> MonochromeColors.SpecularMid
    }

    Row(
        modifier = modifier
            .scale(scale)
            .clip(CircleShape)
            .background(bgColor, CircleShape)
            .border(if (focused) 2.dp else 1.dp, borderColor, CircleShape)
            .onFocusChanged { focused = it.isFocused }
            .tvActivateOnCenter(onClick)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .focusable()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fgColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = fgColor,
                fontWeight = if (focused || selected) FontWeight.Bold else FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TvCircleButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean = false,
    size: Dp = 46.dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.1f else 1f,
        animationSpec = tween(130),
        label = "tvCircleScale"
    )
    val bg = when {
        focused -> MonochromeColors.PureLight
        selected -> MonochromeColors.GlassFillHigh
        else -> MonochromeColors.GlassFillMid
    }
    val tint = if (focused) MonochromeColors.Obsidian else MonochromeColors.PureLight

    Box(
        modifier = modifier
            .size(size)
            .scale(scale)
            .clip(CircleShape)
            .background(bg, CircleShape)
            .border(if (focused) 2.dp else 1.dp, if (focused) MonochromeColors.PureLight else MonochromeColors.SpecularBright, CircleShape)
            .onFocusChanged { focused = it.isFocused }
            .tvActivateOnCenter(onClick)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .focusable(),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size * 0.46f)
        )
    }
}

/**
 * YouTube TV style collapsible navigation rail on the left edge:
 * shows compact icons when content is focused, and smoothly expands
 * with pill labels whenever D-pad moves into the rail.
 */
@Composable
fun TvNavigationRail(
    selectedDestination: TvDestination,
    isSettingsOpen: Boolean,
    session: AccountSession,
    isYouTubeConnected: Boolean,
    railFocusRequester: FocusRequester,
    onSelectDestination: (TvDestination) -> Unit,
    onOpenAccount: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var railHasFocus by remember { mutableStateOf(false) }
    val railWidth by animateDpAsState(
        targetValue = if (railHasFocus) 226.dp else 76.dp,
        animationSpec = tween(180),
        label = "tvRailWidth"
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(railWidth)
            .onFocusChanged { railHasFocus = it.hasFocus }
            .focusGroup()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xF5050507),
                        Color(0xDA08080C),
                        Color(0x40000000)
                    )
                )
            )
            .padding(vertical = 24.dp, horizontal = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top: Account / Channel Avatar Pill
        TvRailItemRow(
            label = if (isYouTubeConnected && session.displayName.isNotBlank()) session.displayName else "Account",
            expanded = railHasFocus,
            selected = false,
            onClick = onOpenAccount,
            leadingContent = { focused ->
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (focused) MonochromeColors.Obsidian else MonochromeColors.Smoke)
                        .border(1.dp, if (focused) MonochromeColors.Obsidian else MonochromeColors.SpecularBright, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (session.avatarUrl.isNotBlank()) {
                        AsyncImage(
                            model = session.avatarUrl,
                            contentDescription = session.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = "Account",
                            tint = if (focused) MonochromeColors.PureLight else MonochromeColors.PureLight,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        )

        // Center Destinations: Search, Home, Shorts, Subscriptions, Library
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TvDestination.entries.forEach { dest ->
                val itemModifier = if (dest == TvDestination.HOME) {
                    Modifier.focusRequester(railFocusRequester)
                } else {
                    Modifier
                }
                TvRailItemRow(
                    label = dest.label,
                    expanded = railHasFocus,
                    selected = !isSettingsOpen && selectedDestination == dest,
                    onClick = { onSelectDestination(dest) },
                    modifier = itemModifier,
                    leadingContent = { focused ->
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            tint = if (focused) MonochromeColors.Obsidian else MonochromeColors.PureLight,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                )
            }
        }

        // Bottom: Settings
        TvRailItemRow(
            label = "Settings",
            expanded = railHasFocus,
            selected = isSettingsOpen,
            onClick = onOpenSettings,
            leadingContent = { focused ->
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = if (focused) MonochromeColors.Obsidian else MonochromeColors.PureLight,
                    modifier = Modifier.size(22.dp)
                )
            }
        )
    }
}

@Composable
private fun TvRailItemRow(
    label: String,
    expanded: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingContent: @Composable (focused: Boolean) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.04f else 1f,
        animationSpec = tween(120),
        label = "railItemScale"
    )
    val bgColor = when {
        focused -> MonochromeColors.PureLight
        selected -> MonochromeColors.GlassFillHigh
        else -> Color.Transparent
    }
    val borderColor = when {
        focused -> MonochromeColors.PureLight
        selected -> MonochromeColors.SpecularBright
        else -> Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(bgColor, CircleShape)
            .border(1.5.dp, borderColor, CircleShape)
            .onFocusChanged { focused = it.isFocused }
            .tvActivateOnCenter(onClick)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .focusable()
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center
    ) {
        leadingContent(focused)
        if (expanded) {
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = if (focused) MonochromeColors.Obsidian else MonochromeColors.PureLight,
                    fontWeight = if (focused || selected) FontWeight.Bold else FontWeight.Medium
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 10-foot widescreen TV video tile with smooth 1.05x scale and luminous border on D-pad focus.
 */
@Composable
fun TvVideoCard(
    video: VideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 282.dp
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = tween(140),
        label = "tvVideoCardScale"
    )
    val resolvedAvatar by produceState(
        initialValue = video.channelAvatarUrl.ifBlank { ChannelAvatarCache.get(video.channelUrl) },
        key1 = video.channelUrl
    ) {
        if (value.isBlank() && video.channelUrl.isNotBlank()) {
            value = ChannelAvatarCache.resolve(video.channelUrl)
        }
    }

    Column(
        modifier = modifier
            .width(cardWidth)
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (focused) Color(0xFF1A1A20) else Color(0xFF0A0A0D),
                RoundedCornerShape(16.dp)
            )
            .border(
                width = if (focused) 2.2.dp else 0.9.dp,
                color = if (focused) MonochromeColors.PureLight else MonochromeColors.SpecularMid,
                shape = RoundedCornerShape(16.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .tvActivateOnCenter(onClick)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .focusable()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(MonochromeColors.Graphite)
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (video.isLive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xE6FFFFFF))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "LIVE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MonochromeColors.Obsidian,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            } else if (video.durationSeconds > 0L) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xD9000000))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = Formatters.formatDuration(video.durationSeconds),
                        style = MaterialTheme.typography.labelSmall.copy(color = MonochromeColors.PureLight)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MonochromeColors.Smoke)
                    .border(0.8.dp, MonochromeColors.SpecularBright, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (resolvedAvatar.isNotBlank()) {
                    AsyncImage(
                        model = resolvedAvatar,
                        contentDescription = video.channelName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = video.channelName.firstOrNull()?.uppercaseChar()?.toString() ?: "Y",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = MonochromeColors.PureLight,
                        fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val views = if (video.viewCount >= 0L) {
                    Formatters.formatCompactCount(video.viewCount, "views")
                } else {
                    ""
                }
                val meta = listOf(video.channelName, views, video.uploadedText)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MonochromeColors.Silver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 9:16 vertical Short tile sized for Android TV Home & Channel horizontal shelves.
 */
@Composable
fun TvShortCard(
    short: ShortItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 164.dp
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        animationSpec = tween(140),
        label = "tvShortScale"
    )
    Box(
        modifier = modifier
            .width(cardWidth)
            .aspectRatio(9f / 16f)
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(MonochromeColors.Charcoal, RoundedCornerShape(16.dp))
            .border(
                width = if (focused) 2.2.dp else 1.dp,
                color = if (focused) MonochromeColors.PureLight else MonochromeColors.SpecularMid,
                shape = RoundedCornerShape(16.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .tvActivateOnCenter(onClick)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .focusable()
    ) {
        AsyncImage(
            model = short.thumbnailUrl,
            contentDescription = short.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0x22000000), Color(0xDB000000))
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xB8000000))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = "SHORT",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MonochromeColors.PureLight,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = short.title,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = MonochromeColors.PureLight,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = short.channelName,
                style = MaterialTheme.typography.labelSmall,
                color = MonochromeColors.Silver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TvCardContainer(
    onClick: () -> Unit,
    shape: Shape = RoundedCornerShape(16.dp),
    padding: PaddingValues = PaddingValues(16.dp),
    modifier: Modifier = Modifier,
    content: @Composable (focused: Boolean) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.03f else 1f,
        animationSpec = tween(130),
        label = "tvContainerScale"
    )
    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(if (focused) Color(0xFF1D1D24) else Color(0xB8111116), shape)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) MonochromeColors.PureLight else MonochromeColors.SpecularMid,
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused }
            .tvActivateOnCenter(onClick)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .focusable()
            .padding(padding)
    ) {
        content(focused)
    }
}
