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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.compose.AsyncImage
import com.glasstube.app.GlassTubeApplication
import com.glasstube.app.data.account.AccountSession
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.data.local.GlassPreset
import com.glasstube.app.shorts.ShortsScreen
import com.glasstube.app.player.PlaybackService
import com.glasstube.app.tv.PixcleTubeTvRoot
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
import com.glasstube.app.ui.screens.SubscriptionsScreen
import com.glasstube.app.ui.screens.VideoCommentsPanel
import com.glasstube.app.ui.screens.YouTubeSignInSheet
import com.glasstube.app.ui.theme.AmbientMonochromeBackdrop
import com.glasstube.app.ui.theme.ClearGlassCircleButton
import com.glasstube.app.ui.theme.GlassConfig
import com.glasstube.app.ui.theme.GlassTubeTheme
import com.glasstube.app.ui.theme.LocalGlassConfig
import com.glasstube.app.ui.theme.MonochromeColors
import com.glasstube.app.ui.theme.liquidGlassOverlay
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
        if (BuildConfig.IS_TV) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            WindowCompat.getInsetsController(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        requestNotificationPermissionIfNeeded()
        handleIncomingVideoIntent(intent)

        setContent {
            GlassTubeTheme {
                if (BuildConfig.IS_TV) {
                    PixcleTubeTvRoot(viewModel = viewModel)
                } else {
                    GlassTubeRoot(
                        viewModel = viewModel,
                        onEnterPip = ::triggerPipMode,
                        onFullscreenChanged = ::applyFullscreenState
                    )
                }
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
        if (BuildConfig.IS_TV) return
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
        if (BuildConfig.IS_TV) return
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .build()
        enterPictureInPictureMode(params)
    }

    override fun onDestroy() {
        if (isFinishing && !isChangingConfigurations) {
            viewModel.playerManager.stopAndClose()
            stopService(Intent(this, PlaybackService::class.java))
        }
        super.onDestroy()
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
    val downloadExportStatus by viewModel.downloadExportStatus.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val playlistItems by viewModel.playlistItems.collectAsState()
    val channelState by viewModel.channelState.collectAsState()
    val likedVideoUrls by viewModel.likedVideoUrls.collectAsState()
    val liveChatState by viewModel.liveChatState.collectAsState()
    val commentsState by viewModel.commentsState.collectAsState()
    val playerState by viewModel.playerManager.uiState.collectAsState()
    val mediaController by viewModel.playerManager.controllerFlow.collectAsState()

    val hazeState = rememberHazeState()
    val searchHazeState = rememberHazeState()
    val homeListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val view = LocalView.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    var showStartupSplash by rememberSaveable { mutableStateOf(true) }

    val glassConfig = remember(
        appSettings.glassPresetId,
        appSettings.frostedBlurDp,
        appSettings.glassOpacity,
        appSettings.edgeRefractionLevel
    ) {
        GlassConfig(
            frostedBlurDp = appSettings.frostedBlurDp,
            opacity = appSettings.glassOpacity,
            refractionLevel = appSettings.edgeRefractionLevel,
            isMinimal = appSettings.glassPresetId == GlassPreset.MINIMAL.id
        )
    }

    LaunchedEffect(Unit) {
        if (showStartupSplash) {
            delay(1_150L)
            showStartupSplash = false
        }
    }

    LaunchedEffect(
        playerState.isFullscreen,
        playerState.hasActiveSession,
        playerState.isExpanded,
        accountState.isYouTubeSignInOpen,
        view
    ) {
        val allowFullscreen =
            playerState.isFullscreen &&
                playerState.hasActiveSession &&
                playerState.isExpanded &&
                !accountState.isYouTubeSignInOpen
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
            accountState.isYouTubeSignInOpen ||
            shortCommentsUrl != null ||
            isSettingsOpen ||
            activePlaylist != null
    ) {
        when {
            accountState.isYouTubeSignInOpen -> viewModel.closeYouTubeSignIn()
            shortCommentsUrl != null -> viewModel.closeShortComments()
            playerState.isFullscreen -> viewModel.playerManager.setFullscreen(false)
            playerState.isExpanded -> viewModel.playerManager.setExpanded(false)
            isSettingsOpen -> viewModel.closeSettings()
            activePlaylist != null -> viewModel.closePlaylist()
            channelState.isOpen -> viewModel.closeChannel()
            accountState.isOpen -> viewModel.closeAccountSheet()
            searchState.isOpen -> viewModel.closeSearch()
        }
    }

    CompositionLocalProvider(LocalGlassConfig provides glassConfig) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Backdrop + active tab content captured cleanly by Haze for clear refractive overlays
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState)
        ) {
            AmbientMonochromeBackdrop()

            val statusTopPad = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val hasMiniPlayer = playerState.hasActiveSession && !playerState.isExpanded
            val bottomPad = if (hasMiniPlayer) 132.dp else 94.dp
            val activeAvatar = if (accountState.youtubeAccount.isConnected && accountState.youtubeAccount.avatarUrl.isNotBlank()) {
                accountState.youtubeAccount.avatarUrl
            } else {
                accountState.session.avatarUrl
            }
            val activeInitial = (accountState.session.displayName.ifBlank { accountState.session.username })
                .firstOrNull()?.uppercaseChar()?.toString() ?: "P"

            when (selectedTab) {
                AppTab.HOME -> {
                    HomeScreen(
                        state = homeState,
                        shortsShelf = shortsState.items,
                        topContentPadding = statusTopPad,
                        bottomContentPadding = bottomPad,
                        onSelectFilter = viewModel::selectHomeFilter,
                        onOpenSearch = viewModel::openSearch,
                        onOpenSettings = viewModel::openSettings,
                        onOpenAccount = viewModel::openAccountSheet,
                        onOpenNotifications = { viewModel.selectTab(AppTab.SUBSCRIPTIONS) },
                        onOpenShortsTab = { viewModel.selectTab(AppTab.SHORTS) },
                        userAvatarUrl = activeAvatar,
                        userInitial = activeInitial,
                        onRefresh = viewModel::refreshHome,
                        onLoadMore = viewModel::loadMoreHome,
                        onVideoClick = viewModel::playVideo,
                        onShortClick = viewModel::openShortFromFeed,
                        onChannelClick = viewModel::openChannel,
                        listState = homeListState,
                        likedVideoUrls = likedVideoUrls,
                        onLikeVideo = viewModel::toggleLikeVideo,
                        onCommentVideo = { url ->
                            viewModel.playVideo(url)
                            viewModel.setCommentsExpanded(true)
                        },
                        onSaveToPlaylist = viewModel::openSaveToPlaylist
                    )
                }

                AppTab.SHORTS -> {
                    val isShortsActive = selectedTab == AppTab.SHORTS &&
                        !playerState.isExpanded &&
                        !channelState.isOpen &&
                        !accountState.isOpen &&
                        !accountState.isYouTubeSignInOpen &&
                        !searchState.isOpen &&
                        !isSettingsOpen &&
                        shortCommentsUrl == null
                    ShortsScreen(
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
                        onSaveToPlaylist = viewModel::openSaveToPlaylist,
                        onBack = { viewModel.selectTab(AppTab.HOME) },
                        onOpenSearch = viewModel::openSearch
                    )
                }

                AppTab.SUBSCRIPTIONS -> {
                    SubscriptionsScreen(
                        subscriptions = subscriptions,
                        feedState = subsFeedState,
                        topContentPadding = statusTopPad,
                        bottomContentPadding = bottomPad,
                        userAvatarUrl = activeAvatar,
                        onBack = { viewModel.selectTab(AppTab.HOME) },
                        onOpenAccount = viewModel::openAccountSheet,
                        onRefresh = { viewModel.refreshSubscriptionsFeed() },
                        onVideoClick = viewModel::playVideo,
                        onChannelClick = viewModel::openChannel,
                        onToggleSubscribe = viewModel::toggleSubscription,
                        onSaveToPlaylist = viewModel::openSaveToPlaylist
                    )
                }

                AppTab.LIBRARY -> {
                    LibraryScreen(
                        session = accountState.session,
                        isYouTubeConnected = accountState.youtubeAccount.isConnected,
                        downloads = downloads,
                        history = watchHistory,
                        playlists = playlists,
                        playlistItems = playlistItems,
                        exportStatusMessage = downloadExportStatus,
                        topContentPadding = statusTopPad,
                        bottomContentPadding = bottomPad,
                        onOpenAccount = viewModel::openAccountSheet,
                        onOpenYourChannel = viewModel::openYourChannel,
                        onOpenSearch = viewModel::openSearch,
                        onOpenSettings = viewModel::openSettings,
                        onOpenPlaylist = viewModel::openPlaylist,
                        onOpenCreatePlaylist = viewModel::openCreatePlaylist,
                        onPlayOffline = viewModel::playOffline,
                        onExportDownload = viewModel::exportDownloadToDevice,
                        onDeleteDownload = viewModel::deleteDownload,
                        onPlayHistoryVideo = viewModel::playVideo,
                        onDeleteHistoryItem = viewModel::deleteHistoryItem,
                        onClearHistory = viewModel::clearHistory
                    )
                }
            }
        }

        val isFullModalOpen = isSettingsOpen || accountState.isOpen || activePlaylist != null
        val showBottomDock = !accountState.isYouTubeSignInOpen &&
            !playerState.isExpanded &&
            !(searchState.isOpen && isImeVisible) &&
            !isFullModalOpen
        val hasMiniPlayer = playerState.hasActiveSession && !playerState.isExpanded
        val miniPlayerExtraBottom = if (hasMiniPlayer) 42.dp else 0.dp
        val searchBottomPadding = (if (showBottomDock) 92.dp else 0.dp) + miniPlayerExtraBottom

        // Search Page Overlay (feeds searchHazeState so the glass bottom bar & mini-player blur real search results)
        AnimatedVisibility(
            visible = searchState.isOpen,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160))
        ) {
            SearchScreen(
                state = searchState,
                searchHistory = searchHistory,
                currentRegionCode = appSettings.contentRegionCode,
                onQueryChange = viewModel::updateSearchQuery,
                onSubmit = viewModel::submitSearch,
                onClearQuery = viewModel::clearActiveSearchResults,
                onDeleteHistory = viewModel::deleteSearchHistory,
                onSelectTypeFilter = viewModel::setSearchTypeFilter,
                onSelectDurationFilter = viewModel::setSearchDurationFilter,
                onSelectSortFilter = viewModel::setSearchSortFilter,
                onSelectRegion = viewModel::setContentRegion,
                onResetFilters = viewModel::resetSearchFilters,
                onVideoClick = viewModel::playVideo,
                onShortClick = viewModel::openShortFromFeed,
                onChannelClick = viewModel::openChannel,
                onLoadMore = viewModel::loadMoreSearch,
                onClose = viewModel::closeSearch,
                extraBottomPadding = searchBottomPadding,
                hazeSourceState = searchHazeState,
                onSaveToPlaylist = viewModel::openSaveToPlaylist
            )
        }

        val activeProfileAvatar = if (accountState.youtubeAccount.isConnected && accountState.youtubeAccount.avatarUrl.isNotBlank()) {
            accountState.youtubeAccount.avatarUrl
        } else {
            accountState.session.avatarUrl
        }

        // Blueprint Floating Glass Dock ("Dock in glass") + Attached Peeking Background Video Pill ("vidio playing in bg")
        AnimatedVisibility(
            visible = showBottomDock,
            enter = slideInVertically { it } + fadeIn(tween(200)),
            exit = slideOutVertically { it } + fadeOut(tween(170)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            BlueprintFloatingGlassDock(
                selectedTab = selectedTab,
                isSearchOpen = searchState.isOpen,
                hasMiniPlayer = hasMiniPlayer,
                playerState = playerState,
                hazeState = if (searchState.isOpen) searchHazeState else hazeState,
                profileAvatarUrl = activeProfileAvatar,
                onSelectHome = {
                    if (selectedTab == AppTab.HOME && !searchState.isOpen && !channelState.isOpen) {
                        val atTop = homeListState.firstVisibleItemIndex == 0 &&
                            homeListState.firstVisibleItemScrollOffset < 24
                        if (!atTop) coroutineScope.launch { homeListState.animateScrollToItem(0) }
                        else viewModel.refreshHome()
                    } else {
                        viewModel.selectTab(AppTab.HOME)
                    }
                },
                onSelectShorts = { viewModel.selectTab(AppTab.SHORTS) },
                onSelectSubscriptions = { viewModel.selectTab(AppTab.SUBSCRIPTIONS) },
                onSelectProfile = { viewModel.selectTab(AppTab.LIBRARY) },
                onExpandPlayer = { viewModel.playerManager.setExpanded(true) },
                onTogglePlayPause = viewModel.playerManager::togglePlayPause,
                onClosePlayer = viewModel.playerManager::stopAndClose
            )
        }

        // Account & Connected YouTube Sheet
        AnimatedVisibility(
            visible = accountState.isOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            AccountSheet(
                state = accountState,
                onOpenYouTubeSignIn = viewModel::openYouTubeSignIn,
                onOpenYouTubeChannelSwitcher = viewModel::openYouTubeChannelSwitcher,
                onSyncYouTube = viewModel::syncYouTubeNow,
                onDisconnectYouTube = viewModel::disconnectYouTubeAccount,
                onOpenYourChannel = viewModel::openYourChannel,
                onSwitchYouTubeChannel = viewModel::switchYouTubeChannel,
                onUpdateProfile = viewModel::updateLocalProfile,
                onCreateProfile = viewModel::createLocalProfile,
                onSwitchProfile = viewModel::switchLocalProfile,
                onDeleteProfile = viewModel::deleteLocalProfile,
                onOpenSettings = {
                    viewModel.closeAccountSheet()
                    viewModel.openSettings()
                },
                onClose = viewModel::closeAccountSheet,
                extraBottomPadding = miniPlayerExtraBottom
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
                    onClose = viewModel::closePlaylist,
                    extraBottomPadding = miniPlayerExtraBottom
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
                onUploadCustomIcon = viewModel::uploadCustomAppIcon,
                onClearCustomIcon = viewModel::clearCustomAppIcon,
                onPinCustomIconShortcut = { viewModel.pinCustomIconShortcut() },
                onSelectDefaultQuality = viewModel::setDefaultQuality,
                onSelectPreferredVideoAudio = viewModel::setPreferredVideoAudio,
                onSelectPreferredShortsAudio = viewModel::setPreferredShortsAudio,
                onSelectContentRegion = viewModel::setContentRegion,
                onSelectSkipSeconds = viewModel::setSkipSeconds,
                onToggleAutoPip = viewModel::setAutoPip,
                onToggleStartAudioOnly = viewModel::setStartAudioOnly,
                onToggleAmbientMode = viewModel::setAmbientModeEnabled,
                onApplyGlassPreset = viewModel::applyGlassPreset,
                onSetFrostedBlurDp = viewModel::setFrostedBlurDp,
                onSetGlassOpacity = viewModel::setGlassOpacity,
                onSetRefractionLevel = viewModel::setEdgeRefractionLevel,
                onClearHistory = viewModel::clearHistory,
                onClearSearchHistory = viewModel::clearSearchHistory,
                onClose = viewModel::closeSettings,
                extraBottomPadding = miniPlayerExtraBottom
            )
        }

        // Channel / Your Channel Overlay Sheet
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
                playlists = playlists,
                watchHistory = watchHistory,
                onOpenPlaylist = viewModel::openPlaylist,
                onLoadMoreVideos = viewModel::loadMoreChannelVideos,
                onToggleSubscribe = viewModel::toggleSubscription,
                onVideoClick = viewModel::playVideo,
                onShortClick = viewModel::openShortFromFeed,
                onSaveToPlaylist = viewModel::openSaveToPlaylist,
                onClose = viewModel::closeChannel,
                extraBottomPadding = miniPlayerExtraBottom
            )
        }

        // Global Mini-Player fallback when a full modal (Settings / Accounts / Playlist) hides the main dock
        AnimatedVisibility(
            visible = hasMiniPlayer && isFullModalOpen && !accountState.isYouTubeSignInOpen,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            MiniPlayerCapsule(
                state = playerState,
                hazeState = hazeState,
                onExpand = { viewModel.playerManager.setExpanded(true) },
                onTogglePlayPause = viewModel.playerManager::togglePlayPause,
                onClose = viewModel.playerManager::stopAndClose
            )
        }

        // Expanded Native Video/Audio Player Sheet
        AnimatedVisibility(
            visible = playerState.isExpanded && playerState.hasActiveSession,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut()
        ) {
            val activeUrl = playerState.activeVideo?.url.orEmpty()
            val currentChannelUrl = playerState.activeVideo?.channelUrl.orEmpty()
            val isVideoChannelSubscribed = subscriptions.any { it.channelUrl == currentChannelUrl }
            ExpandedPlayerScreen(
                state = playerState,
                player = mediaController,
                isSubscribed = isVideoChannelSubscribed,
                isLiked = activeUrl in likedVideoUrls,
                isYouTubeConnected = accountState.youtubeAccount.isConnected,
                ambientModeEnabled = appSettings.ambientModeEnabled,
                liveChatState = liveChatState,
                commentsState = commentsState,
                skipSeconds = appSettings.skipSeconds,
                onMinimize = { viewModel.playerManager.setExpanded(false) },
                onTogglePlayPause = viewModel.playerManager::togglePlayPause,
                onSeekTo = viewModel.playerManager::seekTo,
                onSkipBy = viewModel.playerManager::skipBy,
                onSelectQuality = viewModel.playerManager::selectQuality,
                onSelectAutoQuality = viewModel.playerManager::selectAutoQuality,
                onSelectAudioTrack = viewModel.playerManager::selectAudioTrack,
                onToggleAmbientMode = viewModel::setAmbientModeEnabled,
                onSetPlaybackSpeed = viewModel.playerManager::setPlaybackSpeed,
                onToggleAudioOnly = viewModel.playerManager::toggleAudioOnly,
                onToggleFullscreen = {
                    viewModel.playerManager.setFullscreen(!playerState.isFullscreen)
                },
                onEnterPip = onEnterPip,
                onDownload = viewModel::startDownload,
                onSaveToPlaylist = viewModel::openSaveDetailsToPlaylist,
                onToggleLike = viewModel::toggleLikeVideo,
                onToggleLiveChat = viewModel::setLiveChatExpanded,
                onSwitchLiveChatMode = viewModel::switchLiveChatMode,
                onSendLiveChatMessage = viewModel::sendLiveChatMessage,
                onToggleComments = viewModel::setCommentsExpanded,
                onPostComment = viewModel::postComment,
                onRequireSignIn = viewModel::openYouTubeSignIn,
                onToggleSubscribe = viewModel::toggleSubscription,
                onOpenChannel = { url ->
                    viewModel.playerManager.setExpanded(false)
                    viewModel.openChannel(url)
                },
                onPlayRelated = viewModel::playVideo,
                onRetry = { playerState.activeVideo?.url?.let(viewModel::playVideo) },
                onSaveRelatedToPlaylist = viewModel::openSaveToPlaylist
            )
        }

        // Shorts Comments Overlay Sheet
        AnimatedVisibility(
            visible = shortCommentsUrl != null,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB8000000))
                    .clickable(onClick = viewModel::closeShortComments)
                    .padding(bottom = 24.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = false, onClick = {})
                ) {
                    VideoCommentsPanel(
                        state = commentsState,
                        isYouTubeConnected = accountState.youtubeAccount.isConnected,
                        onCollapse = viewModel::closeShortComments,
                        onPost = viewModel::postComment,
                        onRequireSignIn = viewModel::openYouTubeSignIn
                    )
                }
            }
        }

        // In-App Smooth YouTube Sign-In WebView Sheet (auto-closes on authentication)
        AnimatedVisibility(
            visible = accountState.isYouTubeSignInOpen,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut()
        ) {
            YouTubeSignInSheet(
                isConnecting = accountState.isConnectingYouTube,
                errorMessage = accountState.youtubeError,
                mode = accountState.youtubeWebMode,
                onCookiesCaptured = viewModel::onYouTubeCookiesCaptured,
                onClose = viewModel::closeYouTubeSignIn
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

        AnimatedVisibility(
            visible = showStartupSplash,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(420))
        ) {
            PixcleTubeStartupSplash(
                customIconPath = appSettings.customIconPath,
                onDismiss = { showStartupSplash = false }
            )
        }
    }
    }
}

