package com.glasstube.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glasstube.app.GlassTubeApplication
import com.glasstube.app.data.account.AccountSession
import com.glasstube.app.data.account.LiveChatMessage
import com.glasstube.app.data.account.LiveChatMode
import com.glasstube.app.data.account.WebActionResult
import com.glasstube.app.data.account.YouTubeAccountInfo
import com.glasstube.app.data.account.YouTubeChannelOption
import com.glasstube.app.data.extractor.AudioStreamOption
import com.glasstube.app.shorts.ShortItem
import com.glasstube.app.ui.screens.YouTubeWebSheetMode
import com.glasstube.app.data.extractor.ChannelDetails
import com.glasstube.app.data.extractor.ChannelSearchItem
import com.glasstube.app.data.extractor.SearchDurationFilter
import com.glasstube.app.data.extractor.SearchSortFilter
import com.glasstube.app.data.extractor.SearchTypeFilter
import com.glasstube.app.data.extractor.VideoCommentItem
import com.glasstube.app.data.extractor.VideoDetails
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.data.extractor.VideoStreamOption
import com.glasstube.app.data.local.AppIconOption
import com.glasstube.app.data.local.AppSettingsState
import com.glasstube.app.data.local.DownloadEntity
import com.glasstube.app.data.local.GlassPreset
import com.glasstube.app.data.local.PlaylistEntity
import com.glasstube.app.data.local.PlaylistItemEntity
import com.glasstube.app.data.local.SearchHistoryEntity
import com.glasstube.app.data.local.SubscriptionEntity
import com.glasstube.app.data.local.WatchHistoryEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page
import java.util.UUID

enum class AppTab(val label: String) {
    HOME("Home"),
    SHORTS("Shorts"),
    SUBSCRIPTIONS("Subs"),
    LIBRARY("You")
}

data class HomeFilterOption(
    val key: String,
    val label: String,
    val query: String? = null
)

val HomeFilterOptions = listOf(
    HomeFilterOption("for_you", "For You"),
    HomeFilterOption("trending", "Trending"),
    HomeFilterOption("live", "Live"),
    HomeFilterOption("music", "Music", "official music live session"),
    HomeFilterOption("gaming", "Gaming", "gaming gameplay showcase"),
    HomeFilterOption("coding", "Coding", "android kotlin programming"),
    HomeFilterOption("science", "Science", "astronomy physics documentary"),
    HomeFilterOption("cinema", "Cinema", "cinema filmmaking essay"),
    HomeFilterOption("tech", "Tech", "tech hardware review"),
    HomeFilterOption("news", "News", "world science tech news")
)

data class HomeUiState(
    val activeFilterKey: String = "for_you",
    val videos: List<VideoItem> = emptyList(),
    val channels: List<ChannelSearchItem> = emptyList(),
    val nextPage: Page? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isColdStart: Boolean = true,
    val errorMessage: String? = null
)

data class SearchUiState(
    val isOpen: Boolean = false,
    val query: String = "",
    val activeQuery: String? = null,
    val continuationQuery: String? = null,
    val triedContinuationQueries: Set<String> = emptySet(),
    val suggestions: List<String> = emptyList(),
    val typeFilter: SearchTypeFilter = SearchTypeFilter.ALL,
    val durationFilter: SearchDurationFilter = SearchDurationFilter.ANY,
    val sortFilter: SearchSortFilter = SearchSortFilter.RELEVANCE,
    val rawVideos: List<VideoItem> = emptyList(),
    val rawShorts: List<ShortItem> = emptyList(),
    val rawChannels: List<ChannelSearchItem> = emptyList(),
    val videos: List<VideoItem> = emptyList(),
    val shorts: List<ShortItem> = emptyList(),
    val channels: List<ChannelSearchItem> = emptyList(),
    val nextPage: Page? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null
)

data class ShortsUiState(
    val items: List<ShortItem> = emptyList(),
    val queryIndex: Int = 0,
    val nextPage: Page? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null
)

data class AccountUiState(
    val isOpen: Boolean = false,
    val session: AccountSession = AccountSession(),
    val profiles: List<AccountSession> = emptyList(),
    val youtubeAccount: YouTubeAccountInfo = YouTubeAccountInfo(),
    val youtubeWebMode: YouTubeWebSheetMode = YouTubeWebSheetMode.SIGN_IN,
    val isYouTubeSignInOpen: Boolean = false,
    val isConnectingYouTube: Boolean = false,
    val youtubeError: String? = null,
    val statusMessage: String? = null
)

data class LiveChatUiState(
    val videoUrl: String = "",
    val isAvailable: Boolean = false,
    val isLoading: Boolean = false,
    val isSending: Boolean = false,
    val isExpanded: Boolean = false,
    val isReplay: Boolean = false,
    val selectedMode: LiveChatMode = LiveChatMode.TOP_CHAT,
    val messages: List<LiveChatMessage> = emptyList(),
    val nextContinuation: String? = null,
    val sendParams: String? = null,
    val topChatContinuation: String? = null,
    val liveChatContinuation: String? = null,
    val statusMessage: String? = null
)

data class CommentsUiState(
    val videoUrl: String = "",
    val isLoading: Boolean = false,
    val isPosting: Boolean = false,
    val isExpanded: Boolean = false,
    val comments: List<VideoCommentItem> = emptyList(),
    val statusMessage: String? = null
)

