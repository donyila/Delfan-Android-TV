package com.delfan.tv.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.AppContainer
import com.delfan.tv.common.formatImdb
import com.delfan.tv.common.formatMinutes
import com.delfan.tv.common.toPersianDigits
import com.delfan.tv.domain.model.Collection
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.model.label
import com.delfan.tv.domain.model.WatchProgress
import com.delfan.tv.ui.components.ContinueWatchingCard
import com.delfan.tv.ui.components.InfoBadge
import com.delfan.tv.ui.components.PosterArt
import com.delfan.tv.ui.components.SectionRow
import com.delfan.tv.ui.components.TvButton
import com.delfan.tv.ui.components.TvButtonStyle
import com.delfan.tv.ui.components.TvChip
import com.delfan.tv.ui.components.TvFocusable
import com.delfan.tv.ui.theme.DelfanPalette
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    container: AppContainer,
    onOpenItem: (MediaItem) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenCollection: (Collection) -> Unit,
    onPlay: (mediaId: String, episodeId: String?) -> Unit,
) {
    val home = remember { container.catalog.home() }
    val progress by container.settings.watchProgress.collectAsStateWithLifecycle()
    val hero = home.hero.firstOrNull()
    val heroFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(200)
        runCatching { heroFocus.requestFocus() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        if (hero != null) {
            item(key = "hero") {
                HeroBanner(
                    item = hero,
                    playFocus = heroFocus,
                    onPlay = { onPlay(hero.id, null) },
                    onDetails = { onOpenItem(hero) },
                    onSearch = onOpenSearch,
                )
            }
        }
        if (progress.isNotEmpty()) {
            item(key = "continue") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "ادامه تماشا",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 48.dp, end = 48.dp, top = 8.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(progress, key = { it.mediaId + (it.episodeId ?: "") }) { p ->
                            ContinueWatchingCard(
                                progress = p,
                                item = container.catalog.item(p.mediaId),
                                onClick = { onPlay(p.mediaId, p.episodeId) },
                            )
                        }
                    }
                }
            }
        }
        items(home.rows, key = { it.id }) { row ->
            SectionRow(
                title = row.title,
                items = row.items,
                onItemClick = onOpenItem,
                onSeeAll = null,
            )
        }
        item(key = "sample-note") {
            Text(
                text = "همه عنوان‌ها و توضیحات این نسخه، داده نمونه هستند و از سرور دلفان دریافت نشده‌اند.",
                style = MaterialTheme.typography.labelMedium,
                color = DelfanPalette.TextMuted,
                modifier = Modifier.padding(horizontal = 48.dp, vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun HeroBanner(
    item: MediaItem,
    playFocus: FocusRequester,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
    onSearch: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(286.dp)
            .padding(horizontal = 32.dp, vertical = 16.dp)
            .clip(RoundedCornerShape(18.dp)),
    ) {
        // Full-bleed generated backdrop on the start side.
        PosterArt(
            item = item,
            title = item.title,
            aspectRatio = 16f / 9f,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            DelfanPalette.Background.copy(alpha = 0.96f),
                            DelfanPalette.Background.copy(alpha = 0.78f),
                            Color.Transparent,
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfoBadge(text = "ویژه دلفان", color = DelfanPalette.Accent)
                InfoBadge(text = "داده نمونه", color = DelfanPalette.Warning)
                InfoBadge(text = item.type.label, color = DelfanPalette.BlueBright)
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.displayLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.year.toPersianDigits(),
                    style = MaterialTheme.typography.labelLarge,
                    color = DelfanPalette.TextSecondary,
                )
                Text("•", color = DelfanPalette.TextMuted)
                Text(
                    text = "امتیاز IMDb ${formatImdb(item.imdb)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = DelfanPalette.Gold,
                )
                item.durationMinutes?.let {
                    Text("•", color = DelfanPalette.TextMuted)
                    Text(
                        text = formatMinutes(it),
                        style = MaterialTheme.typography.labelLarge,
                        color = DelfanPalette.TextSecondary,
                    )
                }
            }
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(0.72f),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvButton(
                    text = "پخش",
                    onClick = onPlay,
                    style = TvButtonStyle.Primary,
                    icon = Icons.Filled.PlayArrow,
                    focusRequester = playFocus,
                )
                TvButton(text = "جزئیات بیشتر", onClick = onDetails)
                TvButton(
                    text = "جستجو",
                    onClick = onSearch,
                    style = TvButtonStyle.Ghost,
                    icon = Icons.Filled.Search,
                )
            }
        }
    }
}
