package com.delfan.tv.data

import com.delfan.tv.domain.repository.AuthResult
import com.delfan.tv.domain.repository.AuthState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineFallbackTest {

    private val repo = SampleDelfanRepository()

    @Test
    fun sampleRepositoryServesEveryCatalogueSectionOffline() = runBlocking {
        val home = repo.home()
        assertTrue(home.hero.isNotEmpty())
        assertTrue(home.rows.isNotEmpty())
        val movies = repo.allMovies()
        val series = repo.allSeries()
        assertTrue(movies.isNotEmpty())
        assertTrue(series.isNotEmpty())
        assertTrue((movies + series).all { it.isSample })
        assertTrue(repo.genres().isNotEmpty())
        assertTrue(repo.collections().isNotEmpty())
        assertTrue(repo.cast().isNotEmpty())
        assertTrue(repo.news().isNotEmpty())
        assertFalse(repo.isRemoteAccount())
    }

    @Test
    fun sampleSearchFindsPersianTitles() = runBlocking {
        val results = repo.search("تهران")
        assertTrue(results.isNotEmpty())
        assertTrue(results.all { it.isSample })
        assertTrue(repo.search("").isEmpty())
    }

    @Test
    fun sampleCollectionAndGenreLookupsWork() = runBlocking {
        val collection = repo.collections().first()
        assertEquals(collection, repo.collection(collection.id))
        assertTrue(repo.collectionItems(collection.id).isNotEmpty())
        val genre = repo.genres().first()
        assertTrue(repo.byGenre(genre.id).isNotEmpty())
    }

    @Test
    fun unavailableAuthNeverFakesSuccess() = runBlocking {
        val auth = UnavailableAuthRepository()
        assertTrue(auth.login("09120000000", "secret") is AuthResult.Unavailable)
        assertTrue(auth.register("09120000000", "secret") is AuthResult.Unavailable)
        assertTrue(auth.refresh() is AuthResult.Unavailable)
        assertEquals(AuthState.Guest, auth.state.value)
    }
}
