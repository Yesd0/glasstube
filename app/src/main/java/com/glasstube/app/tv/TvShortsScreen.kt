package com.glasstube.app.tv

import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.glasstube.app.R
import com.glasstube.app.data.extractor.AudioStreamOption
import com.glasstube.app.data.extractor.ChannelAvatarCache
import com.glasstube.app.data.extractor.HttpClientProvider
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.data.extractor.VideoStreamOption
import com.glasstube.app.shorts.ShortItem
import com.glasstube.app.shorts.ShortStreamSource
import com.glasstube.app.shorts.ShortsRepository
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import kotlinx.coroutines.launch

/**
 * YouTube TV 10-foot Shorts experience: centered 9:16 vertical stage over a widescreen
 * obsidian/ambient backdrop, D-pad Up/Down navigation, and full Quality/Audio/Speed options.
 */
@OptIn(UnstableApi::class)
@Composable
fun TvShortsScreen(
    items: List<ShortItem>,
    isLoading: Boolean,
    errorMessage: String?,
    isTabActive: Boolean,
    preferredAudioCode: String,
    likedVideoUrls: Set<String>,
    shortsRepository: ShortsRepository,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onRemoveUnplayableShort: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onSaveToPlaylist: (VideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val shortsPlayer = remember(context) {
        val fastLoadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(1500, 6000, 350, 700)
            .build()
        ExoPlayer.Builder(context.applicationContext)
            .setLoadControl(fastLoadControl)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = true
            }
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var activePlayableVideoId by remember { mutableStateOf<String?>(null) }
    var renderedVideoId by remember { mutableStateOf<String?>(null) }
    var isUserPaused by remember { mutableStateOf(false) }
    var isResolvingCurrent by remember { mutableStateOf(false) }
    var isBufferingVideo by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var showOptionsDialog by remember { mutableStateOf(false) }
    val resolvedCache = remember { mutableStateMapOf<String, ShortStreamSource>() }

    if (items.isNotEmpty() && currentIndex >= items.size) {
        currentIndex = (items.size - 1).coerceAtLeast(0)
    }

    DisposableEffect(Unit) {
        onDispose {
            shortsPlayer.stop()
            shortsPlayer.release()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, isTabActive, isUserPaused, activePlayableVideoId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> shortsPlayer.pause()
                Lifecycle.Event.ON_RESUME -> {
                    if (isTabActive && !isUserPaused && activePlayableVideoId != null) {
                        shortsPlayer.setPlaybackSpeed(playbackSpeed)
                        shortsPlayer.play()
                    }
                }
                Lifecycle.Event.ON_DESTROY -> {
                    shortsPlayer.stop()
                    shortsPlayer.clearMediaItems()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isTabActive) {
        if (!isTabActive) {
            shortsPlayer.pause()
        } else if (!isUserPaused && activePlayableVideoId != null) {
            shortsPlayer.setPlaybackSpeed(playbackSpeed)
            shortsPlayer.play()
        }
    }

    fun buildAndStartSource(
        videoId: String,
        source: ShortStreamSource,
        resumeMs: Long = 0L
    ) {
        val okFactory = OkHttpDataSource.Factory(HttpClientProvider.sharedClient)
            .setUserAgent(source.userAgent)
        val effectiveVideoUrl = source.selectedQuality?.url ?: source.videoUrl
        val effectiveAudioUrl = if (source.selectedQuality != null) {
            if (source.selectedQuality.isVideoOnly) source.selectedAudio?.url else null
        } else {
            source.audioUrl
        }

        val mediaSource = when {
            source.isHls -> HlsMediaSource.Factory(okFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(MediaItem.fromUri(effectiveVideoUrl))
            !effectiveAudioUrl.isNullOrBlank() -> MergingMediaSource(
                true,
                ProgressiveMediaSource.Factory(okFactory).createMediaSource(MediaItem.fromUri(effectiveVideoUrl)),
                ProgressiveMediaSource.Factory(okFactory).createMediaSource(MediaItem.fromUri(effectiveAudioUrl))
            )
            else -> ProgressiveMediaSource.Factory(okFactory)
                .createMediaSource(MediaItem.fromUri(effectiveVideoUrl))
        }

        if (activePlayableVideoId != videoId) return
        shortsPlayer.setMediaSource(mediaSource, resumeMs)
        shortsPlayer.setPlaybackSpeed(playbackSpeed)
        shortsPlayer.prepare()
        if (isTabActive) {
            shortsPlayer.playWhenReady = true
            shortsPlayer.play()
        }
    }

    fun prepareAndPlay(item: ShortItem) {
        scope.launch {
            isUserPaused = false
            isBufferingVideo = true
            renderedVideoId = null
            shortsPlayer.stop()
            shortsPlayer.clearMediaItems()

            val cached = resolvedCache[item.videoId]
            val source = if (cached != null) {
                shortsRepository.applyPreferredAudio(cached, preferredAudioCode)
                    .also { resolvedCache[item.videoId] = it }
            } else {
                isResolvingCurrent = true
                val res = shortsRepository.resolveShortStream(item.videoId, preferredAudioCode)
                isResolvingCurrent = false
                res.getOrNull() ?: run {
                    isBufferingVideo = false
                    shortsRepository.markShortSeen(item.videoId)
                    if (currentIndex + 1 < items.size) {
                        currentIndex += 1
                    } else {
                        onRemoveUnplayableShort(item.videoId)
                    }
                    return@launch
                }.also {
                    resolvedCache[item.videoId] = it
                }
            }

            if (activePlayableVideoId != item.videoId) return@launch
            buildAndStartSource(item.videoId, source)
        }
    }

    DisposableEffect(shortsPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                renderedVideoId = activePlayableVideoId
                isBufferingVideo = false
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBufferingVideo = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY && shortsPlayer.videoSize.width > 0) {
                    renderedVideoId = activePlayableVideoId
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val vid = activePlayableVideoId ?: return
                resolvedCache.remove(vid)
                shortsRepository.invalidateCachedStream(vid)
                shortsRepository.markShortSeen(vid)
                isBufferingVideo = false
                renderedVideoId = null
                if (currentIndex + 1 < items.size) {
                    currentIndex += 1
                } else {
                    onRemoveUnplayableShort(vid)
                }
            }
        }
        shortsPlayer.addListener(listener)
        onDispose { shortsPlayer.removeListener(listener) }
    }

    val currentItem = items.getOrNull(currentIndex)

    LaunchedEffect(currentIndex, currentItem?.videoId, isTabActive) {
        val item = currentItem ?: return@LaunchedEffect
        activePlayableVideoId = item.videoId
        shortsRepository.markShortSeen(item.videoId)
        if (isTabActive) {
            prepareAndPlay(item)
        }
        listOfNotNull(items.getOrNull(currentIndex + 1), items.getOrNull(currentIndex + 2)).forEach { up ->
            if (up.videoId !in resolvedCache) {
                scope.launch {
                    shortsRepository.resolveShortStream(up.videoId, preferredAudioCode)
                        .getOrNull()
                        ?.let { resolvedCache[up.videoId] = it }
                }
            }
        }
        if (currentIndex >= items.size - 3) {
            onLoadMore()
        }
    }

    LaunchedEffect(preferredAudioCode) {
        val keys = resolvedCache.keys.toList()
        var currentUpdated: ShortStreamSource? = null
        val curVid = activePlayableVideoId
        keys.forEach { vid ->
            val old = resolvedCache[vid] ?: return@forEach
            val updated = shortsRepository.applyPreferredAudio(old, preferredAudioCode)
            if (updated != old) {
                resolvedCache[vid] = updated
                if (vid == curVid) currentUpdated = updated
            }
        }
        if (curVid != null && currentUpdated != null && isTabActive) {
            buildAndStartSource(curVid, currentUpdated!!, shortsPlayer.currentPosition.coerceAtLeast(0L))
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MonochromeColors.Obsidian)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && !showOptionsDialog) {
                    when (event.key) {
                        Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                            if (shortsPlayer.isPlaying) {
                                shortsPlayer.pause()
                                isUserPaused = true
                            } else {
                                shortsPlayer.play()
                                isUserPaused = false
                            }
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
    ) {
        when {
            isLoading && items.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MonochromeColors.PureLight)
                }
            }

            currentItem == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    FrostedGlassCard(modifier = Modifier.width(460.dp)) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Shorts unavailable", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = errorMessage ?: "Tap Retry to load vertical Shorts.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            TvPillButton(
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
                val resolvedAvatar by produceState(
                    initialValue = currentItem.channelAvatarUrl.ifBlank { ChannelAvatarCache.get(currentItem.channelUrl) },
                    key1 = currentItem.channelUrl
                ) {
                    if (value.isBlank() && currentItem.channelUrl.isNotBlank()) {
                        value = ChannelAvatarCache.resolve(currentItem.channelUrl)
                    }
                }
                val isLiked = currentItem.watchUrl in likedVideoUrls || currentItem.shortsUrl in likedVideoUrls
                val frameReady = renderedVideoId == currentItem.videoId && isTabActive

                // Soft blurred ambient backdrop behind vertical theater stage
                AsyncImage(
                    model = currentItem.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(48.dp)
                        .alpha(0.28f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.horizontalGradient(listOf(Color(0xDD000000), Color(0x55000000), Color(0xDD000000))))
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 36.dp, vertical = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Creator Details & Prev/Next Controls
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "SHORTS ON TV • ${currentIndex + 1} / ${items.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MonochromeColors.Silver
                            )
                            Text(
                                text = currentItem.title,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            TvCardContainer(
                                onClick = {
                                    if (currentItem.channelUrl.isNotBlank()) onOpenChannel(currentItem.channelUrl)
                                },
                                padding = PaddingValues(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(MonochromeColors.Smoke),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (resolvedAvatar.isNotBlank()) {
                                            AsyncImage(
                                                model = resolvedAvatar,
                                                contentDescription = currentItem.channelName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(currentItem.channelName.firstOrNull()?.uppercaseChar()?.toString() ?: "S")
                                        }
                                    }
                                    Text(
                                        text = currentItem.channelName,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TvPillButton(
                                    label = "Previous",
                                    icon = Icons.Rounded.KeyboardArrowUp,
                                    onClick = {
                                        if (currentIndex > 0) currentIndex -= 1
                                    }
                                )
                                TvPillButton(
                                    label = "Next Short",
                                    icon = Icons.Rounded.KeyboardArrowDown,
                                    selected = true,
                                    onClick = {
                                        if (currentIndex + 1 < items.size) currentIndex += 1
                                    }
                                )
                            }
                            TvPillButton(
                                label = if (isUserPaused) "Resume" else "Pause",
                                icon = if (isUserPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                onClick = {
                                    if (shortsPlayer.isPlaying) {
                                        shortsPlayer.pause()
                                        isUserPaused = true
                                    } else {
                                        shortsPlayer.play()
                                        isUserPaused = false
                                    }
                                }
                            )
                        }
                    }

                    // Center: Crisp 9:16 Persistent Video Stage
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(9f / 16f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MonochromeColors.Obsidian)
                            .border(1.4.dp, MonochromeColors.SpecularBright, RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center
                    ) {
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
                                if (view.player !== shortsPlayer) view.player = shortsPlayer
                                view.keepScreenOn = !isUserPaused && isTabActive
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (frameReady) 1f else 0f)
                        )

                        if (!frameReady) {
                            AsyncImage(
                                model = currentItem.thumbnailUrl,
                                contentDescription = currentItem.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        if (isResolvingCurrent || (isBufferingVideo && !frameReady)) {
                            CircularProgressIndicator(color = MonochromeColors.PureLight)
                        }
                    }

                    // Right: Interactive TV Actions (Like, Comments, Save, Settings)
                    Column(
                        modifier = Modifier.width(190.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        TvPillButton(
                            label = if (isLiked) "Liked" else "Like",
                            icon = Icons.Rounded.ThumbUp,
                            selected = isLiked,
                            onClick = { onToggleLike(currentItem.watchUrl) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        TvPillButton(
                            label = "Comments",
                            icon = Icons.Rounded.Forum,
                            onClick = { onOpenComments(currentItem.watchUrl) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        TvPillButton(
                            label = "Save",
                            icon = Icons.Rounded.PlaylistAdd,
                            onClick = {
                                onSaveToPlaylist(
                                    VideoItem(
                                        url = currentItem.watchUrl,
                                        title = currentItem.title,
                                        channelName = currentItem.channelName,
                                        channelUrl = currentItem.channelUrl,
                                        thumbnailUrl = currentItem.thumbnailUrl,
                                        channelAvatarUrl = resolvedAvatar,
                                        durationSeconds = 60L,
                                        viewCount = -1L,
                                        uploadedText = "Short",
                                        isLive = false
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        TvPillButton(
                            label = "Settings",
                            icon = Icons.Rounded.Tune,
                            onClick = { showOptionsDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                val activeSource = resolvedCache[currentItem.videoId]
                if (showOptionsDialog) {
                    TvShortsOptionsDialog(
                        source = activeSource,
                        playbackSpeed = playbackSpeed,
                        onSelectAutoQuality = {
                            val src = activeSource ?: return@TvShortsOptionsDialog
                            val autoPick = shortsRepository.pickAutoQualityOption(src.videoStreams)
                            val updated = src.copy(
                                selectedQuality = autoPick ?: src.selectedQuality,
                                isAutoQuality = true
                            )
                            resolvedCache[currentItem.videoId] = updated
                            buildAndStartSource(currentItem.videoId, updated, shortsPlayer.currentPosition.coerceAtLeast(0L))
                        },
                        onSelectQuality = { q ->
                            val src = activeSource ?: return@TvShortsOptionsDialog
                            val updated = src.copy(selectedQuality = q, isAutoQuality = false)
                            resolvedCache[currentItem.videoId] = updated
                            buildAndStartSource(currentItem.videoId, updated, shortsPlayer.currentPosition.coerceAtLeast(0L))
                        },
                        onSelectAudio = { a ->
                            val src = activeSource ?: return@TvShortsOptionsDialog
                            val curQ = src.selectedQuality
                            val upQ = if (curQ != null && !curQ.isVideoOnly) {
                                src.videoStreams.firstOrNull { it.isVideoOnly && it.height == curQ.height }
                                    ?: src.videoStreams.firstOrNull { it.isVideoOnly }
                                    ?: curQ
                            } else curQ
                            val updated = src.copy(selectedQuality = upQ, selectedAudio = a)
                            resolvedCache[currentItem.videoId] = updated
                            buildAndStartSource(currentItem.videoId, updated, shortsPlayer.currentPosition.coerceAtLeast(0L))
                        },
                        onSelectSpeed = { speed ->
                            playbackSpeed = speed
                            shortsPlayer.setPlaybackSpeed(speed)
                        },
                        onDismiss = { showOptionsDialog = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun TvShortsOptionsDialog(
    source: ShortStreamSource?,
    playbackSpeed: Float,
    onSelectAutoQuality: () -> Unit,
    onSelectQuality: (VideoStreamOption) -> Unit,
    onSelectAudio: (AudioStreamOption) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        FrostedGlassCard(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .width(520.dp)
                .heightIn(max = 520.dp)
                .background(Color(0xF50B0B0F), RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Short Settings", style = MaterialTheme.typography.headlineSmall)
                    TvCircleButton(icon = Icons.Rounded.Close, contentDescription = "Close", size = 38.dp, onClick = onDismiss)
                }
                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                Text("Playback Speed", style = MaterialTheme.typography.labelMedium, color = MonochromeColors.Silver)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                        TvPillButton(
                            label = if (spd == 1.0f) "1x" else "${spd}x",
                            selected = kotlin.math.abs(playbackSpeed - spd) < 0.05f,
                            onClick = { onSelectSpeed(spd) }
                        )
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                Text("Video Quality", style = MaterialTheme.typography.labelMedium, color = MonochromeColors.Silver)
                if (source == null) {
                    Text("Loading quality options...", style = MaterialTheme.typography.bodyMedium)
                } else if (source.videoStreams.isEmpty()) {
                    Text("Auto Quality (HLS)", style = MaterialTheme.typography.bodyMedium)
                } else {
                    TvSelectRow(
                        title = "Auto (Recommended)",
                        subtitle = "Adapts to connection • Now ${source.selectedQuality?.qualityLabel ?: "Best"}",
                        selected = source.isAutoQuality,
                        onClick = onSelectAutoQuality
                    )
                    source.videoStreams.forEach { q ->
                        TvSelectRow(
                            title = q.qualityLabel,
                            subtitle = q.formatName,
                            selected = !source.isAutoQuality && q.id == source.selectedQuality?.id,
                            onClick = { onSelectQuality(q) }
                        )
                    }
                }

                if (source != null) {
                    HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                    Text("Audio Track", style = MaterialTheme.typography.labelMedium, color = MonochromeColors.Silver)
                    if (source.audioStreams.isNotEmpty()) {
                        source.audioStreams.forEach { a ->
                            TvSelectRow(
                                title = a.shortLabel,
                                subtitle = a.displayLabel,
                                selected = a.id == source.selectedAudio?.id,
                                onClick = { onSelectAudio(a) }
                            )
                        }
                    } else {
                        TvSelectRow(
                            title = "Default Audio",
                            subtitle = if (source.isHls) "HLS Audio" else "Embedded Track",
                            selected = true,
                            onClick = {}
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TvSelectRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    TvCardContainer(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = MonochromeColors.PureLight,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MonochromeColors.Silver
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = MonochromeColors.PureLight
                )
            }
        }
    }
}
