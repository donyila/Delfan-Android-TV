package com.delfan.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.AppContainer
import com.delfan.tv.common.toPersianDigits
import com.delfan.tv.domain.model.Genre
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.ui.components.ErrorPane
import com.delfan.tv.ui.components.LoadingPane
import com.delfan.tv.ui.components.PosterCard
import com.delfan.tv.ui.components.RemoteUiState
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.TvChip
import com.delfan.tv.ui.components.loadState
import com.delfan.tv.ui.theme.DelfanPalette

enum class CatalogKind { MOVIES, SERIES, GENRE }

/** Poster grid for movies, series and genre-filtered catalogues. */
@Composable
fun CatalogScreen(
    container: AppContainer,
    title: String,
    kind: CatalogKind,
    onOpenItem: (MediaItem) -> Unit,
    genreId: String? = null,
    subtitle: String? = null,
    itemsOverride: List<MediaItem>? = null,
) {
    val mode by container.settings.dataMode.collectAsStateWithLifecycle()
    if (itemsOverride != null) {
        CatalogContent(
            title = title,
            items = itemsOverride,
            genres = emptyList(),
            mode = mode,
            subtitle = subtitle,
            onOpenItem = onOpenItem,
        )
        return
    }
    var reload by remember { mutableStateOf(0) }
    val state = loadState("$mode-$kind-$genreId", mode, reload) {
        val repo = container.catalogFor(mode)
        val items = when (kind) {
            CatalogKind.MOVIES -> repo.allMovies()
            CatalogKind.SERIES -> repo.allSeries()
            CatalogKind.GENRE -> repo.byGenre(genreId.orEmpty())
        }
        val genres = if (kind == CatalogKind.GENRE) emptyList() else repo.genres()
        items to genres
    }

    when (state) {
        is RemoteUiState.Loading -> LoadingPane(mode)
        is RemoteUiState.Error -> ErrorPane(state.message, mode, container.settings, onRetry = { reload++ })
        is RemoteUiState.Success -> {
            val (items, genres) = state.data
            CatalogContent(
                title = title,
                items = items,
                genres = genres,
                mode = mode,
                subtitle = subtitle,
                onOpenItem = onOpenItem,
            )
        }
    }
}

@Composable
private fun CatalogContent(
    title: String,
    items: List<MediaItem>,
    genres: List<Genre>,
    mode: DataMode,
    subtitle: String?,
    onOpenItem: (MediaItem) -> Unit,
) {
    var selectedGenreId by remember { mutableStateOf<String?>(null) }
    val filtered = remember(items, selectedGenreId) {
        if (selectedGenreId == null) items else items.filter { selectedGenreId in it.genres }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 132.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background),
        contentPadding = PaddingValues(horizontal = 40.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ScreenHeading(
                title = title,
                subtitle = subtitle ?: (
                    "${filtered.size.toPersianDigits()} عنوان" +
                        if (mode == DataMode.REMOTE) " از سرور دلفان" else " نمونه"
                    ),
            )
        }
        if (genres.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    item(key = "all") {
                        TvChip(
                            text = "همه",
                            selected = selectedGenreId == null,
                            onClick = { selectedGenreId = null },
                        )
                    }
                    items(genres, key = { it.id }) { genre ->
                        TvChip(
                            text = genre.title,
                            selected = selectedGenreId == genre.id,
                            onClick = {
                                selectedGenreId = if (selectedGenreId == genre.id) null else genre.id
                            },
                        )
                    }
                }
            }
        }
        items(filtered, key = { it.id }) { item ->
            PosterCard(
                item = item,
                onClick = { onOpenItem(item) },
                width = null,
            )
        }
        if (filtered.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "موردی در این دسته پیدا نشد.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = DelfanPalette.TextSecondary,
                    )
                }
            }
        }
    }
}
