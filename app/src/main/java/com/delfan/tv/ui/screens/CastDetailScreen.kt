package com.delfan.tv.ui.screens

import com.delfan.tv.common.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.AppContainer
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.ui.components.ErrorPane
import com.delfan.tv.ui.components.LoadingPane
import com.delfan.tv.ui.components.RemoteUiState
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.theme.DelfanPalette
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp

@Composable
fun CastDetailScreen(
    castId: String,
    castName: String? = null,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenItem: (com.delfan.tv.domain.model.MediaItem) -> Unit,
) {
    val mode by container.settings.dataMode.collectAsStateWithLifecycle()
    var reload by remember { mutableStateOf(0) }
    val title = castName?.takeIf { it.isNotBlank() } ?: tr("آثار مرتبط")
    val state = com.delfan.tv.ui.components.loadState("cast-$castId-$mode", mode, reload) {
        val repo = container.catalogFor(mode)
        val works = if (castId.isNotBlank()) repo.castWorks(castId) else emptyList()
        if (works.isNotEmpty()) {
            works
        } else {
            val name = castName?.trim().orEmpty()
            if (name.isBlank()) emptyList() else repo.search(name)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background)
            .padding(start = 40.dp, end = 40.dp, top = 20.dp),
    ) {
        ScreenHeading(title = title, subtitle = null)
        when (state) {
            is RemoteUiState.Loading -> LoadingPane(mode)
            is RemoteUiState.Error -> ErrorPane(state.message, mode, container.settings, onRetry = { reload++ })
            is RemoteUiState.Success -> CatalogScreen(
                container = container,
                title = title,
                kind = CatalogKind.GENRE,
                onOpenItem = onOpenItem,
                itemsOverride = state.data,
            )
        }
    }
}
