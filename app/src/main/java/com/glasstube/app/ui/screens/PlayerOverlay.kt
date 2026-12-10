package com.glasstube.app.ui.screens

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.glasstube.app.data.extractor.AudioStreamOption
import com.glasstube.app.data.extractor.VideoDetails
import com.glasstube.app.data.extractor.VideoStreamOption
import com.glasstube.app.player.PlayerUiState
import com.glasstube.app.ui.components.CompactVideoRow
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill
import com.glasstube.app.ui.theme.liquidGlassOverlay
import com.glasstube.app.util.Formatters
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay

@Composable
fun MiniPlayerCapsule(
    state: PlayerUiState,
    hazeState: HazeState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassOverlay(
                hazeState = hazeState,
                shape = RoundedCornerShape(24.dp),
                edgeRefractionWidth = 20.dp
            )
            .clickable(onClick = onExpand)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .aspectRatio(16f / 9f)
                    .background(MonochromeColors.Smoke),
                contentAlignment = Alignment.Center
            ) {
                if (state.displayThumbnail.isNotBlank()) {
                    AsyncImage(
                        model = state.displayThumbnail,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (state.isAudioOnly) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xBB000000))
                            .padding(3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = MonochromeColors.PureLight,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (state.isLoadingStream) "Extracting stream..." else state.displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    append(state.displayChannel)
                    if (state.isAudioOnly) append(" • Audio Only")
                    if (state.isOffline) append(" • Offline")
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (state.isBuffering || state.isLoadingStream) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .size(20.dp),
                    strokeWidth = 2.dp,
                    color = MonochromeColors.PureLight
                )
            } else {
                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = MonochromeColors.PureLight
                    )
                }
            }

            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close player",
                    tint = MonochromeColors.Silver
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(MonochromeColors.GlassFillLow)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress)
                    .background(MonochromeColors.PureLight)
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun ExpandedPlayerScreen(
    state: PlayerUiState,
    player: Player?,
    isSubscribed: Boolean,
    onMinimize: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipBy: (Long) -> Unit,
    onSelectQuality: (VideoStreamOption) -> Unit,
    onSelectAudioTrack: (AudioStreamOption) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onToggleAudioOnly: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onEnterPip: () -> Unit,
    onDownload: (VideoDetails, VideoStreamOption?, AudioStreamOption?, Boolean) -> Unit,
    onToggleSubscribe: (String, String, String, Long) -> Unit,
    onOpenChannel: (String) -> Unit,
    onPlayRelated: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showControls by remember { mutableStateOf(true) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showAudioTrackDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showDownloadDialog by remember { mutableStateOf(false) }
    var expandDescription by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(showControls, state.isPlaying, isScrubbing) {
        if (showControls && state.isPlaying && !isScrubbing) {
            delay(3_500L)
            showControls = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AmbientMonochromeBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (state.isFullscreen || state.isInPipMode) {
                        Modifier
                    } else {
                        Modifier
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    }
                )
        ) {
            // Video / Audio Stage
            val stageModifier = if (state.isFullscreen || state.isInPipMode) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            }

            Box(
                modifier = stageModifier
                    .background(MonochromeColors.Obsidian)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (!state.isInPipMode) {
                            showControls = !showControls
                        }
                    }
            ) {
                if (state.isAudioOnly) {
                    AudioOnlyStage(
                        thumbnailUrl = state.displayThumbnail,
                        title = state.displayTitle,
                        channelName = state.displayChannel
                    )
                } else {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = false
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                            }
                        },
                        update = { view ->
                            if (view.player !== player) {
                                view.player = player
                            }
                            view.keepScreenOn = state.isPlaying
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if ((state.isBuffering || state.isLoadingStream) && !state.isInPipMode) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MonochromeColors.PureLight)
                    }
                }

                // Custom Monochrome Liquid Glass Player HUD
                androidx.compose.animation.AnimatedVisibility(
                    visible = showControls && !state.isInPipMode,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    PlayerHudOverlay(
                        state = state,
                        isScrubbing = isScrubbing,
                        scrubFraction = scrubPositionFraction,
                        onScrubStart = { fraction ->
                            isScrubbing = true
                            scrubPositionFraction = fraction
                        },
                        onScrubEnd = {
                            isScrubbing = false
                            val targetMs = (scrubPositionFraction * state.durationMs).toLong()
                            onSeekTo(targetMs)
                        },
                        onMinimize = onMinimize,
                        onToggleAudioOnly = onToggleAudioOnly,
                        onEnterPip = onEnterPip,
                        onOpenQuality = { showQualityDialog = true },
                        onOpenAudioTracks = { showAudioTrackDialog = true },
                        onOpenSpeed = { showSpeedDialog = true },
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipBy = onSkipBy,
                        onToggleFullscreen = onToggleFullscreen
                    )
                }
            }

            // Below Video: Title, Channel, Actions, Related Videos
            if (!state.isFullscreen && !state.isInPipMode) {
                when {
                    state.isLoadingStream && state.activeVideo == null -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = MonochromeColors.PureLight)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Fetching direct streams...",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    state.errorMessage != null && state.activeVideo == null && state.offlineDownload == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Could not load video",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = state.errorMessage,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        VideoDetailsBody(
                            state = state,
                            isSubscribed = isSubscribed,
                            expandDescription = expandDescription,
                            onToggleDescription = { expandDescription = !expandDescription },
                            onOpenQuality = { showQualityDialog = true },
                            onOpenAudioTracks = { showAudioTrackDialog = true },
                            onOpenSpeed = { showSpeedDialog = true },
                            onToggleAudioOnly = onToggleAudioOnly,
                            onOpenDownload = { showDownloadDialog = true },
                            onEnterPip = onEnterPip,
                            onToggleSubscribe = onToggleSubscribe,
                            onOpenChannel = onOpenChannel,
                            onPlayRelated = onPlayRelated
                        )
                    }
                }
            }
        }
    }

    val activeVideo = state.activeVideo
    if (showQualityDialog && activeVideo != null) {
        QualitySelectorDialog(
            options = activeVideo.videoStreams,
            selected = state.selectedQuality,
            isAudioOnly = state.isAudioOnly,
            onSelectQuality = { option ->
                showQualityDialog = false
                onSelectQuality(option)
            },
            onSelectAudioOnly = {
                showQualityDialog = false
                if (!state.isAudioOnly) onToggleAudioOnly()
            },
            onDismiss = { showQualityDialog = false }
        )
    }

    if (showAudioTrackDialog && activeVideo != null) {
        AudioTrackSelectorDialog(
            tracks = activeVideo.audioStreams,
            selected = state.selectedAudio,
            onSelectTrack = { track ->
                showAudioTrackDialog = false
                onSelectAudioTrack(track)
            },
            onDismiss = { showAudioTrackDialog = false }
        )
    }

    if (showSpeedDialog) {
        SpeedSelectorDialog(
            selectedSpeed = state.playbackSpeed,
            onSelectSpeed = { speed ->
                showSpeedDialog = false
                onSetPlaybackSpeed(speed)
            },
            onDismiss = { showSpeedDialog = false }
        )
    }

    if (showDownloadDialog && activeVideo != null) {
        DownloadOptionsDialog(
            details = activeVideo,
            selectedAudio = state.selectedAudio ?: activeVideo.audioStreams.firstOrNull(),
            onDownloadVideo = { quality, audio ->
                showDownloadDialog = false
                onDownload(activeVideo, quality, audio, false)
            },
            onDownloadAudio = { audio ->
                showDownloadDialog = false
                onDownload(activeVideo, null, audio, true)
            },
            onDismiss = { showDownloadDialog = false }
        )
    }
}