@Composable
private fun PixcleTubeStartupSplash(
    customIconPath: String = "",
    onDismiss: () -> Unit
) {
    val logoScale = remember { Animatable(0.80f) }
    val contentAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        contentAlpha.animateTo(1f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
        logoScale.animateTo(1f, tween(durationMillis = 620, easing = FastOutSlowInEasing))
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
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .alpha(contentAlpha.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .scale(logoScale.value),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0x66FFFFFF),
                                    Color(0x20FFFFFF),
                                    Color.Transparent
                                )
                            ),
                            CircleShape
                        )
                )
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF0A0A0D))
                        .border(1.2.dp, MonochromeColors.SpecularBright, RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (customIconPath.isNotBlank()) {
                        AsyncImage(
                            model = customIconPath,
                            contentDescription = "PixcleTube Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Canvas(modifier = Modifier.size(56.dp)) {
                            val u = size.width / 12f
                            val fg = Color(0xFFF5F5F7)
                            val cut = Color(0xFF060608)
                            drawRect(fg, Offset(1.5f * u, 2.5f * u), Size(9f * u, 7f * u))
                            drawRect(cut, Offset(4.8f * u, 4.1f * u), Size(1.1f * u, 3.8f * u))
                            drawRect(cut, Offset(5.9f * u, 4.7f * u), Size(1.1f * u, 2.6f * u))
                            drawRect(cut, Offset(7.0f * u, 5.4f * u), Size(1.1f * u, 1.2f * u))
                        }
                    }
                }
            }

            Text(
                text = "PixcleTube",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = MonochromeColors.PureLight
                )
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MonochromeColors.GlassFillLow)
                    .border(1.dp, MonochromeColors.SpecularMid, RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "Aditya / Om",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MonochromeColors.PureLight
                    )
                )
            }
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
                    .firstOrNull()?.uppercaseChar()?.toString() ?: "P"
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

