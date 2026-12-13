package com.glasstube.app.shorts

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import com.glasstube.app.data.extractor.AudioStreamOption
import com.glasstube.app.data.extractor.AudioTrackPreferences
import com.glasstube.app.data.extractor.ChannelAvatarCache
import com.glasstube.app.data.extractor.CodecSupportHelper
import com.glasstube.app.data.extractor.HttpClientProvider
import com.glasstube.app.data.extractor.OkHttpDownloader
import com.glasstube.app.data.extractor.VideoStreamOption
import com.glasstube.app.data.extractor.YoutubeRepository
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
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.concurrent.ConcurrentHashMap

data class ShortItem(
    val videoId: String,
    val watchUrl: String,
    val shortsUrl: String,
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val channelAvatarUrl: String,
    val thumbnailUrl: String,
    val viewCountText: String = "",
    val likeCount: Long = 0L
)

data class ShortStreamSource(
    val videoUrl: String,
    val audioUrl: String? = null,
    val isHls: Boolean = false,
    val userAgent: String = OkHttpDownloader.DEFAULT_USER_AGENT,
    val videoStreams: List<VideoStreamOption> = emptyList(),
    val audioStreams: List<AudioStreamOption> = emptyList(),
    val selectedQuality: VideoStreamOption? = null,
    val selectedAudio: AudioStreamOption? = null,
    val isAutoQuality: Boolean = true
)

data class ShortsFeedBatch(
    val items: List<ShortItem>,
    val searchQueryIndex: Int,
    val searchPage: Page?
)

/**
 * Isolated Shorts data & playback stream engine.
 * Supports personalized home/subscription/history recommendations, deduplicated seen-history
 * filtering, Auto network-aware quality selection, and multi-track audio parsing.
 */
