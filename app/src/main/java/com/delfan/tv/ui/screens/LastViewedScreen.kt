package com.delfan.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.AppContainer
import com.delfan.tv.common.toPersianDigits
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.ui.components.ContinueWatchingCard
import com.delfan.tv.ui.components.RemoteUiState
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.loadState
import com.delfan.tv.ui.theme.DelfanPalette

@Composable
fun LastViewedScreen(
    container: AppContainer,
    onOpenItem: (MediaItem) -> Unit,
    onPlay: (mediaId: String, episodeId: String?) -> Unit,
) {
    val settings = container.settings
    val mode by settings.dataMode.collectAsStateWithLifecycle()
    val progress by settings.watchProgress.collectAsStateWithLifecycle()
    val progressIds = progress.map { it.mediaId + ":" + (it.episodeId ?: "") }
    val progressState = loadState("last-viewed-items-$mode-$progressIds", mode, 0) {
        val repo = container.catalogFor(mode)
        progress.associate { p -> p.mediaId to runCatching { repo.item(p.mediaId) }.getOrNull() }
    }
    val progressItems: Map<String, MediaItem?> =
        (progressState as? RemoteUiState.Success)?.data.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background)
            .padding(horizontal = 40.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeading(
            title = "آخرین بازدیدها",
            subtitle = "${progress.size.toPersianDigits()} عنوان",
        )
        if (progress.isEmpty()) {
            androidx.compose.material3.Text(
                text = "هنوز عنوانی مشاهده نکرده‌اید. پس از پخش هر عنوان، اینجا نمایش داده می‌شود.",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextSecondary,
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(progress, key = { it.mediaId + (it.episodeId ?: "") }) { p ->
                    ContinueWatchingCard(
                        progress = p,
                        item = progressItems[p.mediaId],
                        onClick = { onPlay(p.mediaId, p.episodeId) },
                        widthDp = 420.dp,
                        resolveItem = { id -> runCatching { container.catalogFor(mode).item(id) }.getOrNull() },
                    )
                }
            }
        }
    }
}
