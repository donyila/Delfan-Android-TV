package com.delfan.tv.domain.model

/** Kind of a catalogue entry. Mirrors the original APK's movie/serie split. */
enum class MediaType { MOVIE, SERIES }

/** Persian catalogue labels. */
val MediaType.label: String
    get() = when (this) {
        MediaType.MOVIE -> "فیلم سینمایی"
        MediaType.SERIES -> "سریال"
    }

data class Episode(
    val id: String,
    val number: Int,
    val title: String,
    val description: String,
    val durationMinutes: Int,
)

data class Season(
    val number: Int,
    val title: String,
    val episodes: List<Episode>,
)

/**
 * One movie or series.
 *
 * Field names follow the JSON keys discovered in the original APK
 * (videos_id, title, year, imdb, thumbnail_url, poster, des, genre, country, ...)
 * so a future API mapper can fill this model without UI changes.
 */
data class MediaItem(
    val id: String,
    val title: String,
    val originalTitle: String? = null,
    val type: MediaType,
    val year: Int,
    val imdb: Double? = null,
    val genres: List<String> = emptyList(),
    val countries: List<String> = emptyList(),
    val durationMinutes: Int? = null,
    val description: String = "",
    val cast: List<String> = emptyList(),
    val seasons: List<Season> = emptyList(),
    val status: String? = null,
    val dubbing: String? = null,
    val featured: Boolean = false,
    val accentIndex: Int = 0,
    val collectionIds: List<String> = emptyList(),
    /** All bundled entries are demonstration data until a real API is connected. */
    val isSample: Boolean = true,
)

data class Genre(val id: String, val title: String)

data class Collection(
    val id: String,
    val title: String,
    val description: String,
    val itemIds: List<String>,
)

data class CastMember(val id: String, val name: String, val role: String)

data class ContentRow(val id: String, val title: String, val items: List<MediaItem>)

data class HomeContent(
    val hero: List<MediaItem>,
    val rows: List<ContentRow>,
)

data class NewsItem(val id: String, val title: String, val body: String, val date: String)

/** Locally stored playback position (original app kept "آخرین بازدید ها"). */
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
        get() = episodeId?.substringAfterLast('-')?.toIntOrNull()
}
