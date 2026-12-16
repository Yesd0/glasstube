package com.glasstube.app.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.glasstube.app.data.extractor.AudioStreamOption
import com.glasstube.app.data.extractor.AudioTrackPreferences
import com.glasstube.app.data.extractor.RecommendationEngine
import com.glasstube.app.data.extractor.VideoDetails
import com.glasstube.app.data.extractor.VideoStreamOption
import com.glasstube.app.data.extractor.YoutubeRepository
import com.glasstube.app.data.local.DownloadEntity
import com.glasstube.app.data.local.WatchHistoryDao
import com.glasstube.app.data.local.WatchHistoryEntity
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PlayerUiState(
    val activeVideo: VideoDetails? = null,
    val offlineDownload: DownloadEntity? = null,
    val selectedQuality: VideoStreamOption? = null,
    val isAutoQuality: Boolean = true,
    val selectedAudio: AudioStreamOption? = null,
    val playbackSpeed: Float = 1.0f,
    val isAudioOnly: Boolean = false,
    val isOffline: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isLoadingStream: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isExpanded: Boolean = false,
    val isFullscreen: Boolean = false,
    val isInPipMode: Boolean = false,
    val guardianStatus: String? = null,
    val errorMessage: String? = null
) {
    val hasActiveSession: Boolean
        get() = activeVideo != null || offlineDownload != null || isLoadingStream

    val displayTitle: String
        get() = activeVideo?.title ?: offlineDownload?.title.orEmpty()

    val displayChannel: String
        get() = activeVideo?.channelName ?: offlineDownload?.channelName.orEmpty()

    val displayThumbnail: String
        get() = activeVideo?.thumbnailUrl ?: offlineDownload?.thumbnailUrl.orEmpty()

    val displayChannelAvatar: String
        get() = activeVideo?.channelAvatarUrl ?: offlineDownload?.channelAvatarUrl.orEmpty()
}

/**
 * Coordinates MediaController lifecycle, quality switching, audio-only mode,
 * resume-position tracking in Room, and offline file playback.
 */
