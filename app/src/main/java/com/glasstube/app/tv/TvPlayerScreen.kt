package com.glasstube.app.tv

import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.glasstube.app.R
import com.glasstube.app.data.extractor.AudioStreamOption
import com.glasstube.app.data.extractor.VideoDetails
import com.glasstube.app.data.extractor.VideoStreamOption
import com.glasstube.app.player.PlayerUiState
import com.glasstube.app.ui.CommentsUiState
import com.glasstube.app.ui.LiveChatUiState
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.util.Formatters
import kotlinx.coroutines.delay
import kotlin.math.abs

private enum class TvPlayerDrawer {
    NONE,
    SETTINGS,
    DETAILS_AND_COMMENTS,
    LIVE_CHAT
}

/**
 * Fullscreen 10-foot YouTube TV player with remote D-pad / media key bindings,
 * auto-hiding translucent OSD, D-pad scrubbable timeline, Up Next rail, and side panels.
 */
@OptIn(UnstableApi::class)
@Composable
fun TvPlayerScreen(
    state: PlayerUiState,
    player: Player?,
    isSubscribed: Boolean,
    isLiked: Boolean,
    ambientModeEnabled: Boolean,
    liveChatState: LiveChatUiState,
    commentsState: CommentsUiState,
    skipSeconds: Int,
    onClosePlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipBy: (Long) -> Unit,
    onSelectQuality: (VideoStreamOption) -> Unit,
    onSelectAutoQuality: () -> Unit,
    onSelectAudioTrack: (AudioStreamOption) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onToggleAudioOnly: () -> Unit,
    onToggleLike: (String) -> Unit,
    onToggleSubscribe: (String, String, String, Long) -> Unit,
    onSaveToPlaylist: (VideoDetails) -> Unit,
    onToggleLiveChat: (Boolean) -> Unit,
    onToggleComments: (Boolean) -> Unit,
    onOpenChannel: (String) -> Unit,
    onPlayRelated: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    var osdVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var activeDrawer by remember { mutableStateOf(TvPlayerDrawer.NONE) }
    var isFillScreen by remember { mutableStateOf(false) }
    var skipFeedbackText by remember { mutableStateOf<String?>(null) }

    val centerPlayFocus = remember { FocusRequester() }
    val activeVideo = state.activeVideo

    fun wakeOsd() {
        osdVisible = true
        interactionTick++
    }

    LaunchedEffect(osdVisible, interactionTick, state.isPlaying, activeDrawer) {
        if (osdVisible && state.isPlaying && activeDrawer == TvPlayerDrawer.NONE) {
            delay(5_500L)
            osdVisible = false
        }
    }

    LaunchedEffect(skipFeedbackText) {
        if (skipFeedbackText != null) {
            delay(950L)
            skipFeedbackText = null
        }
    }

    LaunchedEffect(osdVisible, activeVideo?.url) {
        if (osdVisible && activeDrawer == TvPlayerDrawer.NONE) {
            runCatching { centerPlayFocus.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MonochromeColors.Obsidian)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Back -> {
                        when {
                            activeDrawer != TvPlayerDrawer.NONE -> {
                                activeDrawer = TvPlayerDrawer.NONE
                                true
                            }
                            osdVisible -> {
                                osdVisible = false
                                true
                            }
                            else -> {
                                onClosePlayer()
                                true
                            }
                        }
                    }
                    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                        onTogglePlayPause()
                        wakeOsd()
                        true
                    }
                    Key.MediaRewind -> {
                        onSkipBy(-skipSeconds * 1000L)
                        skipFeedbackText = "-${skipSeconds}s"
                        wakeOsd()
                        true
                    }
                    Key.MediaFastForward -> {
                        onSkipBy(skipSeconds * 1000L)
                        skipFeedbackText = "+${skipSeconds}s"
                        wakeOsd()
                        true
                    }
                    else -> {
                        if (!osdVisible && activeDrawer == TvPlayerDrawer.NONE) {
                            when (event.key) {
                                Key.DirectionLeft -> {
                                    onSkipBy(-skipSeconds * 1000L)
                                    skipFeedbackText = "-${skipSeconds}s"
                                    wakeOsd()
                                    true
                                }
                                Key.DirectionRight -> {
                                    onSkipBy(skipSeconds * 1000L)
                                    skipFeedbackText = "+${skipSeconds}s"
                                    wakeOsd()
                                    true
                                }
                                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                                    onTogglePlayPause()
                                    wakeOsd()
                                    true
                                }
                                Key.DirectionUp, Key.DirectionDown -> {
                                    wakeOsd()
                                    true
                                }
                                else -> false
                            }
                        } else {
                            interactionTick++
                            false
                        }
                    }
                }
            }
    ) {
        // Optional subtle Ambient Lighting behind widescreen player
        val thumbUrl = activeVideo?.thumbnailUrl ?: state.offlineDownload?.thumbnailUrl.orEmpty()
        if (ambientModeEnabled && thumbUrl.isNotBlank() && !state.isAudioOnly) {
            AsyncImage(
                model = thumbUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(54.dp)
                    .alpha(0.32f)
            )
        }

        // Hardware Video Surface
        if (state.isAudioOnly) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = "Audio Only",
                        tint = MonochromeColors.PureLight,
                        modifier = Modifier.size(64.dp)
                    )
                    Text(
                        text = activeVideo?.title ?: state.offlineDownload?.title ?: "Audio Playback",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text("Audio-Only Saver Active", style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.player_texture_view, null, false) as PlayerView).apply {
                        useController = false
                        resizeMode = if (isFillScreen) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    }
                },
                update = { view ->
                    if (view.player !== player) view.player = player
                    view.resizeMode = if (isFillScreen) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                    view.keepScreenOn = state.isPlaying
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (state.isLoadingStream || state.isBuffering) {
            CircularProgressIndicator(
                color = MonochromeColors.PureLight,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        skipFeedbackText?.let { skipTxt ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(Color(0xBB000000))
                    .border(1.2.dp, MonochromeColors.SpecularBright, CircleShape)
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = skipTxt,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = MonochromeColors.PureLight,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        if (!state.errorMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xE80A0A0E))
                    .border(1.dp, MonochromeColors.SpecularBright, RoundedCornerShape(20.dp))
                    .padding(28.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(state.errorMessage, style = MaterialTheme.typography.titleMedium)
                    TvPillButton(label = "Retry", icon = Icons.Rounded.Refresh, selected = true, onClick = onRetry)
                }
            }
        }

        // YouTube TV On-Screen Display (OSD)
        AnimatedVisibility(
            visible = osdVisible && activeDrawer == TvPlayerDrawer.NONE,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xCC000000),
                                Color(0x33000000),
                                Color(0x44000000),
                                Color(0xEB000000)
                            )
                        )
                    )
                    .padding(horizontal = 42.dp, vertical = 26.dp)
            ) {
                // Top Row: Title + Creator (Left) & Active Quality/Speed + Close (Right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = activeVideo?.title ?: state.offlineDownload?.title ?: "PixcleTube TV",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val creator = activeVideo?.channelName ?: state.offlineDownload?.channelName.orEmpty()
                        val views = if ((activeVideo?.viewCount ?: -1L) >= 0L) {
                            Formatters.formatCompactCount(activeVideo!!.viewCount, "views")
                        } else ""
                        Text(
                            text = listOf(creator, views).filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MonochromeColors.Silver
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val qBadge = if (state.isAutoQuality) {
                            "Auto (${state.selectedQuality?.qualityLabel ?: "Best"})"
                        } else {
                            state.selectedQuality?.qualityLabel ?: "Auto"
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MonochromeColors.GlassFillMid)
                                .border(1.dp, MonochromeColors.SpecularBright, CircleShape)
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            val badge = if (abs(state.playbackSpeed - 1.0f) >= 0.05f) {
                                "$qBadge • ${state.playbackSpeed}x"
                            } else {
                                qBadge
                            }
                            Text(badge, style = MaterialTheme.typography.labelMedium)
                        }
                        TvCircleButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Exit Player",
                            onClick = onClosePlayer
                        )
                    }
                }

                // Bottom Controls Stack: Center Transport + Scrubbing Bar + Action Pills + Up Next
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Transport Row + Timestamps
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Formatters.formatMillis(state.positionMs),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TvCircleButton(
                                icon = Icons.Rounded.FastRewind,
                                contentDescription = "Rewind ${skipSeconds}s",
                                onClick = {
                                    onSkipBy(-skipSeconds * 1000L)
                                    wakeOsd()
                                }
                            )
                            TvCircleButton(
                                icon = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause" else "Play",
                                selected = true,
                                size = 56.dp,
                                onClick = {
                                    onTogglePlayPause()
                                    wakeOsd()
                                },
                                modifier = Modifier.focusRequester(centerPlayFocus)
                            )
                            TvCircleButton(
                                icon = Icons.Rounded.FastForward,
                                contentDescription = "Forward ${skipSeconds}s",
                                onClick = {
                                    onSkipBy(skipSeconds * 1000L)
                                    wakeOsd()
                                }
                            )
                        }
                        Text(
                            text = Formatters.formatMillis(state.durationMs),
                            style = MaterialTheme.typography.labelLarge,
                            color = MonochromeColors.Silver
                        )
                    }

                    // D-pad Focusable Seekbar (Left/Right jumps cleanly!)
                    TvDpadSeekBar(
                        positionMs = state.positionMs,
                        durationMs = state.durationMs,
                        onScrubStep = { deltaMs ->
                            onSkipBy(deltaMs)
                            wakeOsd()
                        }
                    )

                    // Action Pills Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeVideo != null) {
                            TvPillButton(
                                label = if (isLiked) "Liked" else "Like",
                                icon = Icons.Rounded.ThumbUp,
                                selected = isLiked,
                                onClick = {
                                    onToggleLike(activeVideo.url)
                                    wakeOsd()
                                }
                            )
                            TvPillButton(
                                label = if (isSubscribed) "Subscribed" else "Subscribe",
                                icon = if (isSubscribed) Icons.Rounded.Check else null,
                                selected = !isSubscribed,
                                onClick = {
                                    onToggleSubscribe(
                                        activeVideo.channelUrl,
                                        activeVideo.channelName,
                                        activeVideo.channelAvatarUrl,
                                        activeVideo.subscriberCount
                                    )
                                    wakeOsd()
                                }
                            )
                            TvPillButton(
                                label = "Save",
                                icon = Icons.Rounded.PlaylistAdd,
                                onClick = {
                                    onSaveToPlaylist(activeVideo)
                                    wakeOsd()
                                }
                            )
                            TvPillButton(
                                label = "Description & Comments",
                                icon = Icons.Rounded.Description,
                                onClick = {
                                    onToggleComments(true)
                                    activeDrawer = TvPlayerDrawer.DETAILS_AND_COMMENTS
                                }
                            )
                            if (activeVideo.isLive || liveChatState.isAvailable) {
                                TvPillButton(
                                    label = "Live Chat",
                                    icon = Icons.Rounded.Forum,
                                    onClick = {
                                        onToggleLiveChat(true)
                                        activeDrawer = TvPlayerDrawer.LIVE_CHAT
                                    }
                                )
                            }
                        }
                        TvPillButton(
                            label = "Settings",
                            icon = Icons.Rounded.Tune,
                            onClick = { activeDrawer = TvPlayerDrawer.SETTINGS }
                        )
                    }

                    // Up Next Horizontal Peek Shelf
                    val related = activeVideo?.relatedVideos.orEmpty()
                    if (related.isNotEmpty()) {
                        Text(
                            text = "Up Next",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(related.take(12), key = { it.url }) { item ->
                                TvVideoCard(
                                    video = item,
                                    cardWidth = 236.dp,
                                    onClick = { onPlayRelated(item.url) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Right-side Drawer for Settings / Details & Comments / Live Chat
        AnimatedVisibility(
            visible = activeDrawer != TvPlayerDrawer.NONE,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(420.dp)
                    .background(Color(0xF50A0A0E))
                    .border(1.dp, MonochromeColors.SpecularBright)
                    .padding(24.dp)
            ) {
                when (activeDrawer) {
                    TvPlayerDrawer.SETTINGS -> {
                        TvPlayerSettingsDrawerContent(
                            state = state,
                            isFillScreen = isFillScreen,
                            onSelectAutoQuality = onSelectAutoQuality,
                            onSelectQuality = onSelectQuality,
                            onSelectAudioTrack = onSelectAudioTrack,
                            onSetPlaybackSpeed = onSetPlaybackSpeed,
                            onToggleAudioOnly = onToggleAudioOnly,
                            onToggleFillScreen = { isFillScreen = !isFillScreen },
                            onClose = { activeDrawer = TvPlayerDrawer.NONE }
                        )
                    }

                    TvPlayerDrawer.DETAILS_AND_COMMENTS -> {
                        TvPlayerDetailsCommentsDrawerContent(
                            video = activeVideo,
                            commentsState = commentsState,
                            onOpenChannel = {
                                val chUrl = activeVideo?.channelUrl.orEmpty()
                                if (chUrl.isNotBlank()) {
                                    activeDrawer = TvPlayerDrawer.NONE
                                    onOpenChannel(chUrl)
                                }
                            },
                            onClose = { activeDrawer = TvPlayerDrawer.NONE }
                        )
                    }

                    TvPlayerDrawer.LIVE_CHAT -> {
                        TvPlayerLiveChatDrawerContent(
                            liveChatState = liveChatState,
                            onClose = { activeDrawer = TvPlayerDrawer.NONE }
                        )
                    }

                    TvPlayerDrawer.NONE -> Unit
                }
            }
        }
    }
}

@Composable
private fun TvDpadSeekBar(
    positionMs: Long,
    durationMs: Long,
    onScrubStep: (Long) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val fraction = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (focused) 14.dp else 8.dp)
            .clip(CircleShape)
            .background(Color(0x38FFFFFF))
            .border(
                width = if (focused) 1.5.dp else 0.dp,
                color = if (focused) MonochromeColors.PureLight else Color.Transparent,
                shape = CircleShape
            )
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionLeft -> {
                            onScrubStep(-10_000L)
                            true
                        }
                        Key.DirectionRight -> {
                            onScrubStep(10_000L)
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .focusable()
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .background(MonochromeColors.PureLight, CircleShape)
        )
    }
}

