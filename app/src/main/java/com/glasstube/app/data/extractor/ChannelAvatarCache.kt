package com.glasstube.app.data.extractor

import com.glasstube.app.data.extractor.OkHttpDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe in-memory cache + lightweight asynchronous resolver for YouTube channel avatars
 * so every video card displays the channel icon even when feed endpoints omit uploaderAvatars.
 */
object ChannelAvatarCache {
    private val cache = ConcurrentHashMap<String, String>()
    private val inFlight = ConcurrentHashMap<String, Boolean>()
    private val gate = Semaphore(permits = 3)

    fun put(channelUrl: String, avatarUrl: String) {
        val key = normalizeKey(channelUrl)
        if (key.isNotBlank() && avatarUrl.isNotBlank()) {
            cache[key] = avatarUrl
        }
    }

    fun get(channelUrl: String): String {
        val key = normalizeKey(channelUrl)
        return if (key.isBlank()) "" else cache[key].orEmpty()
    }

    suspend fun resolve(channelUrl: String): String {
        val key = normalizeKey(channelUrl)
        if (key.isBlank()) return ""
        cache[key]?.let { if (it.isNotBlank()) return it }
        if (inFlight.putIfAbsent(key, true) != null) {
            return cache[key].orEmpty()
        }
        return try {
            withContext(Dispatchers.IO) {
                gate.withPermit {
                    cache[key]?.let { if (it.isNotBlank()) return@withPermit it }
                    val req = Request.Builder()
                        .url(channelUrl)
                        .header("User-Agent", OkHttpDownloader.DEFAULT_USER_AGENT)
                        .header("Accept-Language", "en-US,en;q=0.9")
                        .build()
                    val html = runCatching {
                        HttpClientProvider.sharedClient.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@use ""
                            resp.body?.string().orEmpty()
                        }
                    }.getOrDefault("")
                    val resolved = extractAvatarFromHtml(html)
                    if (resolved.isNotBlank()) {
                        cache[key] = resolved
                    }
                    resolved
                }
            }
        } finally {
            inFlight.remove(key)
        }
    }

    private fun extractAvatarFromHtml(html: String): String {
        if (html.isBlank()) return ""
        val ogMatch = Regex("""<meta\s+property="og:image"\s+content="([^"]+)"""")
            .find(html)?.groupValues?.getOrNull(1)
        if (!ogMatch.isNullOrBlank()) return ogMatch
        val linkMatch = Regex("""<link\s+rel="image_src"\s+href="([^"]+)"""")
            .find(html)?.groupValues?.getOrNull(1)
        if (!linkMatch.isNullOrBlank()) return linkMatch
        val ytMatch = Regex("""(https://yt3\.googleusercontent\.com/[^"\\]+)""")
            .find(html)?.groupValues?.getOrNull(1)
        return ytMatch.orEmpty()
    }

    private fun normalizeKey(raw: String): String {
        return raw.trim().substringBefore('?').trimEnd('/').lowercase()
    }
}
