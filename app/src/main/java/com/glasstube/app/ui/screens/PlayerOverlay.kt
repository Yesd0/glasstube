package com.glasstube.app.ui.screens

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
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
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.data.extractor.VideoStreamOption
import com.glasstube.app.player.PlayerUiState
import com.glasstube.app.ui.components.VideoFeedCard
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill
import com.glasstube.app.ui.theme.liquidGlassOverlay
import com.glasstube.app.util.Formatters
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class StageDragMode {
    NONE,
    HORIZONTAL_SEEK,
    CENTER_VERTICAL
}

private enum class PlayerMenuCategory(val label: String) {
    SPEED("Speed"),
    QUALITY("Quality"),
    AUDIO("Audio"),
    TOOLS("Tools")
}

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
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                // Monochrome edge glow halo behind the YouTube channel icon (never flat video thumbnail)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0x70FFFFFF),
                                    Color(0x28FFFFFF),
                                    Color.Transparent
                                )
                            ),
                            CircleShape
                        )
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MonochromeColors.Obsidian)
                        .border(1.2.dp, MonochromeColors.SpecularBright, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.displayChannelAvatar.isNotBlank()) {
                        AsyncImage(
                            model = state.displayChannelAvatar,
                            contentDescription = state.displayChannel,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = state.displayChannel,
                            tint = MonochromeColors.PureLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (state.isAudioOnly) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(Color(0xDD000000))
                            .border(0.8.dp, MonochromeColors.SpecularMid, CircleShape)
                            .padding(3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = MonochromeColors.PureLight,
                            modifier = Modifier.size(10.dp)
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
    skipSeconds: Int = 10,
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
    onSaveToPlaylist: ((VideoDetails) -> Unit)? = null,
    onToggleSubscribe: (String, String, String, Long) -> Unit,
    onOpenChannel: (String) -> Unit,
    onPlayRelated: (String) -> Unit,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    onSaveRelatedToPlaylist: ((VideoItem) -> Unit)? = null
) {
    var showControls by remember { mutableStateOf(true) }
    var showUnifiedMenu by remember { mutableStateOf(false) }
    var ambientModeEnabled by rememberSaveable { mutableStateOf(true) }
    var expandDescription by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionFraction by remember { mutableFloatStateOf(0f) }

    // Touch gesture HUD feedback states (no brightness or volume swipe gestures)
    var seekPreviewMs by remember { mutableStateOf<Long?>(null) }
    var doubleTapFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var isHold2xActive by remember { mutableStateOf(false) }
    var speedBeforeHold by remember { mutableFloatStateOf(1.0f) }

    LaunchedEffect(showControls, state.isPlaying, isScrubbing, showUnifiedMenu) {
        if (showControls && state.isPlaying && !isScrubbing && !showUnifiedMenu) {
            delay(3_500L)
            showControls = false
        }
    }

    LaunchedEffect(doubleTapFeedback) {
        if (doubleTapFeedback != null) {
            delay(650L)
            doubleTapFeedback = null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AmbientMonochromeBackdrop()

        if (ambientModeEnabled && !state.isFullscreen && !state.isInPipMode) {
            AmbientPlayerGlow(thumbnailUrl = state.displayThumbnail)
        }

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
                    .pointerInput(state.isInPipMode, skipSeconds, state.playbackSpeed) {
                        if (state.isInPipMode) return@pointerInput
                        detectTapGestures(
                            onTap = { showControls = !showControls },
                            onDoubleTap = { offset ->
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                val frac = offset.x / width
                                when {
                                    frac < 0.38f -> {
                                        onSkipBy(-skipSeconds * 1000L)
                                        doubleTapFeedback = "-${skipSeconds}s" to false
                                    }
                                    frac > 0.62f -> {
                                        onSkipBy(skipSeconds * 1000L)
                                        doubleTapFeedback = "+${skipSeconds}s" to true
                                    }
                                    else -> onTogglePlayPause()
                                }
                            },
                            onPress = {
                                val awaiting = tryAwaitRelease()
                                if (awaiting && isHold2xActive) {
                                    isHold2xActive = false
                                    onSetPlaybackSpeed(speedBeforeHold)
                                } else if (isHold2xActive) {
                                    isHold2xActive = false
                                    onSetPlaybackSpeed(speedBeforeHold)
                                }
                            },
                            onLongPress = {
                                speedBeforeHold = state.playbackSpeed
                                isHold2xActive = true
                                onSetPlaybackSpeed(2.0f)
                            }
                        )
                    }
                    .pointerInput(
                        state.isInPipMode,
                        state.isFullscreen,
                        state.durationMs,
                        state.positionMs
                    ) {
                        if (state.isInPipMode) return@pointerInput
                        var mode = StageDragMode.NONE
                        var totalDx = 0f
                        var totalDy = 0f
                        var startPosMs = 0L

                        detectDragGestures(
                            onDragStart = { _ ->
                                mode = StageDragMode.CENTER_VERTICAL
                                totalDx = 0f
                                totalDy = 0f
                                startPosMs = state.positionMs
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                totalDx += dragAmount.x
                                totalDy += dragAmount.y
                                val w = size.width.toFloat().coerceAtLeast(1f)

                                if (abs(totalDx) > abs(totalDy) * 1.35f && abs(totalDx) > 20f) {
                                    mode = StageDragMode.HORIZONTAL_SEEK
                                }

                                if (mode == StageDragMode.HORIZONTAL_SEEK && state.durationMs > 0L) {
                                    val deltaMs = ((totalDx / w) * 90_000f).toLong()
                                    seekPreviewMs = (startPosMs + deltaMs).coerceIn(0L, state.durationMs)
                                }
                            },
                            onDragEnd = {
                                when (mode) {
                                    StageDragMode.HORIZONTAL_SEEK -> {
                                        seekPreviewMs?.let { onSeekTo(it) }
                                    }
                                    StageDragMode.CENTER_VERTICAL -> {
                                        if (totalDy > 140f) {
                                            if (state.isFullscreen) onToggleFullscreen() else onMinimize()
                                        } else if (totalDy < -140f && !state.isFullscreen) {
                                            onToggleFullscreen()
                                        }
                                    }
                                    else -> Unit
                                }
                                seekPreviewMs = null
                                mode = StageDragMode.NONE
                            },
                            onDragCancel = {
                                seekPreviewMs = null
                                mode = StageDragMode.NONE
                            }
                        )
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

                val stageError = state.errorMessage
                if (stageError != null && !state.isLoadingStream && !state.isInPipMode) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xDA08080B))
                            .border(1.dp, MonochromeColors.SpecularMid, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stageError,
                            style = MaterialTheme.typography.bodyMedium.copy(color = MonochromeColors.PureLight),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        MonochromeGlassPill(
                            label = "Retry",
                            icon = Icons.Rounded.Refresh,
                            selected = true,
                            onClick = onRetry
                        )
                    }
                }

                // Gesture overlays: Hold 2x, Double-Tap Seek, Scrub Time
                if (isHold2xActive) {
                    GesturePillOverlay(
                        icon = Icons.Rounded.FastForward,
                        text = "2.0x Speed",
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp)
                    )
                }

                seekPreviewMs?.let { preview ->
                    GesturePillOverlay(
                        icon = Icons.Rounded.FastForward,
                        text = "${Formatters.formatMillis(preview)} / ${Formatters.formatMillis(state.durationMs)}",
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                doubleTapFeedback?.let { (label, forward) ->
                    GesturePillOverlay(
                        icon = if (forward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                        text = label,
                        modifier = Modifier
                            .align(if (forward) Alignment.CenterEnd else Alignment.CenterStart)
                            .padding(horizontal = 24.dp)
                    )
                }

                // Minimal HUD: Minimize + ONE unified Menu button + Play/Pause + Scrub bar + Fullscreen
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
                        onOpenUnifiedMenu = { showUnifiedMenu = true },
                        onTogglePlayPause = onTogglePlayPause,
                        onToggleFullscreen = onToggleFullscreen
                    )
                }
            }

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
                            onOpenUnifiedMenu = { showUnifiedMenu = true },
                            onToggleSubscribe = onToggleSubscribe,
                            onOpenChannel = onOpenChannel,
                            onPlayRelated = onPlayRelated,
                            onSaveRelatedToPlaylist = onSaveRelatedToPlaylist
                        )
                    }
                }
            }
        }
    }

    if (showUnifiedMenu) {
        UnifiedPlayerMenuDialog(
            state = state,
            ambientModeEnabled = ambientModeEnabled,
            onToggleAmbientMode = { ambientModeEnabled = !ambientModeEnabled },
            onSetPlaybackSpeed = onSetPlaybackSpeed,
            onToggleAudioOnly = onToggleAudioOnly,
            onEnterPip = {
                showUnifiedMenu = false
                onEnterPip()
            },
            onToggleFullscreen = {
                showUnifiedMenu = false
                onToggleFullscreen()
            },
            onSaveToPlaylist = state.activeVideo?.let { details ->
                onSaveToPlaylist?.let { cb ->
                    {
                        showUnifiedMenu = false
                        cb(details)
                    }
                }
            },
            onSelectQuality = { option ->
                onSelectQuality(option)
            },
            onSelectAudioTrack = { track ->
                onSelectAudioTrack(track)
            },
            onDownloadVideo = { quality, audio ->
                val active = state.activeVideo ?: return@UnifiedPlayerMenuDialog
                showUnifiedMenu = false
                onDownload(active, quality, audio, false)
            },
            onDownloadAudio = { audio ->
                val active = state.activeVideo ?: return@UnifiedPlayerMenuDialog
                showUnifiedMenu = false
                onDownload(active, null, audio, true)
            },
            onDismiss = { showUnifiedMenu = false }
        )
    }
}