/**
 * Exact implementation of the user's paper drawing (Photo 12.49.58.jpg & 12.41.42.jpg):
 * A single continuous rounded-rectangle frosted glass dock (NOT fully circular pill ends!)
 * with a small compact beveled trapezoid shape rising seamlessly from top-center when a video
 * is playing in the background. Zero seam, zero double border, zero rectangle line artifact.
 */
private class DockedMiniTabBarShape(
    private val cornerRadius: Dp = 18.dp,
    private val tabHeight: Dp = 0.dp,
    private val tabBaseWidthFraction: Float = 0.68f,
    private val tabSlope: Dp = 14.dp,
    private val tabTopRadius: Dp = 9.dp,
    private val shoulderRadius: Dp = 6.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline = with(density) {
        val w = size.width
        val h = size.height
        val tH = tabHeight.toPx().coerceIn(0f, (h * 0.5f).coerceAtLeast(0f))
        val dockH = (h - tH).coerceAtLeast(1f)
        val cR = cornerRadius.toPx().coerceAtMost(minOf(w, dockH) * 0.44f)

        if (tH <= 1f) {
            return@with Outline.Rounded(
                RoundRect(Rect(0f, 0f, w, h), CornerRadius(cR, cR))
            )
        }

        val baseTopY = tH
        val baseW = (w * tabBaseWidthFraction).coerceIn(120f, (w - cR * 2f - 8f).coerceAtLeast(120f))
        val baseLeft = (w - baseW) / 2f
        val baseRight = baseLeft + baseW
        val slopePx = tabSlope.toPx().coerceAtMost(baseW * 0.14f)
        val topLeft = baseLeft + slopePx
        val topRight = baseRight - slopePx
        val topR = tabTopRadius.toPx().coerceAtMost(minOf(tH * 0.42f, (topRight - topLeft) * 0.25f))
        val sR = shoulderRadius.toPx().coerceAtMost(((baseLeft - cR) * 0.6f).coerceAtLeast(2f))

        val path = Path().apply {
            moveTo(0f, h - cR)
            lineTo(0f, baseTopY + cR)
            quadraticTo(0f, baseTopY, cR, baseTopY)

            // Left shoulder seamlessly rising into the compact trapezoid top shape
            lineTo(baseLeft - sR, baseTopY)
            quadraticTo(baseLeft, baseTopY, baseLeft + slopePx * 0.22f, baseTopY - tH * 0.22f)
            lineTo(topLeft - slopePx * 0.18f, tH * 0.18f)
            quadraticTo(topLeft, 0f, topLeft + topR, 0f)

            // Flat top edge of mini-player trapezoid
            lineTo(topRight - topR, 0f)

            // Right angled flank curving down cleanly onto the dock top edge
            quadraticTo(topRight, 0f, topRight + slopePx * 0.18f, tH * 0.18f)
            lineTo(baseRight - slopePx * 0.22f, baseTopY - tH * 0.22f)
            quadraticTo(baseRight, baseTopY, baseRight + sR, baseTopY)

            // Rounded-rectangle dock perimeter (soft rounded corners, not fully circular)
            lineTo(w - cR, baseTopY)
            quadraticTo(w, baseTopY, w, baseTopY + cR)
            lineTo(w, h - cR)
            quadraticTo(w, h, w - cR, h)
            lineTo(cR, h)
            quadraticTo(0f, h, 0f, h - cR)
            close()
        }
        Outline.Generic(path)
    }
}

