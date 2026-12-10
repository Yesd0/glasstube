package com.glasstube.app.player

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.glasstube.app.data.extractor.HttpClientProvider
import com.glasstube.app.data.extractor.OkHttpDownloader

/**
 * Custom Media3 MediaSource.Factory using OkHttp + 1 MB Range chunking + SimpleCache
 * to eliminate YouTube CDN throttling while supporting adaptive merging, audio tracks,
 * audio-only mode, HLS live streams, and offline playback.
 */
@OptIn(UnstableApi::class)
class StreamMediaSourceFactory(context: Context) : MediaSource.Factory {

    private val okHttpDataSourceFactory = OkHttpDataSource.Factory(HttpClientProvider.sharedClient)
        .setUserAgent(OkHttpDownloader.DEFAULT_USER_AGENT)

    private val chunkedHttpFactory = ChunkedRangeDataSource.Factory(okHttpDataSourceFactory)

    private val cachedRemoteFactory = CacheDataSource.Factory()
        .setCache(MediaCacheProvider.getCache(context))
        .setUpstreamDataSourceFactory(chunkedHttpFactory)
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    private val localDataSourceFactory = DefaultDataSource.Factory(context.applicationContext)

    private val remoteDefaultFactory = DefaultMediaSourceFactory(cachedRemoteFactory)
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
        val audioOnly = extras.getBoolean(EXTRA_AUDIO_ONLY, false)
        val videoUrl = extras.getString(EXTRA_VIDEO_URL)
        val audioUrl = extras.getString(EXTRA_AUDIO_URL)

        val activeDataFactory = if (isLocal) localDataSourceFactory else cachedRemoteFactory
        val activeDefaultFactory = if (isLocal) localDefaultFactory else remoteDefaultFactory

        if (audioOnly && !audioUrl.isNullOrBlank()) {
            return ProgressiveMediaSource.Factory(activeDataFactory)
                .createMediaSource(MediaItem.fromUri(Uri.parse(audioUrl)))
        }

        if (!isLocal && isHls && !videoUrl.isNullOrBlank()) {
            return HlsMediaSource.Factory(okHttpDataSourceFactory)
                .createMediaSource(MediaItem.fromUri(Uri.parse(videoUrl)))
        }

        if (!videoUrl.isNullOrBlank() && !audioUrl.isNullOrBlank()) {
            val videoSource = ProgressiveMediaSource.Factory(activeDataFactory)
                .createMediaSource(MediaItem.fromUri(Uri.parse(videoUrl)))
            val audioSource = ProgressiveMediaSource.Factory(activeDataFactory)
                .createMediaSource(MediaItem.fromUri(Uri.parse(audioUrl)))
            return MergingMediaSource(true, videoSource, audioSource)
        }

        return activeDefaultFactory.createMediaSource(mediaItem)
    }

    companion object {
        const val EXTRA_VIDEO_URL = "extra_video_url"
        const val EXTRA_AUDIO_URL = "extra_audio_url"
        const val EXTRA_IS_HLS = "extra_is_hls"
        const val EXTRA_AUDIO_ONLY = "extra_audio_only"
        const val EXTRA_IS_LOCAL = "extra_is_local"
    }
}
