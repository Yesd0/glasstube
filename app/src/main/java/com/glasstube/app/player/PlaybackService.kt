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
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.glasstube.app.MainActivity
import com.glasstube.app.R
import com.glasstube.app.data.extractor.HttpClientProvider
import com.glasstube.app.data.extractor.OkHttpDownloader
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors

/**
 * Foreground MediaSessionService powering background playback, 4K-tuned buffering,
 * interactive notification seekbar, +10s forward / Stop controls, and glowing
 * channel-avatar notification artwork (never video thumbnails).
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    private val cmdForward10 = SessionCommand(ACTION_FORWARD_10, Bundle.EMPTY)
    private val cmdStop = SessionCommand(ACTION_STOP_PLAYBACK, Bundle.EMPTY)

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

        val forwardButton = CommandButton.Builder()
            .setDisplayName("Forward 10s")
            .setSessionCommand(cmdForward10)
            .setIconResId(R.drawable.ic_notif_forward_10)
            .build()
        val stopButton = CommandButton.Builder()
            .setDisplayName("Stop")
            .setSessionCommand(cmdStop)
            .setIconResId(R.drawable.ic_notif_stop)
            .build()
        val customButtons = listOf(forwardButton, stopButton)

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notif_pixel_yt)
            }
        setMediaNotificationProvider(notificationProvider)

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val base = super.onConnect(session, controller)
                val sessionCommands = base.availableSessionCommands.buildUpon()
                    .add(cmdForward10)
                    .add(cmdStop)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .setAvailablePlayerCommands(base.availablePlayerCommands)
                    .build()
            }

            override fun onPostConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ) {
                super.onPostConnect(session, controller)
                session.setCustomLayout(customButtons)
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                return when (customCommand.customAction) {
                    ACTION_FORWARD_10 -> {
                        session.player.seekForward()
                        Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }

                    ACTION_STOP_PLAYBACK -> {
                        session.player.stop()
                        session.player.clearMediaItems()
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }

                    else -> super.onCustomCommand(session, controller, customCommand, args)
                }
            }
        }

        mediaSession = MediaSession.Builder(this, createdPlayer)
            .setSessionActivity(sessionActivity)
            .setBitmapLoader(bitmapLoader)
            .setCallback(callback)
            .build()
            .also { session ->
                session.setCustomLayout(customButtons)
            }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val activePlayer = mediaSession?.player
        if (activePlayer == null || !activePlayer.playWhenReady || activePlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        exoPlayer = null
        super.onDestroy()
    }

    companion object {
        private const val ACTION_FORWARD_10 = "com.glasstube.app.ACTION_FORWARD_10"
        private const val ACTION_STOP_PLAYBACK = "com.glasstube.app.ACTION_STOP_PLAYBACK"
    }
}

/**
 * Wraps Media3's BitmapLoader to frame the circular YouTube channel avatar inside
 * glowing monochrome side halos so notifications never display flat video thumbnails.
 */
@OptIn(UnstableApi::class)
private class GlowChannelBitmapLoader(
    private val delegate: BitmapLoader
) : BitmapLoader {

    override fun supportsMimeType(mimeType: String): Boolean = delegate.supportsMimeType(mimeType)

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val decoded = delegate.decodeBitmap(data)
        return Futures.transform(
            decoded,
            { bmp -> renderGlowingChannelBitmap(bmp) },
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
        val size = 512
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val center = size / 2f

        // Obsidian base
        canvas.drawColor(Color.rgb(6, 6, 9))

        // Luminous left & right edge side-glow sweeps
        val leftGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, center, size * 0.34f, center,
                intArrayOf(Color.argb(125, 255, 255, 255), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size * 0.34f, size.toFloat(), leftGlow)

        val rightGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                size.toFloat(), center, size * 0.66f, center,
                intArrayOf(Color.argb(125, 255, 255, 255), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(size * 0.66f, 0f, size.toFloat(), size.toFloat(), rightGlow)

        // Radial halo around circular channel icon
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                center, center, size * 0.44f,
                intArrayOf(
                    Color.argb(175, 255, 255, 255),
                    Color.argb(65, 235, 235, 245),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.42f, 0.72f, 1.0f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(center, center, size * 0.44f, haloPaint)

        val avatarRadius = size * 0.31f
        if (source != null && source.width > 0 && source.height > 0) {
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
                color = Color.rgb(20, 20, 26)
            }
            canvas.drawCircle(center, center, avatarRadius, innerFill)

            val playPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
            }
            val tri = Path().apply {
                moveTo(center - 32f, center - 46f)
                lineTo(center + 54f, center)
                lineTo(center - 32f, center + 46f)
                close()
            }
            canvas.drawPath(tri, playPaint)
        }

        // Specular glowing ring border around the channel icon
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = Color.argb(230, 255, 255, 255)
        }
        canvas.drawCircle(center, center, avatarRadius, rimPaint)
        return out
    }
}