@Composable
private fun BlueprintFloatingGlassDock(
    selectedTab: AppTab,
    isSearchOpen: Boolean,
    hasMiniPlayer: Boolean,
    playerState: com.glasstube.app.player.PlayerUiState,
    hazeState: HazeState,
    profileAvatarUrl: String,
    onSelectHome: () -> Unit,
    onSelectShorts: () -> Unit,
    onSelectSubscriptions: () -> Unit,
    onSelectProfile: () -> Unit,
    onExpandPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClosePlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedTabHeight by animateDpAsState(
        targetValue = if (hasMiniPlayer) 38.dp else 0.dp,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "dockMiniTabHeight"
    )
    val dockShape = remember(animatedTabHeight) {
        DockedMiniTabBarShape(
            cornerRadius = 18.dp,
            tabHeight = animatedTabHeight,
            tabBaseWidthFraction = 0.68f,
            tabSlope = 14.dp,
            tabTopRadius = 9.dp,
            shoulderRadius = 6.dp
        )
    }
    val progress = if (playerState.durationMs > 0L) {
        (playerState.positionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassOverlay(
                hazeState = hazeState,
                shape = dockShape,
                borderWidth = 0.9.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Compact centered background-video-playing shape fused right on top of the dock
        if (animatedTabHeight > 4.dp) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.60f)
                    .height(animatedTabHeight)
                    .clickable(enabled = hasMiniPlayer, onClick = onExpandPlayer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 12.dp, end = 10.dp, top = 2.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF1A1A20)),
                        contentAlignment = Alignment.Center
                    ) {
                        val thumb = playerState.displayThumbnail.ifBlank { playerState.displayChannelAvatar }
                        if (thumb.isNotBlank()) {
                            AsyncImage(
                                model = thumb,
                                contentDescription = playerState.displayTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    Text(
                        text = if (playerState.isLoadingStream) "Loading..." else playerState.displayTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    if (playerState.isBuffering || playerState.isLoadingStream) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 1.6.dp,
                            color = MonochromeColors.LiveAccent
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onTogglePlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClosePlayer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close video",
                            tint = Color(0xCCFFFFFF),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Subtle red progress hairline along the bottom edge of the compact tab
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(0.84f)
                        .height(1.8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x33FFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .background(MonochromeColors.LiveAccent)
                    )
                }
            }
        }

        // Main rounded-rectangle Dock Row: Home | Shorts | Subs | Profile
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BlueprintDockTab(
                label = "Home",
                icon = if (selectedTab == AppTab.HOME && !isSearchOpen) Icons.Rounded.Home else Icons.Outlined.Home,
                selected = selectedTab == AppTab.HOME && !isSearchOpen,
                onClick = onSelectHome,
                modifier = Modifier.weight(1f)
            )
            BlueprintDockTab(
                label = "Shorts",
                icon = if (selectedTab == AppTab.SHORTS && !isSearchOpen) Icons.Rounded.PlayCircle else Icons.Rounded.PlayArrow,
                selected = selectedTab == AppTab.SHORTS && !isSearchOpen,
                onClick = onSelectShorts,
                modifier = Modifier.weight(1f)
            )
            BlueprintDockTab(
                label = "Subs",
                icon = if (selectedTab == AppTab.SUBSCRIPTIONS && !isSearchOpen) Icons.Rounded.Subscriptions else Icons.Outlined.PeopleOutline,
                selected = selectedTab == AppTab.SUBSCRIPTIONS && !isSearchOpen,
                onClick = onSelectSubscriptions,
                modifier = Modifier.weight(1f)
            )
            // Profile tab renders circular user avatar when available (matching Photo 12.09.13.jpg)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onSelectProfile)
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val isProfileSelected = selectedTab == AppTab.LIBRARY && !isSearchOpen
                Box(
                    modifier = Modifier
                        .size(25.dp)
                        .clip(CircleShape)
                        .background(MonochromeColors.Smoke)
                        .border(
                            width = if (isProfileSelected) 1.6.dp else 0.8.dp,
                            color = if (isProfileSelected) Color.White else MonochromeColors.Silver,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (profileAvatarUrl.isNotBlank()) {
                        AsyncImage(
                            model = profileAvatarUrl,
                            contentDescription = "Profile",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = "Profile",
                            tint = if (isProfileSelected) Color.White else MonochromeColors.Silver,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = "Profile",
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        color = if (isProfileSelected) Color.White else MonochromeColors.Silver,
                        fontWeight = if (isProfileSelected) FontWeight.Bold else FontWeight.Medium
                    )
                )
            }
        }
    }
}

@Composable
private fun BlueprintDockTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint by animateColorAsState(
        targetValue = if (selected) Color.White else MonochromeColors.Silver,
        animationSpec = tween(180),
        label = "dockTint"
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(23.dp)
        )
        Text(
            text = label,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                color = tint,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        )
    }
}
