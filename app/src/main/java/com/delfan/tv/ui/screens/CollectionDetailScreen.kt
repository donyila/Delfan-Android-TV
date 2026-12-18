package com.delfan.tv.ui.screens

import com.delfan.tv.common.tr
import com.delfan.tv.common.toLocalizedDigits
import com.delfan.tv.common.trf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.AppContainer
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.ui.components.RemoteUiState
import com.delfan.tv.ui.components.loadState

@Composable
fun CollectionDetailScreen(
    container: AppContainer,
    collectionId: String,
    onOpenItem: (MediaItem) -> Unit,
) {
    val mode by container.settings.dataMode.collectAsStateWithLifecycle()
    var reload by remember { mutableStateOf(0) }
    val state = loadState("collection-$collectionId-$mode", mode, reload) {
        val repo = container.catalogFor(mode)
        val collection = repo.collection(collectionId)
        val items = repo.collectionItems(collectionId)
        collection to items
    }
    when (state) {
        is RemoteUiState.Loading -> com.delfan.tv.ui.components.LoadingPane(mode)
        is RemoteUiState.Error -> com.delfan.tv.ui.components.ErrorPane(state.message, mode, container.settings, onRetry = { reload++ })
        is RemoteUiState.Success -> {
            val (collection, items) = state.data
            CatalogScreen(
                container = container,
                title = collection?.title ?: tr("کالکشن"),
                kind = CatalogKind.GENRE,
                genreId = collectionId,
                onOpenItem = onOpenItem,
                subtitle = collection?.description?.takeIf { it.isNotBlank() } ?: trf("{0} عنوان", items.size.toLocalizedDigits()),
                itemsOverride = items,
            )
        }
    }
}
