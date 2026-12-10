package com.glasstube.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glasstube.app.GlassTubeApplication
import com.glasstube.app.data.account.AccountConfig
import com.glasstube.app.data.account.AccountSession
import com.glasstube.app.data.account.AccountSyncOutcome
import com.glasstube.app.data.extractor.AudioStreamOption
import com.glasstube.app.data.extractor.ChannelDetails
import com.glasstube.app.data.extractor.ChannelSearchItem
import com.glasstube.app.data.extractor.VideoDetails
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.data.extractor.VideoStreamOption
import com.glasstube.app.data.local.DownloadEntity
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page

enum class AppTab(val label: String) {
    HOME("Home"),
    SHORTS("Shorts"),
    SUBSCRIPTIONS("Subs"),
    LIBRARY("Library")
}

data class HomeFilterOption(
    val key: String,
    val label: String,
    val query: String? = null
)

val HomeFilterOptions = listOf(
    HomeFilterOption("for_you", "For You"),
    HomeFilterOption("trending", "Trending"),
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

data class ShortsUiState(
    val items: List<VideoItem> = emptyList(),
    val nextPage: Page? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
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
    val config: AccountConfig = AccountConfig(),
    val isBusy: Boolean = false,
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
    val details: ChannelDetails? = null,
    val errorMessage: String? = null
)

/**
 * Shared root ViewModel driving Home (For You + Trending + quick filters),
 * vertical Shorts feed, dedicated Search with suggestions, GitHub HTML Account sync,
 * Subscriptions, Library, Channel views, and Player actions.
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as GlassTubeApplication
    private val repository = app.youtubeRepository
    private val accountRepository = app.accountRepository
    private val database = app.database
    val playerManager = app.playerManager
    private val downloadCoordinator = app.downloadCoordinator

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _shortsState = MutableStateFlow(ShortsUiState())
    val shortsState: StateFlow<ShortsUiState> = _shortsState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _accountState = MutableStateFlow(
        AccountUiState(
            session = accountRepository.getCurrentSession(),
            config = accountRepository.getConfig()
        )
    )
    val accountState: StateFlow<AccountUiState> = _accountState.asStateFlow()

    private val _subscriptionsFeedState = MutableStateFlow(SubscriptionsUiState())
    val subscriptionsFeedState: StateFlow<SubscriptionsUiState> = _subscriptionsFeedState.asStateFlow()

    private val _channelState = MutableStateFlow(ChannelUiState())
    val channelState: StateFlow<ChannelUiState> = _channelState.asStateFlow()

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

    private var suggestionsJob: Job? = null
    private var homeLoadJob: Job? = null
    private var lastSeedSignature: String? = null

    init {
        viewModelScope.launch {
            subscriptions.collect { subs ->
                refreshSubscriptionsFeed(subs)
            }
        }

        // Refresh personalized For You recommendations automatically when history/searches/subs change.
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
        if (tab == AppTab.SHORTS) {
            playerManager.pauseIfPlaying()
            if (_shortsState.value.items.isEmpty() && !_shortsState.value.isLoading) {
                refreshShorts()
            }
        }
        _selectedTab.value = tab
    }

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
                if (option.key == "trending" || option.query == null) {
                    repository.fetchTrending(null)
                } else {
                    repository.search(option.query, null)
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
                if (option.key == "trending" || option.query == null) {
                    repository.fetchTrending(page)
                } else {
                    repository.search(option.query, page)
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

    fun refreshShorts() {
        viewModelScope.launch {
            _shortsState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                val subs = database.subscriptionDao().getAll()
                repository.fetchShortsFeed(page = null, subscriptions = subs)
            }.onSuccess { page ->
                _shortsState.value = ShortsUiState(
                    items = page.videos,
                    nextPage = page.nextPage,
                    isLoading = false
                )
            }.onFailure { err ->
                _shortsState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Unable to load Shorts"
                    )
                }
            }
        }
    }

    fun loadMoreShorts() {
        val state = _shortsState.value
        val page = state.nextPage ?: return
        if (state.isLoading || state.isLoadingMore) return
        viewModelScope.launch {
            _shortsState.update { it.copy(isLoadingMore = true) }
            runCatching {
                repository.fetchShortsFeed(page = page, subscriptions = emptyList())
            }.onSuccess { more ->
                _shortsState.update { current ->
                    current.copy(
                        items = (current.items + more.videos).distinctBy { it.url },
                        nextPage = more.nextPage,
                        isLoadingMore = false
                    )
                }
            }.onFailure {
                _shortsState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    suspend fun loadShortDetails(videoUrl: String): VideoDetails {
        val details = repository.fetchVideoDetails(videoUrl)
        database.watchHistoryDao().upsert(
            WatchHistoryEntity(
                videoUrl = details.url,
                title = details.title,
                channelName = details.channelName,
                channelUrl = details.channelUrl,
                channelAvatarUrl = details.channelAvatarUrl,
                thumbnailUrl = details.thumbnailUrl,
                durationSeconds = details.durationSeconds,
                positionMs = 0L,
                watchedAt = System.currentTimeMillis()
            )
        )
        return details
    }

    fun openAccountSheet() {
        _accountState.update {
            it.copy(
                isOpen = true,
                session = accountRepository.getCurrentSession(),
                config = accountRepository.getConfig(),
                statusMessage = null
            )
        }
    }

    fun closeAccountSheet() {
        _accountState.update { it.copy(isOpen = false, statusMessage = null) }
    }

    fun signInAccount(identifier: String, password: String) {
        viewModelScope.launch {
            _accountState.update { it.copy(isBusy = true, statusMessage = null) }
            runCatching {
                accountRepository.signIn(
                    identifier = identifier,
                    password = password,
                    localSubscriptions = database.subscriptionDao().getAll(),
                    localHistory = database.watchHistoryDao().getAll()
                )
            }.onSuccess { outcome ->
                applyMergedAccountData(outcome)
            }.onFailure { err ->
                _accountState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = err.localizedMessage ?: "Sign in failed"
                    )
                }
            }
        }
    }

    fun registerAccount(
        username: String,
        email: String,
        displayName: String,
        avatarUrl: String,
        password: String
    ) {
        viewModelScope.launch {
            _accountState.update { it.copy(isBusy = true, statusMessage = null) }
            runCatching {
                accountRepository.register(
                    username = username,
                    email = email,
                    displayName = displayName,
                    avatarUrl = avatarUrl,
                    password = password,
                    localSubscriptions = database.subscriptionDao().getAll(),
                    localHistory = database.watchHistoryDao().getAll()
                )
            }.onSuccess { outcome ->
                applyMergedAccountData(outcome)
            }.onFailure { err ->
                _accountState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = err.localizedMessage ?: "Registration failed"
                    )
                }
            }
        }
    }

    fun updateAccountProfile(displayName: String, avatarUrl: String) {
        viewModelScope.launch {
            _accountState.update { it.copy(isBusy = true, statusMessage = null) }
            runCatching {
                accountRepository.syncAccount(
                    localSubscriptions = database.subscriptionDao().getAll(),
                    localHistory = database.watchHistoryDao().getAll(),
                    updatedDisplayName = displayName,
                    updatedAvatarUrl = avatarUrl
                )
            }.onSuccess { outcome ->
                applyMergedAccountData(outcome)
            }.onFailure { err ->
                _accountState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = err.localizedMessage ?: "Profile update failed"
                    )
                }
            }
        }
    }

    fun syncAccountNow() {
        viewModelScope.launch {
            _accountState.update { it.copy(isBusy = true, statusMessage = null) }
            runCatching {
                accountRepository.syncAccount(
                    localSubscriptions = database.subscriptionDao().getAll(),
                    localHistory = database.watchHistoryDao().getAll()
                )
            }.onSuccess { outcome ->
                applyMergedAccountData(outcome)
            }.onFailure { err ->
                _accountState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = err.localizedMessage ?: "Sync failed"
                    )
                }
            }
        }
    }

    fun saveAccountConfig(websiteUrl: String, githubRepo: String, githubToken: String) {
        accountRepository.saveConfig(websiteUrl, githubRepo, githubToken)
        _accountState.update {
            it.copy(
                config = accountRepository.getConfig(),
                statusMessage = "Website sync settings saved."
            )
        }
    }

    fun clearAccountToken() {
        accountRepository.clearToken()
        _accountState.update {
            it.copy(
                config = accountRepository.getConfig(),
                statusMessage = "GitHub write token removed from this phone."
            )
        }
    }

    fun signOutAccount() {
        accountRepository.signOut()
        _accountState.update {
            it.copy(
                session = AccountSession(),
                statusMessage = "Signed out."
            )
        }
    }

    private suspend fun applyMergedAccountData(outcome: AccountSyncOutcome) {
        outcome.mergedSubscriptions.forEach { sub ->
            database.subscriptionDao().upsert(sub)
        }
        outcome.mergedHistory.forEach { item ->
            database.watchHistoryDao().upsert(item)
        }
        _accountState.update {
            it.copy(
                session = outcome.session,
                config = accountRepository.getConfig(),
                isBusy = false,
                statusMessage = outcome.message
            )
        }
    }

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
            _channelState.value = ChannelUiState(isOpen = true, isLoading = true)
            runCatching {
                repository.fetchChannelDetails(channelUrl)
            }.onSuccess { details ->
                _channelState.value = ChannelUiState(isOpen = true, isLoading = false, details = details)
            }.onFailure { err ->
                _channelState.value = ChannelUiState(
                    isOpen = true,
                    isLoading = false,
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
        }
    }

    fun playVideo(videoUrl: String) {
        _searchState.update { it.copy(isOpen = false) }
        playerManager.playVideo(videoUrl)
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
}
