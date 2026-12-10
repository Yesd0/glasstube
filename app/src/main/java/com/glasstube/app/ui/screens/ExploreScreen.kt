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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glasstube.app.ui.ExploreUiState
import com.glasstube.app.ui.components.ChannelResultCard
import com.glasstube.app.ui.components.LoadingGlassSkeleton
import com.glasstube.app.ui.components.VideoFeedCard
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill

private val ExploreTopics = listOf(
    "Trending" to "",
    "Music" to "ambient electronic live session",
    "Coding" to "android kotlin architecture talk",
    "Science" to "astronomy physics documentary",
    "Cinema" to "cinematography film essay",
    "Tech" to "hardware engineering teardown"
)

@Composable
fun ExploreScreen(
    state: ExploreUiState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onTopicSelected: (String) -> Unit,
    onVideoClick: (String) -> Unit,
    onChannelClick: (String) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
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
        contentPadding = PaddingValues(
            top = topContentPadding,
            bottom = bottomContentPadding,
            start = 16.dp,
            end = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "topics") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExploreTopics.forEach { (label, query) ->
                    val isSelected = if (query.isEmpty()) {
                        state.activeQuery == null
                    } else {
                        state.activeQuery == query
                    }
                    MonochromeGlassPill(
                        label = label,
                        selected = isSelected,
                        onClick = { onTopicSelected(query) }
                    )
                }
            }
        }

        if (state.isLoading) {
            items(4, key = { "skeleton_$it" }) {
                LoadingGlassSkeleton()
            }
        } else if (state.errorMessage != null && state.videos.isEmpty()) {
            item(key = "error") {
                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Stream Feed Unavailable",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        MonochromeGlassPill(
                            label = "Retry",
                            icon = Icons.Rounded.Refresh,
                            selected = true,
                            onClick = onRetry
                        )
                    }
                }
            }
        } else {
            if (state.channels.isNotEmpty()) {
                items(state.channels, key = { "channel_${it.url}" }) { channel ->
                    ChannelResultCard(
                        channel = channel,
                        onClick = { onChannelClick(channel.url) }
                    )
                }
            }

            items(state.videos, key = { it.url }) { video ->
                VideoFeedCard(
                    video = video,
                    onClick = { onVideoClick(video.url) },
                    onChannelClick = { onChannelClick(video.channelUrl) }
                )
            }

            if (state.isLoadingMore) {
                item(key = "loading_more") {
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
    }
}
