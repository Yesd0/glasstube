package com.glasstube.app.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import android.view.LayoutInflater
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ZoomIn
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.glasstube.app.R
import com.glasstube.app.data.account.LiveChatMessage
import com.glasstube.app.data.account.LiveChatMessageKind
import com.glasstube.app.data.account.LiveChatMode
import com.glasstube.app.data.extractor.AudioStreamOption
import com.glasstube.app.data.extractor.VideoCommentItem
import com.glasstube.app.data.extractor.VideoDetails
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.data.extractor.VideoStreamOption
import com.glasstube.app.player.PlayerUiState
import com.glasstube.app.ui.CommentsUiState
import com.glasstube.app.ui.LiveChatUiState
import com.glasstube.app.ui.components.VideoFeedCard
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.FrostedGlassCard
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.MonochromeGlassPill
import com.glasstube.app.ui.theme.liquidGlassOverlay
import com.glasstube.app.util.Formatters
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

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
                val subtitle = when {
                    !state.guardianStatus.isNullOrBlank() -> state.guardianStatus
                    else -> buildString {
                        append(state.displayChannel)
                        if (state.isAudioOnly) append(" • Audio Only")
                        if (state.isOffline) append(" • Offline")
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.isPlaying && !state.isBuffering && !state.isLoadingStream) {
                        MiniPlayingBars()
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!state.guardianStatus.isNullOrBlank()) {
                            MonochromeColors.PureLight
                        } else {
                            MonochromeColors.Silver
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
    isLiked: Boolean = false,
    isYouTubeConnected: Boolean = false,
    ambientModeEnabled: Boolean = true,
    liveChatState: LiveChatUiState = LiveChatUiState(),
    commentsState: CommentsUiState = CommentsUiState(),
    skipSeconds: Int = 10,
    onMinimize: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipBy: (Long) -> Unit,
    onSelectQuality: (VideoStreamOption) -> Unit,
    onSelectAutoQuality: () -> Unit = {},
    onSelectAudioTrack: (AudioStreamOption) -> Unit,
    onToggleAmbientMode: (Boolean) -> Unit = {},
    onSetPlaybackSpeed: (Float) -> Unit,
    onToggleAudioOnly: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onEnterPip: () -> Unit,
    onDownload: (VideoDetails, VideoStreamOption?, AudioStreamOption?, Boolean) -> Unit,
    onSaveToPlaylist: ((VideoDetails) -> Unit)? = null,
    onToggleLike: (String) -> Unit = {},
    onToggleLiveChat: (Boolean) -> Unit = {},
    onSwitchLiveChatMode: (LiveChatMode) -> Unit = {},
    onToggleComments: (Boolean) -> Unit = {},
    onPostComment: (String) -> Unit = {},
    onRequireSignIn: () -> Unit = {},
    onToggleSubscribe: (String, String, String, Long) -> Unit,
    onOpenChannel: (String) -> Unit,
    onPlayRelated: (String) -> Unit,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    onSaveRelatedToPlaylist: ((VideoItem) -> Unit)? = null
) {
    var showControls by remember { mutableStateOf(true) }
    var showUnifiedMenu by remember { mutableStateOf(false) }
    var showDownloadDialog by remember { mutableStateOf(false) }
    var showCastDialog by remember { mutableStateOf(false) }
    var expandDescription by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionFraction by remember { mutableFloatStateOf(0f) }

    // Touch gesture HUD states (Hold 2x, Double-Tap skip/play, 2-finger screen fit & 10x zoom)
    var doubleTapFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var isHold2xActive by remember { mutableStateOf(false) }
    var isFillScreenMode by remember { mutableStateOf(false) }
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var zoomOffset by remember { mutableStateOf(Offset.Zero) }
    var zoomHudLabel by remember { mutableStateOf<String?>(null) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var showLandscapeUpNext by remember { mutableStateOf(false) }

    // Landscape-only ambient colors sampled smoothly from active video frames
    var rawLeftGlow by remember { mutableStateOf(Color(0xFF1A1A20)) }
    var rawRightGlow by remember { mutableStateOf(Color(0xFF1A1A20)) }
    var rawTopGlow by remember { mutableStateOf(Color(0xFF121218)) }
    var rawBottomGlow by remember { mutableStateOf(Color(0xFF121218)) }

    val leftGlowColor by animateColorAsState(targetValue = rawLeftGlow, animationSpec = tween(680), label = "ambientLeft")
    val rightGlowColor by animateColorAsState(targetValue = rawRightGlow, animationSpec = tween(680), label = "ambientRight")
    val topGlowColor by animateColorAsState(targetValue = rawTopGlow, animationSpec = tween(680), label = "ambientTop")
    val bottomGlowColor by animateColorAsState(targetValue = rawBottomGlow, animationSpec = tween(680), label = "ambientBottom")

    LaunchedEffect(state.isFullscreen, state.isPlaying, state.isAudioOnly, state.isInPipMode, ambientModeEnabled, showLandscapeUpNext, playerViewRef) {
        if (!state.isFullscreen || state.isAudioOnly || state.isInPipMode || !ambientModeEnabled || showLandscapeUpNext) {
            return@LaunchedEffect
        }
        while (true) {
            val tv = playerViewRef?.videoSurfaceView as? TextureView
            if (tv != null && tv.isAvailable && tv.width > 0 && tv.height > 0) {
                runCatching {
                    val bmp = tv.getBitmap(12, 8)
                    if (bmp != null) {
                        try {
                            rawLeftGlow = sampleEdgeRegionColor(bmp, 0..1, 1..6)
                            rawRightGlow = sampleEdgeRegionColor(bmp, 10..11, 1..6)
                            rawTopGlow = sampleEdgeRegionColor(bmp, 2..9, 0..1)
                            rawBottomGlow = sampleEdgeRegionColor(bmp, 2..9, 6..7)
                        } finally {
                            bmp.recycle()
                        }
                    }
                }
            }
            delay(if (state.isPlaying) 750L else 1_200L)
        }
    }

    val latestPlaybackSpeed by rememberUpdatedState(state.playbackSpeed)
    val latestIsFullscreen by rememberUpdatedState(state.isFullscreen)
    val latestHold2xActive by rememberUpdatedState(isHold2xActive)
    val latestShowLandscapeUpNext by rememberUpdatedState(showLandscapeUpNext)
    val latestHasRelated by rememberUpdatedState(!state.activeVideo?.relatedVideos.isNullOrEmpty())

    LaunchedEffect(state.isFullscreen, state.activeVideo?.url, state.offlineDownload?.videoUrl) {
        if (!state.isFullscreen) showLandscapeUpNext = false
    }

    LaunchedEffect(state.activeVideo?.url, state.offlineDownload?.videoUrl) {
        isFillScreenMode = false
        zoomScale = 1.0f
        zoomOffset = Offset.Zero
        zoomHudLabel = null
        showLandscapeUpNext = false
    }

    LaunchedEffect(showControls, state.isPlaying, isScrubbing, showUnifiedMenu, showLandscapeUpNext) {
        if (showControls && state.isPlaying && !isScrubbing && !showUnifiedMenu && !showLandscapeUpNext) {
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

    LaunchedEffect(zoomHudLabel) {
        if (zoomHudLabel != null) {
            delay(1_100L)
            zoomHudLabel = null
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
            val stageModifier = if (state.isFullscreen || state.isInPipMode) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            }

            Box(
                modifier = stageModifier
                    .clipToBounds()
                    .background(MonochromeColors.Obsidian)
                    .onSizeChanged { stageSize = it }
                    .pointerInput(state.isInPipMode) {
                        if (state.isInPipMode) return@pointerInput
                        // Reliable Hold-2x: activates after long-press timeout, GUARANTEED revert on finger release.
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startPos = down.position
                            var holdActivated = false
                            val savedSpeed = latestPlaybackSpeed
                            try {
                                val touchSlopSq = (viewConfiguration.touchSlop * 2f).let { it * it }
                                val deadline = System.currentTimeMillis() + viewConfiguration.longPressTimeoutMillis
                                var cancelled = false

                                while (System.currentTimeMillis() < deadline && !cancelled) {
                                    val remaining = (deadline - System.currentTimeMillis()).coerceAtLeast(1L)
                                    val event = withTimeoutOrNull(remaining) {
                                        awaitPointerEvent(PointerEventPass.Initial)
                                    } ?: break

                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount != 1) {
                                        cancelled = true
                                        break
                                    }
                                    val pointer = event.changes.first()
                                    val dx = pointer.position.x - startPos.x
                                    val dy = pointer.position.y - startPos.y
                                    if (dx * dx + dy * dy > touchSlopSq) {
                                        cancelled = true
                                        break
                                    }
                                }

                                if (!cancelled) {
                                    holdActivated = true
                                    isHold2xActive = true
                                    onSetPlaybackSpeed(2.0f)

                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        if (event.changes.none { it.pressed }) {
                                            break
                                        }
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } finally {
                                if (holdActivated) {
                                    isHold2xActive = false
                                    onSetPlaybackSpeed(savedSpeed)
                                }
                            }
                        }
                    }
                    .pointerInput(state.isInPipMode, skipSeconds) {
                        if (state.isInPipMode) return@pointerInput
                        detectTapGestures(
                            onTap = {
                                if (latestShowLandscapeUpNext) {
                                    showLandscapeUpNext = false
                                } else {
                                    showControls = !showControls
                                }
                            },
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
                            }
                        )
                    }
                    .pointerInput(state.isInPipMode) {
                        if (state.isInPipMode) return@pointerInput
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var isPinchGesture = false
                            var pinchFactor = 1f
                            var enteredFillDuringPinch = false
                            var totalDx = 0f
                            var totalDy = 0f

                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    isPinchGesture = true
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    pinchFactor *= zoomChange

                                    if (!isFillScreenMode && zoomScale <= 1.02f) {
                                        if (pinchFactor > 1.12f) {
                                            isFillScreenMode = true
                                            zoomHudLabel = "Full Screen"
                                            pinchFactor = 1f
                                            enteredFillDuringPinch = true
                                        }
                                    } else {
                                        val shouldEnterOrAdjustFreeZoom = zoomScale > 1.02f ||
                                            (zoomChange > 1.005f && (!enteredFillDuringPinch || pinchFactor > 1.25f))

                                        if (shouldEnterOrAdjustFreeZoom) {
                                            val nextScale = (zoomScale * zoomChange).coerceIn(1.0f, 10.0f)
                                            val maxX = ((stageSize.width * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                                            val maxY = ((stageSize.height * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                                            zoomScale = nextScale
                                            zoomOffset = if (nextScale <= 1.02f) {
                                                Offset.Zero
                                            } else {
                                                Offset(
                                                    x = (zoomOffset.x + panChange.x).coerceIn(-maxX, maxX),
                                                    y = (zoomOffset.y + panChange.y).coerceIn(-maxY, maxY)
                                                )
                                            }
                                            zoomHudLabel = if (nextScale <= 1.02f) {
                                                "Full Screen"
                                            } else {
                                                String.format(Locale.US, "Zoom %.1fx", nextScale)
                                            }
                                            pinchFactor = 1f
                                        } else if (zoomChange < 1f && zoomScale <= 1.02f && pinchFactor < 0.86f) {
                                            isFillScreenMode = false
                                            zoomScale = 1.0f
                                            zoomOffset = Offset.Zero
                                            zoomHudLabel = "Original Ratio"
                                            pinchFactor = 1f
                                        }
                                    }

                                    event.changes.forEach { it.consume() }
                                } else if (pressedCount == 1 && !isPinchGesture && !latestHold2xActive) {
                                    val pan = event.calculatePan()
                                    if (zoomScale > 1.05f) {
                                        val maxX = ((stageSize.width * (zoomScale - 1f)) / 2f).coerceAtLeast(0f)
                                        val maxY = ((stageSize.height * (zoomScale - 1f)) / 2f).coerceAtLeast(0f)
                                        zoomOffset = Offset(
                                            x = (zoomOffset.x + pan.x).coerceIn(-maxX, maxX),
                                            y = (zoomOffset.y + pan.y).coerceIn(-maxY, maxY)
                                        )
                                        if (abs(pan.x) > 1f || abs(pan.y) > 1f) {
                                            event.changes.forEach { it.consume() }
                                        }
                                    } else {
                                        totalDx += pan.x
                                        totalDy += pan.y
                                        if (abs(totalDy) > 24f && abs(totalDy) > abs(totalDx) * 1.4f) {
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                }
                            } while (event.changes.any { !it.changedToUpIgnoreConsumed() && it.pressed })

                            if (!isPinchGesture && !latestHold2xActive && zoomScale <= 1.05f) {
                                if (abs(totalDy) > abs(totalDx) * 1.4f) {
                                    if (totalDy > 115f) {
                                        if (latestIsFullscreen && latestShowLandscapeUpNext) {
                                            showLandscapeUpNext = false
                                        } else if (latestIsFullscreen) {
                                            onToggleFullscreen()
                                        } else {
                                            onMinimize()
                                        }
                                    } else if (totalDy < -115f) {
                                        if (latestIsFullscreen && latestHasRelated) {
                                            showLandscapeUpNext = true
                                            showControls = false
                                        } else if (!latestIsFullscreen) {
                                            onToggleFullscreen()
                                        }
                                    }
                                }
                            }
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
                    if (state.isFullscreen && !state.isInPipMode && ambientModeEnabled) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MonochromeColors.Obsidian)
                        ) {
                            // Left edge ambient glow
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(leftGlowColor.copy(alpha = 0.72f), Color.Transparent),
                                    center = Offset(0f, size.height * 0.5f),
                                    radius = size.width * 0.62f
                                ),
                                size = size
                            )
                            // Right edge ambient glow
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(rightGlowColor.copy(alpha = 0.72f), Color.Transparent),
                                    center = Offset(size.width, size.height * 0.5f),
                                    radius = size.width * 0.62f
                                ),
                                size = size
                            )
                            // Top & Bottom subtle halo
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        topGlowColor.copy(alpha = 0.36f),
                                        Color.Transparent,
                                        bottomGlowColor.copy(alpha = 0.36f)
                                    )
                                ),
                                size = size
                            )
                        }
                    }

                    AndroidView(
                        factory = { ctx ->
                            (LayoutInflater.from(ctx).inflate(R.layout.player_texture_view, null, false) as PlayerView).apply {
                                useController = false
                                resizeMode = if (isFillScreenMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                } else {
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                                }
                                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            }.also { playerViewRef = it }
                        },
                        update = { view ->
                            if (playerViewRef !== view) playerViewRef = view
                            if (view.player !== player) {
                                view.player = player
                            }
                            view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            view.setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                            val targetResize = if (isFillScreenMode) {
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            } else {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                            if (view.resizeMode != targetResize) {
                                view.resizeMode = targetResize
                            }
                            view.keepScreenOn = state.isPlaying
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                                translationX = zoomOffset.x
                                translationY = zoomOffset.y
                            }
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

                // Gesture overlays: Hold 2x, Double-Tap Seek, Zoom Status
                if (isHold2xActive) {
                    GesturePillOverlay(
                        icon = Icons.Rounded.FastForward,
                        text = "2.0x Speed",
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp)
                    )
                }

                zoomHudLabel?.let { label ->
                    GesturePillOverlay(
                        icon = if (zoomScale > 1.02f) Icons.Rounded.ZoomIn else Icons.Rounded.AspectRatio,
                        text = label,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp)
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

                // Minimal HUD: Minimize + ONE unified control button + Landscape Up Next hint
                androidx.compose.animation.AnimatedVisibility(
                    visible = showControls && !state.isInPipMode && !showLandscapeUpNext,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    PlayerHudOverlay(
                        state = state,
                        isScrubbing = isScrubbing,
                        scrubFraction = scrubPositionFraction,
                        hasRelatedVideos = !state.activeVideo?.relatedVideos.isNullOrEmpty(),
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
                        onToggleFullscreen = onToggleFullscreen,
                        onOpenLandscapeUpNext = {
                            showLandscapeUpNext = true
                            showControls = false
                        }
                    )
                }

                // YouTube-style Landscape Swipe-Up Recommended Videos Tray
                val landscapeRelated = state.activeVideo?.relatedVideos.orEmpty()
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.isFullscreen && !state.isInPipMode && showLandscapeUpNext && landscapeRelated.isNotEmpty(),
                    enter = slideInVertically { it } + fadeIn(tween(180)),
                    exit = slideOutVertically { it } + fadeOut(tween(160)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    LandscapeUpNextTray(
                        videos = landscapeRelated,
                        onPlayVideo = { url ->
                            showLandscapeUpNext = false
                            onPlayRelated(url)
                        },
                        onDismiss = { showLandscapeUpNext = false }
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
                            isLiked = isLiked,
                            isYouTubeConnected = isYouTubeConnected,
                            liveChatState = liveChatState,
                            commentsState = commentsState,
                            expandDescription = expandDescription,
                            onToggleDescription = { expandDescription = !expandDescription },
                            onOpenUnifiedMenu = { showUnifiedMenu = true },
                            onOpenDownload = { showDownloadDialog = true },
                            onSaveCurrentToPlaylist = state.activeVideo?.let { details ->
                                onSaveToPlaylist?.let { cb -> { cb(details) } }
                            },
                            onToggleLike = onToggleLike,
                            onToggleLiveChat = onToggleLiveChat,
                            onSwitchLiveChatMode = onSwitchLiveChatMode,
                            onToggleComments = onToggleComments,
                            onPostComment = onPostComment,
                            onRequireSignIn = onRequireSignIn,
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
            isFillScreenMode = isFillScreenMode,
            zoomScale = zoomScale,
            ambientModeEnabled = ambientModeEnabled,
            onToggleScreenMode = {
                isFillScreenMode = !isFillScreenMode
                zoomScale = 1.0f
                zoomOffset = Offset.Zero
                zoomHudLabel = if (isFillScreenMode) "Full Screen" else "Original Ratio"
            },
            onResetZoom = {
                zoomScale = 1.0f
                zoomOffset = Offset.Zero
                zoomHudLabel = if (isFillScreenMode) "Full Screen" else "Original Ratio"
            },
            onSetPlaybackSpeed = onSetPlaybackSpeed,
            onToggleAudioOnly = onToggleAudioOnly,
            onToggleAmbientMode = { onToggleAmbientMode(!ambientModeEnabled) },
            onOpenCast = {
                showUnifiedMenu = false
                showCastDialog = true
            },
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
            onSelectAutoQuality = onSelectAutoQuality,
            onSelectAudioTrack = { track ->
                onSelectAudioTrack(track)
            },
            onDismiss = { showUnifiedMenu = false }
        )
    }

    if (showCastDialog) {
        CastDeviceDialog(
            state = state,
            onDismiss = { showCastDialog = false }
        )
    }

    if (showDownloadDialog && state.activeVideo != null) {
        DownloadOptionsDialog(
            state = state,
            onDownloadVideo = { quality, audio ->
                val active = state.activeVideo ?: return@DownloadOptionsDialog
                showDownloadDialog = false
                onDownload(active, quality, audio, false)
            },
            onDownloadAudio = { audio ->
                val active = state.activeVideo ?: return@DownloadOptionsDialog
                showDownloadDialog = false
                onDownload(active, null, audio, true)
            },
            onDismiss = { showDownloadDialog = false }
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
    hasRelatedVideos: Boolean = false,
    onScrubStart: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    onMinimize: () -> Unit,
    onOpenUnifiedMenu: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenLandscapeUpNext: () -> Unit = {}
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
        // Top HUD: Minimize + ONE unified control button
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
                    append(
                        if (state.isAutoQuality) {
                            "Auto (${state.selectedQuality?.qualityLabel ?: "Best"})"
                        } else {
                            state.selectedQuality?.qualityLabel ?: "Auto"
                        }
                    )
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
                val isLive = state.activeVideo?.isLive == true
                Text(
                    text = if (isLive) "• LIVE" else "${Formatters.formatMillis(displayedPosMs)} / ${Formatters.formatMillis(state.durationMs)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MonochromeColors.PureLight,
                        fontWeight = if (isLive) FontWeight.Bold else FontWeight.Normal
                    )
                )
                if (state.isFullscreen && hasRelatedVideos) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x88141418))
                            .border(0.7.dp, MonochromeColors.SpecularBright, RoundedCornerShape(50))
                            .clickable(onClick = onOpenLandscapeUpNext)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "More videos",
                            tint = MonochromeColors.PureLight,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "More videos",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MonochromeColors.PureLight,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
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
private fun LandscapeUpNextTray(
    videos: List<VideoItem>,
    onPlayVideo: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var dragSum by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0xCC060609), Color(0xF0060609))
                )
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragSum > 70f) onDismiss()
                        dragSum = 0f
                    },
                    onDragCancel = { dragSum = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        dragSum = (dragSum + dragAmount).coerceAtLeast(0f)
                    }
                )
            }
            .padding(top = 18.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Drag handle pill + header
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(42.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0x88FFFFFF))
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "More videos",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = MonochromeColors.PureLight,
                    fontWeight = FontWeight.Bold
                )
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x44FFFFFF))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Hide",
                    tint = MonochromeColors.PureLight,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Hide",
                    style = MaterialTheme.typography.labelSmall.copy(color = MonochromeColors.PureLight)
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(videos.take(20), key = { "land_rec_${it.url}" }) { video ->
                Column(
                    modifier = Modifier
                        .width(192.dp)
                        .clickable { onPlayVideo(video.url) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF141418))
                            .border(0.7.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                    ) {
                        AsyncImage(
                            model = video.thumbnailUrl,
                            contentDescription = video.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        val badge = if (video.isLive) "LIVE" else Formatters.formatDuration(video.durationSeconds)
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MonochromeColors.PureLight,
                                fontWeight = if (video.isLive) FontWeight.Bold else FontWeight.Medium
                            ),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (video.isLive) Color(0xE6CC1818) else Color(0xCC000000))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = MonochromeColors.PureLight,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = video.channelName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MonochromeColors.Silver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoDetailsBody(
    state: PlayerUiState,
    isSubscribed: Boolean,
    isLiked: Boolean,
    isYouTubeConnected: Boolean,
    liveChatState: LiveChatUiState,
    commentsState: CommentsUiState,
    expandDescription: Boolean,
    onToggleDescription: () -> Unit,
    onOpenUnifiedMenu: () -> Unit,
    onOpenDownload: () -> Unit,
    onSaveCurrentToPlaylist: (() -> Unit)?,
    onToggleLike: (String) -> Unit,
    onToggleLiveChat: (Boolean) -> Unit,
    onSwitchLiveChatMode: (LiveChatMode) -> Unit,
    onToggleComments: (Boolean) -> Unit,
    onPostComment: (String) -> Unit,
    onRequireSignIn: () -> Unit,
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
        if (!state.guardianStatus.isNullOrBlank()) {
            item(key = "guardian_status_banner") {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MonochromeColors.GlassFillLow)
                        .border(0.8.dp, MonochromeColors.SpecularBright, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = MonochromeColors.PureLight,
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 1.6.dp
                    )
                    Text(
                        text = state.guardianStatus,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MonochromeColors.PureLight,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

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

            // Quick Action Pills: Like, Live Chat / Comments, and Player Menu
            item(key = "unified_control_button") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val displayedLikes = if (isLiked) activeVideo.likeCount.coerceAtLeast(0L) + 1L else activeVideo.likeCount
                    MonochromeGlassPill(
                        label = when {
                            isLiked && displayedLikes > 0L -> "Liked • ${Formatters.formatCompactCount(displayedLikes, "")}".trim()
                            isLiked -> "Liked"
                            displayedLikes > 0L -> Formatters.formatCompactCount(displayedLikes, "")
                            else -> "Like"
                        },
                        icon = Icons.Rounded.ThumbUp,
                        selected = isLiked,
                        onClick = { onToggleLike(activeVideo.url) }
                    )

                    if (!state.isOffline && !activeVideo.isLive) {
                        MonochromeGlassPill(
                            label = "Download",
                            icon = Icons.Rounded.Download,
                            onClick = onOpenDownload
                        )
                    }

                    if (onSaveCurrentToPlaylist != null) {
                        MonochromeGlassPill(
                            label = "Save",
                            icon = Icons.Rounded.PlaylistAdd,
                            onClick = onSaveCurrentToPlaylist
                        )
                    }

                    if (activeVideo.isLive || liveChatState.isAvailable) {
                        MonochromeGlassPill(
                            label = if (liveChatState.messages.isNotEmpty()) {
                                "Live Chat (${liveChatState.messages.size})"
                            } else {
                                "Live Chat"
                            },
                            icon = Icons.Rounded.ChatBubbleOutline,
                            selected = liveChatState.isExpanded,
                            onClick = { onToggleLiveChat(!liveChatState.isExpanded) }
                        )
                    }

                    if (!activeVideo.isLive) {
                        MonochromeGlassPill(
                            label = if (commentsState.comments.isNotEmpty()) {
                                "Comments (${commentsState.comments.size})"
                            } else {
                                "Comments"
                            },
                            icon = Icons.Rounded.Forum,
                            selected = commentsState.isExpanded,
                            onClick = { onToggleComments(!commentsState.isExpanded) }
                        )
                    }

                    MonochromeGlassPill(
                        label = "Menu • ${state.selectedQuality?.qualityLabel ?: "Auto"} • ${formatSpeedLabel(state.playbackSpeed)}",
                        icon = Icons.Rounded.Tune,
                        onClick = onOpenUnifiedMenu
                    )
                }
            }

            if (liveChatState.isExpanded) {
                item(key = "live_chat_card") {
                    LiveChatPanel(
                        state = liveChatState,
                        onCollapse = { onToggleLiveChat(false) },
                        onSwitchMode = onSwitchLiveChatMode
                    )
                }
            }

            if (commentsState.isExpanded && !activeVideo.isLive) {
                item(key = "comments_card") {
                    VideoCommentsPanel(
                        state = commentsState,
                        isYouTubeConnected = isYouTubeConnected,
                        onCollapse = { onToggleComments(false) },
                        onPost = onPostComment,
                        onRequireSignIn = onRequireSignIn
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
    isFillScreenMode: Boolean,
    zoomScale: Float,
    ambientModeEnabled: Boolean,
    onToggleScreenMode: () -> Unit,
    onResetZoom: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onToggleAudioOnly: () -> Unit,
    onToggleAmbientMode: () -> Unit,
    onOpenCast: () -> Unit,
    onEnterPip: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onSaveToPlaylist: (() -> Unit)?,
    onSelectQuality: (VideoStreamOption) -> Unit,
    onSelectAutoQuality: () -> Unit,
    onSelectAudioTrack: (AudioStreamOption) -> Unit,
    onDismiss: () -> Unit
) {
    val activeVideo = state.activeVideo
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
                            QualityOptionRow(
                                title = "Auto (Recommended)",
                                subtitle = "Adapts to network speed • Now ${state.selectedQuality?.qualityLabel ?: "Best"}",
                                isSelected = !state.isAudioOnly && state.isAutoQuality,
                                onClick = onSelectAutoQuality
                            )
                            activeVideo.videoStreams.forEach { option ->
                                QualityOptionRow(
                                    title = option.qualityLabel,
                                    subtitle = "${option.formatName} • ${if (option.isVideoOnly) "Adaptive HD" else "Progressive"}",
                                    isSelected = !state.isAudioOnly && !state.isAutoQuality && option.id == state.selectedQuality?.id,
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
                            text = "Screen, Ambient & Cast",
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
                                icon = Icons.Rounded.BlurOn,
                                selected = ambientModeEnabled,
                                onClick = onToggleAmbientMode
                            )
                            MonochromeGlassPill(
                                label = "Cast Video",
                                icon = Icons.Rounded.Cast,
                                onClick = onOpenCast
                            )
                            MonochromeGlassPill(
                                label = if (isFillScreenMode) "Original Ratio" else "Fill Screen",
                                icon = Icons.Rounded.AspectRatio,
                                selected = isFillScreenMode,
                                onClick = onToggleScreenMode
                            )
                            if (zoomScale > 1.05f) {
                                MonochromeGlassPill(
                                    label = String.format(Locale.US, "Reset %.1fx", zoomScale),
                                    icon = Icons.Rounded.ZoomIn,
                                    onClick = onResetZoom
                                )
                            }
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
                    }
                }
            }
        }
    }
}