@Composable
private fun AudioOnlyStage(
    thumbnailUrl: String,
    title: String,
    channelName: String
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        if (thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(26.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x70000000))
        )
        Row(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MonochromeColors.GlassFillMid)
                .border(1.dp, MonochromeColors.SpecularBright, RoundedCornerShape(24.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(MonochromeColors.Smoke)
                    .border(1.dp, MonochromeColors.SpecularBright, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MonochromeColors.PureLight
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "AUDIO ONLY MODE",
                    style = MaterialTheme.typography.labelSmall.copy(color = MonochromeColors.PureLight)
                )
                Text(
                    text = title.ifBlank { channelName },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PlayerHudOverlay(
    state: PlayerUiState,
    isScrubbing: Boolean,
    scrubFraction: Float,
    onScrubStart: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    onMinimize: () -> Unit,
    onToggleAudioOnly: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenAudioTracks: () -> Unit,
    onOpenSpeed: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipBy: (Long) -> Unit,
    onToggleFullscreen: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xAA000000), Color(0x33000000), Color(0xC2000000))
                )
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Top HUD bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onMinimize) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize player",
                    tint = MonochromeColors.PureLight
                )
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonochromeGlassPill(
                    label = formatSpeedLabel(state.playbackSpeed),
                    onClick = onOpenSpeed
                )
                MonochromeGlassPill(
                    label = if (state.isAudioOnly) "Audio" else "Video",
                    icon = if (state.isAudioOnly) Icons.Rounded.Headphones else Icons.Rounded.Videocam,
                    selected = state.isAudioOnly,
                    onClick = onToggleAudioOnly
                )
                if (!state.isOffline && state.activeVideo != null) {
                    if (state.activeVideo.audioStreams.isNotEmpty()) {
                        MonochromeGlassPill(
                            label = state.selectedAudio?.shortLabel ?: "Audio Track",
                            icon = Icons.Rounded.GraphicEq,
                            onClick = onOpenAudioTracks
                        )
                    }
                    MonochromeGlassPill(
                        label = state.selectedQuality?.qualityLabel ?: "Auto",
                        onClick = onOpenQuality
                    )
                }
                if (!state.isAudioOnly) {
                    IconButton(onClick = onEnterPip) {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "Picture in picture",
                            tint = MonochromeColors.PureLight
                        )
                    }
                }
            }
        }

        // Center playback controls
        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onSkipBy(-10_000L) },
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0x55000000))
                    .border(1.dp, MonochromeColors.SpecularMid, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Replay10,
                    contentDescription = "Back 10 seconds",
                    tint = MonochromeColors.PureLight
                )
            }

            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Color(0x99FFFFFF))
                    .border(1.dp, MonochromeColors.PureLight, CircleShape)
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = MonochromeColors.Obsidian,
                    modifier = Modifier.size(32.dp)
                )
            }

            IconButton(
                onClick = { onSkipBy(10_000L) },
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0x55000000))
                    .border(1.dp, MonochromeColors.SpecularMid, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Forward10,
                    contentDescription = "Forward 10 seconds",
                    tint = MonochromeColors.PureLight
                )
            }
        }

        // Bottom scrub bar & fullscreen
        val currentFraction = if (isScrubbing) {
            scrubFraction
        } else if (state.durationMs > 0L) {
            (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f

        val displayedPosMs = if (isScrubbing) {
            (scrubFraction * state.durationMs).toLong()
        } else {
            state.positionMs
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${Formatters.formatMillis(displayedPosMs)} / ${Formatters.formatMillis(state.durationMs)}",
                    style = MaterialTheme.typography.labelSmall.copy(color = MonochromeColors.PureLight)
                )
                IconButton(onClick = onToggleFullscreen) {
                    Icon(
                        imageVector = if (state.isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = "Fullscreen",
                        tint = MonochromeColors.PureLight
                    )
                }
            }
            Slider(
                value = currentFraction,
                onValueChange = onScrubStart,
                onValueChangeFinished = onScrubEnd,
                colors = SliderDefaults.colors(
                    thumbColor = MonochromeColors.PureLight,
                    activeTrackColor = MonochromeColors.PureLight,
                    inactiveTrackColor = MonochromeColors.GlassFillMid
                ),
                modifier = Modifier.height(26.dp)
            )
        }
    }
}

