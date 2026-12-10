package com.glasstube.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glasstube.app.ui.ChannelUiState
import com.glasstube.app.ui.components.CompactVideoRow
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill
import com.glasstube.app.util.Formatters

private val ChannelMonochrome = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToSaturation(0.15f) }
)

@Composable
fun ChannelSheet(
    state: ChannelUiState,
    isSubscribed: Boolean,
    onToggleSubscribe: (channelUrl: String, name: String, avatar: String, subs: Long) -> Unit,
    onVideoClick: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                    text = state.details?.name ?: "Channel",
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
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "channel_banner") {
                            FrostedGlassCard(shape = RoundedCornerShape(24.dp)) {
                                Column {
                                    if (channel.bannerUrl.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(110.dp)
                                        ) {
                                            AsyncImage(
                                                model = channel.bannerUrl,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                colorFilter = ChannelMonochrome,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(Color.Transparent, Color(0xAA000000))
                                                        )
                                                    )
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncImage(
                                            model = channel.avatarUrl,
                                            contentDescription = channel.name,
                                            contentScale = ContentScale.Crop,
                                            colorFilter = ChannelMonochrome,
                                            modifier = Modifier
                                                .size(58.dp)
                                                .clip(CircleShape)
                                                .background(MonochromeColors.Smoke)
                                                .border(1.dp, MonochromeColors.SpecularBright, CircleShape)
                                        )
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
                                            }
                                        }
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

                        items(channel.videos, key = { it.url }) { video ->
                            CompactVideoRow(
                                video = video,
                                onClick = {
                                    onClose()
                                    onVideoClick(video.url)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