@Composable
private fun CastDeviceDialog(
    state: PlayerUiState,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activeVideo = state.activeVideo
    val videoStreamUrl = state.selectedQuality?.url ?: activeVideo?.hlsUrl

    Dialog(onDismissRequest = onDismiss) {
        FrostedGlassCard(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xF00B0B0E), RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cast,
                            contentDescription = null,
                            tint = MonochromeColors.PureLight
                        )
                        Text("Cast to Device", style = MaterialTheme.typography.headlineSmall)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MonochromeColors.Silver
                        )
                    }
                }

                Text(
                    text = state.displayTitle.ifBlank { "Active Video" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MonochromeColors.Silver,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)

                QualityOptionRow(
                    title = "Wireless Cast / Smart TV Screen",
                    subtitle = "Open system Cast settings to mirror or connect to a TV",
                    isSelected = false,
                    onClick = {
                        onDismiss()
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_CAST_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    }
                )

                if (!videoStreamUrl.isNullOrBlank()) {
                    QualityOptionRow(
                        title = "Cast Stream to Receiver App",
                        subtitle = "Send direct media stream to VLC, Web Video Caster, DLNA or TV player",
                        isSelected = false,
                        onClick = {
                            onDismiss()
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(Uri.parse(videoStreamUrl), "video/*")
                                putExtra("title", state.displayTitle)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(intent, "Cast Stream").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    )
                }

                if (activeVideo != null && activeVideo.url.isNotBlank()) {
                    QualityOptionRow(
                        title = "Send Link to TV / Nearby Device",
                        subtitle = "Share YouTube video URL to Smart TV YouTube or Nearby Share",
                        isSelected = false,
                        onClick = {
                            onDismiss()
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, activeVideo.title)
                                putExtra(Intent.EXTRA_TEXT, activeVideo.url)
                            }
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(sendIntent, "Cast or Share Video").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadOptionsDialog(
    state: PlayerUiState,
    onDownloadVideo: (VideoStreamOption, AudioStreamOption?) -> Unit,
    onDownloadAudio: (AudioStreamOption?) -> Unit,
    onDismiss: () -> Unit
) {
    val activeVideo = state.activeVideo ?: return
    val selectedAudio = state.selectedAudio ?: activeVideo.audioStreams.firstOrNull()

    Dialog(onDismissRequest = onDismiss) {
        FrostedGlassCard(
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .background(Color(0xF00B0B0E), RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = MonochromeColors.PureLight
                        )
                        Text(
                            text = "Download Video",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MonochromeColors.Silver
                        )
                    }
                }
                Text(
                    text = activeVideo.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MonochromeColors.Silver,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)

                if (selectedAudio != null) {
                    QualityOptionRow(
                        title = "Audio Only (${selectedAudio.shortLabel})",
                        subtitle = selectedAudio.displayLabel,
                        isSelected = false,
                        onClick = { onDownloadAudio(selectedAudio) }
                    )
                }
                activeVideo.videoStreams.take(7).forEach { option ->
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

@Composable
private fun MiniPlayingBars() {
    val transition = rememberInfiniteTransition(label = "miniEq")
    val bar1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "eq1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "eq2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(380), RepeatMode.Reverse),
        label = "eq3"
    )
    Row(
        modifier = Modifier.height(10.dp),
        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(bar1, bar2, bar3).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight(frac)
                    .clip(RoundedCornerShape(1.dp))
                    .background(MonochromeColors.PureLight)
            )
        }
    }
}

@Composable
private fun LiveChatPanel(
    state: LiveChatUiState,
    onCollapse: () -> Unit,
    onSwitchMode: (LiveChatMode) -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var lastSeenCount by remember(state.videoUrl, state.selectedMode) { mutableIntStateOf(0) }
    var unreadCount by remember(state.videoUrl, state.selectedMode) { mutableIntStateOf(0) }

    val isAtBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total == 0) true
            else {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= total - 2
            }
        }
    }

    LaunchedEffect(isAtBottom) {
        if (isAtBottom && unreadCount > 0) {
            unreadCount = 0
        }
    }

    LaunchedEffect(state.messages.size) {
        val size = state.messages.size
        if (size == 0) {
            lastSeenCount = 0
            unreadCount = 0
            return@LaunchedEffect
        }
        val delta = (size - lastSeenCount).coerceAtLeast(0)
        if (lastSeenCount == 0 || isAtBottom) {
            listState.scrollToItem(size - 1)
            unreadCount = 0
        } else if (delta > 0) {
            unreadCount += delta
        }
        lastSeenCount = size
    }

    val pulseTransition = rememberInfiniteTransition(label = "liveDot")
    val liveDotAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "liveDotAlpha"
    )

    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
        FrostedGlassCard(shape = RoundedCornerShape(22.dp)) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!state.isReplay) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MonochromeColors.PureLight.copy(alpha = liveDotAlpha))
                            )
                        }
                        Text(
                            text = if (state.isReplay) "Chat Replay" else "Live Chat",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        if (state.messages.isNotEmpty()) {
                            Text(
                                text = "${state.messages.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MonochromeColors.Silver,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MonochromeColors.GlassFillLow)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Read-only",
                            style = MaterialTheme.typography.labelSmall,
                            color = MonochromeColors.Ash
                        )
                        IconButton(onClick = onCollapse, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Collapse chat",
                                tint = MonochromeColors.Silver
                            )
                        }
                    }
                }

                if (!state.isReplay) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiveChatMode.entries.forEach { mode ->
                            MonochromeGlassPill(
                                label = mode.label,
                                selected = state.selectedMode == mode,
                                onClick = { onSwitchMode(mode) }
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 0.6.dp, color = MonochromeColors.SpecularDim)

                when {
                    state.isLoading && state.messages.isEmpty() -> {
                        Row(
                            modifier = Modifier.padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = MonochromeColors.PureLight,
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text("Connecting to live chat...", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    state.messages.isEmpty() -> {
                        Text(
                            text = state.statusMessage ?: "Waiting for live chat messages...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonochromeColors.Silver,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }

                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 300.dp)
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                                contentPadding = PaddingValues(bottom = 8.dp)
                            ) {
                                items(state.messages, key = { it.id }) { msg ->
                                    LiveChatMessageRow(msg)
                                }
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = unreadCount > 0 && !isAtBottom,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(MonochromeColors.PureLight)
                                        .clickable {
                                            scope.launch {
                                                if (state.messages.isNotEmpty()) {
                                                    listState.animateScrollToItem(state.messages.lastIndex)
                                                }
                                                unreadCount = 0
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (unreadCount == 1) "1 new message" else "$unreadCount new messages",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = Color.Black,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                if (!state.statusMessage.isNullOrBlank() && state.messages.isNotEmpty()) {
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MonochromeColors.Silver
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveChatMessageRow(msg: LiveChatMessage) {
    if (msg.messageKind == LiveChatMessageKind.SYSTEM) {
        Text(
            text = msg.messageText,
            style = MaterialTheme.typography.labelSmall,
            color = MonochromeColors.Ash,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MonochromeColors.GlassFillLow.copy(alpha = 0.45f))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
        return
    }

    val isHighlighted = msg.messageKind != LiveChatMessageKind.CHAT
    val rowBg = when (msg.messageKind) {
        LiveChatMessageKind.SUPER_CHAT, LiveChatMessageKind.SUPER_STICKER -> Color(0x28FFFFFF)
        LiveChatMessageKind.MEMBERSHIP, LiveChatMessageKind.GIFT -> Color(0x18FFFFFF)
        else -> Color.Transparent
    }
    val rowBorder = when (msg.messageKind) {
        LiveChatMessageKind.SUPER_CHAT, LiveChatMessageKind.SUPER_STICKER -> MonochromeColors.SpecularBright
        LiveChatMessageKind.MEMBERSHIP, LiveChatMessageKind.GIFT -> MonochromeColors.SpecularMid
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isHighlighted) {
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(rowBg)
                        .border(0.9.dp, rowBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                } else {
                    Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                }
            ),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(MonochromeColors.Smoke),
            contentAlignment = Alignment.Center
        ) {
            if (msg.authorAvatarUrl.isNotBlank()) {
                AsyncImage(
                    model = msg.authorAvatarUrl,
                    contentDescription = msg.authorName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = MonochromeColors.Silver,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = msg.authorName,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (msg.isAuthorOwner || msg.isAuthorModerator || isHighlighted) {
                            FontWeight.Bold
                        } else {
                            FontWeight.SemiBold
                        },
                        color = if (msg.isAuthorOwner || isHighlighted) MonochromeColors.PureLight else MonochromeColors.Silver
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (msg.isAuthorOwner) {
                    ChatBadgePill("OWNER", inverted = true)
                } else if (msg.isAuthorModerator) {
                    ChatBadgePill("MOD")
                } else if (msg.isAuthorMember) {
                    ChatBadgePill("MEMBER")
                }
                if (msg.isAuthorVerified) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = "Verified",
                        tint = MonochromeColors.PureLight,
                        modifier = Modifier.size(12.dp)
                    )
                }
                if (msg.amountText.isNotBlank()) {
                    ChatBadgePill(msg.amountText, inverted = msg.messageKind == LiveChatMessageKind.SUPER_CHAT)
                }
                if (msg.timestampText.isNotBlank()) {
                    Text(
                        text = msg.timestampText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MonochromeColors.Ash
                    )
                }
            }
            Text(
                text = msg.messageText,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MonochromeColors.PureLight,
                    fontWeight = if (isHighlighted) FontWeight.Medium else FontWeight.Normal
                )
            )
        }
    }
}

@Composable
private fun ChatBadgePill(label: String, inverted: Boolean = false) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
            color = if (inverted) Color.Black else MonochromeColors.PureLight,
            fontWeight = FontWeight.Bold
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (inverted) MonochromeColors.PureLight else Color(0x33FFFFFF))
            .padding(horizontal = 4.dp, vertical = 1.dp)
    )
}

@Composable
internal fun VideoCommentsPanel(
    state: CommentsUiState,
    isYouTubeConnected: Boolean,
    onCollapse: () -> Unit,
    onPost: (String) -> Unit,
    onRequireSignIn: () -> Unit
) {
    var draft by remember { mutableStateOf("") }

    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
        FrostedGlassCard(shape = RoundedCornerShape(20.dp)) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = null,
                            tint = MonochromeColors.PureLight,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Comments",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    IconButton(onClick = onCollapse, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Collapse comments",
                            tint = MonochromeColors.Silver
                        )
                    }
                }

                if (isYouTubeConnected) {
                    ComposerInputRow(
                        value = draft,
                        placeholder = "Add a comment...",
                        isBusy = state.isPosting,
                        onValueChange = { draft = it },
                        onSend = {
                            val text = draft.trim()
                            if (text.isNotEmpty()) {
                                draft = ""
                                onPost(text)
                            }
                        }
                    )
                } else {
                    MonochromeGlassPill(
                        label = "Sign in with YouTube to comment",
                        icon = Icons.Rounded.Login,
                        onClick = onRequireSignIn
                    )
                }

                if (!state.statusMessage.isNullOrBlank()) {
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MonochromeColors.Silver
                    )
                }

                if (state.isLoading && state.comments.isEmpty()) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = MonochromeColors.PureLight,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Text("Loading comments...", style = MaterialTheme.typography.bodySmall)
                    }
                } else if (state.comments.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.comments.forEach { comment ->
                            VideoCommentRow(comment)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoCommentRow(comment: VideoCommentItem) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MonochromeColors.Smoke),
            contentAlignment = Alignment.Center
        ) {
            if (comment.authorAvatarUrl.isNotBlank()) {
                AsyncImage(
                    model = comment.authorAvatarUrl,
                    contentDescription = comment.authorName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = MonochromeColors.Silver,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = comment.authorName,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (comment.publishedText.isNotBlank()) {
                    Text(
                        text = comment.publishedText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MonochromeColors.Silver
                    )
                }
            }
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodySmall.copy(color = MonochromeColors.PureLight)
            )
        }
    }
}

