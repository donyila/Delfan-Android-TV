package com.delfan.tv.ui.screens

import com.delfan.tv.common.tr
import com.delfan.tv.common.trf
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.AppContainer
import com.delfan.tv.common.displayGenreName
import com.delfan.tv.common.AppLocale
import com.delfan.tv.common.toLocalizedDigits
import com.delfan.tv.domain.model.Genre
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.PageResult
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.ui.components.ErrorPane
import com.delfan.tv.ui.components.LoadingPane
import com.delfan.tv.ui.components.PosterCard
import com.delfan.tv.ui.components.RemoteUiState
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.TvButton
import com.delfan.tv.ui.components.TvChip
import com.delfan.tv.ui.components.loadState
import com.delfan.tv.ui.SidebarNavigationFocusTarget
import com.delfan.tv.ui.theme.DelfanPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

enum class CatalogKind { MOVIES, SERIES, GENRE }

@OptIn(ExperimentalFoundationApi::class)
private val MinimalBringIntoViewSpec = object : BringIntoViewSpec {}

/** Poster grid for movies, series and genre-filtered catalogues. */
@Composable
fun CatalogScreen(
    container: AppContainer,
    title: String,
    onOpenItem: (MediaItem) -> Unit,
    kind: CatalogKind = CatalogKind.MOVIES,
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
            onLoadMore = {},
            loadingMore = false,
        )
        return
    }
    if (kind == CatalogKind.GENRE) {
        // Genre-filtered view: single page load (byGenre).
        var reload by remember { mutableStateOf(0) }
        val state = loadState("$mode-$kind-$genreId", mode, reload) {
            val repo = container.catalogFor(mode)
            repo.byGenre(genreId.orEmpty()) to emptyList<Genre>()
        }
        when (state) {
            is RemoteUiState.Loading -> LoadingPane(mode)
            is RemoteUiState.Error -> ErrorPane(state.message, mode, container.settings, onRetry = { reload++ })
            is RemoteUiState.Success -> {
                val (items, _) = state.data
                CatalogContent(
                    title = title,
                    items = items,
                    genres = emptyList(),
                    mode = mode,
                    subtitle = subtitle,
                    onOpenItem = onOpenItem,
                    onLoadMore = {},
                    loadingMore = false,
                )
            }
        }
        return
    }

    // Movies / Series with genre chips + pagination.
    PagedCatalog(
        container = container,
        title = title,
        kind = kind,
        mode = mode,
        subtitle = subtitle,
        onOpenItem = onOpenItem,
    )
}

