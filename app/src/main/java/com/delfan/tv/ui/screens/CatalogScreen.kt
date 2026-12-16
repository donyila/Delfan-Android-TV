package com.delfan.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.delfan.tv.common.toPersianDigits
import com.delfan.tv.domain.model.Genre
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.ui.components.PosterCard
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.TvChip
import com.delfan.tv.ui.theme.DelfanPalette

/** Poster grid for movies, series and genre-filtered catalogues. */
@Composable
fun CatalogScreen(
    title: String,
    items: List<MediaItem>,
    genres: List<Genre>,
    onOpenItem: (MediaItem) -> Unit,
    subtitle: String? = null,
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
                subtitle = subtitle ?: "${filtered.size.toPersianDigits()} عنوان نمونه",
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
