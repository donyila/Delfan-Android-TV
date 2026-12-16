package com.delfan.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.AppContainer
import com.delfan.tv.common.toPersianDigits
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.ui.components.OnScreenKeyboard
import com.delfan.tv.ui.components.PosterCard
import com.delfan.tv.ui.components.QueryDisplay
import com.delfan.tv.ui.components.RemoteUiState
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.TvChip
import com.delfan.tv.ui.components.loadState
import com.delfan.tv.ui.theme.DelfanPalette
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
private val MinimalBringIntoViewSpec = object : BringIntoViewSpec {}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(
    container: AppContainer,
    onOpenItem: (MediaItem) -> Unit,
) {
    val mode by container.settings.dataMode.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val history by container.settings.searchHistory.collectAsStateWithLifecycle()
    var reload by remember { mutableStateOf(0) }
    val state = loadState("search-$mode-$query", mode, reload) {
        if (query.isBlank()) {
            emptyList()
        } else {
            if (mode == DataMode.REMOTE) delay(450)
            container.catalogFor(mode).search(query)
        }
    }
    val results = (state as? RemoteUiState.Success)?.data.orEmpty()
    val firstKeyFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(200)
        runCatching { firstKeyFocus.requestFocus() }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background)
            .padding(horizontal = 28.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Column(modifier = Modifier.width(380.dp)) {
            ScreenHeading(title = "جستجو", subtitle = "جستجوی فیلم و سریال")
            QueryDisplay(query = query)
            Spacer(Modifier.height(10.dp))
            OnScreenKeyboard(
                onKey = { query += it },
                onBackspace = { query = query.dropLast(1) },
                onClear = { query = "" },
                firstFocus = firstKeyFocus,
            )
            if (history.isNotEmpty() && query.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "جستجوهای اخیر",
                    style = MaterialTheme.typography.labelMedium,
                    color = DelfanPalette.TextMuted,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 6.dp),
                ) {
                    items(history, key = { it }) { q ->
                        TvChip(text = q, onClick = { query = q })
                    }
                }
            }
        }

        Column(modifier = Modifier.weight(1f).fillMaxSize()) {
            ScreenHeading(
                title = if (query.isBlank()) "نتایج" else "نتایج جستجو",
                subtitle = when {
                    query.isBlank() -> "حرف‌ها را با کنترل از راه دور انتخاب کنید"
                    state is RemoteUiState.Loading -> "در حال جستجو…"
                    state is RemoteUiState.Error -> "جستجو ناموفق بود"
                    results.isEmpty() -> "موردی یافت نشد"
                    else -> "${results.size.toPersianDigits()} نتیجه" +
                        if (mode == DataMode.REMOTE) " از سرور دلفان" else " نمونه"
                },
            )
            when {
                state is RemoteUiState.Error -> {
                    Text(
                        text = (state as RemoteUiState.Error).message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = DelfanPalette.Warning,
                    )
                }
                results.isNotEmpty() -> {
                    CompositionLocalProvider(LocalBringIntoViewSpec provides MinimalBringIntoViewSpec) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 118.dp),
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 16.dp, top = 4.dp),
                    ) {
                        items(results, key = { it.id }) { item ->
                            PosterCard(
                                item = item,
                                width = null,
                                onClick = {
                                    container.settings.addSearchQuery(query)
                                    onOpenItem(item)
                                },
                            )
                        }
                    }
                    }
                }
                query.isNotBlank() && state is RemoteUiState.Success -> {
                    Text(
                        text = "برای «$query» نتیجه‌ای پیدا نشد. املای عبارت را بررسی کنید.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DelfanPalette.TextSecondary,
                    )
                }
                query.isBlank() -> {
                    Text(
                        text = "نام فیلم، سریال، ژانر یا بازیگر را وارد کنید.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DelfanPalette.TextSecondary,
                    )
                }
            }
        }
    }
}
