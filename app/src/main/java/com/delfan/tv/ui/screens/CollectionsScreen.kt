package com.delfan.tv.ui.screens

import com.delfan.tv.common.ImageCategory
import com.delfan.tv.common.imageCategory

import com.delfan.tv.common.tr
import com.delfan.tv.common.trf
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.delfan.tv.AppContainer
import com.delfan.tv.common.toLocalizedDigits
import com.delfan.tv.domain.model.Collection
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.ui.components.ErrorPane
import com.delfan.tv.ui.components.LoadingPane
import com.delfan.tv.ui.components.RemoteUiState
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.TvFocusable
import com.delfan.tv.ui.components.loadState
import com.delfan.tv.ui.SidebarNavigationFocusTarget
import com.delfan.tv.ui.theme.DelfanPalette
import kotlinx.coroutines.launch
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest

private val collectionGradients = listOf(
    listOf(Color(0xFF013C6E), Color(0xFF29B6F6)),
    listOf(Color(0xFF3A1C71), Color(0xFFD76D77)),
    listOf(Color(0xFF134E5E), Color(0xFF71B280)),
    listOf(Color(0xFF41295A), Color(0xFF2F0743)),
)

@Composable
fun CollectionsScreen(
    container: AppContainer,
    onOpenCollection: (Collection) -> Unit,
) {
    val mode by container.settings.dataMode.collectAsStateWithLifecycle()
    var items by remember { mutableStateOf<List<Collection>>(emptyList()) }
    var page by remember { mutableStateOf(1) }
    var hasMore by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadToken by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    val firstCollectionFocus = remember { FocusRequester() }
    SidebarNavigationFocusTarget(ready = !loading && items.isNotEmpty(), requester = firstCollectionFocus)

    fun fetchFirst() {
        loading = true
        error = null
        items = emptyList()
        page = 1
        hasMore = true
        scope.launch {
            try {
                val repo = container.catalogFor(mode)
                val result = repo.collectionsPage(1)
                items = result.items
                hasMore = result.hasMore && result.items.isNotEmpty()
                page = 1
            } catch (e: Exception) {
                error = e.message ?: tr("دریافت کالکشن‌ها ناموفق بود.")
            } finally {
                loading = false
            }
        }
    }

    fun loadMore() {
        if (loading || loadingMore || !hasMore) return
        loadingMore = true
        val nextPage = page + 1
        scope.launch {
            try {
                val repo = container.catalogFor(mode)
                val result = repo.collectionsPage(nextPage)
                val existing = items.map { it.id }.toSet()
                val newItems = result.items.filter { it.id !in existing }
                items = items + newItems
                hasMore = result.hasMore && newItems.isNotEmpty()
                page = nextPage
            } catch (e: Exception) {
                // ignore; keep existing
            } finally {
                loadingMore = false
            }
        }
    }

    LaunchedEffect(mode, reloadToken) {
        fetchFirst()
    }

    LaunchedEffect(gridState) {
        snapshotFlow {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = gridState.layoutInfo.totalItemsCount
            total > 0 && last >= total - 3
        }.collect { nearEnd ->
            if (nearEnd && hasMore && !loadingMore && items.isNotEmpty()) {
                loadMore()
            }
        }
    }

    if (loading && items.isEmpty()) {
        LoadingPane(mode)
        return
    }
    if (error != null && items.isEmpty()) {
        ErrorPane(error!!, mode, container.settings, onRetry = { reloadToken++ })
        return
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 300.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background)
            .testTag("collections-grid")
            .padding(bottom = ScreenBottomSpacing),
        contentPadding = PaddingValues(start = 40.dp, end = 40.dp, top = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ScreenHeading(
                title = tr("کالکشن‌ها"),
                subtitle = if (mode == DataMode.REMOTE) tr("مجموعه‌های منتخب سرور دلفان") else tr("مجموعه‌های داده نمونه"),
            )
        }
        itemsIndexed(items, key = { _, collection -> collection.id }) { gridIndex, collection ->
            val index = items.indexOf(collection)
            CollectionCard(
                collection = collection,
                gradient = collectionGradients[index.mod(collectionGradients.size)],
                onClick = { onOpenCollection(collection) },
                focusRequester = if (gridIndex == 0) firstCollectionFocus else null,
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

@Composable
private fun CollectionCard(
    collection: Collection,
    gradient: List<Color>,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    val context = LocalContext.current
    val request = remember(context, collection.posterUrl) {
        ImageRequest.Builder(context).data(collection.posterUrl).imageCategory(ImageCategory.POSTER).crossfade(true).build()
    }
    TvFocusable(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(4.dp).testTag("collection-item-${collection.id}"),
        focusRequester = focusRequester,
        shape = RoundedCornerShape(16.dp),
        focusedScale = 1.05f,
        background = DelfanPalette.Surface,
        focusedBackground = DelfanPalette.Blue,
        unfocusedBorder = DelfanPalette.Divider,
        focusedBorder = DelfanPalette.Accent,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(gradient)),
        ) {
            if (collection.posterUrl != null) {
                AsyncImage(
                    model = request,
                    contentDescription = collection.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = collection.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
                if (collection.description.isNotBlank()) {
                    Text(
                        text = collection.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = if (collection.itemIds.isNotEmpty()) {
                        trf("{0} عنوان", collection.itemIds.size.toLocalizedDigits())
                    } else {
                        tr("برای دیدن عنوان‌ها انتخاب کنید")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.75f),
                )
            }
        }
    }
}
