package com.glasstube.app.download

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
import com.glasstube.app.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer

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

    /**
     * Exports a completed download to public device storage (Movies/PixcleTube or Music/PixcleTube),
     * automatically muxing adaptive MP4+M4A video+audio pairs into a single playable MP4 when needed.
     */
    suspend fun exportToDeviceStorage(download: DownloadEntity): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val vFile = download.localVideoPath?.let { File(it) }?.takeIf { it.exists() }
                val aFile = download.localAudioPath?.let { File(it) }?.takeIf { it.exists() }
                require(vFile != null || aFile != null) { "Downloaded file missing from internal storage." }

                val safeTitle = Formatters.sanitizeFileName(download.title).ifBlank { "PixcleTube_Media" }
                var tempMuxed: File? = null

                val (sourceFile, targetExt, isAudio) = when {
                    download.isAudioOnly || vFile == null -> {
                        val f = aFile ?: vFile!!
                        Triple(f, f.extension.ifBlank { "m4a" }, true)
                    }
                    aFile != null && vFile.extension.equals("mp4", true) && aFile.extension.equals("m4a", true) -> {
                        val outTemp = File(appContext.cacheDir, "${safeTitle}_export.mp4")
                        val muxedOk = muxVideoAndAudio(vFile, aFile, outTemp)
                        if (muxedOk && outTemp.exists() && outTemp.length() > 0L) {
                            tempMuxed = outTemp
                            Triple(outTemp, "mp4", false)
                        } else {
                            outTemp.delete()
                            Triple(vFile, vFile.extension.ifBlank { "mp4" }, false)
                        }
                    }
                    else -> Triple(vFile, vFile.extension.ifBlank { "mp4" }, false)
                }

                try {
                    val fileName = "${safeTitle}_${System.currentTimeMillis() % 10000}.$targetExt"
                    val mimeType = when {
                        isAudio && targetExt.equals("webm", true) -> "audio/webm"
                        isAudio -> "audio/mp4"
                        targetExt.equals("webm", true) -> "video/webm"
                        else -> "video/mp4"
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val resolver = appContext.contentResolver
                        val relativeDir = if (isAudio) {
                            "${Environment.DIRECTORY_MUSIC}/PixcleTube"
                        } else {
                            "${Environment.DIRECTORY_MOVIES}/PixcleTube"
                        }
                        val collection = if (isAudio) {
                            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                        } else {
                            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                        }
                        val values = ContentValues().apply {
                            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                            put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                            put(MediaStore.MediaColumns.IS_PENDING, 1)
                        }
                        val uri = resolver.insert(collection, values)
                            ?: error("Could not create destination in device storage.")
                        try {
                            resolver.openOutputStream(uri)?.use { out ->
                                FileInputStream(sourceFile).use { input ->
                                    input.copyTo(out, 64 * 1024)
                                }
                            } ?: error("Failed writing to device storage.")
                            values.clear()
                            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                            resolver.update(uri, values, null, null)
                        } catch (e: Throwable) {
                            resolver.delete(uri, null, null)
                            throw e
                        }
                        "Saved to $relativeDir/$fileName"
                    } else {
                        @Suppress("DEPRECATION")
                        val pubDir = File(
                            Environment.getExternalStoragePublicDirectory(
                                if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
                            ),
                            "PixcleTube"
                        ).apply { mkdirs() }
                        val dest = File(pubDir, fileName)
                        FileInputStream(sourceFile).use { input ->
                            FileOutputStream(dest).use { out ->
                                input.copyTo(out, 64 * 1024)
                            }
                        }
                        "Saved to ${dest.absolutePath}"
                    }
                } finally {
                    tempMuxed?.delete()
                }
            }
        }

    private fun muxVideoAndAudio(videoFile: File, audioFile: File, outputFile: File): Boolean {
        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            videoExtractor.setDataSource(videoFile.absolutePath)
            audioExtractor.setDataSource(audioFile.absolutePath)

            val vTrackIdx = (0 until videoExtractor.trackCount).firstOrNull {
                videoExtractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: return false
            val aTrackIdx = (0 until audioExtractor.trackCount).firstOrNull {
                audioExtractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return false

            videoExtractor.selectTrack(vTrackIdx)
            audioExtractor.selectTrack(aTrackIdx)

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outVTrack = muxer.addTrack(videoExtractor.getTrackFormat(vTrackIdx))
            val outATrack = muxer.addTrack(audioExtractor.getTrackFormat(aTrackIdx))
            muxer.start()

            val buffer = ByteBuffer.allocate(512 * 1024)
            val info = MediaCodec.BufferInfo()

            while (true) {
                info.offset = 0
                info.size = videoExtractor.readSampleData(buffer, 0)
                if (info.size < 0) break
                info.presentationTimeUs = videoExtractor.sampleTime
                info.flags = videoExtractor.sampleFlags
                muxer.writeSampleData(outVTrack, buffer, info)
                videoExtractor.advance()
            }

            while (true) {
                info.offset = 0
                info.size = audioExtractor.readSampleData(buffer, 0)
                if (info.size < 0) break
                info.presentationTimeUs = audioExtractor.sampleTime
                info.flags = audioExtractor.sampleFlags
                muxer.writeSampleData(outATrack, buffer, info)
                audioExtractor.advance()
            }
            muxer.stop()
            true
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { muxer?.release() }
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor.release() }
        }
    }

    private fun workNameFor(videoUrl: String): String = "download_${videoUrl.hashCode()}"
}
