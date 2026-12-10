package com.glasstube.app.data.extractor

import org.schabi.newpipe.extractor.Page

data class VideoItem(
    val url: String,
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val thumbnailUrl: String,
    val channelAvatarUrl: String,
    val durationSeconds: Long,
    val viewCount: Long,
    val uploadedText: String,
    val isLive: Boolean
)

data class ChannelSearchItem(
    val name: String,
    val url: String,
    val avatarUrl: String,
    val subscriberCount: Long,
    val description: String
)

data class VideoStreamOption(
    val id: String,
    val qualityLabel: String,
    val height: Int,
    val fps: Int,
    val formatName: String,
    val mimeType: String,
    val url: String,
    val isVideoOnly: Boolean,
    val bitrate: Int
)

data class AudioStreamOption(
    val id: String,
    val bitrateKbps: Int,
    val formatName: String,
    val mimeType: String,
    val url: String
)

data class VideoDetails(
    val url: String,
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val channelAvatarUrl: String,
    val subscriberCount: Long,
    val viewCount: Long,
    val likeCount: Long,
    val uploadDate: String,
    val description: String,
    val thumbnailUrl: String,
    val durationSeconds: Long,
    val isLive: Boolean,
    val hlsUrl: String?,
    val videoStreams: List<VideoStreamOption>,
    val audioStreams: List<AudioStreamOption>,
    val relatedVideos: List<VideoItem>
)

data class ChannelDetails(
    val name: String,
    val url: String,
    val avatarUrl: String,
    val bannerUrl: String,
    val subscriberCount: Long,
    val description: String,
    val videos: List<VideoItem>
)

data class FeedPage(
    val videos: List<VideoItem>,
    val channels: List<ChannelSearchItem> = emptyList(),
    val nextPage: Page? = null
)
