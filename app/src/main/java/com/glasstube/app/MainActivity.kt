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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.compose.AsyncImage
import com.glasstube.app.data.account.AccountSession
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.ui.AppTab
import com.glasstube.app.ui.MainViewModel
import com.glasstube.app.ui.screens.AccountSheet
import com.glasstube.app.ui.screens.ChannelSheet
import com.glasstube.app.ui.screens.CreatePlaylistDialog
import com.glasstube.app.ui.screens.ExpandedPlayerScreen
import com.glasstube.app.ui.screens.HomeScreen
import com.glasstube.app.ui.screens.LibraryScreen
import com.glasstube.app.ui.screens.MiniPlayerCapsule
import com.glasstube.app.ui.screens.PlaylistDetailSheet
import com.glasstube.app.ui.screens.SaveToPlaylistDialog
import com.glasstube.app.ui.screens.SearchScreen
import com.glasstube.app.ui.screens.SettingsScreen
import com.glasstube.app.ui.screens.ShortsScreen
import com.glasstube.app.ui.screens.SubscriptionsScreen
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.ClearGlassCircleButton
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
        val targetOrientation = if (isFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (requestedOrientation != targetOrientation) {
            requestedOrientation = targetOrientation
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
        val autoPip = viewModel.appSettings.value.autoPip
        if (autoPip && state.isExpanded && state.isPlaying && !state.isAudioOnly) {
            triggerPipMode()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureInMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureInMode, newConfig)
        viewModel.playerManager.setPipMode(isInPictureInPictureInMode)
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
    val appSettings by viewModel.appSettings.collectAsState()
    val homeState by viewModel.homeState.collectAsState()
    val shortsState by viewModel.shortsState.collectAsState()
    val searchState by viewModel.searchState.collectAsState()
    val accountState by viewModel.accountState.collectAsState()
    val isSettingsOpen by viewModel.isSettingsOpen.collectAsState()
    val activePlaylist by viewModel.activePlaylist.collectAsState()
    val playlistPickerVideo by viewModel.playlistPickerVideo.collectAsState()
    val isCreatePlaylistOpen by viewModel.isCreatePlaylistOpen.collectAsState()
    val searchHistory by viewModel.searchHistory.collectAsState()
    val subscriptions by viewModel.subscriptions.collectAsState()
    val subsFeedState by viewModel.subscriptionsFeedState.collectAsState()
    val watchHistory by viewModel.watchHistory.collectAsState()
    val downloads by viewModel.downloads.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val playlistItems by viewModel.playlistItems.collectAsState()
    val channelState by viewModel.channelState.collectAsState()
    val playerState by viewModel.playerManager.uiState.collectAsState()
    val mediaController by viewModel.playerManager.controllerFlow.collectAsState()

    val hazeState = rememberHazeState()
    val view = LocalView.current

    LaunchedEffect(playerState.isFullscreen, playerState.hasActiveSession, playerState.isExpanded, view) {
        val allowFullscreen =
            playerState.isFullscreen && playerState.hasActiveSession && playerState.isExpanded
        if (playerState.isFullscreen && !allowFullscreen) {
            viewModel.playerManager.setFullscreen(false)
        }
        onFullscreenChanged(allowFullscreen)
    }

    BackHandler(
        enabled = channelState.isOpen ||
            playerState.isExpanded ||
            searchState.isOpen ||
            accountState.isOpen ||
            isSettingsOpen ||
            activePlaylist != null
    ) {
        when {
            playerState.isFullscreen -> viewModel.playerManager.setFullscreen(false)
            playerState.isExpanded -> viewModel.playerManager.setExpanded(false)
            isSettingsOpen -> viewModel.closeSettings()
            activePlaylist != null -> viewModel.closePlaylist()
            channelState.isOpen -> viewModel.closeChannel()
            accountState.isOpen -> viewModel.closeAccountSheet()
            searchState.isOpen -> viewModel.closeSearch()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Backdrop + active tab content captured cleanly by Haze for clear refractive overlays
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState)
        ) {
            AmbientMonochromeBackdrop()

            val topPad = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 66.dp
            val bottomPad = if (playerState.hasActiveSession) 176.dp else 104.dp

            when (selectedTab) {
                AppTab.HOME -> {
                    HomeScreen(
                        state = homeState,
                        topContentPadding = topPad,
                        bottomContentPadding = bottomPad,
                        onSelectFilter = viewModel::selectHomeFilter,
                        onOpenSearch = viewModel::openSearch,
                        onRefresh = viewModel::refreshHome,
                        onLoadMore = viewModel::loadMoreHome,
                        onVideoClick = viewModel::playVideo,
                        onShortClick = viewModel::openShortFromFeed,
                        onViewAllShorts = { viewModel.selectTab(AppTab.SHORTS) },
                        onChannelClick = viewModel::openChannel,
                        onSaveToPlaylist = viewModel::openSaveToPlaylist
                    )
                }

                AppTab.SHORTS -> {
                    ShortsScreen(
                        state = shortsState,
                        subscriptions = subscriptions,
                        hazeState = hazeState,
                        isActive = selectedTab == AppTab.SHORTS &&
                            !playerState.isExpanded &&
                            !searchState.isOpen &&
                            !accountState.isOpen &&
                            !isSettingsOpen &&
                            activePlaylist == null &&
                            !channelState.isOpen,
                        bottomContentPadding = bottomPad,
                        onResolveDetails = viewModel::loadShortDetails,
                        onRefresh = viewModel::refreshShorts,
                        onLoadMore = viewModel::loadMoreShorts,
                        onOpenInFullPlayer = viewModel::playVideo,
                        onSaveToPlaylist = { item, details ->
                            val resolvedItem = if (details != null) {
                                VideoItem(
                                    url = details.url,
                                    title = details.title,
                                    channelName = details.channelName,
                                    channelUrl = details.channelUrl,
                                    thumbnailUrl = details.thumbnailUrl,
                                    channelAvatarUrl = details.channelAvatarUrl,
                                    durationSeconds = details.durationSeconds,
                                    viewCount = details.viewCount,
                                    uploadedText = details.uploadDate,
                                    isLive = details.isLive,
                                    isShort = true
                                )
                            } else item
                            viewModel.openSaveToPlaylist(resolvedItem)
                        },
                        onDownload = { details, quality, audio ->
                            viewModel.startDownload(details, quality, audio, audioOnly = false)
                        },
                        onChannelClick = viewModel::openChannel,
                        onToggleSubscribe = viewModel::toggleSubscription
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
                        onShortClick = viewModel::openShortFromFeed,
                        onViewAllShorts = { viewModel.selectTab(AppTab.SHORTS) },
                        onChannelClick = viewModel::openChannel,
                        onSaveToPlaylist = viewModel::openSaveToPlaylist
                    )
                }

                AppTab.LIBRARY -> {
                    LibraryScreen(
                        session = accountState.session,
                        downloads = downloads,
                        history = watchHistory,
                        playlists = playlists,
                        playlistItems = playlistItems,
                        topContentPadding = topPad,
                        bottomContentPadding = bottomPad,
                        onOpenAccount = viewModel::openAccountSheet,
                        onOpenSettings = viewModel::openSettings,
                        onOpenPlaylist = viewModel::openPlaylist,
                        onOpenCreatePlaylist = viewModel::openCreatePlaylist,
                        onPlayOffline = viewModel::playOffline,
                        onDeleteDownload = viewModel::deleteDownload,
                        onPlayHistoryVideo = viewModel::playVideo,
                        onDeleteHistoryItem = viewModel::deleteHistoryItem,
                        onClearHistory = viewModel::clearHistory
                    )
                }
            }
        }

        // Top floating clear liquid-glass corner circles (Account Profile + Search; no top bar)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            AccountCircleButton(
                session = accountState.session,
                hazeState = hazeState,
                refractionMultiplier = appSettings.edgeRefractionLevel,
                onClick = viewModel::openAccountSheet,
                modifier = Modifier.align(Alignment.CenterStart)
            )

            ClearGlassCircleButton(
                hazeState = hazeState,
                refractionMultiplier = appSettings.edgeRefractionLevel,
                onClick = viewModel::openSearch,
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = MonochromeColors.PureLight,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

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
                refractionMultiplier = appSettings.edgeRefractionLevel,
                onSelectTab = viewModel::selectTab
            )
        }

        // Search Page Overlay
        AnimatedVisibility(
            visible = searchState.isOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            SearchScreen(
                state = searchState,
                searchHistory = searchHistory,
                onQueryChange = viewModel::updateSearchQuery,
                onSubmit = viewModel::submitSearch,
                onClearQuery = viewModel::clearActiveSearchResults,
                onDeleteHistory = viewModel::deleteSearchHistory,
                onVideoClick = viewModel::playVideo,
                onChannelClick = { url ->
                    viewModel.closeSearch()
                    viewModel.openChannel(url)
                },
                onLoadMore = viewModel::loadMoreSearch,
                onClose = viewModel::closeSearch,
                onSaveToPlaylist = viewModel::openSaveToPlaylist
            )
        }

        // Local Profile Account Sheet
        AnimatedVisibility(
            visible = accountState.isOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            AccountSheet(
                state = accountState,
                onUpdateProfile = viewModel::updateLocalProfile,
                onCreateProfile = viewModel::createLocalProfile,
                onSwitchProfile = viewModel::switchLocalProfile,
                onDeleteProfile = viewModel::deleteLocalProfile,
                onOpenSettings = {
                    viewModel.closeAccountSheet()
                    viewModel.openSettings()
                },
                onClose = viewModel::closeAccountSheet
            )
        }

        // Playlist Detail Overlay
        AnimatedVisibility(
            visible = activePlaylist != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val playlist = activePlaylist
            if (playlist != null) {
                val items = playlistItems.filter { it.playlistId == playlist.id }
                PlaylistDetailSheet(
                    playlist = playlist,
                    items = items,
                    onPlayVideo = { url ->
                        viewModel.closePlaylist()
                        viewModel.playVideo(url)
                    },
                    onRemoveItem = viewModel::removeVideoFromPlaylist,
                    onDeletePlaylist = viewModel::deletePlaylist,
                    onClose = viewModel::closePlaylist
                )
            }
        }

        // App Settings Overlay (App Icon Picker, Playback Defaults, Glass Refraction)
        AnimatedVisibility(
            visible = isSettingsOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            SettingsScreen(
                state = appSettings,
                onSelectAppIcon = viewModel::selectAppIcon,
                onSelectDefaultQuality = viewModel::setDefaultQuality,
                onSelectSkipSeconds = viewModel::setSkipSeconds,
                onToggleAutoPip = viewModel::setAutoPip,
                onToggleStartAudioOnly = viewModel::setStartAudioOnly,
                onSetRefractionLevel = viewModel::setEdgeRefractionLevel,
                onClearHistory = viewModel::clearHistory,
                onClearSearchHistory = viewModel::clearSearchHistory,
                onClose = viewModel::closeSettings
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
                onShortClick = viewModel::openShortFromFeed,
                onSaveToPlaylist = viewModel::openSaveToPlaylist,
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
                skipSeconds = appSettings.skipSeconds,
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
                onSaveToPlaylist = viewModel::openSaveDetailsToPlaylist,
                onToggleSubscribe = viewModel::toggleSubscription,
                onOpenChannel = { url ->
                    viewModel.playerManager.setExpanded(false)
                    viewModel.openChannel(url)
                },
                onPlayRelated = viewModel::playVideo,
                onSaveRelatedToPlaylist = viewModel::openSaveToPlaylist
            )
        }

        // Dialogs: Save Video to Playlist / Create Playlist
        playlistPickerVideo?.let { video ->
            SaveToPlaylistDialog(
                video = video,
                playlists = playlists,
                playlistItems = playlistItems,
                onToggleInPlaylist = viewModel::toggleVideoInPlaylist,
                onCreatePlaylist = { name, desc ->
                    viewModel.createPlaylist(name, desc, autoSaveVideo = video)
                },
                onDismiss = viewModel::closeSaveToPlaylist
            )
        }

        if (isCreatePlaylistOpen) {
            CreatePlaylistDialog(
                onCreate = { name, desc -> viewModel.createPlaylist(name, desc) },
                onDismiss = viewModel::closeCreatePlaylist
            )
        }
    }
}