data class SubscriptionsUiState(
    val videos: List<VideoItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

data class ChannelUiState(
    val isOpen: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isOwnChannel: Boolean = false,
    val details: ChannelDetails? = null,
    val errorMessage: String? = null
)

/**
 * Shared root ViewModel driving Home, Search, Subscriptions, You Profile (History/Playlists/Downloads),
 * Settings (App Icon switcher & playback preferences), Local Profiles, and Player controls.
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as GlassTubeApplication
    private val repository = app.youtubeRepository
    private val recommendationEngine = app.recommendationEngine
    val shortsRepository = app.shortsRepository
    private val accountRepository = app.accountRepository
    private val youtubeWebRepository = app.youtubeWebRepository
    private val settingsRepository = app.appSettingsRepository
    private val database = app.database
    val playerManager = app.playerManager
    private val downloadCoordinator = app.downloadCoordinator

    val appSettings: StateFlow<AppSettingsState> = settingsRepository.state

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _shortsState = MutableStateFlow(ShortsUiState())
    val shortsState: StateFlow<ShortsUiState> = _shortsState.asStateFlow()

    private val _unplayableShortIds = MutableStateFlow<Set<String>>(emptySet())
    private val _shortCommentsVideoUrl = MutableStateFlow<String?>(null)
    val shortCommentsVideoUrl: StateFlow<String?> = _shortCommentsVideoUrl.asStateFlow()

    private val _downloadExportStatus = MutableStateFlow<String?>(null)
    val downloadExportStatus: StateFlow<String?> = _downloadExportStatus.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _accountState = MutableStateFlow(
        AccountUiState(
            session = accountRepository.getCurrentSession(),
            profiles = accountRepository.getAllProfiles(),
            youtubeAccount = youtubeWebRepository.getCurrentAccount()
        )
    )
    val accountState: StateFlow<AccountUiState> = _accountState.asStateFlow()

    private val _likedVideoUrls = MutableStateFlow<Set<String>>(emptySet())
    val likedVideoUrls: StateFlow<Set<String>> = _likedVideoUrls.asStateFlow()

    private val _liveChatState = MutableStateFlow(LiveChatUiState())
    val liveChatState: StateFlow<LiveChatUiState> = _liveChatState.asStateFlow()

    private val _commentsState = MutableStateFlow(CommentsUiState())
    val commentsState: StateFlow<CommentsUiState> = _commentsState.asStateFlow()

    private val _subscriptionsFeedState = MutableStateFlow(SubscriptionsUiState())
    val subscriptionsFeedState: StateFlow<SubscriptionsUiState> = _subscriptionsFeedState.asStateFlow()

    private val _channelState = MutableStateFlow(ChannelUiState())
    val channelState: StateFlow<ChannelUiState> = _channelState.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _activePlaylist = MutableStateFlow<PlaylistEntity?>(null)
    val activePlaylist: StateFlow<PlaylistEntity?> = _activePlaylist.asStateFlow()

    private val _playlistPickerVideo = MutableStateFlow<VideoItem?>(null)
    val playlistPickerVideo: StateFlow<VideoItem?> = _playlistPickerVideo.asStateFlow()

    private val _isCreatePlaylistOpen = MutableStateFlow(false)
    val isCreatePlaylistOpen: StateFlow<Boolean> = _isCreatePlaylistOpen.asStateFlow()

    val subscriptions: StateFlow<List<SubscriptionEntity>> = database.subscriptionDao()
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val watchHistory: StateFlow<List<WatchHistoryEntity>> = database.watchHistoryDao()
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val downloads: StateFlow<List<DownloadEntity>> = database.downloadDao()
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = database.searchHistoryDao()
        .observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = database.playlistDao()
        .observeAllPlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val playlistItems: StateFlow<List<PlaylistItemEntity>> = database.playlistDao()
        .observeAllPlaylistItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    private var suggestionsJob: Job? = null
    private var homeLoadJob: Job? = null
    private var liveChatPollJob: Job? = null
    private var commentsLoadJob: Job? = null
    private var lastSeedSignature: String? = null

    init {
        viewModelScope.launch {
            database.playlistDao().insertPlaylistIfMissing(
                PlaylistEntity(
                    id = WATCH_LATER_ID,
                    name = "Watch Later",
                    description = "Saved videos to watch later"
                )
            )
        }

        viewModelScope.launch {
            subscriptions
                .map { list -> list.map { it.channelUrl }.sorted() }
                .distinctUntilChanged()
                .collect { urls ->
                    if (urls.isEmpty()) {
                        _subscriptionsFeedState.value = SubscriptionsUiState()
                    } else if (_selectedTab.value == AppTab.SUBSCRIPTIONS || _subscriptionsFeedState.value.videos.isNotEmpty()) {
                        refreshSubscriptionsFeed(subscriptions.value)
                    }
                }
        }

        viewModelScope.launch {
            youtubeWebRepository.accountInfo.collect { info ->
                _accountState.update { it.copy(youtubeAccount = info) }
            }
        }

        viewModelScope.launch {
            playerManager.uiState
                .map { it.activeVideo?.url.orEmpty() to (it.activeVideo?.isLive == true) }
                .distinctUntilChanged()
                .collect { (videoUrl, isLive) ->
                    liveChatPollJob?.cancel()
                    commentsLoadJob?.cancel()
                    if (videoUrl.isBlank()) {
                        _liveChatState.value = LiveChatUiState()
                        _commentsState.value = CommentsUiState()
                    } else {
                        _liveChatState.value = LiveChatUiState(videoUrl = videoUrl, isExpanded = isLive)
                        _commentsState.value = CommentsUiState(videoUrl = videoUrl, isExpanded = false)
                        if (isLive) {
                            startLiveChatPolling(videoUrl)
                        }
                    }
                }
        }

        viewModelScope.launch {
            loadShortsFeed(reset = true)
        }

        viewModelScope.launch {
            combine(
                database.watchHistoryDao().observeAll(),
                database.searchHistoryDao().observeRecent(),
                database.subscriptionDao().observeAll()
            ) { history, searches, subs ->
                Triple(history, searches, subs)
            }.collect { (history, searches, subs) ->
                if (_homeState.value.activeFilterKey != "for_you") {
                    lastSeedSignature = null
                    return@collect
                }
                if (history.isEmpty() && searches.isEmpty() && subs.isEmpty()) {
                    lastSeedSignature = null
                    _homeState.value = HomeUiState(
                        activeFilterKey = "for_you",
                        videos = emptyList(),
                        isLoading = false,
                        isColdStart = true
                    )
                } else {
                    val signature = buildString {
                        append(history.take(2).joinToString(",") { it.videoUrl })
                        append("|")
                        append(searches.take(2).joinToString(",") { it.query })
                        append("|")
                        append(subs.take(3).joinToString(",") { it.channelUrl })
                    }
                    if (signature != lastSeedSignature) {
                        lastSeedSignature = signature
                        loadRecommendedHome(history, searches, subs)
                    }
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        // Close any full-screen transient overlay so tab taps always feel crisp and predictable.
        if (_searchState.value.isOpen) closeSearch()
        if (_accountState.value.isOpen) closeAccountSheet()
        if (_isSettingsOpen.value) closeSettings()
        if (_channelState.value.isOpen) closeChannel()
        if (_activePlaylist.value != null) closePlaylist()

        _selectedTab.value = tab
        if (tab == AppTab.SHORTS) {
            if (playerManager.uiState.value.isPlaying) {
                playerManager.togglePlayPause()
            }
            if (_shortsState.value.items.isEmpty() && !_shortsState.value.isLoading) {
                loadShortsFeed(reset = true)
            }
        } else if (tab == AppTab.SUBSCRIPTIONS) {
            val subs = subscriptions.value
            if (subs.isNotEmpty() && _subscriptionsFeedState.value.videos.isEmpty() && !_subscriptionsFeedState.value.isLoading) {
                refreshSubscriptionsFeed(subs)
            }
        }
    }

    // --- Isolated Shorts Engine ---
    fun loadShortsFeed(reset: Boolean = false) {
        val current = _shortsState.value
        if (!reset && (current.isLoading || current.isLoadingMore)) return
        viewModelScope.launch {
            _shortsState.update {
                if (reset) ShortsUiState(isLoading = true) else it.copy(isLoadingMore = true, errorMessage = null)
            }
            runCatching {
                val subs = database.subscriptionDao().observeAll().firstOrNull().orEmpty()
                val history = database.watchHistoryDao().observeAll().firstOrNull().orEmpty()
                val searches = database.searchHistoryDao().observeRecent().firstOrNull().orEmpty()

                val personalizedIds = if (reset && youtubeWebRepository.hasValidAuthCookies()) {
                    runCatching { youtubeWebRepository.fetchPersonalizedHomeShortIds() }
                        .getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                val preferredChannels = (subs.map { it.channelUrl } + history.take(10).map { it.channelUrl })
                    .filter { it.isNotBlank() }
                    .distinct()
                val preferredTopics = (
                    recommendationEngine.topPersonalizedTopicQueries(4) +
                        searches.take(6).map { it.query } +
                        history.take(4).map { it.channelName }
                    )
                    .filter { it.isNotBlank() }
                    .distinct()
                val excludeIds = if (reset) {
                    _unplayableShortIds.value
                } else {
                    current.items.mapTo(mutableSetOf()) { it.videoId } + _unplayableShortIds.value
                }

                shortsRepository.fetchShortsFeed(
                    queryIndex = if (reset) 0 else current.queryIndex,
                    page = if (reset) null else current.nextPage,
                    personalizedIds = personalizedIds,
                    preferredChannels = preferredChannels,
                    preferredTopics = preferredTopics,
                    excludeIds = excludeIds
                )
            }.onSuccess { batch ->
                val blocked = _unplayableShortIds.value
                val playable = batch.items.filter { it.videoId !in blocked }
                _shortsState.update { state ->
                    val merged = if (reset) playable else (state.items + playable).distinctBy { it.videoId }
                    state.copy(
                        items = merged,
                        queryIndex = batch.searchQueryIndex,
                        nextPage = batch.searchPage,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _shortsState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = err.localizedMessage ?: "Failed to load Shorts"
                    )
                }
            }
        }
    }

    fun removeUnplayableShort(videoId: String) {
        if (videoId.isBlank()) return
        _unplayableShortIds.update { it + videoId }
        _shortsState.update { state ->
            state.copy(items = state.items.filterNot { it.videoId == videoId })
        }
        _searchState.update { state ->
            state.copy(shorts = state.shorts.filterNot { it.videoId == videoId })
        }
        if (_shortsState.value.items.size <= 2 && !_shortsState.value.isLoading && !_shortsState.value.isLoadingMore) {
            loadShortsFeed(reset = false)
        }
    }

    fun openShortFromFeed(short: ShortItem) {
        _searchState.update { it.copy(isOpen = false) }
        _channelState.update { it.copy(isOpen = false) }
        if (playerManager.uiState.value.isPlaying) {
            playerManager.togglePlayPause()
        }
        _shortsState.update { state ->
            val reordered = listOf(short) + state.items.filterNot { it.videoId == short.videoId }
            state.copy(items = reordered, errorMessage = null)
        }
        _selectedTab.value = AppTab.SHORTS
        if (_shortsState.value.items.size < 4) {
            loadShortsFeed(reset = false)
        }
    }

    fun openShortComments(videoUrl: String) {
        _shortCommentsVideoUrl.value = videoUrl
        _commentsState.value = CommentsUiState(videoUrl = videoUrl, isExpanded = true)
        loadVideoComments(videoUrl)
    }

    fun closeShortComments() {
        _shortCommentsVideoUrl.value = null
    }

    // --- App Settings ---
    fun openSettings() { _isSettingsOpen.value = true }
    fun closeSettings() { _isSettingsOpen.value = false }
    fun selectAppIcon(option: AppIconOption) = settingsRepository.selectAppIcon(option)
    fun uploadCustomAppIcon(uri: Uri) {
        viewModelScope.launch {
            settingsRepository.saveCustomIconFromUri(uri)
        }
    }
    fun clearCustomAppIcon() = settingsRepository.clearCustomIcon()
    fun pinCustomIconShortcut() = settingsRepository.pinCustomIconShortcut()
    fun setDefaultQuality(q: String) = settingsRepository.setDefaultQuality(q)
    fun setPreferredVideoAudio(code: String) {
        settingsRepository.setPreferredVideoAudio(code)
        playerManager.applyPreferredAudioLanguage(code)
    }
    fun setPreferredShortsAudio(code: String) = settingsRepository.setPreferredShortsAudio(code)
    fun setContentRegion(code: String) {
        val clean = code.trim().uppercase().ifBlank { "US" }
        settingsRepository.setContentRegion(clean)
        repository.setContentRegion(clean)
        youtubeWebRepository.setContentRegion(clean)
        shortsRepository.setContentRegion(clean)
        if (!_searchState.value.activeQuery.isNullOrBlank()) {
            submitSearch(_searchState.value.activeQuery!!)
        }
        val activeFilter = _homeState.value.activeFilterKey
        if (activeFilter != "for_you") {
            selectHomeFilter(activeFilter)
        }
    }
    fun setSkipSeconds(sec: Int) = settingsRepository.setSkipSeconds(sec)
    fun setAutoPip(enabled: Boolean) = settingsRepository.setAutoPip(enabled)
    fun setStartAudioOnly(enabled: Boolean) = settingsRepository.setStartAudioOnly(enabled)
    fun setAmbientModeEnabled(enabled: Boolean) = settingsRepository.setAmbientModeEnabled(enabled)
    fun applyGlassPreset(preset: GlassPreset) = settingsRepository.applyGlassPreset(preset)
    fun setFrostedBlurDp(blurDp: Float) = settingsRepository.setFrostedBlurDp(blurDp)
    fun setGlassOpacity(opacity: Float) = settingsRepository.setGlassOpacity(opacity)
    fun setEdgeRefractionLevel(level: Float) = settingsRepository.setEdgeRefractionLevel(level)

    fun clearSearchHistory() {
        viewModelScope.launch { database.searchHistoryDao().clearAll() }
    }

    // --- Playlists ---
    fun openPlaylist(playlist: PlaylistEntity) { _activePlaylist.value = playlist }
    fun closePlaylist() { _activePlaylist.value = null }
    fun openCreatePlaylist() { _isCreatePlaylistOpen.value = true }
    fun closeCreatePlaylist() { _isCreatePlaylistOpen.value = false }

    fun openSaveToPlaylist(video: VideoItem) {
        _playlistPickerVideo.value = video
    }

    fun openSaveDetailsToPlaylist(details: VideoDetails) {
        _playlistPickerVideo.value = VideoItem(
            url = details.url,
            title = details.title,
            channelName = details.channelName,
            channelUrl = details.channelUrl,
            thumbnailUrl = details.thumbnailUrl,
            channelAvatarUrl = details.channelAvatarUrl,
            durationSeconds = details.durationSeconds,
            viewCount = details.viewCount,
            uploadedText = details.uploadDate,
            isLive = details.isLive
        )
    }

    fun closeSaveToPlaylist() { _playlistPickerVideo.value = null }

    fun createPlaylist(name: String, description: String, autoSaveVideo: VideoItem? = null) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val entity = PlaylistEntity(
                id = "pl_${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
                description = description.trim(),
                createdAt = now,
                updatedAt = now
            )
            database.playlistDao().upsertPlaylist(entity)
            if (autoSaveVideo != null) {
                database.playlistDao().upsertItem(autoSaveVideo.toPlaylistItem(entity.id))
            }
        }
    }

    fun toggleVideoInPlaylist(playlistId: String, video: VideoItem) {
        viewModelScope.launch {
            val exists = playlistItems.value.any {
                it.playlistId == playlistId && it.videoUrl == video.url
            }
            if (exists) {
                database.playlistDao().removeItem(playlistId, video.url)
            } else {
                database.playlistDao().upsertItem(video.toPlaylistItem(playlistId))
                recommendationEngine.recordPositiveFeedback(
                    title = video.title,
                    channelUrl = video.channelUrl,
                    channelName = video.channelName,
                    strength = 3.2
                )
            }
            database.playlistDao().touchPlaylist(playlistId)
        }
    }

    fun removeVideoFromPlaylist(playlistId: String, videoUrl: String) {
        viewModelScope.launch {
            database.playlistDao().removeItem(playlistId, videoUrl)
            database.playlistDao().touchPlaylist(playlistId)
        }
    }

    fun deletePlaylist(playlistId: String) {
        if (playlistId == WATCH_LATER_ID) return
        viewModelScope.launch {
            database.playlistDao().clearPlaylistItems(playlistId)
            database.playlistDao().deletePlaylist(playlistId)
            if (_activePlaylist.value?.id == playlistId) {
                _activePlaylist.value = null
            }
        }
    }

    private fun VideoItem.toPlaylistItem(playlistId: String) = PlaylistItemEntity(
        playlistId = playlistId,
        videoUrl = url,
        title = title,
        channelName = channelName,
        channelUrl = channelUrl,
        channelAvatarUrl = channelAvatarUrl,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        addedAt = System.currentTimeMillis()
    )

    // --- Home Feed & Filters ---
    fun selectHomeFilter(filterKey: String) {
        val option = HomeFilterOptions.firstOrNull { it.key == filterKey } ?: HomeFilterOptions.first()
        homeLoadJob?.cancel()
        if (option.key == "for_you") {
            lastSeedSignature = null
            _homeState.update { it.copy(activeFilterKey = "for_you", errorMessage = null) }
            refreshHome()
            return
        }
        loadHomeFilterFeed(option)
    }

    fun refreshHome() {
        val key = _homeState.value.activeFilterKey
        if (key == "for_you") {
            viewModelScope.launch {
                val history = database.watchHistoryDao().getAll()
                val searches = database.searchHistoryDao().getRecent()
                val subs = database.subscriptionDao().getAll()
                if (history.isEmpty() && searches.isEmpty() && subs.isEmpty()) {
                    _homeState.value = HomeUiState(
                        activeFilterKey = "for_you",
                        isColdStart = true,
                        isLoading = false
                    )
                } else {
                    loadRecommendedHome(history, searches, subs)
                }
            }
        } else {
            val option = HomeFilterOptions.firstOrNull { it.key == key } ?: HomeFilterOptions[1]
            loadHomeFilterFeed(option)
        }
    }

    private fun loadHomeFilterFeed(option: HomeFilterOption) {
        homeLoadJob?.cancel()
        homeLoadJob = viewModelScope.launch {
            _homeState.value = HomeUiState(
                activeFilterKey = option.key,
                isLoading = true,
                isColdStart = false,
                errorMessage = null
            )
            runCatching {
                when (option.key) {
                    "live" -> repository.fetchLiveStreamsFeed(
                        page = null,
                        subscriptions = database.subscriptionDao().getAll()
                    )
                    "trending" -> repository.fetchTrending(null)
                    else -> {
                        val query = option.query
                        if (query == null) repository.fetchTrending(null)
                        else repository.search(query, null)
                    }
                }
            }.onSuccess { page ->
                _homeState.value = HomeUiState(
                    activeFilterKey = option.key,
                    videos = page.videos,
                    channels = page.channels,
                    nextPage = page.nextPage,
                    isLoading = false,
                    isColdStart = false,
                    errorMessage = null
                )
            }.onFailure { err ->
                _homeState.update {
                    it.copy(
                        isLoading = false,
                        isColdStart = false,
                        errorMessage = err.localizedMessage ?: "Unable to load ${option.label}"
                    )
                }
            }
        }
    }

    fun loadMoreHome() {
        val state = _homeState.value
        val page = state.nextPage ?: return
        if (state.isLoading || state.isLoadingMore || state.activeFilterKey == "for_you") return
        val option = HomeFilterOptions.firstOrNull { it.key == state.activeFilterKey } ?: return

        viewModelScope.launch {
            _homeState.update { it.copy(isLoadingMore = true) }
            runCatching {
                when (option.key) {
                    "live" -> repository.fetchLiveStreamsFeed(page = page, subscriptions = emptyList())
                    "trending" -> repository.fetchTrending(page)
                    else -> {
                        val query = option.query
                        if (query == null) repository.fetchTrending(page)
                        else repository.search(query, page)
                    }
                }
            }.onSuccess { more ->
                _homeState.update { current ->
                    current.copy(
                        videos = (current.videos + more.videos).distinctBy { it.url },
                        channels = (current.channels + more.channels).distinctBy { it.url },
                        nextPage = more.nextPage,
                        isLoadingMore = false
                    )
                }
            }.onFailure {
                _homeState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    private fun loadRecommendedHome(
        history: List<WatchHistoryEntity>,
        searches: List<SearchHistoryEntity>,
        subs: List<SubscriptionEntity>
    ) {
        homeLoadJob?.cancel()
        homeLoadJob = viewModelScope.launch {
            _homeState.update {
                it.copy(
                    activeFilterKey = "for_you",
                    isLoading = it.videos.isEmpty(),
                    isColdStart = false,
                    errorMessage = null
                )
            }
            runCatching {
                val savedItems = database.playlistDao().observeAllPlaylistItems().firstOrNull().orEmpty()
                recommendationEngine.generateHomeRecommendations(
                    repository = repository,
                    watchHistory = history,
                    searchHistory = searches,
                    subscriptions = subs,
                    playlistItems = savedItems,
                    targetCount = 36
                )
            }.onSuccess { videos ->
                _homeState.value = HomeUiState(
                    activeFilterKey = "for_you",
                    videos = videos,
                    isLoading = false,
                    isColdStart = false,
                    errorMessage = null
                )
            }.onFailure { err ->
                _homeState.update {
                    it.copy(
                        isLoading = false,
                        isColdStart = false,
                        errorMessage = err.localizedMessage ?: "Unable to load recommendations"
                    )
                }
            }
        }
    }

    // --- Local Profile & Connected YouTube Web Account ---
    fun openAccountSheet() {
        val currentYt = youtubeWebRepository.getCurrentAccount()
        _accountState.update {
            it.copy(
                isOpen = true,
                session = accountRepository.getCurrentSession(),
                profiles = accountRepository.getAllProfiles(),
                youtubeAccount = currentYt,
                statusMessage = null
            )
        }
        if (currentYt.isConnected && currentYt.availableChannels.size <= 1) {
            viewModelScope.launch {
                youtubeWebRepository.discoverChannelsIfNeeded()
                _accountState.update {
                    it.copy(youtubeAccount = youtubeWebRepository.getCurrentAccount())
                }
            }
        }
    }

    fun closeAccountSheet() {
        _accountState.update { it.copy(isOpen = false, statusMessage = null) }
    }

    fun openYouTubeSignIn() {
        _accountState.update {
            it.copy(
                youtubeWebMode = YouTubeWebSheetMode.SIGN_IN,
                isYouTubeSignInOpen = true,
                isConnectingYouTube = false,
                youtubeError = null
            )
        }
    }

    fun openYouTubeChannelSwitcher() {
        _accountState.update {
            it.copy(
                youtubeWebMode = YouTubeWebSheetMode.CHANNEL_SWITCHER,
                isYouTubeSignInOpen = true,
                isConnectingYouTube = false,
                youtubeError = null
            )
        }
    }

    fun closeYouTubeSignIn() {
        _accountState.update {
            it.copy(
                isYouTubeSignInOpen = false,
                isConnectingYouTube = false,
                youtubeError = null
            )
        }
    }

    fun onYouTubeCookiesCaptured(cookieHeader: String) {
        viewModelScope.launch {
            _accountState.update {
                it.copy(isConnectingYouTube = true, youtubeError = null)
            }
            val result = youtubeWebRepository.saveCookiesAndFetchAccount(cookieHeader)
            result.onSuccess { ytInfo ->
                val cleanHandle = ytInfo.handle.removePrefix("@").ifBlank {
                    ytInfo.displayName.lowercase().replace(Regex("[^a-z0-9._]"), "")
                }
                val updatedProfile = accountRepository.updateActiveProfile(
                    displayName = ytInfo.displayName.ifBlank { accountRepository.getCurrentSession().displayName },
                    username = cleanHandle.ifBlank { accountRepository.getCurrentSession().username },
                    avatarUrl = ytInfo.avatarUrl.ifBlank { accountRepository.getCurrentSession().avatarUrl }
                )

                val syncedSubCount = syncWebSubscriptionsToRoom()

                // Auto-close WebView and report ready status
                _accountState.update {
                    it.copy(
                        session = updatedProfile,
                        profiles = accountRepository.getAllProfiles(),
                        youtubeAccount = ytInfo,
                        isYouTubeSignInOpen = false,
                        isConnectingYouTube = false,
                        youtubeError = null,
                        statusMessage = if (syncedSubCount > 0) {
                            "Connected as ${ytInfo.displayName} • Synced $syncedSubCount subscriptions."
                        } else {
                            "Connected to YouTube as ${ytInfo.displayName}."
                        }
                    )
                }
                loadShortsFeed(reset = true)
            }.onFailure { err ->
                _accountState.update {
                    it.copy(
                        isConnectingYouTube = false,
                        youtubeError = err.localizedMessage ?: "Failed to connect YouTube session. Tap Connect after signing in."
                    )
                }
            }
        }
    }

    fun syncYouTubeNow() {
        viewModelScope.launch {
            _accountState.update { it.copy(isConnectingYouTube = true, statusMessage = "Syncing YouTube account...") }
            val infoResult = youtubeWebRepository.refreshAccountInfo()
            val subCount = syncWebSubscriptionsToRoom()
            infoResult.onSuccess { ytInfo ->
                _accountState.update {
                    it.copy(
                        youtubeAccount = ytInfo,
                        isConnectingYouTube = false,
                        statusMessage = "Synced ${ytInfo.displayName} • $subCount channels refreshed."
                    )
                }
            }.onFailure {
                _accountState.update {
                    it.copy(
                        isConnectingYouTube = false,
                        statusMessage = "YouTube session expired. Please sign in again."
                    )
                }
            }
        }
    }

    fun switchYouTubeChannel(channel: YouTubeChannelOption) {
        viewModelScope.launch {
            _accountState.update {
                it.copy(isConnectingYouTube = true, statusMessage = "Switching to ${channel.displayName}...")
            }
            val result = youtubeWebRepository.switchChannel(channel)
            result.onSuccess { ytInfo ->
                val cleanHandle = ytInfo.handle.removePrefix("@").ifBlank {
                    ytInfo.displayName.lowercase().replace(Regex("[^a-z0-9._]"), "")
                }
                val updatedProfile = accountRepository.updateActiveProfile(
                    displayName = ytInfo.displayName.ifBlank { channel.displayName },
                    username = cleanHandle.ifBlank { accountRepository.getCurrentSession().username },
                    avatarUrl = ytInfo.avatarUrl.ifBlank { accountRepository.getCurrentSession().avatarUrl }
                )
                val subCount = syncWebSubscriptionsToRoom()
                _accountState.update {
                    it.copy(
                        session = updatedProfile,
                        profiles = accountRepository.getAllProfiles(),
                        youtubeAccount = ytInfo,
                        isConnectingYouTube = false,
                        statusMessage = "Switched to ${ytInfo.displayName} • $subCount subscriptions synced."
                    )
                }
                loadShortsFeed(reset = true)
            }.onFailure { err ->
                _accountState.update {
                    it.copy(
                        isConnectingYouTube = false,
                        statusMessage = err.localizedMessage ?: "Failed to switch YouTube channel."
                    )
                }
            }
        }
    }

    fun disconnectYouTubeAccount() {
        viewModelScope.launch {
            youtubeWebRepository.disconnect()
            _accountState.update {
                it.copy(
                    youtubeAccount = YouTubeAccountInfo(),
                    statusMessage = "Disconnected YouTube account. Local profile remains active."
                )
            }
        }
    }

    private suspend fun syncWebSubscriptionsToRoom(): Int {
        val subs = youtubeWebRepository.fetchWebSubscriptions().getOrDefault(emptyList())
        subs.forEach { entry ->
            database.subscriptionDao().upsert(
                SubscriptionEntity(
                    channelUrl = entry.channelUrl,
                    channelName = entry.channelName,
                    avatarUrl = entry.avatarUrl,
                    subscriberCount = entry.subscriberCount
                )
            )
        }
        return subs.size
    }

    fun openYourChannel() {
        val yt = youtubeWebRepository.getCurrentAccount()
        val session = accountRepository.getCurrentSession()
        closeAccountSheet()
        if (yt.isConnected && yt.channelUrl.isNotBlank()) {
            viewModelScope.launch {
                _channelState.value = ChannelUiState(isOpen = true, isLoading = true, isOwnChannel = true)
                runCatching {
                    repository.fetchChannelDetails(yt.channelUrl)
                }.onSuccess { details ->
                    _channelState.value = ChannelUiState(
                        isOpen = true,
                        isLoading = false,
                        isOwnChannel = true,
                        details = details.copy(
                            name = details.name.ifBlank { yt.displayName },
                            avatarUrl = details.avatarUrl.ifBlank { yt.avatarUrl }
                        )
                    )
                }.onFailure {
                    _channelState.value = ChannelUiState(
                        isOpen = true,
                        isLoading = false,
                        isOwnChannel = true,
                        details = ChannelDetails(
                            name = yt.displayName.ifBlank { session.displayName },
                            url = yt.channelUrl,
                            avatarUrl = yt.avatarUrl.ifBlank { session.avatarUrl },
                            bannerUrl = "",
                            subscriberCount = -1L,
                            description = yt.handle.ifBlank { "Your YouTube Channel • Playlists & Watch History" },
                            videos = emptyList()
                        )
                    )
                }
            }
        } else {
            _channelState.value = ChannelUiState(
                isOpen = true,
                isLoading = false,
                isOwnChannel = true,
                details = ChannelDetails(
                    name = session.displayName.ifBlank { "Your Channel" },
                    url = yt.channelUrl,
                    avatarUrl = session.avatarUrl,
                    bannerUrl = "",
                    subscriberCount = -1L,
                    description = "@${session.username} • Personal Playlists & History",
                    videos = emptyList()
                )
            )
        }
    }

    fun updateLocalProfile(displayName: String, username: String, avatarUrl: String) {
        val updated = accountRepository.updateActiveProfile(displayName, username, avatarUrl)
        _accountState.update {
            it.copy(
                session = updated,
                profiles = accountRepository.getAllProfiles(),
                statusMessage = "Local profile updated."
            )
        }
    }

    fun createLocalProfile(displayName: String, username: String, avatarUrl: String) {
        val created = accountRepository.createLocalProfile(displayName, username, avatarUrl)
        _accountState.update {
            it.copy(
                session = created,
                profiles = accountRepository.getAllProfiles(),
                statusMessage = "Switched to new local profile ${created.displayName}."
            )
        }
    }

    fun switchLocalProfile(profileId: String) {
        val target = accountRepository.switchProfile(profileId)
        _accountState.update {
            it.copy(
                session = target,
                profiles = accountRepository.getAllProfiles(),
                statusMessage = "Switched to ${target.displayName}."
            )
        }
    }

    fun deleteLocalProfile(profileId: String) {
        val active = accountRepository.deleteProfile(profileId)
        _accountState.update {
            it.copy(
                session = active,
                profiles = accountRepository.getAllProfiles(),
                statusMessage = "Profile removed."
            )
        }
    }

    // --- Search ---
    fun openSearch() {
        _searchState.update { it.copy(isOpen = true) }
    }

    fun closeSearch() {
        suggestionsJob?.cancel()
        _searchState.update { it.copy(isOpen = false) }
    }

    fun updateSearchQuery(query: String) {
        _searchState.update {
            it.copy(
                query = query,
                activeQuery = if (query.isBlank()) null else it.activeQuery,
                rawVideos = if (query.isBlank()) emptyList() else it.rawVideos,
                rawShorts = if (query.isBlank()) emptyList() else it.rawShorts,
                rawChannels = if (query.isBlank()) emptyList() else it.rawChannels,
                videos = if (query.isBlank()) emptyList() else it.videos,
                shorts = if (query.isBlank()) emptyList() else it.shorts,
                channels = if (query.isBlank()) emptyList() else it.channels
            )
        }
        suggestionsJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _searchState.update { it.copy(suggestions = emptyList()) }
            return
        }
        suggestionsJob = viewModelScope.launch {
            delay(200L)
            val list = repository.fetchSearchSuggestions(trimmed)
            _searchState.update { state ->
                if (state.query.trim() == trimmed) state.copy(suggestions = list) else state
            }
        }
    }

    fun setSearchTypeFilter(filter: SearchTypeFilter) {
        _searchState.update { it.copy(typeFilter = filter) }
        val q = _searchState.value.activeQuery
        if (!q.isNullOrBlank()) {
            submitSearch(q)
        }
    }

    fun setSearchDurationFilter(filter: SearchDurationFilter) {
        _searchState.update { applyFiltersToSearchState(it.copy(durationFilter = filter)) }
    }

    fun setSearchSortFilter(filter: SearchSortFilter) {
        _searchState.update { applyFiltersToSearchState(it.copy(sortFilter = filter)) }
    }

    fun resetSearchFilters() {
        val hadTypeChange = _searchState.value.typeFilter != SearchTypeFilter.ALL
        _searchState.update {
            applyFiltersToSearchState(
                it.copy(
                    typeFilter = SearchTypeFilter.ALL,
                    durationFilter = SearchDurationFilter.ANY,
                    sortFilter = SearchSortFilter.RELEVANCE
                )
            )
        }
        val q = _searchState.value.activeQuery
        if (hadTypeChange && !q.isNullOrBlank()) {
            submitSearch(q)
        }
    }

    private fun applyFiltersToSearchState(state: SearchUiState): SearchUiState {
        val blocked = _unplayableShortIds.value
        val showChannels = state.typeFilter == SearchTypeFilter.ALL || state.typeFilter == SearchTypeFilter.CHANNELS
        val showShorts = state.typeFilter == SearchTypeFilter.ALL || state.typeFilter == SearchTypeFilter.SHORTS
        val showVideos = state.typeFilter != SearchTypeFilter.CHANNELS && state.typeFilter != SearchTypeFilter.SHORTS

        val filteredChannels = if (showChannels) state.rawChannels else emptyList()
        val filteredShorts = if (showShorts) state.rawShorts.filter { it.videoId !in blocked } else emptyList()

        val durationMatched = if (!showVideos) {
            emptyList()
        } else {
            val typeFiltered = when (state.typeFilter) {
                SearchTypeFilter.LIVE -> state.rawVideos.filter { it.isLive }.ifEmpty { state.rawVideos }
                else -> state.rawVideos
            }
            when (state.durationFilter) {
                SearchDurationFilter.ANY -> typeFiltered
                SearchDurationFilter.SHORT -> typeFiltered.filter { it.durationSeconds in 1L..240L }
                SearchDurationFilter.MEDIUM -> typeFiltered.filter { it.durationSeconds in 241L..1200L }
                SearchDurationFilter.LONG -> typeFiltered.filter { it.durationSeconds > 1200L }
            }
        }

        val sortedVideos = when (state.sortFilter) {
            SearchSortFilter.RELEVANCE -> durationMatched
            SearchSortFilter.MOST_VIEWED -> durationMatched.sortedByDescending { it.viewCount }
            SearchSortFilter.NEWEST -> durationMatched.sortedBy { uploadedRecencyRank(it.uploadedText) }
        }

        return state.copy(
            videos = sortedVideos,
            shorts = filteredShorts,
            channels = filteredChannels
        )
    }

    private fun uploadedRecencyRank(uploadedText: String): Long {
        val t = uploadedText.lowercase().trim()
        val num = Regex("""(\d+)""").find(t)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 999L
        return when {
            t.contains("live") || t.contains("stream") -> 0L
            t.contains("second") -> num
            t.contains("minute") -> num * 60L
            t.contains("hour") -> num * 3_600L
            t.contains("day") -> num * 86_400L
            t.contains("week") -> num * 604_800L
            t.contains("month") -> num * 2_592_000L
            t.contains("year") -> num * 31_536_000L
            else -> Long.MAX_VALUE
        }
    }

    fun submitSearch(query: String = _searchState.value.query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        suggestionsJob?.cancel()
        val typeFilter = _searchState.value.typeFilter

        viewModelScope.launch {
            database.searchHistoryDao().upsert(SearchHistoryEntity(query = trimmed))
            recommendationEngine.recordSearchQuery(trimmed)
            _searchState.update {
                it.copy(
                    isOpen = true,
                    query = trimmed,
                    activeQuery = trimmed,
                    continuationQuery = trimmed,
                    triedContinuationQueries = setOf(trimmed.lowercase()),
                    suggestions = emptyList(),
                    isLoading = true,
                    errorMessage = null,
                    rawVideos = emptyList(),
                    rawShorts = emptyList(),
                    rawChannels = emptyList(),
                    videos = emptyList(),
                    shorts = emptyList(),
                    channels = emptyList(),
                    nextPage = null
                )
            }
            runCatching {
                repository.search(trimmed, null, typeFilter)
            }.onSuccess { page ->
                _searchState.update { current ->
                    applyFiltersToSearchState(
                        current.copy(
                            rawVideos = page.videos,
                            rawShorts = page.shorts,
                            rawChannels = page.channels,
                            nextPage = page.nextPage,
                            isLoading = false
                        )
                    )
                }
            }.onFailure { err ->
                _searchState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Search failed"
                    )
                }
            }
        }
    }

    fun loadMoreSearch() {
        val state = _searchState.value
        val baseQuery = state.activeQuery ?: return
        if (state.isLoading || state.isLoadingMore) return

        viewModelScope.launch {
            _searchState.update { it.copy(isLoadingMore = true) }
            val currentQuery = state.continuationQuery ?: baseQuery
            val page = state.nextPage
            val typeFilter = state.typeFilter

            if (page != null) {
                val more = runCatching { repository.search(currentQuery, page, typeFilter) }.getOrNull()
                if (more != null && (more.videos.isNotEmpty() || more.shorts.isNotEmpty() || more.channels.isNotEmpty())) {
                    var newlyAdded = false
                    _searchState.update { current ->
                        val mergedRawVideos = (current.rawVideos + more.videos).distinctBy { it.url }
                        val mergedRawShorts = (current.rawShorts + more.shorts).distinctBy { it.videoId }
                        val mergedRawChannels = (current.rawChannels + more.channels).distinctBy { it.url }
                        newlyAdded = mergedRawVideos.size > current.rawVideos.size ||
                            mergedRawShorts.size > current.rawShorts.size ||
                            mergedRawChannels.size > current.rawChannels.size
                        applyFiltersToSearchState(
                            current.copy(
                                rawVideos = mergedRawVideos,
                                rawShorts = mergedRawShorts,
                                rawChannels = mergedRawChannels,
                                nextPage = more.nextPage,
                                isLoadingMore = false
                            )
                        )
                    }
                    if (newlyAdded) return@launch
                }
            }

            // Pivot seamlessly to related expansion query so search stays endless
            val suggestions = runCatching { repository.fetchSearchSuggestions(baseQuery) }.getOrDefault(emptyList())
            val candidates = (suggestions + listOf(
                "$baseQuery videos",
                "$baseQuery latest",
                "$baseQuery highlights",
                "$baseQuery mix",
                "$baseQuery 4k",
                "$baseQuery live",
                "$baseQuery playlist"
            )).distinct()

            val nextQuery = candidates.firstOrNull {
                it.trim().lowercase() !in _searchState.value.triedContinuationQueries
            } ?: "$baseQuery ${(candidates.size + _searchState.value.triedContinuationQueries.size)}"

            val nextBatch = runCatching { repository.search(nextQuery, null, typeFilter) }.getOrNull()
            _searchState.update { current ->
                val mergedRawVideos = if (nextBatch != null) {
                    (current.rawVideos + nextBatch.videos).distinctBy { it.url }
                } else current.rawVideos
                val mergedRawShorts = if (nextBatch != null) {
                    (current.rawShorts + nextBatch.shorts).distinctBy { it.videoId }
                } else current.rawShorts
                val mergedRawChannels = if (nextBatch != null) {
                    (current.rawChannels + nextBatch.channels).distinctBy { it.url }
                } else current.rawChannels
                applyFiltersToSearchState(
                    current.copy(
                        rawVideos = mergedRawVideos,
                        rawShorts = mergedRawShorts,
                        rawChannels = mergedRawChannels,
                        continuationQuery = nextQuery,
                        triedContinuationQueries = current.triedContinuationQueries + nextQuery.trim().lowercase(),
                        nextPage = nextBatch?.nextPage,
                        isLoadingMore = false
                    )
                )
            }
        }
    }

    fun clearActiveSearchResults() {
        _searchState.update {
            it.copy(
                query = "",
                activeQuery = null,
                suggestions = emptyList(),
                rawVideos = emptyList(),
                rawShorts = emptyList(),
                rawChannels = emptyList(),
                videos = emptyList(),
                shorts = emptyList(),
                channels = emptyList(),
                nextPage = null,
                errorMessage = null
            )
        }
    }

    fun deleteSearchHistory(query: String) {
        viewModelScope.launch {
            database.searchHistoryDao().delete(query)
        }
    }

    fun refreshSubscriptionsFeed(currentSubs: List<SubscriptionEntity> = subscriptions.value) {
        if (currentSubs.isEmpty()) {
            _subscriptionsFeedState.value = SubscriptionsUiState(videos = emptyList(), isLoading = false)
            return
        }
        viewModelScope.launch {
            _subscriptionsFeedState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                repository.fetchSubscriptionsFeed(currentSubs)
            }.onSuccess { items ->
                _subscriptionsFeedState.value = SubscriptionsUiState(videos = items, isLoading = false)
            }.onFailure { err ->
                _subscriptionsFeedState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Failed to refresh subscriptions"
                    )
                }
            }
        }
    }

    fun openChannel(channelUrl: String) {
        if (channelUrl.isBlank()) return
        viewModelScope.launch {
            _channelState.value = ChannelUiState(isOpen = true, isLoading = true, isOwnChannel = false)
            runCatching {
                repository.fetchChannelDetails(channelUrl)
            }.onSuccess { details ->
                _channelState.value = ChannelUiState(isOpen = true, isLoading = false, isOwnChannel = false, details = details)
            }.onFailure { err ->
                _channelState.value = ChannelUiState(
                    isOpen = true,
                    isLoading = false,
                    isOwnChannel = false,
                    errorMessage = err.localizedMessage ?: "Failed to open channel"
                )
            }
        }
    }

    fun closeChannel() {
        _channelState.value = ChannelUiState(isOpen = false)
    }

    fun loadMoreChannelVideos() {
        val state = _channelState.value
        val details = state.details ?: return
        val handler = details.videosTabHandler ?: return
        val nextPage = details.videosNextPage ?: return
        if (state.isLoading || state.isLoadingMore) return

        viewModelScope.launch {
            _channelState.update { it.copy(isLoadingMore = true) }
            runCatching {
                repository.fetchMoreChannelVideos(
                    tabHandler = handler,
                    page = nextPage,
                    fallbackAvatarUrl = details.avatarUrl
                )
            }.onSuccess { (extraVideos, nextNextPage) ->
                _channelState.update { current ->
                    val currentDetails = current.details ?: return@update current.copy(isLoadingMore = false)
                    current.copy(
                        isLoadingMore = false,
                        details = currentDetails.copy(
                            videos = (currentDetails.videos + extraVideos).distinctBy { it.url },
                            videosNextPage = nextNextPage
                        )
                    )
                }
            }.onFailure {
                _channelState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun toggleSubscription(
        channelUrl: String,
        channelName: String,
        avatarUrl: String,
        subscriberCount: Long
    ) {
        if (channelUrl.isBlank()) return
        viewModelScope.launch {
            val isCurrentlySubscribed = subscriptions.value.any { it.channelUrl == channelUrl }
            if (isCurrentlySubscribed) {
                database.subscriptionDao().delete(channelUrl)
            } else {
                database.subscriptionDao().upsert(
                    SubscriptionEntity(
                        channelUrl = channelUrl,
                        channelName = channelName,
                        avatarUrl = avatarUrl,
                        subscriberCount = subscriberCount
                    )
                )
            }
            if (youtubeWebRepository.hasValidAuthCookies()) {
                youtubeWebRepository.setSubscriptionStatus(
                    channelUrlOrId = channelUrl,
                    subscribe = !isCurrentlySubscribed
                )
            }
        }
    }

    fun toggleLikeVideo(videoUrl: String) {
        if (videoUrl.isBlank()) return
        if (!youtubeWebRepository.hasValidAuthCookies()) {
            openYouTubeSignIn()
            return
        }
        val wasLiked = videoUrl in _likedVideoUrls.value
        val nextLiked = !wasLiked
        _likedVideoUrls.update { set -> if (nextLiked) set + videoUrl else set - videoUrl }
        if (nextLiked) {
            playerManager.uiState.value.activeVideo
                ?.takeIf { it.url == videoUrl }
                ?.let { details ->
                    recommendationEngine.recordPositiveFeedback(
                        title = details.title,
                        channelUrl = details.channelUrl,
                        channelName = details.channelName,
                        strength = 3.8
                    )
                }
        }
        viewModelScope.launch {
            val res = youtubeWebRepository.setLikeStatus(videoUrl, nextLiked)
            if (res is WebActionResult.Error) {
                _likedVideoUrls.update { set -> if (wasLiked) set + videoUrl else set - videoUrl }
                if (res.needsAuth) openYouTubeSignIn()
            }
        }
    }

    // --- Read-Only Live Chat & Comments ---
    fun setLiveChatExpanded(expanded: Boolean) {
        val url = _liveChatState.value.videoUrl
        _liveChatState.update { it.copy(isExpanded = expanded, statusMessage = null) }
        if (expanded && url.isNotBlank() && _liveChatState.value.messages.isEmpty()) {
            startLiveChatPolling(url)
        }
    }

    fun switchLiveChatMode(mode: LiveChatMode) {
        val state = _liveChatState.value
        if (state.videoUrl.isBlank() || state.selectedMode == mode) return
        val modeContinuation = when (mode) {
            LiveChatMode.TOP_CHAT -> state.topChatContinuation
            LiveChatMode.LIVE_CHAT -> state.liveChatContinuation
        }
        _liveChatState.update {
            it.copy(
                selectedMode = mode,
                messages = emptyList(),
                isLoading = true,
                statusMessage = null
            )
        }
        startLiveChatPolling(state.videoUrl, initialContinuation = modeContinuation)
    }

    private fun startLiveChatPolling(videoUrl: String, initialContinuation: String? = null) {
        liveChatPollJob?.cancel()
        liveChatPollJob = viewModelScope.launch {
            _liveChatState.update { it.copy(isLoading = true, statusMessage = null) }
            var continuation: String? = initialContinuation
            var isReplay = false
            while (isActive && _liveChatState.value.videoUrl == videoUrl) {
                val pageResult = youtubeWebRepository.fetchLiveChatPage(
                    videoUrl = videoUrl,
                    continuation = continuation,
                    isReplayHint = isReplay
                )
                val page = pageResult.getOrNull()
                if (page == null || !page.isAvailable) {
                    _liveChatState.update {
                        it.copy(
                            isLoading = false,
                            isAvailable = it.messages.isNotEmpty(),
                            statusMessage = if (it.messages.isEmpty()) "Live chat is unavailable for this stream." else null
                        )
                    }
                    break
                }
                continuation = page.continuation
                isReplay = page.isReplay
                _liveChatState.update { current ->
                    val existingIds = current.messages.asSequence().map { m -> m.id }.toHashSet()
                    val fresh = page.messages.filter { m -> m.id !in existingIds }
                    current.copy(
                        isAvailable = true,
                        isLoading = false,
                        isReplay = page.isReplay,
                        messages = (current.messages + fresh).takeLast(250),
                        nextContinuation = page.continuation,
                        sendParams = page.sendParams ?: current.sendParams,
                        topChatContinuation = page.topChatContinuation ?: current.topChatContinuation,
                        liveChatContinuation = page.liveChatContinuation ?: current.liveChatContinuation
                    )
                }
                if (continuation.isNullOrBlank()) break
                delay(page.timeoutMs)
            }
        }
    }

    fun sendLiveChatMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        if (!youtubeWebRepository.hasValidAuthCookies()) {
            openYouTubeSignIn()
            return
        }
        val state = _liveChatState.value
        val videoUrl = state.videoUrl.ifBlank { return }
        viewModelScope.launch {
            _liveChatState.update { it.copy(isSending = true, statusMessage = null) }
            when (val res = youtubeWebRepository.sendLiveChatMessage(
                videoUrl = videoUrl,
                messageText = trimmed,
                sendParamsHint = state.sendParams
            )) {
                is WebActionResult.Success -> {
                    val yt = youtubeWebRepository.getCurrentAccount()
                    val localSession = accountRepository.getCurrentSession()
                    val echoMsg = LiveChatMessage(
                        id = "local_${System.currentTimeMillis()}",
                        authorName = yt.displayName.ifBlank { localSession.displayName },
                        authorAvatarUrl = yt.avatarUrl.ifBlank { localSession.avatarUrl },
                        messageText = trimmed,
                        timestampText = "Now"
                    )
                    _liveChatState.update {
                        it.copy(
                            isSending = false,
                            messages = (it.messages + echoMsg).takeLast(250),
                            statusMessage = null
                        )
                    }
                }
                is WebActionResult.Error -> {
                    _liveChatState.update {
                        it.copy(isSending = false, statusMessage = res.message)
                    }
                    if (res.needsAuth) openYouTubeSignIn()
                }
            }
        }
    }

    fun setCommentsExpanded(expanded: Boolean) {
        _commentsState.update { it.copy(isExpanded = expanded, statusMessage = null) }
        val current = _commentsState.value
        if (expanded && current.videoUrl.isNotBlank() && current.comments.isEmpty() && !current.isLoading) {
            loadVideoComments(current.videoUrl)
        }
    }

    private fun loadVideoComments(videoUrl: String) {
        commentsLoadJob?.cancel()
        commentsLoadJob = viewModelScope.launch {
            _commentsState.update { it.copy(isLoading = true, statusMessage = null) }
            val loaded = repository.fetchVideoComments(videoUrl)
            _commentsState.update { current ->
                if (current.videoUrl == videoUrl) {
                    current.copy(
                        isLoading = false,
                        comments = loaded,
                        statusMessage = if (loaded.isEmpty()) "No comments found or comments disabled." else null
                    )
                } else {
                    current
                }
            }
        }
    }

    fun postComment(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        if (!youtubeWebRepository.hasValidAuthCookies()) {
            openYouTubeSignIn()
            return
        }
        val videoUrl = _commentsState.value.videoUrl.ifBlank { return }
        viewModelScope.launch {
            _commentsState.update { it.copy(isPosting = true, statusMessage = null) }
            when (val res = youtubeWebRepository.postVideoComment(videoUrl, trimmed)) {
                is WebActionResult.Success -> {
                    val yt = youtubeWebRepository.getCurrentAccount()
                    val localSession = accountRepository.getCurrentSession()
                    val posted = VideoCommentItem(
                        id = "posted_${System.currentTimeMillis()}",
                        authorName = yt.displayName.ifBlank { localSession.displayName },
                        authorAvatarUrl = yt.avatarUrl.ifBlank { localSession.avatarUrl },
                        text = trimmed,
                        publishedText = "Just now"
                    )
                    _commentsState.update {
                        it.copy(
                            isPosting = false,
                            comments = listOf(posted) + it.comments,
                            statusMessage = "Comment posted to YouTube."
                        )
                    }
                }
                is WebActionResult.Error -> {
                    _commentsState.update { it.copy(isPosting = false, statusMessage = res.message) }
                    if (res.needsAuth) openYouTubeSignIn()
                }
            }
        }
    }

    fun playVideo(videoUrl: String) {
        val defaultAudioOnly = if (playerManager.uiState.value.hasActiveSession) {
            playerManager.uiState.value.isAudioOnly
        } else {
            settingsRepository.state.value.startAudioOnly
        }
        playerManager.playVideo(
            videoUrl = videoUrl,
            audioOnly = defaultAudioOnly,
            preferredQualityLabel = settingsRepository.state.value.defaultQualityLabel,
            preferredAudioCode = settingsRepository.state.value.preferredVideoAudioCode
        )
    }

    fun playOffline(download: DownloadEntity) {
        playerManager.playOffline(download)
    }

    fun startDownload(
        details: VideoDetails,
        quality: VideoStreamOption?,
        audio: AudioStreamOption?,
        audioOnly: Boolean
    ) {
        downloadCoordinator.enqueueVideoDownload(
            details = details,
            quality = quality,
            audio = audio ?: details.audioStreams.firstOrNull(),
            audioOnly = audioOnly
        )
    }

    fun deleteDownload(download: DownloadEntity) {
        downloadCoordinator.deleteDownload(download)
    }

    fun exportDownloadToDevice(download: DownloadEntity) {
        viewModelScope.launch {
            _downloadExportStatus.value = "Saving ${download.title} to device storage..."
            val result = downloadCoordinator.exportToDeviceStorage(download)
            _downloadExportStatus.value = result.getOrElse {
                "Export failed: ${it.localizedMessage ?: "Unknown error"}"
            }
            delay(4_500L)
            _downloadExportStatus.value = null
        }
    }

    fun deleteHistoryItem(videoUrl: String) {
        viewModelScope.launch {
            database.watchHistoryDao().delete(videoUrl)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            database.watchHistoryDao().clearAll()
        }
    }

    companion object {
        const val WATCH_LATER_ID = "watch_later"
    }
}
