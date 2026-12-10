package com.glasstube.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.glasstube.app.ui.AppTab
import com.glasstube.app.ui.MainViewModel
import com.glasstube.app.ui.screens.ChannelSheet
import com.glasstube.app.ui.screens.ExpandedPlayerScreen
import com.glasstube.app.ui.screens.ExploreScreen
import com.glasstube.app.ui.screens.LibraryScreen
import com.glasstube.app.ui.screens.MiniPlayerCapsule
import com.glasstube.app.ui.screens.SubscriptionsScreen
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.GlassTubeTheme
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.liquidGlassOverlay
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Playback & downloads continue even if notification permission is declined */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        requestNotificationPermissionIfNeeded()
        handleIncomingVideoIntent(intent)

        setContent {
            GlassTubeTheme {
                GlassTubeRoot(
                    viewModel = viewModel,
                    onEnterPip = ::triggerPipMode,
                    onFullscreenChanged = ::applyFullscreenState
                )
            }
        }
    }

    private fun applyFullscreenState(isFullscreen: Boolean) {
        requestedOrientation = if (isFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isFullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingVideoIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val state = viewModel.playerManager.uiState.value
        if (state.isExpanded && state.isPlaying && !state.isAudioOnly) {
            triggerPipMode()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        viewModel.playerManager.setPipMode(isInPictureInPictureMode)
    }

    private fun triggerPipMode() {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .build()
        enterPictureInPictureMode(params)
    }

    private fun handleIncomingVideoIntent(intent: Intent?) {
        val uriString = intent?.dataString ?: return
        if (uriString.contains("youtube.com") || uriString.contains("youtu.be")) {
            viewModel.playVideo(uriString)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@Composable
private fun GlassTubeRoot(
    viewModel: MainViewModel,
    onEnterPip: () -> Unit,
    onFullscreenChanged: (Boolean) -> Unit
) {
    val selectedTab by viewModel.selectedTab.collectAsState()
    val exploreState by viewModel.exploreState.collectAsState()
    val subscriptions by viewModel.subscriptions.collectAsState()
    val subsFeedState by viewModel.subscriptionsFeedState.collectAsState()
    val watchHistory by viewModel.watchHistory.collectAsState()
    val downloads by viewModel.downloads.collectAsState()
    val channelState by viewModel.channelState.collectAsState()
    val playerState by viewModel.playerManager.uiState.collectAsState()
    val mediaController by viewModel.playerManager.controllerFlow.collectAsState()

    val hazeState = rememberHazeState()
    val focusManager = LocalFocusManager.current
    val view = LocalView.current

    LaunchedEffect(playerState.isFullscreen, view) {
        onFullscreenChanged(playerState.isFullscreen)
    }

    BackHandler(enabled = channelState.isOpen || playerState.isExpanded) {
        when {
            channelState.isOpen -> viewModel.closeChannel()
            playerState.isFullscreen -> viewModel.playerManager.setFullscreen(false)
            playerState.isExpanded -> viewModel.playerManager.setExpanded(false)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Backdrop + active tab content marked as hazeSource for floating Liquid Glass overlays
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState)
        ) {
            AmbientMonochromeBackdrop()

            val bottomPad = if (playerState.hasActiveSession) 176.dp else 104.dp
            val topPad = 112.dp

            when (selectedTab) {
                AppTab.EXPLORE -> {
                    ExploreScreen(
                        state = exploreState,
                        topContentPadding = topPad,
                        bottomContentPadding = bottomPad,
                        onTopicSelected = { query ->
                            if (query.isEmpty()) viewModel.loadExploreFeed() else viewModel.submitSearch(query)
                        },
                        onVideoClick = viewModel::playVideo,
                        onChannelClick = viewModel::openChannel,
                        onLoadMore = viewModel::loadMoreExplore,
                        onRetry = {
                            val active = exploreState.activeQuery
                            if (active == null || active.isBlank()) {
                                viewModel.loadExploreFeed()
                            } else {
                                viewModel.submitSearch(active)
                            }
                        }
                    )
                }

                AppTab.SUBSCRIPTIONS -> {
                    SubscriptionsScreen(
                        subscriptions = subscriptions,
                        feedState = subsFeedState,
                        topContentPadding = topPad,
                        bottomContentPadding = bottomPad,
                        onRefresh = { viewModel.refreshSubscriptionsFeed() },
                        onVideoClick = viewModel::playVideo,
                        onChannelClick = viewModel::openChannel
                    )
                }

                AppTab.LIBRARY -> {
                    LibraryScreen(
                        downloads = downloads,
                        history = watchHistory,
                        topContentPadding = topPad,
                        bottomContentPadding = bottomPad,
                        onPlayOffline = viewModel::playOffline,
                        onDeleteDownload = viewModel::deleteDownload,
                        onPlayHistoryVideo = viewModel::playVideo,
                        onDeleteHistoryItem = viewModel::deleteHistoryItem,
                        onClearHistory = viewModel::clearHistory
                    )
                }
            }
        }

        // Floating Liquid Glass Top Search & Brand Bar
        LiquidGlassSearchHeader(
            query = exploreState.searchQuery,
            hazeState = hazeState,
            onQueryChange = viewModel::updateSearchQuery,
            onSubmit = {
                focusManager.clearFocus()
                viewModel.selectTab(AppTab.EXPLORE)
                viewModel.submitSearch()
            },
            onClear = {
                focusManager.clearFocus()
                viewModel.loadExploreFeed()
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        )

        // Floating Liquid Glass Mini-Player + Bottom Nav Pill
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedVisibility(
                visible = playerState.hasActiveSession && !playerState.isExpanded,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                MiniPlayerCapsule(
                    state = playerState,
                    hazeState = hazeState,
                    onExpand = { viewModel.playerManager.setExpanded(true) },
                    onTogglePlayPause = viewModel.playerManager::togglePlayPause,
                    onClose = viewModel.playerManager::stopAndClose
                )
            }

            LiquidGlassBottomBar(
                selectedTab = selectedTab,
                hazeState = hazeState,
                onSelectTab = viewModel::selectTab
            )
        }

        // Channel Overlay Sheet
        AnimatedVisibility(
            visible = channelState.isOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val channelUrl = channelState.details?.url.orEmpty()
            val isChannelSubscribed = subscriptions.any { it.channelUrl == channelUrl }
            ChannelSheet(
                state = channelState,
                isSubscribed = isChannelSubscribed,
                onToggleSubscribe = viewModel::toggleSubscription,
                onVideoClick = viewModel::playVideo,
                onClose = viewModel::closeChannel
            )
        }

        // Expanded Native Video/Audio Player Sheet
        AnimatedVisibility(
            visible = playerState.isExpanded && playerState.hasActiveSession,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut()
        ) {
            val currentChannelUrl = playerState.activeVideo?.channelUrl.orEmpty()
            val isVideoChannelSubscribed = subscriptions.any { it.channelUrl == currentChannelUrl }
            ExpandedPlayerScreen(
                state = playerState,
                player = mediaController,
                isSubscribed = isVideoChannelSubscribed,
                onMinimize = { viewModel.playerManager.setExpanded(false) },
                onTogglePlayPause = viewModel.playerManager::togglePlayPause,
                onSeekTo = viewModel.playerManager::seekTo,
                onSkipBy = viewModel.playerManager::skipBy,
                onSelectQuality = viewModel.playerManager::selectQuality,
                onSelectAudioTrack = viewModel.playerManager::selectAudioTrack,
                onSetPlaybackSpeed = viewModel.playerManager::setPlaybackSpeed,
                onToggleAudioOnly = viewModel.playerManager::toggleAudioOnly,
                onToggleFullscreen = {
                    viewModel.playerManager.setFullscreen(!playerState.isFullscreen)
                },
                onEnterPip = onEnterPip,
                onDownload = viewModel::startDownload,
                onToggleSubscribe = viewModel::toggleSubscription,
                onOpenChannel = { url ->
                    viewModel.playerManager.setExpanded(false)
                    viewModel.openChannel(url)
                },
                onPlayRelated = viewModel::playVideo
            )
        }
    }
}

@Composable
private fun LiquidGlassSearchHeader(
    query: String,
    hazeState: HazeState,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .liquidGlassOverlay(
                hazeState = hazeState,
                shape = RoundedCornerShape(28.dp),
                tintAlpha = 0.10f
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Search",
            tint = MonochromeColors.PureLight,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "Search GlassTube",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MonochromeColors.Silver,
                        letterSpacing = 0.2.sp
                    )
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(color = MonochromeColors.PureLight),
                cursorBrush = SolidColor(MonochromeColors.PureLight),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = MonochromeColors.Silver,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            Text(
                text = "MONO",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MonochromeColors.Ash,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp
                )
            )
        }
    }
}

