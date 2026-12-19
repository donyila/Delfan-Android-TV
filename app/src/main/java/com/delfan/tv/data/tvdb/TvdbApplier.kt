package com.delfan.tv.data.tvdb

import com.delfan.tv.common.OverviewSelection
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.repository.UiLanguage

/**
 * Applies TVDB artwork and metadata to a Delfan item without touching Delfan
 * stream links or playback identifiers.
 *
 * Image fields stay independent:
 * - posterUrl is always the Delfan detail poster; TVDB posters are never used.
 * - backdropUrl holds a TVDB background only.
 * - logoUrl holds a TVDB ClearLogo only.
 * - artworkUrl stays Delfan artwork; Delfan fallback is kept in delfanArtworkUrl.
 */
object TvdbApplier {

    fun apply(
        item: MediaItem,
        meta: TvdbMediaMetadata,
        language: UiLanguage = UiLanguage.PERSIAN,
    ): MediaItem {
        val delfanPoster = item.delfanPosterUrl ?: item.posterUrl
        val delfanArtwork = item.delfanArtworkUrl ?: item.artworkUrl

        val seasons = if (item.type == MediaType.SERIES &&
            (meta.episodes.isNotEmpty() || meta.seasonPosters.isNotEmpty())
        ) {
            val byKey = meta.episodes.associateBy { it.seasonNumber to it.number }
            item.seasons.map { season ->
                val episodes = season.episodes.map { episode ->
                    val enriched = byKey[season.number to episode.number] ?: return@map episode
                    episode.copy(
                        title = enriched.name.ifBlank { episode.title },
                        description = OverviewSelection.episodeDescription(
                            delfanDescription = episode.description,
                            tvdbOverview = enriched.overview,
                            language = language,
                        ),
                        durationMinutes = enriched.runtimeMinutes ?: episode.durationMinutes,
                        thumbnailUrl = enriched.imageUrl ?: episode.thumbnailUrl,
                    )
                }
                season.copy(
                    episodes = episodes,
                    posterUrl = meta.seasonPosters[season.number] ?: season.posterUrl,
                )
            }
        } else {
            item.seasons.map { season ->
                val poster = meta.seasonPosters[season.number] ?: season.posterUrl
                if (poster == season.posterUrl) season else season.copy(posterUrl = poster)
            }
        }

        return item.copy(
            originalTitle = item.originalTitle?.takeIf { it.isNotBlank() }
                ?: meta.name.takeIf { it.isNotBlank() && it != item.title },
            year = item.year.takeIf { it > 0 } ?: meta.year ?: 0,
            genres = item.genres.ifEmpty { meta.genres },
            countries = item.countries.ifEmpty { meta.countries },
            cast = item.cast.ifEmpty { meta.actors },
            durationMinutes = item.durationMinutes
                ?: meta.runtimeMinutes.takeIf { item.type == MediaType.MOVIE },
            seasons = seasons,
            delfanPosterUrl = delfanPoster,
            delfanArtworkUrl = delfanArtwork,
            posterUrl = delfanPoster,
            artworkUrl = delfanArtwork,
            backdropUrl = meta.backdropUrl,
            logoUrl = meta.logoUrl,
            contentRating = item.contentRating?.takeIf { it.isNotBlank() } ?: meta.contentRating,
            tvdbContentRating = meta.contentRating,
            tvdbId = meta.tvdbId,
            tvdbOverview = meta.overview,
            tvdbGenres = meta.genres,
            tvdbCountries = meta.countries,
            tvdbActors = meta.actors,
            tvdbCast = meta.castMembers,
            tvdbSeasonCount = meta.seasonCount,
            tvdbRuntimeMinutes = meta.runtimeMinutes,
        )
    }

    /**
     * Replaces list-row Delfan artwork with the working Delfan detail artwork.
     * Poster fields still come only from Delfan; TVDB artwork is never injected.
     */
    fun applyDelfanArtwork(
        item: MediaItem,
        delfanPosterUrl: String?,
        delfanArtworkUrl: String?,
    ): MediaItem {
        val poster = delfanPosterUrl?.trim()?.takeIf { it.startsWith("http") }
            ?: item.delfanPosterUrl
            ?: item.posterUrl
        val artwork = delfanArtworkUrl?.trim()?.takeIf { it.startsWith("http") }
            ?: item.delfanArtworkUrl
            ?: item.artworkUrl
        if (poster == item.posterUrl && poster == item.delfanPosterUrl &&
            artwork == item.artworkUrl && artwork == item.delfanArtworkUrl
        ) {
            return item
        }
        return item.copy(
            delfanPosterUrl = poster,
            posterUrl = poster,
            delfanArtworkUrl = artwork,
            artworkUrl = artwork,
        )
    }
}
