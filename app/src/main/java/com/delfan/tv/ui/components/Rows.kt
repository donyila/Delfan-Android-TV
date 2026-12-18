package com.delfan.tv.ui.components

import com.delfan.tv.common.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.ui.theme.DelfanPalette

private const val PREFETCH_COUNT = 3
private const val PREFETCH_DELAY_MS = 350L

/** A horizontal, lazily-built poster row with a cinematic section heading. */
@Composable
fun SectionRow(
    title: String,
    items: List<MediaItem>,
    onItemClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    onSeeAll: (() -> Unit)? = null,
    startPadding: Int = 56,
    cardWidth: Dp? = null,
    showTitle: Boolean = false,
    focusKeyPrefix: String? = null,
    focusRequests: MutableMap<String, FocusRequester>? = null,
    onItemFocused: ((String) -> Unit)? = null,
) {
    if (items.isEmpty()) return
    val defaultWidth = (LocalConfiguration.current.screenWidthDp * 0.085f).coerceIn(86f, 176f).dp
    val posterWidth = cardWidth ?: defaultWidth
    val listState = rememberLazyListState()
    val tvdb = LocalTvdbRepository.current

    // Visible cards enrich themselves immediately. After a short pause, prefetch
    // at most a few following items so scrolling feels fast without flooding TVDB.
    LaunchedEffect(items, tvdb) {
        if (tvdb == null) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collect { lastVisible ->
                if (lastVisible >= 0) {
                    delay(PREFETCH_DELAY_MS)
                    val end = minOf(items.size - 1, lastVisible + PREFETCH_COUNT)
                    for (index in (lastVisible + 1)..end) {
                        tvdb.prefetch(items[index])
                    }
                }
            }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startPadding.dp, end = startPadding.dp, top = 14.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = DelfanPalette.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            if (onSeeAll != null) {
                TvChip(text = tr("مشاهده همه"), onClick = onSeeAll)
            }
        }
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = startPadding.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { it.id }) { item ->
                val focusKey = focusKeyPrefix?.let { "$it:${item.id}" }
                val requester = remember(focusKey) { FocusRequester() }
                if (focusKey != null && focusRequests != null) {
                    DisposableEffect(focusKey, requester) {
                        focusRequests[focusKey] = requester
                        onDispose {
                            if (focusRequests[focusKey] === requester) focusRequests.remove(focusKey)
                        }
                    }
                }
                PosterCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    widthDp = posterWidth,
                    showTitle = showTitle,
                    focusRequester = if (focusKey != null) requester else null,
                    onFocus = if (focusKey != null && onItemFocused != null) {
                        { onItemFocused(focusKey) }
                    } else null,
                )
            }
        }
    }
}

/** A simple titled section of custom content (used for grids, chips, episodes). */
@Composable
fun ScreenHeading(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Column(modifier = modifier.padding(top = 6.dp, bottom = 8.dp)) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium)
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextSecondary,
            )
        }
    }
}

/** Clearly marked informational / unavailable state card. */
@Composable
fun NoticeCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    accent: androidx.compose.ui.graphics.Color = DelfanPalette.BlueBright,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = accent)
        Text(text = message, style = MaterialTheme.typography.bodyMedium)
    }
}
