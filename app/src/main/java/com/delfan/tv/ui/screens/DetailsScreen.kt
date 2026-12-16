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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.delfan.tv.domain.model.Episode
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.model.label
import com.delfan.tv.ui.components.CastCard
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
fun DetailsScreen(
    mediaId: String,
    container: AppContainer,
    onBack: () -> Unit,
    onPlay: (mediaId: String, episodeId: String?) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
) {
    val item = remember(mediaId) { container.catalog.item(mediaId) }
    val favorites by container.settings.favorites.collectAsStateWithLifecycle()
    val playFocus = remember { FocusRequester() }
    var notice by remember { mutableStateOf<String?>(null) }
    var selectedSeason by rememberSaveable(mediaId) { mutableStateOf(1) }

    LaunchedEffect(mediaId) {
        delay(150)
        runCatching { playFocus.requestFocus() }
    }

    if (item == null) {
        Column(
            modifier = Modifier.fillMaxSize().background(DelfanPalette.Background).padding(48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(text = "این عنوان پیدا نشد.", style = MaterialTheme.typography.headlineMedium)
            TvButton(text = "بازگشت", onClick = onBack, icon = Icons.AutoMirrored.Filled.ArrowBack)
        }
        return
    }

    val isFavorite = item.id in favorites
    val genreTitles = remember { container.catalog.genres().associate { it.id to it.title } }
    val seasons = item.seasons
    val currentSeason = seasons.firstOrNull { it.number == selectedSeason } ?: seasons.firstOrNull()
    val related = remember(item.id) {
        (container.catalog.allMovies() + container.catalog.allSeries())
            .filter { it.id != item.id && it.genres.any { g -> g in item.genres } }
            .take(8)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item(key = "header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
            ) {
                PosterArt(
                    item = item,
                    title = item.title,
                    aspectRatio = 16f / 7f,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    DelfanPalette.Background.copy(alpha = 0.35f),
                                    DelfanPalette.Background.copy(alpha = 0.82f),
                                    DelfanPalette.Background,
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 36.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        TvButton(
                            text = "بازگشت",
                            onClick = onBack,
                            style = TvButtonStyle.Ghost,
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                        )
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            InfoBadge(text = item.type.label, color = DelfanPalette.BlueBright)
                            InfoBadge(text = "داده نمونه", color = DelfanPalette.Warning)
                            item.status?.let { InfoBadge(text = it, color = DelfanPalette.Good) }
                        }
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.headlineLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        item.originalTitle?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = DelfanPalette.TextMuted,
                                maxLines = 1,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MetaChip("سال ${item.year.toPersianDigits()}")
                            MetaChip("IMDb ${formatImdb(item.imdb)}", DelfanPalette.Gold)
                            if (item.type == MediaType.MOVIE) {
                                item.durationMinutes?.let { MetaChip(formatMinutes(it)) }
                            } else {
                                MetaChip("${seasons.size.toPersianDigits()} فصل")
                            }
                            item.genres.take(3).forEach { id ->
                                MetaChip(genreTitles[id] ?: id)
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 6.dp),
                        ) {
                            TvButton(
                                text = if (item.type == MediaType.SERIES) "پخش قسمت اول" else "پخش",
                                onClick = {
                                    if (item.type == MediaType.SERIES) {
                                        val first = seasons.firstOrNull()?.episodes?.firstOrNull()
                                        onPlay(item.id, first?.id)
                                    } else {
                                        onPlay(item.id, null)
                                    }
                                },
                                style = TvButtonStyle.Primary,
                                icon = Icons.Filled.PlayArrow,
                                focusRequester = playFocus,
                            )
                            TvButton(
                                text = if (isFavorite) "حذف از علاقه‌مندی" else "افزودن به علاقه‌مندی",
                                onClick = {
                                    container.settings.toggleFavorite(item.id)
                                    notice = if (isFavorite) {
                                        "از علاقه‌مندی‌های این دستگاه حذف شد."
                                    } else {
                                        "به علاقه‌مندی‌های این دستگاه اضافه شد. (فقط روی همین دستگاه ذخیره می‌شود)"
                                    }
                                },
                                icon = Icons.Filled.Favorite,
                            )
                            TvButton(
                                text = "پخش تیزر",
                                onClick = {
                                    notice = "تیزر برای این محتوای نمونه در دسترس نیست. پخش تیزر به سرور دلفان نیاز دارد."
                                },
                                icon = Icons.Filled.Star,
                            )
                        }
                    }
                }
            }
        }

        item(key = "info") {
            Column(
                modifier = Modifier.padding(horizontal = 36.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                notice?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = DelfanPalette.Accent,
                    )
                }
                Text(text = "داستان", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = DelfanPalette.TextPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item.countries.take(2).forEach { MetaChip("کشور: $it") }
                    item.dubbing?.let { MetaChip("صداگذاری: $it") }
                }
            }
        }

        if (item.type == MediaType.SERIES && seasons.isNotEmpty()) {
            item(key = "episodes") {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = "فصل‌ها و قسمت‌ها", style = MaterialTheme.typography.titleLarge)
                        seasons.forEach { season ->
                            TvChip(
                                text = season.title,
                                selected = season.number == (currentSeason?.number ?: 1),
                                onClick = { selectedSeason = season.number },
                            )
                        }
                    }
                    if (currentSeason != null) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 36.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(currentSeason.episodes, key = { it.id }) { episode ->
                                EpisodeCard(
                                    item = item,
                                    episode = episode,
                                    onClick = { onPlay(item.id, episode.id) },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (item.cast.isNotEmpty()) {
            item(key = "cast") {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Text(
                        text = "بازیگران و عوامل",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 36.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 36.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(item.cast, key = { it }) { name ->
                            CastCard(
                                name = name,
                                onClick = {
                                    notice = "صفحه بازیگران در این نسخه نمایشی است."
                                },
                            )
                        }
                    }
                }
            }
        }

        if (related.isNotEmpty()) {
            item(key = "related") {
                SectionRow(
                    title = "مرتبط",
                    items = related,
                    onItemClick = onOpenItem,
                    startPadding = 36,
                )
            }
        }
    }
}

@Composable
private fun MetaChip(text: String, color: Color = DelfanPalette.TextSecondary) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(DelfanPalette.Surface)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

@Composable
private fun EpisodeCard(
    item: MediaItem,
    episode: Episode,
    onClick: () -> Unit,
) {
    TvFocusable(
        onClick = onClick,
        modifier = Modifier.width(250.dp),
        shape = RoundedCornerShape(12.dp),
        focusedScale = 1.05f,
        background = DelfanPalette.Surface,
        focusedBackground = DelfanPalette.SurfaceFocused,
        unfocusedBorder = DelfanPalette.Divider,
        focusedBorder = DelfanPalette.Accent,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                PosterArt(
                    item = item,
                    title = "قسمت ${episode.number}",
                    aspectRatio = 16f / 9f,
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "قسمت ${episode.number.toPersianDigits()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatMinutes(episode.durationMinutes),
                    style = MaterialTheme.typography.labelMedium,
                    color = DelfanPalette.TextSecondary,
                )
            }
            Text(
                text = episode.description,
                style = MaterialTheme.typography.labelMedium,
                color = DelfanPalette.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
