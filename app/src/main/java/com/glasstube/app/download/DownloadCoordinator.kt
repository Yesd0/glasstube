package com.glasstube.app.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.glasstube.app.data.extractor.AudioStreamOption
import com.glasstube.app.data.extractor.VideoDetails
import com.glasstube.app.data.extractor.VideoStreamOption
import com.glasstube.app.data.local.DownloadDao
import com.glasstube.app.data.local.DownloadEntity
import com.glasstube.app.data.local.DownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * Enqueues offline video or audio-only downloads and manages local media cleanup.
 */
class DownloadCoordinator(
    context: Context,
    private val downloadDao: DownloadDao
) {
    private val appContext = context.applicationContext
    private val workManager = WorkManager.getInstance(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun enqueueVideoDownload(
        details: VideoDetails,
        quality: VideoStreamOption?,
        audio: AudioStreamOption?,
        audioOnly: Boolean
    ) {
        val resolvedAudio = audio ?: details.audioStreams.firstOrNull()
        val resolvedVideo = if (audioOnly) null else (quality ?: details.videoStreams.firstOrNull())
        val needsAudioTrack = audioOnly || resolvedVideo?.isVideoOnly == true
        val streamAudioUrl = if (needsAudioTrack) resolvedAudio?.url else null
        val streamVideoUrl = resolvedVideo?.url

        if (streamVideoUrl.isNullOrBlank() && streamAudioUrl.isNullOrBlank()) return

        val qualityLabel = if (audioOnly) {
            "Audio • ${resolvedAudio?.shortLabel ?: "Default"} (${resolvedAudio?.bitrateKbps ?: 128} kbps)"
        } else {
            val base = resolvedVideo?.qualityLabel ?: "Video"
            if (resolvedVideo?.isVideoOnly == true && resolvedAudio != null && details.audioStreams.size > 1) {
                "$base • ${resolvedAudio.shortLabel}"
            } else base
        }

        val videoExt = if (resolvedVideo?.formatName?.contains("WEBM", ignoreCase = true) == true) {
            "webm"
        } else {
            "mp4"
        }
        val audioExt = if (resolvedAudio?.formatName?.contains("WEBM", ignoreCase = true) == true) {
            "webm"
        } else {
            "m4a"
        }

        scope.launch {
            downloadDao.upsert(
                DownloadEntity(
                    videoUrl = details.url,
                    title = details.title,
                    channelName = details.channelName,
                    channelAvatarUrl = details.channelAvatarUrl,
                    thumbnailUrl = details.thumbnailUrl,
                    durationSeconds = details.durationSeconds,
                    qualityLabel = qualityLabel,
                    isAudioOnly = audioOnly,
                    localVideoPath = null,
                    localAudioPath = null,
                    status = DownloadStatus.QUEUED,
                    progressPercent = 0,
                    downloadedBytes = 0L,
                    totalBytes = 0L
                )
            )

            val input = Data.Builder()
                .putString(VideoDownloadWorker.KEY_VIDEO_URL, details.url)
                .putString(VideoDownloadWorker.KEY_TITLE, details.title)
                .putString(VideoDownloadWorker.KEY_STREAM_VIDEO_URL, streamVideoUrl)
                .putString(VideoDownloadWorker.KEY_STREAM_AUDIO_URL, streamAudioUrl)
                .putString(VideoDownloadWorker.KEY_VIDEO_EXT, videoExt)
                .putString(VideoDownloadWorker.KEY_AUDIO_EXT, audioExt)
                .putBoolean(VideoDownloadWorker.KEY_IS_AUDIO_ONLY, audioOnly)
                .build()

            val request = OneTimeWorkRequestBuilder<VideoDownloadWorker>()
                .setInputData(input)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()

            workManager.enqueueUniqueWork(
                workNameFor(details.url),
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    fun deleteDownload(download: DownloadEntity) {
        workManager.cancelUniqueWork(workNameFor(download.videoUrl))
        scope.launch {
            download.localVideoPath?.let { File(it).delete() }
            download.localAudioPath?.let { File(it).delete() }
            downloadDao.delete(download.videoUrl)
        }
    }

    private fun workNameFor(videoUrl: String): String = "download_${videoUrl.hashCode()}"
}
