package com.glasstube.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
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
 * Full-width Home video card matching the YouTube Redesign Concept:
 * Rounded 18dp notched thumbnail with bottom-right red play triangle, optional top-left red "Live" pill,
 * zero duration badge, zero card background box or divider lines, crisp avatar + title + muted metadata + kebab menu.
 */
@Composable
fun VideoFeedCard(
    video: VideoItem,
    onClick: () -> Unit,
    onChannelClick: () -> Unit,
    modifier: Modifier = Modifier,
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
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        NotchedVideoThumbnail(
            thumbnailUrl = video.thumbnailUrl,
            contentDescription = video.title,
            isLive = video.isLive,
            cornerRadius = 18.dp,
            notchDiameter = 40.dp,
            playIconSize = 15.dp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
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
                val metaParts = buildList {
                    if (video.channelName.isNotBlank()) add(video.channelName)
                    if (video.viewCount > 0L) add(Formatters.formatCompactCount(video.viewCount, "views"))
                    if (video.uploadedText.isNotBlank()) add(video.uploadedText)
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (onSaveToPlaylist != null) {
                IconButton(
                    onClick = onSaveToPlaylist,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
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
 * Horizontal compact video card used across Explore/Search, Channel Profile, and Player "Maybe you like that".
 * Retains the signature notched bottom-right red play triangle.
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
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top
    ) {
        NotchedVideoThumbnail(
            thumbnailUrl = video.thumbnailUrl,
            contentDescription = video.title,
            isLive = video.isLive,
            cornerRadius = 14.dp,
            notchDiameter = 30.dp,
            playIconSize = 11.dp,
            modifier = Modifier.width(156.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = MonochromeColors.PureLight
                ),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (showChannelAvatar && video.channelName.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (video.channelAvatarUrl.isNotBlank()) {
                        AsyncImage(
                            model = video.channelAvatarUrl,
                            contentDescription = video.channelName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(18.dp)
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

            val metaParts = buildList {
                if (!showChannelAvatar && video.channelName.isNotBlank()) add(video.channelName)
                if (video.viewCount > 0L) add(Formatters.formatCompactCount(video.viewCount, "views"))
                if (video.uploadedText.isNotBlank()) add(video.uploadedText)
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MonochromeColors.Silver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (onMoreClick != null) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.size(28.dp)
            ) {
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

@Composable
fun ChannelResultCard(
    channel: ChannelSearchItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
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
                    tint = MonochromeColors.Silver
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                VerifiedBadge(size = 13.dp)
            }
            val subs = if (channel.subscriberCount >= 0L) {
                Formatters.formatCompactCount(channel.subscriberCount, "subscribers")
            } else "Channel"
            Text(
                text = subs,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun LoadingGlassSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(18.dp))
                .background(MonochromeColors.Graphite)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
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
            .clip(RoundedCornerShape(16.dp))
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
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MonochromeColors.LiveAccent)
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
