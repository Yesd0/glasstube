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
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoLibrary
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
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
import com.glasstube.app.ui.components.ConceptMotion
import com.glasstube.app.ui.components.NotchedBottomNavBarShape
import com.glasstube.app.ui.components.PixcleTubeBrandLogo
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
    var showQuickAddSheet by remember { mutableStateOf(false) }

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
        enabled = showQuickAddSheet ||
            channelState.isOpen ||
            playerState.isExpanded ||
            searchState.isOpen ||
            accountState.isOpen ||
            accountState.isYouTubeSignInOpen ||
            shortCommentsUrl != null ||
            isSettingsOpen ||
            activePlaylist != null
    ) {
        when {
            showQuickAddSheet -> showQuickAddSheet = false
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
            val bottomPad = if (hasMiniPlayer) 168.dp else 104.dp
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
                        topContentPadding = statusTopPad + 8.dp,
                        bottomContentPadding = bottomPad,
                        onOpenAccount = viewModel::openAccountSheet,
                        onOpenYourChannel = viewModel::openYourChannel,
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
        val miniPlayerExtraBottom = if (hasMiniPlayer) 86.dp else 0.dp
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

        // Unified Quick-Action Sheet triggered by center red "+" FAB
        AnimatedVisibility(
            visible = showQuickAddSheet,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xA6000000))
                    .clickable { showQuickAddSheet = false },
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 96.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(MonochromeColors.Graphite)
                        .border(0.8.dp, MonochromeColors.BorderHairline, RoundedCornerShape(22.dp))
                        .clickable(enabled = false, onClick = {})
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Quick Actions",
                        style = MaterialTheme.typography.labelLarge.copy(color = MonochromeColors.Silver),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    QuickActionRow(
                        icon = Icons.Rounded.PlayArrow,
                        label = "Watch Shorts",
                        onClick = {
                            showQuickAddSheet = false
                            viewModel.selectTab(AppTab.SHORTS)
                        }
                    )
                    QuickActionRow(
                        icon = Icons.Rounded.PlaylistAdd,
                        label = "Create Playlist",
                        onClick = {
                            showQuickAddSheet = false
                            viewModel.openCreatePlaylist()
                        }
                    )
                    QuickActionRow(
                        icon = Icons.Rounded.Search,
                        label = "Explore & Search",
                        onClick = {
                            showQuickAddSheet = false
                            viewModel.openSearch()
                        }
                    )
                    QuickActionRow(
                        icon = Icons.Rounded.Tv,
                        label = "Your Channel",
                        onClick = {
                            showQuickAddSheet = false
                            viewModel.openYourChannel()
                        }
                    )
                }
            }
        }

        // Signature Dribbble Unified Docked Notched Bottom Bar ↔ Expanding Mini-Player Dock
        AnimatedVisibility(
            visible = showBottomDock,
            enter = slideInVertically { it } + fadeIn(tween(200)),
            exit = slideOutVertically { it } + fadeOut(tween(170)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            ConceptUnifiedBottomDock(
                selectedTab = selectedTab,
                isExploreOpen = searchState.isOpen,
                hasMiniPlayer = hasMiniPlayer,
                playerState = playerState,
                hazeState = if (searchState.isOpen) searchHazeState else hazeState,
                isQuickAddOpen = showQuickAddSheet,
                onSelectHome = {
                    showQuickAddSheet = false
                    if (selectedTab == AppTab.HOME && !searchState.isOpen && !channelState.isOpen) {
                        val atTop = homeListState.firstVisibleItemIndex == 0 &&
                            homeListState.firstVisibleItemScrollOffset < 24
                        if (!atTop) coroutineScope.launch { homeListState.animateScrollToItem(0) }
                        else viewModel.refreshHome()
                    } else {
                        viewModel.selectTab(AppTab.HOME)
                    }
                },
                onSelectExplore = {
                    showQuickAddSheet = false
                    viewModel.openSearch()
                },
                onClickFab = { showQuickAddSheet = !showQuickAddSheet },
                onSelectChannels = {
                    showQuickAddSheet = false
                    viewModel.selectTab(AppTab.SUBSCRIPTIONS)
                },
                onSelectLibrary = {
                    showQuickAddSheet = false
                    viewModel.selectTab(AppTab.LIBRARY)
                },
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

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MonochromeColors.Smoke),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MonochromeColors.PureLight,
                modifier = Modifier.size(19.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(color = MonochromeColors.PureLight)
        )
    }
}

