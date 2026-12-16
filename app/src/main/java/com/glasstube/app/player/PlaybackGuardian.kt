package com.glasstube.app.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.glasstube.app.data.extractor.CodecSupportHelper
import com.glasstube.app.data.extractor.VideoDetails
import com.glasstube.app.data.extractor.VideoStreamOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

data class NetworkSnapshot(
    val isAvailable: Boolean = true,
    val downKbps: Int = 0,
    val isMetered: Boolean = false,
    val transportLabel: String = "Wi-Fi"
)

enum class RecoveryAction {
    STEP_DOWN_QUALITY,
    SWITCH_TO_H264,
    REEXTRACT_ANDROID_VR,
    REEXTRACT_IOS,
    FALLBACK_PROGRESSIVE_OR_HLS,
    GIVE_UP
}

/**
 * On-device self-healing Playback AI supervisor.
 * Tracks live connectivity, maintains a persisted EMA reliability bandit over
 * (extractorClient, codecFamily), chooses resilient Auto qualities, and plans
 * escalating recovery actions whenever streams stall or fail.
 */
class PlaybackGuardian(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cm = appContext.getSystemService(ConnectivityManager::class.java)
    private val lock = Any()

    private val emaScores = HashMap<String, Double>()
    private var recentErrorPenaltyLevels: Int = 0
    private var lastPenaltyAtMs: Long = 0L

    private val _networkState = MutableStateFlow(readCurrentNetworkSnapshot())
    val networkState: StateFlow<NetworkSnapshot> = _networkState.asStateFlow()

    private var callbackRegistered = false
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _networkState.value = readCurrentNetworkSnapshot()
        }

        override fun onLost(network: Network) {
            _networkState.value = readCurrentNetworkSnapshot()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            _networkState.value = snapshotFromCaps(networkCapabilities)
        }
    }

    init {
        loadScores()
        registerNetworkCallback()
    }

    val isNetworkAvailable: Boolean
        get() = _networkState.value.isAvailable

    private fun registerNetworkCallback() {
        val manager = cm ?: return
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            manager.registerNetworkCallback(request, networkCallback)
            callbackRegistered = true
        }
    }

    fun release() {
        if (!callbackRegistered) return
        val manager = cm ?: return
        runCatching {
            manager.unregisterNetworkCallback(networkCallback)
        }
        callbackRegistered = false
    }

    fun codecFamily(option: VideoStreamOption?, isHls: Boolean = false): String {
        if (isHls) return CODEC_HLS
        if (option == null) return CODEC_PROG
        val c = option.codec.lowercase()
        return when {
            !option.isVideoOnly -> CODEC_PROG
            c.contains("avc") || c.contains("h264") -> CODEC_AVC1
            c.contains("vp9") || c.contains("vp09") -> CODEC_VP9
            else -> CODEC_PROG
        }
    }

    fun recordSuccess(client: String, codec: String) {
        val key = banditKey(client, codec)
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val current = emaScores[key] ?: defaultPrior(client, codec)
            emaScores[key] = (current * 0.75 + 1.0 * 0.25).coerceIn(0.05, 0.99)
            if (now - lastPenaltyAtMs > 60_000L && recentErrorPenaltyLevels > 0) {
                recentErrorPenaltyLevels--
            }
            persistScores()
        }
    }

    fun recordFailure(client: String, codec: String, severe: Boolean = false) {
        val key = banditKey(client, codec)
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val current = emaScores[key] ?: defaultPrior(client, codec)
            val alpha = if (severe) 0.45 else 0.30
            emaScores[key] = (current * (1.0 - alpha)).coerceIn(0.05, 0.99)
            recentErrorPenaltyLevels = (recentErrorPenaltyLevels + 1).coerceAtMost(2)
            lastPenaltyAtMs = now
            persistScores()
        }
    }

    fun scoreOf(client: String, codec: String): Double {
        synchronized(lock) {
            return emaScores[banditKey(client, codec)] ?: defaultPrior(client, codec)
        }
    }

    fun preferredBackupClient(exclude: Set<String>): String? {
        val candidates = listOf(CLIENT_ANDROID_VR, CLIENT_IOS)
            .filter { it !in exclude }
        return candidates.maxByOrNull { client ->
            maxOf(
                scoreOf(client, CODEC_AVC1),
                scoreOf(client, CODEC_VP9),
                scoreOf(client, CODEC_PROG)
            )
        }
    }

    fun estimateAutoMaxHeight(): Int {
        val snap = readCurrentNetworkSnapshot()
        _networkState.value = snap
        val baseHeight = if (!snap.isMetered || snap.transportLabel == "Wi-Fi" || snap.transportLabel == "Ethernet") {
            when {
                snap.downKbps >= 22_000 -> 1080
                snap.downKbps >= 6_500 -> 720
                snap.downKbps > 0 -> 480
                else -> 1080
            }
        } else {
            when {
                snap.downKbps >= 16_000 -> 720
                snap.downKbps >= 4_000 -> 480
                snap.downKbps > 0 -> 360
                else -> 480
            }
        }
        val damp = synchronized(lock) {
            val ageMs = System.currentTimeMillis() - lastPenaltyAtMs
            if (ageMs < 90_000L) recentErrorPenaltyLevels else 0
        }
        return when {
            damp >= 2 && baseHeight >= 1080 -> 480
            damp >= 1 && baseHeight >= 1080 -> 720
            damp >= 1 && baseHeight >= 720 -> 480
            else -> baseHeight
        }
    }

    fun chooseHealthiestQuality(
        client: String,
        options: List<VideoStreamOption>,
        maxHeight: Int
    ): VideoStreamOption? {
        if (options.isEmpty()) return null
        val withinCap = options.filter { it.height in 1..maxHeight }
            .ifEmpty { listOfNotNull(options.minByOrNull { it.height }) }
            .ifEmpty { options }

        return withinCap.maxByOrNull { opt ->
            val fam = codecFamily(opt)
            val reliability = scoreOf(client, fam)
            val heightScore = (opt.height / 1080.0).coerceIn(0.1, 1.2)
            val hwBoost = CodecSupportHelper.codecPriority(opt.codec) / 1000.0
            reliability * 1.15 + heightScore * 0.90 + hwBoost * 0.25
        }
    }

    fun planRecovery(
        details: VideoDetails,
        currentQuality: VideoStreamOption?,
        triedClients: Set<String>,
        attempts: Int,
        isHttpOrExpiredError: Boolean,
        isDecoderError: Boolean
    ): RecoveryAction {
        if (attempts >= MAX_RECOVERY_ATTEMPTS) return RecoveryAction.GIVE_UP

        val hasH264Alternative = currentQuality != null &&
            !currentQuality.codec.contains("avc", ignoreCase = true) &&
            details.videoStreams.any {
                it.codec.contains("avc", ignoreCase = true) && it.height in 240..maxOf(720, currentQuality.height)
            }
        val hasLowerQuality = !details.isLive &&
            currentQuality != null &&
            currentQuality.height > 360 &&
            details.videoStreams.any { it.height in 240 until currentQuality.height }
        val hasProgressiveOrHls = !details.hlsUrl.isNullOrBlank() ||
            details.videoStreams.any { !it.isVideoOnly && it.url != currentQuality?.url }

        // Expired signed URLs / HTTP 403/410 should jump straight to a fresh backup client extraction.
        if (isHttpOrExpiredError) {
            val backup = preferredBackupClient(triedClients)
            if (backup == CLIENT_ANDROID_VR) return RecoveryAction.REEXTRACT_ANDROID_VR
            if (backup == CLIENT_IOS) return RecoveryAction.REEXTRACT_IOS
            if (hasProgressiveOrHls) return RecoveryAction.FALLBACK_PROGRESSIVE_OR_HLS
            return RecoveryAction.GIVE_UP
        }

        // Hardware/codec decode issues prefer H.264 before trying another client.
        if (isDecoderError && hasH264Alternative) {
            return RecoveryAction.SWITCH_TO_H264
        }

        // Stall or general playback error escalation path:
        return when (attempts) {
            0 -> when {
                hasLowerQuality -> RecoveryAction.STEP_DOWN_QUALITY
                hasH264Alternative -> RecoveryAction.SWITCH_TO_H264
                else -> nextClientOrFallback(triedClients, hasProgressiveOrHls)
            }
            1 -> when {
                hasH264Alternative -> RecoveryAction.SWITCH_TO_H264
                else -> nextClientOrFallback(triedClients, hasProgressiveOrHls)
            }
            2 -> nextClientOrFallback(triedClients, hasProgressiveOrHls)
            3 -> nextClientOrFallback(triedClients, hasProgressiveOrHls)
            4 -> if (hasProgressiveOrHls) RecoveryAction.FALLBACK_PROGRESSIVE_OR_HLS else RecoveryAction.GIVE_UP
            else -> RecoveryAction.GIVE_UP
        }
    }

    private fun nextClientOrFallback(
        triedClients: Set<String>,
        hasProgressiveOrHls: Boolean
    ): RecoveryAction {
        val next = preferredBackupClient(triedClients)
        return when {
            next == CLIENT_ANDROID_VR -> RecoveryAction.REEXTRACT_ANDROID_VR
            next == CLIENT_IOS -> RecoveryAction.REEXTRACT_IOS
            hasProgressiveOrHls -> RecoveryAction.FALLBACK_PROGRESSIVE_OR_HLS
            else -> RecoveryAction.GIVE_UP
        }
    }

    private fun readCurrentNetworkSnapshot(): NetworkSnapshot {
        val manager = cm ?: return NetworkSnapshot()
        val active = manager.activeNetwork ?: return NetworkSnapshot(isAvailable = false, transportLabel = "Offline")
        val caps = manager.getNetworkCapabilities(active)
            ?: return NetworkSnapshot(isAvailable = false, transportLabel = "Offline")
        return snapshotFromCaps(caps)
    }

    private fun snapshotFromCaps(caps: NetworkCapabilities): NetworkSnapshot {
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val isEth = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        val isCell = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        val transport = when {
            !hasInternet -> "Offline"
            isWifi -> "Wi-Fi"
            isEth -> "Ethernet"
            isCell -> "Mobile"
            else -> "Online"
        }
        return NetworkSnapshot(
            isAvailable = hasInternet,
            downKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0),
            isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            transportLabel = transport
        )
    }

    private fun banditKey(client: String, codec: String): String = "$client::$codec"

    private fun defaultPrior(client: String, codec: String): Double {
        val cBase = when (client) {
            CLIENT_NEWPIPE -> 0.80
            CLIENT_ANDROID_VR -> 0.75
            CLIENT_IOS -> 0.71
            else -> 0.65
        }
        val fAdj = when (codec) {
            CODEC_AVC1 -> 0.04
            CODEC_HLS -> 0.02
            CODEC_PROG -> 0.01
            else -> 0.0
        }
        return (cBase + fAdj).coerceIn(0.4, 0.95)
    }

    private fun loadScores() {
        runCatching {
            val raw = prefs.getString(KEY_EMA_SCORES, "{}").orEmpty()
            val obj = JSONObject(raw)
            obj.keys().forEach { k ->
                emaScores[k] = obj.optDouble(k, 0.75).coerceIn(0.05, 0.99)
            }
        }
    }

    private fun persistScores() {
        runCatching {
            val obj = JSONObject()
            emaScores.forEach { (k, v) -> obj.put(k, v) }
            prefs.edit().putString(KEY_EMA_SCORES, obj.toString()).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "playback_guardian_ai_v1"
        private const val KEY_EMA_SCORES = "ema_scores"
        const val MAX_RECOVERY_ATTEMPTS = 5
        const val STALL_WATCHDOG_MS = 7_500L

        const val CLIENT_NEWPIPE = "NEWPIPE"
        const val CLIENT_ANDROID_VR = "ANDROID_VR"
        const val CLIENT_IOS = "IOS"

        const val CODEC_AVC1 = "AVC1"
        const val CODEC_VP9 = "VP9"
        const val CODEC_HLS = "HLS"
        const val CODEC_PROG = "PROG"
    }
}
