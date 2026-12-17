package com.delfan.tv.data

import com.delfan.tv.domain.model.CastMember
import com.delfan.tv.domain.model.Collection
import com.delfan.tv.domain.model.Genre
import com.delfan.tv.domain.model.HomeContent
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.model.NewsItem
import com.delfan.tv.domain.model.PageResult
import com.delfan.tv.domain.repository.DelfanRepository

/** Offline repository backed by [SampleData]. Explicit fallback, never shown as server data. */
class SampleDelfanRepository : DelfanRepository {

    private val everything: List<MediaItem> = SampleData.movies + SampleData.series
    private val genreTitles: Map<String, String> = SampleData.genres.associate { it.id to it.title }

    override suspend fun home(): HomeContent = SampleData.home

    override suspend fun allMovies(): List<MediaItem> = SampleData.movies

    override suspend fun allSeries(): List<MediaItem> = SampleData.series

    override suspend fun genres(): List<Genre> = SampleData.genres

    override suspend fun collections(): List<Collection> = SampleData.collections

    override suspend fun collection(id: String): Collection? = SampleData.collections.firstOrNull { it.id == id }

    override suspend fun collectionItems(id: String): List<MediaItem> {
        val collection = collection(id) ?: return emptyList()
        return collection.itemIds.mapNotNull { item(it) }
    }

    override suspend fun item(id: String): MediaItem? = everything.firstOrNull { it.id == id }

    override suspend fun byGenre(genreId: String): List<MediaItem> =
        everything.filter { genreId in it.genres }

    override suspend fun moviesPage(page: Int): PageResult<MediaItem> =
        PageResult(SampleData.movies, page, false)

    override suspend fun seriesPage(page: Int): PageResult<MediaItem> =
        PageResult(SampleData.series, page, false)

    override suspend fun collectionsPage(page: Int): PageResult<Collection> =
        PageResult(collections(), page, false)

    override suspend fun byGenrePage(genreId: String, page: Int, typeHint: MediaType?): PageResult<MediaItem> {
        val filtered = everything.filter { genreId in it.genres }
        val typed = if (typeHint != null) filtered.filter { it.type == typeHint } else filtered
        return PageResult(typed, page, false)
    }

    override suspend fun searchPage(query: String, page: Int): PageResult<MediaItem> {
        val q = normalize(query)
        if (q.isEmpty()) return PageResult(emptyList(), page, false)
        return PageResult(everything.filter { item ->
            normalize(item.title).contains(q) ||
                normalize(item.originalTitle.orEmpty()).contains(q) ||
                item.genres.any { normalize(SampleData.genres.firstOrNull { g -> g.id == it }?.title.orEmpty()).contains(q) } ||
                item.cast.any { normalize(it).contains(q) } ||
                item.year.toString().contains(q)
        }, page, false)
    }

    override suspend fun cast(): List<CastMember> = SampleData.cast

    override suspend fun news(): List<NewsItem> = SampleData.news

    override suspend fun search(query: String): List<MediaItem> {
        val q = normalize(query)
        if (q.isEmpty()) return emptyList()
        return everything.filter { item ->
            normalize(item.title).contains(q) ||
                normalize(item.originalTitle.orEmpty()).contains(q) ||
                item.genres.any { normalize(genreTitles[it].orEmpty()).contains(q) } ||
                item.cast.any { normalize(it).contains(q) } ||
                item.year.toString().contains(q)
        }
    }

    override suspend fun related(mediaId: String): List<MediaItem> {
        val item = item(mediaId) ?: return emptyList()
        return everything
            .filter { it.id != item.id && it.genres.any { g -> g in item.genres } }
            .take(8)
    }

    private fun normalize(text: String): String = text
        .replace('ي', 'ی')
        .replace('ك', 'ک')
        .replace('\u200c', ' ')
        .replace('‌', ' ')
        .lowercase()
        .trim()
}