@Composable
private fun ComposerInputRow(
    value: String,
    placeholder: String,
    isBusy: Boolean,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MonochromeColors.Obsidian)
            .border(1.dp, MonochromeColors.SpecularMid, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall.copy(color = MonochromeColors.Ash)
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = MonochromeColors.PureLight),
                cursorBrush = SolidColor(MonochromeColors.PureLight),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (isBusy) {
            CircularProgressIndicator(
                color = MonochromeColors.PureLight,
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp
            )
        } else {
            IconButton(
                onClick = onSend,
                enabled = value.isNotBlank(),
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send",
                    tint = if (value.isNotBlank()) MonochromeColors.PureLight else MonochromeColors.Ash,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun sampleEdgeRegionColor(
    bmp: Bitmap,
    xs: IntRange,
    ys: IntRange
): Color {
    var rSum = 0L
    var gSum = 0L
    var bSum = 0L
    var count = 0
    for (x in xs) {
        if (x !in 0 until bmp.width) continue
        for (y in ys) {
            if (y !in 0 until bmp.height) continue
            val px = bmp.getPixel(x, y)
            rSum += android.graphics.Color.red(px)
            gSum += android.graphics.Color.green(px)
            bSum += android.graphics.Color.blue(px)
            count++
        }
    }
    if (count == 0) return Color(0xFF1A1A20)
    val r = (rSum / count) / 255f
    val g = (gSum / count) / 255f
    val b = (bSum / count) / 255f

    // Boost chroma/luminance gently so dark scenes still yield smooth edge illumination
    val avg = (r + g + b) / 3f
    val satBoost = 1.45f
    val liftedR = ((avg + (r - avg) * satBoost) * 1.15f + 0.08f).coerceIn(0.08f, 0.92f)
    val liftedG = ((avg + (g - avg) * satBoost) * 1.15f + 0.08f).coerceIn(0.08f, 0.92f)
    val liftedB = ((avg + (b - avg) * satBoost) * 1.15f + 0.08f).coerceIn(0.08f, 0.92f)
    return Color(liftedR, liftedG, liftedB, 1f)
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