@Composable
private fun VideoDetailsBody(
    state: PlayerUiState,
    isSubscribed: Boolean,
    expandDescription: Boolean,
    onToggleDescription: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenAudioTracks: () -> Unit,
    onOpenSpeed: () -> Unit,
    onToggleAudioOnly: () -> Unit,
    onOpenDownload: () -> Unit,
    onEnterPip: () -> Unit,
    onToggleSubscribe: (String, String, String, Long) -> Unit,
    onOpenChannel: (String) -> Unit,
    onPlayRelated: (String) -> Unit
) {
    val activeVideo = state.activeVideo
    val offline = state.offlineDownload

    LazyColumn(
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "title_block") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = state.displayTitle,
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(6.dp))
                val meta = if (activeVideo != null) {
                    buildList {
                        if (activeVideo.viewCount > 0L) {
                            add(Formatters.formatCompactCount(activeVideo.viewCount, "views"))
                        }
                        if (activeVideo.uploadDate.isNotBlank()) add(activeVideo.uploadDate)
                        if (activeVideo.likeCount > 0L) {
                            add(Formatters.formatCompactCount(activeVideo.likeCount, "likes"))
                        }
                    }.joinToString(" • ")
                } else if (offline != null) {
                    "Playing Offline • ${offline.qualityLabel} • ${Formatters.formatBytes(offline.totalBytes)}"
                } else ""

                if (meta.isNotBlank()) {
                    Text(text = meta, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (activeVideo != null) {
            item(key = "channel_row") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                FrostedGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    onClick = { onOpenChannel(activeVideo.channelUrl) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MonochromeColors.Smoke)
                                .border(1.dp, MonochromeColors.SpecularMid, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (activeVideo.channelAvatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = activeVideo.channelAvatarUrl,
                                    contentDescription = activeVideo.channelName,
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
                            Text(
                                text = activeVideo.channelName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (activeVideo.subscriberCount >= 0L) {
                                Text(
                                    text = Formatters.formatCompactCount(
                                        activeVideo.subscriberCount,
                                        "subscribers"
                                    ),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        MonochromeGlassPill(
                            label = if (isSubscribed) "Subscribed" else "Subscribe",
                            icon = if (isSubscribed) Icons.Rounded.Check else Icons.Rounded.Add,
                            selected = isSubscribed,
                            onClick = {
                                onToggleSubscribe(
                                    activeVideo.channelUrl,
                                    activeVideo.channelName,
                                    activeVideo.channelAvatarUrl,
                                    activeVideo.subscriberCount
                                )
                            }
                        )
                    }
                }
                }
            }

            item(key = "action_pills") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MonochromeGlassPill(
                        label = if (state.isAudioOnly) "Audio Mode" else (state.selectedQuality?.qualityLabel ?: "Quality"),
                        icon = Icons.Rounded.Tune,
                        onClick = onOpenQuality
                    )
                    if (activeVideo.audioStreams.isNotEmpty()) {
                        MonochromeGlassPill(
                            label = "Track: ${state.selectedAudio?.shortLabel ?: "Default"}",
                            icon = Icons.Rounded.GraphicEq,
                            onClick = onOpenAudioTracks
                        )
                    }
                    MonochromeGlassPill(
                        label = formatSpeedLabel(state.playbackSpeed),
                        icon = Icons.Rounded.Speed,
                        onClick = onOpenSpeed
                    )
                    MonochromeGlassPill(
                        label = if (state.isAudioOnly) "Switch to Video" else "Audio Only",
                        icon = if (state.isAudioOnly) Icons.Rounded.Videocam else Icons.Rounded.Headphones,
                        selected = state.isAudioOnly,
                        onClick = onToggleAudioOnly
                    )
                    MonochromeGlassPill(
                        label = "Download",
                        icon = Icons.Rounded.Download,
                        onClick = onOpenDownload
                    )
                    if (!state.isAudioOnly) {
                        MonochromeGlassPill(
                            label = "PiP",
                            icon = Icons.Rounded.PictureInPictureAlt,
                            onClick = onEnterPip
                        )
                    }
                }
            }

            if (activeVideo.description.isNotBlank()) {
                item(key = "description") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    FrostedGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        onClick = onToggleDescription
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (expandDescription) "Description (tap to collapse)" else "Description",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = activeVideo.description,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = if (expandDescription) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    }
                }
            }

            if (activeVideo.relatedVideos.isNotEmpty()) {
                item(key = "related_header") {
                    Text(
                        text = "Up Next",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                items(activeVideo.relatedVideos, key = { it.url }) { related ->
                    CompactVideoRow(
                        video = related,
                        onClick = { onPlayRelated(related.url) }
                    )
                }
            }
        }
    }
}

