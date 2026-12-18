package com.edro08.vistra.ui.components

/**
 * Formats a video duration in milliseconds into compact GeistMono timecodes:
 * `m:ss` below 1 hour (e.g. `0:04`, `0:18`, `1:24`, `12:05`) and
 * `h:mm:ss` at or above 1 hour (e.g. `1:05:22`).
 */
fun formatVideoDuration(durationMs: Long): String {
    val safeMs = durationMs.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    val secStr = seconds.toString().padStart(2, '0')
    return if (hours > 0L) {
        val minStr = minutes.toString().padStart(2, '0')
        "$hours:$minStr:$secStr"
    } else {
        "$minutes:$secStr"
    }
}
