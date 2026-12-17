package com.delfan.tv.common

import com.delfan.tv.domain.model.Episode
import com.delfan.tv.domain.model.MediaItem

/**
 * Central image priority rules. The UI uses these lists for both the first
 * request and step-by-step fallback when a request fails.
 */
object ArtworkSelection {

    fun poster(item: MediaItem?): List<String> = distinctUrls(
        item?.posterUrl,
        item?.delfanPosterUrl,
        item?.artworkUrl,
        item?.delfanArtworkUrl,
    )

    fun backdrop(item: MediaItem?): List<String> = distinctUrls(
        item?.backdropUrl,
        item?.artworkUrl,
        item?.delfanArtworkUrl,
        item?.posterUrl,
        item?.delfanPosterUrl,
    )

    fun logo(item: MediaItem?): List<String> = distinctUrls(item?.logoUrl)

    fun episode(item: MediaItem?, episode: Episode?): List<String> = distinctUrls(
        episode?.thumbnailUrl,
        item?.backdropUrl,
        item?.artworkUrl,
        item?.delfanArtworkUrl,
        item?.posterUrl,
        item?.delfanPosterUrl,
    )

    fun distinctUrls(vararg values: String?): List<String> = values
        .asSequence()
        .mapNotNull { it?.trim()?.takeIf { url -> url.startsWith("http://") || url.startsWith("https://") } }
        .distinct()
        .toList()
}
