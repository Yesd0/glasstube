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
import com.glasstube.app.data.extractor.OkHttpDownloader
import com.glasstube.app.data.local.DownloadStatus
import com.glasstube.app.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.util.concurrent.atomic.AtomicLong

/**
 * WorkManager worker that downloads progressive or adaptive video+audio streams
 * using 4-way parallel 1 MB HTTP Range chunks to avoid YouTube CDN throttling.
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
        val title = inputData.getString(KEY_TITLE) ?: "PixcleTube Video"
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
        val videoFile = if (!isAudioOnly && streamVideoUrl != null && streamVideoUrl.isNotBlank()) {
            File(baseDir, "$slug.$videoExt")
        } else null
        val audioFile = if (streamAudioUrl != null && streamAudioUrl.isNotBlank()) {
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

            val videoLength = if (videoFile != null && streamVideoUrl != null && streamVideoUrl.isNotBlank()) {
                probeTotalBytes(streamVideoUrl)
            } else 0L
            val audioLength = if (audioFile != null && streamAudioUrl != null && streamAudioUrl.isNotBlank()) {
                probeTotalBytes(streamAudioUrl)
            } else 0L

            val knownTotalBytes = (videoLength.coerceAtLeast(0L) + audioLength.coerceAtLeast(0L))
            val completedOffset = AtomicLong(0L)
            val lastNotificationMs = AtomicLong(0L)

            suspend fun reportCombinedProgress(currentTrackBytes: Long, currentTrackTotal: Long) {
                val downloadedSoFar = completedOffset.get() + currentTrackBytes
                val totalEstimate = if (knownTotalBytes > 0L) knownTotalBytes else currentTrackTotal
                val pct = if (totalEstimate > 0L) {
                    ((downloadedSoFar * 100L) / totalEstimate).toInt().coerceIn(0, 99)
                } else 0
                val now = System.currentTimeMillis()
                val prev = lastNotificationMs.get()
                if (now - prev >= 350L && lastNotificationMs.compareAndSet(prev, now)) {
                    updateProgressAsync(
                        videoUrl = videoUrl,
                        notificationId = notificationId,
                        title = title,
                        progress = pct,
                        downloadedBytes = downloadedSoFar,
                        totalBytes = totalEstimate
                    )
                }
            }

            if (videoFile != null && streamVideoUrl != null && streamVideoUrl.isNotBlank()) {
                val bytes = downloadParallelOrLinear(
                    url = streamVideoUrl,
                    target = videoFile,
                    knownTotal = videoLength,
                    onProgress = { dl, tot -> reportCombinedProgress(dl, tot) }
                )
                completedOffset.addAndGet(bytes)
            }

            if (audioFile != null && streamAudioUrl != null && streamAudioUrl.isNotBlank()) {
                val bytes = downloadParallelOrLinear(
                    url = streamAudioUrl,
                    target = audioFile,
                    knownTotal = audioLength,
                    onProgress = { dl, tot -> reportCombinedProgress(dl, tot) }
                )
                completedOffset.addAndGet(bytes)
            }

            val totalFinal = completedOffset.get()
            database.downloadDao().updateProgress(
                videoUrl = videoUrl,
                status = DownloadStatus.COMPLETED,
                progress = 100,
                downloadedBytes = totalFinal,
                totalBytes = totalFinal,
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

    private fun probeTotalBytes(url: String): Long {
        return runCatching {
            val probeReq = Request.Builder()
                .url(url)
                .header("User-Agent", OkHttpDownloader.DEFAULT_USER_AGENT)
                .header("Range", "bytes=0-0")
                .build()
            httpClient.newCall(probeReq).execute().use { resp ->
                if (resp.code == 206) {
                    val contentRange = resp.header("Content-Range").orEmpty()
                    val slashIdx = contentRange.lastIndexOf('/')
                    if (slashIdx != -1 && slashIdx < contentRange.length - 1) {
                        return@runCatching contentRange.substring(slashIdx + 1).trim().toLongOrNull() ?: -1L
                    }
                }
                if (resp.isSuccessful) {
                    resp.body.contentLength()
                } else -1L
            }
        }.getOrDefault(-1L)
    }

    private suspend fun downloadParallelOrLinear(
        url: String,
        target: File,
        knownTotal: Long,
        onProgress: suspend (downloaded: Long, total: Long) -> Unit
    ): Long {
        if (knownTotal <= CHUNK_SIZE_BYTES) {
            return downloadSingleStream(url, target, onProgress)
        }

        RandomAccessFile(target, "rw").use { raf ->
            raf.setLength(knownTotal)
        }

        val downloadedAtomic = AtomicLong(0L)
        val semaphore = Semaphore(PARALLEL_CONNECTIONS)
        val ranges = buildList {
            var start = 0L
            while (start < knownTotal) {
                val end = minOf(start + CHUNK_SIZE_BYTES - 1L, knownTotal - 1L)
                add(start to end)
                start = end + 1L
            }
        }

        FileChannel.open(
            target.toPath(),
            StandardOpenOption.CREATE,
            StandardOpenOption.WRITE
        ).use { channel ->
            coroutineScope {
                ranges.map { (start, end) ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            val bytes = fetchChunkWithRetry(url, start, end)
                            var offsetInBuf = 0
                            val buf = ByteBuffer.wrap(bytes)
                            while (buf.hasRemaining()) {
                                val written = channel.write(buf, start + offsetInBuf)
                                offsetInBuf += written
                            }
                            val currentTotal = downloadedAtomic.addAndGet(bytes.size.toLong())
                            onProgress(currentTotal, knownTotal)
                        }
                    }
                }.awaitAll()
            }
        }
        return knownTotal
    }

    private fun fetchChunkWithRetry(url: String, start: Long, end: Long): ByteArray {
        var lastError: Exception? = null
        repeat(3) {
            if (isStopped) throw IllegalStateException("Download cancelled")
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", OkHttpDownloader.DEFAULT_USER_AGENT)
                    .header("Range", "bytes=$start-$end")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        throw IllegalStateException("HTTP ${response.code} for chunk $start-$end")
                    }
                    return response.body.bytes()
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Failed to fetch chunk $start-$end")
    }

    private suspend fun downloadSingleStream(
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
                        onProgress(copied, totalLength)
                    }
                    output.flush()
                }
            }
            return copied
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
        private const val CHUNK_SIZE_BYTES = 1024L * 1024L
        private const val PARALLEL_CONNECTIONS = 4

        const val KEY_VIDEO_URL = "video_url"
        const val KEY_TITLE = "title"
        const val KEY_STREAM_VIDEO_URL = "stream_video_url"
        const val KEY_STREAM_AUDIO_URL = "stream_audio_url"
        const val KEY_VIDEO_EXT = "video_ext"
        const val KEY_AUDIO_EXT = "audio_ext"
        const val KEY_IS_AUDIO_ONLY = "is_audio_only"
    }
}
