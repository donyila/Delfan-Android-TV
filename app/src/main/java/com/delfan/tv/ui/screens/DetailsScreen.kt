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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.ui.components.CastCard
import com.delfan.tv.ui.components.ErrorPane
import com.delfan.tv.ui.components.InfoBadge
import com.delfan.tv.ui.components.LoadingPane
import com.delfan.tv.ui.components.PosterArt
import com.delfan.tv.ui.components.RemoteUiState
import com.delfan.tv.ui.components.SectionRow
import com.delfan.tv.ui.components.TvButton
import com.delfan.tv.ui.components.TvButtonStyle
import com.delfan.tv.ui.components.TvChip
import com.delfan.tv.ui.components.TvFocusable
import com.delfan.tv.ui.components.loadState
import com.delfan.tv.ui.theme.DelfanPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class DetailPayload(
    val item: MediaItem,
    val genreTitles: Map<String, String>,
    val related: List<MediaItem>,
)

@Composable
fun DetailsScreen(
    mediaId: String,
    container: AppContainer,
    onBack: () -> Unit,
    onPlay: (mediaId: String, episodeId: String?) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
) {
    val mode by container.settings.dataMode.collectAsStateWithLifecycle()
    var reload by remember { mutableStateOf(0) }
    val state = loadState("details-$mediaId-$mode", mode, reload) {
        val repo = container.catalogFor(mode)
        val item = repo.item(mediaId) ?: error("این عنوان در سرور پیدا نشد.")
        val genres = runCatching { repo.genres().associate { it.id to it.title } }.getOrDefault(emptyMap())
        val related = runCatching { repo.related(mediaId) }.getOrDefault(emptyList())
        DetailPayload(item, genres, related)
    }
    when (state) {
        is RemoteUiState.Loading -> LoadingPane(mode)
        is RemoteUiState.Error -> Column(
            modifier = Modifier.fillMaxSize().background(DelfanPalette.Background),
        ) {
            Row(modifier = Modifier.padding(horizontal = 36.dp, vertical = 16.dp)) {
                TvButton(
                    text = "بازگشت",
                    onClick = onBack,
                    style = TvButtonStyle.Ghost,
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                )
            }
            ErrorPane(state.message, mode, container.settings, onRetry = { reload++ })
        }
        is RemoteUiState.Success -> DetailContent(
            payload = state.data,
            container = container,
            mode = mode,
            onBack = onBack,
            onPlay = onPlay,
            onOpenItem = onOpenItem,
        )
    }
}

@Composable
private fun DetailContent(
    payload: DetailPayload,
    container: AppContainer,
    mode: DataMode,
    onBack: () -> Unit,
    onPlay: (mediaId: String, episodeId: String?) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
) {
    val item = payload.item
    val favorites by container.settings.favorites.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val playFocus = remember { FocusRequester() }
    var notice by remember { mutableStateOf<String?>(null) }
    var selectedSeason by rememberSaveable(item.id) { mutableStateOf(1) }
    var remoteFavoriteOverride by remember(item.id, item.isFavorite) { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(item.id) {
        delay(150)
        runCatching { playFocus.requestFocus() }
    }

    val isFavorite = remoteFavoriteOverride ?: if (mode == DataMode.REMOTE) {
        item.isFavorite
    } else {
        item.id in favorites
    }
    val genreTitles = payload.genreTitles
    val seasons = item.seasons
    val currentSeason = seasons.firstOrNull { it.number == selectedSeason } ?: seasons.firstOrNull()
    val related = payload.related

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
                            InfoBadge(
                                text = if (mode == DataMode.REMOTE) "سرور دلفان" else "داده نمونه",
                                color = if (mode == DataMode.REMOTE) DelfanPalette.Good else DelfanPalette.Warning,
                            )
                            item.status?.takeIf { it.isNotBlank() }?.let {
                                InfoBadge(text = it, color = DelfanPalette.Good)
                            }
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
                            } else if (seasons.isNotEmpty()) {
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
                                    if (mode == DataMode.REMOTE) {
                                        val repo = container.catalogFor(DataMode.REMOTE)
                                        scope.launch {
                                            if (repo.isRemoteAccount()) {
                                                val target = !isFavorite
                                                repo.setFavorite(item.id, target).onSuccess {
                                                    remoteFavoriteOverride = target
                                                    notice = if (target) {
                                                        "به علاقه‌مندی‌های حساب سرور اضافه شد."
                                                    } else {
                                                        "از علاقه‌مندی‌های حساب سرور حذف شد."
                                                    }
                                                }.onFailure { error ->
                                                    notice = error.message ?: "تغییر علاقه‌مندی ناموفق بود."
                                                }
                                            } else {
                                                container.settings.toggleFavorite(item.id)
                                                notice = "به علاقه‌مندی‌های محلی اضافه شد (برای علاقه‌مندی سرور وارد حساب شوید)."
                                            }
                                        }
                                    } else {
                                        container.settings.toggleFavorite(item.id)
                                        notice = if (isFavorite) {
                                            "از علاقه‌مندی‌های نمونه حذف شد."
                                        } else {
                                            "به علاقه‌مندی‌های نمونه اضافه شد."
                                        }
                                    }
                                },
                                icon = Icons.Filled.Favorite,
                            )
                            TvButton(
                                text = "پخش تیزر",
                                onClick = {
                                    notice = if (!item.trailerUrl.isNullOrBlank() && mode == DataMode.REMOTE) {
                                        "لینک تیزر از سرور دریافت شد، اما پخش مستقیم تیزر در این نسخه به صفحه پخش وصل نشده است."
                                    } else {
                                        "تیزر برای این عنوان در دسترس نیست."
                                    }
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
                if (mode == DataMode.REMOTE && !item.statePlay) {
                    Text(
                        text = "پخش آنلاین برای این عنوان با وضعیت حساب فعلی غیرفعال است (StatePlay=F). " +
                            "این برنامه محدودیت سرور را دور نمی‌زند.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DelfanPalette.Warning,
                    )
                }
                if (item.description.isNotBlank()) {
                    Text(text = "داستان", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = DelfanPalette.TextPrimary,
                    )
                }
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
                                    notice = "صفحه جزئیات بازیگر در این نسخه پیاده‌سازی نشده است."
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
                if (episode.durationMinutes > 0) {
                    Text(
                        text = formatMinutes(episode.durationMinutes),
                        style = MaterialTheme.typography.labelMedium,
                        color = DelfanPalette.TextSecondary,
                    )
                }
            }
            if (episode.description.isNotBlank()) {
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
}
