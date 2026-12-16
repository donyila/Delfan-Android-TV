package com.delfan.tv.data.tvdb

/** One result returned by TVDB `/search`. */
data class TvdbSearchResult(
    val id: String,
    val name: String,
    val year: Int?,
    val type: String,
    val imageUrl: String? = null,
    val overview: String? = null,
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
    val overview: String?,
    val logoUrl: String?,
    val backdropUrl: String?,
    val posterUrl: String?,
    val genres: List<String>,
    val countries: List<String>,
    val actors: List<String>,
    val contentRating: String?,
    val runtimeMinutes: Int?,
    val seasonCount: Int?,
    val trailerUrl: String?,
    val episodes: List<TvdbEpisodeInfo> = emptyList(),
)
