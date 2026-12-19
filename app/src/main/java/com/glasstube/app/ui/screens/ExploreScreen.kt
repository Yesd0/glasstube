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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.shorts.ShortItem
import com.glasstube.app.ui.HomeFilterOptions
import com.glasstube.app.ui.HomeUiState
import com.glasstube.app.ui.components.ChannelResultCard
import com.glasstube.app.ui.components.LoadingGlassSkeleton
import com.glasstube.app.ui.components.PixcleTubeBrandLogo
import com.glasstube.app.ui.components.VideoFeedCard
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill

/**
 * Home Feed modeled A-to-Z after the YouTube App Redesign Concept:
 * 1) Classic header: Red play badge + bold PixcleTube wordmark | Search, Bell (red dot), Profile avatar
 * 2) Circular Shorts avatar strip: "Your shorts" (#242424 + red "+" badge) & creator avatars with green active dots
 * 3) Minimal category chips: rounded #282828 pill for active, borderless muted text for inactive
 * 4) Full-width notched 18dp video thumbnails with red bottom-right play triangle and zero divider clutter
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    shortsShelf: List<ShortItem> = emptyList(),
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onSelectFilter: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAccount: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenShortsTab: () -> Unit = {},
    userAvatarUrl: String = "",
    userInitial: String = "P",
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onVideoClick: (String) -> Unit,
    onShortClick: (ShortItem) -> Unit = {},
    onChannelClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    onSaveToPlaylist: ((VideoItem) -> Unit)? = null
) {
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 5
        }
    }

    LaunchedEffect(shouldLoadMore, state.videos.size, state.nextPage, state.isLoading, state.isLoadingMore) {
        if (shouldLoadMore && state.nextPage != null && !state.isLoading && !state.isLoadingMore) {
            onLoadMore()
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(MonochromeColors.Obsidian),
        contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding)
    ) {
        // 1) Concept Top Header Bar
        item(key = "home_concept_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixcleTubeBrandLogo(
                    iconSize = 26.dp,
                    modifier = Modifier.clickable(onClick = onRefresh)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onOpenSearch, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = MonochromeColors.PureLight,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                        IconButton(onClick = onOpenNotifications, modifier = Modifier.size(38.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Updates",
                                tint = MonochromeColors.PureLight,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 8.dp, end = 9.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MonochromeColors.LiveAccent)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MonochromeColors.Graphite)
                            .clickable(onClick = onOpenAccount),
                        contentAlignment = Alignment.Center
                    ) {
                        if (userAvatarUrl.isNotBlank()) {
                            AsyncImage(
                                model = userAvatarUrl,
                                contentDescription = "Account",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (userInitial.isNotBlank()) {
                            Text(
                                text = userInitial.take(1).uppercase(),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MonochromeColors.PureLight
                                )
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Account",
                                tint = MonochromeColors.PureLight,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2) Signature Circular Shorts Avatar Strip ("Your shorts" + green online-dot circles)
        item(key = "home_shorts_avatar_strip") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "your_shorts_circle") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(62.dp)
                            .clickable(onClick = onOpenShortsTab)
                    ) {
                        Box(modifier = Modifier.size(56.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(MonochromeColors.Graphite),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Your shorts",
                                    tint = MonochromeColors.PureLight,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(MonochromeColors.LiveAccent)
                                    .border(2.dp, MonochromeColors.Obsidian, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Shorts",
                            style = MaterialTheme.typography.labelSmall.copy(color = MonochromeColors.PureLight),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                items(shortsShelf.take(12), key = { "short_circle_${it.videoId}" }) { shortItem ->
                    val shortAvatar = shortItem.channelAvatarUrl.ifBlank { shortItem.thumbnailUrl }
                    val label = shortItem.channelName.substringBefore(' ').ifBlank { "Creator" }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(62.dp)
                            .clickable { onShortClick(shortItem) }
                    ) {
                        Box(modifier = Modifier.size(56.dp)) {
                            AsyncImage(
                                model = shortAvatar,
                                contentDescription = shortItem.channelName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(MonochromeColors.Graphite)
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(MonochromeColors.OnlineGreen)
                                    .border(1.8.dp, MonochromeColors.Obsidian, CircleShape)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(color = MonochromeColors.PureLight),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3) Minimal Filter Chips (rounded #282828 active pill, borderless muted text for inactive)
        item(key = "home_quick_filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeFilterOptions.forEach { option ->
                    val selected = state.activeFilterKey == option.key
                    val label = if (option.key == "for_you") "All" else option.label
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) MonochromeColors.Smoke else Color.Transparent)
                            .clickable { onSelectFilter(option.key) }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (selected) MonochromeColors.PureLight else MonochromeColors.Silver,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        when {
            state.activeFilterKey == "for_you" && state.isColdStart -> {
                item(key = "home_cold_start") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MonochromeColors.LiveAccent,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Discover videos you love",
                                    style = MaterialTheme.typography.headlineSmall,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Search or watch a few videos to train your personal feed, or jump straight into Trending.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(18.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(MonochromeColors.LiveAccent)
                                            .clickable(onClick = onOpenSearch)
                                            .padding(horizontal = 20.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = "Search",
                                            style = MaterialTheme.typography.labelLarge.copy(color = Color.White)
                                        )
                                    }
                                    MonochromeGlassPill(
                                        label = "Trending",
                                        icon = Icons.Rounded.Whatshot,
                                        selected = true,
                                        onClick = { onSelectFilter("trending") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            state.isLoading && state.videos.isEmpty() -> {
                items(4, key = { "home_skeleton_$it" }) {
                    LoadingGlassSkeleton()
                }
            }

            state.errorMessage != null && state.videos.isEmpty() -> {
                item(key = "home_error") {
                    Box(modifier = Modifier.padding(20.dp)) {
                        FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Could not load feed",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = state.errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(MonochromeColors.LiveAccent)
                                        .clickable(onClick = onRefresh)
                                        .padding(horizontal = 20.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Retry",
                                            style = MaterialTheme.typography.labelLarge.copy(color = Color.White)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                if (state.channels.isNotEmpty()) {
                    items(state.channels, key = { "home_channel_${it.url}" }) { channel ->
                        ChannelResultCard(
                            channel = channel,
                            onClick = { onChannelClick(channel.url) }
                        )
                    }
                }

                items(state.videos, key = { "${state.activeFilterKey}_${it.url}" }) { video ->
                    VideoFeedCard(
                        video = video,
                        onClick = { onVideoClick(video.url) },
                        onChannelClick = { onChannelClick(video.channelUrl) },
                        onSaveToPlaylist = onSaveToPlaylist?.let { cb -> { cb(video) } }
                    )
                }

                if (state.isLoadingMore) {
                    item(key = "home_loading_more") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MonochromeColors.LiveAccent)
                        }
                    }
                }
            }
        }
    }
}
