package com.glasstube.app.data.extractor

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build

/**
 * Inspects device MediaCodec hardware decoders once so 4K/1440p streams prefer
 * hardware-accelerated VP9/H.264 instead of software-decoded AV1 on unsupported devices.
 */
object CodecSupportHelper {

    val hasHardwareAv1: Boolean by lazy { hasHardwareDecoderFor("video/av01") }
    val hasHardwareVp9: Boolean by lazy { hasHardwareDecoderFor("video/x-vnd.on2.vp9") }

    fun codecPriority(codecString: String): Int {
        val lower = codecString.lowercase()
        return when {
            lower.startsWith("avc") -> 3
            lower.startsWith("vp9") || lower.startsWith("vp09") -> if (hasHardwareVp9) 3 else 1
            lower.startsWith("av01") -> if (hasHardwareAv1) 3 else 0
            else -> 2
        }
    }

    fun readableCodec(codecString: String, formatName: String): String {
        val lower = codecString.lowercase()
        return when {
            lower.startsWith("avc") -> "H.264"
            lower.startsWith("vp9") || lower.startsWith("vp09") -> "VP9"
            lower.startsWith("av01") -> "AV1"
            else -> formatName
        }
    }

    private fun hasHardwareDecoderFor(mimeType: String): Boolean {
        return runCatching {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            list.codecInfos.any { info ->
                !info.isEncoder &&
                    info.supportedTypes.any { it.equals(mimeType, ignoreCase = true) } &&
                    isHardware(info)
            }
        }.getOrDefault(false)
    }

    private fun isHardware(info: MediaCodecInfo): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            info.isHardwareAccelerated && !info.isSoftwareOnly
        } else {
            val name = info.name.lowercase()
            !name.startsWith("omx.google.") && !name.startsWith("c2.android.")
        }
    }
}
