package com.glasstube.app.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.extractor.ChannelAvatarCache
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.data.local.SubscriptionEntity
import com.glasstube.app.shorts.ShortItem
import com.glasstube.app.ui.HomeFilterOptions
import com.glasstube.app.ui.HomeUiState
import com.glasstube.app.ui.SubscriptionsUiState
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.util.Formatters

@Composable
fun TvHomeScreen(
    homeState: HomeUiState,
    shortsItems: List<ShortItem>,
    initialFocusRequester: FocusRequester,
    onSelectFilter: (String) -> Unit,
    onRefreshHome: () -> Unit,
    onLoadMore: () -> Unit,
    onPlayVideo: (String) -> Unit,
    onOpenShort: (ShortItem) -> Unit,
    onOpenChannel: (String) -> Unit,
    onSaveToPlaylist: (VideoItem) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 28.dp, end = 36.dp, top = 22.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Filter Chip Rail (For You, Trending, Live, Music, Gaming...) + Refresh
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(HomeFilterOptions, key = { it.key }) { filter ->
                    val mod = if (filter.key == HomeFilterOptions.first().key) {
                        Modifier.focusRequester(initialFocusRequester)
                    } else {
                        Modifier
                    }
                    TvPillButton(
                        label = filter.label,
                        selected = homeState.activeFilterKey == filter.key,
                        onClick = { onSelectFilter(filter.key) },
                        modifier = mod
                    )
                }
                item {
                    TvPillButton(
                        label = "Refresh",
                        icon = Icons.Rounded.Refresh,
                        onClick = onRefreshHome
                    )
                }
            }
        }

        if (homeState.isLoading && homeState.videos.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = MonochromeColors.PureLight)
                        Text("Loading YouTube TV feed...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } else if (homeState.isColdStart && homeState.videos.isEmpty()) {
            item {
                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Welcome to PixcleTube TV",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MonochromeColors.PureLight
                            )
                        )
                        Text(
                            text = "Start by searching your favorite creators, exploring Trending, or signing into your YouTube account from the left rail.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MonochromeColors.Silver
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TvPillButton(
                                label = "Browse Trending",
                                icon = Icons.Rounded.TrendingUp,
                                selected = true,
                                onClick = { onSelectFilter("trending") }
                            )
                            TvPillButton(
                                label = "Search Videos",
                                icon = Icons.Rounded.Search,
                                onClick = onOpenSearch
                            )
                        }
                    }
                }
            }
        } else if (homeState.videos.isNotEmpty()) {
            val hero = homeState.videos.first()
            // Hero Widescreen Spotlight (YouTube TV Home Spotlight)
            item {
                TvHeroVideoBanner(
                    video = hero,
                    onWatchNow = { onPlayVideo(hero.url) },
                    onSave = { onSaveToPlaylist(hero) },
                    onOpenChannel = {
                        if (hero.channelUrl.isNotBlank()) onOpenChannel(hero.channelUrl)
                    }
                )
            }

            // First Horizontal Row
            val firstRow = homeState.videos.drop(1).take(10)
            if (firstRow.isNotEmpty()) {
                item {
                    val heading = when (homeState.activeFilterKey) {
                        "for_you" -> "Recommended For You"
                        "trending" -> "Trending On TV"
                        "live" -> "Live Broadcasts"
                        else -> HomeFilterOptions.firstOrNull { it.key == homeState.activeFilterKey }?.label
                            ?: "Up Next"
                    }
                    Text(
                        text = heading,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MonochromeColors.PureLight
                        ),
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(firstRow, key = { it.url }) { video ->
                            TvVideoCard(video = video, onClick = { onPlayVideo(video.url) })
                        }
                    }
                }
            }

            // Shorts Row on TV Home
            if (shortsItems.isNotEmpty()) {
                item {
                    Text(
                        text = "Shorts",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MonochromeColors.PureLight
                        ),
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(shortsItems.take(14), key = { it.videoId }) { short ->
                            TvShortCard(short = short, onClick = { onOpenShort(short) })
                        }
                    }
                }
            }

            // Remaining shelves in 8-item rows + Load More card
            val tailChunks = homeState.videos.drop(11).chunked(8)
            tailChunks.forEachIndexed { chunkIdx, chunk ->
                item {
                    Text(
                        text = if (chunkIdx == 0) "More Videos" else "Keep Exploring",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MonochromeColors.PureLight
                        ),
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(chunk, key = { it.url }) { video ->
                            TvVideoCard(video = video, onClick = { onPlayVideo(video.url) })
                        }
                        if (chunkIdx == tailChunks.lastIndex && !homeState.isLoadingMore) {
                            item {
                                TvCardContainer(
                                    onClick = onLoadMore,
                                    modifier = Modifier
                                        .width(180.dp)
                                        .height(216.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Load More",
                                            tint = MonochromeColors.PureLight,
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Load More",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                color = MonochromeColors.PureLight,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (tailChunks.isEmpty()) {
                item {
                    TvPillButton(
                        label = if (homeState.isLoadingMore) "Loading more..." else "Load More Videos",
                        icon = Icons.Rounded.Add,
                        onClick = onLoadMore
                    )
                }
            }
        }

        if (!homeState.errorMessage.isNullOrBlank()) {
            item {
                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = homeState.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TvPillButton(
                            label = "Retry",
                            icon = Icons.Rounded.Refresh,
                            onClick = onRefreshHome
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvHeroVideoBanner(
    video: VideoItem,
    onWatchNow: () -> Unit,
    onSave: () -> Unit,
    onOpenChannel: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF0A0A0D))
            .border(1.dp, MonochromeColors.SpecularMid, RoundedCornerShape(22.dp))
    ) {
        AsyncImage(
            model = video.thumbnailUrl,
            contentDescription = video.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.35f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xF0050508),
                            Color(0xD608080B),
                            Color(0x55000000)
                        )
                    )
                )
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (video.isLive) "LIVE NOW" else "FEATURED",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = MonochromeColors.Silver,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = MonochromeColors.PureLight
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
                    style = MaterialTheme.typography.bodyMedium,
                    color = MonochromeColors.Silver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvPillButton(
                        label = "Watch Now",
                        icon = Icons.Rounded.PlayArrow,
                        selected = true,
                        onClick = onWatchNow
                    )
                    TvPillButton(
                        label = "Save",
                        icon = Icons.Rounded.PlaylistAdd,
                        onClick = onSave
                    )
                    if (video.channelUrl.isNotBlank()) {
                        TvPillButton(
                            label = "Channel",
                            onClick = onOpenChannel
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .width(340.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, MonochromeColors.SpecularBright, RoundedCornerShape(14.dp))
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun TvSubscriptionsScreen(
    subscriptions: List<SubscriptionEntity>,
    feedState: SubscriptionsUiState,
    onRefresh: () -> Unit,
    onPlayVideo: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 28.dp, end = 36.dp, top = 22.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Subscriptions",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${subscriptions.size} channels",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                TvPillButton(
                    label = if (feedState.isLoading) "Refreshing..." else "Refresh Feed",
                    icon = Icons.Rounded.Refresh,
                    onClick = onRefresh
                )
            }
        }

        if (subscriptions.isEmpty()) {
            item {
                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("No subscriptions yet", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Subscribe to creators or sign into your YouTube account to sync all your channels automatically.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        } else {
            item {
                Text(
                    text = "Channels",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(subscriptions, key = { it.channelUrl }) { sub ->
                        val avatar by produceState(
                            initialValue = sub.avatarUrl.ifBlank { ChannelAvatarCache.get(sub.channelUrl) },
                            key1 = sub.channelUrl
                        ) {
                            if (value.isBlank()) {
                                value = ChannelAvatarCache.resolve(sub.channelUrl)
                            }
                        }
                        TvCardContainer(
                            onClick = { onOpenChannel(sub.channelUrl) },
                            padding = PaddingValues(14.dp),
                            modifier = Modifier.width(142.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(CircleShape)
                                        .background(MonochromeColors.Smoke)
                                        .border(1.dp, MonochromeColors.SpecularBright, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (avatar.isNotBlank()) {
                                        AsyncImage(
                                            model = avatar,
                                            contentDescription = sub.channelName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            text = sub.channelName.firstOrNull()?.uppercaseChar()?.toString() ?: "C",
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                    }
                                }
                                Text(
                                    text = sub.channelName,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (feedState.isLoading && feedState.videos.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MonochromeColors.PureLight)
                    }
                }
            } else {
                val chunks = feedState.videos.chunked(8)
                items(chunks) { rowVideos ->
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(rowVideos, key = { it.url }) { video ->
                            TvVideoCard(video = video, onClick = { onPlayVideo(video.url) })
                        }
                    }
                }
            }
        }
    }
}
