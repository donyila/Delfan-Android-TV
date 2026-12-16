package com.delfan.tv.common

/**
 * A trailer can be played only when it is a direct media URL. TVDB often
 * returns YouTube watch pages; Media3 cannot play those as a progressive file,
 * so the UI hides the trailer action for them instead of showing a dead button.
 */
fun isPlayableTrailerUrl(url: String?): Boolean {
    val value = url?.trim().orEmpty()
    if (!value.startsWith("http://", ignoreCase = true) && !value.startsWith("https://", ignoreCase = true)) {
        return false
    }
    val lower = value.lowercase()
    if (lower.contains("youtube.com") || lower.contains("youtu.be") || lower.contains("vimeo.com")) {
        return false
    }
    val path = lower.substringBefore('?').substringBefore('#')
    return listOf(".mp4", ".m3u8", ".webm", ".mkv", ".mov").any { path.endsWith(it) }
}
