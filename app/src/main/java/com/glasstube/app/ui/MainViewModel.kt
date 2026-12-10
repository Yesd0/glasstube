package com.glasstube.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glasstube.app.GlassTubeApplication
import com.glasstube.app.data.extractor.AudioStreamOption
import com.glasstube.app.data.extractor.ChannelDetails
import com.glasstube.app.data.extractor.ChannelSearchItem
import com.glasstube.app.data.extractor.VideoDetails
import com.glasstube.app.data.extractor.VideoItem
import com.glasstube.app.data.extractor.VideoStreamOption
import com.glasstube.app.data.local.DownloadEntity
import com.glasstube.app.data.local.SubscriptionEntity
import com.glasstube.app.data.local.WatchHistoryEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page

enum class AppTab(val label: String) {
    EXPLORE("Explore"),
    SUBSCRIPTIONS("Subs"),
    LIBRARY("Library")
}

data class ExploreUiState(
    val videos: List<VideoItem> = emptyList(),
    val channels: List<ChannelSearchItem> = emptyList(),
    val searchQuery: String = "",
    val activeQuery: String? = null,
    val nextPage: Page? = null,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null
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
 * Shared root ViewModel driving Explore/Search, local Subscriptions feed,
 * Library (Downloads + History), Channel views, and Player actions.
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as GlassTubeApplication
    private val repository = app.youtubeRepository
    private val database = app.database
    val playerManager = app.playerManager
    private val downloadCoordinator = app.downloadCoordinator

    private val _selectedTab = MutableStateFlow(AppTab.EXPLORE)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _exploreState = MutableStateFlow(ExploreUiState())
    val exploreState: StateFlow<ExploreUiState> = _exploreState.asStateFlow()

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

    init {
        loadExploreFeed()
        viewModelScope.launch {
            subscriptions.collect { subs ->
                refreshSubscriptionsFeed(subs)
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _exploreState.update { it.copy(searchQuery = query) }
    }

    fun submitSearch(query: String = _exploreState.value.searchQuery) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            loadExploreFeed()
            return
        }
        viewModelScope.launch {
            _exploreState.update {
                it.copy(
                    activeQuery = trimmed,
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
                _exploreState.update {
                    it.copy(
                        videos = page.videos,
                        channels = page.channels,
                        nextPage = page.nextPage,
                        isLoading = false
                    )
                }
            }.onFailure { err ->
                _exploreState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Search failed"
                    )
                }
            }
        }
    }

    fun loadExploreFeed() {
        viewModelScope.launch {
            _exploreState.update {
                it.copy(
                    activeQuery = null,
                    searchQuery = "",
                    isLoading = true,
                    errorMessage = null,
                    channels = emptyList()
                )
            }
            runCatching {
                repository.fetchTrending(null)
            }.onSuccess { page ->
                _exploreState.update {
                    it.copy(
                        videos = page.videos,
                        nextPage = page.nextPage,
                        isLoading = false
                    )
                }
            }.onFailure { err ->
                _exploreState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Unable to load feed"
                    )
                }
            }
        }
    }

    fun loadMoreExplore() {
        val state = _exploreState.value
        val page = state.nextPage ?: return
        if (state.isLoading || state.isLoadingMore) return

        viewModelScope.launch {
            _exploreState.update { it.copy(isLoadingMore = true) }
            runCatching {
                val query = state.activeQuery
                if (query.isNullOrBlank()) repository.fetchTrending(page) else repository.search(query, page)
            }.onSuccess { more ->
                _exploreState.update { current ->
                    current.copy(
                        videos = (current.videos + more.videos).distinctBy { it.url },
                        channels = (current.channels + more.channels).distinctBy { it.url },
                        nextPage = more.nextPage,
                        isLoadingMore = false
                    )
                }
            }.onFailure {
                _exploreState.update { it.copy(isLoadingMore = false) }
            }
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
