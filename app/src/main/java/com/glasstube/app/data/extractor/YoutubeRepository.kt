package com.glasstube.app.data.extractor

import com.glasstube.app.data.local.SearchHistoryEntity
import com.glasstube.app.data.local.SubscriptionEntity
import com.glasstube.app.data.local.WatchHistoryEntity
import com.glasstube.app.shorts.ShortItem
import com.glasstube.app.shorts.ShortsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.comments.CommentsInfo
import org.schabi.newpipe.extractor.comments.CommentsInfoItem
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
    @Volatile
    private var currentRegionCode: String = "US"

    fun ensureInitialized() {
        if (initialized.compareAndSet(false, true)) {
            NewPipe.init(downloader, Localization("en", currentRegionCode), ContentCountry(currentRegionCode))
        }
    }

    fun setContentRegion(regionCode: String) {
        val clean = regionCode.trim().uppercase().ifBlank { "US" }
        currentRegionCode = clean
        ensureInitialized()
        NewPipe.setPreferredContentCountry(ContentCountry(clean))
        NewPipe.setPreferredLocalization(Localization("en", clean))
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

        // 1. Related recommendations from randomized recent watch history
        watchHistory.take(8).shuffled().take(2).forEach { entry ->
            buckets += async(Dispatchers.IO) {
                gate.withPermit {
                    runCatching {
                        val info = StreamInfo.getInfo(ServiceList.YouTube, entry.videoUrl)
                        mapInfoItems(info.relatedItems.orEmpty()).videos.shuffled().take(6)
                    }.getOrDefault(emptyList())
                }
            }
        }

        // 2. Results matching randomized recent searches
        searchHistory.take(8).shuffled().take(2).forEach { queryEntry ->
            buckets += async(Dispatchers.IO) {
                gate.withPermit {
                    runCatching {
                        search(queryEntry.query, null).videos.shuffled().take(6)
                    }.getOrDefault(emptyList())
                }
            }
        }

        // 3. Uploads from a random subset of subscribed channels
        subscriptions.shuffled().take(2).forEach { sub ->
            buckets += async(Dispatchers.IO) {
                gate.withPermit {
                    runCatching {
                        fetchChannelDetails(sub.channelUrl).videos.shuffled().take(4)
                    }.getOrDefault(emptyList())
                }
            }
        }

        // 4. Random discovery topics + trending so Home always stays fresh and varied
        val discoveryTopics = listOf(
            "science documentary space physics",
            "live music session acoustic",
            "cinematic film photography essay",
            "technology engineering teardown",
            "nature wildlife 4k earth",
            "world travel architecture",
            "indie game development showcase",
            "motorsport automotive documentary"
        ).shuffled().take(2)

        discoveryTopics.forEach { topic ->
            buckets += async(Dispatchers.IO) {
                gate.withPermit {
                    runCatching {
                        search(topic, null).videos.shuffled().take(6)
                    }.getOrDefault(emptyList())
                }
            }
        }

        buckets += async(Dispatchers.IO) {
            gate.withPermit {
                runCatching {
                    fetchTrending(null).videos.shuffled().take(10)
                }.getOrDefault(emptyList())
            }
        }

        val resolvedBuckets = buckets.awaitAll()
            .filter { it.isNotEmpty() }
            .shuffled()
        if (resolvedBuckets.isEmpty()) return@coroutineScope emptyList()

        // Interleave across shuffled buckets first, then spread strictly so the same channel never repeats back-to-back.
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
        diversifyByChannel(if (fresh.isNotEmpty()) fresh else unique)
    }

    private fun diversifyByChannel(items: List<VideoItem>): List<VideoItem> {
        if (items.size <= 1) return items
        val remaining = items.toMutableList()
        val result = mutableListOf<VideoItem>()
        val channelCounts = HashMap<String, Int>()
        val recentChannels = ArrayDeque<String>(3)

        while (remaining.isNotEmpty() && result.size < 40) {
            val pickedIndex = remaining.indexOfFirst { item ->
                val key = channelIdentity(item)
                val count = channelCounts[key] ?: 0
                count < 2 && key !in recentChannels
            }.let { strictIdx ->
                if (strictIdx >= 0) strictIdx
                else remaining.indexOfFirst { item ->
                    val key = channelIdentity(item)
                    (channelCounts[key] ?: 0) < 2 && key != recentChannels.lastOrNull()
                }
            }

            if (pickedIndex < 0) break

            val chosen = remaining.removeAt(pickedIndex)
            val key = channelIdentity(chosen)
            result += chosen
            channelCounts[key] = (channelCounts[key] ?: 0) + 1
            if (recentChannels.size >= 3) {
                recentChannels.removeFirst()
            }
            recentChannels.addLast(key)
        }
        return result
    }

    private fun channelIdentity(item: VideoItem): String {
        val raw = item.channelUrl.ifBlank { item.channelName }.trim().lowercase()
        return raw.ifBlank { item.url }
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

    suspend fun fetchLiveStreamsFeed(
        page: Page? = null,
        subscriptions: List<SubscriptionEntity> = emptyList()
    ): FeedPage = withContext(Dispatchers.IO) {
        ensureInitialized()
        val service = ServiceList.YouTube
        val subscribedLive = mutableListOf<VideoItem>()

        if (page == null && subscriptions.isNotEmpty()) {
            coroutineScope {
                val gate = Semaphore(permits = 2)
                subscriptions.take(4).map { sub ->
                    async(Dispatchers.IO) {
                        gate.withPermit {
                            runCatching {
                                fetchChannelDetails(sub.channelUrl).liveStreams
                            }.getOrDefault(emptyList())
                        }
                    }
                }.awaitAll().flatten()
            }.let { subscribedLive += it }
        }

        val queryHandler = service.searchQHFactory.fromQuery("live stream", emptyList(), "")
        val searchPage = if (page == null) {
            val info = SearchInfo.getInfo(service, queryHandler)
            mapInfoItems(info.relatedItems).copy(nextPage = info.nextPage)
        } else {
            val more = SearchInfo.getMoreItems(service, queryHandler, page)
            mapInfoItems(more.items).copy(nextPage = more.nextPage)
        }

        val liveOnly = searchPage.videos.filter { it.isLive }.toMutableList()
        if (page == null && liveOnly.size < 4) {
            val extraQueries = listOf("lofi live", "news live tv 24/7")
            extraQueries.forEach { q ->
                runCatching {
                    val h = service.searchQHFactory.fromQuery(q, emptyList(), "")
                    mapInfoItems(SearchInfo.getInfo(service, h).relatedItems).videos.filter { it.isLive }
                }.getOrDefault(emptyList()).let { liveOnly += it }
            }
        }

        val combined = (subscribedLive + liveOnly).ifEmpty { searchPage.videos }
            .distinctBy { it.url }

        FeedPage(
            videos = combined,
            channels = emptyList(),
            nextPage = searchPage.nextPage
        )
    }

    suspend fun search(
        query: String,
        page: Page? = null,
        typeFilter: SearchTypeFilter = SearchTypeFilter.ALL
    ): FeedPage = withContext(Dispatchers.IO) {
        ensureInitialized()
        val service = ServiceList.YouTube
        val trimmed = query.trim()
        val effectiveQuery = when (typeFilter) {
            SearchTypeFilter.LIVE -> if (trimmed.contains("live", ignoreCase = true)) trimmed else "$trimmed live"
            SearchTypeFilter.SHORTS -> if (trimmed.contains("short", ignoreCase = true)) trimmed else "$trimmed #shorts"
            else -> trimmed
        }
        val contentFilters = listOfNotNull(typeFilter.contentFilter)
        val queryHandler = service.searchQHFactory.fromQuery(effectiveQuery, contentFilters, "")
        if (page == null) {
            val info = SearchInfo.getInfo(service, queryHandler)
            mapInfoItems(info.relatedItems).copy(nextPage = info.nextPage)
        } else {
            val more = SearchInfo.getMoreItems(service, queryHandler, page)
            mapInfoItems(more.items).copy(nextPage = more.nextPage)
        }
    }

    suspend fun fetchVideoDetails(
        videoUrl: String,
        forceBackupClient: String? = null
    ): VideoDetails = withContext(Dispatchers.IO) {
        ensureInitialized()
        val normalizedUrl = normalizePlayableVideoUrl(videoUrl)
        val videoId = ShortsRepository.extractVideoId(normalizedUrl)
            ?: ShortsRepository.extractVideoId(videoUrl)

        if (forceBackupClient != null && !videoId.isNullOrBlank()) {
            val backup = fetchVideoDetailsViaInnertube(videoId, normalizedUrl, forceBackupClient)
            if (backup != null) return@withContext backup
        }

        val newPipeDetails = runCatching {
            val info = runCatching {
                StreamInfo.getInfo(ServiceList.YouTube, videoUrl)
            }.recoverCatching {
                StreamInfo.getInfo(ServiceList.YouTube, normalizedUrl)
            }.getOrThrow()

            val isLive = info.streamType == StreamType.LIVE_STREAM ||
                info.streamType == StreamType.AUDIO_LIVE_STREAM

            val audioOptions = buildAudioOptions(info.audioStreams.orEmpty())
            val combinedVideoOptions = buildVideoOptions(
                progressive = info.videoStreams.orEmpty(),
                adaptive = info.videoOnlyStreams.orEmpty(),
                preferVideoOnly = audioOptions.size > 1
            )
            val related = mapInfoItems(info.relatedItems.orEmpty()).videos

            val resolvedChannelAvatar = bestImageUrl(info.uploaderAvatars)
            ChannelAvatarCache.put(info.uploaderUrl.orEmpty(), resolvedChannelAvatar)

            VideoDetails(
                url = info.url.ifBlank { normalizedUrl },
                title = info.name.orEmpty(),
                channelName = info.uploaderName.orEmpty(),
                channelUrl = info.uploaderUrl.orEmpty(),
                channelAvatarUrl = resolvedChannelAvatar,
                subscriberCount = info.uploaderSubscriberCount,
                viewCount = info.viewCount,
                likeCount = info.likeCount,
                uploadDate = info.textualUploadDate.orEmpty(),
                description = info.description?.content.orEmpty(),
                thumbnailUrl = bestImageUrl(info.thumbnails),
                durationSeconds = info.duration,
                isLive = isLive,
                hlsUrl = info.hlsUrl?.takeIf { it.isNotBlank() },
                dashMpdUrl = info.dashMpdUrl?.takeIf { it.isNotBlank() },
                videoStreams = combinedVideoOptions,
                audioStreams = audioOptions,
                relatedVideos = related,
                extractedClient = "NEWPIPE"
            )
        }.getOrNull()

        val hasPlayable = newPipeDetails != null && (
            newPipeDetails.videoStreams.isNotEmpty() ||
                newPipeDetails.audioStreams.isNotEmpty() ||
                !newPipeDetails.hlsUrl.isNullOrBlank() ||
                !newPipeDetails.dashMpdUrl.isNullOrBlank()
            )
        if (hasPlayable) return@withContext newPipeDetails!!

        // Multi-client self-healing fallback: ANDROID_VR → IOS
        if (!videoId.isNullOrBlank()) {
            val vrDetails = runCatching {
                fetchVideoDetailsViaInnertube(videoId, normalizedUrl, "ANDROID_VR")
            }.getOrNull()
            if (vrDetails != null) {
                return@withContext if (newPipeDetails != null) {
                    vrDetails.copy(
                        channelAvatarUrl = vrDetails.channelAvatarUrl.ifBlank { newPipeDetails.channelAvatarUrl },
                        relatedVideos = newPipeDetails.relatedVideos.ifEmpty { vrDetails.relatedVideos },
                        description = vrDetails.description.ifBlank { newPipeDetails.description },
                        subscriberCount = maxOf(vrDetails.subscriberCount, newPipeDetails.subscriberCount),
                        likeCount = maxOf(vrDetails.likeCount, newPipeDetails.likeCount)
                    )
                } else {
                    vrDetails
                }
            }
            val iosDetails = runCatching {
                fetchVideoDetailsViaInnertube(videoId, normalizedUrl, "IOS")
            }.getOrNull()
            if (iosDetails != null) {
                return@withContext if (newPipeDetails != null) {
                    iosDetails.copy(
                        channelAvatarUrl = iosDetails.channelAvatarUrl.ifBlank { newPipeDetails.channelAvatarUrl },
                        relatedVideos = newPipeDetails.relatedVideos.ifEmpty { iosDetails.relatedVideos },
                        description = iosDetails.description.ifBlank { newPipeDetails.description },
                        subscriberCount = maxOf(iosDetails.subscriberCount, newPipeDetails.subscriberCount),
                        likeCount = maxOf(iosDetails.likeCount, newPipeDetails.likeCount)
                    )
                } else {
                    iosDetails
                }
            }
        }

        newPipeDetails ?: error("Unable to extract playable YouTube stream from all clients")
    }

    private fun fetchVideoDetailsViaInnertube(
        videoId: String,
        watchUrl: String,
        clientName: String
    ): VideoDetails? {
        val isIos = clientName.equals("IOS", ignoreCase = true)
        val ua = if (isIos) {
            "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X)"
        } else {
            "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        }
        val clientObj = JSONObject()
            .put("clientName", if (isIos) "IOS" else "ANDROID_VR")
            .put("clientVersion", if (isIos) "19.29.1" else "1.60.19")
            .put("hl", "en")
            .put("gl", currentRegionCode)
        if (isIos) {
            clientObj.put("deviceMake", "Apple")
                .put("deviceModel", "iPhone16,2")
                .put("osName", "iPhone")
                .put("osVersion", "17.5.1.21F90")
        } else {
            clientObj.put("androidSdkVersion", 32)
        }
        val body = JSONObject()
            .put("videoId", videoId)
            .put("contentCheckOk", true)
            .put("racyCheckOk", true)
            .put("context", JSONObject().put("client", clientObj))

        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", ua)
            .header("Content-Type", "application/json")
            .header("X-YouTube-Client-Name", if (isIos) "5" else "28")
            .header("X-YouTube-Client-Version", if (isIos) "19.29.1" else "1.60.19")
            .build()

        val json = HttpClientProvider.sharedClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val text = resp.body?.string().orEmpty()
            if (text.isBlank()) null else JSONObject(text)
        } ?: return null

        val streamingData = json.optJSONObject("streamingData") ?: return null
        val videoRaw = mutableListOf<VideoStreamOption>()
        val audioRaw = mutableListOf<AudioStreamOption>()

        fun parseFmt(f: JSONObject, isVideoOnly: Boolean) {
            val url = f.optString("url")
            if (url.isBlank()) return
            val itag = f.optInt("itag", 0)
            val mime = f.optString("mimeType")
            val codecs = Regex("""codecs="([^"]+)"""").find(mime)?.groupValues?.getOrNull(1).orEmpty()
            val cleanMime = mime.substringBefore(';').trim()
            val bitrate = f.optInt("bitrate", 0)
            if (cleanMime.startsWith("video/")) {
                if (codecs.contains("av01", ignoreCase = true) || mime.contains("av01", ignoreCase = true)) {
                    return
                }
                val h = f.optInt("height", 0)
                val fps = f.optInt("fps", 30)
                val label = f.optString("qualityLabel").ifBlank { if (h > 0) "${h}p" else "Auto" }
                val rawFormat = if (cleanMime.contains("webm")) "WebM" else "MP4"
                videoRaw += VideoStreamOption(
                    id = "${itag}_${isVideoOnly}_$label",
                    qualityLabel = label,
                    height = h,
                    fps = fps,
                    formatName = CodecSupportHelper.readableCodec(codecs, rawFormat),
                    codec = codecs,
                    mimeType = cleanMime.ifBlank { "video/mp4" },
                    url = url,
                    isVideoOnly = isVideoOnly,
                    bitrate = bitrate
                )
            } else if (cleanMime.startsWith("audio/")) {
                val trackObj = f.optJSONObject("audioTrack")
                val trackName = trackObj?.optString("displayName")?.takeIf { it.isNotBlank() }
                val trackId = trackObj?.optString("id")?.takeIf { it.isNotBlank() }
                val isDefault = trackObj?.optBoolean("audioIsDefault") == true
                val locale = trackId?.substringBefore('.')?.takeIf { it.length in 2..8 }
                val trackType = when {
                    isDefault || trackName?.contains("original", ignoreCase = true) == true -> "ORIGINAL"
                    trackName != null -> "DUBBED"
                    else -> null
                }
                val formatName = if (cleanMime.contains("webm")) "Opus" else "M4A"
                audioRaw += AudioStreamOption(
                    id = "${itag}_${trackId.orEmpty()}_$bitrate",
                    bitrateKbps = (bitrate / 1000).coerceAtLeast(0),
                    formatName = formatName,
                    mimeType = cleanMime.ifBlank { "audio/mp4" },
                    url = url,
                    trackId = trackId,
                    trackName = trackName,
                    localeCode = locale,
                    trackType = trackType
                )
            }
        }

        streamingData.optJSONArray("formats")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { parseFmt(it, false) }
        }
        streamingData.optJSONArray("adaptiveFormats")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { parseFmt(it, true) }
        }

        val hlsUrl = streamingData.optString("hlsManifestUrl").takeIf { it.isNotBlank() }
        val dashUrl = streamingData.optString("dashManifestUrl").takeIf { it.isNotBlank() }
        if (videoRaw.isEmpty() && audioRaw.isEmpty() && hlsUrl == null && dashUrl == null) {
            return null
        }

        val sortedAudio = audioRaw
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

        val preferVideoOnly = sortedAudio.size > 1
        val sortedVideo = videoRaw
            .sortedWith(
                compareByDescending<VideoStreamOption> { it.height }
                    .thenByDescending { it.fps }
                    .thenByDescending { CodecSupportHelper.codecPriority(it.codec) }
                    .thenBy { if (preferVideoOnly) !it.isVideoOnly else it.isVideoOnly }
                    .thenByDescending { it.bitrate }
            )
            .distinctBy { it.qualityLabel }

        val details = json.optJSONObject("videoDetails")
        val channelId = details?.optString("channelId").orEmpty()
        val channelUrl = if (channelId.isNotBlank()) "https://www.youtube.com/channel/$channelId" else ""
        val thumbArr = details?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val thumb = (0 until (thumbArr?.length() ?: 0))
            .mapNotNull { thumbArr?.optJSONObject(it)?.optString("url") }
            .lastOrNull()
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        val avatar = if (channelUrl.isNotBlank()) ChannelAvatarCache.get(channelUrl) else ""

        return VideoDetails(
            url = watchUrl,
            title = details?.optString("title").orEmpty(),
            channelName = details?.optString("author").orEmpty(),
            channelUrl = channelUrl,
            channelAvatarUrl = avatar,
            subscriberCount = -1L,
            viewCount = details?.optString("viewCount")?.toLongOrNull() ?: -1L,
            likeCount = -1L,
            uploadDate = "",
            description = details?.optString("shortDescription").orEmpty(),
            thumbnailUrl = thumb,
            durationSeconds = details?.optString("lengthSeconds")?.toLongOrNull() ?: 0L,
            isLive = details?.optBoolean("isLiveContent") == true &&
                (details.optString("lengthSeconds").toLongOrNull() ?: 0L) == 0L,
            hlsUrl = hlsUrl,
            dashMpdUrl = dashUrl,
            videoStreams = sortedVideo,
            audioStreams = sortedAudio,
            relatedVideos = emptyList(),
            extractedClient = if (isIos) "IOS" else "ANDROID_VR"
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

        val liveTab = tabs.firstOrNull { tab ->
            tab.contentFilters.contains(ChannelTabs.LIVESTREAMS)
        }

        val shortsTab = tabs.firstOrNull { tab ->
            tab.contentFilters.contains(ChannelTabs.SHORTS)
        }

        val channelAvatar = bestImageUrl(channelInfo.avatars)
        val resolvedChannelUrl = channelInfo.url.ifBlank { channelUrl }
        val resolvedChannelName = channelInfo.name.orEmpty()
        ChannelAvatarCache.put(resolvedChannelUrl, channelAvatar)

        var videosNextPage: Page? = null
        val videos = if (videosTab != null) {
            runCatching {
                val tabInfo = ChannelTabInfo.getInfo(service, videosTab)
                var pageVideos = mapInfoItems(tabInfo.relatedItems.orEmpty()).videos
                    .map { if (it.channelAvatarUrl.isBlank()) it.copy(channelAvatarUrl = channelAvatar) else it }
                var nextP = tabInfo.nextPage
                if (nextP != null) {
                    val more = runCatching { ChannelTabInfo.getMoreItems(service, videosTab, nextP) }.getOrNull()
                    if (more != null) {
                        val extra = mapInfoItems(more.items.orEmpty()).videos
                            .map { if (it.channelAvatarUrl.isBlank()) it.copy(channelAvatarUrl = channelAvatar) else it }
                        pageVideos = (pageVideos + extra).distinctBy { it.url }
                        nextP = more.nextPage
                    }
                }
                videosNextPage = nextP
                pageVideos
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        var liveNextPage: Page? = null
        val liveItems = if (liveTab != null) {
            runCatching {
                val tabInfo = ChannelTabInfo.getInfo(service, liveTab)
                liveNextPage = tabInfo.nextPage
                mapInfoItems(tabInfo.relatedItems.orEmpty()).videos
                    .map { if (it.channelAvatarUrl.isBlank()) it.copy(channelAvatarUrl = channelAvatar) else it }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val liveNow = liveItems.filter { it.isLive }
        val pastLive = liveItems.filter { !it.isLive }

        val channelShorts = if (shortsTab != null) {
            runCatching {
                val tabInfo = ChannelTabInfo.getInfo(service, shortsTab)
                tabInfo.relatedItems.orEmpty()
                    .filterIsInstance<StreamInfoItem>()
                    .mapNotNull { item ->
                        val vid = ShortsRepository.extractVideoId(item.url.orEmpty()) ?: return@mapNotNull null
                        ShortItem(
                            videoId = vid,
                            watchUrl = "https://www.youtube.com/watch?v=$vid",
                            shortsUrl = "https://www.youtube.com/shorts/$vid",
                            title = item.name.orEmpty().ifBlank { "Short" },
                            channelName = item.uploaderName.orEmpty().ifBlank { resolvedChannelName },
                            channelUrl = item.uploaderUrl.orEmpty().ifBlank { resolvedChannelUrl },
                            channelAvatarUrl = bestImageUrl(item.uploaderAvatars).ifBlank { channelAvatar },
                            thumbnailUrl = bestImageUrl(item.thumbnails).ifBlank { "https://i.ytimg.com/vi/$vid/hqdefault.jpg" }
                        )
                    }
                    .distinctBy { it.videoId }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        ChannelDetails(
            name = resolvedChannelName,
            url = resolvedChannelUrl,
            avatarUrl = channelAvatar,
            bannerUrl = bestImageUrl(channelInfo.banners),
            subscriberCount = channelInfo.subscriberCount,
            description = channelInfo.description.orEmpty(),
            videos = videos,
            shorts = channelShorts,
            liveStreams = liveNow,
            pastLiveStreams = pastLive,
            videosTabHandler = videosTab,
            videosNextPage = videosNextPage,
            liveTabHandler = liveTab,
            liveNextPage = liveNextPage
        )
    }

    suspend fun fetchMoreChannelVideos(
        tabHandler: ListLinkHandler,
        page: Page,
        fallbackAvatarUrl: String
    ): Pair<List<VideoItem>, Page?> = withContext(Dispatchers.IO) {
        ensureInitialized()
        val service = ServiceList.YouTube
        val more = ChannelTabInfo.getMoreItems(service, tabHandler, page)
        val items = mapInfoItems(more.items.orEmpty()).videos
            .map { if (it.channelAvatarUrl.isBlank()) it.copy(channelAvatarUrl = fallbackAvatarUrl) else it }
        items to more.nextPage
    }

    suspend fun fetchVideoComments(videoUrl: String): List<VideoCommentItem> =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            runCatching {
                val info = CommentsInfo.getInfo(ServiceList.YouTube, videoUrl)
                info.relatedItems.orEmpty()
                    .filterIsInstance<CommentsInfoItem>()
                    .take(40)
                    .map { item ->
                        VideoCommentItem(
                            id = item.commentId.orEmpty().ifBlank { "${item.uploaderName}_${item.commentText?.content.hashCode()}" },
                            authorName = item.uploaderName.orEmpty().ifBlank { "User" },
                            authorAvatarUrl = bestImageUrl(item.uploaderAvatars),
                            text = item.commentText?.content.orEmpty(),
                            publishedText = item.textualUploadDate.orEmpty(),
                            likeCount = item.likeCount
                        )
                    }
                    .filter { it.text.isNotBlank() }
            }.getOrDefault(emptyList())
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
        val shorts = mutableListOf<ShortItem>()
        val channels = mutableListOf<ChannelSearchItem>()
        for (item in items) {
            when (item) {
                is StreamInfoItem -> {
                    val itemUrl = item.url.orEmpty()
                    val cUrl = item.uploaderUrl.orEmpty()
                    val rawAvatar = bestImageUrl(item.uploaderAvatars)
                    if (rawAvatar.isNotBlank()) {
                        ChannelAvatarCache.put(cUrl, rawAvatar)
                    }
                    val cachedAvatar = rawAvatar.ifBlank { ChannelAvatarCache.get(cUrl) }
                    if (item.isShortFormContent || itemUrl.contains("/shorts/")) {
                        val vid = ShortsRepository.extractVideoId(itemUrl)
                        if (!vid.isNullOrBlank()) {
                            shorts += ShortItem(
                                videoId = vid,
                                watchUrl = "https://www.youtube.com/watch?v=$vid",
                                shortsUrl = "https://www.youtube.com/shorts/$vid",
                                title = item.name.orEmpty().ifBlank { "Short" },
                                channelName = item.uploaderName.orEmpty(),
                                channelUrl = cUrl,
                                channelAvatarUrl = cachedAvatar,
                                thumbnailUrl = bestImageUrl(item.thumbnails)
                                    .ifBlank { "https://i.ytimg.com/vi/$vid/hqdefault.jpg" }
                            )
                        }
                    } else {
                        videos += VideoItem(
                            url = itemUrl,
                            title = item.name.orEmpty(),
                            channelName = item.uploaderName.orEmpty(),
                            channelUrl = cUrl,
                            thumbnailUrl = bestImageUrl(item.thumbnails),
                            channelAvatarUrl = cachedAvatar,
                            durationSeconds = item.duration,
                            viewCount = item.viewCount,
                            uploadedText = item.textualUploadDate.orEmpty(),
                            isLive = item.streamType == StreamType.LIVE_STREAM ||
                                item.streamType == StreamType.AUDIO_LIVE_STREAM
                        )
                    }
                }

                is ChannelInfoItem -> {
                    val cUrl = item.url.orEmpty()
                    val cAvatar = bestImageUrl(item.thumbnails)
                    ChannelAvatarCache.put(cUrl, cAvatar)
                    channels += ChannelSearchItem(
                        name = item.name.orEmpty(),
                        url = cUrl,
                        avatarUrl = cAvatar,
                        subscriberCount = item.subscriberCount,
                        description = item.description.orEmpty()
                    )
                }
            }
        }
        return FeedPage(
            videos = videos.distinctBy { it.url },
            shorts = shorts.distinctBy { it.videoId },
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
