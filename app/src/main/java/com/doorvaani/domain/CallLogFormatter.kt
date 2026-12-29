package com.doorvaani.domain

import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Relative labels for recents and vault grouping.
 */
object CallLogFormatter {
    fun relativeDayLabel(timestamp: Long, now: Long = System.currentTimeMillis()): String {
        if (timestamp <= 0L) return "Unknown"
        val startOfToday = startOfDay(now)
        val startOfYesterday = startOfToday - TimeUnit.DAYS.toMillis(1)
        return when {
            timestamp >= startOfToday -> "Today"
            timestamp >= startOfYesterday -> "Yesterday"
            else -> "Earlier"
        }
    }

    fun formatDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, secs)
        } else {
            "%d:%02d".format(minutes, secs)
        }
    }

    fun startOfDay(now: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