class PlayerManager(
    context: Context,
    private val repository: YoutubeRepository,
    private val watchHistoryDao: WatchHistoryDao,
    private val recommendationEngine: RecommendationEngine,
    private val playbackGuardian: PlaybackGuardian
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _controllerFlow = MutableStateFlow<MediaController?>(null)
    val controllerFlow: StateFlow<MediaController?> = _controllerFlow.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var pendingMediaItem: Pair<MediaItem, Long>? = null
    private var streamLoadJob: Job? = null
    private var progressTickerJob: Job? = null
    private var stallWatchdogJob: Job? = null
    private var networkObserverJob: Job? = null
    private var guardianClearJob: Job? = null
    private var lastPersistedAtMs: Long = 0L
    private var liveBackupStage: Int = 0
    private val bufferStallTimestamps = ArrayDeque<Long>()
    private var initialLoadCompleted = false
    private var activeExtractorClient: String = PlaybackGuardian.CLIENT_NEWPIPE
    private var recoveryAttempts: Int = 0
    private val triedClients = HashSet<String>()
    private var currentPreferredAudioCode: String = "default"
    private var wasInterruptedByNetwork: Boolean = false
    private var activeIsHls: Boolean = false
    private var justRecoveredMessage: String? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                startProgressTicker()
            } else {
                progressTickerJob?.cancel()
                persistCurrentPosition()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val state = _uiState.value
            if (playbackState == Player.STATE_READY) {
                initialLoadCompleted = true
                stallWatchdogJob?.cancel()
                recoveryAttempts = 0
                val codecFam = playbackGuardian.codecFamily(state.selectedQuality, activeIsHls)
                playbackGuardian.recordSuccess(activeExtractorClient, codecFam)
                val recovered = justRecoveredMessage
                if (recovered != null) {
                    justRecoveredMessage = null
                    showTransientGuardianStatus(recovered)
                } else if (state.guardianStatus != null && !wasInterruptedByNetwork) {
                    _uiState.update { it.copy(guardianStatus = null) }
                }
            }
            val buffering = playbackState == Player.STATE_BUFFERING
            val duration = _controllerFlow.value?.duration?.takeIf { it > 0 }
                ?: state.durationMs
            _uiState.update { it.copy(isBuffering = buffering, durationMs = duration) }
            if (buffering && !state.isOffline && state.activeVideo != null) {
                startStallWatchdog()
                if (initialLoadCompleted) {
                    maybeAdaptiveStepDown()
                }
            } else {
                stallWatchdogJob?.cancel()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            stallWatchdogJob?.cancel()
            val state = _uiState.value
            val details = state.activeVideo
            if (!state.isOffline && details != null) {
                val codecFam = playbackGuardian.codecFamily(state.selectedQuality, activeIsHls)
                val isHttpOrExpired = error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
                val isDecoderError = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
                playbackGuardian.recordFailure(activeExtractorClient, codecFam, severe = isHttpOrExpired)

                if (!playbackGuardian.isNetworkAvailable) {
                    wasInterruptedByNetwork = true
                    _uiState.update {
                        it.copy(
                            isBuffering = false,
                            guardianStatus = "Connection lost • Waiting to reconnect...",
                            errorMessage = null
                        )
                    }
                    return
                }

                if (details.isLive && tryLiveStreamBackup(details, state)) {
                    return
                }
                if (triggerSmartRecovery(
                        details = details,
                        state = state,
                        isHttpOrExpiredError = isHttpOrExpired,
                        isDecoderError = isDecoderError,
                        fallbackError = error.localizedMessage ?: "Playback failed"
                    )
                ) {
                    return
                }
            }
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    guardianStatus = null,
                    errorMessage = error.localizedMessage ?: "Playback failed"
                )
            }
        }
    }

    init {
        connectController()
        observeNetworkChanges()
    }

    private fun observeNetworkChanges() {
        networkObserverJob?.cancel()
        networkObserverJob = scope.launch {
            playbackGuardian.networkState
                .map { it.isAvailable }
                .distinctUntilChanged()
                .collect { available ->
                    val state = _uiState.value
                    if (state.isOffline || !state.hasActiveSession) return@collect
                    val controller = _controllerFlow.value
                    if (!available) {
                        if (state.isPlaying || state.isBuffering || state.isLoadingStream) {
                            wasInterruptedByNetwork = true
                            controller?.pause()
                            _uiState.update {
                                it.copy(guardianStatus = "Connection lost • Waiting to reconnect...")
                            }
                        }
                    } else if (wasInterruptedByNetwork) {
                        wasInterruptedByNetwork = false
                        val resumePos = controller?.currentPosition ?: state.positionMs
                        val details = state.activeVideo
                        if (details != null && controller != null) {
                            justRecoveredMessage = "Reconnected • Resuming"
                            _uiState.update {
                                it.copy(
                                    guardianStatus = "Reconnected • Resuming...",
                                    errorMessage = null
                                )
                            }
                            if (controller.playbackState == Player.STATE_IDLE) {
                                val item = buildRemoteMediaItem(
                                    details = details,
                                    quality = state.selectedQuality,
                                    audio = state.selectedAudio,
                                    audioOnly = state.isAudioOnly
                                )
                                enqueueInController(item, resumePos)
                            } else {
                                controller.prepare()
                                controller.play()
                            }
                        }
                    }
                }
        }
    }

    private fun startStallWatchdog() {
        stallWatchdogJob?.cancel()
        val controller = _controllerFlow.value ?: return
        val startPos = controller.currentPosition
        stallWatchdogJob = scope.launch {
            delay(PlaybackGuardian.STALL_WATCHDOG_MS)
            val currentController = _controllerFlow.value ?: return@launch
            val state = _uiState.value
            val details = state.activeVideo ?: return@launch
            if (state.isOffline || state.isAudioOnly || !playbackGuardian.isNetworkAvailable) return@launch
            if (currentController.playbackState == Player.STATE_BUFFERING &&
                kotlin.math.abs(currentController.currentPosition - startPos) <= 250L
            ) {
                val codecFam = playbackGuardian.codecFamily(state.selectedQuality, activeIsHls)
                playbackGuardian.recordFailure(activeExtractorClient, codecFam, severe = false)
                triggerSmartRecovery(
                    details = details,
                    state = state,
                    isHttpOrExpiredError = false,
                    isDecoderError = false,
                    fallbackError = null
                )
            }
        }
    }

    private fun showTransientGuardianStatus(message: String) {
        guardianClearJob?.cancel()
        _uiState.update { it.copy(guardianStatus = message) }
        guardianClearJob = scope.launch {
            delay(2_200L)
            _uiState.update { current ->
                if (current.guardianStatus == message) current.copy(guardianStatus = null) else current
            }
        }
    }

    private fun triggerSmartRecovery(
        details: VideoDetails,
        state: PlayerUiState,
        isHttpOrExpiredError: Boolean,
        isDecoderError: Boolean,
        fallbackError: String?
    ): Boolean {
        val action = playbackGuardian.planRecovery(
            details = details,
            currentQuality = state.selectedQuality,
            triedClients = triedClients,
            attempts = recoveryAttempts,
            isHttpOrExpiredError = isHttpOrExpiredError,
            isDecoderError = isDecoderError
        )
        if (action == RecoveryAction.GIVE_UP) {
            if (fallbackError != null) {
                _uiState.update {
                    it.copy(
                        isBuffering = false,
                        guardianStatus = null,
                        errorMessage = fallbackError
                    )
                }
            }
            return false
        }

        recoveryAttempts++
        val resumePos = _controllerFlow.value?.currentPosition?.takeIf { it > 0L } ?: state.positionMs
        val audio = state.selectedAudio ?: details.audioStreams.firstOrNull()

        return when (action) {
            RecoveryAction.STEP_DOWN_QUALITY -> {
                val currentHeight = state.selectedQuality?.height ?: Int.MAX_VALUE
                val lower = details.videoStreams
                    .filter { it.height in 240 until currentHeight }
                    .maxByOrNull { it.height }
                    ?: return false
                initialLoadCompleted = false
                justRecoveredMessage = "Optimized to ${lower.qualityLabel}"
                val item = buildRemoteMediaItem(details, lower, audio, false)
                _uiState.update {
                    it.copy(
                        selectedQuality = lower,
                        isAutoQuality = true,
                        guardianStatus = "Smart AI • Lowering to ${lower.qualityLabel}...",
                        errorMessage = null
                    )
                }
                enqueueInController(item, resumePos)
                true
            }

            RecoveryAction.SWITCH_TO_H264 -> {
                val currentHeight = state.selectedQuality?.height ?: 720
                val h264 = details.videoStreams
                    .filter { it.codec.contains("avc", ignoreCase = true) && it.height in 240..maxOf(720, currentHeight) }
                    .maxByOrNull { it.height }
                    ?: return false
                initialLoadCompleted = false
                justRecoveredMessage = "Switched to H.264 (${h264.qualityLabel})"
                val item = buildRemoteMediaItem(details, h264, audio, false)
                _uiState.update {
                    it.copy(
                        selectedQuality = h264,
                        guardianStatus = "Smart AI • Switching to H.264...",
                        errorMessage = null
                    )
                }
                enqueueInController(item, resumePos)
                true
            }

            RecoveryAction.REEXTRACT_ANDROID_VR, RecoveryAction.REEXTRACT_IOS -> {
                val targetClient = if (action == RecoveryAction.REEXTRACT_ANDROID_VR) {
                    PlaybackGuardian.CLIENT_ANDROID_VR
                } else {
                    PlaybackGuardian.CLIENT_IOS
                }
                triedClients.add(targetClient)
                _uiState.update {
                    it.copy(
                        guardianStatus = "Smart AI • Reconnecting via $targetClient...",
                        errorMessage = null
                    )
                }
                streamLoadJob?.cancel()
                streamLoadJob = scope.launch {
                    runCatching {
                        repository.fetchVideoDetails(details.url, forceBackupClient = targetClient)
                    }.onSuccess { fresh ->
                        val merged = fresh.copy(
                            channelAvatarUrl = fresh.channelAvatarUrl.ifBlank { details.channelAvatarUrl },
                            relatedVideos = details.relatedVideos.ifEmpty { fresh.relatedVideos },
                            description = fresh.description.ifBlank { details.description },
                            subscriberCount = maxOf(fresh.subscriberCount, details.subscriberCount),
                            likeCount = maxOf(fresh.likeCount, details.likeCount),
                            uploadDate = fresh.uploadDate.ifBlank { details.uploadDate }
                        )
                        activeExtractorClient = merged.extractedClient
                        val nextQuality = pickDefaultQuality(merged.videoStreams, "Auto", activeExtractorClient)
                        val nextAudio = AudioTrackPreferences.pickPreferredTrack(
                            merged.audioStreams,
                            currentPreferredAudioCode
                        )
                        initialLoadCompleted = false
                        justRecoveredMessage = "Stream restored via $targetClient"
                        val item = buildRemoteMediaItem(
                            details = merged,
                            quality = nextQuality,
                            audio = nextAudio,
                            audioOnly = state.isAudioOnly
                        )
                        _uiState.update {
                            it.copy(
                                activeVideo = merged,
                                selectedQuality = nextQuality,
                                selectedAudio = nextAudio,
                                errorMessage = null
                            )
                        }
                        enqueueInController(item, resumePos)
                    }.onFailure { err ->
                        val curState = _uiState.value
                        val curDetails = curState.activeVideo ?: details
                        val continued = triggerSmartRecovery(
                            details = curDetails,
                            state = curState,
                            isHttpOrExpiredError = true,
                            isDecoderError = false,
                            fallbackError = err.localizedMessage ?: fallbackError ?: "Unable to recover playback"
                        )
                        if (!continued && fallbackError != null) {
                            _uiState.update {
                                it.copy(
                                    isBuffering = false,
                                    guardianStatus = null,
                                    errorMessage = err.localizedMessage ?: fallbackError
                                )
                            }
                        }
                    }
                }
                true
            }

            RecoveryAction.FALLBACK_PROGRESSIVE_OR_HLS -> {
                val useHls = !details.hlsUrl.isNullOrBlank() && !activeIsHls
                val progStream = details.videoStreams.firstOrNull { !it.isVideoOnly && it.url != state.selectedQuality?.url }
                if (!useHls && progStream == null) return false
                initialLoadCompleted = false
                justRecoveredMessage = "Backup stream active"
                val item = buildRemoteMediaItem(
                    details = details,
                    quality = if (useHls) state.selectedQuality else progStream,
                    audio = audio,
                    audioOnly = state.isAudioOnly,
                    forceHlsOverride = useHls
                )
                _uiState.update {
                    it.copy(
                        selectedQuality = if (useHls) it.selectedQuality else progStream,
                        guardianStatus = "Smart AI • Switching to backup stream...",
                        errorMessage = null
                    )
                }
                enqueueInController(item, resumePos)
                true
            }

            RecoveryAction.GIVE_UP -> false
        }
    }

    private fun connectController() {
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener({
            val controller = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller.addListener(playerListener)
            _controllerFlow.value = controller
            pendingMediaItem?.let { (item, startPos) ->
                pendingMediaItem = null
                startMediaItem(controller, item, startPos)
            }
        }, MoreExecutors.directExecutor())
    }

    fun playVideo(
        videoUrl: String,
        audioOnly: Boolean = _uiState.value.isAudioOnly,
        preferredQualityLabel: String = "Auto",
        preferredAudioCode: String = "default"
    ) {
        // Persist watch signal for the video being replaced before starting the next one
        persistCurrentPosition()
        streamLoadJob?.cancel()
        stallWatchdogJob?.cancel()
        guardianClearJob?.cancel()
        liveBackupStage = 0
        recoveryAttempts = 0
        triedClients.clear()
        wasInterruptedByNetwork = false
        justRecoveredMessage = null
        currentPreferredAudioCode = preferredAudioCode
        bufferStallTimestamps.clear()
        initialLoadCompleted = false
        val useAuto = preferredQualityLabel.equals("Auto", ignoreCase = true)
        _uiState.update {
            it.copy(
                isLoadingStream = true,
                isExpanded = true,
                isOffline = false,
                offlineDownload = null,
                guardianStatus = null,
                errorMessage = null
            )
        }

        streamLoadJob = scope.launch {
            runCatching {
                val rawDetails = repository.fetchVideoDetails(videoUrl)
                activeExtractorClient = rawDetails.extractedClient
                triedClients.add(activeExtractorClient)
                val details = rawDetails.copy(
                    relatedVideos = recommendationEngine.rankUpNextVideos(rawDetails, rawDetails.relatedVideos)
                )
                val history = watchHistoryDao.getByUrl(details.url)
                val resumeMs = history?.positionMs?.takeIf {
                    it > 3_000L && (details.durationSeconds <= 0L || it < details.durationSeconds * 1000L - 8_000L)
                } ?: 0L

                val defaultQuality = pickDefaultQuality(details.videoStreams, preferredQualityLabel, activeExtractorClient)
                val defaultAudio = AudioTrackPreferences.pickPreferredTrack(
                    details.audioStreams,
                    preferredAudioCode
                )

                watchHistoryDao.upsert(
                    WatchHistoryEntity(
                        videoUrl = details.url,
                        title = details.title,
                        channelName = details.channelName,
                        channelUrl = details.channelUrl,
                        channelAvatarUrl = details.channelAvatarUrl,
                        thumbnailUrl = details.thumbnailUrl,
                        durationSeconds = details.durationSeconds,
                        positionMs = resumeMs,
                        watchedAt = System.currentTimeMillis()
                    )
                )

                val mediaItem = buildRemoteMediaItem(
                    details = details,
                    quality = defaultQuality,
                    audio = defaultAudio,
                    audioOnly = audioOnly
                )

                _uiState.update {
                    it.copy(
                        activeVideo = details,
                        selectedQuality = defaultQuality,
                        isAutoQuality = useAuto,
                        selectedAudio = defaultAudio,
                        isAudioOnly = audioOnly,
                        isOffline = false,
                        isLoadingStream = false,
                        durationMs = details.durationSeconds * 1000L,
                        positionMs = resumeMs,
                        errorMessage = null
                    )
                }
                enqueueInController(mediaItem, resumeMs)
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isLoadingStream = false,
                        errorMessage = throwable.localizedMessage ?: "Unable to extract YouTube stream"
                    )
                }
            }
        }
    }

    fun playOffline(download: DownloadEntity) {
        streamLoadJob?.cancel()
        val videoUri = download.localVideoPath?.takeIf { File(it).exists() }?.let { Uri.fromFile(File(it)).toString() }
        val audioUri = download.localAudioPath?.takeIf { File(it).exists() }?.let { Uri.fromFile(File(it)).toString() }

        if (videoUri == null && audioUri == null) {
            _uiState.update { it.copy(errorMessage = "Downloaded media file no longer exists on storage") }
            return
        }

        val extras = Bundle().apply {
            putBoolean(StreamMediaSourceFactory.EXTRA_IS_LOCAL, true)
            putBoolean(StreamMediaSourceFactory.EXTRA_AUDIO_ONLY, download.isAudioOnly || videoUri == null)
            putString(StreamMediaSourceFactory.EXTRA_VIDEO_URL, videoUri)
            putString(StreamMediaSourceFactory.EXTRA_AUDIO_URL, audioUri)
        }

        val notificationArt = download.channelAvatarUrl.ifBlank { DEFAULT_CHANNEL_ART_URI }
        val metadata = MediaMetadata.Builder()
            .setTitle(download.title)
            .setDisplayTitle(download.title)
            .setArtist(download.channelName)
            .setSubtitle(download.channelName)
            .setArtworkUri(Uri.parse(notificationArt))
            .build()

        val primaryUri = videoUri ?: audioUri.orEmpty()
        val mediaItem = MediaItem.Builder()
            .setMediaId(download.videoUrl)
            .setUri(primaryUri)
            .setMediaMetadata(metadata)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setExtras(extras).build())
            .build()

        _uiState.update {
            it.copy(
                activeVideo = null,
                offlineDownload = download,
                selectedQuality = null,
                selectedAudio = null,
                isAudioOnly = download.isAudioOnly || videoUri == null,
                isOffline = true,
                isLoadingStream = false,
                isExpanded = true,
                durationMs = download.durationSeconds * 1000L,
                positionMs = 0L,
                errorMessage = null
            )
        }
        enqueueInController(mediaItem, 0L)
    }

    fun selectQuality(option: VideoStreamOption) {
        val details = _uiState.value.activeVideo ?: return
        val currentPos = _controllerFlow.value?.currentPosition ?: _uiState.value.positionMs
        val audio = _uiState.value.selectedAudio ?: details.audioStreams.firstOrNull()
        bufferStallTimestamps.clear()
        initialLoadCompleted = false
        val mediaItem = buildRemoteMediaItem(
            details = details,
            quality = option,
            audio = audio,
            audioOnly = false
        )
        _uiState.update {
            it.copy(
                selectedQuality = option,
                isAutoQuality = false,
                isAudioOnly = false,
                errorMessage = null
            )
        }
        enqueueInController(mediaItem, currentPos)
    }

    fun selectAutoQuality() {
        val details = _uiState.value.activeVideo ?: return
        val autoOption = pickDefaultQuality(details.videoStreams, "Auto", activeExtractorClient)
        val currentPos = _controllerFlow.value?.currentPosition ?: _uiState.value.positionMs
        val audio = _uiState.value.selectedAudio ?: details.audioStreams.firstOrNull()
        bufferStallTimestamps.clear()
        initialLoadCompleted = false
        val mediaItem = buildRemoteMediaItem(
            details = details,
            quality = autoOption,
            audio = audio,
            audioOnly = false
        )
        _uiState.update {
            it.copy(
                selectedQuality = autoOption,
                isAutoQuality = true,
                isAudioOnly = false,
                errorMessage = null
            )
        }
        enqueueInController(mediaItem, currentPos)
    }

    fun selectAudioTrack(option: AudioStreamOption) {
        val details = _uiState.value.activeVideo ?: return
        val currentPos = _controllerFlow.value?.currentPosition ?: _uiState.value.positionMs
        val currentQuality = _uiState.value.selectedQuality
        val isAudioOnly = _uiState.value.isAudioOnly
        val mediaItem = buildRemoteMediaItem(
            details = details,
            quality = currentQuality,
            audio = option,
            audioOnly = isAudioOnly
        )
        _uiState.update {
            it.copy(selectedAudio = option, errorMessage = null)
        }
        enqueueInController(mediaItem, currentPos)
    }

    fun applyPreferredAudioLanguage(preferredAudioCode: String) {
        val state = _uiState.value
        val details = state.activeVideo ?: return
        if (state.isOffline || details.audioStreams.isEmpty()) return
        val picked = AudioTrackPreferences.pickPreferredTrack(details.audioStreams, preferredAudioCode) ?: return
        if (picked.id != state.selectedAudio?.id) {
            selectAudioTrack(picked)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = (kotlin.math.round(speed * 10f) / 10f).coerceIn(0.1f, 10.0f)
        _controllerFlow.value?.setPlaybackSpeed(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
    }

    fun toggleAudioOnly() {
        val state = _uiState.value
        val nextAudioOnly = !state.isAudioOnly
        if (state.isOffline) {
            val download = state.offlineDownload ?: return
            val hasAudioTrack = !download.localAudioPath.isNullOrBlank()
            val hasVideoTrack = !download.localVideoPath.isNullOrBlank()
            if (nextAudioOnly && !hasAudioTrack) {
                // Progressive offline MP4 still plays smoothly in background without rendering frames.
                _uiState.update { it.copy(isAudioOnly = true) }
                return
            }
            if (!nextAudioOnly && !hasVideoTrack) return
            _uiState.update { it.copy(isAudioOnly = nextAudioOnly) }
            return
        }

        val details = state.activeVideo ?: return
        if (nextAudioOnly && details.audioStreams.isEmpty()) return
        val currentPos = _controllerFlow.value?.currentPosition ?: state.positionMs
        val mediaItem = buildRemoteMediaItem(
            details = details,
            quality = state.selectedQuality,
            audio = state.selectedAudio ?: details.audioStreams.firstOrNull(),
            audioOnly = nextAudioOnly
        )
        _uiState.update { it.copy(isAudioOnly = nextAudioOnly) }
        enqueueInController(mediaItem, currentPos)
    }

    fun togglePlayPause() {
        val controller = _controllerFlow.value ?: return
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    fun pauseIfPlaying() {
        val controller = _controllerFlow.value ?: return
        if (controller.isPlaying) controller.pause()
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        _controllerFlow.value?.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
    }

    fun skipBy(deltaMs: Long) {
        val controller = _controllerFlow.value ?: return
        val duration = controller.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        val target = (controller.currentPosition + deltaMs).coerceIn(0L, duration)
        seekTo(target)
    }

    fun setExpanded(expanded: Boolean) {
        _uiState.update { it.copy(isExpanded = expanded, isFullscreen = if (!expanded) false else it.isFullscreen) }
    }

    fun setFullscreen(fullscreen: Boolean) {
        _uiState.update { it.copy(isFullscreen = fullscreen) }
    }

    fun setPipMode(inPip: Boolean) {
        _uiState.update { it.copy(isInPipMode = inPip) }
    }

    fun stopAndClose() {
        streamLoadJob?.cancel()
        progressTickerJob?.cancel()
        stallWatchdogJob?.cancel()
        guardianClearJob?.cancel()
        wasInterruptedByNetwork = false
        persistCurrentPosition()
        _controllerFlow.value?.stop()
        _controllerFlow.value?.clearMediaItems()
        _uiState.value = PlayerUiState()
    }

    private fun tryLiveStreamBackup(details: VideoDetails, state: PlayerUiState): Boolean {
        if (liveBackupStage == 0) {
            liveBackupStage = 1
            val dashUrl = details.dashMpdUrl?.takeIf { it.isNotBlank() }
            if (dashUrl != null) {
                val item = buildRemoteMediaItem(
                    details = details,
                    quality = state.selectedQuality,
                    audio = state.selectedAudio,
                    audioOnly = state.isAudioOnly,
                    forceHlsOverride = false,
                    forceDashOverride = true
                )
                _uiState.update { it.copy(errorMessage = null) }
                enqueueInController(item, 0L)
                return true
            }
        }
        if (liveBackupStage <= 1) {
            liveBackupStage = 2
            val fallbackQuality = state.selectedQuality ?: details.videoStreams.firstOrNull()
            val fallbackAudio = state.selectedAudio ?: details.audioStreams.firstOrNull()
            if (fallbackQuality != null || fallbackAudio != null) {
                val item = buildRemoteMediaItem(
                    details = details,
                    quality = fallbackQuality,
                    audio = fallbackAudio,
                    audioOnly = state.isAudioOnly,
                    forceHlsOverride = false,
                    forceDashOverride = false
                )
                _uiState.update { it.copy(errorMessage = null) }
                enqueueInController(item, 0L)
                return true
            }
        }
        return false
    }

    private fun buildRemoteMediaItem(
        details: VideoDetails,
        quality: VideoStreamOption?,
        audio: AudioStreamOption?,
        audioOnly: Boolean,
        forceHlsOverride: Boolean? = null,
        forceDashOverride: Boolean = false
    ): MediaItem {
        val isDash = forceDashOverride && !details.dashMpdUrl.isNullOrBlank()
        val isHls = !isDash && (forceHlsOverride ?: (details.isLive && !details.hlsUrl.isNullOrBlank())) && !details.hlsUrl.isNullOrBlank()
        activeIsHls = isHls
        val videoUrl = when {
            isDash -> details.dashMpdUrl
            isHls -> details.hlsUrl
            else -> quality?.url
        }
        val audioUrl = if (!isDash && !isHls && (audioOnly || quality?.isVideoOnly == true)) audio?.url else null
        val primaryUrl = when {
            audioOnly && !audioUrl.isNullOrBlank() -> audioUrl
            !videoUrl.isNullOrBlank() -> videoUrl
            !audioUrl.isNullOrBlank() -> audioUrl
            else -> details.hlsUrl ?: details.dashMpdUrl.orEmpty()
        }

        val extras = Bundle().apply {
            putBoolean(StreamMediaSourceFactory.EXTRA_IS_LOCAL, false)
            putBoolean(StreamMediaSourceFactory.EXTRA_IS_HLS, isHls)
            putBoolean(StreamMediaSourceFactory.EXTRA_IS_DASH, isDash)
            putBoolean(StreamMediaSourceFactory.EXTRA_AUDIO_ONLY, audioOnly && !audioUrl.isNullOrBlank())
            putString(StreamMediaSourceFactory.EXTRA_VIDEO_URL, videoUrl)
            putString(StreamMediaSourceFactory.EXTRA_AUDIO_URL, audioUrl)
        }

        val notificationArt = details.channelAvatarUrl.ifBlank { DEFAULT_CHANNEL_ART_URI }
        val metadata = MediaMetadata.Builder()
            .setTitle(details.title)
            .setDisplayTitle(details.title)
            .setArtist(details.channelName)
            .setSubtitle(details.channelName)
            .setArtworkUri(Uri.parse(notificationArt))
            .build()

        return MediaItem.Builder()
            .setMediaId(details.url)
            .setUri(primaryUrl)
            .setMediaMetadata(metadata)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setExtras(extras).build())
            .build()
    }

    private fun estimateAutoMaxHeight(): Int = playbackGuardian.estimateAutoMaxHeight()

    private fun maybeAdaptiveStepDown() {
        val state = _uiState.value
        val details = state.activeVideo ?: return
        if (!state.isAutoQuality || state.isOffline || state.isAudioOnly || details.isLive) return
        val current = state.selectedQuality ?: return
        if (current.height <= 360) return

        val now = System.currentTimeMillis()
        bufferStallTimestamps.addLast(now)
        while (bufferStallTimestamps.isNotEmpty() && now - bufferStallTimestamps.first() > 12_000L) {
            bufferStallTimestamps.removeFirst()
        }
        if (bufferStallTimestamps.size < 2) return

        val nextLower = details.videoStreams
            .filter { it.height in 240 until current.height }
            .maxByOrNull { it.height }
            ?: return

        bufferStallTimestamps.clear()
        initialLoadCompleted = false
        val pos = _controllerFlow.value?.currentPosition ?: state.positionMs
        val audio = state.selectedAudio ?: details.audioStreams.firstOrNull()
        val mediaItem = buildRemoteMediaItem(
            details = details,
            quality = nextLower,
            audio = audio,
            audioOnly = false
        )
        _uiState.update { it.copy(selectedQuality = nextLower, isAutoQuality = true) }
        enqueueInController(mediaItem, pos)
    }

    private fun pickDefaultQuality(
        options: List<VideoStreamOption>,
        preferredLabel: String = "Auto",
        client: String = PlaybackGuardian.CLIENT_NEWPIPE
    ): VideoStreamOption? {
        if (options.isEmpty()) return null
        val targetHeight = when {
            preferredLabel.startsWith("2160") -> 2160
            preferredLabel.startsWith("1080") -> 1080
            preferredLabel.startsWith("720") -> 720
            preferredLabel.startsWith("480") -> 480
            preferredLabel.equals("Auto", ignoreCase = true) -> estimateAutoMaxHeight()
            else -> null
        }
        if (targetHeight != null) {
            if (preferredLabel.equals("Auto", ignoreCase = true)) {
                return playbackGuardian.chooseHealthiestQuality(client, options, targetHeight)
            }
            return options.filter { it.height in 1..targetHeight }.maxByOrNull { it.height }
                ?: options.minByOrNull { it.height }
                ?: options.first()
        }
        return options.firstOrNull { it.height in 720..1080 } ?: options.first()
    }

    private fun enqueueInController(item: MediaItem, startPositionMs: Long) {
        val controller = _controllerFlow.value
        if (controller == null) {
            pendingMediaItem = item to startPositionMs
            return
        }
        startMediaItem(controller, item, startPositionMs)
    }

    private fun startMediaItem(controller: MediaController, item: MediaItem, startPositionMs: Long) {
        controller.setMediaItem(item, startPositionMs)
        controller.setPlaybackSpeed(_uiState.value.playbackSpeed)
        controller.prepare()
        controller.play()
    }

    private fun startProgressTicker() {
        progressTickerJob?.cancel()
        progressTickerJob = scope.launch {
            while (isActive) {
                val controller = _controllerFlow.value
                if (controller != null) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0 } ?: _uiState.value.durationMs
                    _uiState.update { it.copy(positionMs = pos, durationMs = dur) }
                    val now = System.currentTimeMillis()
                    if (now - lastPersistedAtMs >= 5_000L) {
                        lastPersistedAtMs = now
                        persistCurrentPosition()
                    }
                }
                delay(500L)
            }
        }
    }

    private fun persistCurrentPosition() {
        val video = _uiState.value.activeVideo ?: return
        val pos = _controllerFlow.value?.currentPosition ?: _uiState.value.positionMs
        recommendationEngine.recordWatchSignal(
            videoUrl = video.url,
            title = video.title,
            channelUrl = video.channelUrl,
            channelName = video.channelName,
            positionMs = pos,
            durationSeconds = video.durationSeconds
        )
        scope.launch(Dispatchers.IO) {
            watchHistoryDao.updatePosition(video.url, pos)
        }
    }

    fun release() {
        progressTickerJob?.cancel()
        streamLoadJob?.cancel()
        stallWatchdogJob?.cancel()
        networkObserverJob?.cancel()
        guardianClearJob?.cancel()
        playbackGuardian.release()
        _controllerFlow.value?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
    }

    companion object {
        const val DEFAULT_CHANNEL_ART_URI = "glasstube://channel-emblem"
    }
}
