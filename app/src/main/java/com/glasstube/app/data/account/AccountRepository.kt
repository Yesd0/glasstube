package com.glasstube.app.data.account

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class AccountSession(
    val id: String = DEFAULT_PROFILE_ID,
    val username: String = "pixcletube",
    val displayName: String = "PixcleTube User",
    val avatarUrl: String = ""
) {
    val isSignedIn: Boolean get() = displayName.isNotBlank() || username.isNotBlank()

    companion object {
        const val DEFAULT_PROFILE_ID = "local_default"
    }
}

/**
 * Pure on-device local account/profile store.
 * Keeps profile display name, handle, and avatar strictly on this phone with zero cloud calls.
 */
class AccountRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getCurrentSession(): AccountSession {
        val profiles = getAllProfiles()
        val activeId = prefs.getString(KEY_ACTIVE_ID, AccountSession.DEFAULT_PROFILE_ID)
        return profiles.firstOrNull { it.id == activeId } ?: profiles.first()
    }

    fun getAllProfiles(): List<AccountSession> {
        val raw = prefs.getString(KEY_PROFILES_JSON, "").orEmpty()
        if (raw.isBlank()) {
            val defaultProfile = AccountSession()
            saveProfiles(listOf(defaultProfile), defaultProfile.id)
            return listOf(defaultProfile)
        }
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return listOf(AccountSession())
        val list = mutableListOf<AccountSession>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").ifBlank { continue }
            list += AccountSession(
                id = id,
                username = obj.optString("username", "pixcletube"),
                displayName = obj.optString("displayName", "PixcleTube User"),
                avatarUrl = obj.optString("avatarUrl")
            )
        }
        return list.ifEmpty { listOf(AccountSession()) }
    }

    fun updateActiveProfile(displayName: String, username: String, avatarUrl: String): AccountSession {
        val current = getCurrentSession()
        val cleanName = displayName.trim().ifBlank { "PixcleTube User" }
        val cleanHandle = username.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "")
            .ifBlank { current.username }
        val updated = current.copy(
            displayName = cleanName,
            username = cleanHandle,
            avatarUrl = avatarUrl.trim()
        )
        val next = getAllProfiles().map { if (it.id == updated.id) updated else it }
        saveProfiles(next, updated.id)
        return updated
    }

    fun createLocalProfile(displayName: String, username: String, avatarUrl: String): AccountSession {
        val cleanName = displayName.trim().ifBlank { "New Profile" }
        val cleanHandle = username.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "")
            .ifBlank { cleanName.lowercase().replace(Regex("[^a-z0-9._-]"), "").ifBlank { "user" } }
        val created = AccountSession(
            id = "local_${UUID.randomUUID().toString().take(8)}",
            username = cleanHandle,
            displayName = cleanName,
            avatarUrl = avatarUrl.trim()
        )
        val next = getAllProfiles() + created
        saveProfiles(next, created.id)
        return created
    }

    fun switchProfile(profileId: String): AccountSession {
        val all = getAllProfiles()
        val target = all.firstOrNull { it.id == profileId } ?: all.first()
        prefs.edit().putString(KEY_ACTIVE_ID, target.id).apply()
        return target
    }

    fun deleteProfile(profileId: String): AccountSession {
        if (profileId == AccountSession.DEFAULT_PROFILE_ID) return getCurrentSession()
        val remaining = getAllProfiles().filterNot { it.id == profileId }
            .ifEmpty { listOf(AccountSession()) }
        val activeId = prefs.getString(KEY_ACTIVE_ID, AccountSession.DEFAULT_PROFILE_ID)
        val nextActiveId = if (activeId == profileId) remaining.first().id else activeId ?: remaining.first().id
        saveProfiles(remaining, nextActiveId)
        return remaining.firstOrNull { it.id == nextActiveId } ?: remaining.first()
    }

    private fun saveProfiles(list: List<AccountSession>, activeId: String) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("username", p.username)
                    .put("displayName", p.displayName)
                    .put("avatarUrl", p.avatarUrl)
            )
        }
        prefs.edit()
            .putString(KEY_PROFILES_JSON, arr.toString())
            .putString(KEY_ACTIVE_ID, activeId)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "glasstube_local_accounts"
        private const val KEY_PROFILES_JSON = "profiles_json"
        private const val KEY_ACTIVE_ID = "active_profile_id"
    }
}
