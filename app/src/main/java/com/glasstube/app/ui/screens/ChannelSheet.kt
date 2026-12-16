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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.data.local.PlaylistEntity
import com.glasstube.app.data.local.WatchHistoryEntity
import com.glasstube.app.shorts.ShortItem
import com.glasstube.app.ui.ChannelUiState
import com.glasstube.app.ui.components.ShortThumbnailCard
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
                                            Box(
                                                modifier = Modifier
                                                    .size(58.dp)
                                                    .clip(CircleShape)
                                                    .background(MonochromeColors.Smoke)
                                                    .border(1.dp, MonochromeColors.SpecularBright, CircleShape),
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
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                }
                                            }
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
                                                } else if (state.isOwnChannel) {
                                                    Text(
                                                        text = "Your YouTube Channel",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MonochromeColors.Silver
                                                    )
                                                }
                                            }
                                            if (state.isOwnChannel) {
                                                MonochromeGlassPill(
                                                    label = "Your Channel",
                                                    selected = true,
                                                    onClick = {}
                                                )
                                            } else {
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

                        // Channel Filter Bar: Recommended, Most Viewed, Hyped, All Videos, Live, Past Live
                        item(key = "channel_filter_tabs") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChannelFilterTab.entries.forEach { tab ->
                                    val tabIcon = when (tab) {
                                        ChannelFilterTab.HYPED -> Icons.Rounded.LocalFireDepartment
                                        ChannelFilterTab.SHORTS -> Icons.Rounded.PlayCircle
                                        ChannelFilterTab.LIVE -> Icons.Rounded.Sensors
                                        ChannelFilterTab.PAST_LIVE -> Icons.Rounded.History
                                        else -> null
                                    }
                                    val label = when {
                                        tab == ChannelFilterTab.SHORTS && channel.shorts.isNotEmpty() ->
                                            "Shorts (${channel.shorts.size})"
                                        tab == ChannelFilterTab.LIVE && channel.liveStreams.isNotEmpty() ->
                                            "Live (${channel.liveStreams.size})"
                                        tab == ChannelFilterTab.PAST_LIVE && channel.pastLiveStreams.isNotEmpty() ->
                                            "Past Live (${channel.pastLiveStreams.size})"
                                        else -> tab.label
                                    }
                                    MonochromeGlassPill(
                                        label = label,
                                        icon = tabIcon,
                                        selected = activeTab == tab,
                                        onClick = { activeTab = tab }
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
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