@Composable
private fun LiquidGlassBottomBar(
    selectedTab: AppTab,
    hazeState: HazeState,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassOverlay(
                hazeState = hazeState,
                shape = RoundedCornerShape(30.dp),
                tintAlpha = 0.12f
            )
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BottomTabItem(
            tab = AppTab.EXPLORE,
            icon = Icons.Rounded.Explore,
            selected = selectedTab == AppTab.EXPLORE,
            onClick = { onSelectTab(AppTab.EXPLORE) },
            modifier = Modifier.weight(1f)
        )
        BottomTabItem(
            tab = AppTab.SUBSCRIPTIONS,
            icon = Icons.Rounded.Subscriptions,
            selected = selectedTab == AppTab.SUBSCRIPTIONS,
            onClick = { onSelectTab(AppTab.SUBSCRIPTIONS) },
            modifier = Modifier.weight(1f)
        )
        BottomTabItem(
            tab = AppTab.LIBRARY,
            icon = Icons.Rounded.VideoLibrary,
            selected = selectedTab == AppTab.LIBRARY,
            onClick = { onSelectTab(AppTab.LIBRARY) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun BottomTabItem(
    tab: AppTab,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) MonochromeColors.PureLight else Color.Transparent
    val fg = if (selected) MonochromeColors.Obsidian else MonochromeColors.Silver

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = tab.label,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = fg,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        )
    }
}
