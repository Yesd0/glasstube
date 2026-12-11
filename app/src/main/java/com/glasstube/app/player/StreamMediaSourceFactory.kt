package com.glasstube.app.player

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.glasstube.app.data.extractor.HttpClientProvider
import com.glasstube.app.data.extractor.OkHttpDownloader
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper

/**
 * Custom Media3 MediaSource.Factory using OkHttp + 4 MB lookahead Range chunking
 * without disk-cache lock contention so 4K/60fps streams play smoothly.
 */
@OptIn(UnstableApi::class)
class StreamMediaSourceFactory(context: Context) : MediaSource.Factory {

    private val okHttpDataSourceFactory = OkHttpDataSource.Factory(HttpClientProvider.sharedClient)
        .setUserAgent(OkHttpDownloader.DEFAULT_USER_AGENT)

    // Dedicated client used only for HLS/DASH live manifests so normal VOD playback stays untouched.
    private val liveManifestHttpClient = HttpClientProvider.sharedClient.newBuilder()
        .addInterceptor { chain ->
            val orig = chain.request()
            val urlStr = orig.url.toString()
            val builder = orig.newBuilder()
            if (YoutubeParsingHelper.isVisionOsStreamingUrl(urlStr)) {
                builder.header("User-Agent", YoutubeParsingHelper.getVisionOsUserAgent(null))
            }
            if (YoutubeParsingHelper.isWebStreamingUrl(urlStr)) {
                builder
                    .header("Origin", "https://www.youtube.com")
                    .header("Referer", "https://www.youtube.com")
            }
            chain.proceed(builder.build())
        }
        .build()

    private val liveManifestDataFactory = OkHttpDataSource.Factory(liveManifestHttpClient)

    private val chunkedHttpFactory = ChunkedRangeDataSource.Factory(okHttpDataSourceFactory)
    private val localDataSourceFactory = DefaultDataSource.Factory(context.applicationContext)

    private val remoteDefaultFactory = DefaultMediaSourceFactory(chunkedHttpFactory)
    private val localDefaultFactory = DefaultMediaSourceFactory(localDataSourceFactory)

    override fun setDrmSessionManagerProvider(
        drmSessionManagerProvider: DrmSessionManagerProvider
    ): MediaSource.Factory {
        remoteDefaultFactory.setDrmSessionManagerProvider(drmSessionManagerProvider)
        localDefaultFactory.setDrmSessionManagerProvider(drmSessionManagerProvider)
        return this
    }

    override fun setLoadErrorHandlingPolicy(
        loadErrorHandlingPolicy: LoadErrorHandlingPolicy
    ): MediaSource.Factory {
        remoteDefaultFactory.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
        localDefaultFactory.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
        return this
    }

    override fun getSupportedTypes(): IntArray = remoteDefaultFactory.supportedTypes

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val extras: Bundle? = mediaItem.requestMetadata.extras
        if (extras == null) {
            return remoteDefaultFactory.createMediaSource(mediaItem)
        }

        val isLocal = extras.getBoolean(EXTRA_IS_LOCAL, false)
        val isHls = extras.getBoolean(EXTRA_IS_HLS, false)
        val isDash = extras.getBoolean(EXTRA_IS_DASH, false)
        val audioOnly = extras.getBoolean(EXTRA_AUDIO_ONLY, false)
        val videoUrl = extras.getString(EXTRA_VIDEO_URL)
        val audioUrl = extras.getString(EXTRA_AUDIO_URL)

        val activeDataFactory = if (isLocal) localDataSourceFactory else chunkedHttpFactory
        val activeDefaultFactory = if (isLocal) localDefaultFactory else remoteDefaultFactory

        if (audioOnly && !audioUrl.isNullOrBlank()) {
            val audioMediaItem = mediaItem.buildUpon().setUri(Uri.parse(audioUrl)).build()
            return ProgressiveMediaSource.Factory(activeDataFactory)
                .createMediaSource(audioMediaItem)
        }

        if (!isLocal && isDash && !videoUrl.isNullOrBlank()) {
            val dashMediaItem = mediaItem.buildUpon().setUri(Uri.parse(videoUrl)).build()
            return DashMediaSource.Factory(liveManifestDataFactory)
                .createMediaSource(dashMediaItem)
        }

        if (!isLocal && isHls && !videoUrl.isNullOrBlank()) {
            val hlsMediaItem = mediaItem.buildUpon().setUri(Uri.parse(videoUrl)).build()
            return HlsMediaSource.Factory(liveManifestDataFactory)
                .createMediaSource(hlsMediaItem)
        }

        val subtitleConfigs = mediaItem.localConfiguration?.subtitleConfigurations.orEmpty()
        val subtitleSources = if (!audioOnly && subtitleConfigs.isNotEmpty()) {
            val subFactory = SingleSampleMediaSource.Factory(okHttpDataSourceFactory)
            subtitleConfigs.map { cfg -> subFactory.createMediaSource(cfg, C.TIME_UNSET) }
        } else {
            emptyList()
        }

        val coreSource: MediaSource = when {
            !videoUrl.isNullOrBlank() && !audioUrl.isNullOrBlank() -> {
                val videoMediaItem = mediaItem.buildUpon().setUri(Uri.parse(videoUrl)).build()
                val audioMediaItem = mediaItem.buildUpon().setUri(Uri.parse(audioUrl)).build()
                val videoSource = ProgressiveMediaSource.Factory(activeDataFactory)
                    .createMediaSource(videoMediaItem)
                val audioSource = ProgressiveMediaSource.Factory(activeDataFactory)
                    .createMediaSource(audioMediaItem)
                MergingMediaSource(true, videoSource, audioSource)
            }
            !videoUrl.isNullOrBlank() -> {
                val videoMediaItem = mediaItem.buildUpon().setUri(Uri.parse(videoUrl)).build()
                ProgressiveMediaSource.Factory(activeDataFactory)
                    .createMediaSource(videoMediaItem)
            }
            else -> activeDefaultFactory.createMediaSource(mediaItem)
        }

        return if (subtitleSources.isNotEmpty()) {
            MergingMediaSource(true, *listOf(coreSource).plus(subtitleSources).toTypedArray())
        } else {
            coreSource
        }
    }

    companion object {
        const val EXTRA_VIDEO_URL = "extra_video_url"
        const val EXTRA_AUDIO_URL = "extra_audio_url"
        const val EXTRA_IS_HLS = "extra_is_hls"
        const val EXTRA_IS_DASH = "extra_is_dash"
        const val EXTRA_AUDIO_ONLY = "extra_audio_only"
        const val EXTRA_IS_LOCAL = "extra_is_local"
    }
}
