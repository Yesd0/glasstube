package com.glasstube.app.data.account

import android.content.Context
import android.net.Uri
import android.util.Log
import android.webkit.CookieManager
import com.glasstube.app.data.extractor.HttpClientProvider
import com.glasstube.app.data.extractor.OkHttpDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

data class YouTubeChannelOption(
    val id: String,
    val displayName: String,
    val handle: String,
    val avatarUrl: String,
    val pageId: String,
    val authUser: String = "0",
    val isSelected: Boolean = false
)

data class YouTubeAccountInfo(
    val isConnected: Boolean = false,
    val displayName: String = "",
    val handle: String = "",
    val avatarUrl: String = "",
    val channelUrl: String = "",
    val selectedPageId: String = "",
    val selectedAuthUser: String = "0",
    val availableChannels: List<YouTubeChannelOption> = emptyList(),
    val lastSyncedAtMs: Long = 0L
)

data class YouTubeSubscriptionEntry(
    val channelUrl: String,
    val channelName: String,
    val avatarUrl: String,
    val subscriberCount: Long = -1L
)

enum class LiveChatMessageKind {
    CHAT,
    SUPER_CHAT,
    SUPER_STICKER,
    MEMBERSHIP,
    GIFT,
    SYSTEM
}

enum class LiveChatMode(val label: String) {
    TOP_CHAT("Top chat"),
    LIVE_CHAT("Live chat")
}

data class LiveChatMessage(
    val id: String,
    val authorName: String,
    val authorAvatarUrl: String,
    val messageText: String,
    val timestampText: String,
    val isAuthorOwner: Boolean = false,
    val isAuthorModerator: Boolean = false,
    val isAuthorVerified: Boolean = false,
    val isAuthorMember: Boolean = false,
    val messageKind: LiveChatMessageKind = LiveChatMessageKind.CHAT,
    val amountText: String = ""
)

data class LiveChatPage(
    val messages: List<LiveChatMessage>,
    val continuation: String?,
    val sendParams: String? = null,
    val timeoutMs: Long = 2200L,
    val isReplay: Boolean = false,
    val isAvailable: Boolean = true,
    val topChatContinuation: String? = null,
    val liveChatContinuation: String? = null
)

sealed interface WebActionResult {
    data object Success : WebActionResult
    data class Error(val message: String, val needsAuth: Boolean = false) : WebActionResult
}

/**
 * Handles in-app YouTube WebView cookie persistence, SAPISIDHASH authentication,
 * account profile/subscription sync, like/subscribe commands, live chat polling/sending,
 * and video comment posting without requiring a YouTube Data API key.
 */
class YouTubeWebRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val client = HttpClientProvider.sharedClient

    private val _accountInfo = MutableStateFlow(loadAccountInfo())
    val accountInfo: StateFlow<YouTubeAccountInfo> = _accountInfo.asStateFlow()

    @Volatile
    private var cachedApiKey: String? = null

    @Volatile
    private var cachedClientVersion: String? = null

    @Volatile
    private var regionCode: String = "US"

    fun setContentRegion(code: String) {
        regionCode = code.trim().uppercase().ifBlank { "US" }
    }

    fun getCurrentAccount(): YouTubeAccountInfo = _accountInfo.value

    fun getStoredCookies(): String = prefs.getString(KEY_COOKIES, "").orEmpty()

    fun hasValidAuthCookies(): Boolean {
        val raw = getEffectiveCookies()
        return extractCookieValue(raw, "SAPISID") != null ||
            extractCookieValue(raw, "__Secure-3PAPISID") != null
    }

    private fun getEffectiveCookies(): String {
        val live = runCatching {
            CookieManager.getInstance().getCookie(YOUTUBE_ORIGIN).orEmpty()
        }.getOrDefault("")
        val saved = getStoredCookies()
        return when {
            live.contains("SAPISID=") || live.contains("__Secure-3PAPISID=") -> {
                if (live != saved && live.isNotBlank()) {
                    prefs.edit().putString(KEY_COOKIES, live).apply()
                }
                live
            }
            saved.isNotBlank() -> saved
            else -> live
        }
    }

    private fun getActivePageId(): String = prefs.getString(KEY_SELECTED_PAGE_ID, "").orEmpty()

    private fun getActiveAuthUser(): String = prefs.getString(KEY_SELECTED_AUTH_USER, "0").orEmpty().ifBlank { "0" }

    private fun loadAccountInfo(): YouTubeAccountInfo {
        val connected = prefs.getBoolean(KEY_CONNECTED, false) && hasValidAuthCookies()
        if (!connected) return YouTubeAccountInfo()
        val channels = decodeChannelsJson(prefs.getString(KEY_CHANNELS_JSON, "").orEmpty())
        val pageId = getActivePageId()
        val authUser = getActiveAuthUser()
        return YouTubeAccountInfo(
            isConnected = true,
            displayName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty(),
            handle = prefs.getString(KEY_HANDLE, "").orEmpty(),
            avatarUrl = prefs.getString(KEY_AVATAR_URL, "").orEmpty(),
            channelUrl = prefs.getString(KEY_CHANNEL_URL, "").orEmpty(),
            selectedPageId = pageId,
            selectedAuthUser = authUser,
            availableChannels = channels,
            lastSyncedAtMs = prefs.getLong(KEY_LAST_SYNCED_MS, 0L)
        )
    }

    private fun persistAccountInfo(info: YouTubeAccountInfo) {
        prefs.edit()
            .putBoolean(KEY_CONNECTED, info.isConnected)
            .putString(KEY_DISPLAY_NAME, info.displayName)
            .putString(KEY_HANDLE, info.handle)
            .putString(KEY_AVATAR_URL, info.avatarUrl)
            .putString(KEY_CHANNEL_URL, info.channelUrl)
            .putString(KEY_SELECTED_PAGE_ID, info.selectedPageId)
            .putString(KEY_SELECTED_AUTH_USER, info.selectedAuthUser.ifBlank { "0" })
            .putString(KEY_CHANNELS_JSON, encodeChannelsJson(info.availableChannels))
            .putLong(KEY_LAST_SYNCED_MS, info.lastSyncedAtMs)
            .apply()
        _accountInfo.value = info
    }

    suspend fun saveCookiesAndFetchAccount(cookieHeader: String): Result<YouTubeAccountInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleaned = cookieHeader.trim()
                require(cleaned.isNotBlank()) { "No YouTube session cookies captured." }
                prefs.edit().putString(KEY_COOKIES, cleaned).apply()
                ensureWebClientConfig(cleaned)
                val menuJson = postInnertube("account/account_menu", JSONObject(), requireAuth = true)
                    ?: error("Could not reach your YouTube account menu.")

                val parsed = parseAccountMenu(menuJson)
                var resolvedChannelUrl = parsed.channelUrl
                if (resolvedChannelUrl.isBlank()) {
                    resolvedChannelUrl = resolveOwnChannelUrlFromBrowse()
                }
                val channels = fetchAvailableChannelsInternal(
                    fallbackName = parsed.displayName,
                    fallbackHandle = parsed.handle,
                    fallbackAvatar = parsed.avatarUrl
                )
                val finalInfo = parsed.copy(
                    isConnected = true,
                    displayName = parsed.displayName.ifBlank { "YouTube Account" },
                    channelUrl = resolvedChannelUrl,
                    selectedPageId = getActivePageId(),
                    selectedAuthUser = getActiveAuthUser(),
                    availableChannels = channels,
                    lastSyncedAtMs = System.currentTimeMillis()
                )
                persistAccountInfo(finalInfo)
                finalInfo
            }
        }

    suspend fun switchChannel(channel: YouTubeChannelOption): Result<YouTubeAccountInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!hasValidAuthCookies()) error("Sign in to YouTube first")
                prefs.edit()
                    .putString(KEY_SELECTED_PAGE_ID, channel.pageId)
                    .putString(KEY_SELECTED_AUTH_USER, channel.authUser.ifBlank { "0" })
                    .apply()

                val menuJson = postInnertube("account/account_menu", JSONObject(), requireAuth = true)
                val parsed = menuJson?.let { parseAccountMenu(it) }
                var resolvedChannelUrl = parsed?.channelUrl.orEmpty()
                if (resolvedChannelUrl.isBlank()) {
                    resolvedChannelUrl = resolveOwnChannelUrlFromBrowse()
                }
                val currentList = _accountInfo.value.availableChannels.map {
                    it.copy(isSelected = it.id == channel.id)
                }
                val info = YouTubeAccountInfo(
                    isConnected = true,
                    displayName = parsed?.displayName?.ifBlank { channel.displayName } ?: channel.displayName,
                    handle = parsed?.handle?.ifBlank { channel.handle } ?: channel.handle,
                    avatarUrl = parsed?.avatarUrl?.ifBlank { channel.avatarUrl } ?: channel.avatarUrl,
                    channelUrl = resolvedChannelUrl,
                    selectedPageId = channel.pageId,
                    selectedAuthUser = channel.authUser.ifBlank { "0" },
                    availableChannels = currentList,
                    lastSyncedAtMs = System.currentTimeMillis()
                )
                persistAccountInfo(info)
                info
            }
        }

    suspend fun discoverChannelsIfNeeded(): List<YouTubeChannelOption> = withContext(Dispatchers.IO) {
        val current = _accountInfo.value
        if (!current.isConnected || !hasValidAuthCookies()) return@withContext emptyList()
        val refreshed = fetchAvailableChannelsInternal(
            fallbackName = current.displayName,
            fallbackHandle = current.handle,
            fallbackAvatar = current.avatarUrl
        )
        if (refreshed.isNotEmpty()) {
            persistAccountInfo(current.copy(availableChannels = refreshed))
        }
        refreshed
    }

    private fun fetchAvailableChannelsInternal(
        fallbackName: String,
        fallbackHandle: String,
        fallbackAvatar: String
    ): List<YouTubeChannelOption> {
        val collected = linkedMapOf<String, YouTubeChannelOption>()

        // 1. Desktop accounts_list without X-Goog-PageId override so owner + brand channels return
        val listResp = runCatching {
            postInnertube(
                endpoint = "account/accounts_list",
                payload = JSONObject()
                    .put("requestType", "ACCOUNTS_LIST_REQUEST_TYPE_CHANNEL_SWITCHER")
                    .put(
                        "accountReadMask",
                        JSONObject()
                            .put("returnOwner", true)
                            .put("returnBrandAccounts", true)
                            .put("returnPersonaAccounts", true)
                    ),
                requireAuth = true,
                omitPageId = true
            )
        }.getOrNull()
        if (listResp != null) {
            collectAccountItems(listResp, collected, defaultAuthUser = getActiveAuthUser())
        }

        // 2. Desktop channel_switcher HTML payload (captures brand channels & delegated IDs)
        if (collected.size <= 1) {
            val switcherHtml = fetchUrlText(
                "$YOUTUBE_ORIGIN/channel_switcher?app=desktop&persist_app=1&next=%2F&hl=en",
                withCookies = true
            )
            val initJson = switcherHtml?.let {
                extractJsonObjectAfterMarker(it, "var ytInitialData = ")
                    ?: extractJsonObjectAfterMarker(it, "ytInitialData = ")
            }
            if (initJson != null) {
                collectAccountItems(initJson, collected, defaultAuthUser = getActiveAuthUser())
            }
        }

        // 3. Multi-login Google authuser slots (authuser=0, 1, 2)
        for (slot in listOf("0", "1", "2")) {
            val menu = runCatching {
                postInnertube(
                    endpoint = "account/account_menu",
                    payload = JSONObject(),
                    requireAuth = true,
                    authUserOverride = slot,
                    omitPageId = true
                )
            }.getOrNull() ?: continue
            val parsed = parseAccountMenu(menu)
            if (parsed.displayName.isNotBlank()) {
                val alreadyExists = collected.values.any {
                    it.displayName.equals(parsed.displayName, ignoreCase = true) &&
                        it.handle.equals(parsed.handle, ignoreCase = true)
                }
                if (!alreadyExists) {
                    val key = "auth_${slot}_${parsed.displayName}"
                    collected[key] = YouTubeChannelOption(
                        id = key,
                        displayName = parsed.displayName,
                        handle = parsed.handle,
                        avatarUrl = parsed.avatarUrl,
                        pageId = "",
                        authUser = slot,
                        isSelected = slot == getActiveAuthUser() && getActivePageId().isBlank()
                    )
                }
            }
        }

        val pageId = getActivePageId()
        val authUser = getActiveAuthUser()
        val result = collected.values.map { item ->
            val selected = when {
                pageId.isNotBlank() -> item.pageId == pageId
                else -> item.isSelected || (item.pageId.isBlank() && item.authUser == authUser)
            }
            item.copy(isSelected = selected)
        }.toMutableList()

        if (result.isEmpty() && fallbackName.isNotBlank()) {
            result += YouTubeChannelOption(
                id = "default_0",
                displayName = fallbackName,
                handle = fallbackHandle,
                avatarUrl = fallbackAvatar,
                pageId = pageId,
                authUser = authUser,
                isSelected = true
            )
        }
        return result
    }

    private fun collectAccountItems(
        node: Any?,
        out: MutableMap<String, YouTubeChannelOption>,
        defaultAuthUser: String = "0"
    ) {
        when (node) {
            is JSONObject -> {
                val renderer = node.optJSONObject("accountItemRenderer")
                if (renderer != null) {
                    val name = renderer.optJSONObject("accountName")?.let { readTextObj(it) }.orEmpty().trim()
                    val byline = renderer.optJSONObject("accountByline")?.let { readTextObj(it) }.orEmpty().trim()
                    val avatar = renderer.optJSONObject("accountPhoto")?.let { bestThumbnail(it) }.orEmpty()
                    val isSelected = renderer.optBoolean("isSelected", false)

                    var pageId = ""
                    var authUser = defaultAuthUser
                    val tokens = renderer.optJSONObject("serviceEndpoint")
                        ?.optJSONObject("selectActiveIdentityEndpoint")
                        ?.optJSONArray("supportedTokens")
                    if (tokens != null) {
                        for (t in 0 until tokens.length()) {
                            val tokObj = tokens.optJSONObject(t) ?: continue
                            val pTok = tokObj.optJSONObject("pageIdToken")?.optString("pageId")
                            if (!pTok.isNullOrBlank()) pageId = pTok
                            val delegTok = tokObj.optJSONObject("datasyncIdToken")?.optString("datasyncIdToken")
                            if (pageId.isBlank() && !delegTok.isNullOrBlank() && delegTok.contains("||")) {
                                val candidate = delegTok.substringAfter("||").trim()
                                if (candidate.all(Char::isDigit) && candidate.length > 8) {
                                    pageId = candidate
                                }
                            }
                            val uTok = tokObj.optJSONObject("accountSigninToken")?.optString("signinUrl")
                            if (!uTok.isNullOrBlank()) {
                                val au = runCatching { Uri.parse(uTok).getQueryParameter("authuser") }.getOrNull()
                                if (!au.isNullOrBlank()) authUser = au
                            }
                        }
                    }
                    // Also check direct channelSwitcher select endpoint / pageId inside navigationEndpoint
                    val navPageId = findStringValue(renderer, "pageId")
                    if (pageId.isBlank() && !navPageId.isNullOrBlank()) {
                        pageId = navPageId
                    }

                    if (name.isNotBlank()) {
                        val key = "${pageId}_${authUser}_$name"
                        out.putIfAbsent(
                            key,
                            YouTubeChannelOption(
                                id = key,
                                displayName = name,
                                handle = byline,
                                avatarUrl = avatar,
                                pageId = pageId,
                                authUser = authUser,
                                isSelected = isSelected
                            )
                        )
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectAccountItems(node.opt(keys.next()), out, defaultAuthUser)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectAccountItems(node.opt(i), out, defaultAuthUser)
                }
            }
        }
    }

    private fun encodeChannelsJson(list: List<YouTubeChannelOption>): String {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("displayName", c.displayName)
                    .put("handle", c.handle)
                    .put("avatarUrl", c.avatarUrl)
                    .put("pageId", c.pageId)
                    .put("authUser", c.authUser)
                    .put("isSelected", c.isSelected)
            )
        }
        return arr.toString()
    }

    private fun decodeChannelsJson(raw: String): List<YouTubeChannelOption> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        YouTubeChannelOption(
                            id = o.optString("id"),
                            displayName = o.optString("displayName"),
                            handle = o.optString("handle"),
                            avatarUrl = o.optString("avatarUrl"),
                            pageId = o.optString("pageId"),
                            authUser = o.optString("authUser", "0"),
                            isSelected = o.optBoolean("isSelected", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun refreshAccountInfo(): Result<YouTubeAccountInfo> = withContext(Dispatchers.IO) {
        val cookies = getEffectiveCookies()
        if (cookies.isBlank() || !hasValidAuthCookies()) {
            Result.failure(IllegalStateException("Not signed in to YouTube"))
        } else {
            saveCookiesAndFetchAccount(cookies)
        }
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        prefs.edit().clear().apply()
        _accountInfo.value = YouTubeAccountInfo()
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
    }

    suspend fun fetchWebSubscriptions(): Result<List<YouTubeSubscriptionEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().put("browseId", "FEchannels")
                val json = postInnertube("browse", payload, requireAuth = true)
                    ?: error("Failed to fetch YouTube subscriptions.")
                val entries = linkedMapOf<String, YouTubeSubscriptionEntry>()
                collectChannelRenderers(json, entries)
                entries.values.toList()
            }
        }

    /**
     * Fetches personalized YouTube Shorts video IDs using the signed-in user's cookies
     * and active channel selection (FEwhat_to_watch Shorts shelf + /shorts reel seed).
     */
    suspend fun fetchPersonalizedHomeShortIds(): List<String> = withContext(Dispatchers.IO) {
        if (!hasValidAuthCookies()) return@withContext emptyList()
        val ids = linkedSetOf<String>()
        runCatching {
            val homeJson = postInnertube(
                endpoint = "browse",
                payload = JSONObject().put("browseId", "FEwhat_to_watch"),
                requireAuth = true
            )
            if (homeJson != null) {
                collectShortVideoIds(homeJson, ids)
            }
        }
        if (ids.size < 16) {
            runCatching {
                val shortsHtml = fetchUrlText("$YOUTUBE_ORIGIN/shorts?hl=en", withCookies = true).orEmpty()
                Regex(""""reelWatchEndpoint"\s*:\s*\{\s*"videoId"\s*:\s*"([A-Za-z0-9_-]{11})"""")
                    .findAll(shortsHtml)
                    .forEach { m -> ids.add(m.groupValues[1]) }
                Regex("""/shorts/([A-Za-z0-9_-]{11})""")
                    .findAll(shortsHtml)
                    .forEach { m -> ids.add(m.groupValues[1]) }
            }
        }
        ids.toList().take(30)
    }

    private fun collectShortVideoIds(node: Any?, out: MutableSet<String>) {
        if (out.size >= 40 || node == null) return
        when (node) {
            is JSONObject -> {
                val reelEndpoint = node.optJSONObject("reelWatchEndpoint")
                val reelVid = reelEndpoint?.optString("videoId").orEmpty()
                if (reelVid.length == 11) {
                    out.add(reelVid)
                }
                val lockupEntityId = node.optJSONObject("shortsLockupViewModel")
                    ?.optJSONObject("onTap")
                    ?.optJSONObject("innertubeCommand")
                    ?.optJSONObject("reelWatchEndpoint")
                    ?.optString("videoId")
                    .orEmpty()
                if (lockupEntityId.length == 11) {
                    out.add(lockupEntityId)
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectShortVideoIds(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectShortVideoIds(node.opt(i), out)
                }
            }
        }
    }

    suspend fun setLikeStatus(videoUrl: String, like: Boolean): WebActionResult =
        withContext(Dispatchers.IO) {
            if (!hasValidAuthCookies()) {
                return@withContext WebActionResult.Error("Sign in to YouTube first", needsAuth = true)
            }
            val videoId = extractVideoId(videoUrl)
                ?: return@withContext WebActionResult.Error("Invalid video link")
            val endpoint = if (like) "like/like" else "like/removelike"
            val body = JSONObject().put("target", JSONObject().put("videoId", videoId))
            val resp = runCatching { postInnertube(endpoint, body, requireAuth = true) }.getOrNull()
            if (resp != null) WebActionResult.Success
            else WebActionResult.Error("Could not sync like with YouTube")
        }

    suspend fun setSubscriptionStatus(channelUrlOrId: String, subscribe: Boolean): WebActionResult =
        withContext(Dispatchers.IO) {
            if (!hasValidAuthCookies()) {
                return@withContext WebActionResult.Error("Sign in to YouTube first", needsAuth = true)
            }
            val channelId = resolveChannelId(channelUrlOrId)
                ?: return@withContext WebActionResult.Error("Could not resolve channel ID")
            val endpoint = if (subscribe) "subscription/subscribe" else "subscription/unsubscribe"
            val body = JSONObject().put("channelIds", JSONArray().put(channelId))
            val resp = runCatching { postInnertube(endpoint, body, requireAuth = true) }.getOrNull()
            if (resp != null) WebActionResult.Success
            else WebActionResult.Error("Could not update YouTube subscription")
        }

    suspend fun fetchLiveChatPage(
        videoUrl: String,
        continuation: String? = null,
        isReplayHint: Boolean = false
    ): Result<LiveChatPage> = withContext(Dispatchers.IO) {
        runCatching {
            val videoId = extractVideoId(videoUrl) ?: error("Invalid video link")
            if (continuation == null) {
                val html = fetchUrlText("$YOUTUBE_ORIGIN/watch?v=$videoId&hl=en", withCookies = true)
                    ?: error("Could not load watch page for live chat.")
                extractClientConfigFromHtml(html)
                val initialData = extractJsonObjectAfterMarker(html, "var ytInitialData = ")
                    ?: extractJsonObjectAfterMarker(html, "ytInitialData = ")
                    ?: error("Live chat unavailable for this stream.")
                val initToken = findFirstContinuationToken(initialData)
                    ?: return@runCatching LiveChatPage(
                        messages = emptyList(),
                        continuation = null,
                        isAvailable = false
                    )
                val endpoint = if (initToken.isReplay) {
                    "live_chat/get_live_chat_replay"
                } else {
                    "live_chat/get_live_chat"
                }
                val resp = postInnertube(
                    endpoint = endpoint,
                    payload = JSONObject().put("continuation", initToken.token),
                    requireAuth = hasValidAuthCookies()
                ) ?: error("Could not load live chat messages.")
                parseLiveChatResponse(resp, initToken.isReplay)
            } else {
                val endpoint = if (isReplayHint) {
                    "live_chat/get_live_chat_replay"
                } else {
                    "live_chat/get_live_chat"
                }
                val resp = postInnertube(
                    endpoint = endpoint,
                    payload = JSONObject().put("continuation", continuation),
                    requireAuth = hasValidAuthCookies()
                ) ?: error("Could not refresh live chat.")
                parseLiveChatResponse(resp, isReplayHint)
            }
        }
    }

    suspend fun sendLiveChatMessage(
        videoUrl: String,
        messageText: String,
        sendParamsHint: String?
    ): WebActionResult = withContext(Dispatchers.IO) {
        val text = messageText.trim()
        if (text.isBlank()) return@withContext WebActionResult.Error("Message cannot be empty")
        if (!hasValidAuthCookies()) {
            return@withContext WebActionResult.Error("Sign in with YouTube to chat live", needsAuth = true)
        }
        val params = sendParamsHint?.takeIf { it.isNotBlank() }
            ?: runCatching { fetchLiveChatPage(videoUrl).getOrNull()?.sendParams }.getOrNull()
        if (params.isNullOrBlank()) {
            return@withContext WebActionResult.Error("Live chat composer is disabled or slow-mode locked for this stream")
        }
        val payload = JSONObject()
            .put("params", params)
            .put("clientMessageId", "pixcletube-${UUID.randomUUID()}")
            .put(
                "richMessage",
                JSONObject().put(
                    "textSegments",
                    JSONArray().put(JSONObject().put("text", text))
                )
            )
        val resp = runCatching { postInnertube("live_chat/send_message", payload, requireAuth = true) }.getOrNull()
        if (resp != null && !resp.has("error")) WebActionResult.Success
        else WebActionResult.Error("Failed to send chat message")
    }

    suspend fun postVideoComment(videoUrl: String, commentText: String): WebActionResult =
        withContext(Dispatchers.IO) {
            val text = commentText.trim()
            if (text.isBlank()) return@withContext WebActionResult.Error("Comment cannot be empty")
            if (!hasValidAuthCookies()) {
                return@withContext WebActionResult.Error("Sign in with YouTube to comment", needsAuth = true)
            }
            val videoId = extractVideoId(videoUrl)
                ?: return@withContext WebActionResult.Error("Invalid video link")

            val nextResp = runCatching {
                postInnertube("next", JSONObject().put("videoId", videoId), requireAuth = true)
            }.getOrNull()
            var createParams = nextResp?.let { findStringValue(it, "createCommentParams") }

            if (createParams.isNullOrBlank()) {
                // Trigger comment section continuation if needed
                val commentCont = nextResp?.let { findCommentsContinuation(it) }
                if (!commentCont.isNullOrBlank()) {
                    val commentsResp = runCatching {
                        postInnertube("next", JSONObject().put("continuation", commentCont), requireAuth = true)
                    }.getOrNull()
                    createParams = commentsResp?.let { findStringValue(it, "createCommentParams") }
                }
            }

            if (createParams.isNullOrBlank()) {
                return@withContext WebActionResult.Error("Comments are turned off or require channel creation on YouTube")
            }

            val payload = JSONObject()
                .put("createCommentParams", createParams)
                .put("commentText", text)
            val resp = runCatching { postInnertube("comment/create_comment", payload, requireAuth = true) }.getOrNull()
            if (resp != null && !resp.has("error")) WebActionResult.Success
            else WebActionResult.Error("Could not post comment to YouTube")
        }

    private fun resolveOwnChannelUrlFromBrowse(): String {
        val libResp = runCatching {
            postInnertube("browse", JSONObject().put("browseId", "FElibrary"), requireAuth = true)
        }.getOrNull()
        val channelId = libResp?.let { findOwnChannelId(it) }
        return if (!channelId.isNullOrBlank()) "$YOUTUBE_ORIGIN/channel/$channelId" else ""
    }

    private fun resolveChannelId(channelUrlOrId: String): String? {
        val trimmed = channelUrlOrId.trim()
        if (trimmed.startsWith("UC") && trimmed.length >= 20 && !trimmed.contains("/")) {
            return trimmed
        }
        val marker = "/channel/"
        val idx = trimmed.indexOf(marker)
        if (idx >= 0) {
            val rest = trimmed.substring(idx + marker.length).substringBefore('/').substringBefore('?')
            if (rest.startsWith("UC")) return rest
        }
        val html = fetchUrlText(trimmed, withCookies = false) ?: return null
        val regex = Regex("""itemprop="identifier"\s+content="(UC[^"]+)"""")
        val match = regex.find(html) ?: Regex(""""externalId":"(UC[^"]+)"""").find(html)
        return match?.groupValues?.getOrNull(1)
    }

    private fun ensureWebClientConfig(cookies: String) {
        if (!cachedApiKey.isNullOrBlank() && !cachedClientVersion.isNullOrBlank()) return
        val html = fetchUrlText("$YOUTUBE_ORIGIN/?hl=en", withCookies = cookies.isNotBlank()) ?: return
        extractClientConfigFromHtml(html)
    }

    private fun extractClientConfigFromHtml(html: String) {
        val keyMatch = Regex(""""INNERTUBE_API_KEY":"([^"]+)"""").find(html)
        val verMatch = Regex(""""INNERTUBE_CLIENT_VERSION":"([^"]+)"""").find(html)
        if (keyMatch != null) cachedApiKey = keyMatch.groupValues[1]
        if (verMatch != null) cachedClientVersion = verMatch.groupValues[1]
    }

    private fun fetchUrlText(url: String, withCookies: Boolean): String? {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", OkHttpDownloader.DEFAULT_USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.9")
        if (withCookies) {
            val cookies = getEffectiveCookies()
            if (cookies.isNotBlank()) reqBuilder.header("Cookie", cookies)
        }
        return runCatching {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        }.getOrNull()
    }

    private fun postInnertube(
        endpoint: String,
        payload: JSONObject,
        requireAuth: Boolean,
        authUserOverride: String? = null,
        omitPageId: Boolean = false
    ): JSONObject? {
        val cookies = getEffectiveCookies()
        if (requireAuth && cookies.isBlank()) return null
        ensureWebClientConfig(cookies)

        val apiKey = cachedApiKey
        val url = if (!apiKey.isNullOrBlank()) {
            "$YOUTUBE_ORIGIN/youtubei/v1/$endpoint?key=$apiKey&prettyPrint=false"
        } else {
            "$YOUTUBE_ORIGIN/youtubei/v1/$endpoint?prettyPrint=false"
        }

        val clientObj = JSONObject()
            .put("clientName", "WEB")
            .put("clientVersion", cachedClientVersion ?: FALLBACK_CLIENT_VERSION)
            .put("hl", "en")
            .put("gl", regionCode)
        val bodyJson = JSONObject(payload.toString())
            .put("context", JSONObject().put("client", clientObj))

        val reqBuilder = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", OkHttpDownloader.DEFAULT_USER_AGENT)
            .header("Content-Type", "application/json")
            .header("Origin", YOUTUBE_ORIGIN)
            .header("Referer", "$YOUTUBE_ORIGIN/")
            .header("X-Origin", YOUTUBE_ORIGIN)
            .header("X-Youtube-Client-Name", "1")
            .header("X-Youtube-Client-Version", cachedClientVersion ?: FALLBACK_CLIENT_VERSION)

        if (cookies.isNotBlank()) {
            reqBuilder.header("Cookie", cookies)
            buildSapisidAuthHeader(cookies)?.let { auth ->
                reqBuilder.header("Authorization", auth)
                reqBuilder.header("X-Goog-AuthUser", authUserOverride ?: getActiveAuthUser())
                val pageId = getActivePageId()
                if (!omitPageId && pageId.isNotBlank()) {
                    reqBuilder.header("X-Goog-PageId", pageId)
                }
            }
        }

        return runCatching {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    Log.w(TAG, "youtubei/$endpoint failed HTTP ${resp.code}: ${text.take(240)}")
                    return@use null
                }
                JSONObject(text)
            }
        }.getOrNull()
    }

    private fun buildSapisidAuthHeader(cookies: String): String? {
        val sapisid = extractCookieValue(cookies, "SAPISID")
            ?: extractCookieValue(cookies, "__Secure-3PAPISID")
            ?: return null
        val ts = System.currentTimeMillis() / 1000L
        val digest = MessageDigest.getInstance("SHA-1")
            .digest("$ts $sapisid $YOUTUBE_ORIGIN".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${ts}_$digest"
    }

    private fun extractCookieValue(cookieHeader: String, name: String): String? {
        if (cookieHeader.isBlank()) return null
        val targetPrefix = "$name="
        return cookieHeader.split(';')
            .asSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith(targetPrefix) }
            ?.substring(targetPrefix.length)
            ?.takeIf { it.isNotBlank() }
    }

    private fun parseAccountMenu(root: JSONObject): YouTubeAccountInfo {
        val header = findJsonObject(root, "activeAccountHeaderRenderer")
        val name = header?.optJSONObject("accountName")?.let { readTextObj(it) }.orEmpty()
        val handle = header?.optJSONObject("channelHandle")?.let { readTextObj(it) }.orEmpty()
        val avatar = header?.optJSONObject("accountPhoto")?.let { bestThumbnail(it) }.orEmpty()
        val ownChannelId = findOwnChannelId(root)
        val channelUrl = when {
            !ownChannelId.isNullOrBlank() -> "$YOUTUBE_ORIGIN/channel/$ownChannelId"
            handle.startsWith("@") -> "$YOUTUBE_ORIGIN/$handle"
            else -> ""
        }
        return YouTubeAccountInfo(
            isConnected = true,
            displayName = name,
            handle = handle,
            avatarUrl = avatar,
            channelUrl = channelUrl
        )
    }

    private fun collectChannelRenderers(
        node: Any?,
        out: MutableMap<String, YouTubeSubscriptionEntry>
    ) {
        when (node) {
            is JSONObject -> {
                val renderer = node.optJSONObject("channelRenderer")
                    ?: node.optJSONObject("gridChannelRenderer")
                if (renderer != null) {
                    val channelId = renderer.optString("channelId").trim()
                    val title = renderer.optJSONObject("title")?.let { readTextObj(it) }.orEmpty().trim()
                    if (channelId.isNotBlank() && title.isNotBlank()) {
                        val url = "$YOUTUBE_ORIGIN/channel/$channelId"
                        val avatar = renderer.optJSONObject("thumbnail")?.let { bestThumbnail(it) }.orEmpty()
                        out.putIfAbsent(
                            url,
                            YouTubeSubscriptionEntry(
                                channelUrl = url,
                                channelName = title,
                                avatarUrl = avatar
                            )
                        )
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectChannelRenderers(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectChannelRenderers(node.opt(i), out)
                }
            }
        }
    }

    private data class ChatContinuationToken(val token: String, val isReplay: Boolean)

    private fun findFirstContinuationToken(initialData: JSONObject): ChatContinuationToken? {
        val liveChat = findJsonObject(initialData, "liveChatRenderer") ?: return null
        val isReplay = liveChat.optBoolean("isReplay", false)
        val continuations = liveChat.optJSONArray("continuations") ?: return null
        for (i in 0 until continuations.length()) {
            val item = continuations.optJSONObject(i) ?: continue
            val token = item.optJSONObject("reloadContinuationData")?.optString("continuation")
                ?: item.optJSONObject("invalidationContinuationData")?.optString("continuation")
                ?: item.optJSONObject("timedContinuationData")?.optString("continuation")
                ?: item.optJSONObject("liveChatReplayContinuationData")?.optString("continuation")
            if (!token.isNullOrBlank()) {
                return ChatContinuationToken(token = token, isReplay = isReplay)
            }
        }
        return null
    }

    private fun parseLiveChatResponse(root: JSONObject, isReplayHint: Boolean): LiveChatPage {
        val contContents = root.optJSONObject("continuationContents")
        val liveChatCont = contContents?.optJSONObject("liveChatContinuation")
            ?: return LiveChatPage(emptyList(), continuation = null, isReplay = isReplayHint, isAvailable = false)

        val messages = mutableListOf<LiveChatMessage>()
        val actions = liveChatCont.optJSONArray("actions")
        if (actions != null) {
            for (i in 0 until actions.length()) {
                val actionObj = actions.optJSONObject(i) ?: continue
                val addChatAction = actionObj.optJSONObject("addChatItemAction")
                    ?: actionObj.optJSONObject("replayChatItemAction")
                        ?.optJSONArray("actions")
                        ?.optJSONObject(0)
                        ?.optJSONObject("addChatItemAction")
                    ?: continue
                val item = addChatAction.optJSONObject("item") ?: continue

                val textRenderer = item.optJSONObject("liveChatTextMessageRenderer")
                val paidRenderer = item.optJSONObject("liveChatPaidMessageRenderer")
                val stickerRenderer = item.optJSONObject("liveChatPaidStickerRenderer")
                val membershipRenderer = item.optJSONObject("liveChatMembershipItemRenderer")
                val giftRenderer = item.optJSONObject("liveChatSponsorshipsGiftPurchaseAnnouncementRenderer")
                val engagementRenderer = item.optJSONObject("liveChatViewerEngagementMessageRenderer")

                val messageKind: LiveChatMessageKind
                val target: JSONObject
                var badgeSource: JSONObject
                var author: String
                var avatar: String
                var amountText = ""
                var messageText: String

                when {
                    textRenderer != null -> {
                        messageKind = LiveChatMessageKind.CHAT
                        target = textRenderer
                        badgeSource = textRenderer
                        author = textRenderer.optJSONObject("authorName")?.let { readTextObj(it) }.orEmpty()
                        avatar = textRenderer.optJSONObject("authorPhoto")?.let { bestThumbnail(it) }.orEmpty()
                        messageText = textRenderer.optJSONObject("message")?.let { readTextObj(it) }.orEmpty().trim()
                    }
                    paidRenderer != null -> {
                        messageKind = LiveChatMessageKind.SUPER_CHAT
                        target = paidRenderer
                        badgeSource = paidRenderer
                        author = paidRenderer.optJSONObject("authorName")?.let { readTextObj(it) }.orEmpty()
                        avatar = paidRenderer.optJSONObject("authorPhoto")?.let { bestThumbnail(it) }.orEmpty()
                        amountText = paidRenderer.optJSONObject("purchaseAmountText")?.let { readTextObj(it) }.orEmpty().trim()
                        messageText = paidRenderer.optJSONObject("message")?.let { readTextObj(it) }.orEmpty().trim()
                            .ifBlank { if (amountText.isNotBlank()) "Super Chat" else "" }
                    }
                    stickerRenderer != null -> {
                        messageKind = LiveChatMessageKind.SUPER_STICKER
                        target = stickerRenderer
                        badgeSource = stickerRenderer
                        author = stickerRenderer.optJSONObject("authorName")?.let { readTextObj(it) }.orEmpty()
                        avatar = stickerRenderer.optJSONObject("authorPhoto")?.let { bestThumbnail(it) }.orEmpty()
                        amountText = stickerRenderer.optJSONObject("purchaseAmountText")?.let { readTextObj(it) }.orEmpty().trim()
                        messageText = stickerRenderer.optJSONObject("sticker")
                            ?.optJSONObject("accessibility")
                            ?.optJSONObject("accessibilityData")
                            ?.optString("label")
                            .orEmpty()
                            .ifBlank { "Super Sticker" }
                    }
                    membershipRenderer != null -> {
                        messageKind = LiveChatMessageKind.MEMBERSHIP
                        target = membershipRenderer
                        badgeSource = membershipRenderer
                        author = membershipRenderer.optJSONObject("authorName")?.let { readTextObj(it) }.orEmpty()
                        avatar = membershipRenderer.optJSONObject("authorPhoto")?.let { bestThumbnail(it) }.orEmpty()
                        val subHeader = membershipRenderer.optJSONObject("headerSubtext")?.let { readTextObj(it) }.orEmpty()
                        val primaryHeader = membershipRenderer.optJSONObject("headerPrimaryText")?.let { readTextObj(it) }.orEmpty()
                        val body = membershipRenderer.optJSONObject("message")?.let { readTextObj(it) }.orEmpty()
                        amountText = if (primaryHeader.isNotBlank()) "MEMBER" else "NEW MEMBER"
                        messageText = listOf(primaryHeader, subHeader, body)
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")
                            .ifBlank { "Joined membership" }
                    }
                    giftRenderer != null -> {
                        messageKind = LiveChatMessageKind.GIFT
                        target = giftRenderer
                        val hdr = giftRenderer.optJSONObject("header")?.optJSONObject("liveChatSponsorshipsHeaderRenderer")
                            ?: continue
                        badgeSource = hdr
                        author = hdr.optJSONObject("authorName")?.let { readTextObj(it) }.orEmpty()
                        avatar = hdr.optJSONObject("authorPhoto")?.let { bestThumbnail(it) }.orEmpty()
                        amountText = "GIFT"
                        messageText = hdr.optJSONObject("primaryText")?.let { readTextObj(it) }.orEmpty()
                            .ifBlank { "Gifted memberships" }
                    }
                    engagementRenderer != null -> {
                        messageKind = LiveChatMessageKind.SYSTEM
                        target = engagementRenderer
                        badgeSource = engagementRenderer
                        author = "YouTube"
                        avatar = ""
                        messageText = engagementRenderer.optJSONObject("message")?.let { readTextObj(it) }.orEmpty().trim()
                    }
                    else -> continue
                }

                val id = target.optString("id").ifBlank { UUID.randomUUID().toString() }
                if (author.isBlank() || messageText.isBlank()) continue
                val tsText = target.optJSONObject("timestampText")?.let { readTextObj(it) }.orEmpty()

                var isOwner = false
                var isMod = false
                var isVerified = false
                var isMember = messageKind == LiveChatMessageKind.MEMBERSHIP
                val badges = badgeSource.optJSONArray("authorBadges")
                if (badges != null) {
                    for (b in 0 until badges.length()) {
                        val badgeRenderer = badges.optJSONObject(b)
                            ?.optJSONObject("liveChatAuthorBadgeRenderer")
                            ?: continue
                        val iconType = badgeRenderer
                            .optJSONObject("icon")
                            ?.optString("iconType")
                            .orEmpty()
                        val tooltip = badgeRenderer.optString("tooltip")
                        when (iconType) {
                            "OWNER" -> isOwner = true
                            "MODERATOR" -> isMod = true
                            "VERIFIED" -> isVerified = true
                        }
                        if (badgeRenderer.has("customThumbnail") || tooltip.contains("member", ignoreCase = true)) {
                            isMember = true
                        }
                    }
                }
                messages += LiveChatMessage(
                    id = id,
                    authorName = author,
                    authorAvatarUrl = avatar,
                    messageText = messageText,
                    timestampText = tsText,
                    isAuthorOwner = isOwner,
                    isAuthorModerator = isMod,
                    isAuthorVerified = isVerified,
                    isAuthorMember = isMember,
                    messageKind = messageKind,
                    amountText = amountText
                )
            }
        }

        var topChatCont: String? = null
        var liveChatModeCont: String? = null
        val subMenuItems = liveChatCont
            .optJSONObject("header")
            ?.optJSONObject("liveChatHeaderRenderer")
            ?.optJSONObject("viewSelector")
            ?.optJSONObject("sortFilterSubMenuRenderer")
            ?.optJSONArray("subMenuItems")
        if (subMenuItems != null) {
            for (s in 0 until subMenuItems.length()) {
                val sub = subMenuItems.optJSONObject(s) ?: continue
                val title = sub.optString("title").lowercase()
                val tok = sub.optJSONObject("continuation")
                    ?.optJSONObject("reloadContinuationData")
                    ?.optString("continuation")
                    ?.takeIf { it.isNotBlank() }
                    ?: continue
                if (title.contains("top")) {
                    topChatCont = tok
                } else if (title.contains("live")) {
                    liveChatModeCont = tok
                }
            }
        }

        var nextCont: String? = null
        var timeoutMs = 2200L
        var isReplay = isReplayHint
        val continuations = liveChatCont.optJSONArray("continuations")
        if (continuations != null) {
            for (i in 0 until continuations.length()) {
                val c = continuations.optJSONObject(i) ?: continue
                val inv = c.optJSONObject("invalidationContinuationData")
                val timed = c.optJSONObject("timedContinuationData")
                val reload = c.optJSONObject("reloadContinuationData")
                val replay = c.optJSONObject("liveChatReplayContinuationData")
                when {
                    inv != null -> {
                        nextCont = inv.optString("continuation").takeIf { it.isNotBlank() }
                        timeoutMs = inv.optLong("timeoutMs", 2200L).coerceIn(1200L, 5000L)
                    }
                    timed != null -> {
                        nextCont = timed.optString("continuation").takeIf { it.isNotBlank() }
                        timeoutMs = timed.optLong("timeoutMs", 2200L).coerceIn(1200L, 5000L)
                    }
                    replay != null -> {
                        nextCont = replay.optString("continuation").takeIf { it.isNotBlank() }
                        timeoutMs = replay.optLong("timeUntilLastMessageMsec", 2500L).coerceIn(1500L, 5500L)
                        isReplay = true
                    }
                    reload != null -> {
                        nextCont = reload.optString("continuation").takeIf { it.isNotBlank() }
                    }
                }
                if (nextCont != null) break
            }
        }

        val sendParams = findJsonObject(liveChatCont, "sendLiveChatMessageEndpoint")
            ?.optString("params")
            ?.takeIf { it.isNotBlank() }

        return LiveChatPage(
            messages = messages,
            continuation = nextCont,
            sendParams = sendParams,
            timeoutMs = timeoutMs,
            isReplay = isReplay,
            isAvailable = true,
            topChatContinuation = topChatCont,
            liveChatContinuation = liveChatModeCont
        )
    }

    private fun findOwnChannelId(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                val browse = node.optJSONObject("browseEndpoint")
                if (browse != null) {
                    val id = browse.optString("browseId")
                    if (id.startsWith("UC") && id.length >= 20) return id
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = findOwnChannelId(node.opt(keys.next()))
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findOwnChannelId(node.opt(i))
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun findCommentsContinuation(root: JSONObject): String? {
        val header = findJsonObject(root, "commentsEntryPointHeaderRenderer")
            ?: findJsonObject(root, "itemSectionRenderer")
        return header?.let { findStringValue(it, "token") }
    }

    private fun findJsonObject(node: Any?, key: String): JSONObject? {
        when (node) {
            is JSONObject -> {
                node.optJSONObject(key)?.let { return it }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = findJsonObject(node.opt(keys.next()), key)
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findJsonObject(node.opt(i), key)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun findStringValue(node: Any?, key: String): String? {
        when (node) {
            is JSONObject -> {
                val direct = node.optString(key)
                if (direct.isNotBlank()) return direct
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = findStringValue(node.opt(keys.next()), key)
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findStringValue(node.opt(i), key)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun readTextObj(obj: JSONObject): String {
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) {
                val run = runs.optJSONObject(i) ?: continue
                val txt = run.optString("text")
                if (txt.isNotEmpty()) {
                    append(txt)
                } else {
                    val emoji = run.optJSONObject("emoji")
                    val shortcut = emoji?.optJSONArray("shortcuts")?.optString(0)
                    if (!shortcut.isNullOrBlank()) append(shortcut)
                }
            }
        }
    }

    private fun bestThumbnail(obj: JSONObject): String {
        val arr = obj.optJSONArray("thumbnails") ?: return ""
        var best = ""
        for (i in 0 until arr.length()) {
            val u = arr.optJSONObject(i)?.optString("url").orEmpty()
            if (u.isNotBlank()) {
                best = if (u.startsWith("//")) "https:$u" else u
            }
        }
        return best
    }

    private fun extractJsonObjectAfterMarker(html: String, marker: String): JSONObject? {
        val startIdx = html.indexOf(marker)
        if (startIdx < 0) return null
        val jsonStart = html.indexOf('{', startIdx + marker.length)
        if (jsonStart < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in jsonStart until html.length) {
            val c = html[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\' && inString) {
                escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') depth++
                else if (c == '}') {
                    depth--
                    if (depth == 0) {
                        return runCatching {
                            JSONObject(html.substring(jsonStart, i + 1))
                        }.getOrNull()
                    }
                }
            }
        }
        return null
    }

    companion object {
        private const val TAG = "YouTubeWebRepo"
        private const val PREFS_NAME = "glasstube_yt_web"
        private const val KEY_COOKIES = "yt_web_cookies"
        private const val KEY_CONNECTED = "yt_web_connected"
        private const val KEY_DISPLAY_NAME = "yt_web_display_name"
        private const val KEY_HANDLE = "yt_web_handle"
        private const val KEY_AVATAR_URL = "yt_web_avatar_url"
        private const val KEY_CHANNEL_URL = "yt_web_channel_url"
        private const val KEY_SELECTED_PAGE_ID = "yt_web_page_id"
        private const val KEY_SELECTED_AUTH_USER = "yt_web_auth_user"
        private const val KEY_CHANNELS_JSON = "yt_web_channels_json"
        private const val KEY_LAST_SYNCED_MS = "yt_web_last_synced_ms"

        const val YOUTUBE_ORIGIN = "https://www.youtube.com"
        private const val FALLBACK_CLIENT_VERSION = "2.20250201.00.00"

        fun extractVideoId(url: String): String? {
            if (url.isBlank()) return null
            val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
            uri.getQueryParameter("v")?.takeIf { it.isNotBlank() }?.let { return it }
            val segments = uri.pathSegments
            if (uri.host?.contains("youtu.be") == true && segments.isNotEmpty()) {
                return segments.firstOrNull()?.takeIf { it.isNotBlank() }
            }
            val liveIdx = segments.indexOfFirst { it == "live" || it == "embed" }
            if (liveIdx >= 0 && liveIdx + 1 < segments.size) {
                return segments[liveIdx + 1].takeIf { it.isNotBlank() }
            }
            return null
        }
    }
}