@Composable
private fun TvPlayerSettingsDrawerContent(
    state: PlayerUiState,
    isFillScreen: Boolean,
    onSelectAutoQuality: () -> Unit,
    onSelectQuality: (VideoStreamOption) -> Unit,
    onSelectAudioTrack: (AudioStreamOption) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onToggleAudioOnly: () -> Unit,
    onToggleFillScreen: () -> Unit,
    onClose: () -> Unit
) {
    val activeVideo = state.activeVideo
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Player Settings", style = MaterialTheme.typography.headlineSmall)
            TvCircleButton(icon = Icons.Rounded.Close, contentDescription = "Close", size = 38.dp, onClick = onClose)
        }
        HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvPillButton(
                label = if (isFillScreen) "Fill Screen" else "Original Fit",
                icon = Icons.Rounded.AspectRatio,
                selected = isFillScreen,
                onClick = onToggleFillScreen
            )
            TvPillButton(
                label = if (state.isAudioOnly) "Audio Only On" else "Audio Only",
                icon = Icons.Rounded.Headphones,
                selected = state.isAudioOnly,
                onClick = onToggleAudioOnly
            )
        }

        HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Speed, contentDescription = null, tint = MonochromeColors.Silver, modifier = Modifier.size(18.dp))
            Text("Playback Speed", style = MaterialTheme.typography.titleMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                TvPillButton(
                    label = if (spd == 1.0f) "1x" else "${spd}x",
                    selected = abs(state.playbackSpeed - spd) < 0.05f,
                    onClick = { onSetPlaybackSpeed(spd) }
                )
            }
        }

        HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Videocam, contentDescription = null, tint = MonochromeColors.Silver, modifier = Modifier.size(18.dp))
            Text("Video Quality", style = MaterialTheme.typography.titleMedium)
        }
        if (activeVideo == null || state.isOffline || activeVideo.videoStreams.isEmpty()) {
            Text("Quality options unavailable.", style = MaterialTheme.typography.bodySmall)
        } else {
            TvSelectRow(
                title = "Auto (Recommended)",
                subtitle = "Adapts to connection • Now ${state.selectedQuality?.qualityLabel ?: "Best"}",
                selected = !state.isAudioOnly && state.isAutoQuality,
                onClick = onSelectAutoQuality
            )
            activeVideo.videoStreams.forEach { q ->
                TvSelectRow(
                    title = q.qualityLabel,
                    subtitle = "${q.formatName} • ${if (q.isVideoOnly) "Adaptive HD" else "Progressive"}",
                    selected = !state.isAudioOnly && !state.isAutoQuality && q.id == state.selectedQuality?.id,
                    onClick = { onSelectQuality(q) }
                )
            }
        }

        HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Headphones, contentDescription = null, tint = MonochromeColors.Silver, modifier = Modifier.size(18.dp))
            Text("Audio Track", style = MaterialTheme.typography.titleMedium)
        }
        if (activeVideo == null || state.isOffline || activeVideo.audioStreams.isEmpty()) {
            Text("Default Audio", style = MaterialTheme.typography.bodySmall)
        } else {
            activeVideo.audioStreams.forEach { track ->
                TvSelectRow(
                    title = track.shortLabel,
                    subtitle = track.displayLabel,
                    selected = track.id == state.selectedAudio?.id,
                    onClick = { onSelectAudioTrack(track) }
                )
            }
        }
    }
}

