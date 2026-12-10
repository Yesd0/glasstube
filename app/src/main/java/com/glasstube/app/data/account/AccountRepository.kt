package com.glasstube.app.data.account

import android.content.Context
import android.util.Base64
import com.glasstube.app.data.local.SubscriptionEntity
import com.glasstube.app.data.local.WatchHistoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class AccountSession(
    val username: String = "",
    val email: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val lastSyncedAt: Long = 0L
) {
    val isSignedIn: Boolean get() = username.isNotBlank()
}

data class AccountConfig(
    val websiteUrl: String = DEFAULT_WEBSITE_URL,
    val githubRepo: String = DEFAULT_GITHUB_REPO,
    val hasWriteToken: Boolean = false
) {
    companion object {
        const val DEFAULT_WEBSITE_URL = "https://yesd0.github.io/glasstube-web/"
        const val DEFAULT_GITHUB_REPO = "Yesd0/glasstube-web"
    }
}

data class RemoteAccountRecord(
    val username: String,
    val email: String,
    val displayName: String,
    val avatarUrl: String,
    val salt: String,
    val passwordHash: String,
    val subscriptions: List<SubscriptionEntity>,
    val watchHistory: List<WatchHistoryEntity>,
    val updatedAt: Long
)

data class AccountSyncOutcome(
    val session: AccountSession,
    val mergedSubscriptions: List<SubscriptionEntity>,
    val mergedHistory: List<WatchHistoryEntity>,
    val uploadedToGitHub: Boolean,
    val message: String
)

private data class FetchedHtmlDb(
    val fullHtml: String,
    val dbJson: JSONObject,
    val githubSha: String?,
    val fromGitHubApi: Boolean
)

/**
 * Authenticates GlassTube accounts directly against the GitHub Pages HTML database
 * (`index.html` `<script id="glasstube-accounts-db">`) using PBKDF2-HMAC-SHA256,
 * and syncs avatars, subscriptions, and watch history back to GitHub when a token is configured.
 */
class AccountRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    fun getConfig(): AccountConfig = AccountConfig(
        websiteUrl = prefs.getString(KEY_WEBSITE_URL, AccountConfig.DEFAULT_WEBSITE_URL)
            ?.ifBlank { AccountConfig.DEFAULT_WEBSITE_URL }
            ?: AccountConfig.DEFAULT_WEBSITE_URL,
        githubRepo = prefs.getString(KEY_GITHUB_REPO, AccountConfig.DEFAULT_GITHUB_REPO)
            ?.ifBlank { AccountConfig.DEFAULT_GITHUB_REPO }
            ?: AccountConfig.DEFAULT_GITHUB_REPO,
        hasWriteToken = !prefs.getString(KEY_GITHUB_TOKEN, "").isNullOrBlank()
    )

    fun saveConfig(websiteUrl: String, githubRepo: String, githubToken: String) {
        prefs.edit().apply {
            putString(
                KEY_WEBSITE_URL,
                websiteUrl.trim().ifBlank { AccountConfig.DEFAULT_WEBSITE_URL }
            )
            putString(
                KEY_GITHUB_REPO,
                githubRepo.trim().ifBlank { AccountConfig.DEFAULT_GITHUB_REPO }
            )
            if (githubToken.isNotBlank()) {
                putString(KEY_GITHUB_TOKEN, githubToken.trim())
            }
        }.apply()
    }

    fun clearToken() {
        prefs.edit().remove(KEY_GITHUB_TOKEN).apply()
    }

    fun getCurrentSession(): AccountSession = AccountSession(
        username = prefs.getString(KEY_USERNAME, "").orEmpty(),
        email = prefs.getString(KEY_EMAIL, "").orEmpty(),
        displayName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty(),
        avatarUrl = prefs.getString(KEY_AVATAR_URL, "").orEmpty(),
        lastSyncedAt = prefs.getLong(KEY_LAST_SYNCED, 0L)
    )

    fun signOut() {
        prefs.edit()
            .remove(KEY_USERNAME)
            .remove(KEY_EMAIL)
            .remove(KEY_DISPLAY_NAME)
            .remove(KEY_AVATAR_URL)
            .remove(KEY_LAST_SYNCED)
            .apply()
    }

    suspend fun signIn(
        identifier: String,
        password: String,
        localSubscriptions: List<SubscriptionEntity>,
        localHistory: List<WatchHistoryEntity>
    ): AccountSyncOutcome = withContext(Dispatchers.IO) {
        val cleanId = identifier.trim()
        require(cleanId.isNotEmpty()) { "Enter your username or email." }
        require(password.isNotEmpty()) { "Enter your password." }

        val fetched = fetchRemoteHtmlDb()
        val accountsArr = fetched.dbJson.optJSONArray("accounts") ?: JSONArray()
        val matchedIndex = findAccountIndex(accountsArr, cleanId, null)
        require(matchedIndex >= 0) {
            "No account found for \"$cleanId\" on ${getConfig().websiteUrl}"
        }

        val remote = parseAccount(accountsArr.getJSONObject(matchedIndex))
        val computedHash = pbkdf2Hex(password, remote.salt)
        val matches = MessageDigest.isEqual(
            computedHash.toByteArray(StandardCharsets.UTF_8),
            remote.passwordHash.lowercase().toByteArray(StandardCharsets.UTF_8)
        )
        require(matches) { "Incorrect password for @${remote.username}." }

        val mergedSubs = mergeSubscriptions(localSubscriptions, remote.subscriptions)
        val mergedHist = mergeHistory(localHistory, remote.watchHistory)

        var uploaded = false
        val token = getToken()
        val now = System.currentTimeMillis()
        if (token.isNotBlank() && (mergedSubs != remote.subscriptions || mergedHist != remote.watchHistory)) {
            val updated = remote.copy(
                subscriptions = mergedSubs,
                watchHistory = mergedHist,
                updatedAt = now
            )
            accountsArr.put(matchedIndex, serializeAccount(updated))
            fetched.dbJson.put("accounts", accountsArr)
            fetched.dbJson.put("updatedAt", now)
            pushRemoteHtmlDb(fetched, token, "Sync GlassTube account @${remote.username}")
            uploaded = true
        }

        val session = AccountSession(
            username = remote.username,
            email = remote.email,
            displayName = remote.displayName,
            avatarUrl = remote.avatarUrl,
            lastSyncedAt = now
        )
        saveSession(session)

        AccountSyncOutcome(
            session = session,
            mergedSubscriptions = mergedSubs,
            mergedHistory = mergedHist,
            uploadedToGitHub = uploaded,
            message = if (uploaded) {
                "Verified on website & synced ${mergedSubs.size} subscriptions."
            } else {
                "Verified against website. Loaded ${mergedSubs.size} subs & ${mergedHist.size} history items."
            }
        )
    }

    suspend fun register(
        username: String,
        email: String,
        displayName: String,
        avatarUrl: String,
        password: String,
        localSubscriptions: List<SubscriptionEntity>,
        localHistory: List<WatchHistoryEntity>
    ): AccountSyncOutcome = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        val cleanEmail = email.trim()
        val cleanDisplay = displayName.trim().ifBlank { cleanUser }
        val cleanAvatar = avatarUrl.trim()
        require(cleanUser.length >= 2) { "Username must be at least 2 characters." }
        require(password.length >= 4) { "Password must be at least 4 characters." }

        val token = getToken()
        require(token.isNotBlank()) {
            "Add your GitHub token in Website Sync Settings below to save new accounts into GitHub index.html, or create an account on the website first and tap Sign In."
        }

        val fetched = fetchRemoteHtmlDb(preferGitHubApi = true)
        val accountsArr = fetched.dbJson.optJSONArray("accounts") ?: JSONArray()
        require(findAccountIndex(accountsArr, cleanUser, cleanEmail.takeIf { it.isNotBlank() }) < 0) {
            "That username or email already exists on the website."
        }

        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = saltBytes.toHex()
        val hashHex = pbkdf2Hex(password, saltHex)
        val now = System.currentTimeMillis()
        val boundedHistory = localHistory.sortedByDescending { it.watchedAt }.take(MAX_SYNCED_HISTORY)

        val record = RemoteAccountRecord(
            username = cleanUser,
            email = cleanEmail,
            displayName = cleanDisplay,
            avatarUrl = cleanAvatar,
            salt = saltHex,
            passwordHash = hashHex,
            subscriptions = localSubscriptions,
            watchHistory = boundedHistory,
            updatedAt = now
        )

        accountsArr.put(serializeAccount(record))
        fetched.dbJson.put("accounts", accountsArr)
        fetched.dbJson.put("updatedAt", now)

        pushRemoteHtmlDb(fetched, token, "Register GlassTube account @$cleanUser")

        val session = AccountSession(
            username = cleanUser,
            email = cleanEmail,
            displayName = cleanDisplay,
            avatarUrl = cleanAvatar,
            lastSyncedAt = now
        )
        saveSession(session)

        AccountSyncOutcome(
            session = session,
            mergedSubscriptions = localSubscriptions,
            mergedHistory = localHistory,
            uploadedToGitHub = true,
            message = "Account @$cleanUser saved directly inside GitHub index.html."
        )
    }

    suspend fun syncAccount(
        localSubscriptions: List<SubscriptionEntity>,
        localHistory: List<WatchHistoryEntity>,
        updatedDisplayName: String? = null,
        updatedAvatarUrl: String? = null
    ): AccountSyncOutcome = withContext(Dispatchers.IO) {
        val current = getCurrentSession()
        require(current.isSignedIn) { "Sign in to sync your account." }

        val token = getToken()
        val fetched = fetchRemoteHtmlDb(preferGitHubApi = token.isNotBlank())
        val accountsArr = fetched.dbJson.optJSONArray("accounts") ?: JSONArray()
        val idx = findAccountIndex(accountsArr, current.username, null)
        require(idx >= 0) {
            "Account @${current.username} was not found on the website."
        }

        val remote = parseAccount(accountsArr.getJSONObject(idx))
        val mergedSubs = mergeSubscriptions(localSubscriptions, remote.subscriptions)
        val mergedHist = mergeHistory(localHistory, remote.watchHistory)
        val nextDisplay = updatedDisplayName?.trim()?.ifBlank { remote.displayName } ?: remote.displayName
        val nextAvatar = updatedAvatarUrl?.trim() ?: remote.avatarUrl
        val now = System.currentTimeMillis()

        var uploaded = false
        if (token.isNotBlank()) {
            val nextRecord = remote.copy(
                displayName = nextDisplay,
                avatarUrl = nextAvatar,
                subscriptions = mergedSubs,
                watchHistory = mergedHist.take(MAX_SYNCED_HISTORY),
                updatedAt = now
            )
            accountsArr.put(idx, serializeAccount(nextRecord))
            fetched.dbJson.put("accounts", accountsArr)
            fetched.dbJson.put("updatedAt", now)
            pushRemoteHtmlDb(fetched, token, "Sync GlassTube account @${remote.username}")
            uploaded = true
        }

        val session = current.copy(
            displayName = nextDisplay,
            avatarUrl = nextAvatar,
            lastSyncedAt = now
        )
        saveSession(session)

        AccountSyncOutcome(
            session = session,
            mergedSubscriptions = mergedSubs,
            mergedHistory = mergedHist,
            uploadedToGitHub = uploaded,
            message = if (uploaded) {
                "Synced ${mergedSubs.size} subs & ${mergedHist.size} videos to GitHub HTML."
            } else {
                "Pulled website data (${mergedSubs.size} subs). Add GitHub token to upload changes."
            }
        )
    }

    private fun fetchRemoteHtmlDb(preferGitHubApi: Boolean = true): FetchedHtmlDb {
        val cfg = getConfig()
        val token = getToken()

        if (preferGitHubApi && token.isNotBlank()) {
            val apiUrl = "https://api.github.com/repos/${cfg.githubRepo}/contents/index.html"
            val req = Request.Builder()
                .url(apiUrl)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.github+json")
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val b64 = json.getString("content").replace("\n", "").replace("\r", "")
                    val html = String(Base64.decode(b64, Base64.DEFAULT), StandardCharsets.UTF_8)
                    val sha = json.optString("sha").takeIf { it.isNotBlank() }
                    return FetchedHtmlDb(
                        fullHtml = html,
                        dbJson = extractDbFromHtml(html),
                        githubSha = sha,
                        fromGitHubApi = true
                    )
                }
            }
        }

        val fetchUrl = normalizeWebsiteHtmlUrl(cfg.websiteUrl)
        val req = Request.Builder()
            .url(fetchUrl)
            .header("Cache-Control", "no-cache, no-store")
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                error("Could not load website (${resp.code}) at ${cfg.websiteUrl}")
            }
            val html = resp.body?.string().orEmpty()
            return FetchedHtmlDb(
                fullHtml = html,
                dbJson = extractDbFromHtml(html),
                githubSha = null,
                fromGitHubApi = false
            )
        }
    }

    private fun pushRemoteHtmlDb(fetched: FetchedHtmlDb, token: String, commitMessage: String) {
        val cfg = getConfig()
        val apiUrl = "https://api.github.com/repos/${cfg.githubRepo}/contents/index.html"

        // Ensure we have current GitHub file sha and raw index.html before writing.
        val baseHtml: String
        val sha: String
        if (fetched.fromGitHubApi && fetched.githubSha != null) {
            baseHtml = fetched.fullHtml
            sha = fetched.githubSha
        } else {
            val getReq = Request.Builder()
                .url(apiUrl)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.github+json")
                .build()
            http.newCall(getReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("GitHub read failed (${resp.code}). Check repo name and token permissions.")
                }
                val meta = JSONObject(resp.body?.string().orEmpty())
                val b64 = meta.getString("content").replace("\n", "").replace("\r", "")
                baseHtml = String(Base64.decode(b64, Base64.DEFAULT), StandardCharsets.UTF_8)
                sha = meta.getString("sha")
            }
        }

        val updatedHtml = replaceDbInsideHtml(baseHtml, fetched.dbJson)
        val encoded = Base64.encodeToString(
            updatedHtml.toByteArray(StandardCharsets.UTF_8),
            Base64.NO_WRAP
        )
        val payload = JSONObject()
            .put("message", commitMessage)
            .put("content", encoded)
            .put("sha", sha)

        val putReq = Request.Builder()
            .url(apiUrl)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .put(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        http.newCall(putReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string().orEmpty()
                error("GitHub write failed (${resp.code}): ${errBody.take(120)}")
            }
        }
    }

    private fun extractDbFromHtml(html: String): JSONObject {
        val start = html.indexOf(DB_TAG_OPEN)
        require(start >= 0) { "Website HTML does not contain the GlassTube account registry block." }
        val bodyStart = start + DB_TAG_OPEN.length
        val end = html.indexOf(DB_TAG_CLOSE, bodyStart)
        require(end > bodyStart) { "Website HTML account registry block is malformed." }
        val rawJson = html.substring(bodyStart, end).trim()
        return if (rawJson.isEmpty()) JSONObject().put("accounts", JSONArray()) else JSONObject(rawJson)
    }

    private fun replaceDbInsideHtml(html: String, dbJson: JSONObject): String {
        val start = html.indexOf(DB_TAG_OPEN)
        require(start >= 0) { "Remote index.html does not contain the GlassTube account registry tag." }
        val bodyStart = start + DB_TAG_OPEN.length
        val end = html.indexOf(DB_TAG_CLOSE, bodyStart)
        require(end >= bodyStart) { "Remote index.html account tag is malformed." }
        return html.substring(0, bodyStart) + dbJson.toString() + html.substring(end)
    }

    private fun normalizeWebsiteHtmlUrl(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        val pageUrl = when {
            trimmed.endsWith(".html", ignoreCase = true) ||
                trimmed.endsWith(".htm", ignoreCase = true) -> trimmed
            else -> "$trimmed/index.html"
        }
        val sep = if ('?' in pageUrl) '&' else '?'
        return "$pageUrl${sep}t=${System.currentTimeMillis()}"
    }

    private fun findAccountIndex(
        accounts: JSONArray,
        usernameOrEmail: String,
        extraEmail: String?
    ): Int {
        val target = usernameOrEmail.trim().lowercase()
        val emailLower = extraEmail?.trim()?.lowercase()
        for (i in 0 until accounts.length()) {
            val obj = accounts.optJSONObject(i) ?: continue
            val u = obj.optString("username").lowercase()
            val e = obj.optString("email").lowercase()
            if (u == target || (e.isNotEmpty() && e == target)) return i
            if (!emailLower.isNullOrEmpty() && (u == emailLower || e == emailLower)) return i
        }
        return -1
    }

    private fun parseAccount(obj: JSONObject): RemoteAccountRecord {
        val subs = mutableListOf<SubscriptionEntity>()
        val subsArr = obj.optJSONArray("subscriptions") ?: JSONArray()
        for (i in 0 until subsArr.length()) {
            val s = subsArr.optJSONObject(i) ?: continue
            val url = s.optString("channelUrl")
            if (url.isBlank()) continue
            subs += SubscriptionEntity(
                channelUrl = url,
                channelName = s.optString("channelName"),
                avatarUrl = s.optString("avatarUrl"),
                subscriberCount = s.optLong("subscriberCount", -1L),
                subscribedAt = s.optLong("subscribedAt", System.currentTimeMillis())
            )
        }

        val hist = mutableListOf<WatchHistoryEntity>()
        val histArr = obj.optJSONArray("watchHistory") ?: JSONArray()
        for (i in 0 until histArr.length()) {
            val h = histArr.optJSONObject(i) ?: continue
            val url = h.optString("videoUrl")
            if (url.isBlank()) continue
            hist += WatchHistoryEntity(
                videoUrl = url,
                title = h.optString("title"),
                channelName = h.optString("channelName"),
                channelUrl = h.optString("channelUrl"),
                channelAvatarUrl = h.optString("channelAvatarUrl"),
                thumbnailUrl = h.optString("thumbnailUrl"),
                durationSeconds = h.optLong("durationSeconds", 0L),
                positionMs = h.optLong("positionMs", 0L),
                watchedAt = h.optLong("watchedAt", 0L)
            )
        }

        return RemoteAccountRecord(
            username = obj.optString("username"),
            email = obj.optString("email"),
            displayName = obj.optString("displayName").ifBlank { obj.optString("username") },
            avatarUrl = obj.optString("avatarUrl"),
            salt = obj.optString("salt"),
            passwordHash = obj.optString("passwordHash"),
            subscriptions = subs,
            watchHistory = hist,
            updatedAt = obj.optLong("updatedAt", 0L)
        )
    }

    private fun serializeAccount(record: RemoteAccountRecord): JSONObject {
        val subsArr = JSONArray()
        record.subscriptions.forEach { s ->
            subsArr.put(
                JSONObject()
                    .put("channelUrl", s.channelUrl)
                    .put("channelName", s.channelName)
                    .put("avatarUrl", s.avatarUrl)
                    .put("subscriberCount", s.subscriberCount)
                    .put("subscribedAt", s.subscribedAt)
            )
        }

        val histArr = JSONArray()
        record.watchHistory.take(MAX_SYNCED_HISTORY).forEach { h ->
            histArr.put(
                JSONObject()
                    .put("videoUrl", h.videoUrl)
                    .put("title", h.title)
                    .put("channelName", h.channelName)
                    .put("channelUrl", h.channelUrl)
                    .put("channelAvatarUrl", h.channelAvatarUrl)
                    .put("thumbnailUrl", h.thumbnailUrl)
                    .put("durationSeconds", h.durationSeconds)
                    .put("positionMs", h.positionMs)
                    .put("watchedAt", h.watchedAt)
            )
        }

        return JSONObject()
            .put("username", record.username)
            .put("email", record.email)
            .put("displayName", record.displayName)
            .put("avatarUrl", record.avatarUrl)
            .put("salt", record.salt)
            .put("passwordHash", record.passwordHash)
            .put("subscriptions", subsArr)
            .put("watchHistory", histArr)
            .put("updatedAt", record.updatedAt)
    }

    private fun mergeSubscriptions(
        local: List<SubscriptionEntity>,
        remote: List<SubscriptionEntity>
    ): List<SubscriptionEntity> {
        val byUrl = linkedMapOf<String, SubscriptionEntity>()
        (local + remote).forEach { sub ->
            val existing = byUrl[sub.channelUrl]
            if (existing == null || sub.subscribedAt > existing.subscribedAt) {
                byUrl[sub.channelUrl] = sub
            }
        }
        return byUrl.values.sortedByDescending { it.subscribedAt }
    }

    private fun mergeHistory(
        local: List<WatchHistoryEntity>,
        remote: List<WatchHistoryEntity>
    ): List<WatchHistoryEntity> {
        val byUrl = linkedMapOf<String, WatchHistoryEntity>()
        (local + remote).forEach { item ->
            val existing = byUrl[item.videoUrl]
            if (existing == null || item.watchedAt > existing.watchedAt) {
                byUrl[item.videoUrl] = item
            }
        }
        return byUrl.values.sortedByDescending { it.watchedAt }.take(MAX_SYNCED_HISTORY)
    }

    private fun pbkdf2Hex(password: String, saltHex: String): String {
        val saltBytes = hexToBytes(saltHex)
        val spec = PBEKeySpec(password.toCharArray(), saltBytes, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded.toHex()
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim().lowercase()
        require(clean.length % 2 == 0) { "Invalid hex salt" }
        return ByteArray(clean.length / 2) { idx ->
            clean.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun saveSession(session: AccountSession) {
        prefs.edit()
            .putString(KEY_USERNAME, session.username)
            .putString(KEY_EMAIL, session.email)
            .putString(KEY_DISPLAY_NAME, session.displayName)
            .putString(KEY_AVATAR_URL, session.avatarUrl)
            .putLong(KEY_LAST_SYNCED, session.lastSyncedAt)
            .apply()
    }

    private fun getToken(): String = prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty().trim()

    companion object {
        private const val PREFS_NAME = "glasstube_account_prefs"
        private const val KEY_WEBSITE_URL = "website_url"
        private const val KEY_GITHUB_REPO = "github_repo"
        private const val KEY_GITHUB_TOKEN = "github_token"
        private const val KEY_USERNAME = "signed_username"
        private const val KEY_EMAIL = "signed_email"
        private const val KEY_DISPLAY_NAME = "signed_display_name"
        private const val KEY_AVATAR_URL = "signed_avatar_url"
        private const val KEY_LAST_SYNCED = "last_synced_at"
        private const val PBKDF2_ITERATIONS = 100_000
        private const val MAX_SYNCED_HISTORY = 120
        private const val DB_TAG_OPEN = "<script id=\"glasstube-accounts-db\" type=\"application/json\">"
        private const val DB_TAG_CLOSE = "</script>"
    }
}
