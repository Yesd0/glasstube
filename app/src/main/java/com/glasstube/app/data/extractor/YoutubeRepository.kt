package com.glasstube.app.data.extractor

import com.glasstube.app.data.local.SearchHistoryEntity
import com.glasstube.app.data.local.SubscriptionEntity
import com.glasstube.app.data.local.WatchHistoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.VideoStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Fetches YouTube feeds, search suggestions, personalized recommendations,
 * video streams, and channel data via NewPipeExtractor.
 */
class YoutubeRepository(
    val downloader: OkHttpDownloader = OkHttpDownloader()
) {
    private val initialized = AtomicBoolean(false)

    fun ensureInitialized() {
        if (initialized.compareAndSet(false, true)) {
            NewPipe.init(downloader, Localization("en", "US"), ContentCountry("US"))
        }
    }

    suspend fun fetchSearchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        ensureInitialized()
        runCatching {
            ServiceList.YouTube.suggestionExtractor.suggestionList(trimmed)
                .filter { it.isNotBlank() }
                .distinct()
                .take(10)
        }.getOrDefault(emptyList())
    }

    suspend fun fetchRecommendedHomeFeed(
        watchHistory: List<WatchHistoryEntity>,
        searchHistory: List<SearchHistoryEntity>,
        subscriptions: List<SubscriptionEntity>
    ): List<VideoItem> = coroutineScope {
        if (watchHistory.isEmpty() && searchHistory.isEmpty() && subscriptions.isEmpty()) {
            return@coroutineScope emptyList()
        }
        ensureInitialized()

        val watchedUrls = watchHistory.map { it.videoUrl }.toSet()
        val gate = Semaphore(permits = 4)
        val buckets = mutableListOf<kotlinx.coroutines.Deferred<List<VideoItem>>>()

        // 1. Related recommendations from the user's most recently watched videos
        watchHistory.take(2).forEach { entry ->
            buckets += async(Dispatchers.IO) {
                gate.withPermit {
                    runCatching {
                        val info = StreamInfo.getInfo(ServiceList.YouTube, entry.videoUrl)
                        mapInfoItems(info.relatedItems.orEmpty()).videos
                    }.getOrDefault(emptyList())
                }
            }
        }

        // 2. Results matching recent search interests
        searchHistory.take(2).forEach { queryEntry ->
            buckets += async(Dispatchers.IO) {
                gate.withPermit {
                    runCatching {
                        search(queryEntry.query, null).videos.take(8)
                    }.getOrDefault(emptyList())
                }
            }
        }

        // 3. Uploads from subscribed channels
        subscriptions.take(3).forEach { sub ->
            buckets += async(Dispatchers.IO) {
                gate.withPermit {
                    runCatching {
                        fetchChannelDetails(sub.channelUrl).videos.take(6)
                    }.getOrDefault(emptyList())
                }
            }
        }

        val resolvedBuckets = buckets.awaitAll().filter { it.isNotEmpty() }
        if (resolvedBuckets.isEmpty()) return@coroutineScope emptyList()

        // Interleave across buckets so recommendations reflect mixed interests rather than one topic.
        val interleaved = mutableListOf<VideoItem>()
        val maxLen = resolvedBuckets.maxOf { it.size }
        for (i in 0 until maxLen) {
            for (bucket in resolvedBuckets) {
                if (i < bucket.size) {
                    interleaved += bucket[i]
                }
            }
        }

        val unique = interleaved.distinctBy { it.url }
        val fresh = unique.filterNot { it.url in watchedUrls }
        if (fresh.isNotEmpty()) fresh else unique
    }

    suspend fun fetchTrending(page: Page? = null): FeedPage = withContext(Dispatchers.IO) {
        ensureInitialized()
        val service = ServiceList.YouTube
        try {
            val kioskList = service.kioskList
            val defaultExtractor = kioskList.defaultKioskExtractor
            if (page == null) {
                defaultExtractor.fetchPage()
                val info = KioskInfo.getInfo(defaultExtractor)
                val mapped = mapInfoItems(info.relatedItems)
                if (mapped.videos.isNotEmpty()) {
                    return@withContext mapped.copy(nextPage = info.nextPage)
                }
            } else {
                val more = KioskInfo.getMoreItems(service, defaultExtractor.url, page)
                val mapped = mapInfoItems(more.items)
                if (mapped.videos.isNotEmpty()) {
                    return@withContext mapped.copy(nextPage = more.nextPage)
                }
            }
        } catch (_: Exception) {
            // Fall through to curated trending search when YouTube alters kiosk endpoints.
        }

        val fallbackQuery = "trending music tech film highlight"
        val queryHandler = service.searchQHFactory.fromQuery(fallbackQuery, emptyList(), "")
        if (page == null) {
            val info = SearchInfo.getInfo(service, queryHandler)
            mapInfoItems(info.relatedItems).copy(nextPage = info.nextPage)
        } else {
            val more = SearchInfo.getMoreItems(service, queryHandler, page)
            mapInfoItems(more.items).copy(nextPage = more.nextPage)
        }
    }

    suspend fun fetchShortsFeed(
        page: Page? = null,
        subscriptions: List<SubscriptionEntity> = emptyList()
    ): FeedPage = withContext(Dispatchers.IO) {
        ensureInitialized()
        val service = ServiceList.YouTube
        val channelShorts = mutableListOf<VideoItem>()

        if (page == null && subscriptions.isNotEmpty()) {
            coroutineScope {
                val gate = Semaphore(permits = 2)
                subscriptions.take(3).map { sub ->
                    async(Dispatchers.IO) {
                        gate.withPermit {
                            runCatching {
                                val ch = ChannelInfo.getInfo(service, sub.channelUrl)
                                val shortsTab = ch.tabs.orEmpty().firstOrNull { tab ->
                                    tab.contentFilters.contains(ChannelTabs.SHORTS)
                                }
                                if (shortsTab != null) {
                                    val tabInfo = ChannelTabInfo.getInfo(service, shortsTab)
                                    mapInfoItems(tabInfo.relatedItems.orEmpty()).videos
                                        .map { it.copy(isShort = true) }
                                } else {
                                    emptyList()
                                }
                            }.getOrDefault(emptyList())
                        }
                    }
                }.awaitAll().flatten()
            }.let { channelShorts += it }
        }

        val queryHandler = service.searchQHFactory.fromQuery("#shorts", emptyList(), "")
        val searchPage = if (page == null) {
            val info = SearchInfo.getInfo(service, queryHandler)
            mapInfoItems(info.relatedItems).copy(nextPage = info.nextPage)
        } else {
            val more = SearchInfo.getMoreItems(service, queryHandler, page)
            mapInfoItems(more.items).copy(nextPage = more.nextPage)
        }

        val filteredSearch = searchPage.videos.filter {
            it.url.isNotBlank() && (it.isShort || it.durationSeconds in 1L..75L)
        }.ifEmpty {
            searchPage.videos.filter { it.url.isNotBlank() && !it.isLive }
        }.ifEmpty {
            if (page == null) {
                runCatching {
                    val altHandler = service.searchQHFactory.fromQuery("youtube shorts viral", emptyList(), "")
                    mapInfoItems(SearchInfo.getInfo(service, altHandler).relatedItems).videos
                        .filter { it.url.isNotBlank() && !it.isLive }
                }.getOrDefault(emptyList())
            } else emptyList()
        }

        val combined = (channelShorts + filteredSearch)
            .filter { it.url.isNotBlank() && !it.isLive }
            .distinctBy { it.url }
            .map { it.copy(isShort = true) }

        FeedPage(
            videos = combined,
            channels = emptyList(),
            nextPage = searchPage.nextPage
        )
    }

    suspend fun search(query: String, page: Page? = null): FeedPage = withContext(Dispatchers.IO) {
        ensureInitialized()
        val service = ServiceList.YouTube
        val queryHandler = service.searchQHFactory.fromQuery(query.trim(), emptyList(), "")
        if (page == null) {
            val info = SearchInfo.getInfo(service, queryHandler)
            mapInfoItems(info.relatedItems).copy(nextPage = info.nextPage)
        } else {
            val more = SearchInfo.getMoreItems(service, queryHandler, page)
            mapInfoItems(more.items).copy(nextPage = more.nextPage)
        }
    }

    suspend fun fetchVideoDetails(videoUrl: String): VideoDetails = withContext(Dispatchers.IO) {
        ensureInitialized()
        val normalizedUrl = normalizePlayableVideoUrl(videoUrl)
        val info = runCatching {
            StreamInfo.getInfo(ServiceList.YouTube, videoUrl)
        }.recoverCatching {
            StreamInfo.getInfo(ServiceList.YouTube, normalizedUrl)
        }.getOrElse {
            StreamInfo.getInfo(ServiceList.YouTube, normalizedUrl)
        }
        val isLive = info.streamType == StreamType.LIVE_STREAM ||
            info.streamType == StreamType.AUDIO_LIVE_STREAM

        val audioOptions = buildAudioOptions(info.audioStreams.orEmpty())
        val combinedVideoOptions = buildVideoOptions(
            progressive = info.videoStreams.orEmpty(),
            adaptive = info.videoOnlyStreams.orEmpty(),
            preferVideoOnly = audioOptions.size > 1
        )
        val related = mapInfoItems(info.relatedItems.orEmpty()).videos

        VideoDetails(
            url = info.url.ifBlank { videoUrl },
            title = info.name.orEmpty(),
            channelName = info.uploaderName.orEmpty(),
            channelUrl = info.uploaderUrl.orEmpty(),
            channelAvatarUrl = bestImageUrl(info.uploaderAvatars),
            subscriberCount = info.uploaderSubscriberCount,
            viewCount = info.viewCount,
            likeCount = info.likeCount,
            uploadDate = info.textualUploadDate.orEmpty(),
            description = info.description?.content.orEmpty(),
            thumbnailUrl = bestImageUrl(info.thumbnails),
            durationSeconds = info.duration,
            isLive = isLive,
            hlsUrl = info.hlsUrl?.takeIf { it.isNotBlank() },
            videoStreams = combinedVideoOptions,
            audioStreams = audioOptions,
            relatedVideos = related
        )
    }

    suspend fun fetchChannelDetails(channelUrl: String): ChannelDetails = withContext(Dispatchers.IO) {
        ensureInitialized()
        val service = ServiceList.YouTube
        val channelInfo = ChannelInfo.getInfo(service, channelUrl)
        val tabs: List<ListLinkHandler> = channelInfo.tabs ?: emptyList()
        val videosTab = tabs.firstOrNull { tab ->
            tab.contentFilters.contains(ChannelTabs.VIDEOS)
        } ?: tabs.firstOrNull()

        val shortsTab = tabs.firstOrNull { tab ->
            tab.contentFilters.contains(ChannelTabs.SHORTS)
        }

        val videos = if (videosTab != null) {
            runCatching {
                val tabInfo = ChannelTabInfo.getInfo(service, videosTab)
                mapInfoItems(tabInfo.relatedItems.orEmpty()).videos
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val shorts = if (shortsTab != null) {
            runCatching {
                val tabInfo = ChannelTabInfo.getInfo(service, shortsTab)
                mapInfoItems(tabInfo.relatedItems.orEmpty()).videos.map { it.copy(isShort = true) }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        ChannelDetails(
            name = channelInfo.name.orEmpty(),
            url = channelInfo.url.ifBlank { channelUrl },
            avatarUrl = bestImageUrl(channelInfo.avatars),
            bannerUrl = bestImageUrl(channelInfo.banners),
            subscriberCount = channelInfo.subscriberCount,
            description = channelInfo.description.orEmpty(),
            videos = videos,
            shorts = shorts
        )
    }

    suspend fun fetchSubscriptionsFeed(
        subscriptions: List<SubscriptionEntity>
    ): List<VideoItem> = coroutineScope {
        if (subscriptions.isEmpty()) return@coroutineScope emptyList()
        val gate = Semaphore(permits = 4)
        subscriptions.map { sub ->
            async(Dispatchers.IO) {
                gate.withPermit {
                    runCatching {
                        fetchChannelDetails(sub.channelUrl).videos.take(8)
                    }.getOrDefault(emptyList())
                }
            }
        }.awaitAll()
            .flatten()
            .distinctBy { it.url }
    }

    private fun buildVideoOptions(
        progressive: List<VideoStream>,
        adaptive: List<VideoStream>,
        preferVideoOnly: Boolean
    ): List<VideoStreamOption> {
        val all = (adaptive + progressive)
            .filter { it.isUrl && it.content.isNotBlank() }
            .map { stream ->
                val height = parseResolutionHeight(stream.resolution)
                val fps = stream.fps
                val label = buildQualityLabel(stream.resolution, fps)
                val rawFormat = stream.format?.name ?: "MP4"
                val codec = stream.codec.orEmpty()
                val readableCodec = CodecSupportHelper.readableCodec(codec, rawFormat)
                val mimeType = stream.format?.mimeType ?: "video/mp4"
                VideoStreamOption(
                    id = "${stream.itag}_${stream.isVideoOnly}_$label",
                    qualityLabel = label,
                    height = height,
                    fps = fps,
                    formatName = readableCodec,
                    codec = codec,
                    mimeType = mimeType,
                    url = stream.content,
                    isVideoOnly = stream.isVideoOnly,
                    bitrate = stream.bitrate
                )
            }

        // Prioritize hardware-accelerated codecs (H.264/VP9 over software AV1) so 4K plays smoothly.
        return all
            .sortedWith(
                compareByDescending<VideoStreamOption> { it.height }
                    .thenByDescending { it.fps }
                    .thenByDescending { CodecSupportHelper.codecPriority(it.codec) }
                    .thenBy { if (preferVideoOnly) !it.isVideoOnly else it.isVideoOnly }
                    .thenByDescending { it.bitrate }
            )
            .distinctBy { it.qualityLabel }
    }

    private fun buildAudioOptions(audioStreams: List<AudioStream>): List<AudioStreamOption> {
        return audioStreams
            .filter { it.isUrl && it.content.isNotBlank() }
            .map { stream ->
                val formatName = stream.format?.name ?: "M4A"
                val mimeType = stream.format?.mimeType ?: "audio/mp4"
                val trackType = stream.audioTrackType?.name
                AudioStreamOption(
                    id = "${stream.itag}_${stream.audioTrackId.orEmpty()}_${stream.averageBitrate}",
                    bitrateKbps = stream.averageBitrate.coerceAtLeast(0),
                    formatName = formatName,
                    mimeType = mimeType,
                    url = stream.content,
                    trackId = stream.audioTrackId,
                    trackName = stream.audioTrackName,
                    localeCode = stream.audioLocale?.toLanguageTag(),
                    trackType = trackType
                )
            }
            .sortedWith(
                compareBy<AudioStreamOption> {
                    when (it.trackType) {
                        "ORIGINAL" -> 0
                        null -> 1
                        "DUBBED" -> 2
                        else -> 3
                    }
                }
                    .thenByDescending { it.formatName.contains("M4A", ignoreCase = true) }
                    .thenByDescending { it.bitrateKbps }
            )
            .distinctBy { it.trackKey }
    }

    private fun mapInfoItems(items: List<InfoItem>): FeedPage {
        val videos = mutableListOf<VideoItem>()
        val channels = mutableListOf<ChannelSearchItem>()
        for (item in items) {
            when (item) {
                is StreamInfoItem -> {
                    val itemUrl = item.url.orEmpty()
                    val isShort = item.isShortFormContent || itemUrl.contains("/shorts/")
                    videos += VideoItem(
                        url = itemUrl,
                        title = item.name.orEmpty(),
                        channelName = item.uploaderName.orEmpty(),
                        channelUrl = item.uploaderUrl.orEmpty(),
                        thumbnailUrl = bestImageUrl(item.thumbnails),
                        channelAvatarUrl = bestImageUrl(item.uploaderAvatars),
                        durationSeconds = item.duration,
                        viewCount = item.viewCount,
                        uploadedText = item.textualUploadDate.orEmpty(),
                        isLive = item.streamType == StreamType.LIVE_STREAM ||
                            item.streamType == StreamType.AUDIO_LIVE_STREAM,
                        isShort = isShort
                    )
                }

                is ChannelInfoItem -> {
                    channels += ChannelSearchItem(
                        name = item.name.orEmpty(),
                        url = item.url.orEmpty(),
                        avatarUrl = bestImageUrl(item.thumbnails),
                        subscriberCount = item.subscriberCount,
                        description = item.description.orEmpty()
                    )
                }
            }
        }
        return FeedPage(
            videos = videos.distinctBy { it.url },
            channels = channels.distinctBy { it.url }
        )
    }

    private fun bestImageUrl(images: List<Image>?): String {
        if (images.isNullOrEmpty()) return ""
        return images.maxByOrNull { it.height }?.url ?: images.first().url.orEmpty()
    }

    private fun parseResolutionHeight(resolution: String?): Int {
        if (resolution.isNullOrBlank()) return 0
        val match = Regex("(\\d+)").find(resolution) ?: return 0
        return match.groupValues[1].toIntOrNull() ?: 0
    }

    private fun buildQualityLabel(resolution: String?, fps: Int): String {
        val base = resolution?.takeIf { it.isNotBlank() } ?: "Auto"
        return if (fps > 30 && !base.endsWith("60")) "$base$fps" else base
    }

    private fun normalizePlayableVideoUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if ("/shorts/" !in trimmed) return trimmed
        val id = trimmed.substringAfter("/shorts/").substringBefore("?").substringBefore("/")
        return if (id.isNotBlank()) "https://www.youtube.com/watch?v=$id" else trimmed
    }
}
