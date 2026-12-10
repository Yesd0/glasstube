package com.glasstube.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.local.SubscriptionEntity
import com.glasstube.app.ui.SubscriptionsUiState
import com.glasstube.app.ui.components.LoadingGlassSkeleton
import com.glasstube.app.ui.components.VideoFeedCard
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill

@Composable
fun SubscriptionsScreen(
    subscriptions: List<SubscriptionEntity>,
    feedState: SubscriptionsUiState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onRefresh: () -> Unit,
    onVideoClick: (String) -> Unit,
    onChannelClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSaveToPlaylist: ((com.glasstube.app.data.extractor.VideoItem) -> Unit)? = null
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = topContentPadding,
            bottom = bottomContentPadding
        )
    ) {
        item(key = "subs_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Subscriptions",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${subscriptions.size} channels stored locally",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (subscriptions.isNotEmpty()) {
                    MonochromeGlassPill(
                        label = "Refresh",
                        icon = Icons.Rounded.Refresh,
                        onClick = onRefresh
                    )
                }
            }
        }

        if (subscriptions.isEmpty()) {
            item(key = "empty_subs") {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Subscriptions,
                                contentDescription = null,
                                tint = MonochromeColors.Silver,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No subscriptions yet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Open any video or channel and tap Subscribe. Your feed updates locally without signing into Google.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        } else {
            item(key = "channel_strip") {
                Column {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(subscriptions, key = { it.channelUrl }) { channel ->
                            Column(
                                modifier = Modifier
                                    .width(68.dp)
                                    .clickable { onChannelClick(channel.channelUrl) },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(MonochromeColors.Smoke)
                                        .border(1.dp, MonochromeColors.SpecularBright, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (channel.avatarUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = channel.avatarUrl,
                                            contentDescription = channel.channelName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = MonochromeColors.Silver
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = channel.channelName,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                }
            }

            if (feedState.isLoading && feedState.videos.isEmpty()) {
                items(3, key = { "sub_skeleton_$it" }) {
                    LoadingGlassSkeleton()
                }
            } else {
                items(feedState.videos, key = { it.url }) { video ->
                    VideoFeedCard(
                        video = video,
                        onClick = { onVideoClick(video.url) },
                        onChannelClick = { onChannelClick(video.channelUrl) },
                        onSaveToPlaylist = onSaveToPlaylist?.let { cb -> { cb(video) } }
                    )
                }
            }
        }
    }
}
