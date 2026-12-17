package com.delfan.tv.common

import com.delfan.tv.domain.model.LastViewedEntry
import com.delfan.tv.domain.model.MediaType

/**
 * Pure helper for the "last viewed" history so the deduplication, ordering and
 * null-fallback rules can be unit-tested without Android SharedPreferences.
 */
object LastViewedLogic {

    fun record(
        current: List<LastViewedEntry>,
        mediaId: String,
        title: String? = null,
        type: MediaType? = null,
        posterUrl: String? = null,
        visitedAt: Long = System.currentTimeMillis(),
        maxEntries: Int = 40,
    ): List<LastViewedEntry> {
        if (mediaId.isBlank()) return current
        val existing = current.firstOrNull { it.mediaId == mediaId }
        val entry = LastViewedEntry(
            mediaId = mediaId,
            title = title?.takeIf { it.isNotBlank() } ?: existing?.title ?: mediaId,
            type = type ?: existing?.type,
            posterUrl = posterUrl ?: existing?.posterUrl,
            visitedAt = visitedAt,
        )
        return (listOf(entry) + current.filterNot { it.mediaId == mediaId }).take(maxEntries)
    }
}