@Composable
private fun AmbientPlayerGlow(thumbnailUrl: String) {
    val desaturateFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(410.dp)
    ) {
        if (thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = desaturateFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.38f)
                    .blur(64.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x36FFFFFF),
                            Color(0x14FFFFFF),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x33000000),
                            Color.Transparent,
                            MonochromeColors.Obsidian.copy(alpha = 0.92f)
                        )
                    )
                )
        )
    }
}

@Composable
private fun GesturePillOverlay(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x99000000))
            .border(1.dp, MonochromeColors.SpecularBright, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MonochromeColors.PureLight,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(color = MonochromeColors.PureLight)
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
    onOpenUnifiedMenu: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleFullscreen: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xAA000000), Color(0x28000000), Color(0xC2000000))
                )
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Top HUD: Minimize + ONE unified control button for all settings/tools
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

            MonochromeGlassPill(
                label = buildString {
                    append(state.selectedQuality?.qualityLabel ?: "Auto")
                    if (abs(state.playbackSpeed - 1.0f) >= 0.05f) {
                        append(" • ${formatSpeedLabel(state.playbackSpeed)}")
                    }
                    if (state.isAudioOnly) append(" • Audio")
                },
                icon = Icons.Rounded.Tune,
                onClick = onOpenUnifiedMenu
            )
        }

        // Single clean Center Play / Pause button (left/right skip handled by double-tap)
        IconButton(
            onClick = onTogglePlayPause,
            modifier = Modifier
                .align(Alignment.Center)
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
    onOpenUnifiedMenu: () -> Unit,
    onToggleSubscribe: (String, String, String, Long) -> Unit,
    onOpenChannel: (String) -> Unit,
    onPlayRelated: (String) -> Unit,
    onSaveRelatedToPlaylist: ((VideoItem) -> Unit)? = null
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

            // ONE unified button opening Speed (0.1x-10x), Quality, Audio Tracks, Playlist, PiP & Download
            item(key = "unified_control_button") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    MonochromeGlassPill(
                        label = "Player Menu • ${state.selectedQuality?.qualityLabel ?: "Auto"} • ${formatSpeedLabel(state.playbackSpeed)}",
                        icon = Icons.Rounded.Tune,
                        onClick = onOpenUnifiedMenu
                    )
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
                    VideoFeedCard(
                        video = related,
                        onClick = { onPlayRelated(related.url) },
                        onChannelClick = { onOpenChannel(related.channelUrl) },
                        onSaveToPlaylist = onSaveRelatedToPlaylist?.let { cb ->
                            { cb(related) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun UnifiedPlayerMenuDialog(
    state: PlayerUiState,
    ambientModeEnabled: Boolean,
    onToggleAmbientMode: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onToggleAudioOnly: () -> Unit,
    onEnterPip: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onSaveToPlaylist: (() -> Unit)?,
    onSelectQuality: (VideoStreamOption) -> Unit,
    onSelectAudioTrack: (AudioStreamOption) -> Unit,
    onDownloadVideo: (VideoStreamOption, AudioStreamOption?) -> Unit,
    onDownloadAudio: (AudioStreamOption?) -> Unit,
    onDismiss: () -> Unit
) {
    val activeVideo = state.activeVideo
    val selectedAudio = state.selectedAudio ?: activeVideo?.audioStreams?.firstOrNull()
    var speedDraft by remember(state.playbackSpeed) { mutableFloatStateOf(state.playbackSpeed) }
    var selectedCategory by remember { mutableStateOf(PlayerMenuCategory.SPEED) }

    Dialog(onDismissRequest = onDismiss) {
        FrostedGlassCard(
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .background(Color(0xF00B0B0E), RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Player Controls",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MonochromeColors.Silver
                        )
                    }
                }

                // Category Selector Pills: Speed | Quality | Audio | Tools
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlayerMenuCategory.entries.forEach { category ->
                        val icon = when (category) {
                            PlayerMenuCategory.SPEED -> Icons.Rounded.Speed
                            PlayerMenuCategory.QUALITY -> Icons.Rounded.Videocam
                            PlayerMenuCategory.AUDIO -> Icons.Rounded.Headphones
                            PlayerMenuCategory.TOOLS -> Icons.Rounded.Tune
                        }
                        MonochromeGlassPill(
                            label = category.label,
                            icon = icon,
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category }
                        )
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)

                when (selectedCategory) {
                    PlayerMenuCategory.SPEED -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MonochromeColors.GlassFillLow)
                                .border(1.dp, MonochromeColors.SpecularMid, RoundedCornerShape(18.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Playback Speed",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = formatSpeedLabel(speedDraft),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MonochromeColors.PureLight
                                    )
                                )
                            }

                            Slider(
                                value = speedDraft,
                                onValueChange = { raw ->
                                    val snapped = ((raw * 10f).roundToInt() / 10f).coerceIn(0.1f, 10.0f)
                                    speedDraft = snapped
                                    onSetPlaybackSpeed(snapped)
                                },
                                valueRange = 0.1f..10.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MonochromeColors.PureLight,
                                    activeTrackColor = MonochromeColors.PureLight,
                                    inactiveTrackColor = MonochromeColors.GlassFillMid
                                )
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("0.1x", style = MaterialTheme.typography.labelSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MonochromeGlassPill(
                                        label = "-0.1",
                                        icon = Icons.Rounded.Remove,
                                        onClick = {
                                            val next = (speedDraft - 0.1f).coerceIn(0.1f, 10.0f)
                                            speedDraft = next
                                            onSetPlaybackSpeed(next)
                                        }
                                    )
                                    MonochromeGlassPill(
                                        label = "1x",
                                        selected = abs(speedDraft - 1.0f) < 0.05f,
                                        onClick = {
                                            speedDraft = 1.0f
                                            onSetPlaybackSpeed(1.0f)
                                        }
                                    )
                                    MonochromeGlassPill(
                                        label = "+0.1",
                                        icon = Icons.Rounded.Add,
                                        onClick = {
                                            val next = (speedDraft + 0.1f).coerceIn(0.1f, 10.0f)
                                            speedDraft = next
                                            onSetPlaybackSpeed(next)
                                        }
                                    )
                                }
                                Text("10x", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0.5f, 1.0f, 1.5f, 2.0f, 3.0f, 5.0f, 10.0f).forEach { preset ->
                                MonochromeGlassPill(
                                    label = formatSpeedLabel(preset),
                                    selected = abs(speedDraft - preset) < 0.05f,
                                    onClick = {
                                        speedDraft = preset
                                        onSetPlaybackSpeed(preset)
                                    }
                                )
                            }
                        }
                    }

                    PlayerMenuCategory.QUALITY -> {
                        Text(
                            text = "Video Resolution",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (activeVideo == null || state.isOffline || activeVideo.videoStreams.isEmpty()) {
                            Text(
                                text = "Quality switching is only available while streaming online.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            activeVideo.videoStreams.forEach { option ->
                                QualityOptionRow(
                                    title = option.qualityLabel,
                                    subtitle = "${option.formatName} • ${if (option.isVideoOnly) "Adaptive HD" else "Progressive"}",
                                    isSelected = !state.isAudioOnly && option.id == state.selectedQuality?.id,
                                    onClick = { onSelectQuality(option) }
                                )
                            }
                        }
                    }

                    PlayerMenuCategory.AUDIO -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Audio Mode & Tracks",
                                style = MaterialTheme.typography.titleMedium
                            )
                            MonochromeGlassPill(
                                label = if (state.isAudioOnly) "Audio Only On" else "Audio Only",
                                icon = Icons.Rounded.Headphones,
                                selected = state.isAudioOnly,
                                onClick = onToggleAudioOnly
                            )
                        }
                        if (activeVideo == null || state.isOffline || activeVideo.audioStreams.isEmpty()) {
                            Text(
                                text = "Audio track selection is unavailable for offline files.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            activeVideo.audioStreams.forEach { track ->
                                QualityOptionRow(
                                    title = track.shortLabel,
                                    subtitle = track.displayLabel,
                                    isSelected = track.id == state.selectedAudio?.id,
                                    onClick = { onSelectAudioTrack(track) }
                                )
                            }
                        }
                    }

                    PlayerMenuCategory.TOOLS -> {
                        Text(
                            text = "Screen & Library",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MonochromeGlassPill(
                                label = if (ambientModeEnabled) "Ambient On" else "Ambient Off",
                                icon = Icons.Rounded.AutoAwesome,
                                selected = ambientModeEnabled,
                                onClick = onToggleAmbientMode
                            )
                            MonochromeGlassPill(
                                label = if (state.isFullscreen) "Exit Fullscreen" else "Fullscreen",
                                icon = if (state.isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                onClick = onToggleFullscreen
                            )
                            if (!state.isAudioOnly) {
                                MonochromeGlassPill(
                                    label = "PiP",
                                    icon = Icons.Rounded.PictureInPictureAlt,
                                    onClick = onEnterPip
                                )
                            }
                        }
                        if (onSaveToPlaylist != null) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                MonochromeGlassPill(
                                    label = "Save to Playlist",
                                    icon = Icons.Rounded.PlaylistAdd,
                                    onClick = onSaveToPlaylist
                                )
                            }
                        }

                        if (activeVideo != null && !state.isOffline) {
                            HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
                            Text(
                                text = "Download Offline",
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (selectedAudio != null) {
                                QualityOptionRow(
                                    title = "Audio Only (${selectedAudio.shortLabel})",
                                    subtitle = selectedAudio.displayLabel,
                                    isSelected = false,
                                    onClick = { onDownloadAudio(selectedAudio) }
                                )
                            }
                            activeVideo.videoStreams.take(6).forEach { option ->
                                QualityOptionRow(
                                    title = "Video ${option.qualityLabel}",
                                    subtitle = "${option.formatName} • ${if (option.isVideoOnly) "Video + Audio" else "Single file"}",
                                    isSelected = false,
                                    onClick = { onDownloadVideo(option, selectedAudio) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatSpeedLabel(speed: Float): String {
    val rounded = (speed * 10f).roundToInt() / 10f
    return if (abs(rounded - rounded.toInt()) < 0.01f) {
        "${rounded.toInt()}x"
    } else {
        String.format(Locale.US, "%.1fx", rounded)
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
