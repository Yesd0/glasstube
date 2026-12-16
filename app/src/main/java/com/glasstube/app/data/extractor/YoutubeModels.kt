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
    val relatedVideos: List<VideoItem>,
    val extractedClient: String = "NEWPIPE"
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

data class AudioLanguageOption(
    val code: String,
    val label: String,
    val matchTokens: List<String>
)

object AudioTrackPreferences {
    val LANGUAGES: List<AudioLanguageOption> = listOf(
        AudioLanguageOption("default", "Default", emptyList()),
        AudioLanguageOption("hi", "Hindi", listOf("hi", "hin", "hindi", "हिन्दी")),
        AudioLanguageOption("en", "English", listOf("en", "eng", "english")),
        AudioLanguageOption("es", "Spanish", listOf("es", "spa", "spanish", "español")),
        AudioLanguageOption("ja", "Japanese", listOf("ja", "jpn", "japanese", "日本語")),
        AudioLanguageOption("ko", "Korean", listOf("ko", "kor", "korean", "한국어")),
        AudioLanguageOption("ta", "Tamil", listOf("ta", "tam", "tamil", "தமிழ்")),
        AudioLanguageOption("te", "Telugu", listOf("te", "tel", "telugu", "తెలుగు")),
        AudioLanguageOption("bn", "Bengali", listOf("bn", "ben", "bengali", "bangla", "বাংলা")),
        AudioLanguageOption("mr", "Marathi", listOf("mr", "mar", "marathi", "मराठी")),
        AudioLanguageOption("fr", "French", listOf("fr", "fra", "fre", "french", "français")),
        AudioLanguageOption("de", "German", listOf("de", "deu", "ger", "german", "deutsch")),
        AudioLanguageOption("pt", "Portuguese", listOf("pt", "por", "portuguese", "português")),
        AudioLanguageOption("ar", "Arabic", listOf("ar", "ara", "arabic", "العربية")),
        AudioLanguageOption("ru", "Russian", listOf("ru", "rus", "russian", "русский")),
        AudioLanguageOption("id", "Indonesian", listOf("id", "ind", "indonesian", "bahasa"))
    )

    fun labelForCode(code: String): String {
        val norm = code.trim().lowercase()
        return LANGUAGES.firstOrNull { it.code == norm }?.label ?: "Default"
    }

    /**
     * Picks the best matching audio track for [preferredCode], falling back cleanly
     * to the Original / default audio track if the requested language is unavailable.
     */
    fun pickPreferredTrack(
        options: List<AudioStreamOption>,
        preferredCode: String
    ): AudioStreamOption? {
        if (options.isEmpty()) return null
        val norm = preferredCode.trim().lowercase()
        val normalFallback = options.firstOrNull { it.trackType == "ORIGINAL" }
            ?: options.firstOrNull()

        if (norm.isBlank() || norm == "default" || norm == "original") {
            return normalFallback
        }

        val tokens = LANGUAGES.firstOrNull { it.code == norm }?.matchTokens ?: listOf(norm)
        val matched = options.firstOrNull { track ->
            val locale = track.localeCode.orEmpty().trim().lowercase()
            val trackLangPrefix = track.trackId.orEmpty().trim().lowercase().substringBefore('.')
            val name = track.trackName.orEmpty().trim().lowercase()
            val display = track.displayLabel.trim().lowercase()

            tokens.any { token ->
                locale == token ||
                    locale.startsWith("$token-") ||
                    locale.startsWith("${token}_") ||
                    trackLangPrefix == token ||
                    trackLangPrefix.startsWith("$token-") ||
                    name.contains(token) ||
                    display.contains(token)
            }
        }
        return matched ?: normalFallback
    }
}

enum class SearchTypeFilter(val label: String, val contentFilter: String?) {
    ALL("All", null),
    VIDEOS("Videos", "videos"),
    SHORTS("Shorts", "videos"),
    CHANNELS("Channels", "channels"),
    LIVE("Live", "videos")
}

enum class SearchDurationFilter(val label: String) {
    ANY("Any length"),
    SHORT("Under 4m"),
    MEDIUM("4 - 20m"),
    LONG("20m+")
}

enum class SearchSortFilter(val label: String) {
    RELEVANCE("Relevance"),
    NEWEST("Upload date"),
    MOST_VIEWED("View count")
}

data class ContentRegionOption(
    val code: String,
    val label: String
)

object ContentRegions {
    val OPTIONS: List<ContentRegionOption> = listOf(
        ContentRegionOption("US", "United States (Global)"),
        ContentRegionOption("IN", "India"),
        ContentRegionOption("GB", "United Kingdom"),
        ContentRegionOption("CA", "Canada"),
        ContentRegionOption("AU", "Australia"),
        ContentRegionOption("JP", "Japan"),
        ContentRegionOption("KR", "South Korea"),
        ContentRegionOption("DE", "Germany"),
        ContentRegionOption("FR", "France"),
        ContentRegionOption("BR", "Brazil"),
        ContentRegionOption("ID", "Indonesia"),
        ContentRegionOption("AE", "UAE"),
        ContentRegionOption("SG", "Singapore"),
        ContentRegionOption("RU", "Russia"),
        ContentRegionOption("MX", "Mexico")
    )

    fun labelForCode(code: String): String {
        val norm = code.trim().uppercase()
        return OPTIONS.firstOrNull { it.code == norm }?.label ?: norm.ifBlank { "United States (Global)" }
    }
}

data class FeedPage(
    val videos: List<VideoItem>,
    val shorts: List<ShortItem> = emptyList(),
    val channels: List<ChannelSearchItem> = emptyList(),
    val nextPage: Page? = null
)
