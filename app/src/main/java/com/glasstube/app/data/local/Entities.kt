package com.glasstube.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED
}

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey val channelUrl: String,
    val channelName: String,
    val avatarUrl: String,
    val subscriberCount: Long,
    val subscribedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val videoUrl: String,
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val channelAvatarUrl: String = "",
    val thumbnailUrl: String,
    val durationSeconds: Long,
    val positionMs: Long,
    val watchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val videoUrl: String,
    val title: String,
    val channelName: String,
    val channelAvatarUrl: String = "",
    val thumbnailUrl: String,
    val durationSeconds: Long,
    val qualityLabel: String,
    val isAudioOnly: Boolean,
    val localVideoPath: String?,
    val localAudioPath: String?,
    val status: DownloadStatus,
    val progressPercent: Int,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long = System.currentTimeMillis()
)
