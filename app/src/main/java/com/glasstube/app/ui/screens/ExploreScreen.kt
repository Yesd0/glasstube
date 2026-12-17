package com.glasstube.app.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.shorts.ShortItem
import com.glasstube.app.ui.HomeFilterOptions
import com.glasstube.app.ui.HomeUiState
import com.glasstube.app.ui.components.ChannelResultCard
import com.glasstube.app.ui.components.LoadingGlassSkeleton
import com.glasstube.app.ui.components.ShortThumbnailCard
import com.glasstube.app.ui.components.VideoFeedCard
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill

@Composable
fun HomeScreen(
    state: HomeUiState,
    shortsShelf: List<ShortItem> = emptyList(),
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onSelectFilter: (String) -> Unit,
    onOpenSearch: () -> Unit,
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
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding)
    ) {
        item(key = "home_quick_filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeFilterOptions.forEach { option ->
                    val pillIcon = when (option.key) {
                        "trending" -> Icons.Rounded.Whatshot
                        "live" -> Icons.Rounded.Sensors
                        else -> null
                    }
                    MonochromeGlassPill(
                        label = option.label,
                        icon = pillIcon,
                        selected = state.activeFilterKey == option.key,
                        onClick = { onSelectFilter(option.key) }
                    )
                }
            }
            HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
        }

        when {
            state.activeFilterKey == "for_you" && state.isColdStart -> {
                item(key = "home_cold_start") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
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
                                    text = "Search to personalize For You",
                                    style = MaterialTheme.typography.headlineSmall,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Search or watch videos to personalize For You, or tap Trending and quick filters above.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MonochromeGlassPill(
                                        label = "Search",
                                        icon = Icons.Rounded.Search,
                                        selected = true,
                                        onClick = onOpenSearch
                                    )
                                    MonochromeGlassPill(
                                        label = "Trending",
                                        icon = Icons.Rounded.Whatshot,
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
                                MonochromeGlassPill(
                                    label = "Retry",
                                    icon = Icons.Rounded.Refresh,
                                    selected = true,
                                    onClick = onRefresh
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                if (state.activeFilterKey == "for_you") {
                    item(key = "home_rec_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "For You",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = MonochromeColors.PureLight
                                )
                            )
                            MonochromeGlassPill(
                                label = "Refresh",
                                icon = Icons.Rounded.Refresh,
                                onClick = onRefresh
                            )
                        }
                    }
                }

                if (state.channels.isNotEmpty()) {
                    items(state.channels, key = { "home_channel_${it.url}" }) { channel ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            ChannelResultCard(
                                channel = channel,
                                onClick = { onChannelClick(channel.url) }
                            )
                        }
                    }
                }

                val topVideos = state.videos.take(2)
                val restVideos = if (state.videos.size > 2) state.videos.drop(2) else emptyList()

                items(topVideos, key = { "${state.activeFilterKey}_${it.url}" }) { video ->
                    VideoFeedCard(
                        video = video,
                        onClick = { onVideoClick(video.url) },
                        onChannelClick = { onChannelClick(video.channelUrl) },
                        onSaveToPlaylist = onSaveToPlaylist?.let { cb -> { cb(video) } }
                    )
                }

                if (shortsShelf.isNotEmpty()) {
                    item(key = "home_shorts_shelf") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircle,
                                    contentDescription = null,
                                    tint = MonochromeColors.PureLight,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Shorts",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(shortsShelf.take(12), key = { "home_short_${it.videoId}" }) { shortItem ->
                                    ShortThumbnailCard(
                                        short = shortItem,
                                        onClick = { onShortClick(shortItem) }
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                        }
                    }
                }

                items(restVideos, key = { "${state.activeFilterKey}_${it.url}" }) { video ->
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
                            CircularProgressIndicator(color = MonochromeColors.PureLight)
                        }
                    }
                }
            }
        }
    }
}
