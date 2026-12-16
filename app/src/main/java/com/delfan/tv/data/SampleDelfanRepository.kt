package com.delfan.tv.data

import com.delfan.tv.domain.model.CastMember
import com.delfan.tv.domain.model.Collection
import com.delfan.tv.domain.model.Genre
import com.delfan.tv.domain.model.HomeContent
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.NewsItem
import com.delfan.tv.domain.repository.DelfanRepository

/** Offline repository backed by [SampleData]. Replace with an API client later. */
class SampleDelfanRepository : DelfanRepository {

    private val everything: List<MediaItem> = SampleData.movies + SampleData.series
    private val genreTitles: Map<String, String> = SampleData.genres.associate { it.id to it.title }

    override fun home(): HomeContent = SampleData.home

    override fun allMovies(): List<MediaItem> = SampleData.movies

    override fun allSeries(): List<MediaItem> = SampleData.series

    override fun genres(): List<Genre> = SampleData.genres

    override fun collections(): List<Collection> = SampleData.collections

    override fun collection(id: String): Collection? = SampleData.collections.firstOrNull { it.id == id }

    override fun item(id: String): MediaItem? = everything.firstOrNull { it.id == id }

    override fun byGenre(genreId: String): List<MediaItem> =
        everything.filter { genreId in it.genres }

    override fun cast(): List<CastMember> = SampleData.cast

    override fun news(): List<NewsItem> = SampleData.news

    override fun search(query: String): List<MediaItem> {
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

    private fun normalize(text: String): String = text
        .replace('ي', 'ی')
        .replace('ك', 'ک')
        .replace('\u200c', ' ')
        .replace('‌', ' ')
        .lowercase()
        .trim()
}
