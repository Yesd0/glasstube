package com.glasstube.app.player

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.glasstube.app.MainActivity
import com.glasstube.app.R
import com.glasstube.app.data.extractor.HttpClientProvider
import com.glasstube.app.data.extractor.OkHttpDownloader
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors

/**
 * Foreground MediaSessionService powering background playback, 4K-tuned buffering,
 * interactive seekbar, -10s / +10s seek controls, and glowing circular channel-logo artwork
 * (never video thumbnails) in phone notifications.
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(20_000, 60_000, 1_000, 2_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .setBackBuffer(10_000, true)
            .build()

        val createdPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(StreamMediaSourceFactory(this))
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .build()
        exoPlayer = createdPlayer

        // Expose -10s / +10s seek controls instead of playlist prev/next in notification controls.
        val sessionPlayer = object : ForwardingPlayer(createdPlayer) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .remove(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .remove(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .remove(Player.COMMAND_SEEK_TO_NEXT)
                    .remove(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> false
                    else -> super.isCommandAvailable(command)
                }
            }
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val artworkDataFactory = OkHttpDataSource.Factory(HttpClientProvider.sharedClient)
            .setUserAgent(OkHttpDownloader.DEFAULT_USER_AGENT)
        val rawBitmapLoader = DataSourceBitmapLoader.Builder(this)
            .setDataSourceFactory(artworkDataFactory)
            .build()
        val bitmapLoader = CacheBitmapLoader(GlowChannelBitmapLoader(rawBitmapLoader))

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notif_pixel_yt)
            }
        setMediaNotificationProvider(notificationProvider)

        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(sessionActivity)
            .setBitmapLoader(bitmapLoader)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        stopAndReleaseAllPlayback()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stopAndReleaseAllPlayback()
        super.onDestroy()
    }

    private fun stopAndReleaseAllPlayback() {
        exoPlayer?.run {
            playWhenReady = false
            stop()
            clearMediaItems()
        }
        mediaSession?.release()
        mediaSession = null
        exoPlayer?.release()
        exoPlayer = null
    }
}

/**
 * Frames the circular YouTube channel avatar inside glowing monochrome side halos
 * so phone notifications display a crisp channel emblem instead of video thumbnails.
 */
@OptIn(UnstableApi::class)
private class GlowChannelBitmapLoader(
    private val delegate: BitmapLoader
) : BitmapLoader {

    override fun supportsMimeType(mimeType: String): Boolean = delegate.supportsMimeType(mimeType)

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val decoded = delegate.decodeBitmap(data)
        val transformed = Futures.transform(
            decoded,
            { bmp -> runCatching { renderGlowingChannelBitmap(bmp) }.getOrElse { renderGlowingChannelBitmap(null) } },
            MoreExecutors.directExecutor()
        )
        return Futures.catching(
            transformed,
            Exception::class.java,
            { renderGlowingChannelBitmap(null) },
            MoreExecutors.directExecutor()
        )
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        if (uri.scheme == "glasstube") {
            return Futures.immediateFuture(renderGlowingChannelBitmap(null))
        }
        val loaded = delegate.loadBitmap(uri)
        val transformed = Futures.transform(
            loaded,
            { bmp -> runCatching { renderGlowingChannelBitmap(bmp) }.getOrElse { renderGlowingChannelBitmap(null) } },
            MoreExecutors.directExecutor()
        )
        return Futures.catching(
            transformed,
            Exception::class.java,
            { renderGlowingChannelBitmap(null) },
            MoreExecutors.directExecutor()
        )
    }

    override fun loadBitmapFromMetadata(metadata: MediaMetadata): ListenableFuture<Bitmap>? {
        val uri = metadata.artworkUri
        if (uri != null) return loadBitmap(uri)
        val data = metadata.artworkData
        if (data != null) return decodeBitmap(data)
        return Futures.immediateFuture(renderGlowingChannelBitmap(null))
    }

    private fun renderGlowingChannelBitmap(source: Bitmap?): Bitmap {
        val size = 384
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val center = size / 2f

        // Obsidian base
        canvas.drawColor(Color.rgb(6, 6, 9))

        // Luminous monochrome side edge-glow sweeps
        val leftGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, center, size * 0.34f, center,
                intArrayOf(Color.argb(135, 255, 255, 255), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size * 0.34f, size.toFloat(), leftGlow)

        val rightGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                size.toFloat(), center, size * 0.66f, center,
                intArrayOf(Color.argb(135, 255, 255, 255), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(size * 0.66f, 0f, size.toFloat(), size.toFloat(), rightGlow)

        // Radial halo around circular channel icon
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                center, center, size * 0.45f,
                intArrayOf(
                    Color.argb(185, 255, 255, 255),
                    Color.argb(72, 235, 235, 245),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.42f, 0.72f, 1.0f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(center, center, size * 0.45f, haloPaint)

        val avatarRadius = size * 0.31f
        if (source != null && !source.isRecycled && source.width > 0 && source.height > 0) {
            val scale = maxOf(
                (avatarRadius * 2f) / source.width,
                (avatarRadius * 2f) / source.height
            )
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(
                    center - (source.width * scale) / 2f,
                    center - (source.height * scale) / 2f
                )
            }
            val shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(matrix)
            }
            val avatarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = shader
            }
            canvas.drawCircle(center, center, avatarRadius, avatarPaint)
        } else {
            val innerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(18, 18, 24)
            }
            canvas.drawCircle(center, center, avatarRadius, innerFill)

            val playPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
            }
            val tri = Path().apply {
                moveTo(center - 24f, center - 34f)
                lineTo(center + 40f, center)
                lineTo(center - 24f, center + 34f)
                close()
            }
            canvas.drawPath(tri, playPaint)
        }

        // Specular glowing ring border around the circular channel icon
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.argb(235, 255, 255, 255)
        }
        canvas.drawCircle(center, center, avatarRadius, rimPaint)
        return out
    }
}
