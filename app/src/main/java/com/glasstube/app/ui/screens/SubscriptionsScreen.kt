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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.data.local.SubscriptionEntity
import com.glasstube.app.ui.SubscriptionsUiState
import com.glasstube.app.ui.components.CompactVideoRow
import com.glasstube.app.ui.components.LoadingGlassSkeleton
import com.glasstube.app.ui.components.SubscribeRedButton
import com.glasstube.app.ui.components.VerifiedBadge
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.util.Formatters

/**
 * Channels (Subscriptions) screen matching the YouTube App Redesign Concept:
 * Header (< Channels + avatar), rounded outlined Search channel bar, vertical channel list
 * with solid red Subscribe / outlined Subscribed pills, plus recent uploads below.
 */
@Composable
fun SubscriptionsScreen(
    subscriptions: List<SubscriptionEntity>,
    feedState: SubscriptionsUiState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    userAvatarUrl: String = "",
    onBack: () -> Unit = {},
    onOpenAccount: () -> Unit = {},
    onRefresh: () -> Unit,
    onVideoClick: (String) -> Unit,
    onChannelClick: (String) -> Unit,
    onToggleSubscribe: (channelUrl: String, name: String, avatar: String, subs: Long) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier,
    onSaveToPlaylist: ((VideoItem) -> Unit)? = null
) {
    var searchChannelQuery by rememberSaveable { mutableStateOf("") }
    val filteredSubs = remember(subscriptions, searchChannelQuery) {
        val q = searchChannelQuery.trim()
        if (q.isEmpty()) subscriptions
        else subscriptions.filter { it.channelName.contains(q, ignoreCase = true) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MonochromeColors.Obsidian),
        contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding)
    ) {
        // Concept Header: <  Channels  [avatar]
        item(key = "subs_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MonochromeColors.PureLight
                    )
                }
                Text(
                    text = "Channels",
                    style = MaterialTheme.typography.titleLarge
                )
                Box(
                    modifier = Modifier
                        .padding(end = 8.dp)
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

        // Rounded outlined "Search channel" bar
        item(key = "search_channel_box") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MonochromeColors.Obsidian)
                    .border(1.dp, MonochromeColors.BorderHairline, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MonochromeColors.Silver,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchChannelQuery.isEmpty()) {
                        Text(
                            text = "Search channel",
                            style = MaterialTheme.typography.bodyLarge.copy(color = MonochromeColors.Silver)
                        )
                    }
                    BasicTextField(
                        value = searchChannelQuery,
                        onValueChange = { searchChannelQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MonochromeColors.PureLight),
                        cursorBrush = SolidColor(MonochromeColors.LiveAccent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchChannelQuery.isNotEmpty()) {
                    IconButton(onClick = { searchChannelQuery = "" }, modifier = Modifier.size(26.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = MonochromeColors.Silver,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (subscriptions.isEmpty()) {
            item(key = "empty_subs") {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) {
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
                                tint = MonochromeColors.LiveAccent,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No channels yet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Subscribe on any video or channel to see your creators and latest uploads here.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        } else {
            items(filteredSubs, key = { "sub_row_${it.channelUrl}" }) { channel ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onChannelClick(channel.channelUrl) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(MonochromeColors.Graphite),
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
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = channel.channelName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            VerifiedBadge(size = 13.dp)
                        }
                        val subText = if (channel.subscriberCount >= 0L) {
                            Formatters.formatCompactCount(channel.subscriberCount, "subscribers")
                        } else "Subscribed channel"
                        Text(
                            text = subText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MonochromeColors.Silver,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    SubscribeRedButton(
                        isSubscribed = true,
                        onClick = {
                            onToggleSubscribe(
                                channel.channelUrl,
                                channel.channelName,
                                channel.avatarUrl,
                                channel.subscriberCount
                            )
                        },
                        height = 34.dp
                    )
                }
            }

            item(key = "latest_uploads_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Latest Videos",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Refresh",
                        style = MaterialTheme.typography.labelLarge.copy(color = MonochromeColors.LiveAccent),
                        modifier = Modifier.clickable(onClick = onRefresh)
                    )
                }
            }

            if (feedState.isLoading && feedState.videos.isEmpty()) {
                items(3, key = { "sub_skeleton_$it" }) {
                    LoadingGlassSkeleton()
                }
            } else {
                items(feedState.videos, key = { it.url }) { video ->
                    CompactVideoRow(
                        video = video,
                        showChannelAvatar = true,
                        onClick = { onVideoClick(video.url) },
                        onMoreClick = onSaveToPlaylist?.let { cb -> { cb(video) } }
                    )
                }
            }
        }
    }
}