@Composable
private fun QualitySelectorDialog(
    options: List<VideoStreamOption>,
    selected: VideoStreamOption?,
    isAudioOnly: Boolean,
    onSelectQuality: (VideoStreamOption) -> Unit,
    onSelectAudioOnly: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        FrostedGlassCard(
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xEE0C0C0E), RoundedCornerShape(26.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Playback Quality",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(12.dp))

                QualityOptionRow(
                    title = "Audio Only (Background Saver)",
                    subtitle = "Low data • Continues cleanly in background",
                    isSelected = isAudioOnly,
                    onClick = onSelectAudioOnly
                )

                options.forEach { option ->
                    QualityOptionRow(
                        title = option.qualityLabel,
                        subtitle = "${option.formatName} • ${if (option.isVideoOnly) "Adaptive HD" else "Progressive"}",
                        isSelected = !isAudioOnly && option.id == selected?.id,
                        onClick = { onSelectQuality(option) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioTrackSelectorDialog(
    tracks: List<AudioStreamOption>,
    selected: AudioStreamOption?,
    onSelectTrack: (AudioStreamOption) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        FrostedGlassCard(
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xEE0C0C0E), RoundedCornerShape(26.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Audio Track",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${tracks.size} available stream${if (tracks.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))

                tracks.forEach { track ->
                    QualityOptionRow(
                        title = track.shortLabel,
                        subtitle = track.displayLabel,
                        isSelected = track.id == selected?.id,
                        onClick = { onSelectTrack(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedSelectorDialog(
    selectedSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
    Dialog(onDismissRequest = onDismiss) {
        FrostedGlassCard(
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xEE0C0C0E), RoundedCornerShape(26.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Playback Speed",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(12.dp))

                speeds.forEach { speed ->
                    val label = if (speed == 1.0f) "Normal (1x)" else formatSpeedLabel(speed)
                    QualityOptionRow(
                        title = label,
                        subtitle = if (speed < 1.0f) "Slower" else if (speed > 1.0f) "Faster" else "Standard rate",
                        isSelected = kotlin.math.abs(selectedSpeed - speed) < 0.01f,
                        onClick = { onSelectSpeed(speed) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadOptionsDialog(
    details: VideoDetails,
    selectedAudio: AudioStreamOption?,
    onDownloadVideo: (VideoStreamOption, AudioStreamOption?) -> Unit,
    onDownloadAudio: (AudioStreamOption?) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        FrostedGlassCard(
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xEE0C0C0E), RoundedCornerShape(26.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Download for Offline",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(6.dp))
                val audioHint = selectedAudio?.shortLabel ?: "Default"
                Text(
                    text = "Parallel fast download • Audio track: $audioHint",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (selectedAudio != null) {
                    QualityOptionRow(
                        title = "Audio Only (${selectedAudio.shortLabel})",
                        subtitle = selectedAudio.displayLabel,
                        isSelected = false,
                        onClick = { onDownloadAudio(selectedAudio) }
                    )
                }

                details.videoStreams.take(5).forEach { option ->
                    QualityOptionRow(
                        title = "Video ${option.qualityLabel}",
                        subtitle = "${option.formatName} • ${if (option.isVideoOnly) "Video + $audioHint audio" else "Single file"}",
                        isSelected = false,
                        onClick = { onDownloadVideo(option, selectedAudio) }
                    )
                }
            }
        }
    }
}

private fun formatSpeedLabel(speed: Float): String {
    return when {
        kotlin.math.abs(speed - 1.0f) < 0.01f -> "1x"
        kotlin.math.abs(speed - 1.5f) < 0.01f -> "1.5x"
        kotlin.math.abs(speed - 2.0f) < 0.01f -> "2x"
        kotlin.math.abs(speed - 0.5f) < 0.01f -> "0.5x"
        else -> "${speed}x"
    }
}

@Composable
private fun QualityOptionRow(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) MonochromeColors.GlassFillHigh else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                )
            )
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall)
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = MonochromeColors.PureLight
            )
        }
    }
}
