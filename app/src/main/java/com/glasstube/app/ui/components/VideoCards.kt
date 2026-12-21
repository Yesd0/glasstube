package com.glasstube.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.extractor.ChannelAvatarCache
import com.glasstube.app.data.extractor.ChannelSearchItem
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.shorts.ShortItem
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.util.Formatters

/**
 * Clean blueprint + YouTube reference feed video card:
 * - Rounded 14dp natural-color 16:9 thumbnail with dark MM:SS pill (or red LIVE badge)
 * - Optional red watched progress line along bottom of thumbnail
 * - Below thumbnail: Circular channel logo (left), bold title, "Channel  ▷ 2.3M  4 days ago" metadata,
 *   plus subtle quick-action icons (Like, Save, More) mirroring the reference screenshot.
 */
@Composable
fun VideoFeedCard(
    video: VideoItem,
    onClick: () -> Unit,
    onChannelClick: () -> Unit,
    modifier: Modifier = Modifier,
    watchedProgress: Float = 0f,
    showQuickActions: Boolean = false,
    onLikeClick: (() -> Unit)? = null,
    onSaveToPlaylist: (() -> Unit)? = null
) {
    val resolvedAvatar by produceState(
        initialValue = video.channelAvatarUrl.ifBlank { ChannelAvatarCache.get(video.channelUrl) },
        key1 = video.channelUrl,
        key2 = video.channelAvatarUrl
    ) {
        if (video.channelAvatarUrl.isNotBlank()) {
            value = video.channelAvatarUrl
        } else if (value.isBlank() && video.channelUrl.isNotBlank()) {
            value = ChannelAvatarCache.resolve(video.channelUrl)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(bottom = 18.dp)
    ) {
        // Rounded 14dp natural-color thumbnail
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(MonochromeColors.Graphite)
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Bottom-right duration pill (dark) or LIVE pill (red)
            val badgeText = if (video.isLive) "LIVE" else Formatters.formatDuration(video.durationSeconds)
            if (badgeText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (video.isLive) MonochromeColors.LiveAccent else Color(0xCC000000))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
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

        Spacer(modifier = Modifier.height(10.dp))

        // Metadata Row: Channel logo + Title + "Channel • ▷ views • time ago"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MonochromeColors.Graphite)
                    .clickable(onClick = onChannelClick),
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
                    val initial = video.channelName.trim().firstOrNull()?.uppercaseChar()?.toString()
                    if (!initial.isNullOrBlank()) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = MonochromeColors.PureLight,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MonochromeColors.Silver,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (video.channelName.isNotBlank()) {
                        Text(
                            text = video.channelName,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    if (video.viewCount > 0L) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                tint = MonochromeColors.Silver,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = Formatters.formatCompactCount(video.viewCount, "").trim(),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1
                            )
                        }
                    }
                    if (video.uploadedText.isNotBlank()) {
                        Text(
                            text = video.uploadedText,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1
                        )
                    }
                }
            }

            if (showQuickActions) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onLikeClick != null) {
                        IconButton(onClick = onLikeClick, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.ThumbUp,
                                contentDescription = "Like",
                                tint = MonochromeColors.Silver,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    if (onSaveToPlaylist != null) {
                        IconButton(onClick = onSaveToPlaylist, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkBorder,
                                contentDescription = "Save",
                                tint = MonochromeColors.Silver,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else if (onSaveToPlaylist != null) {
                IconButton(onClick = onSaveToPlaylist, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "Save to playlist",
                        tint = MonochromeColors.Silver,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Clean horizontal compact video row for Search, Channel, and Up Next lists.
 */
@Composable
fun CompactVideoRow(
    video: VideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showChannelAvatar: Boolean = false,
    onMoreClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(156.dp)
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
            val badge = if (video.isLive) "LIVE" else Formatters.formatDuration(video.durationSeconds)
            if (badge.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (video.isLive) MonochromeColors.LiveAccent else Color(0xCC000000))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = MonochromeColors.PureLight
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (showChannelAvatar && video.channelName.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (video.channelAvatarUrl.isNotBlank()) {
                        AsyncImage(
                            model = video.channelAvatarUrl,
                            contentDescription = video.channelName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(MonochromeColors.Graphite)
                        )
                    }
                    Text(
                        text = video.channelName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MonochromeColors.Silver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!showChannelAvatar && video.channelName.isNotBlank()) {
                    Text(
                        text = video.channelName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MonochromeColors.Silver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (video.viewCount > 0L) {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = MonochromeColors.Silver,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = Formatters.formatCompactCount(video.viewCount, "").trim(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MonochromeColors.Silver,
                        maxLines = 1
                    )
                }
                if (video.uploadedText.isNotBlank()) {
                    Text(
                        text = video.uploadedText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MonochromeColors.Silver,
                        maxLines = 1
                    )
                }
            }
        }

        if (onMoreClick != null) {
            IconButton(onClick = onMoreClick, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Options",
                    tint = MonochromeColors.Silver,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Search Hero Channel Card directly inspired by reference screenshot Photo 12.10.03.jpg:
 * Big circular avatar + bold name + @handle + subscriber count, and two wide equal rounded pills below.
 */
@Composable
fun ChannelResultCard(
    channel: ChannelSearchItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E2428), MonochromeColors.Obsidian)
                )
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MonochromeColors.Graphite),
                contentAlignment = Alignment.Center
            ) {
                if (channel.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = channel.avatarUrl,
                        contentDescription = channel.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MonochromeColors.Silver,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    VerifiedBadge(size = 15.dp)
                }
                val handle = "@${channel.name.replace(" ", "").lowercase()}"
                Text(
                    text = handle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MonochromeColors.Silver,
                    maxLines = 1
                )
                val subs = if (channel.subscriberCount >= 0L) {
                    Formatters.formatCompactCount(channel.subscriberCount, "subscribers")
                } else "YouTube channel"
                Text(
                    text = subs,
                    style = MaterialTheme.typography.bodySmall,
                    color = MonochromeColors.Silver,
                    maxLines = 1
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF223034))
                    .border(0.8.dp, Color(0xFF33474C), RoundedCornerShape(50))
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Open",
                        style = MaterialTheme.typography.labelLarge.copy(color = Color.White)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Transparent)
                    .border(1.dp, Color(0xFF42585E), RoundedCornerShape(50))
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "View Channel",
                    style = MaterialTheme.typography.labelLarge.copy(color = Color.White)
                )
            }
        }
    }
}

@Composable
fun LoadingGlassSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(MonochromeColors.Graphite)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MonochromeColors.Graphite)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MonochromeColors.Smoke)
                )
                Spacer(modifier = Modifier.height(7.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(11.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MonochromeColors.Graphite)
                )
            }
        }
    }
}

@Composable
fun ShortThumbnailCard(
    short: ShortItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .width(132.dp)
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(14.dp))
            .background(MonochromeColors.Graphite)
            .clickable(onClick = onClick)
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
                        colors = listOf(Color.Transparent, Color.Transparent, Color(0xD8000000))
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(10.dp)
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
            if (short.channelName.isNotBlank()) {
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
}
