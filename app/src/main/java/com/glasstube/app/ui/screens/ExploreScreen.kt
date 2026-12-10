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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.ui.HomeFilterOptions
import com.glasstube.app.ui.HomeUiState
import com.glasstube.app.ui.components.ChannelResultCard
import com.glasstube.app.ui.components.LoadingGlassSkeleton
import com.glasstube.app.ui.components.VideoFeedCard
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill
import com.glasstube.app.util.Formatters

@Composable
fun HomeScreen(
    state: HomeUiState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onSelectFilter: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onVideoClick: (String) -> Unit,
    onShortClick: (VideoItem) -> Unit,
    onViewAllShorts: () -> Unit,
    onChannelClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSaveToPlaylist: ((VideoItem) -> Unit)? = null
) {
    val listState = rememberLazyListState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 3
        }
    }

    LaunchedEffect(shouldLoadMore, state.nextPage) {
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
                    MonochromeGlassPill(
                        label = option.label,
                        icon = if (option.key == "trending") Icons.Rounded.Whatshot else null,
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

                if (state.homeShorts.isNotEmpty()) {
                    item(key = "home_shorts_cold") {
                        HomeShortsShelf(
                            shorts = state.homeShorts,
                            onShortClick = onShortClick,
                            onViewAllShorts = onViewAllShorts
                        )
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
                                text = "Recommended for you",
                                style = MaterialTheme.typography.labelMedium.copy(color = MonochromeColors.Silver)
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

                val leadVideos = state.videos.take(2)
                val restVideos = state.videos.drop(2)

                items(leadVideos, key = { "${state.activeFilterKey}_lead_${it.url}" }) { video ->
                    VideoFeedCard(
                        video = video,
                        onClick = { onVideoClick(video.url) },
                        onChannelClick = { onChannelClick(video.channelUrl) },
                        onSaveToPlaylist = onSaveToPlaylist?.let { cb -> { cb(video) } }
                    )
                }

                if (state.homeShorts.isNotEmpty()) {
                    item(key = "home_shorts_shelf") {
                        HomeShortsShelf(
                            shorts = state.homeShorts,
                            onShortClick = onShortClick,
                            onViewAllShorts = onViewAllShorts
                        )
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

@Composable
private fun HomeShortsShelf(
    shorts: List<VideoItem>,
    onShortClick: (VideoItem) -> Unit,
    onViewAllShorts: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = MonochromeColors.PureLight,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Shorts",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }
            MonochromeGlassPill(
                label = "Watch Shorts",
                onClick = onViewAllShorts
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(shorts.take(12), key = { "home_short_${it.url}" }) { item ->
                Box(
                    modifier = Modifier
                        .width(146.dp)
                        .aspectRatio(9f / 16f)
                        .background(MonochromeColors.Graphite)
                        .border(0.8.dp, MonochromeColors.SpecularDim)
                        .clickable { onShortClick(item) }
                ) {
                    AsyncImage(
                        model = item.thumbnailUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(90.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color(0xD9000000))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val views = Formatters.formatCompactCount(item.viewCount, "views")
                        if (views.isNotBlank()) {
                            Text(
                                text = views,
                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFD0D0D8))
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
    }
}