@Composable
private fun ConceptUnifiedBottomDock(
    selectedTab: AppTab,
    isExploreOpen: Boolean,
    hasMiniPlayer: Boolean,
    playerState: com.glasstube.app.player.PlayerUiState,
    hazeState: HazeState,
    isQuickAddOpen: Boolean,
    onSelectHome: () -> Unit,
    onSelectExplore: () -> Unit,
    onClickFab: () -> Unit,
    onSelectChannels: () -> Unit,
    onSelectLibrary: () -> Unit,
    onExpandPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClosePlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val notchFraction by animateFloatAsState(
        targetValue = if (hasMiniPlayer) 0f else 1f,
        animationSpec = ConceptMotion.snappySpring(),
        label = "notchFraction"
    )
    val fabRotation by animateFloatAsState(
        targetValue = if (isQuickAddOpen) 45f else 0f,
        animationSpec = ConceptMotion.bouncySpring(),
        label = "fabRotate"
    )
    val dockShape = NotchedBottomNavBarShape(
        topCornerRadius = 26.dp,
        fabRadius = 28.dp,
        notchPadding = 8.dp,
        notchFraction = notchFraction
    )

    Box(modifier = modifier.fillMaxWidth()) {
        // Unified #242424 rounded-top bar that expands smoothly upward to house the Mini-Player
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp)
                .clip(dockShape)
                .background(MonochromeColors.Graphite)
                .animateContentSize(animationSpec = ConceptMotion.snappySpring())
                .navigationBarsPadding()
        ) {
            AnimatedVisibility(
                visible = hasMiniPlayer,
                enter = expandVertically(ConceptMotion.snappySpring()) + fadeIn(tween(180)),
                exit = shrinkVertically(ConceptMotion.snappySpring()) + fadeOut(tween(140))
            ) {
                MiniPlayerCapsule(
                    state = playerState,
                    hazeState = hazeState,
                    onExpand = onExpandPlayer,
                    onTogglePlayPause = onTogglePlayPause,
                    onClose = onClosePlayer,
                    dockedMode = true
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                ConceptNavItem(
                    label = "Home",
                    icon = if (selectedTab == AppTab.HOME && !isExploreOpen) Icons.Rounded.Home else Icons.Outlined.Home,
                    selected = selectedTab == AppTab.HOME && !isExploreOpen,
                    onClick = onSelectHome,
                    modifier = Modifier.weight(1f)
                )
                ConceptNavItem(
                    label = "Explore",
                    icon = if (isExploreOpen) Icons.Rounded.Explore else Icons.Outlined.Explore,
                    selected = isExploreOpen,
                    onClick = onSelectExplore,
                    modifier = Modifier.weight(1f)
                )

                // Center space only while red "+" FAB sits in the concave U-notch
                val centerGap by animateDpAsState(
                    targetValue = if (hasMiniPlayer) 0.dp else 68.dp,
                    animationSpec = ConceptMotion.snappySpring(),
                    label = "fabSpacer"
                )
                Spacer(modifier = Modifier.width(centerGap))

                ConceptNavItem(
                    label = "Channels",
                    icon = if (selectedTab == AppTab.SUBSCRIPTIONS && !isExploreOpen) Icons.Rounded.People else Icons.Outlined.PeopleOutline,
                    selected = selectedTab == AppTab.SUBSCRIPTIONS && !isExploreOpen,
                    onClick = onSelectChannels,
                    modifier = Modifier.weight(1f)
                )
                ConceptNavItem(
                    label = "Library",
                    icon = if (selectedTab == AppTab.LIBRARY && !isExploreOpen) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary,
                    selected = selectedTab == AppTab.LIBRARY && !isExploreOpen,
                    onClick = onSelectLibrary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Centered Red "+" FAB cradled smoothly inside the concave U-notch
        AnimatedVisibility(
            visible = !hasMiniPlayer,
            enter = scaleIn(ConceptMotion.bouncySpring()) + fadeIn(tween(150)),
            exit = scaleOut(tween(140)) + fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 0.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = CircleShape,
                        ambientColor = MonochromeColors.LiveAccent,
                        spotColor = MonochromeColors.LiveAccent
                    )
                    .clip(CircleShape)
                    .background(MonochromeColors.LiveAccent)
                    .clickable(onClick = onClickFab),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Quick actions",
                    tint = Color.White,
                    modifier = Modifier
                        .size(28.dp)
                        .rotate(fabRotation)
                )
            }
        }
    }
}

@Composable
private fun ConceptNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint by animateColorAsState(
        targetValue = if (selected) MonochromeColors.PureLight else MonochromeColors.Silver,
        animationSpec = tween(180),
        label = "navTint"
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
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
                fontSize = 10.5.sp,
                color = tint,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        )
    }
}