@Composable
private fun AccountCircleButton(
    session: AccountSession,
    hazeState: HazeState,
    refractionMultiplier: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ClearGlassCircleButton(
        hazeState = hazeState,
        refractionMultiplier = refractionMultiplier,
        onClick = onClick,
        modifier = modifier
    ) {
        when {
            session.isSignedIn && session.avatarUrl.isNotBlank() -> {
                AsyncImage(
                    model = session.avatarUrl,
                    contentDescription = session.displayName.ifBlank { session.username },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .border(1.dp, MonochromeColors.SpecularBright, CircleShape)
                )
            }

            session.isSignedIn -> {
                val initial = (session.displayName.ifBlank { session.username })
                    .firstOrNull()?.uppercaseChar()?.toString() ?: "G"
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MonochromeColors.PureLight
                    )
                )
            }

            else -> {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = "Account",
                    tint = MonochromeColors.PureLight,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassBottomBar(
    selectedTab: AppTab,
    hazeState: HazeState,
    refractionMultiplier: Float,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassOverlay(
                hazeState = hazeState,
                shape = RoundedCornerShape(30.dp),
                edgeRefractionWidth = 22.dp,
                refractionMultiplier = refractionMultiplier
            )
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BottomTabItem(
            tab = AppTab.HOME,
            icon = Icons.Rounded.Home,
            selected = selectedTab == AppTab.HOME,
            onClick = { onSelectTab(AppTab.HOME) },
            modifier = Modifier.weight(1f)
        )
        BottomTabItem(
            tab = AppTab.SHORTS,
            icon = Icons.Rounded.Bolt,
            selected = selectedTab == AppTab.SHORTS,
            onClick = { onSelectTab(AppTab.SHORTS) },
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
            icon = Icons.Rounded.AccountCircle,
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
    val fg = if (selected) MonochromeColors.Obsidian else MonochromeColors.PureLight

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = tab.label,
            tint = fg,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = tab.label,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                color = fg,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        )
    }
}
