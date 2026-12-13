package com.glasstube.app.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glasstube.app.ui.AppTab
import com.glasstube.app.ui.MainViewModel
import com.glasstube.app.ui.screens.CreatePlaylistDialog
import com.glasstube.app.ui.screens.PlaylistDetailSheet
import com.glasstube.app.ui.screens.SaveToPlaylistDialog
import com.glasstube.app.ui.screens.VideoCommentsPanel
import com.glasstube.app.ui.screens.YouTubeSignInSheet
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.MonochromeColors
import kotlinx.coroutines.delay

/**
 * Root 10-foot Android TV experience: Left collapsible D-pad Navigation Rail,
 * YouTube TV shelves & screens, overlays, and full-screen remote-first player.
 */
@Composable
fun PixcleTubeTvRoot(
    viewModel: MainViewModel
) {
    val selectedTab by viewModel.selectedTab.collectAsState()
    val appSettings by viewModel.appSettings.collectAsState()
    val homeState by viewModel.homeState.collectAsState()
    val shortsState by viewModel.shortsState.collectAsState()
    val shortCommentsUrl by viewModel.shortCommentsVideoUrl.collectAsState()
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
    val likedVideoUrls by viewModel.likedVideoUrls.collectAsState()
    val liveChatState by viewModel.liveChatState.collectAsState()
    val commentsState by viewModel.commentsState.collectAsState()
    val playerState by viewModel.playerManager.uiState.collectAsState()
    val mediaController by viewModel.playerManager.controllerFlow.collectAsState()

    var tvDestination by rememberSaveable { mutableStateOf(TvDestination.HOME) }
    var showStartupSplash by rememberSaveable { mutableStateOf(true) }

    val railHomeFocus = remember { FocusRequester() }
    val homeContentFocus = remember { FocusRequester() }

    LaunchedEffect(showStartupSplash) {
        if (showStartupSplash) {
            delay(1600L)
            showStartupSplash = false
        }
    }

    LaunchedEffect(showStartupSplash, tvDestination) {
        if (!showStartupSplash && tvDestination == TvDestination.HOME && !playerState.isExpanded) {
            runCatching { homeContentFocus.requestFocus() }
        }
    }

    // D-pad Back chain
    val hasOverlayOrPlayer = showStartupSplash ||
        accountState.isYouTubeSignInOpen ||
        shortCommentsUrl != null ||
        playlistPickerVideo != null ||
        isCreatePlaylistOpen ||
        activePlaylist != null ||
        isSettingsOpen ||
        channelState.isOpen ||
        accountState.isOpen ||
        (playerState.hasActiveSession && playerState.isExpanded) ||
        tvDestination != TvDestination.HOME

    BackHandler(enabled = hasOverlayOrPlayer) {
        when {
            showStartupSplash -> showStartupSplash = false
            accountState.isYouTubeSignInOpen -> viewModel.closeYouTubeSignIn()
            shortCommentsUrl != null -> viewModel.closeShortComments()
            playlistPickerVideo != null -> viewModel.closeSaveToPlaylist()
            isCreatePlaylistOpen -> viewModel.closeCreatePlaylist()
            activePlaylist != null -> viewModel.closePlaylist()
            isSettingsOpen -> viewModel.closeSettings()
            channelState.isOpen -> viewModel.closeChannel()
            accountState.isOpen -> viewModel.closeAccountSheet()
            playerState.hasActiveSession && playerState.isExpanded -> {
                viewModel.playerManager.stopAndClose()
            }
            tvDestination != TvDestination.HOME -> {
                tvDestination = TvDestination.HOME
                viewModel.selectTab(AppTab.HOME)
                runCatching { railHomeFocus.requestFocus() }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientMonochromeBackdrop()

        Row(modifier = Modifier.fillMaxSize()) {
            TvNavigationRail(
                selectedDestination = tvDestination,
                isSettingsOpen = isSettingsOpen,
                session = accountState.session,
                isYouTubeConnected = accountState.youtubeAccount.isConnected,
                railFocusRequester = railHomeFocus,
                onSelectDestination = { dest ->
                    viewModel.closeSettings()
                    tvDestination = dest
                    when (dest) {
                        TvDestination.HOME -> viewModel.selectTab(AppTab.HOME)
                        TvDestination.SHORTS -> viewModel.selectTab(AppTab.SHORTS)
                        TvDestination.SUBSCRIPTIONS -> viewModel.selectTab(AppTab.SUBSCRIPTIONS)
                        TvDestination.LIBRARY -> viewModel.selectTab(AppTab.LIBRARY)
                        TvDestination.SEARCH -> viewModel.openSearch()
                    }
                },
                onOpenAccount = viewModel::openAccountSheet,
                onOpenSettings = viewModel::openSettings
            )

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                when (tvDestination) {
                    TvDestination.HOME -> {
                        TvHomeScreen(
                            homeState = homeState,
                            shortsItems = shortsState.items,
                            initialFocusRequester = homeContentFocus,
                            onSelectFilter = viewModel::selectHomeFilter,
                            onRefreshHome = viewModel::refreshHome,
                            onLoadMore = viewModel::loadMoreHome,
                            onPlayVideo = viewModel::playVideo,
                            onOpenShort = { s ->
                                viewModel.openShortFromFeed(s)
                                tvDestination = TvDestination.SHORTS
                            },
                            onOpenChannel = viewModel::openChannel,
                            onSaveToPlaylist = viewModel::openSaveToPlaylist,
                            onOpenSearch = {
                                tvDestination = TvDestination.SEARCH
                                viewModel.openSearch()
                            }
                        )
                    }

                    TvDestination.SEARCH -> {
                        TvSearchScreen(
                            searchState = searchState,
                            recentHistory = searchHistory,
                            currentRegionCode = appSettings.contentRegionCode,
                            onQueryChange = viewModel::updateSearchQuery,
                            onSubmitSearch = viewModel::submitSearch,
                            onSelectTypeFilter = viewModel::setSearchTypeFilter,
                            onSelectDurationFilter = viewModel::setSearchDurationFilter,
                            onSelectSortFilter = viewModel::setSearchSortFilter,
                            onSelectRegion = viewModel::setContentRegion,
                            onResetFilters = viewModel::resetSearchFilters,
                            onLoadMore = viewModel::loadMoreSearch,
                            onPlayVideo = viewModel::playVideo,
                            onOpenShort = { s ->
                                viewModel.openShortFromFeed(s)
                                tvDestination = TvDestination.SHORTS
                            },
                            onOpenChannel = viewModel::openChannel
                        )
                    }

                    TvDestination.SHORTS -> {
                        val isShortsActive = selectedTab == AppTab.SHORTS &&
                            !playerState.isExpanded &&
                            !channelState.isOpen &&
                            !accountState.isOpen &&
                            !accountState.isYouTubeSignInOpen &&
                            !isSettingsOpen &&
                            shortCommentsUrl == null
                        TvShortsScreen(
                            items = shortsState.items,
                            isLoading = shortsState.isLoading,
                            errorMessage = shortsState.errorMessage,
                            isTabActive = isShortsActive,
                            preferredAudioCode = appSettings.preferredShortsAudioCode,
                            likedVideoUrls = likedVideoUrls,
                            shortsRepository = viewModel.shortsRepository,
                            onLoadMore = { viewModel.loadShortsFeed(reset = false) },
                            onRefresh = { viewModel.loadShortsFeed(reset = true) },
                            onRemoveUnplayableShort = viewModel::removeUnplayableShort,
                            onToggleLike = viewModel::toggleLikeVideo,
                            onOpenChannel = viewModel::openChannel,
                            onOpenComments = viewModel::openShortComments,
                            onSaveToPlaylist = viewModel::openSaveToPlaylist
                        )
                    }

                    TvDestination.SUBSCRIPTIONS -> {
                        TvSubscriptionsScreen(
                            subscriptions = subscriptions,
                            feedState = subsFeedState,
                            onRefresh = viewModel::refreshSubscriptionsFeed,
                            onPlayVideo = viewModel::playVideo,
                            onOpenChannel = viewModel::openChannel
                        )
                    }

                    TvDestination.LIBRARY -> {
                        TvLibraryScreen(
                            accountState = accountState,
                            downloads = downloads,
                            history = watchHistory,
                            playlists = playlists,
                            playlistItems = playlistItems,
                            onOpenAccount = viewModel::openAccountSheet,
                            onOpenYouTubeSignIn = viewModel::openYouTubeSignIn,
                            onOpenYourChannel = viewModel::openYourChannel,
                            onOpenSettings = viewModel::openSettings,
                            onOpenPlaylist = viewModel::openPlaylist,
                            onOpenCreatePlaylist = viewModel::openCreatePlaylist,
                            onPlayOffline = viewModel::playOffline,
                            onPlayHistoryVideo = viewModel::playVideo,
                            onClearHistory = viewModel::clearHistory
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = accountState.isOpen, enter = fadeIn(), exit = fadeOut()) {
            TvAccountOverlay(
                state = accountState,
                onOpenYouTubeSignIn = viewModel::openYouTubeSignIn,
                onSyncYouTube = viewModel::syncYouTubeNow,
                onDisconnectYouTube = viewModel::disconnectYouTubeAccount,
                onOpenYourChannel = viewModel::openYourChannel,
                onSwitchYouTubeChannel = viewModel::switchYouTubeChannel,
                onSwitchProfile = viewModel::switchLocalProfile,
                onClose = viewModel::closeAccountSheet
            )
        }

        AnimatedVisibility(visible = activePlaylist != null, enter = fadeIn(), exit = fadeOut()) {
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

        AnimatedVisibility(visible = isSettingsOpen, enter = fadeIn(), exit = fadeOut()) {
            TvSettingsScreen(
                state = appSettings,
                onSelectDefaultQuality = viewModel::setDefaultQuality,
                onSelectPreferredVideoAudio = viewModel::setPreferredVideoAudio,
                onSelectPreferredShortsAudio = viewModel::setPreferredShortsAudio,
                onSelectContentRegion = viewModel::setContentRegion,
                onSelectSkipSeconds = viewModel::setSkipSeconds,
                onToggleStartAudioOnly = viewModel::setStartAudioOnly,
                onToggleAmbientMode = viewModel::setAmbientModeEnabled,
                onSetRefractionLevel = viewModel::setEdgeRefractionLevel,
                onClearHistory = viewModel::clearHistory,
                onClearSearchHistory = viewModel::clearSearchHistory,
                onClose = viewModel::closeSettings
            )
        }

        AnimatedVisibility(visible = channelState.isOpen, enter = fadeIn(), exit = fadeOut()) {
            val channelUrl = channelState.details?.url.orEmpty()
            val isChannelSubscribed = subscriptions.any { it.channelUrl == channelUrl }
            TvChannelOverlay(
                state = channelState,
                isSubscribed = isChannelSubscribed,
                playlists = playlists,
                watchHistory = watchHistory,
                onOpenPlaylist = viewModel::openPlaylist,
                onLoadMoreVideos = viewModel::loadMoreChannelVideos,
                onToggleSubscribe = viewModel::toggleSubscription,
                onPlayVideo = viewModel::playVideo,
                onOpenShort = { s ->
                    viewModel.openShortFromFeed(s)
                    tvDestination = TvDestination.SHORTS
                },
                onClose = viewModel::closeChannel
            )
        }

        AnimatedVisibility(
            visible = playerState.hasActiveSession && playerState.isExpanded,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val activeUrl = playerState.activeVideo?.url.orEmpty()
            val currentChannelUrl = playerState.activeVideo?.channelUrl.orEmpty()
            val isVideoChannelSubscribed = subscriptions.any { it.channelUrl == currentChannelUrl }
            TvPlayerScreen(
                state = playerState,
                player = mediaController,
                isSubscribed = isVideoChannelSubscribed,
                isLiked = activeUrl in likedVideoUrls,
                ambientModeEnabled = appSettings.ambientModeEnabled,
                liveChatState = liveChatState,
                commentsState = commentsState,
                skipSeconds = appSettings.skipSeconds,
                onClosePlayer = { viewModel.playerManager.stopAndClose() },
                onTogglePlayPause = viewModel.playerManager::togglePlayPause,
                onSeekTo = viewModel.playerManager::seekTo,
                onSkipBy = viewModel.playerManager::skipBy,
                onSelectQuality = viewModel.playerManager::selectQuality,
                onSelectAutoQuality = viewModel.playerManager::selectAutoQuality,
                onSelectAudioTrack = viewModel.playerManager::selectAudioTrack,
                onSetPlaybackSpeed = viewModel.playerManager::setPlaybackSpeed,
                onToggleAudioOnly = viewModel.playerManager::toggleAudioOnly,
                onToggleLike = viewModel::toggleLikeVideo,
                onToggleSubscribe = viewModel::toggleSubscription,
                onSaveToPlaylist = viewModel::openSaveDetailsToPlaylist,
                onToggleLiveChat = viewModel::setLiveChatExpanded,
                onToggleComments = viewModel::setCommentsExpanded,
                onOpenChannel = { chUrl ->
                    viewModel.playerManager.stopAndClose()
                    viewModel.openChannel(chUrl)
                },
                onPlayRelated = viewModel::playVideo,
                onRetry = {
                    val active = playerState.activeVideo?.url
                    if (!active.isNullOrBlank()) viewModel.playVideo(active)
                }
            )
        }

        if (shortCommentsUrl != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xBB000000))
                    .padding(42.dp),
                contentAlignment = Alignment.Center
            ) {
                VideoCommentsPanel(
                    state = commentsState,
                    isYouTubeConnected = accountState.youtubeAccount.isConnected,
                    onCollapse = viewModel::closeShortComments,
                    onPost = viewModel::postComment,
                    onRequireSignIn = {
                        viewModel.closeShortComments()
                        viewModel.openYouTubeSignIn()
                    }
                )
            }
        }

        if (playlistPickerVideo != null) {
            SaveToPlaylistDialog(
                video = playlistPickerVideo!!,
                playlists = playlists,
                playlistItems = playlistItems,
                onToggleInPlaylist = viewModel::toggleVideoInPlaylist,
                onCreatePlaylist = { name, desc ->
                    viewModel.createPlaylist(name, desc, autoSaveVideo = playlistPickerVideo!!)
                },
                onDismiss = viewModel::closeSaveToPlaylist
            )
        }

        if (isCreatePlaylistOpen) {
            CreatePlaylistDialog(
                onCreate = { name, desc -> viewModel.createPlaylist(name, desc, playlistPickerVideo) },
                onDismiss = viewModel::closeCreatePlaylist
            )
        }

        AnimatedVisibility(visible = accountState.isYouTubeSignInOpen, enter = fadeIn(), exit = fadeOut()) {
            YouTubeSignInSheet(
                mode = accountState.youtubeWebMode,
                isConnecting = accountState.isConnectingYouTube,
                errorMessage = accountState.youtubeError,
                onCookiesCaptured = viewModel::onYouTubeCookiesCaptured,
                onClose = viewModel::closeYouTubeSignIn
            )
        }

        AnimatedVisibility(
            visible = showStartupSplash,
            enter = fadeIn(),
            exit = fadeOut(tween(420))
        ) {
            PixcleTubeTvSplash(onDismiss = { showStartupSplash = false })
        }
    }
}

@Composable
private fun PixcleTubeTvSplash(onDismiss: () -> Unit) {
    val logoScale = remember { Animatable(0.84f) }
    val contentAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        contentAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        logoScale.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MonochromeColors.Obsidian)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        AmbientMonochromeBackdrop()
        Column(
            modifier = Modifier.alpha(contentAlpha.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(132.dp)
                    .scale(logoScale.value),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0x66FFFFFF), Color(0x1EFFFFFF), Color.Transparent)
                            ),
                            CircleShape
                        )
                )
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color(0xFF0A0A0D))
                        .border(1.4.dp, MonochromeColors.SpecularBright, RoundedCornerShape(26.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(58.dp)) {
                        val u = size.width / 12f
                        drawRect(Color(0xFFF5F5F7), Offset(1.5f * u, 2.5f * u), Size(9f * u, 7f * u))
                        drawRect(Color(0xFF0A0A0D), Offset(4.8f * u, 4.1f * u), Size(1f * u, 3.8f * u))
                        drawRect(Color(0xFF0A0A0D), Offset(5.8f * u, 4.6f * u), Size(1f * u, 2.8f * u))
                        drawRect(Color(0xFF0A0A0D), Offset(6.8f * u, 5.2f * u), Size(1f * u, 1.6f * u))
                    }
                }
            }
            Text(
                text = "PixcleTube TV",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = MonochromeColors.PureLight,
                    letterSpacing = 1.sp
                )
            )
            Text(
                text = "by Aditya / Om",
                style = MaterialTheme.typography.titleMedium,
                color = MonochromeColors.Silver
            )
        }
    }
}
