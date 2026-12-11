package com.glasstube.app.shorts

import android.net.Uri
import com.glasstube.app.data.extractor.ChannelAvatarCache
import com.glasstube.app.data.extractor.HttpClientProvider
import com.glasstube.app.data.extractor.OkHttpDownloader
import com.glasstube.app.data.extractor.YoutubeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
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
    val userAgent: String = OkHttpDownloader.DEFAULT_USER_AGENT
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
        val collected = mutableListOf<ShortItem>()

        // 1. Try native YouTube /shorts seed + reel_watch_sequence on initial load
        if (queryIndex == 0 && page == null) {
            runCatching { fetchReelWatchSequenceSeed() }
                .getOrDefault(emptyList())
                .let { collected += it }
        }

        // 2. Load / paginate #shorts search queries for reliable infinite vertical feed
        youtubeRepository.ensureInitialized()
        val service = ServiceList.YouTube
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

        searchItems.filterIsInstance<StreamInfoItem>().forEach { item ->
            val rawUrl = item.url.orEmpty()
            val isShort = item.isShortFormContent ||
                rawUrl.contains("/shorts/") ||
                item.duration in 1L..75L
            if (isShort) {
                val id = extractVideoId(rawUrl)
                if (!id.isNullOrBlank()) {
                    val channelUrl = item.uploaderUrl.orEmpty()
                    val rawAvatar = item.uploaderAvatars.maxByOrNull { it.height }?.url.orEmpty()
                    if (rawAvatar.isNotBlank()) ChannelAvatarCache.put(channelUrl, rawAvatar)
                    val thumb = item.thumbnails.maxByOrNull { it.height }?.url
                        ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
                    collected += ShortItem(
                        videoId = id,
                        watchUrl = "https://www.youtube.com/watch?v=$id",
                        shortsUrl = "https://www.youtube.com/shorts/$id",
                        title = item.name.orEmpty().ifBlank { "YouTube Short" },
                        channelName = item.uploaderName.orEmpty().ifBlank { "Creator" },
                        channelUrl = channelUrl,
                        channelAvatarUrl = rawAvatar.ifBlank { ChannelAvatarCache.get(channelUrl) },
                        thumbnailUrl = thumb
                    )
                }
            }
        }

        if (nextPage == null) {
            nextQueryIdx = safeIdx + 1
        }

        ShortsFeedBatch(
            items = collected.distinctBy { it.videoId },
            searchQueryIndex = nextQueryIdx,
            searchPage = nextPage
        )
    }

    suspend fun resolveShortStream(videoId: String): Result<ShortStreamSource> =
        withContext(Dispatchers.IO) {
            streamCache[videoId]?.let { cached ->
                return@withContext Result.success(cached)
            }

            // Strategy 1: Standalone iOS Innertube player request (muxed HLS / progressive MP4)
            runCatching { resolveViaInnertubeIos(videoId) }
                .getOrNull()
                ?.let { resolved ->
                    streamCache[videoId] = resolved
                    return@withContext Result.success(resolved)
                }

            // Strategy 2: Standalone ANDROID_VR Innertube player request
            runCatching { resolveViaInnertubeVr(videoId) }
                .getOrNull()
                ?.let { resolved ->
                    streamCache[videoId] = resolved
                    return@withContext Result.success(resolved)
                }

            // Strategy 3: NewPipe StreamInfo fallback on canonical /watch?v= URL
            runCatching { resolveViaNewPipeWatch(videoId) }
                .onSuccess { resolved ->
                    streamCache[videoId] = resolved
                }
        }

    fun invalidateCachedStream(videoId: String) {
        streamCache.remove(videoId)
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
                if (url.isNotBlank() && mime.contains("mp4") && h >= bestHeight) {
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
        var bestVideoHeight = -1
        var bestAudioUrl = ""
        var bestAudioBitrate = -1
        for (i in 0 until adaptive.length()) {
            val f = adaptive.optJSONObject(i) ?: continue
            val url = f.optString("url")
            if (url.isBlank()) continue
            val mime = f.optString("mimeType")
            if (mime.startsWith("video/mp4") || (mime.startsWith("video/") && !mime.contains("av01"))) {
                val h = f.optInt("height", 0)
                if (h in 1..1080 && h > bestVideoHeight) {
                    bestVideoHeight = h
                    bestVideoUrl = url
                }
            } else if (mime.startsWith("audio/mp4") || mime.startsWith("audio/")) {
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

    private fun resolveViaNewPipeWatch(videoId: String): ShortStreamSource {
        youtubeRepository.ensureInitialized()
        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl)

        val progressive = info.videoStreams.orEmpty()
            .filter { it.isUrl && it.content.isNotBlank() }
            .sortedByDescending { it.resolution?.filter(Char::isDigit)?.toIntOrNull() ?: 0 }
        progressive.firstOrNull { (it.format?.name ?: "").contains("MP4", ignoreCase = true) }
            ?.let { stream ->
                return ShortStreamSource(
                    videoUrl = stream.content,
                    audioUrl = null,
                    isHls = false,
                    userAgent = OkHttpDownloader.DEFAULT_USER_AGENT
                )
            }

        val videoOnly = info.videoOnlyStreams.orEmpty()
            .filter { it.isUrl && it.content.isNotBlank() && !(it.codec ?: "").contains("av01", true) }
            .sortedByDescending {
                val h = it.resolution?.filter(Char::isDigit)?.toIntOrNull() ?: 0
                if (h <= 1080) h else 0
            }
            .firstOrNull()
        val bestAudio = info.audioStreams.orEmpty()
            .filter { it.isUrl && it.content.isNotBlank() }
            .sortedByDescending { it.averageBitrate }
            .firstOrNull()

        if (videoOnly != null) {
            return ShortStreamSource(
                videoUrl = videoOnly.content,
                audioUrl = bestAudio?.content,
                isHls = false,
                userAgent = OkHttpDownloader.DEFAULT_USER_AGENT
            )
        }

        val hls = info.hlsUrl
        if (!hls.isNullOrBlank()) {
            return ShortStreamSource(
                videoUrl = hls,
                audioUrl = null,
                isHls = true,
                userAgent = OkHttpDownloader.DEFAULT_USER_AGENT
            )
        }

        error("No playable Short stream found")
    }

    private fun fetchReelWatchSequenceSeed(): List<ShortItem> {
        val req = Request.Builder()
            .url("https://www.youtube.com/shorts")
            .header("User-Agent", OkHttpDownloader.DEFAULT_USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()
        val finalUrl = client.newCall(req).execute().use { resp ->
            val url = resp.request.url.toString()
            resp.body?.close()
            url
        }
        val firstId = extractVideoId(finalUrl) ?: return emptyList()

        val seqReqBody = JSONObject()
            .put("excludePrebuffer", true)
            .put("sequenceParams", firstId)
            .put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject()
                        .put("clientName", "WEB")
                        .put("clientVersion", "2.20250201.00.00")
                        .put("hl", "en")
                        .put("gl", "US")
                )
            )
        val seqReq = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/reel/reel_watch_sequence?prettyPrint=false")
            .post(seqReqBody.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", OkHttpDownloader.DEFAULT_USER_AGENT)
            .header("Content-Type", "application/json")
            .build()

        val out = mutableListOf<ShortItem>()
        val seqJson = client.newCall(seqReq).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            JSONObject(resp.body?.string().orEmpty())
        }
        collectReelWatchItems(seqJson, out)
        return out
    }

    private fun collectReelWatchItems(node: Any?, out: MutableList<ShortItem>) {
        when (node) {
            is JSONObject -> {
                val ep = node.optJSONObject("reelWatchEndpoint")
                if (ep != null) {
                    val vid = ep.optString("videoId")
                    if (vid.isNotBlank()) {
                        val thumb = ep.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                            ?.let { arr -> if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url") else null }
                            .orEmpty()
                            .ifBlank { "https://i.ytimg.com/vi/$vid/hqdefault.jpg" }
                        out += ShortItem(
                            videoId = vid,
                            watchUrl = "https://www.youtube.com/watch?v=$vid",
                            shortsUrl = "https://www.youtube.com/shorts/$vid",
                            title = "YouTube Short",
                            channelName = "YouTube Shorts",
                            channelUrl = "",
                            channelAvatarUrl = "",
                            thumbnailUrl = thumb
                        )
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectReelWatchItems(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectReelWatchItems(node.opt(i), out)
                }
            }
        }
    }

    companion object {
        private const val IOS_UA =
            "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X)"
        private const val VR_UA =
            "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

        private val SHORTS_TOPICS = listOf(
            "youtube shorts trending",
            "funny shorts viral",
            "amazing shorts science tech",
            "music shorts edit",
            "gaming shorts clutch",
            "cinematic shorts nature"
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
