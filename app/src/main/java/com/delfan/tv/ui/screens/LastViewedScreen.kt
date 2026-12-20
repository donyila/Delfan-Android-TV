package com.delfan.tv.ui.screens

import com.delfan.tv.common.tr
import com.delfan.tv.common.trf
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.AppContainer
import com.delfan.tv.common.toLocalizedDigits
import com.delfan.tv.domain.model.LastViewedEntry
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.ui.components.PosterCard
import com.delfan.tv.ui.components.RemoteUiState
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.loadState
import com.delfan.tv.ui.SidebarNavigationFocusTarget
import com.delfan.tv.ui.theme.DelfanPalette

@Composable
fun LastViewedScreen(
    container: AppContainer,
    onOpenItem: (MediaItem) -> Unit,
    onPlay: (mediaId: String, episodeId: String?, qualityId: String?) -> Unit,
) {
    val settings = container.settings
    val mode by settings.dataMode.collectAsStateWithLifecycle()
    val entries by settings.lastViewed.collectAsStateWithLifecycle()
    val entryIds = entries.map { it.mediaId }
    val firstItemFocus = remember { FocusRequester() }
    SidebarNavigationFocusTarget(ready = entries.isNotEmpty(), requester = firstItemFocus)

    val itemsState = loadState("last-viewed-resolve-$mode-${entryIds.joinToString(",")}", mode, 0) {
        val repo = container.catalogFor(mode)
        entries.associate { e ->
            e.mediaId to (runCatching { repo.item(e.mediaId) }.getOrNull()
                ?: MediaItem(
                    id = e.mediaId,
                    title = e.title,
                    type = e.type ?: com.delfan.tv.domain.model.MediaType.MOVIE,
                    year = 0,
                    posterUrl = e.posterUrl,
                    artworkUrl = e.posterUrl,
                    delfanPosterUrl = e.posterUrl,
                    delfanArtworkUrl = e.posterUrl,
                ))
        }
    }
    val resolved: Map<String, MediaItem> =
        (itemsState as? RemoteUiState.Success)?.data.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background)
            .padding(start = 40.dp, end = 40.dp, top = 20.dp),
    ) {
        ScreenHeading(
            title = tr("آخرین بازدیدها"),
            subtitle = trf("{0} عنوان", entries.size.toLocalizedDigits()),
        )
        if (entries.isEmpty()) {
            Text(
                text = tr("هنوز عنوانی مشاهده نکرده‌اید. پس از باز کردن یا پخش هر عنوان، اینجا نمایش داده می‌شود."),
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextSecondary,
                modifier = Modifier.padding(bottom = ScreenBottomSpacing),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 88.dp),
                modifier = Modifier.fillMaxSize().testTag("last-viewed-grid").padding(bottom = ScreenBottomSpacing),
                contentPadding = PaddingValues(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(entries, key = { _, entry -> entry.mediaId }) { index, entry ->
                    val item = resolved[entry.mediaId]
                        ?: MediaItem(
                            id = entry.mediaId,
                            title = entry.title,
                            type = entry.type ?: com.delfan.tv.domain.model.MediaType.MOVIE,
                            year = 0,
                            posterUrl = entry.posterUrl,
                        )
                    PosterCard(
                        item = item,
                        onClick = { onOpenItem(item) },
                        modifier = Modifier.testTag("last-viewed-item-${entry.mediaId}"),
                        width = null,
                        focusRequester = if (index == 0) firstItemFocus else null,
                    )
                }
            }
        }
    }
}
