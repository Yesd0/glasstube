package com.glasstube.app.shorts

import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ThumbUp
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.glasstube.app.R
import com.glasstube.app.data.extractor.ChannelAvatarCache
import com.glasstube.app.data.extractor.HttpClientProvider
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.player.ChunkedRangeDataSource
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun ShortsScreen(
    items: List<ShortItem>,
    isLoading: Boolean,
    errorMessage: String?,
    isTabActive: Boolean,
    likedVideoUrls: Set<String>,
    shortsRepository: ShortsRepository,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onToggleLike: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onSaveToPlaylist: (VideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val shortsPlayer = remember(context) {
        ExoPlayer.Builder(context.applicationContext)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = true
            }
    }

    var activePlayableVideoId by remember { mutableStateOf<String?>(null) }
    var isUserPaused by remember { mutableStateOf(false) }
    var isResolvingCurrent by remember { mutableStateOf(false) }
    var isBufferingVideo by remember { mutableStateOf(false) }
    var hasRenderedFirstFrame by remember { mutableStateOf(false) }
    var streamErrorMessage by remember { mutableStateOf<String?>(null) }
    val resolvedCache = remember { mutableStateMapOf<String, ShortStreamSource>() }

    DisposableEffect(Unit) {
        onDispose {
            shortsPlayer.release()
        }
    }

    LaunchedEffect(isTabActive) {
        if (!isTabActive) {
            shortsPlayer.pause()
        } else if (!isUserPaused && activePlayableVideoId != null) {
            shortsPlayer.play()
        }
    }

    fun prepareAndPlay(item: ShortItem) {
        scope.launch {
            isUserPaused = false
            isBufferingVideo = true
            hasRenderedFirstFrame = false
            streamErrorMessage = null

            val cached = resolvedCache[item.videoId]
            val source = if (cached != null) {
                cached
            } else {
                isResolvingCurrent = true
                val res = shortsRepository.resolveShortStream(item.videoId)
                isResolvingCurrent = false
                res.getOrElse { err ->
                    isBufferingVideo = false
                    streamErrorMessage = err.localizedMessage ?: "Unable to stream Short"
                    return@launch
                }.also {
                    resolvedCache[item.videoId] = it
                }
            }

            if (activePlayableVideoId != item.videoId) return@launch

            val okFactory = OkHttpDataSource.Factory(HttpClientProvider.sharedClient)
                .setUserAgent(source.userAgent)
            val chunkedFactory = ChunkedRangeDataSource.Factory(okFactory)

            val mediaSource = when {
                source.isHls -> {
                    HlsMediaSource.Factory(okFactory)
                        .setAllowChunklessPreparation(true)
                        .createMediaSource(MediaItem.fromUri(source.videoUrl))
                }
                !source.audioUrl.isNullOrBlank() -> {
                    val vSource = ProgressiveMediaSource.Factory(chunkedFactory)
                        .createMediaSource(MediaItem.fromUri(source.videoUrl))
                    val aSource = ProgressiveMediaSource.Factory(chunkedFactory)
                        .createMediaSource(MediaItem.fromUri(source.audioUrl))
                    MergingMediaSource(true, vSource, aSource)
                }
                else -> {
                    ProgressiveMediaSource.Factory(chunkedFactory)
                        .createMediaSource(MediaItem.fromUri(source.videoUrl))
                }
            }

            shortsPlayer.setMediaSource(mediaSource)
            shortsPlayer.prepare()
            if (isTabActive) {
                shortsPlayer.playWhenReady = true
                shortsPlayer.play()
            }
        }
    }

    DisposableEffect(shortsPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
                isBufferingVideo = false
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBufferingVideo = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY && shortsPlayer.videoSize.width > 0) {
                    hasRenderedFirstFrame = true
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val vid = activePlayableVideoId ?: return
                resolvedCache.remove(vid)
                shortsRepository.invalidateCachedStream(vid)
                isBufferingVideo = false
                hasRenderedFirstFrame = false
                streamErrorMessage = "Stream error (${error.errorCodeName})"
            }
        }
        shortsPlayer.addListener(listener)
        onDispose {
            shortsPlayer.removeListener(listener)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MonochromeColors.Obsidian)
    ) {
        when {
            isLoading && items.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MonochromeColors.PureLight)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Loading Shorts feed...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Shorts unavailable", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = errorMessage ?: "No Shorts returned right now. Tap Retry to reload.",
                                style = MaterialTheme.typography.bodySmall
                            )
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
                val pagerState = rememberPagerState(pageCount = { items.size })
                val settledId = items.getOrNull(pagerState.currentPage)?.videoId

                LaunchedEffect(pagerState.currentPage, settledId, isTabActive) {
                    val idx = pagerState.currentPage
                    val current = items.getOrNull(idx) ?: return@LaunchedEffect
                    activePlayableVideoId = current.videoId
                    if (isTabActive) {
                        prepareAndPlay(current)
                    }

                    // Pre-resolve the next Short cleanly
                    items.getOrNull(idx + 1)?.let { nextShort ->
                        if (nextShort.videoId !in resolvedCache) {
                            scope.launch {
                                shortsRepository.resolveShortStream(nextShort.videoId).getOrNull()?.let {
                                    resolvedCache[nextShort.videoId] = it
                                }
                            }
                        }
                    }

                    if (idx >= items.size - 3) {
                        onLoadMore()
                    }
                }

                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1
                ) { page ->
                    val shortItem = items[page]
                    val isCurrent = page == pagerState.currentPage
                    val isLiked = shortItem.watchUrl in likedVideoUrls || shortItem.shortsUrl in likedVideoUrls

                    val resolvedAvatar by produceState(
                        initialValue = shortItem.channelAvatarUrl.ifBlank { ChannelAvatarCache.get(shortItem.channelUrl) },
                        key1 = shortItem.channelUrl
                    ) {
                        if (value.isBlank() && shortItem.channelUrl.isNotBlank()) {
                            value = ChannelAvatarCache.resolve(shortItem.channelUrl)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MonochromeColors.Obsidian)
                    ) {
                        // Keep thumbnail visible until first video frame renders (eliminates black flash)
                        AsyncImage(
                            model = shortItem.thumbnailUrl,
                            contentDescription = shortItem.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        if (isCurrent) {
                            AndroidView(
                                factory = { ctx ->
                                    (LayoutInflater.from(ctx).inflate(R.layout.player_texture_view, null, false) as PlayerView).apply {
                                        useController = false
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    }
                                },
                                update = { view ->
                                    if (view.player !== shortsPlayer) {
                                        view.player = shortsPlayer
                                    }
                                    view.setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    view.keepScreenOn = !isUserPaused && isTabActive
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(if (hasRenderedFirstFrame) 1f else 0f)
                            )
                        }

                        // Gesture tap target (single tap pause/play, double-tap like)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(shortItem.videoId) {
                                    detectTapGestures(
                                        onTap = {
                                            if (shortsPlayer.isPlaying) {
                                                shortsPlayer.pause()
                                                isUserPaused = true
                                            } else {
                                                shortsPlayer.play()
                                                isUserPaused = false
                                            }
                                        },
                                        onDoubleTap = {
                                            onToggleLike(shortItem.watchUrl)
                                        }
                                    )
                                }
                        )

                        // Bottom gradient for legible overlay
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(250.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color(0xCC000000))
                                    )
                                )
                        )

                        // Top header badge
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .statusBarsPadding()
                                .padding(start = 74.dp, top = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Shorts",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MonochromeColors.PureLight
                                )
                            )
                        }

                        if (isCurrent && (isResolvingCurrent || (isBufferingVideo && !hasRenderedFirstFrame))) {
                            CircularProgressIndicator(
                                color = MonochromeColors.PureLight,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else if (isCurrent && streamErrorMessage != null) {
                            FrostedGlassCard(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 32.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = streamErrorMessage ?: "Playback failed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MonochromeColors.PureLight
                                    )
                                    MonochromeGlassPill(
                                        label = "Retry Short",
                                        icon = Icons.Rounded.Refresh,
                                        selected = true,
                                        onClick = { prepareAndPlay(shortItem) }
                                    )
                                }
                            }
                        } else if (isCurrent && isUserPaused) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x99000000))
                                    .border(1.dp, MonochromeColors.SpecularBright, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play",
                                    tint = MonochromeColors.PureLight,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        // Right-side monochrome action column
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .navigationBarsPadding()
                                .padding(end = 14.dp, bottom = 104.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ShortsActionButton(
                                icon = Icons.Rounded.ThumbUp,
                                label = if (isLiked) "Liked" else "Like",
                                selected = isLiked,
                                onClick = { onToggleLike(shortItem.watchUrl) }
                            )
                            ShortsActionButton(
                                icon = Icons.Rounded.Forum,
                                label = "Chat",
                                onClick = { onOpenComments(shortItem.watchUrl) }
                            )
                            ShortsActionButton(
                                icon = Icons.Rounded.PlaylistAdd,
                                label = "Save",
                                onClick = {
                                    onSaveToPlaylist(
                                        VideoItem(
                                            url = shortItem.watchUrl,
                                            title = shortItem.title,
                                            channelName = shortItem.channelName,
                                            channelUrl = shortItem.channelUrl,
                                            thumbnailUrl = shortItem.thumbnailUrl,
                                            channelAvatarUrl = resolvedAvatar,
                                            durationSeconds = 60L,
                                            viewCount = -1L,
                                            uploadedText = "Short",
                                            isLive = false
                                        )
                                    )
                                }
                            )
                        }

                        // Bottom-left creator + title info
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .navigationBarsPadding()
                                .padding(start = 16.dp, end = 84.dp, bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.clickable {
                                    if (shortItem.channelUrl.isNotBlank()) {
                                        onOpenChannel(shortItem.channelUrl)
                                    }
                                }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MonochromeColors.Smoke)
                                        .border(1.dp, MonochromeColors.SpecularBright, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (resolvedAvatar.isNotBlank()) {
                                        AsyncImage(
                                            model = resolvedAvatar,
                                            contentDescription = shortItem.channelName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            text = shortItem.channelName.firstOrNull()?.uppercaseChar()?.toString() ?: "S",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                color = MonochromeColors.PureLight,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                                Text(
                                    text = shortItem.channelName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = MonochromeColors.PureLight,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Text(
                                text = shortItem.title,
                                style = MaterialTheme.typography.bodyMedium.copy(color = MonochromeColors.PureLight),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortsActionButton(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(if (selected) MonochromeColors.PureLight else Color(0x88000000))
                .border(1.dp, MonochromeColors.SpecularBright, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MonochromeColors.Obsidian else MonochromeColors.PureLight,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = MonochromeColors.PureLight)
        )
    }
}
