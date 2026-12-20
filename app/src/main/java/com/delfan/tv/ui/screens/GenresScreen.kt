package com.delfan.tv.ui.screens

import com.delfan.tv.common.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.AppContainer
import com.delfan.tv.common.AppLocale
import com.delfan.tv.common.displayGenreName
import com.delfan.tv.domain.model.Genre
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.ui.components.ErrorPane
import com.delfan.tv.ui.components.LoadingPane
import com.delfan.tv.ui.components.RemoteUiState
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.TvFocusable
import com.delfan.tv.ui.components.loadState
import com.delfan.tv.ui.SidebarNavigationFocusTarget
import com.delfan.tv.ui.theme.DelfanPalette

@OptIn(ExperimentalFoundationApi::class)
private val MinimalBringIntoViewSpec = object : BringIntoViewSpec {}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GenresScreen(
    container: AppContainer,
    onOpenGenre: (Genre) -> Unit,
) {
    val mode by container.settings.dataMode.collectAsStateWithLifecycle()
    var reload by remember { mutableStateOf(0) }
    val state = loadState("genres-$mode", mode, reload) {
        container.catalogFor(mode).genres()
    }
    val firstGenreFocus = remember { FocusRequester() }
    val genresReady = (state as? RemoteUiState.Success)?.data?.isNotEmpty() == true
    SidebarNavigationFocusTarget(ready = genresReady, requester = firstGenreFocus)
    when (state) {
        is RemoteUiState.Loading -> LoadingPane(mode)
        is RemoteUiState.Error -> ErrorPane(state.message, mode, container.settings, onRetry = { reload++ })
        is RemoteUiState.Success -> CompositionLocalProvider(LocalBringIntoViewSpec provides MinimalBringIntoViewSpec) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 170.dp),
            modifier = Modifier
                .fillMaxSize()
                .background(DelfanPalette.Background)
                .testTag("genres-grid")
                .padding(bottom = ScreenBottomSpacing),
            contentPadding = PaddingValues(start = 40.dp, end = 40.dp, top = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ScreenHeading(
                    title = tr("ژانرها"),
                    subtitle = if (mode == DataMode.REMOTE) tr("ژانرهای دریافتی از سرور دلفان") else tr("فیلم و سریال نمونه براساس ژانر"),
                )
            }
            itemsIndexed(state.data, key = { _, genre -> genre.id }) { index, genre ->
                TvFocusable(
                    onClick = { onOpenGenre(genre) },
                    focusRequester = if (index == 0) firstGenreFocus else null,
                    modifier = Modifier.fillMaxWidth().padding(4.dp).testTag("genre-item-${genre.id}"),
                    shape = RoundedCornerShape(14.dp),
                    focusedScale = 1.06f,
                    background = DelfanPalette.Surface,
                    focusedBackground = DelfanPalette.Blue,
                    unfocusedBorder = DelfanPalette.Divider,
                    focusedBorder = DelfanPalette.Accent,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp)
                            .background(
                                brush = Brush.linearGradient(
                                    listOf(DelfanPalette.BlueDeep, DelfanPalette.SurfaceHigh)
                                ),
                                shape = RoundedCornerShape(10.dp),
                            )
                            .padding(horizontal = 18.dp, vertical = 26.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = displayGenreName(genre, AppLocale.current),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                            )
                            Text(
                                text = "‹",
                                style = MaterialTheme.typography.titleLarge,
                                color = DelfanPalette.Accent,
                            )
                        }
                    }
                }
            }
        }
    }
    }
}
