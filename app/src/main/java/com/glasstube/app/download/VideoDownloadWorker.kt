package com.glasstube.app.download

import android.app.Notification
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.glasstube.app.GlassTubeApplication
import com.glasstube.app.R
import com.glasstube.app.data.extractor.OkHttpDownloader
import com.glasstube.app.data.local.DownloadStatus
import com.glasstube.app.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

/**
 * WorkManager worker that downloads progressive or adaptive video+audio streams
 * into app-private Downloads storage and tracks live progress in Room.
 */
class VideoDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val database by lazy {
        (applicationContext as GlassTubeApplication).database
    }
    private val httpClient by lazy {
        (applicationContext as GlassTubeApplication).youtubeRepository.downloader.client
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val videoUrl = inputData.getString(KEY_VIDEO_URL) ?: return@withContext Result.failure()
        val title = inputData.getString(KEY_TITLE) ?: "GlassTube Video"
        val streamVideoUrl = inputData.getString(KEY_STREAM_VIDEO_URL)
        val streamAudioUrl = inputData.getString(KEY_STREAM_AUDIO_URL)
        val videoExt = inputData.getString(KEY_VIDEO_EXT) ?: "mp4"
        val audioExt = inputData.getString(KEY_AUDIO_EXT) ?: "m4a"
        val isAudioOnly = inputData.getBoolean(KEY_IS_AUDIO_ONLY, false)

        val baseDir = File(
            applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: applicationContext.filesDir,
            "glasstube"
        ).apply { mkdirs() }

        val slug = "${Formatters.sanitizeFileName(title)}_${videoUrl.hashCode().toUInt()}"
        val videoFile = if (!isAudioOnly && !streamVideoUrl.isNullOrBlank()) {
            File(baseDir, "$slug.$videoExt")
        } else null
        val audioFile = if (!streamAudioUrl.isNullOrBlank()) {
            File(baseDir, "${slug}_audio.$audioExt")
        } else null

        if (videoFile == null && audioFile == null) {
            return@withContext Result.failure()
        }

        val notificationId = videoUrl.hashCode() and 0x7FFFFFFF
        setForeground(createForegroundInfo(notificationId, title, 0))

        return@withContext try {
            database.downloadDao().updateProgress(
                videoUrl = videoUrl,
                status = DownloadStatus.DOWNLOADING,
                progress = 0,
                downloadedBytes = 0L,
                totalBytes = 0L,
                localVideoPath = null,
                localAudioPath = null,
                errorMessage = null
            )

            val totalStages = listOfNotNull(videoFile, audioFile).size
            var stageIndex = 0
            var cumulativeBytes = 0L

            if (videoFile != null && streamVideoUrl != null && streamVideoUrl.isNotBlank()) {
                val stageBytes = downloadFile(
                    url = streamVideoUrl,
                    target = videoFile,
                    onProgress = { downloaded, total ->
                        val stagePct = if (total > 0) (downloaded * 100 / total).toInt() else 0
                        val overallPct = ((stageIndex * 100) + stagePct) / totalStages
                        updateProgressAsync(
                            videoUrl = videoUrl,
                            notificationId = notificationId,
                            title = title,
                            progress = overallPct.coerceIn(0, 99),
                            downloadedBytes = cumulativeBytes + downloaded,
                            totalBytes = total
                        )
                    }
                )
                cumulativeBytes += stageBytes
                stageIndex++
            }

            if (audioFile != null && streamAudioUrl != null && streamAudioUrl.isNotBlank()) {
                val stageBytes = downloadFile(
                    url = streamAudioUrl,
                    target = audioFile,
                    onProgress = { downloaded, total ->
                        val stagePct = if (total > 0) (downloaded * 100 / total).toInt() else 0
                        val overallPct = ((stageIndex * 100) + stagePct) / totalStages
                        updateProgressAsync(
                            videoUrl = videoUrl,
                            notificationId = notificationId,
                            title = title,
                            progress = overallPct.coerceIn(0, 99),
                            downloadedBytes = cumulativeBytes + downloaded,
                            totalBytes = cumulativeBytes + total
                        )
                    }
                )
                cumulativeBytes += stageBytes
            }

            database.downloadDao().updateProgress(
                videoUrl = videoUrl,
                status = DownloadStatus.COMPLETED,
                progress = 100,
                downloadedBytes = cumulativeBytes,
                totalBytes = cumulativeBytes,
                localVideoPath = videoFile?.absolutePath,
                localAudioPath = audioFile?.absolutePath,
                errorMessage = null
            )
            Result.success()
        } catch (e: Exception) {
            videoFile?.delete()
            audioFile?.delete()
            database.downloadDao().updateProgress(
                videoUrl = videoUrl,
                status = DownloadStatus.FAILED,
                progress = 0,
                downloadedBytes = 0L,
                totalBytes = 0L,
                localVideoPath = null,
                localAudioPath = null,
                errorMessage = e.localizedMessage ?: "Download failed"
            )
            Result.failure()
        }
    }

    private suspend fun updateProgressAsync(
        videoUrl: String,
        notificationId: Int,
        title: String,
        progress: Int,
        downloadedBytes: Long,
        totalBytes: Long
    ) {
        setForeground(createForegroundInfo(notificationId, title, progress))
        database.downloadDao().updateProgress(
            videoUrl = videoUrl,
            status = DownloadStatus.DOWNLOADING,
            progress = progress,
            downloadedBytes = downloadedBytes,
            totalBytes = totalBytes,
            localVideoPath = null,
            localAudioPath = null,
            errorMessage = null
        )
    }

    private suspend fun downloadFile(
        url: String,
        target: File,
        onProgress: suspend (downloaded: Long, total: Long) -> Unit
    ): Long {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", OkHttpDownloader.DEFAULT_USER_AGENT)
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} while downloading media")
            }
            val body = response.body
            val totalLength = body.contentLength()
            var copied = 0L
            var lastReportedAt = 0L

            body.byteStream().use { input ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        if (isStopped) {
                            throw IllegalStateException("Download cancelled")
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        copied += read
                        val now = System.currentTimeMillis()
                        if (now - lastReportedAt >= 500L) {
                            lastReportedAt = now
                            onProgress(copied, totalLength)
                        }
                    }
                    output.flush()
                }
            }
            return copied
        }
    }

    private fun createForegroundInfo(notificationId: Int, title: String, progress: Int): ForegroundInfo {
        val notification: Notification = NotificationCompat.Builder(
            applicationContext,
            GlassTubeApplication.DOWNLOAD_CHANNEL_ID
        )
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText("Downloading offline media ($progress%)")
            .setProgress(100, progress, progress == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    companion object {
        const val KEY_VIDEO_URL = "video_url"
        const val KEY_TITLE = "title"
        const val KEY_STREAM_VIDEO_URL = "stream_video_url"
        const val KEY_STREAM_AUDIO_URL = "stream_audio_url"
        const val KEY_VIDEO_EXT = "video_ext"
        const val KEY_AUDIO_EXT = "audio_ext"
        const val KEY_IS_AUDIO_ONLY = "is_audio_only"
    }
}
