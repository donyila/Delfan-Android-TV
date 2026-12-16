package com.delfan.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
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
import com.delfan.tv.common.toPersianDigits
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.repository.DelfanRepository
import com.delfan.tv.domain.repository.SettingsRepository
import com.delfan.tv.ui.components.OnScreenKeyboard
import com.delfan.tv.ui.components.PosterCard
import com.delfan.tv.ui.components.QueryDisplay
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.TvChip
import com.delfan.tv.ui.theme.DelfanPalette
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(
    repository: DelfanRepository,
    settings: SettingsRepository,
    onOpenItem: (MediaItem) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val history by settings.searchHistory.collectAsStateWithLifecycle()
    val results = remember(query) { repository.search(query) }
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
                    results.isEmpty() -> "موردی یافت نشد"
                    else -> "${results.size.toPersianDigits()} نتیجه"
                },
            )
            if (results.isNotEmpty()) {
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
                                settings.addSearchQuery(query)
                                onOpenItem(item)
                            },
                        )
                    }
                }
            } else if (query.isNotBlank()) {
                Text(
                    text = "برای «$query» نتیجه‌ای پیدا نشد. املای عبارت را بررسی کنید.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DelfanPalette.TextSecondary,
                )
            } else {
                Text(
                    text = "نام فیلم، سریال، ژانر یا بازیگر را وارد کنید.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DelfanPalette.TextSecondary,
                )
            }
        }
    }
}
