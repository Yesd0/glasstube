package com.glasstube.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glasstube.app.GlassTubeApplication
import com.glasstube.app.data.account.AccountSession
import com.glasstube.app.data.account.LiveChatMessage
import com.glasstube.app.data.account.WebActionResult
import com.glasstube.app.data.account.YouTubeAccountInfo
import com.glasstube.app.data.extractor.AudioStreamOption
import com.glasstube.app.data.extractor.ChannelDetails
import com.glasstube.app.data.extractor.ChannelSearchItem
import com.glasstube.app.data.extractor.VideoCommentItem
import com.glasstube.app.data.extractor.VideoDetails
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.data.extractor.VideoStreamOption
import com.glasstube.app.data.local.AppIconOption
import com.glasstube.app.data.local.AppSettingsState
import com.glasstube.app.data.local.DownloadEntity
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page
import java.util.UUID

enum class AppTab(val label: String) {
    HOME("Home"),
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
    val suggestions: List<String> = emptyList(),
    val videos: List<VideoItem> = emptyList(),
    val channels: List<ChannelSearchItem> = emptyList(),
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
    val messages: List<LiveChatMessage> = emptyList(),
    val nextContinuation: String? = null,
    val sendParams: String? = null,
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
            subscriptions.collect { subs ->
                refreshSubscriptionsFeed(subs)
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
        _selectedTab.value = tab
    }

    // --- App Settings ---
    fun openSettings() { _isSettingsOpen.value = true }
    fun closeSettings() { _isSettingsOpen.value = false }
    fun selectAppIcon(option: AppIconOption) = settingsRepository.selectAppIcon(option)
    fun setDefaultQuality(q: String) = settingsRepository.setDefaultQuality(q)
    fun setSkipSeconds(sec: Int) = settingsRepository.setSkipSeconds(sec)
    fun setAutoPip(enabled: Boolean) = settingsRepository.setAutoPip(enabled)
    fun setStartAudioOnly(enabled: Boolean) = settingsRepository.setStartAudioOnly(enabled)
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
                repository.fetchRecommendedHomeFeed(history, searches, subs)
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
        _accountState.update {
            it.copy(
                isOpen = true,
                session = accountRepository.getCurrentSession(),
                profiles = accountRepository.getAllProfiles(),
                youtubeAccount = youtubeWebRepository.getCurrentAccount(),
                statusMessage = null
            )
        }
    }

    fun closeAccountSheet() {
        _accountState.update { it.copy(isOpen = false, statusMessage = null) }
    }

    fun openYouTubeSignIn() {
        _accountState.update {
            it.copy(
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
                videos = if (query.isBlank()) emptyList() else it.videos,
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

    fun submitSearch(query: String = _searchState.value.query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        suggestionsJob?.cancel()

        viewModelScope.launch {
            database.searchHistoryDao().upsert(SearchHistoryEntity(query = trimmed))
            _searchState.update {
                it.copy(
                    isOpen = true,
                    query = trimmed,
                    activeQuery = trimmed,
                    suggestions = emptyList(),
                    isLoading = true,
                    errorMessage = null,
                    videos = emptyList(),
                    channels = emptyList(),
                    nextPage = null
                )
            }
            runCatching {
                repository.search(trimmed, null)
            }.onSuccess { page ->
                _searchState.update {
                    it.copy(
                        videos = page.videos,
                        channels = page.channels,
                        nextPage = page.nextPage,
                        isLoading = false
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
        val page = state.nextPage ?: return
        val query = state.activeQuery ?: return
        if (state.isLoading || state.isLoadingMore) return

        viewModelScope.launch {
            _searchState.update { it.copy(isLoadingMore = true) }
            runCatching {
                repository.search(query, page)
            }.onSuccess { more ->
                _searchState.update { current ->
                    current.copy(
                        videos = (current.videos + more.videos).distinctBy { it.url },
                        channels = (current.channels + more.channels).distinctBy { it.url },
                        nextPage = more.nextPage,
                        isLoadingMore = false
                    )
                }
            }.onFailure {
                _searchState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun clearActiveSearchResults() {
        _searchState.update {
            it.copy(
                query = "",
                activeQuery = null,
                suggestions = emptyList(),
                videos = emptyList(),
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
        viewModelScope.launch {
            val res = youtubeWebRepository.setLikeStatus(videoUrl, nextLiked)
            if (res is WebActionResult.Error) {
                _likedVideoUrls.update { set -> if (wasLiked) set + videoUrl else set - videoUrl }
                if (res.needsAuth) openYouTubeSignIn()
            }
        }
    }

    // --- Live Chat & Comments ---
    fun setLiveChatExpanded(expanded: Boolean) {
        val url = _liveChatState.value.videoUrl
        _liveChatState.update { it.copy(isExpanded = expanded, statusMessage = null) }
        if (expanded && url.isNotBlank() && _liveChatState.value.messages.isEmpty()) {
            startLiveChatPolling(url)
        }
    }

    private fun startLiveChatPolling(videoUrl: String) {
        liveChatPollJob?.cancel()
        liveChatPollJob = viewModelScope.launch {
            _liveChatState.update { it.copy(isLoading = true, statusMessage = null) }
            var continuation: String? = null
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
                        messages = (current.messages + fresh).takeLast(120),
                        nextContinuation = page.continuation,
                        sendParams = page.sendParams ?: current.sendParams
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
            val result = youtubeWebRepository.sendLiveChatMessage(
                videoUrl = videoUrl,
                messageText = trimmed,
                sendParamsHint = state.sendParams
            )
            when (result) {
                is WebActionResult.Success -> {
                    val yt = youtubeWebRepository.getCurrentAccount()
                    val localSession = accountRepository.getCurrentSession()
                    val localMsg = LiveChatMessage(
                        id = "local_${System.currentTimeMillis()}",
                        authorName = yt.displayName.ifBlank { localSession.displayName },
                        authorAvatarUrl = yt.avatarUrl.ifBlank { localSession.avatarUrl },
                        messageText = trimmed,
                        timestampText = "Now"
                    )
                    _liveChatState.update {
                        it.copy(
                            isSending = false,
                            messages = (it.messages + localMsg).takeLast(120),
                            statusMessage = null
                        )
                    }
                }
                is WebActionResult.Error -> {
                    _liveChatState.update {
                        it.copy(isSending = false, statusMessage = result.message)
                    }
                    if (result.needsAuth) openYouTubeSignIn()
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
        _searchState.update { it.copy(isOpen = false) }
        val defaultAudioOnly = if (playerManager.uiState.value.hasActiveSession) {
            playerManager.uiState.value.isAudioOnly
        } else {
            settingsRepository.state.value.startAudioOnly
        }
        playerManager.playVideo(
            videoUrl = videoUrl,
            audioOnly = defaultAudioOnly,
            preferredQualityLabel = settingsRepository.state.value.defaultQualityLabel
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
