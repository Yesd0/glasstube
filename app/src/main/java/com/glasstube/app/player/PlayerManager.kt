package com.glasstube.app.player

import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
    private val watchHistoryDao: WatchHistoryDao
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
    private var lastPersistedAtMs: Long = 0L
    private var liveBackupStage: Int = 0
    private val bufferStallTimestamps = ArrayDeque<Long>()
    private var initialLoadCompleted = false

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
            if (playbackState == Player.STATE_READY) {
                initialLoadCompleted = true
            }
            val buffering = playbackState == Player.STATE_BUFFERING
            val duration = _controllerFlow.value?.duration?.takeIf { it > 0 }
                ?: _uiState.value.durationMs
            _uiState.update { it.copy(isBuffering = buffering, durationMs = duration) }
            if (buffering && initialLoadCompleted) {
                maybeAdaptiveStepDown()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val state = _uiState.value
            val details = state.activeVideo
            if (!state.isOffline && details != null && details.isLive && tryLiveStreamBackup(details, state)) {
                return
            }
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = error.localizedMessage ?: "Playback failed"
                )
            }
        }
    }

    init {
        connectController()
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
        streamLoadJob?.cancel()
        liveBackupStage = 0
        bufferStallTimestamps.clear()
        initialLoadCompleted = false
        val useAuto = preferredQualityLabel.equals("Auto", ignoreCase = true)
        _uiState.update {
            it.copy(
                isLoadingStream = true,
                isExpanded = true,
                isOffline = false,
                offlineDownload = null,
                errorMessage = null
            )
        }

        streamLoadJob = scope.launch {
            runCatching {
                val details = repository.fetchVideoDetails(videoUrl)
                val history = watchHistoryDao.getByUrl(details.url)
                val resumeMs = history?.positionMs?.takeIf {
                    it > 3_000L && (details.durationSeconds <= 0L || it < details.durationSeconds * 1000L - 8_000L)
                } ?: 0L

                val defaultQuality = pickDefaultQuality(details.videoStreams, preferredQualityLabel)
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
        val autoOption = pickDefaultQuality(details.videoStreams, "Auto")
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

    private fun estimateAutoMaxHeight(): Int {
        val cm = appContext.getSystemService(ConnectivityManager::class.java)
        val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val downKbps = caps?.linkDownstreamBandwidthKbps ?: 0
        val isWifiOrEth = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        val isUnmetered = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true

        return if (isWifiOrEth || isUnmetered) {
            when {
                downKbps >= 22_000 -> 1080
                downKbps >= 6_500 -> 720
                downKbps > 0 -> 480
                else -> 1080
            }
        } else {
            when {
                downKbps >= 16_000 -> 720
                downKbps >= 4_000 -> 480
                downKbps > 0 -> 360
                else -> 480
            }
        }
    }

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
        preferredLabel: String = "Auto"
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
        scope.launch(Dispatchers.IO) {
            watchHistoryDao.updatePosition(video.url, pos)
        }
    }

    fun release() {
        progressTickerJob?.cancel()
        streamLoadJob?.cancel()
        _controllerFlow.value?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
    }

    companion object {
        const val DEFAULT_CHANNEL_ART_URI = "glasstube://channel-emblem"
    }
}
