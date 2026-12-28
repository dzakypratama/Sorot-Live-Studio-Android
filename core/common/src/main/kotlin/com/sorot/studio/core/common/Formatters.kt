package com.sorot.studio.core.common

import java.util.Locale

object SorotFormatters {

    fun formatDuration(durationSeconds: Long): String {
        val safe = durationSeconds.coerceAtLeast(0L)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatBitrate(kbps: Int): String {
        val safe = kbps.coerceAtLeast(0)
        return if (safe >= 1000) {
            String.format(Locale.US, "%.1f Mbps", safe / 1000.0)
        } else {
            "$safe kbps"
        }
    }

    fun formatCompactCount(count: Long): String {
        val safe = count.coerceAtLeast(0L)
        return when {
            safe >= 1_000_000L -> String.format(Locale.US, "%.1fM", safe / 1_000_000.0)
            safe >= 10_000L -> String.format(Locale.US, "%.1fK", safe / 1_000.0)
            safe >= 1_000L -> String.format(Locale.US, "%.1fK", safe / 1_000.0)
            else -> safe.toString()
        }
    }

    fun formatDataUsagePerHour(megabytesPerHour: Double): String {
        val safe = megabytesPerHour.coerceAtLeast(0.0)
        return if (safe >= 1024.0) {
            String.format(Locale.US, "%.2f GB/jam", safe / 1024.0)
        } else {
            String.format(Locale.US, "%.0f MB/jam", safe)
        }
    }

    fun maskSecret(secret: String, visibleSuffixLength: Int = 4): String {
        if (secret.isBlank()) return ""
        if (secret.length <= visibleSuffixLength) return "•".repeat(secret.length)
        val suffix = secret.takeLast(visibleSuffixLength)
        return "•".repeat((secret.length - visibleSuffixLength).coerceAtMost(12)) + suffix
    }
}
