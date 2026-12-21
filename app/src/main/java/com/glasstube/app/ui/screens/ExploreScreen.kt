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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.shorts.ShortItem
import com.glasstube.app.ui.HomeFilterOptions
import com.glasstube.app.ui.HomeUiState
import com.glasstube.app.ui.components.ChannelResultCard
import com.glasstube.app.ui.components.LoadingGlassSkeleton
import com.glasstube.app.ui.components.PixcleTubeBrandLogo
import com.glasstube.app.ui.components.ShortThumbnailCard
import com.glasstube.app.ui.components.VideoFeedCard
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.GlassActionBox
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill
import dev.chrisbanes.haze.HazeState

/**
 * Home Page directly following the user's paper blueprint:
 * - Header: Left = App Name with logo pill ("PixcleTube"), Right = Search + Settings BOTH
 * - Feed filters pill row directly underneath
 * - Large clean rounded video cards (Thumbnail, channel logo, title, "Channel  ▷ 2.3M  4 days ago")
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    shortsShelf: List<ShortItem> = emptyList(),
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onSelectFilter: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit = {},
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
    hazeState: HazeState? = null,
    likedVideoUrls: Set<String> = emptySet(),
    onLikeVideo: ((String) -> Unit)? = null,
    onCommentVideo: ((String) -> Unit)? = null,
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
        // Blueprint Home Header: [Logo + App Name]  ......  [ Rounded Glass Box: Search | Settings ]
        item(key = "home_blueprint_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixcleTubeBrandLogo(
                    iconSize = 24.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onRefresh)
                        .padding(horizontal = 2.dp, vertical = 4.dp)
                )

                GlassActionBox(
                    hazeState = hazeState,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.height(40.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onOpenSearch, modifier = Modifier.size(42.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = MonochromeColors.PureLight,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(0.8.dp)
                                .height(18.dp)
                                .background(Color(0x28FFFFFF))
                        )
                        IconButton(onClick = onOpenSettings, modifier = Modifier.size(42.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings",
                                tint = MonochromeColors.PureLight,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Blueprint Feed Filters Row
        item(key = "home_feed_filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeFilterOptions.forEach { option ->
                    val selected = state.activeFilterKey == option.key
                    val label = if (option.key == "for_you") "All" else option.label
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) MonochromeColors.PureLight else MonochromeColors.Smoke)
                            .clickable { onSelectFilter(option.key) }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (selected) MonochromeColors.Obsidian else MonochromeColors.PureLight,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        when {
            state.activeFilterKey == "for_you" && state.isColdStart -> {
                item(key = "home_cold_start") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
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
                                    tint = MonochromeColors.PureLight,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Search to personalize your feed",
                                    style = MaterialTheme.typography.headlineSmall,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Watch or search videos to tailor Home, or tap Trending above.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(MonochromeColors.SoftIcePill)
                                            .clickable(onClick = onOpenSearch)
                                            .padding(horizontal = 20.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = "Search",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = MonochromeColors.Obsidian
                                            )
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
                    Box(modifier = Modifier.padding(16.dp)) {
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
                                        .background(MonochromeColors.SoftIcePill)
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
                                            tint = MonochromeColors.Obsidian,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Retry",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = MonochromeColors.Obsidian
                                            )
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

                val firstChunk = state.videos.take(2)
                val restChunk = if (state.videos.size > 2) state.videos.drop(2) else emptyList()

                items(firstChunk, key = { "${state.activeFilterKey}_${it.url}" }) { video ->
                    VideoFeedCard(
                        video = video,
                        isLiked = video.url in likedVideoUrls,
                        onClick = { onVideoClick(video.url) },
                        onChannelClick = { onChannelClick(video.channelUrl) },
                        onLikeClick = onLikeVideo?.let { cb -> { cb(video.url) } },
                        onCommentClick = onCommentVideo?.let { cb -> { cb(video.url) } },
                        onSaveToPlaylist = onSaveToPlaylist?.let { cb -> { cb(video) } }
                    )
                }

                if (shortsShelf.isNotEmpty()) {
                    item(key = "home_shorts_shelf") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Shorts",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "See all",
                                    style = MaterialTheme.typography.labelMedium.copy(color = MonochromeColors.Silver),
                                    modifier = Modifier.clickable(onClick = onOpenShortsTab)
                                )
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(shortsShelf.take(12), key = { "home_short_${it.videoId}" }) { shortItem ->
                                    ShortThumbnailCard(
                                        short = shortItem,
                                        onClick = { onShortClick(shortItem) }
                                    )
                                }
                            }
                        }
                    }
                }

                items(restChunk, key = { "${state.activeFilterKey}_${it.url}" }) { video ->
                    VideoFeedCard(
                        video = video,
                        isLiked = video.url in likedVideoUrls,
                        onClick = { onVideoClick(video.url) },
                        onChannelClick = { onChannelClick(video.channelUrl) },
                        onLikeClick = onLikeVideo?.let { cb -> { cb(video.url) } },
                        onCommentClick = onCommentVideo?.let { cb -> { cb(video.url) } },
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
                            CircularProgressIndicator(color = MonochromeColors.PureLight)
                        }
                    }
                }
            }
        }
    }
}
