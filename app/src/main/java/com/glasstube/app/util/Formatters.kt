package com.glasstube.app.util

import java.util.Locale

/**
 * Shared display formatters for durations, counts, byte sizes, and YouTube URL matching.
 */
object Formatters {

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0L) return "0:00"
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, secs)
        }
    }

    fun formatMillis(ms: Long): String {
        if (ms <= 0L) return "0:00"
        return formatDuration(ms / 1000L)
    }

    fun formatCompactCount(count: Long, suffix: String = ""): String {
        if (count < 0L) return ""
        val formatted = when {
            count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", count / 1_000_000_000.0)
            count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
            count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
            else -> count.toString()
        }.replace(".0", "")
        return if (suffix.isEmpty()) formatted else "$formatted $suffix"
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        return when {
            bytes >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", bytes / 1_073_741_824.0)
            bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
            bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim()
        return cleaned.take(64).ifBlank { "glasstube_media" }
    }
}