class ShortsRepository(
    context: Context,
    private val youtubeRepository: YoutubeRepository
) {
    private val appContext = context.applicationContext
    private val seenPrefs = appContext.getSharedPreferences(PREFS_SEEN_SHORTS, Context.MODE_PRIVATE)
    private val client = HttpClientProvider.sharedClient
    private val streamCache = ConcurrentHashMap<String, ShortStreamSource>()
    @Volatile
    private var regionCode: String = "US"

    fun setContentRegion(code: String) {
        regionCode = code.trim().uppercase().ifBlank { "US" }
    }
    private val seenIdsLock = Any()
    private val seenShortIds = LinkedHashSet<String>().apply {
        seenPrefs.getString(KEY_SEEN_IDS, "").orEmpty()
            .split(',')
            .filter { it.length == 11 }
            .forEach { add(it) }
    }

    fun markShortSeen(videoId: String) {
        if (videoId.length != 11) return
        synchronized(seenIdsLock) {
            seenShortIds.remove(videoId)
            seenShortIds.add(videoId)
            while (seenShortIds.size > MAX_PERSISTED_SEEN) {
                val oldest = seenShortIds.firstOrNull() ?: break
                seenShortIds.remove(oldest)
            }
            seenPrefs.edit()
                .putString(KEY_SEEN_IDS, seenShortIds.joinToString(","))
                .apply()
        }
    }

    private fun seenSnapshot(): Set<String> = synchronized(seenIdsLock) { seenShortIds.toSet() }

    suspend fun fetchShortsFeed(
        queryIndex: Int = 0,
        page: Page? = null,
        personalizedIds: List<String> = emptyList(),
        preferredChannels: List<String> = emptyList(),
        preferredTopics: List<String> = emptyList(),
        excludeIds: Set<String> = emptySet()
    ): ShortsFeedBatch = withContext(Dispatchers.IO) {
        youtubeRepository.ensureInitialized()
        val service = ServiceList.YouTube
        val seenIds = seenSnapshot()
        val blockedIds = excludeIds + seenIds
        val collected = mutableListOf<ShortItem>()

        // 1. Signed-in YouTube personalized /shorts & home Shorts shelf IDs
        val candidatePersonalized = personalizedIds
            .asSequence()
            .filter { it.length == 11 && it !in blockedIds }
            .distinct()
            .take(8)
            .toList()
        if (page == null && candidatePersonalized.isNotEmpty()) {
            coroutineScope {
                val gate = Semaphore(4)
                candidatePersonalized.map { vid ->
                    async(Dispatchers.IO) {
                        gate.withPermit { resolvePersonalizedShortCard(vid) }
                    }
                }.awaitAll().filterNotNull()
            }.let { collected += it }
        }

        // 2. Subscribed & recently watched creators' ChannelTabs.SHORTS (prioritized over generic seeds)
        val channelPool = if (preferredChannels.isNotEmpty()) {
            preferredChannels.distinct()
        } else {
            SHORTS_SEED_CHANNELS
        }
        val channelSliceCount = if (preferredChannels.isNotEmpty()) 3 else 2
        if (page == null && channelPool.isNotEmpty()) {
            val pickedChannels = (0 until minOf(channelSliceCount, channelPool.size)).map { offset ->
                channelPool[(queryIndex * channelSliceCount + offset) % channelPool.size]
            }
            coroutineScope {
                val gate = Semaphore(3)
                pickedChannels.map { channelUrl ->
                    async(Dispatchers.IO) {
                        gate.withPermit { fetchChannelShortsTab(channelUrl) }
                    }
                }.awaitAll().flatten()
            }.let { collected += it }
        }

        // 3. Search queries tailored from user search history / interests first, generic only when needed
        val personalizedQueries = preferredTopics
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .map { if (it.contains("#shorts", ignoreCase = true)) it else "$it #shorts" }
            .toList()
        val activeQueryPool = if (personalizedQueries.isNotEmpty()) {
            personalizedQueries + SHORTS_TOPICS.take(2)
        } else {
            SHORTS_TOPICS
        }

        var workingIdx = queryIndex
        var nextPage: Page? = page
        var searchAttempts = 0

        // Try up to 2 queries if everything in a query was already seen
        while (searchAttempts < 2) {
            val safeIdx = workingIdx % activeQueryPool.size
            val topic = activeQueryPool[safeIdx]
            val handler = service.searchQHFactory.fromQuery(topic, emptyList(), "")

            val searchItems = runCatching {
                if (nextPage == null) {
                    val info = SearchInfo.getInfo(service, handler)
                    nextPage = info.nextPage
                    info.relatedItems.orEmpty()
                } else {
                    val more = SearchInfo.getMoreItems(service, handler, nextPage)
                    nextPage = more.nextPage
                    more.items.orEmpty()
                }
            }.getOrDefault(emptyList())

            val streamResults = searchItems.filterIsInstance<StreamInfoItem>()
            val strictShorts = streamResults.filter { item ->
                val rawUrl = item.url.orEmpty()
                item.isShortFormContent || rawUrl.contains("/shorts/") || item.duration in 1L..95L
            }
            val chosenResults = if (strictShorts.isNotEmpty()) {
                strictShorts
            } else {
                streamResults.filter { it.duration in 1L..180L || it.duration <= 0L }.take(12)
            }

            chosenResults.forEach { item ->
                mapStreamItemToShort(item, fallbackAvatar = "")?.let { collected += it }
            }

            val unseenCount = collected.count { it.videoId !in blockedIds }
            if (unseenCount >= 5) break
            workingIdx += 1
            nextPage = null
            searchAttempts++
        }

        if (collected.isEmpty()) {
            runCatching { fetchHtmlShortsSeed() }
                .getOrDefault(emptyList())
                .let { collected += it }
        }

        val deduped = collected.distinctBy { it.videoId }
        // Exclude already loaded & previously seen Shorts first
        val unseenFresh = deduped.filter { it.videoId !in blockedIds }
        val pool = if (unseenFresh.size >= 4) {
            unseenFresh
        } else {
            // If almost everything was seen previously, still exclude currently queued items
            (unseenFresh + deduped.filter { it.videoId !in excludeIds && it.videoId in seenIds }).distinctBy { it.videoId }
        }

        val finalList = diversifyByChannel(pool)
        if (finalList.isEmpty()) {
            error("Unable to load fresh YouTube Shorts right now. Tap Retry.")
        }

        val nextQueryIdx = if (nextPage == null) (workingIdx + 1) else workingIdx
        ShortsFeedBatch(
            items = finalList,
            searchQueryIndex = nextQueryIdx,
            searchPage = nextPage
        )
    }

    /**
     * Interleaves Shorts so consecutive items do not come from the same creator.
     */
    private fun diversifyByChannel(items: List<ShortItem>): List<ShortItem> {
        if (items.size <= 2) return items
        val remaining = items.shuffled().toMutableList()
        val ordered = mutableListOf<ShortItem>()
        var lastChannel = ""
        while (remaining.isNotEmpty()) {
            val pickIdx = remaining.indexOfFirst {
                val key = it.channelUrl.ifBlank { it.channelName }
                key.isNotBlank() && !key.equals(lastChannel, ignoreCase = true)
            }.takeIf { it >= 0 } ?: 0
            val picked = remaining.removeAt(pickIdx)
            ordered += picked
            lastChannel = picked.channelUrl.ifBlank { picked.channelName }
        }
        return ordered
    }

    private fun resolvePersonalizedShortCard(videoId: String): ShortItem? {
        return runCatching {
            val vr = executeInnertubePlayerWithMeta(
                req = buildVrRequest(videoId),
                ua = VR_UA,
                videoId = videoId
            ) ?: executeInnertubePlayerWithMeta(
                req = buildIosRequest(videoId),
                ua = IOS_UA,
                videoId = videoId
            ) ?: return@runCatching null

            val (item, source) = vr
            if (source != null) {
                streamCache[videoId] = source
            }
            item
        }.getOrNull()
    }

    private fun fetchChannelShortsTab(channelUrl: String): List<ShortItem> {
        return runCatching {
            val service = ServiceList.YouTube
            val channelInfo = ChannelInfo.getInfo(service, channelUrl)
            val channelAvatar = channelInfo.avatars.maxByOrNull { it.height }?.url.orEmpty()
            ChannelAvatarCache.put(channelInfo.url.ifBlank { channelUrl }, channelAvatar)
            val shortsTab = channelInfo.tabs.orEmpty().firstOrNull { tab ->
                tab.contentFilters.contains(ChannelTabs.SHORTS)
            } ?: return@runCatching emptyList()

            val tabInfo = ChannelTabInfo.getInfo(service, shortsTab)
            tabInfo.relatedItems.orEmpty()
                .filterIsInstance<StreamInfoItem>()
                .take(14)
                .mapNotNull { item ->
                    mapStreamItemToShort(
                        item = item,
                        fallbackAvatar = channelAvatar,
                        fallbackChannelName = channelInfo.name.orEmpty(),
                        fallbackChannelUrl = channelInfo.url.ifBlank { channelUrl }
                    )
                }
        }.getOrDefault(emptyList())
    }

    private fun mapStreamItemToShort(
        item: StreamInfoItem,
        fallbackAvatar: String,
        fallbackChannelName: String = "",
        fallbackChannelUrl: String = ""
    ): ShortItem? {
        val rawUrl = item.url.orEmpty()
        val id = extractVideoId(rawUrl) ?: return null
        val channelUrl = item.uploaderUrl.orEmpty().ifBlank { fallbackChannelUrl }
        val rawAvatar = item.uploaderAvatars.maxByOrNull { it.height }?.url.orEmpty()
        val avatar = rawAvatar.ifBlank { fallbackAvatar }.ifBlank { ChannelAvatarCache.get(channelUrl) }
        if (avatar.isNotBlank() && channelUrl.isNotBlank()) {
            ChannelAvatarCache.put(channelUrl, avatar)
        }
        val thumb = item.thumbnails.maxByOrNull { it.height }?.url
            ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
        return ShortItem(
            videoId = id,
            watchUrl = "https://www.youtube.com/watch?v=$id",
            shortsUrl = "https://www.youtube.com/shorts/$id",
            title = item.name.orEmpty().ifBlank { "YouTube Short" },
            channelName = item.uploaderName.orEmpty().ifBlank { fallbackChannelName }.ifBlank { "Creator" },
            channelUrl = channelUrl,
            channelAvatarUrl = avatar,
            thumbnailUrl = thumb
        )
    }

    suspend fun resolveShortStream(
        videoId: String,
        preferredAudioCode: String = "default"
    ): Result<ShortStreamSource> =
        withContext(Dispatchers.IO) {
            streamCache[videoId]?.let { cached ->
                return@withContext Result.success(applyPreferredAudio(cached, preferredAudioCode))
            }

            // Primary: Proven NewPipe StreamInfo on canonical /watch?v= URL
            runCatching { resolveViaNewPipeWatch(videoId) }
                .onSuccess { resolved ->
                    streamCache[videoId] = resolved
                    return@withContext Result.success(applyPreferredAudio(resolved, preferredAudioCode))
                }

            // Fallback 1: ANDROID_VR Innertube client (with full quality + audioTrack extraction)
            runCatching { resolveViaInnertubeVr(videoId) }
                .getOrNull()
                ?.let { resolved ->
                    streamCache[videoId] = resolved
                    return@withContext Result.success(applyPreferredAudio(resolved, preferredAudioCode))
                }

            // Fallback 2: IOS Innertube client (with full quality + audioTrack extraction)
            runCatching { resolveViaInnertubeIos(videoId) }
                .getOrNull()
                ?.let { resolved ->
                    streamCache[videoId] = resolved
                    return@withContext Result.success(applyPreferredAudio(resolved, preferredAudioCode))
                }

            Result.failure(IllegalStateException("Could not load stream for Short $videoId"))
        }

    fun applyPreferredAudio(
        source: ShortStreamSource,
        preferredAudioCode: String
    ): ShortStreamSource {
        if (source.audioStreams.isEmpty()) return source
        val pickedAudio = AudioTrackPreferences.pickPreferredTrack(
            source.audioStreams,
            preferredAudioCode
        ) ?: return source
        val currentQuality = source.selectedQuality
        val upgradedVideo = if (
            currentQuality != null &&
            !currentQuality.isVideoOnly &&
            pickedAudio.id != source.selectedAudio?.id
        ) {
            source.videoStreams.firstOrNull { it.isVideoOnly && it.height == currentQuality.height }
                ?: source.videoStreams.firstOrNull { it.isVideoOnly }
                ?: currentQuality
        } else {
            currentQuality
        }
        return source.copy(
            selectedQuality = upgradedVideo,
            selectedAudio = pickedAudio,
            audioUrl = if (upgradedVideo?.isVideoOnly != false) pickedAudio.url else source.audioUrl
        )
    }

    fun invalidateCachedStream(videoId: String) {
        streamCache.remove(videoId)
    }

    fun pickAutoQualityOption(options: List<VideoStreamOption>): VideoStreamOption? {
        if (options.isEmpty()) return null
        val maxH = estimateAutoMaxHeight()
        return options.filter { it.height in 1..maxH }.maxByOrNull { it.height }
            ?: options.minByOrNull { it.height }
            ?: options.firstOrNull()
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
                downKbps >= 20_000 -> 1080
                downKbps >= 6_000 -> 720
                downKbps > 0 -> 480
                else -> 1080
            }
        } else {
            when {
                downKbps >= 14_000 -> 720
                downKbps >= 3_500 -> 480
                downKbps > 0 -> 360
                else -> 480
            }
        }
    }

    private fun resolveViaNewPipeWatch(videoId: String): ShortStreamSource {
        youtubeRepository.ensureInitialized()
        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl)

        val audioOptions = info.audioStreams.orEmpty()
            .filter { it.isUrl && it.content.isNotBlank() }
            .map { stream ->
                val formatName = stream.format?.name ?: "M4A"
                val mimeType = stream.format?.mimeType ?: "audio/mp4"
                AudioStreamOption(
                    id = "${stream.itag}_${stream.audioTrackId.orEmpty()}_${stream.averageBitrate}",
                    bitrateKbps = stream.averageBitrate.coerceAtLeast(0),
                    formatName = formatName,
                    mimeType = mimeType,
                    url = stream.content,
                    trackId = stream.audioTrackId,
                    trackName = stream.audioTrackName,
                    localeCode = stream.audioLocale?.toLanguageTag(),
                    trackType = stream.audioTrackType?.name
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

        val videoOptions = (info.videoOnlyStreams.orEmpty() + info.videoStreams.orEmpty())
            .filter { it.isUrl && it.content.isNotBlank() }
            .map { stream ->
                val res = stream.resolution.orEmpty()
                val height = Regex("(\\d+)").find(res)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                val codec = stream.codec.orEmpty()
                val rawFormat = stream.format?.name ?: "MP4"
                val readableCodec = CodecSupportHelper.readableCodec(codec, rawFormat)
                val label = res.ifBlank { if (height > 0) "${height}p" else "Auto" }
                VideoStreamOption(
                    id = "${stream.itag}_${stream.isVideoOnly}_$label",
                    qualityLabel = label,
                    height = height,
                    fps = stream.fps,
                    formatName = readableCodec,
                    codec = codec,
                    mimeType = stream.format?.mimeType ?: "video/mp4",
                    url = stream.content,
                    isVideoOnly = stream.isVideoOnly,
                    bitrate = stream.bitrate
                )
            }
            .sortedWith(
                compareByDescending<VideoStreamOption> { CodecSupportHelper.codecPriority(it.codec) >= 200 }
                    .thenByDescending { it.height in 1..1080 }
                    .thenByDescending { it.height }
                    .thenByDescending { if (audioOptions.size > 1) it.isVideoOnly else !it.isVideoOnly }
                    .thenByDescending { CodecSupportHelper.codecPriority(it.codec) }
                    .thenByDescending { it.bitrate }
            )
            .distinctBy { it.qualityLabel }

        val pickedVideo = pickAutoQualityOption(videoOptions)
        val pickedAudio = audioOptions.firstOrNull()

        if (pickedVideo != null) {
            return ShortStreamSource(
                videoUrl = pickedVideo.url,
                audioUrl = if (pickedVideo.isVideoOnly) pickedAudio?.url else null,
                isHls = false,
                userAgent = OkHttpDownloader.DEFAULT_USER_AGENT,
                videoStreams = videoOptions,
                audioStreams = audioOptions,
                selectedQuality = pickedVideo,
                selectedAudio = pickedAudio,
                isAutoQuality = true
            )
        }

        val hls = info.hlsUrl
        if (!hls.isNullOrBlank()) {
            return ShortStreamSource(
                videoUrl = hls,
                audioUrl = null,
                isHls = true,
                userAgent = OkHttpDownloader.DEFAULT_USER_AGENT,
                videoStreams = videoOptions,
                audioStreams = audioOptions,
                selectedAudio = pickedAudio,
                isAutoQuality = true
            )
        }

        error("No playable Short stream found")
    }

    private fun resolveViaInnertubeIos(videoId: String): ShortStreamSource? {
        return executeInnertubePlayer(buildIosRequest(videoId), IOS_UA)
    }

    private fun resolveViaInnertubeVr(videoId: String): ShortStreamSource? {
        return executeInnertubePlayer(buildVrRequest(videoId), VR_UA)
    }

    private fun buildIosRequest(videoId: String): Request {
        val body = JSONObject().apply {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject()
                        .put("clientName", "IOS")
                        .put("clientVersion", "19.29.1")
                        .put("deviceMake", "Apple")
                        .put("deviceModel", "iPhone16,2")
                        .put("osName", "iPhone")
                        .put("osVersion", "17.5.1.21F90")
                        .put("hl", "en")
                        .put("gl", regionCode)
                )
            )
        }
        return Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", IOS_UA)
            .header("Content-Type", "application/json")
            .header("X-YouTube-Client-Name", "5")
            .header("X-YouTube-Client-Version", "19.29.1")
            .build()
    }

    private fun buildVrRequest(videoId: String): Request {
        val body = JSONObject().apply {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject()
                        .put("clientName", "ANDROID_VR")
                        .put("clientVersion", "1.60.19")
                        .put("androidSdkVersion", 32)
                        .put("hl", "en")
                        .put("gl", regionCode)
                )
            )
        }
        return Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", VR_UA)
            .header("Content-Type", "application/json")
            .header("X-YouTube-Client-Name", "28")
            .header("X-YouTube-Client-Version", "1.60.19")
            .build()
    }

    private fun executeInnertubePlayer(req: Request, ua: String): ShortStreamSource? {
        val json = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val text = resp.body?.string().orEmpty()
            if (text.isBlank()) null else JSONObject(text)
        } ?: return null
        return parseInnertubeStreamingData(json, ua)
    }

    private fun executeInnertubePlayerWithMeta(
        req: Request,
        ua: String,
        videoId: String
    ): Pair<ShortItem, ShortStreamSource?>? {
        val json = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val text = resp.body?.string().orEmpty()
            if (text.isBlank()) null else JSONObject(text)
        } ?: return null

        val details = json.optJSONObject("videoDetails") ?: return null
        val vid = details.optString("videoId").ifBlank { videoId }
        val title = details.optString("title").ifBlank { "YouTube Short" }
        val author = details.optString("author").ifBlank { "Creator" }
        val channelId = details.optString("channelId")
        val channelUrl = if (channelId.isNotBlank()) "https://www.youtube.com/channel/$channelId" else ""
        val thumbArr = details.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val thumb = (0 until (thumbArr?.length() ?: 0))
            .mapNotNull { thumbArr?.optJSONObject(it)?.optString("url") }
            .lastOrNull()
            ?: "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
        val avatar = if (channelUrl.isNotBlank()) ChannelAvatarCache.get(channelUrl) else ""

        val item = ShortItem(
            videoId = vid,
            watchUrl = "https://www.youtube.com/watch?v=$vid",
            shortsUrl = "https://www.youtube.com/shorts/$vid",
            title = title,
            channelName = author,
            channelUrl = channelUrl,
            channelAvatarUrl = avatar,
            thumbnailUrl = thumb
        )
        val source = parseInnertubeStreamingData(json, ua)
        return item to source
    }

    private fun parseInnertubeStreamingData(json: JSONObject, ua: String): ShortStreamSource? {
        val streamingData = json.optJSONObject("streamingData") ?: return null
        val videoRaw = mutableListOf<VideoStreamOption>()
        val audioRaw = mutableListOf<AudioStreamOption>()

        fun parseFormatObj(f: JSONObject, isVideoOnly: Boolean) {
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
                val label = f.optString("qualityLabel").ifBlank {
                    if (h > 0) "${h}p" else "Auto"
                }
                val rawFormat = if (cleanMime.contains("webm")) "WebM" else "MP4"
                val readableCodec = CodecSupportHelper.readableCodec(codecs, rawFormat)
                videoRaw += VideoStreamOption(
                    id = "${itag}_${isVideoOnly}_$label",
                    qualityLabel = label,
                    height = h,
                    fps = fps,
                    formatName = readableCodec,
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

        val formats = streamingData.optJSONArray("formats")
        if (formats != null) {
            for (i in 0 until formats.length()) {
                formats.optJSONObject(i)?.let { parseFormatObj(it, isVideoOnly = false) }
            }
        }
        val adaptive = streamingData.optJSONArray("adaptiveFormats")
        if (adaptive != null) {
            for (i in 0 until adaptive.length()) {
                adaptive.optJSONObject(i)?.let { parseFormatObj(it, isVideoOnly = true) }
            }
        }

        val audioOptions = audioRaw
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

        val videoOptions = videoRaw
            .sortedWith(
                compareByDescending<VideoStreamOption> { CodecSupportHelper.codecPriority(it.codec) >= 200 }
                    .thenByDescending { it.height in 1..1080 }
                    .thenByDescending { it.height }
                    .thenByDescending { if (audioOptions.size > 1) it.isVideoOnly else !it.isVideoOnly }
                    .thenByDescending { CodecSupportHelper.codecPriority(it.codec) }
                    .thenByDescending { it.bitrate }
            )
            .distinctBy { it.qualityLabel }

        val pickedVideo = pickAutoQualityOption(videoOptions)
        val pickedAudio = audioOptions.firstOrNull()
        if (pickedVideo != null) {
            return ShortStreamSource(
                videoUrl = pickedVideo.url,
                audioUrl = if (pickedVideo.isVideoOnly) pickedAudio?.url else null,
                isHls = false,
                userAgent = ua,
                videoStreams = videoOptions,
                audioStreams = audioOptions,
                selectedQuality = pickedVideo,
                selectedAudio = pickedAudio,
                isAutoQuality = true
            )
        }

        val hls = streamingData.optString("hlsManifestUrl")
        if (hls.isNotBlank()) {
            return ShortStreamSource(
                videoUrl = hls,
                audioUrl = null,
                isHls = true,
                userAgent = ua,
                videoStreams = videoOptions,
                audioStreams = audioOptions,
                selectedAudio = pickedAudio,
                isAutoQuality = true
            )
        }
        return null
    }

    private fun fetchHtmlShortsSeed(): List<ShortItem> {
        val req = Request.Builder()
            .url("https://www.youtube.com/shorts")
            .header("User-Agent", OkHttpDownloader.DEFAULT_USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()
        val (finalUrl, html) = client.newCall(req).execute().use { resp ->
            val u = resp.request.url.toString()
            val body = resp.body?.string().orEmpty()
            u to body
        }
        val out = mutableListOf<ShortItem>()
        extractVideoId(finalUrl)?.let { vid ->
            out += ShortItem(
                videoId = vid,
                watchUrl = "https://www.youtube.com/watch?v=$vid",
                shortsUrl = "https://www.youtube.com/shorts/$vid",
                title = "YouTube Short",
                channelName = "YouTube Shorts",
                channelUrl = "",
                channelAvatarUrl = "",
                thumbnailUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
            )
        }
        Regex(""""videoId":"([A-Za-z0-9_-]{11})"""").findAll(html).take(15).forEach { m ->
            val vid = m.groupValues[1]
            out += ShortItem(
                videoId = vid,
                watchUrl = "https://www.youtube.com/watch?v=$vid",
                shortsUrl = "https://www.youtube.com/shorts/$vid",
                title = "YouTube Short",
                channelName = "YouTube Shorts",
                channelUrl = "",
                channelAvatarUrl = "",
                thumbnailUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
            )
        }
        return out.distinctBy { it.videoId }
    }

    companion object {
        private const val PREFS_SEEN_SHORTS = "shorts_history_prefs"
        private const val KEY_SEEN_IDS = "seen_ids_csv"
        private const val MAX_PERSISTED_SEEN = 350

        private const val IOS_UA =
            "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X)"
        private const val VR_UA =
            "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

        private val SHORTS_SEED_CHANNELS = listOf(
            "https://www.youtube.com/@YouTube",
            "https://www.youtube.com/@ZachKing",
            "https://www.youtube.com/@MarkRober",
            "https://www.youtube.com/@DanielLaBelle",
            "https://www.youtube.com/@MKBHD",
            "https://www.youtube.com/@kurzgesagt",
            "https://www.youtube.com/@MrBeast",
            "https://www.youtube.com/@Veritasium"
        )

        private val SHORTS_TOPICS = listOf(
            "#shorts",
            "#shorts trending",
            "#shorts science tech",
            "#shorts music",
            "#shorts gaming",
            "#shorts amazing"
        )

        fun extractVideoId(url: String): String? {
            if (url.isBlank()) return null
            val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
            uri.getQueryParameter("v")?.takeIf { it.isNotBlank() }?.let { return it }
            val segments = uri.pathSegments
            val idx = segments.indexOf("shorts")
            if (idx >= 0 && idx + 1 < segments.size) {
                return segments[idx + 1].takeIf { it.isNotBlank() }
            }
            return null
        }
    }
}
