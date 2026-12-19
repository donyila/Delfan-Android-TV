package com.delfan.tv.data.tvdb

import com.delfan.tv.domain.model.CastMember

/** One result returned by TVDB `/search`. */
data class TvdbSearchResult(
    val id: String,
    val name: String,
    val year: Int?,
    val type: String,
    val imageUrl: String? = null,
    val overview: String? = null,
    /** Alternative names returned by the TVDB search index. */
    val aliases: List<String> = emptyList(),
)

/** One TVDB translation record (for example `/series/{id}/translations/eng`). */
data class TvdbTranslation(
    val language: String,
    val name: String?,
    val overview: String?,
)

data class TvdbArtwork(
    val image: String,
    val type: Int,
    val language: String?,
    val score: Double,
    val width: Int,
    val height: Int,
    val includesText: Boolean,
)

data class TvdbEpisodeInfo(
    val seasonNumber: Int,
    val number: Int,
    val name: String,
    val overview: String,
    val imageUrl: String?,
    val runtimeMinutes: Int?,
)

/** Artwork and supplementary metadata from TVDB. Delfan remains the playback source. */
data class TvdbMediaMetadata(
    val tvdbId: String,
    val type: String,
    val name: String,
    val year: Int?,
    /** Overview in the language requested for this cache entry. */
    val overview: String?,
    /** ClearLogo (series type 23, movie type 25) in English or with no language tag. */
    val logoUrl: String?,
    /** Background (series type 3, movie type 15). Never a poster. */
    val backdropUrl: String?,
    /** Poster (series type 2, movie type 14). */
    val posterUrl: String?,
    val genres: List<String>,
    val countries: List<String>,
    val actors: List<String>,
    /** Cast and crew with TVDB person images when available. */
    val castMembers: List<CastMember> = emptyList(),
    val contentRating: String?,
    val runtimeMinutes: Int?,
    val seasonCount: Int?,
    val trailerUrl: String?,
    val episodes: List<TvdbEpisodeInfo> = emptyList(),
    /** Season number -> season poster URL (artwork type 7). */
    val seasonPosters: Map<Int, String> = emptyMap(),
)
