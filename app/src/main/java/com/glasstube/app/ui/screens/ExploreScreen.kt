package com.glasstube.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glasstube.app.ui.HomeUiState
import com.glasstube.app.ui.components.LoadingGlassSkeleton
import com.glasstube.app.ui.components.VideoFeedCard
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill

@Composable
fun HomeScreen(
    state: HomeUiState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onOpenSearch: () -> Unit,
    onRefresh: () -> Unit,
    onVideoClick: (String) -> Unit,
    onChannelClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        state.isColdStart -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(
                        top = topContentPadding,
                        bottom = bottomContentPadding,
                        start = 24.dp,
                        end = 24.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MonochromeColors.PureLight,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Try searching to get started",
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Start watching videos or searching topics you like — your Home feed will build personalized recommendations automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        MonochromeGlassPill(
                            label = "Search Videos",
                            icon = Icons.Rounded.Search,
                            selected = true,
                            onClick = onOpenSearch
                        )
                    }
                }
            }
        }

        state.isLoading && state.videos.isEmpty() -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding)
            ) {
                items(4, key = { "home_skeleton_$it" }) {
                    LoadingGlassSkeleton()
                }
            }
        }

        state.errorMessage != null && state.videos.isEmpty() -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(
                        top = topContentPadding,
                        bottom = bottomContentPadding,
                        start = 20.dp,
                        end = 20.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Could not load recommendations",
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

        else -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding)
            ) {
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

                items(state.videos, key = { it.url }) { video ->
                    VideoFeedCard(
                        video = video,
                        onClick = { onVideoClick(video.url) },
                        onChannelClick = { onChannelClick(video.channelUrl) }
                    )
                }
            }
        }
    }
}
