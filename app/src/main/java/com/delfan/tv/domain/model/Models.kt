package com.delfan.tv.domain.model

/** Kind of a catalogue entry. Mirrors the original APK's movie/serie split. */
enum class MediaType { MOVIE, SERIES }

/**
 * Dubbing/subtitle availability from Delfan's detail `is_duble` status.
 *
 * Live API checks showed: A = both (appears in dub and subtitle filters),
 * T = dubbed only, F = subtitled only, B = neither. Unknown/missing values
 * produce NONE so the UI never shows a misleading indicator.
 */
enum class MediaAvailability {
    NONE, DUBBED, SUBTITLED, BOTH;

    val hasDubbing: Boolean get() = this == DUBBED || this == BOTH
    val hasSubtitles: Boolean get() = this == SUBTITLED || this == BOTH

    companion object {
        fun fromDelfanStatus(raw: String?): MediaAvailability = when (raw?.trim()?.uppercase()) {
            "A" -> BOTH
            "T" -> DUBBED
            "F" -> SUBTITLED
            else -> NONE
        }
    }
}

/** Persian catalogue labels. */
/** Display title respecting the user's English-title preference. */
fun MediaItem.displayTitle(showEnglish: Boolean): String {
    if (showEnglish) {
        val candidate = englishTitle?.takeIf { it.isNotBlank() }
            ?: originalTitle?.takeIf { it.isNotBlank() && it != title }
        if (candidate != null) return candidate
    }
    return title
}

val MediaType.label: String
    get() = when (this) {
        MediaType.MOVIE -> "فیلم سینمایی"
        MediaType.SERIES -> "سریال"
    }

/**
 * One playable link returned by the original API.
 * The URL is an intermediate play-link that redirects to the media file.
 */
data class StreamOption(
    val id: String,
    val name: String,
    val url: String,
    val end: String = "",
    val subtitleUrl: String? = null,
    val videoSize: String? = null,
    /** Button mode string from the server, e.g. TFF / TFT. Do not invent transforms. */
    val playMode: String? = null,
    val playAllowed: Boolean = false,
    val downloadAllowed: Boolean = false,
)

data class Episode(
    val id: String,
    val number: Int,
    val title: String,
    val description: String,
    val durationMinutes: Int,
    val streams: List<StreamOption> = emptyList(),
    val thumbnailUrl: String? = null,
)

data class Season(
    val number: Int,
    val title: String,
    val episodes: List<Episode>,
    /** TVDB season poster (artwork type 7), when available. */
    val posterUrl: String? = null,
)

/**
 * One movie or series.
 *
 * Field names follow the JSON keys discovered in the original APK
 * (videos_id, title, year, imdb, thumbnail_url, poster, des, genre, country, ...)
 * so the remote mapper can fill this model without UI changes.
 */
data class MediaItem(
    val id: String,
    val title: String,
    val originalTitle: String? = null,
    /** English title parsed from Delfan metadata when distinct from the original title. */
    val englishTitle: String? = null,
    val type: MediaType,
    val year: Int,
    val imdb: Double? = null,
    val genres: List<String> = emptyList(),
    val countries: List<String> = emptyList(),
    val durationMinutes: Int? = null,
    val description: String = "",
    val cast: List<String> = emptyList(),
    val seasons: List<Season> = emptyList(),
    val streams: List<StreamOption> = emptyList(),
    val status: String? = null,
    val dubbing: String? = null,
    /** Dubbing/subtitle indicators derived only from Delfan's `is_duble` field. */
    val availability: MediaAvailability = MediaAvailability.NONE,
    val featured: Boolean = false,
    val accentIndex: Int = 0,
    val collectionIds: List<String> = emptyList(),
    /** Primary vertical poster. TVDB poster after enrichment, otherwise Delfan poster. */
    val posterUrl: String? = null,
    /** Delfan landscape artwork only. TVDB artwork never goes into this field. */
    val artworkUrl: String? = null,
    /** Original Delfan vertical poster kept as fallback after TVDB enrichment. */
    val delfanPosterUrl: String? = null,
    /** Original Delfan landscape artwork kept as fallback after TVDB enrichment. */
    val delfanArtworkUrl: String? = null,
    val trailerUrl: String? = null,
    val statePlay: Boolean = false,
    val stateDownload: Boolean = false,
    val isFavorite: Boolean = false,
    /** True only for locally bundled demonstration data. */
    val isSample: Boolean = true,
    /** True when this item came from Delfan's detail endpoint (has original title and real type). */
    val detailLoaded: Boolean = false,
    // TVDB enrichment. Delfan remains the source of truth for playback and streams.
    /** TVDB ClearLogo only. Null means the UI must show the text title. */
    val logoUrl: String? = null,
    /** TVDB landscape background only. Never a poster. */
    val backdropUrl: String? = null,
    val contentRating: String? = null,
    /** TVDB United States content rating only (MPA for movies, TV guidelines for series). */
    val tvdbContentRating: String? = null,
    val tvdbId: String? = null,
    val tvdbOverview: String? = null,
    val tvdbGenres: List<String> = emptyList(),
    val tvdbCountries: List<String> = emptyList(),
    val tvdbActors: List<String> = emptyList(),
    /** TVDB cast and crew with person images (fallback/supplement to Delfan cast). */
    val tvdbCast: List<CastMember> = emptyList(),
    val tvdbSeasonCount: Int? = null,
    val tvdbRuntimeMinutes: Int? = null,
)

data class Genre(val id: String, val title: String)

data class Collection(
    val id: String,
    val title: String,
    val description: String,
    val itemIds: List<String>,
    val posterUrl: String? = null,
)

data class CastMember(
    val id: String,
    val name: String,
    val role: String,
    val imageUrl: String? = null,
)

data class ContentRow(val id: String, val title: String, val items: List<MediaItem>)

data class HomeContent(
    val hero: List<MediaItem>,
    val rows: List<ContentRow>,
)

data class NewsItem(val id: String, val title: String, val body: String, val date: String)

/** A single page of catalogue results plus whether more pages are available. */
data class PageResult<T>(
    val items: List<T>,
    val page: Int,
    val hasMore: Boolean,
)

/** Locally stored playback position (original app kept "آخرین بازدید ها"). */
data class LastViewedEntry(
    val mediaId: String,
    val title: String,
    val type: MediaType? = null,
    val posterUrl: String? = null,
    val visitedAt: Long = System.currentTimeMillis(),
)

data class WatchProgress(
    val mediaId: String,
    val episodeId: String? = null,
    val positionMs: Long,
    val durationMs: Long,
    val title: String,
    val subtitle: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val fraction: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val episodeNumber: Int?
        get() = Regex("-e(\\d+)$").find(episodeId.orEmpty())?.groupValues?.getOrNull(1)?.toIntOrNull()
}
