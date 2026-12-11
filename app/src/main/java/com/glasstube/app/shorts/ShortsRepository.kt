package com.glasstube.app.shorts

import android.net.Uri
import com.glasstube.app.data.extractor.AudioStreamOption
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
    val selectedAudio: AudioStreamOption? = null
)

data class ShortsFeedBatch(
    val items: List<ShortItem>,
    val searchQueryIndex: Int,
    val searchPage: Page?
)

/**
 * Completely isolated Shorts data & playback stream engine.
 * Never reuses the regular long-form VOD PlayerManager or StreamMediaSourceFactory pipeline.
 */
class ShortsRepository(
    private val youtubeRepository: YoutubeRepository
) {
    private val client = HttpClientProvider.sharedClient
    private val streamCache = ConcurrentHashMap<String, ShortStreamSource>()

    suspend fun fetchShortsFeed(
        queryIndex: Int = 0,
        page: Page? = null
    ): ShortsFeedBatch = withContext(Dispatchers.IO) {
        youtubeRepository.ensureInitialized()
        val service = ServiceList.YouTube
        val collected = mutableListOf<ShortItem>()

        // 1. Fetch real vertical Shorts directly from rotating creators' ChannelTabs.SHORTS
        val channelStart = (queryIndex * 2) % SHORTS_SEED_CHANNELS.size
        val channelPair = listOf(
            SHORTS_SEED_CHANNELS[channelStart],
            SHORTS_SEED_CHANNELS[(channelStart + 1) % SHORTS_SEED_CHANNELS.size]
        )
        if (page == null) {
            coroutineScope {
                val gate = Semaphore(2)
                channelPair.map { channelUrl ->
                    async(Dispatchers.IO) {
                        gate.withPermit {
                            fetchChannelShortsTab(channelUrl)
                        }
                    }
                }.awaitAll().flatten()
            }.let { collected += it }
        }

        // 2. Also search YouTube "#shorts" and append short-form results
        val safeIdx = queryIndex % SHORTS_TOPICS.size
        val topic = SHORTS_TOPICS[safeIdx]
        val handler = service.searchQHFactory.fromQuery(topic, emptyList(), "")

        var nextPage: Page? = null
        var nextQueryIdx = safeIdx

        val searchItems = runCatching {
            if (page == null) {
                val info = SearchInfo.getInfo(service, handler)
                nextPage = info.nextPage
                info.relatedItems.orEmpty()
            } else {
                val more = SearchInfo.getMoreItems(service, handler, page)
                nextPage = more.nextPage
                more.items.orEmpty()
            }
        }.getOrDefault(emptyList())

        val streamResults = searchItems.filterIsInstance<StreamInfoItem>()
        val strictShorts = streamResults.filter { item ->
            val rawUrl = item.url.orEmpty()
            item.isShortFormContent || rawUrl.contains("/shorts/") || item.duration in 1L..90L
        }
        val chosenResults = if (strictShorts.isNotEmpty()) {
            strictShorts
        } else {
            streamResults.filter { it.duration in 1L..180L || it.duration <= 0L }.take(12)
        }

        chosenResults.forEach { item ->
            mapStreamItemToShort(item, fallbackAvatar = "")?.let { collected += it }
        }

        // 3. Last-resort direct HTML ytInitialData scan of /shorts if still sparse
        if (collected.isEmpty()) {
            runCatching { fetchHtmlShortsSeed() }
                .getOrDefault(emptyList())
                .let { collected += it }
        }

        val finalList = collected.distinctBy { it.videoId }.shuffled()
        if (finalList.isEmpty()) {
            error("Unable to load YouTube Shorts right now. Tap Retry.")
        }

        if (nextPage == null) {
            nextQueryIdx = safeIdx + 1
        }

        ShortsFeedBatch(
            items = finalList,
            searchQueryIndex = nextQueryIdx,
            searchPage = nextPage
        )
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
                .take(12)
                .mapNotNull { item ->
                    mapStreamItemToShort(item, fallbackAvatar = channelAvatar, fallbackChannelName = channelInfo.name.orEmpty(), fallbackChannelUrl = channelInfo.url.ifBlank { channelUrl })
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

    suspend fun resolveShortStream(videoId: String): Result<ShortStreamSource> =
        withContext(Dispatchers.IO) {
            streamCache[videoId]?.let { cached ->
                return@withContext Result.success(cached)
            }

            // Primary: Proven NewPipe StreamInfo on canonical /watch?v= URL with hardware codec preference
            runCatching { resolveViaNewPipeWatch(videoId) }
                .onSuccess { resolved ->
                    streamCache[videoId] = resolved
                    return@withContext Result.success(resolved)
                }

            // Fallback 1: ANDROID_VR Innertube client
            runCatching { resolveViaInnertubeVr(videoId) }
                .getOrNull()
                ?.let { resolved ->
                    streamCache[videoId] = resolved
                    return@withContext Result.success(resolved)
                }

            // Fallback 2: IOS Innertube client
            runCatching { resolveViaInnertubeIos(videoId) }
                .getOrNull()
                ?.let { resolved ->
                    streamCache[videoId] = resolved
                    return@withContext Result.success(resolved)
                }

            Result.failure(IllegalStateException("Could not load stream for Short $videoId"))
        }

    fun invalidateCachedStream(videoId: String) {
        streamCache.remove(videoId)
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
                val label = res.ifBlank { "Auto" }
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
                    .thenByDescending { CodecSupportHelper.codecPriority(it.codec) }
                    .thenByDescending { it.bitrate }
            )
            .distinctBy { it.qualityLabel }

        val pickedVideo = videoOptions.firstOrNull { it.height in 480..1080 }
            ?: videoOptions.firstOrNull()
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
                selectedAudio = pickedAudio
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
                audioStreams = audioOptions
            )
        }

        error("No playable Short stream found")
    }

    private fun resolveViaInnertubeIos(videoId: String): ShortStreamSource? {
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
                        .put("gl", "US")
                )
            )
        }
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", IOS_UA)
            .header("Content-Type", "application/json")
            .header("X-YouTube-Client-Name", "5")
            .header("X-YouTube-Client-Version", "19.29.1")
            .build()

        return executeInnertubePlayer(req, IOS_UA)
    }

    private fun resolveViaInnertubeVr(videoId: String): ShortStreamSource? {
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
                        .put("gl", "US")
                )
            )
        }
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", VR_UA)
            .header("Content-Type", "application/json")
            .header("X-YouTube-Client-Name", "28")
            .header("X-YouTube-Client-Version", "1.60.19")
            .build()

        return executeInnertubePlayer(req, VR_UA)
    }

    private fun executeInnertubePlayer(req: Request, ua: String): ShortStreamSource? {
        val json = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val text = resp.body?.string().orEmpty()
            if (text.isBlank()) null else JSONObject(text)
        } ?: return null

        val streamingData = json.optJSONObject("streamingData") ?: return null
        val hls = streamingData.optString("hlsManifestUrl")
        if (hls.isNotBlank()) {
            return ShortStreamSource(videoUrl = hls, audioUrl = null, isHls = true, userAgent = ua)
        }

        val formats = streamingData.optJSONArray("formats")
        if (formats != null) {
            var bestMuxedUrl = ""
            var bestHeight = -1
            for (i in 0 until formats.length()) {
                val f = formats.optJSONObject(i) ?: continue
                val url = f.optString("url")
                val mime = f.optString("mimeType")
                val h = f.optInt("height", 0)
                if (url.isNotBlank() && mime.contains("mp4") && !mime.contains("av01") && h >= bestHeight) {
                    bestHeight = h
                    bestMuxedUrl = url
                }
            }
            if (bestMuxedUrl.isNotBlank()) {
                return ShortStreamSource(videoUrl = bestMuxedUrl, audioUrl = null, isHls = false, userAgent = ua)
            }
        }

        val adaptive = streamingData.optJSONArray("adaptiveFormats") ?: return null
        var bestVideoUrl = ""
        var bestVideoScore = -1
        var bestAudioUrl = ""
        var bestAudioBitrate = -1
        for (i in 0 until adaptive.length()) {
            val f = adaptive.optJSONObject(i) ?: continue
            val url = f.optString("url")
            if (url.isBlank()) continue
            val mime = f.optString("mimeType")
            if (mime.startsWith("video/") && !mime.contains("av01")) {
                val h = f.optInt("height", 0)
                val codecBoost = if (mime.contains("avc1")) 10000 else if (mime.contains("vp9")) 5000 else 0
                val score = if (h in 1..1080) codecBoost + h else -1
                if (score > bestVideoScore) {
                    bestVideoScore = score
                    bestVideoUrl = url
                }
            } else if (mime.startsWith("audio/")) {
                val br = f.optInt("bitrate", 0)
                if (br > bestAudioBitrate) {
                    bestAudioBitrate = br
                    bestAudioUrl = url
                }
            }
        }

        if (bestVideoUrl.isNotBlank()) {
            return ShortStreamSource(
                videoUrl = bestVideoUrl,
                audioUrl = bestAudioUrl.takeIf { it.isNotBlank() },
                isHls = false,
                userAgent = ua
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
