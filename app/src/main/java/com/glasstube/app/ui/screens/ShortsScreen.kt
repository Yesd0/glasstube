package com.glasstube.app.ui.screens

import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.glasstube.app.data.extractor.AudioStreamOption
import com.glasstube.app.data.extractor.VideoDetails
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.data.extractor.VideoStreamOption
import com.glasstube.app.data.local.SubscriptionEntity
import com.glasstube.app.player.StreamMediaSourceFactory
import com.glasstube.app.ui.ShortsUiState
import com.glasstube.app.ui.theme.ClearGlassCircleButton
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill
import com.glasstube.app.util.Formatters
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun ShortsScreen(
    state: ShortsUiState,
    subscriptions: List<SubscriptionEntity>,
    isActive: Boolean,
    bottomContentPadding: Dp,
    onResolveDetails: suspend (String) -> VideoDetails,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenInFullPlayer: (String) -> Unit,
    onDownload: (VideoDetails, VideoStreamOption?, AudioStreamOption?) -> Unit,
    onChannelClick: (String) -> Unit,
    onToggleSubscribe: (String, String, String, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val detailsCache = remember { mutableStateMapOf<String, VideoDetails>() }
    val errorUrls = remember { mutableStateMapOf<String, String>() }

    var isMuted by remember { mutableStateOf(false) }
    var userPaused by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var hasFirstFrame by remember { mutableStateOf(false) }
    var showTapHud by remember { mutableStateOf(false) }
    var isAppForeground by remember { mutableStateOf(true) }

    val exoPlayer = remember(context) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(6_000, 20_000, 450, 900)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(StreamMediaSourceFactory(context))
            .setLoadControl(loadControl)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
            }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> isAppForeground = false
                Lifecycle.Event.ON_RESUME -> isAppForeground = true
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.release()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    hasFirstFrame = true
                }
            }

            override fun onRenderedFirstFrame() {
                hasFirstFrame = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(isActive, isAppForeground, userPaused) {
        exoPlayer.playWhenReady = isActive && isAppForeground && !userPaused
    }

    LaunchedEffect(showTapHud) {
        if (showTapHud) {
            delay(850L)
            showTapHud = false
        }
    }

    when {
        state.isLoading && state.items.isEmpty() -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MonochromeColors.PureLight)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Loading Shorts...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        state.errorMessage != null && state.items.isEmpty() -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Shorts Unavailable", style = MaterialTheme.typography.titleMedium)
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

        state.items.isNotEmpty() -> {
            val pagerState = rememberPagerState(pageCount = { state.items.size })
            val currentItem = state.items.getOrNull(pagerState.currentPage)

            LaunchedEffect(pagerState.currentPage, state.items.size) {
                if (pagerState.currentPage >= state.items.size - 2 && state.nextPage != null && !state.isLoadingMore) {
                    onLoadMore()
                }
            }

            LaunchedEffect(currentItem?.url, isActive) {
                val item = currentItem ?: return@LaunchedEffect
                userPaused = false
                hasFirstFrame = false
                isBuffering = true

                val details = detailsCache[item.url] ?: runCatching {
                    onResolveDetails(item.url)
                }.onSuccess { resolved ->
                    detailsCache[item.url] = resolved
                }.onFailure { err ->
                    errorUrls[item.url] = err.localizedMessage ?: "Failed to load Short"
                }.getOrNull()

                if (details != null && isActive) {
                    val mediaItem = buildShortMediaItem(details)
                    exoPlayer.setMediaItem(mediaItem)
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = isAppForeground && !userPaused
                } else {
                    isBuffering = false
                }

                // Warm the next Short stream details cleanly in the background.
                val nextItem = state.items.getOrNull(pagerState.currentPage + 1)
                if (nextItem != null && nextItem.url !in detailsCache) {
                    runCatching { onResolveDetails(nextItem.url) }.onSuccess {
                        detailsCache[nextItem.url] = it
                    }
                }
            }

            VerticalPager(
                state = pagerState,
                modifier = modifier.fillMaxSize(),
                key = { idx -> state.items.getOrNull(idx)?.url ?: idx }
            ) { pageIndex ->
                val shortItem = state.items[pageIndex]
                val isCurrentPage = pageIndex == pagerState.currentPage
                val details = detailsCache[shortItem.url]
                val channelUrl = details?.channelUrl?.ifBlank { shortItem.channelUrl } ?: shortItem.channelUrl
                val channelName = details?.channelName?.ifBlank { shortItem.channelName } ?: shortItem.channelName
                val avatarUrl = details?.channelAvatarUrl?.ifBlank { shortItem.channelAvatarUrl }
                    ?: shortItem.channelAvatarUrl
                val isSubscribed = subscriptions.any { it.channelUrl == channelUrl }

                ShortVideoPage(
                    item = shortItem,
                    details = details,
                    exoPlayer = if (isCurrentPage) exoPlayer else null,
                    isCurrentPage = isCurrentPage,
                    hasFirstFrame = isCurrentPage && hasFirstFrame,
                    isBuffering = isCurrentPage && isBuffering,
                    isPaused = isCurrentPage && userPaused,
                    isMuted = isMuted,
                    showTapHud = isCurrentPage && showTapHud,
                    errorMessage = errorUrls[shortItem.url],
                    isSubscribed = isSubscribed,
                    channelName = channelName,
                    channelUrl = channelUrl,
                    avatarUrl = avatarUrl,
                    bottomContentPadding = bottomContentPadding,
                    onTogglePlayPause = {
                        if (isCurrentPage) {
                            userPaused = !userPaused
                            showTapHud = true
                        }
                    },
                    onToggleMute = { isMuted = !isMuted },
                    onDownload = {
                        val d = details ?: return@ShortVideoPage
                        val q = pickShortVideoQuality(d.videoStreams)
                        onDownload(d, q, d.audioStreams.firstOrNull())
                    },
                    onOpenFullPlayer = { onOpenInFullPlayer(shortItem.url) },
                    onChannelClick = { if (channelUrl.isNotBlank()) onChannelClick(channelUrl) },
                    onToggleSubscribe = {
                        if (channelUrl.isNotBlank()) {
                            onToggleSubscribe(
                                channelUrl,
                                channelName,
                                avatarUrl,
                                details?.subscriberCount ?: -1L
                            )
                        }
                    }
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ShortVideoPage(
    item: VideoItem,
    details: VideoDetails?,
    exoPlayer: ExoPlayer?,
    isCurrentPage: Boolean,
    hasFirstFrame: Boolean,
    isBuffering: Boolean,
    isPaused: Boolean,
    isMuted: Boolean,
    showTapHud: Boolean,
    errorMessage: String?,
    isSubscribed: Boolean,
    channelName: String,
    channelUrl: String,
    avatarUrl: String,
    bottomContentPadding: Dp,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onDownload: () -> Unit,
    onOpenFullPlayer: () -> Unit,
    onChannelClick: () -> Unit,
    onToggleSubscribe: () -> Unit
) {
    val pageHazeState = rememberHazeState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Video + thumbnail surface captured by Shorts action circle refraction buttons.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(pageHazeState)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTogglePlayPause
                )
        ) {
            if (isCurrentPage && exoPlayer != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            setKeepContentOnPlayerReset(false)
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (!hasFirstFrame && item.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Bottom contrast gradient scrim for crisp readable channel title & metadata.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xCC000000))
                        )
                    )
            )
        }

        if (isBuffering) {
            CircularProgressIndicator(
                color = MonochromeColors.PureLight,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(36.dp)
            )
        }

        AnimatedVisibility(
            visible = showTapHud || isPaused,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color(0x66000000))
                    .border(1.dp, MonochromeColors.SpecularBright, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = null,
                    tint = MonochromeColors.PureLight,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        if (errorMessage != null && details == null) {
            FrostedGlassCard(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        // Bottom info + clear glass action circles positioned cleanly above bottom nav bar.
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = bottomContentPadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.clickable(onClick = onChannelClick),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .border(1.dp, MonochromeColors.SpecularBright, CircleShape)
                                .background(MonochromeColors.Graphite),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = avatarUrl,
                                    contentDescription = channelName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MonochromeColors.Silver,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = channelName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (channelUrl.isNotBlank()) {
                        MonochromeGlassPill(
                            label = if (isSubscribed) "Subscribed" else "Subscribe",
                            selected = !isSubscribed,
                            onClick = onToggleSubscribe
                        )
                    }
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val metaParts = listOfNotNull(
                    Formatters.formatCompactCount(details?.viewCount ?: item.viewCount, "views")
                        .takeIf { it.isNotBlank() },
                    item.uploadedText.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (metaParts.isNotBlank()) {
                    Text(
                        text = metaParts,
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFD0D0D8))
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ClearGlassCircleButton(
                    hazeState = pageHazeState,
                    onClick = onToggleMute
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (isMuted) "Unmute" else "Mute",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }

                ClearGlassCircleButton(
                    hazeState = pageHazeState,
                    onClick = onDownload
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Download Short",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }

                ClearGlassCircleButton(
                    hazeState = pageHazeState,
                    onClick = onOpenFullPlayer
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Open Full Player",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private fun pickShortVideoQuality(options: List<VideoStreamOption>): VideoStreamOption? {
    if (options.isEmpty()) return null
    return options.firstOrNull { it.height in 480..1080 }
        ?: options.firstOrNull { it.height <= 1080 }
        ?: options.last()
}

private fun buildShortMediaItem(details: VideoDetails): MediaItem {
    val quality = pickShortVideoQuality(details.videoStreams)
    val audio = details.audioStreams.firstOrNull()
    val useHls = details.isLive || (quality == null && !details.hlsUrl.isNullOrBlank())

    val extras = Bundle().apply {
        putBoolean(StreamMediaSourceFactory.EXTRA_IS_LOCAL, false)
        putBoolean(StreamMediaSourceFactory.EXTRA_IS_HLS, useHls)
        putBoolean(StreamMediaSourceFactory.EXTRA_AUDIO_ONLY, false)
        putString(StreamMediaSourceFactory.EXTRA_VIDEO_URL, if (useHls) details.hlsUrl else quality?.url)
        putString(
            StreamMediaSourceFactory.EXTRA_AUDIO_URL,
            if (quality?.isVideoOnly == true) audio?.url else null
        )
    }

    val primaryUri = when {
        useHls -> details.hlsUrl.orEmpty()
        else -> quality?.url ?: audio?.url.orEmpty()
    }

    return MediaItem.Builder()
        .setMediaId(details.url)
        .setUri(primaryUri.ifBlank { details.url }.let(Uri::parse))
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setExtras(extras).build())
        .build()
}
