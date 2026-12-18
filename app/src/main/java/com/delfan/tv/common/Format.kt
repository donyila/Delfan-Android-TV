package com.delfan.tv.common

/** Converts ASCII digits to Persian digits (۰-۹). */
fun String.toPersianDigits(): String = buildString {
    for (ch in this@toPersianDigits) {
        append(if (ch in '0'..'9') '۰' + (ch - '0') else ch)
    }
}

fun Int.toPersianDigits(): String = toString().toPersianDigits()

/** 118 -> "۱ ساعت و ۵۸ دقیقه" */
fun formatMinutes(minutes: Int): String {
    val hours = minutes / 60
    val mins = minutes % 60
    return when {
        hours > 0 && mins > 0 -> "${hours.toPersianDigits()} ساعت و ${mins.toPersianDigits()} دقیقه"
        hours > 0 -> "${hours.toPersianDigits()} ساعت"
        else -> "${mins.toPersianDigits()} دقیقه"
    }
}

fun formatImdb(value: Double?): String =
    value?.let { String.format("%.1f", it).toLocalizedDigits() } ?: "—"

fun formatMillis(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}".toLocalizedDigits()
}

/**
 * Clock text for a playback position. Long titles (one hour or more) show
 * hours, minutes and seconds; shorter titles show minutes and seconds.
 */
fun formatPlaybackClock(ms: Long, totalDurationMs: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    val useHours = totalDurationMs >= 3_600_000L
    val raw = if (useHours) {
        "%d:%02d:%02d".format(java.util.Locale.US, hours, minutes, seconds)
    } else {
        "%d:%02d".format(java.util.Locale.US, totalSeconds / 60L, seconds)
    }
    return raw.toLocalizedDigits()
}

/** Example: "45:00 / 2:00:00" for a two-hour film watched for 45 minutes. */
fun formatPlaybackProgress(positionMs: Long, durationMs: Long): String {
    val safeDuration = durationMs.coerceAtLeast(0L)
    val safePosition = positionMs.coerceIn(0L, if (safeDuration > 0L) safeDuration else Long.MAX_VALUE)
    return "${formatPlaybackClock(safePosition, safeDuration)} / ${formatPlaybackClock(safeDuration, safeDuration)}"
}
