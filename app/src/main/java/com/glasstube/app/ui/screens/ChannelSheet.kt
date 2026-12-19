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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.data.local.PlaylistEntity
import com.glasstube.app.data.local.WatchHistoryEntity
import com.glasstube.app.shorts.ShortItem
import com.glasstube.app.ui.ChannelUiState
import com.glasstube.app.ui.components.CompactVideoRow
import com.glasstube.app.ui.components.ShortThumbnailCard
import com.glasstube.app.ui.components.SlidingUnderlineTabItem
import com.glasstube.app.ui.components.SubscribeRedButton
import com.glasstube.app.ui.components.VerifiedBadge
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
    SHORTS("Shorts"),
    LIVE("Live"),
    PAST_LIVE("Past Live")
}

@Composable
fun ChannelSheet(
    state: ChannelUiState,
    isSubscribed: Boolean,
    playlists: List<PlaylistEntity> = emptyList(),
    watchHistory: List<WatchHistoryEntity> = emptyList(),
    onOpenPlaylist: (PlaylistEntity) -> Unit = {},
    onLoadMoreVideos: () -> Unit = {},
    onToggleSubscribe: (channelUrl: String, name: String, avatar: String, subs: Long) -> Unit,
    onVideoClick: (String) -> Unit,
    onShortClick: (ShortItem) -> Unit = {},
    onSaveToPlaylist: (VideoItem) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    extraBottomPadding: Dp = 0.dp
) {
    var activeTab by rememberSaveable(state.details?.url) {
        mutableStateOf(ChannelFilterTab.RECOMMENDED)
    }
    val listState = rememberLazyListState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 5
        }
    }

    LaunchedEffect(shouldLoadMore, state.details?.videos?.size, state.details?.videosNextPage, state.isLoadingMore, activeTab) {
        val hasMore = state.details?.videosNextPage != null
        if (shouldLoadMore && hasMore && !state.isLoading && !state.isLoadingMore && !state.isOwnChannel) {
            onLoadMoreVideos()
        }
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
                    text = if (state.isOwnChannel) "Your Channel" else (state.details?.name ?: "Channel"),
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
                    val displayedVideos = remember(channel.videos, channel.liveStreams, channel.pastLiveStreams, activeTab) {
                        when (activeTab) {
                            ChannelFilterTab.RECOMMENDED -> {
                                val topPopular = channel.videos.sortedByDescending { it.viewCount }.take(4)
                                (topPopular + channel.videos).distinctBy { it.url }
                            }
                            ChannelFilterTab.MOST_VIEWED -> channel.videos.sortedByDescending { it.viewCount }
                            ChannelFilterTab.HYPED -> {
                                channel.videos.withIndex()
                                    .sortedByDescending { (idx, vid) ->
                                        val recencyBoost = (30 - idx).coerceAtLeast(1)
                                        vid.viewCount * recencyBoost
                                    }
                                    .map { it.value }
                            }
                            ChannelFilterTab.ALL -> channel.videos
                            ChannelFilterTab.SHORTS -> emptyList()
                            ChannelFilterTab.LIVE -> channel.liveStreams
                            ChannelFilterTab.PAST_LIVE -> channel.pastLiveStreams
                        }
                    }

                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = 24.dp + extraBottomPadding)
                    ) {
                        item(key = "channel_banner") {
                            var expandBio by rememberSaveable(channel.url) { mutableStateOf(false) }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // Full-width dark banner with overlaid avatar on RIGHT and Bell + red Subscribe on LEFT
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(172.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(132.dp)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color(0xFF1D1D22), Color(0xFF121212))
                                                )
                                            )
                                    ) {
                                        if (channel.bannerUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = channel.bannerUrl,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color(0x66000000), Color.Transparent, Color(0xAA121212))
                                                    )
                                                )
                                        )
                                    }

                                    // Left: Circular outline bell + wide red pill Subscribe button
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(start = 16.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (!state.isOwnChannel) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                                    .background(MonochromeColors.Graphite)
                                                    .border(0.8.dp, MonochromeColors.BorderHairline, CircleShape)
                                                    .clickable {
                                                        onToggleSubscribe(
                                                            channel.url,
                                                            channel.name,
                                                            channel.avatarUrl,
                                                            channel.subscriberCount
                                                        )
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Notifications,
                                                    contentDescription = "Alerts",
                                                    tint = MonochromeColors.PureLight,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                            SubscribeRedButton(
                                                isSubscribed = isSubscribed,
                                                onClick = {
                                                    onToggleSubscribe(
                                                        channel.url,
                                                        channel.name,
                                                        channel.avatarUrl,
                                                        channel.subscriberCount
                                                    )
                                                },
                                                height = 38.dp
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(MonochromeColors.Smoke)
                                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    text = "Your Channel",
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            }
                                        }
                                    }

                                    // Right: Overlapping circular avatar
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 16.dp)
                                            .size(82.dp)
                                            .clip(CircleShape)
                                            .background(MonochromeColors.Graphite)
                                            .border(3.dp, MonochromeColors.Obsidian, CircleShape),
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
                                                contentDescription = channel.name,
                                                tint = MonochromeColors.PureLight,
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                    }
                                }

                                // Name + Verified + Biography toggle + subs/videos meta
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = channel.name,
                                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        VerifiedBadge(size = 16.dp)
                                    }

                                    val meta = buildList {
                                        if (channel.subscriberCount >= 0L) {
                                            add(Formatters.formatCompactCount(channel.subscriberCount, "subscribers"))
                                        }
                                        if (channel.videos.isNotEmpty()) {
                                            add("${channel.videos.size} videos")
                                        }
                                    }.joinToString(" • ")

                                    Row(
                                        modifier = Modifier.clickable { expandBio = !expandBio },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (meta.isNotBlank()) "Biography • $meta" else "Biography",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MonochromeColors.Silver
                                        )
                                        if (channel.description.isNotBlank()) {
                                            Icon(
                                                imageVector = if (expandBio) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = null,
                                                tint = MonochromeColors.Silver,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    if (expandBio && channel.description.isNotBlank()) {
                                        Text(
                                            text = channel.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MonochromeColors.Silver,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Concept Horizontal Tabs with short red pill underline indicator
                        item(key = "channel_filter_tabs") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ChannelFilterTab.entries.forEach { tab ->
                                    val label = when {
                                        tab == ChannelFilterTab.SHORTS && channel.shorts.isNotEmpty() ->
                                            "Shorts (${channel.shorts.size})"
                                        tab == ChannelFilterTab.LIVE && channel.liveStreams.isNotEmpty() ->
                                            "Live (${channel.liveStreams.size})"
                                        tab == ChannelFilterTab.PAST_LIVE && channel.pastLiveStreams.isNotEmpty() ->
                                            "Past Live (${channel.pastLiveStreams.size})"
                                        else -> tab.label
                                    }
                                    SlidingUnderlineTabItem(
                                        label = label,
                                        selected = activeTab == tab,
                                        onClick = { activeTab = tab }
                                    )
                                }
                            }
                        }

                        if (activeTab == ChannelFilterTab.SHORTS) {
                            if (channel.shorts.isEmpty()) {
                                item(key = "channel_shorts_empty") {
                                    Box(modifier = Modifier.padding(18.dp)) {
                                        FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                text = "No Shorts published on this channel yet.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.padding(18.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                val shortRows = channel.shorts.chunked(2)
                                items(shortRows, key = { row -> "ch_s_${row.joinToString("_") { it.videoId }}" }) { pair ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        pair.forEach { shortItem ->
                                            ShortThumbnailCard(
                                                short = shortItem,
                                                onClick = {
                                                    onClose()
                                                    onShortClick(shortItem)
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (pair.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else if (displayedVideos.isEmpty()) {
                            item(key = "channel_tab_empty_${activeTab.name}") {
                                Box(modifier = Modifier.padding(18.dp)) {
                                    FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = when (activeTab) {
                                                ChannelFilterTab.LIVE -> "This channel is not live right now. Check Past Live for previous broadcasts."
                                                ChannelFilterTab.PAST_LIVE -> "No previous live streams found for this channel."
                                                else -> "No videos available in this section."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(18.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            // Big YouTube-style rectangular thumbnails for all channel videos & live streams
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
                            if (state.isLoadingMore) {
                                item(key = "channel_loading_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(color = MonochromeColors.PureLight)
                                    }
                                }
                            }
                            }

                        if (state.isOwnChannel && playlists.isNotEmpty()) {
                            item(key = "own_channel_playlists_header") {
                                Text(
                                    text = "Your Playlists (${playlists.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                            items(playlists, key = { "own_pl_${it.id}" }) { playlist ->
                                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                    FrostedGlassCard(
                                        shape = RoundedCornerShape(16.dp),
                                        onClick = {
                                            onClose()
                                            onOpenPlaylist(playlist)
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlaylistPlay,
                                                contentDescription = null,
                                                tint = MonochromeColors.PureLight
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = playlist.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (playlist.description.isNotBlank()) {
                                                    Text(
                                                        text = playlist.description,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MonochromeColors.Silver,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (state.isOwnChannel && watchHistory.isNotEmpty()) {
                            item(key = "own_channel_history_header") {
                                Text(
                                    text = "Recently Watched",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                            items(watchHistory.take(10), key = { "own_hist_${it.videoUrl}" }) { item ->
                                VideoFeedCard(
                                    video = VideoItem(
                                        url = item.videoUrl,
                                        title = item.title,
                                        channelName = item.channelName,
                                        channelUrl = item.channelUrl,
                                        thumbnailUrl = item.thumbnailUrl,
                                        channelAvatarUrl = item.channelAvatarUrl,
                                        durationSeconds = item.durationSeconds,
                                        viewCount = -1L,
                                        uploadedText = "History",
                                        isLive = false
                                    ),
                                    onClick = {
                                        onClose()
                                        onVideoClick(item.videoUrl)
                                    },
                                    onChannelClick = {},
                                    onSaveToPlaylist = {}
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
