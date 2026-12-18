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
