package com.glasstube.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.ui.ChannelUiState
import com.glasstube.app.ui.components.VideoFeedCard
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill
import com.glasstube.app.util.Formatters

private enum class ChannelFilterTab(val label: String) {
    RECOMMENDED("Recommended"),
    MOST_VIEWED("Most Viewed"),
    HYPED("Hyped"),
    ALL("All Videos"),
    SHORTS("Shorts")
}

@Composable
fun ChannelSheet(
    state: ChannelUiState,
    isSubscribed: Boolean,
    onToggleSubscribe: (channelUrl: String, name: String, avatar: String, subs: Long) -> Unit,
    onVideoClick: (String) -> Unit,
    onShortClick: (VideoItem) -> Unit,
    onSaveToPlaylist: (VideoItem) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by rememberSaveable(state.details?.url) {
        mutableStateOf(ChannelFilterTab.RECOMMENDED)
    }

    Box(modifier = modifier.fillMaxSize()) {
        AmbientMonochromeBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.details?.name ?: "Channel",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close channel",
                        tint = MonochromeColors.PureLight
                    )
                }
            }

            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MonochromeColors.PureLight)
                    }
                }

                state.errorMessage != null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(text = state.errorMessage, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                state.details != null -> {
                    val channel = state.details
                    val displayedVideos = remember(channel.videos, channel.shorts, activeTab) {
                        when (activeTab) {
                            ChannelFilterTab.RECOMMENDED -> {
                                // Balance popular and latest videos cleanly
                                val topPopular = channel.videos.sortedByDescending { it.viewCount }.take(4)
                                (topPopular + channel.videos).distinctBy { it.url }
                            }
                            ChannelFilterTab.MOST_VIEWED -> channel.videos.sortedByDescending { it.viewCount }
                            ChannelFilterTab.HYPED -> {
                                // Weight recent uploads with high view momentum at top
                                channel.videos.withIndex()
                                    .sortedByDescending { (idx, vid) ->
                                        val recencyBoost = (30 - idx).coerceAtLeast(1)
                                        vid.viewCount * recencyBoost
                                    }
                                    .map { it.value }
                            }
                            ChannelFilterTab.ALL -> channel.videos
                            ChannelFilterTab.SHORTS -> channel.shorts
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        item(key = "channel_banner") {
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                FrostedGlassCard(shape = RoundedCornerShape(24.dp)) {
                                    Column {
                                        if (channel.bannerUrl.isNotBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(116.dp)
                                            ) {
                                                AsyncImage(
                                                    model = channel.bannerUrl,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = channel.avatarUrl,
                                                contentDescription = channel.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(58.dp)
                                                    .clip(CircleShape)
                                                    .background(MonochromeColors.Smoke)
                                                    .border(1.dp, MonochromeColors.SpecularBright, CircleShape)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = channel.name,
                                                    style = MaterialTheme.typography.titleMedium
                                                )
                                                if (channel.subscriberCount >= 0L) {
                                                    Text(
                                                        text = Formatters.formatCompactCount(
                                                            channel.subscriberCount,
                                                            "subscribers"
                                                        ),
                                                        style = MaterialTheme.typography.bodyMedium
                                                    )
                                                }
                                            }
                                            MonochromeGlassPill(
                                                label = if (isSubscribed) "Subscribed" else "Subscribe",
                                                icon = if (isSubscribed) Icons.Rounded.Check else Icons.Rounded.Add,
                                                selected = isSubscribed,
                                                onClick = {
                                                    onToggleSubscribe(
                                                        channel.url,
                                                        channel.name,
                                                        channel.avatarUrl,
                                                        channel.subscriberCount
                                                    )
                                                }
                                            )
                                        }

                                        if (channel.description.isNotBlank()) {
                                            Text(
                                                text = channel.description,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(
                                                    start = 16.dp,
                                                    end = 16.dp,
                                                    bottom = 16.dp
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Channel Filter Bar: Recommended, Most Viewed, Hyped, All Videos, Shorts
                        item(key = "channel_filter_tabs") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChannelFilterTab.entries.forEach { tab ->
                                    if (tab == ChannelFilterTab.SHORTS && channel.shorts.isEmpty()) {
                                        return@forEach
                                    }
                                    MonochromeGlassPill(
                                        label = tab.label,
                                        icon = when (tab) {
                                            ChannelFilterTab.HYPED -> Icons.Rounded.LocalFireDepartment
                                            ChannelFilterTab.SHORTS -> Icons.Rounded.Bolt
                                            else -> null
                                        },
                                        selected = activeTab == tab,
                                        onClick = { activeTab = tab }
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                        }

                        if (activeTab == ChannelFilterTab.SHORTS) {
                            items(displayedVideos.chunked(2), key = { pair -> pair.joinToString("_") { it.url } }) { rowItems ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowItems.forEach { shortItem ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(9f / 16f)
                                                .background(MonochromeColors.Graphite)
                                                .border(0.8.dp, MonochromeColors.SpecularDim)
                                                .clickable {
                                                    onClose()
                                                    onShortClick(shortItem)
                                                }
                                        ) {
                                            AsyncImage(
                                                model = shortItem.thumbnailUrl,
                                                contentDescription = shortItem.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(86.dp)
                                                    .align(Alignment.BottomCenter)
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(Color.Transparent, Color(0xD9000000))
                                                        )
                                                    )
                                            )
                                            Column(
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(8.dp)
                                            ) {
                                                Text(
                                                    text = shortItem.title,
                                                    style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val v = Formatters.formatCompactCount(shortItem.viewCount, "views")
                                                if (v.isNotBlank()) {
                                                    Text(
                                                        text = v,
                                                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFD0D0D8))
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            // Big YouTube-style rectangular thumbnails for all channel videos
                            items(displayedVideos, key = { "${activeTab.name}_${it.url}" }) { video ->
                                VideoFeedCard(
                                    video = video,
                                    onClick = {
                                        onClose()
                                        onVideoClick(video.url)
                                    },
                                    onChannelClick = {},
                                    onSaveToPlaylist = { onSaveToPlaylist(video) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