@Composable
private fun PagedCatalog(
    container: AppContainer,
    title: String,
    kind: CatalogKind,
    mode: DataMode,
    subtitle: String?,
    onOpenItem: (MediaItem) -> Unit,
) {
    var genres by remember { mutableStateOf<List<Genre>>(emptyList()) }
    var selectedGenreId by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var page by remember { mutableStateOf(1) }
    var hasMore by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loadMoreError by remember { mutableStateOf<String?>(null) }
    var reloadToken by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    var loadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun fetchPage(pageNum: Int, append: Boolean) {
        if (append) {
            if (loadingMore || !hasMore || loading) return
            loadingMore = true
            loadMoreError = null
        } else {
            loading = true
            error = null
            items = emptyList()
            page = 1
            hasMore = true
            loadMoreError = null
        }
        val job = scope.launch {
            try {
                val repo = container.catalogFor(mode)
                val typeHint = if (kind == CatalogKind.MOVIES) com.delfan.tv.domain.model.MediaType.MOVIE else if (kind == CatalogKind.SERIES) com.delfan.tv.domain.model.MediaType.SERIES else null
                val result: PageResult<MediaItem> = if (selectedGenreId == null) {
                    if (kind == CatalogKind.MOVIES) repo.moviesPage(pageNum) else repo.seriesPage(pageNum)
                } else {
                    repo.byGenrePage(selectedGenreId!!, pageNum, typeHint)
                }
                if (append) {
                    val existingIds = items.map { it.id }.toSet()
                    val newItems = result.items.filter { it.id !in existingIds }
                    items = items + newItems
                    hasMore = result.hasMore && newItems.isNotEmpty()
                    page = pageNum
                    if (!result.hasMore || newItems.isEmpty()) {
                        hasMore = false
                    }
                } else {
                    items = result.items
                    hasMore = result.hasMore && result.items.isNotEmpty()
                    page = 1
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (append) {
                    loadMoreError = e.message ?: tr("دریافت صفحه بعد ناموفق بود.")
                } else {
                    error = e.message ?: tr("دریافت اطلاعات ناموفق بود.")
                }
            } finally {
                if (append) loadingMore = false else loading = false
            }
        }
        if (append) loadJob = job
    }

    // Load genres once.
    LaunchedEffect(mode, reloadToken) {
        val repo = container.catalogFor(mode)
        genres = runCatching { repo.genres() }.getOrDefault(emptyList())
    }

    // Load first page / reset when genre changes.
    LaunchedEffect(mode, selectedGenreId, reloadToken) {
        loadJob?.cancel()
        loading = true
        error = null
        items = emptyList()
        page = 1
        hasMore = true
        loadMoreError = null
        try {
            val repo = container.catalogFor(mode)
            val typeHint = if (kind == CatalogKind.MOVIES) com.delfan.tv.domain.model.MediaType.MOVIE else if (kind == CatalogKind.SERIES) com.delfan.tv.domain.model.MediaType.SERIES else null
            val result: PageResult<MediaItem> = if (selectedGenreId == null) {
                if (kind == CatalogKind.MOVIES) repo.moviesPage(1) else repo.seriesPage(1)
            } else {
                repo.byGenrePage(selectedGenreId!!, 1, typeHint)
            }
            items = result.items
            hasMore = result.hasMore && result.items.isNotEmpty()
            page = 1
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: tr("دریافت اطلاعات ناموفق بود.")
        } finally {
            loading = false
        }
    }

    fun loadMore() {
        if (loading || loadingMore || !hasMore) return
        val nextPage = page + 1
        fetchPage(nextPage, true)
    }

    if (loading && items.isEmpty()) {
        LoadingPane(mode)
        return
    }
    if (error != null && items.isEmpty()) {
        ErrorPane(error!!, mode, container.settings, onRetry = { reloadToken++ })
        return
    }

    CatalogContent(
        title = title,
        items = items,
        genres = genres,
        mode = mode,
        subtitle = subtitle,
        selectedGenreId = selectedGenreId,
        onGenreSelected = { g ->
            selectedGenreId = if (selectedGenreId == g) null else g
        },
        onOpenItem = onOpenItem,
        onLoadMore = { loadMore() },
        loadingMore = loadingMore,
        hasMore = hasMore,
        loadMoreError = loadMoreError,
        onRetryMore = { loadMore() },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CatalogContent(
    title: String,
    items: List<MediaItem>,
    genres: List<Genre>,
    mode: DataMode,
    subtitle: String?,
    selectedGenreId: String? = null,
    onGenreSelected: (String?) -> Unit = {},
    onOpenItem: (MediaItem) -> Unit,
    onLoadMore: () -> Unit,
    loadingMore: Boolean,
    hasMore: Boolean = true,
    loadMoreError: String? = null,
    onRetryMore: () -> Unit = {},
) {
    val gridState = rememberLazyGridState()
    val firstChipFocus = remember { FocusRequester() }
    val firstItemFocus = remember { FocusRequester() }
    val firstRequester = if (genres.isNotEmpty()) firstChipFocus else if (items.isNotEmpty()) firstItemFocus else null
    SidebarNavigationFocusTarget(ready = firstRequester != null, requester = firstRequester)
    val hasMoreState = rememberUpdatedState(hasMore)
    val loadingMoreState = rememberUpdatedState(loadingMore)
    LaunchedEffect(gridState) {
        snapshotFlow {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = gridState.layoutInfo.totalItemsCount
            total > 0 && last >= total - 4
        }.collect { nearEnd ->
            if (nearEnd && hasMoreState.value && !loadingMoreState.value && items.isNotEmpty()) {
                onLoadMore()
            }
        }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides MinimalBringIntoViewSpec) {
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 88.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background)
            .testTag("catalog-grid")
            .padding(bottom = ScreenBottomSpacing),
        contentPadding = PaddingValues(start = 40.dp, end = 40.dp, top = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ScreenHeading(
                title = title,
                subtitle = subtitle,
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
                            text = tr("همه"),
                            selected = selectedGenreId == null,
                            onClick = { onGenreSelected(null) },
                            focusRequester = firstChipFocus,
                        )
                    }
                    items(genres, key = { it.id }) { genre ->
                        TvChip(
                            text = displayGenreName(genre, AppLocale.current),
                            selected = selectedGenreId == genre.id,
                            onClick = { onGenreSelected(genre.id) },
                        )
                    }
                }
            }
        }
        itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
            PosterCard(
                item = item,
                onClick = { onOpenItem(item) },
                modifier = Modifier.testTag("catalog-item-${item.id}"),
                width = null,
                focusRequester = if (index == 0) firstItemFocus else null,
            )
        }
        if (loadingMore) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = DelfanPalette.Accent)
                }
            }
        }
        if (loadMoreError != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TvButton(text = tr("تلاش دوباره"), onClick = onRetryMore)
                }
            }
        }
        if (items.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tr("موردی در این دسته پیدا نشد."),
                        style = MaterialTheme.typography.bodyLarge,
                        color = DelfanPalette.TextSecondary,
                    )
                }
            }
        }
    }
    }
}