@Composable
private fun TvPlayerDetailsCommentsDrawerContent(
    video: VideoDetails?,
    commentsState: CommentsUiState,
    onOpenChannel: () -> Unit,
    onClose: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Details & Comments", style = MaterialTheme.typography.headlineSmall)
            TvCircleButton(icon = Icons.Rounded.Close, contentDescription = "Close", size = 38.dp, onClick = onClose)
        }
        HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (video != null) {
                item {
                    TvPillButton(label = "Visit ${video.channelName}", onClick = onOpenChannel)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = video.description.ifBlank { "No description available." },
                        style = MaterialTheme.typography.bodySmall,
                        color = MonochromeColors.Silver
                    )
                    HorizontalDivider(
                        thickness = 0.8.dp,
                        color = MonochromeColors.SpecularDim,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, tint = MonochromeColors.Silver, modifier = Modifier.size(18.dp))
                    Text("Comments", style = MaterialTheme.typography.titleMedium)
                }
            }

            if (commentsState.isLoading) {
                item {
                    CircularProgressIndicator(color = MonochromeColors.PureLight)
                }
            } else if (commentsState.comments.isEmpty()) {
                item { Text("No comments loaded.", style = MaterialTheme.typography.bodySmall) }
            } else {
                items(commentsState.comments, key = { it.id }) { comment ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF14141A))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${comment.authorName} • ${comment.publishedText}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MonochromeColors.Silver
                        )
                        Text(
                            text = comment.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MonochromeColors.PureLight
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvPlayerLiveChatDrawerContent(
    liveChatState: LiveChatUiState,
    onClose: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (liveChatState.isReplay) "Chat Replay" else "Live Chat",
                style = MaterialTheme.typography.headlineSmall
            )
            TvCircleButton(icon = Icons.Rounded.Close, contentDescription = "Close", size = 38.dp, onClick = onClose)
        }
        HorizontalDivider(thickness = 0.8.dp, color = MonochromeColors.SpecularDim)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(liveChatState.messages, key = { it.id }) { msg ->
                val isHighlighted = msg.messageKind != com.glasstube.app.data.account.LiveChatMessageKind.CHAT &&
                    msg.messageKind != com.glasstube.app.data.account.LiveChatMessageKind.SYSTEM
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isHighlighted) Color(0xFF23232D) else Color(0xFF14141A))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = msg.authorName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (msg.isAuthorOwner || isHighlighted) MonochromeColors.PureLight else MonochromeColors.Silver,
                            fontWeight = FontWeight.Bold
                        )
                        val badge = when {
                            msg.isAuthorOwner -> "OWNER"
                            msg.isAuthorModerator -> "MOD"
                            msg.isAuthorMember -> "MEMBER"
                            else -> null
                        }
                        if (badge != null) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MonochromeColors.PureLight
                            )
                        }
                        if (msg.amountText.isNotBlank()) {
                            Text(
                                text = msg.amountText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MonochromeColors.PureLight,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = msg.messageText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MonochromeColors.PureLight
                    )
                }
            }
        }
    }
}
