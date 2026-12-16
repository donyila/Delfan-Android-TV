package com.delfan.tv.domain.repository

import com.delfan.tv.domain.model.CastMember
import com.delfan.tv.domain.model.Collection
import com.delfan.tv.domain.model.Genre
import com.delfan.tv.domain.model.HomeContent
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.NewsItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Catalogue boundary. The UI only talks to this interface, so a real Delfan API
 * client can replace the bundled sample implementation later.
 */
interface DelfanRepository {
    fun home(): HomeContent
    fun allMovies(): List<MediaItem>
    fun allSeries(): List<MediaItem>
    fun genres(): List<Genre>
    fun collections(): List<Collection>
    fun collection(id: String): Collection?
    fun item(id: String): MediaItem?
    fun byGenre(genreId: String): List<MediaItem>
    fun cast(): List<CastMember>
    fun news(): List<NewsItem>
    fun search(query: String): List<MediaItem>
}

/** User preferences that really work offline. */
interface SettingsRepository {
    val subtitleScale: StateFlow<Float>
    val autoPlayNext: StateFlow<Boolean>
    val favorites: StateFlow<Set<String>>
    val watchProgress: StateFlow<List<com.delfan.tv.domain.model.WatchProgress>>
    val searchHistory: StateFlow<List<String>>

    fun setSubtitleScale(scale: Float)
    fun setAutoPlayNext(enabled: Boolean)
    fun toggleFavorite(mediaId: String)
    fun saveProgress(progress: com.delfan.tv.domain.model.WatchProgress)
    fun removeProgress(mediaId: String, episodeId: String?)
    fun clearProgress()
    fun clearFavorites()
    fun addSearchQuery(query: String)
    fun clearSearchHistory()
}

/** Authentication boundary. No backend is available in this build. */
sealed interface AuthState {
    data object Guest : AuthState
    data class Unavailable(val message: String) : AuthState
}

sealed interface AuthResult {
    data class Unavailable(val message: String) : AuthResult
}

interface AuthRepository {
    val state: StateFlow<AuthState>
    fun login(userName: String, password: String): AuthResult
    fun register(userName: String, password: String): AuthResult
}

/** Playback source boundary. A future API or CDN integration implements this. */
sealed interface StreamSource {
    val label: String

    /** A legally usable, bundled sample clip shipped in assets/demo. */
    data class DemoAsset(val assetPath: String, override val label: String) : StreamSource

    /** A real remote URL supplied later by an authorised backend. */
    data class Remote(val url: String, override val label: String) : StreamSource
}

interface StreamResolver {
    /** Returns null when no legitimate source is configured for this item. */
    fun resolve(mediaId: String, episodeId: String?): StreamSource?
}
