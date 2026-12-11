package com.glasstube.app.data.extractor

import com.glasstube.app.shorts.ShortItem
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler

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
    val codec: String = "",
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
    val url: String,
    val trackId: String? = null,
    val trackName: String? = null,
    val localeCode: String? = null,
    val trackType: String? = null
) {
    val trackKey: String
        get() = "${trackId.orEmpty()}|${localeCode.orEmpty()}|${trackType.orEmpty()}"

    val shortLabel: String
        get() = trackName?.takeIf { it.isNotBlank() }
            ?: localeCode?.takeIf { it.isNotBlank() }
            ?: when (trackType) {
                "ORIGINAL" -> "Original"
                "DUBBED" -> "Dubbed"
                "DESCRIPTIVE" -> "Descriptive"
                else -> "Default"
            }

    val displayLabel: String
        get() {
            val typeTag = when (trackType) {
                "ORIGINAL" -> "Original"
                "DUBBED" -> "Dubbed"
                "DESCRIPTIVE" -> "Descriptive"
                else -> null
            }
            val header = listOfNotNull(
                shortLabel.takeIf { it != typeTag },
                typeTag
            ).joinToString(" • ").ifBlank { shortLabel }
            val qualityPart = if (bitrateKbps > 0) "$formatName • ${bitrateKbps} kbps" else formatName
            return "$header ($qualityPart)"
        }
}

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
    val dashMpdUrl: String? = null,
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
    val videos: List<VideoItem>,
    val shorts: List<ShortItem> = emptyList(),
    val liveStreams: List<VideoItem> = emptyList(),
    val pastLiveStreams: List<VideoItem> = emptyList(),
    val videosTabHandler: ListLinkHandler? = null,
    val videosNextPage: Page? = null,
    val liveTabHandler: ListLinkHandler? = null,
    val liveNextPage: Page? = null
)

data class VideoCommentItem(
    val id: String,
    val authorName: String,
    val authorAvatarUrl: String,
    val text: String,
    val publishedText: String,
    val likeCount: Int = 0
)

data class FeedPage(
    val videos: List<VideoItem>,
    val shorts: List<ShortItem> = emptyList(),
    val channels: List<ChannelSearchItem> = emptyList(),
    val nextPage: Page? = null
)
