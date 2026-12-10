package com.glasstube.app.data.account

import android.content.Context
import android.util.Base64
import com.glasstube.app.data.local.PlaylistEntity
import com.glasstube.app.data.local.PlaylistItemEntity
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

enum class AccountBackendMode {
    FIREBASE,
    GITHUB_HTML
}

data class AccountSession(
    val uid: String = "",
    val username: String = "",
    val email: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val backendMode: AccountBackendMode = AccountBackendMode.GITHUB_HTML,
    val lastSyncedAt: Long = 0L
) {
    val isSignedIn: Boolean get() = username.isNotBlank() || uid.isNotBlank()
}

data class AccountConfig(
    val firebaseProjectId: String = "",
    val firebaseApiKey: String = "",
    val websiteUrl: String = DEFAULT_WEBSITE_URL,
    val githubRepo: String = DEFAULT_GITHUB_REPO,
    val hasWriteToken: Boolean = false
) {
    val isFirebaseConfigured: Boolean
        get() = firebaseProjectId.isNotBlank() && firebaseApiKey.isNotBlank()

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
    val playlists: List<PlaylistEntity>,
    val playlistItems: List<PlaylistItemEntity>,
    val updatedAt: Long
)

data class AccountSyncOutcome(
    val session: AccountSession,
    val mergedSubscriptions: List<SubscriptionEntity>,
    val mergedHistory: List<WatchHistoryEntity>,
    val mergedPlaylists: List<PlaylistEntity>,
    val mergedPlaylistItems: List<PlaylistItemEntity>,
    val uploadedToRemote: Boolean,
    val message: String
)

private data class FetchedHtmlDb(
    val fullHtml: String,
    val dbJson: JSONObject,
    val githubSha: String?,
    val fromGitHubApi: Boolean
)

/**
 * Dual-backend Account & Cloud Sync repository:
 * - Uses Firebase Authentication + Cloud Firestore (`users/{uid}`) when Firebase Project ID + API Key are configured.
 * - Uses GitHub Pages HTML registry (`index.html`) when Firebase is not yet configured.
 * Syncs profile avatar, subscriptions, watch history, and custom playlists.
 */
class AccountRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    fun getConfig(): AccountConfig = AccountConfig(
        firebaseProjectId = prefs.getString(KEY_FB_PROJECT_ID, "").orEmpty().trim(),
        firebaseApiKey = prefs.getString(KEY_FB_API_KEY, "").orEmpty().trim(),
        websiteUrl = prefs.getString(KEY_WEBSITE_URL, AccountConfig.DEFAULT_WEBSITE_URL)
            ?.ifBlank { AccountConfig.DEFAULT_WEBSITE_URL }
            ?: AccountConfig.DEFAULT_WEBSITE_URL,
        githubRepo = prefs.getString(KEY_GITHUB_REPO, AccountConfig.DEFAULT_GITHUB_REPO)
            ?.ifBlank { AccountConfig.DEFAULT_GITHUB_REPO }
            ?: AccountConfig.DEFAULT_GITHUB_REPO,
        hasWriteToken = !prefs.getString(KEY_GITHUB_TOKEN, "").isNullOrBlank()
    )

    fun saveConfig(
        firebaseProjectId: String,
        firebaseApiKey: String,
        websiteUrl: String,
        githubRepo: String,
        githubToken: String
    ) {
        prefs.edit().apply {
            putString(KEY_FB_PROJECT_ID, firebaseProjectId.trim())
            putString(KEY_FB_API_KEY, firebaseApiKey.trim())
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

    fun getCurrentSession(): AccountSession {
        val modeName = prefs.getString(KEY_BACKEND_MODE, AccountBackendMode.GITHUB_HTML.name)
        val mode = AccountBackendMode.entries.firstOrNull { it.name == modeName }
            ?: AccountBackendMode.GITHUB_HTML
        return AccountSession(
            uid = prefs.getString(KEY_UID, "").orEmpty(),
            username = prefs.getString(KEY_USERNAME, "").orEmpty(),
            email = prefs.getString(KEY_EMAIL, "").orEmpty(),
            displayName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty(),
            avatarUrl = prefs.getString(KEY_AVATAR_URL, "").orEmpty(),
            backendMode = mode,
            lastSyncedAt = prefs.getLong(KEY_LAST_SYNCED, 0L)
        )
    }

    fun signOut() {
        prefs.edit()
            .remove(KEY_UID)
            .remove(KEY_USERNAME)
            .remove(KEY_EMAIL)
            .remove(KEY_DISPLAY_NAME)
            .remove(KEY_AVATAR_URL)
            .remove(KEY_LAST_SYNCED)
            .remove(KEY_FB_ID_TOKEN)
            .remove(KEY_FB_REFRESH_TOKEN)
            .remove(KEY_BACKEND_MODE)
            .apply()
    }

    suspend fun signIn(
        identifier: String,
        password: String,
        localSubscriptions: List<SubscriptionEntity>,
        localHistory: List<WatchHistoryEntity>,
        localPlaylists: List<PlaylistEntity>,
        localPlaylistItems: List<PlaylistItemEntity>
    ): AccountSyncOutcome = withContext(Dispatchers.IO) {
        val cfg = getConfig()
        val cleanId = identifier.trim()
        require(cleanId.isNotEmpty()) { "Enter your email or username." }
        require(password.isNotEmpty()) { "Enter your password." }

        if (cfg.isFirebaseConfigured) {
            signInWithFirebase(
                cfg = cfg,
                email = cleanId,
                password = password,
                localSubscriptions = localSubscriptions,
                localHistory = localHistory,
                localPlaylists = localPlaylists,
                localPlaylistItems = localPlaylistItems
            )
        } else {
            signInWithGitHubHtml(
                identifier = cleanId,
                password = password,
                localSubscriptions = localSubscriptions,
                localHistory = localHistory,
                localPlaylists = localPlaylists,
                localPlaylistItems = localPlaylistItems
            )
        }
    }

    suspend fun register(
        username: String,
        email: String,
        displayName: String,
        avatarUrl: String,
        password: String,
        localSubscriptions: List<SubscriptionEntity>,
        localHistory: List<WatchHistoryEntity>,
        localPlaylists: List<PlaylistEntity>,
        localPlaylistItems: List<PlaylistItemEntity>
    ): AccountSyncOutcome = withContext(Dispatchers.IO) {
        val cfg = getConfig()
        val cleanUser = username.trim()
        val cleanEmail = email.trim()
        val cleanDisplay = displayName.trim().ifBlank { cleanUser.ifBlank { cleanEmail.substringBefore('@') } }
        val cleanAvatar = avatarUrl.trim()

        if (cfg.isFirebaseConfigured) {
            require(cleanEmail.contains("@")) { "Enter a valid email address for Firebase sign-up." }
            require(password.length >= 6) { "Firebase passwords require at least 6 characters." }
            registerWithFirebase(
                cfg = cfg,
                username = cleanUser.ifBlank { cleanEmail.substringBefore('@') },
                email = cleanEmail,
                displayName = cleanDisplay,
                avatarUrl = cleanAvatar,
                password = password,
                localSubscriptions = localSubscriptions,
                localHistory = localHistory,
                localPlaylists = localPlaylists,
                localPlaylistItems = localPlaylistItems
            )
        } else {
            require(cleanUser.length >= 2) { "Username must be at least 2 characters." }
            require(password.length >= 4) { "Password must be at least 4 characters." }
            registerWithGitHubHtml(
                username = cleanUser,
                email = cleanEmail,
                displayName = cleanDisplay,
                avatarUrl = cleanAvatar,
                password = password,
                localSubscriptions = localSubscriptions,
                localHistory = localHistory,
                localPlaylists = localPlaylists,
                localPlaylistItems = localPlaylistItems
            )
        }
    }

    suspend fun syncAccount(
        localSubscriptions: List<SubscriptionEntity>,
        localHistory: List<WatchHistoryEntity>,
        localPlaylists: List<PlaylistEntity>,
        localPlaylistItems: List<PlaylistItemEntity>,
        updatedDisplayName: String? = null,
        updatedAvatarUrl: String? = null
    ): AccountSyncOutcome = withContext(Dispatchers.IO) {
        val current = getCurrentSession()
        require(current.isSignedIn) { "Sign in to sync your account." }
        val cfg = getConfig()

        if (current.backendMode == AccountBackendMode.FIREBASE || cfg.isFirebaseConfigured) {
            syncFirebaseAccount(
                cfg = cfg,
                current = current,
                localSubscriptions = localSubscriptions,
                localHistory = localHistory,
                localPlaylists = localPlaylists,
                localPlaylistItems = localPlaylistItems,
                updatedDisplayName = updatedDisplayName,
                updatedAvatarUrl = updatedAvatarUrl
            )
        } else {
            syncGitHubHtmlAccount(
                current = current,
                localSubscriptions = localSubscriptions,
                localHistory = localHistory,
                localPlaylists = localPlaylists,
                localPlaylistItems = localPlaylistItems,
                updatedDisplayName = updatedDisplayName,
                updatedAvatarUrl = updatedAvatarUrl
            )
        }
    }

    // -------------------------------------------------------------------------
    // Firebase Auth + Cloud Firestore REST
    // -------------------------------------------------------------------------

    private fun signInWithFirebase(
        cfg: AccountConfig,
        email: String,
        password: String,
        localSubscriptions: List<SubscriptionEntity>,
        localHistory: List<WatchHistoryEntity>,
        localPlaylists: List<PlaylistEntity>,
        localPlaylistItems: List<PlaylistItemEntity>
    ): AccountSyncOutcome {
        val url = "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=${cfg.firebaseApiKey}"
        val body = JSONObject()
            .put("email", email)
            .put("password", password)
            .put("returnSecureToken", true)

        val authJson = postJson(url, body)
        val idToken = authJson.getString("idToken")
        val refreshToken = authJson.getString("refreshToken")
        val uid = authJson.getString("localId")
        val authDisplay = authJson.optString("displayName")

        prefs.edit()
            .putString(KEY_FB_ID_TOKEN, idToken)
            .putString(KEY_FB_REFRESH_TOKEN, refreshToken)
            .apply()

        val remote = fetchFirestoreUserDoc(cfg.firebaseProjectId, uid, idToken)
        val mergedSubs = mergeSubscriptions(localSubscriptions, remote?.subscriptions.orEmpty())
        val mergedHist = mergeHistory(localHistory, remote?.watchHistory.orEmpty())
        val mergedPl = mergePlaylists(localPlaylists, remote?.playlists.orEmpty())
        val mergedItems = mergePlaylistItems(localPlaylistItems, remote?.playlistItems.orEmpty())

        val display = remote?.displayName?.ifBlank { authDisplay }
            ?: authDisplay.ifBlank { email.substringBefore('@') }
        val username = remote?.username?.ifBlank { email.substringBefore('@') }
            ?: email.substringBefore('@')
        val avatar = remote?.avatarUrl.orEmpty()
        val now = System.currentTimeMillis()

        val record = RemoteAccountRecord(
            username = username,
            email = email,
            displayName = display,
            avatarUrl = avatar,
            salt = "",
            passwordHash = "",
            subscriptions = mergedSubs,
            watchHistory = mergedHist,
            playlists = mergedPl,
            playlistItems = mergedItems,
            updatedAt = now
        )
        upsertFirestoreUserDoc(cfg.firebaseProjectId, uid, idToken, record)

        val session = AccountSession(
            uid = uid,
            username = username,
            email = email,
            displayName = display,
            avatarUrl = avatar,
            backendMode = AccountBackendMode.FIREBASE,
            lastSyncedAt = now
        )
        saveSession(session)

        return AccountSyncOutcome(
            session = session,
            mergedSubscriptions = mergedSubs,
            mergedHistory = mergedHist,
            mergedPlaylists = mergedPl,
            mergedPlaylistItems = mergedItems,
            uploadedToRemote = true,
            message = "Signed in via Firebase & synced ${mergedPl.size} playlists, ${mergedSubs.size} subs."
        )
    }

    private fun registerWithFirebase(
        cfg: AccountConfig,
        username: String,
        email: String,
        displayName: String,
        avatarUrl: String,
        password: String,
        localSubscriptions: List<SubscriptionEntity>,
        localHistory: List<WatchHistoryEntity>,
        localPlaylists: List<PlaylistEntity>,
        localPlaylistItems: List<PlaylistItemEntity>
    ): AccountSyncOutcome {
        val signUpUrl = "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${cfg.firebaseApiKey}"
        val body = JSONObject()
            .put("email", email)
            .put("password", password)
            .put("returnSecureToken", true)

        val authJson = postJson(signUpUrl, body)
        var idToken = authJson.getString("idToken")
        val refreshToken = authJson.getString("refreshToken")
        val uid = authJson.getString("localId")

        val updateUrl = "https://identitytoolkit.googleapis.com/v1/accounts:update?key=${cfg.firebaseApiKey}"
        val updatePayload = JSONObject()
            .put("idToken", idToken)
            .put("displayName", displayName)
            .put("returnSecureToken", true)
        if (avatarUrl.isNotBlank()) updatePayload.put("photoUrl", avatarUrl)
        val updatedAuth = postJson(updateUrl, updatePayload)
        idToken = updatedAuth.optString("idToken").ifBlank { idToken }

        prefs.edit()
            .putString(KEY_FB_ID_TOKEN, idToken)
            .putString(KEY_FB_REFRESH_TOKEN, refreshToken)
            .apply()

        val now = System.currentTimeMillis()
        val record = RemoteAccountRecord(
            username = username,
            email = email,
            displayName = displayName,
            avatarUrl = avatarUrl,
            salt = "",
            passwordHash = "",
            subscriptions = localSubscriptions,
            watchHistory = localHistory.sortedByDescending { it.watchedAt }.take(MAX_SYNCED_HISTORY),
            playlists = localPlaylists,
            playlistItems = localPlaylistItems,
            updatedAt = now
        )
        upsertFirestoreUserDoc(cfg.firebaseProjectId, uid, idToken, record)

        val session = AccountSession(
            uid = uid,
            username = username,
            email = email,
            displayName = displayName,
            avatarUrl = avatarUrl,
            backendMode = AccountBackendMode.FIREBASE,
            lastSyncedAt = now
        )
        saveSession(session)

        return AccountSyncOutcome(
            session = session,
            mergedSubscriptions = localSubscriptions,
            mergedHistory = localHistory,
            mergedPlaylists = localPlaylists,
            mergedPlaylistItems = localPlaylistItems,
            uploadedToRemote = true,
            message = "Firebase account created & synced to Cloud Firestore."
        )
    }

    private fun syncFirebaseAccount(
        cfg: AccountConfig,
        current: AccountSession,
        localSubscriptions: List<SubscriptionEntity>,
        localHistory: List<WatchHistoryEntity>,
        localPlaylists: List<PlaylistEntity>,
        localPlaylistItems: List<PlaylistItemEntity>,
        updatedDisplayName: String?,
        updatedAvatarUrl: String?
    ): AccountSyncOutcome {
        require(cfg.isFirebaseConfigured) { "Configure Firebase Project ID and Web API Key in Account Settings." }
        val idToken = refreshFirebaseIdToken(cfg)
        val uid = current.uid
        require(uid.isNotBlank()) { "Please sign in again with your Firebase account." }

        val remote = fetchFirestoreUserDoc(cfg.firebaseProjectId, uid, idToken)
        val mergedSubs = mergeSubscriptions(localSubscriptions, remote?.subscriptions.orEmpty())
        val mergedHist = mergeHistory(localHistory, remote?.watchHistory.orEmpty())
        val mergedPl = mergePlaylists(localPlaylists, remote?.playlists.orEmpty())
        val mergedItems = mergePlaylistItems(localPlaylistItems, remote?.playlistItems.orEmpty())

        val nextDisplay = updatedDisplayName?.trim()?.ifBlank { current.displayName }
            ?: remote?.displayName?.ifBlank { current.displayName }
            ?: current.displayName
        val nextAvatar = updatedAvatarUrl?.trim()
            ?: remote?.avatarUrl?.ifBlank { current.avatarUrl }
            ?: current.avatarUrl

        if (updatedDisplayName != null || updatedAvatarUrl != null) {
            val updateUrl = "https://identitytoolkit.googleapis.com/v1/accounts:update?key=${cfg.firebaseApiKey}"
            val payload = JSONObject()
                .put("idToken", idToken)
                .put("displayName", nextDisplay)
            if (nextAvatar.isNotBlank()) payload.put("photoUrl", nextAvatar)
            runCatching { postJson(updateUrl, payload) }
        }

        val now = System.currentTimeMillis()
        val record = RemoteAccountRecord(
            username = current.username,
            email = current.email,
            displayName = nextDisplay,
            avatarUrl = nextAvatar,
            salt = "",
            passwordHash = "",
            subscriptions = mergedSubs,
            watchHistory = mergedHist,
            playlists = mergedPl,
            playlistItems = mergedItems,
            updatedAt = now
        )
        upsertFirestoreUserDoc(cfg.firebaseProjectId, uid, idToken, record)

        val nextSession = current.copy(
            displayName = nextDisplay,
            avatarUrl = nextAvatar,
            backendMode = AccountBackendMode.FIREBASE,
            lastSyncedAt = now
        )
        saveSession(nextSession)

        return AccountSyncOutcome(
            session = nextSession,
            mergedSubscriptions = mergedSubs,
            mergedHistory = mergedHist,
            mergedPlaylists = mergedPl,
            mergedPlaylistItems = mergedItems,
            uploadedToRemote = true,
            message = "Synced ${mergedPl.size} playlists, ${mergedSubs.size} subs & ${mergedHist.size} videos to Firestore."
        )
    }

    private fun refreshFirebaseIdToken(cfg: AccountConfig): String {
        val refreshToken = prefs.getString(KEY_FB_REFRESH_TOKEN, "").orEmpty()
        if (refreshToken.isBlank()) {
            return prefs.getString(KEY_FB_ID_TOKEN, "").orEmpty()
        }
        val url = "https://securetoken.googleapis.com/v1/token?key=${cfg.firebaseApiKey}"
        val body = "grant_type=refresh_token&refresh_token=$refreshToken"
            .toRequestBody("application/x-www-form-urlencoded".toMediaType())
        val req = Request.Builder().url(url).post(body).build()
        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error(parseFirebaseError(raw, "Firebase session expired. Please sign in again."))
            }
            val json = JSONObject(raw)
            val newIdToken = json.getString("id_token")
            val newRefresh = json.optString("refresh_token").ifBlank { refreshToken }
            prefs.edit()
                .putString(KEY_FB_ID_TOKEN, newIdToken)
                .putString(KEY_FB_REFRESH_TOKEN, newRefresh)
                .apply()
            return newIdToken
        }
    }

    private fun fetchFirestoreUserDoc(
        projectId: String,
        uid: String,
        idToken: String
    ): RemoteAccountRecord? {
        val url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents/users/$uid"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $idToken")
            .build()
        http.newCall(req).execute().use { resp ->
            if (resp.code == 404) return null
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error(parseFirebaseError(raw, "Firestore read failed (${resp.code})"))
            }
            val doc = JSONObject(raw)
            val fields = doc.optJSONObject("fields") ?: return null
            val blob = fields.optJSONObject("accountBlob")?.optString("stringValue").orEmpty()
            if (blob.isBlank()) return null
            return parseAccount(JSONObject(blob))
        }
    }

    private fun upsertFirestoreUserDoc(
        projectId: String,
        uid: String,
        idToken: String,
        record: RemoteAccountRecord
    ) {
        val url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents/users/$uid"
        val blobJson = serializeAccount(record).toString()
        val payload = JSONObject().put(
            "fields",
            JSONObject()
                .put("username", JSONObject().put("stringValue", record.username))
                .put("displayName", JSONObject().put("stringValue", record.displayName))
                .put("avatarUrl", JSONObject().put("stringValue", record.avatarUrl))
                .put("updatedAt", JSONObject().put("integerValue", record.updatedAt.toString()))
                .put("accountBlob", JSONObject().put("stringValue", blobJson))
        )
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $idToken")
            .patch(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error(parseFirebaseError(raw, "Firestore write failed (${resp.code})"))
            }
        }
    }

    private fun postJson(url: String, body: JSONObject): JSONObject {
        val req = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error(parseFirebaseError(raw, "Firebase request failed (${resp.code})"))
            }
            return JSONObject(raw)
        }
    }

    private fun parseFirebaseError(raw: String, fallback: String): String {
        return runCatching {
            val msg = JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
            msg.ifBlank { fallback }
        }.getOrDefault(fallback)
    }

    // -------------------------------------------------------------------------
    // GitHub Pages HTML Registry Fallback
    // -------------------------------------------------------------------------

    private fun signInWithGitHubHtml(
        identifier: String,
        password: String,
        localSubscriptions: List<SubscriptionEntity>,
        localHistory: List<WatchHistoryEntity>,
        localPlaylists: List<PlaylistEntity>,
        localPlaylistItems: List<PlaylistItemEntity>
    ): AccountSyncOutcome {
        val fetched = fetchRemoteHtmlDb()
        val accountsArr = fetched.dbJson.optJSONArray("accounts") ?: JSONArray()
        val matchedIndex = findAccountIndex(accountsArr, identifier, null)
        require(matchedIndex >= 0) {
            "No account found for \"$identifier\" on ${getConfig().websiteUrl}"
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
        val mergedPl = mergePlaylists(localPlaylists, remote.playlists)
        val mergedItems = mergePlaylistItems(localPlaylistItems, remote.playlistItems)

        var uploaded = false
        val token = getToken()
        val now = System.currentTimeMillis()
        if (token.isNotBlank()) {
            val updated = remote.copy(
                subscriptions = mergedSubs,
                watchHistory = mergedHist,
                playlists = mergedPl,
                playlistItems = mergedItems,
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
            backendMode = AccountBackendMode.GITHUB_HTML,
            lastSyncedAt = now
        )
        saveSession(session)

        return AccountSyncOutcome(
            session = session,
            mergedSubscriptions = mergedSubs,
            mergedHistory = mergedHist,
            mergedPlaylists = mergedPl,
            mergedPlaylistItems = mergedItems,
            uploadedToRemote = uploaded,
            message = if (uploaded) {
                "Verified on website & synced ${mergedPl.size} playlists, ${mergedSubs.size} subs."
            } else {
                "Verified on website. Loaded ${mergedPl.size} playlists & ${mergedSubs.size} subs."
            }
        )
    }

    private fun registerWithGitHubHtml(
        username: String,
        email: String,
        displayName: String,
        avatarUrl: String,
        password: String,
        localSubscriptions: List<SubscriptionEntity>,
        localHistory: List<WatchHistoryEntity>,
        localPlaylists: List<PlaylistEntity>,
        localPlaylistItems: List<PlaylistItemEntity>
    ): AccountSyncOutcome {
        val token = getToken()
        require(token.isNotBlank()) {
            "Configure Firebase (Project ID + Web API Key) OR paste your GitHub token in Settings below."
        }

        val fetched = fetchRemoteHtmlDb(preferGitHubApi = true)
        val accountsArr = fetched.dbJson.optJSONArray("accounts") ?: JSONArray()
        require(findAccountIndex(accountsArr, username, email.takeIf { it.isNotBlank() }) < 0) {
            "That username or email already exists on the website."
        }

        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = saltBytes.toHex()
        val hashHex = pbkdf2Hex(password, saltHex)
        val now = System.currentTimeMillis()
        val boundedHistory = localHistory.sortedByDescending { it.watchedAt }.take(MAX_SYNCED_HISTORY)

        val record = RemoteAccountRecord(
            username = username,
            email = email,
            displayName = displayName,
            avatarUrl = avatarUrl,
            salt = saltHex,
            passwordHash = hashHex,
            subscriptions = localSubscriptions,
            watchHistory = boundedHistory,
            playlists = localPlaylists,
            playlistItems = localPlaylistItems,
            updatedAt = now
        )

        accountsArr.put(serializeAccount(record))
        fetched.dbJson.put("accounts", accountsArr)
        fetched.dbJson.put("updatedAt", now)

        pushRemoteHtmlDb(fetched, token, "Register GlassTube account @$username")

        val session = AccountSession(
            username = username,
            email = email,
            displayName = displayName,
            avatarUrl = avatarUrl,
            backendMode = AccountBackendMode.GITHUB_HTML,
            lastSyncedAt = now
        )
        saveSession(session)

        return AccountSyncOutcome(
            session = session,
            mergedSubscriptions = localSubscriptions,
            mergedHistory = localHistory,
            mergedPlaylists = localPlaylists,
            mergedPlaylistItems = localPlaylistItems,
            uploadedToRemote = true,
            message = "Account @$username saved directly inside GitHub index.html."
        )
    }

    private fun syncGitHubHtmlAccount(
        current: AccountSession,
        localSubscriptions: List<SubscriptionEntity>,
        localHistory: List<WatchHistoryEntity>,
        localPlaylists: List<PlaylistEntity>,
        localPlaylistItems: List<PlaylistItemEntity>,
        updatedDisplayName: String?,
        updatedAvatarUrl: String?
    ): AccountSyncOutcome {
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
        val mergedPl = mergePlaylists(localPlaylists, remote.playlists)
        val mergedItems = mergePlaylistItems(localPlaylistItems, remote.playlistItems)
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
                playlists = mergedPl,
                playlistItems = mergedItems,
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
            backendMode = AccountBackendMode.GITHUB_HTML,
            lastSyncedAt = now
        )
        saveSession(session)

        return AccountSyncOutcome(
            session = session,
            mergedSubscriptions = mergedSubs,
            mergedHistory = mergedHist,
            mergedPlaylists = mergedPl,
            mergedPlaylistItems = mergedItems,
            uploadedToRemote = uploaded,
            message = if (uploaded) {
                "Synced ${mergedPl.size} playlists & ${mergedSubs.size} subs to GitHub HTML."
            } else {
                "Pulled website data (${mergedPl.size} playlists). Add GitHub token to upload."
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

        val playlists = mutableListOf<PlaylistEntity>()
        val plArr = obj.optJSONArray("playlists") ?: JSONArray()
        for (i in 0 until plArr.length()) {
            val p = plArr.optJSONObject(i) ?: continue
            val id = p.optString("id")
            if (id.isBlank()) continue
            playlists += PlaylistEntity(
                id = id,
                name = p.optString("name"),
                description = p.optString("description"),
                createdAt = p.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = p.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        val items = mutableListOf<PlaylistItemEntity>()
        val itemsArr = obj.optJSONArray("playlistItems") ?: JSONArray()
        for (i in 0 until itemsArr.length()) {
            val item = itemsArr.optJSONObject(i) ?: continue
            val plId = item.optString("playlistId")
            val url = item.optString("videoUrl")
            if (plId.isBlank() || url.isBlank()) continue
            items += PlaylistItemEntity(
                playlistId = plId,
                videoUrl = url,
                title = item.optString("title"),
                channelName = item.optString("channelName"),
                channelUrl = item.optString("channelUrl"),
                channelAvatarUrl = item.optString("channelAvatarUrl"),
                thumbnailUrl = item.optString("thumbnailUrl"),
                durationSeconds = item.optLong("durationSeconds", 0L),
                addedAt = item.optLong("addedAt", System.currentTimeMillis())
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
            playlists = playlists,
            playlistItems = items,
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

        val plArr = JSONArray()
        record.playlists.forEach { p ->
            plArr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("description", p.description)
                    .put("createdAt", p.createdAt)
                    .put("updatedAt", p.updatedAt)
            )
        }

        val itemsArr = JSONArray()
        record.playlistItems.forEach { item ->
            itemsArr.put(
                JSONObject()
                    .put("playlistId", item.playlistId)
                    .put("videoUrl", item.videoUrl)
                    .put("title", item.title)
                    .put("channelName", item.channelName)
                    .put("channelUrl", item.channelUrl)
                    .put("channelAvatarUrl", item.channelAvatarUrl)
                    .put("thumbnailUrl", item.thumbnailUrl)
                    .put("durationSeconds", item.durationSeconds)
                    .put("addedAt", item.addedAt)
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
            .put("playlists", plArr)
            .put("playlistItems", itemsArr)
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

    private fun mergePlaylists(
        local: List<PlaylistEntity>,
        remote: List<PlaylistEntity>
    ): List<PlaylistEntity> {
        val byId = linkedMapOf<String, PlaylistEntity>()
        (local + remote).forEach { pl ->
            val existing = byId[pl.id]
            if (existing == null || pl.updatedAt > existing.updatedAt) {
                byId[pl.id] = pl
            }
        }
        return byId.values.sortedByDescending { it.updatedAt }
    }

    private fun mergePlaylistItems(
        local: List<PlaylistItemEntity>,
        remote: List<PlaylistItemEntity>
    ): List<PlaylistItemEntity> {
        val byKey = linkedMapOf<Pair<String, String>, PlaylistItemEntity>()
        (local + remote).forEach { item ->
            val key = item.playlistId to item.videoUrl
            val existing = byKey[key]
            if (existing == null || item.addedAt > existing.addedAt) {
                byKey[key] = item
            }
        }
        return byKey.values.sortedByDescending { it.addedAt }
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
            .putString(KEY_UID, session.uid)
            .putString(KEY_USERNAME, session.username)
            .putString(KEY_EMAIL, session.email)
            .putString(KEY_DISPLAY_NAME, session.displayName)
            .putString(KEY_AVATAR_URL, session.avatarUrl)
            .putString(KEY_BACKEND_MODE, session.backendMode.name)
            .putLong(KEY_LAST_SYNCED, session.lastSyncedAt)
            .apply()
    }

    private fun getToken(): String = prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty().trim()

    companion object {
        private const val PREFS_NAME = "glasstube_account_prefs"
        private const val KEY_FB_PROJECT_ID = "fb_project_id"
        private const val KEY_FB_API_KEY = "fb_api_key"
        private const val KEY_FB_ID_TOKEN = "fb_id_token"
        private const val KEY_FB_REFRESH_TOKEN = "fb_refresh_token"
        private const val KEY_WEBSITE_URL = "website_url"
        private const val KEY_GITHUB_REPO = "github_repo"
        private const val KEY_GITHUB_TOKEN = "github_token"
        private const val KEY_UID = "signed_uid"
        private const val KEY_USERNAME = "signed_username"
        private const val KEY_EMAIL = "signed_email"
        private const val KEY_DISPLAY_NAME = "signed_display_name"
        private const val KEY_AVATAR_URL = "signed_avatar_url"
        private const val KEY_BACKEND_MODE = "signed_backend_mode"
        private const val KEY_LAST_SYNCED = "last_synced_at"
        private const val PBKDF2_ITERATIONS = 100_000
        private const val MAX_SYNCED_HISTORY = 120
        private const val DB_TAG_OPEN = "<script id=\"glasstube-accounts-db\" type=\"application/json\">"
        private const val DB_TAG_CLOSE = "</script>"
    }
}
