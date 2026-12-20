package com.delfan.tv.ui.screens

import com.delfan.tv.common.ImageCategory
import com.delfan.tv.common.imageCategory

import com.delfan.tv.common.tr
import com.delfan.tv.common.trf
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.delfan.tv.AppContainer
import com.delfan.tv.common.AppLocale
import com.delfan.tv.common.OverviewSelection
import com.delfan.tv.common.formatImdb
import com.delfan.tv.common.formatMinutes
import com.delfan.tv.common.isPlayableTrailerUrl
import com.delfan.tv.common.toLocalizedDigits
import com.delfan.tv.domain.model.Collection
import com.delfan.tv.domain.model.HomeContent
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.displayTitle
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.model.WatchProgress
import com.delfan.tv.data.tvdb.TvdbPriority
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.UiLanguage
import com.delfan.tv.ui.components.BackdropArt
import com.delfan.tv.ui.components.LocalShowEnglishTitles
import com.delfan.tv.ui.components.LocalTvdbRepository
import com.delfan.tv.ui.components.ContinueWatchingCard
import com.delfan.tv.ui.components.ErrorPane
import com.delfan.tv.ui.components.LoadingPane
import com.delfan.tv.ui.components.RemoteUiState
import com.delfan.tv.ui.components.SectionRow
import com.delfan.tv.ui.components.TvChip
import com.delfan.tv.ui.components.TvButton
import com.delfan.tv.ui.components.TvButtonStyle
import com.delfan.tv.ui.components.loadState
import com.delfan.tv.ui.LocalScreenRoute
import com.delfan.tv.ui.LocalSidebarFocusCoordinator
import com.delfan.tv.ui.theme.DelfanPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
private val MinimalBringIntoViewSpec = object : BringIntoViewSpec {}

/** Hero title font size (48.sp -> 40.sp, about 17% smaller). */
internal val HeroTitleFontSize = 40.sp

@Composable
fun HomeScreen(
    container: AppContainer,
    onOpenItem: (MediaItem) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenCollection: (Collection) -> Unit,
    onOpenMovies: () -> Unit = {},
    onOpenSeries: () -> Unit = {},
    onPlay: (mediaId: String, episodeId: String?, qualityId: String?) -> Unit,
    onPlayTrailer: (mediaId: String, trailerUrl: String) -> Unit = { _, _ -> },
) {
    val mode by container.settings.dataMode.collectAsStateWithLifecycle()
    val uiLanguage by container.settings.uiLanguage.collectAsStateWithLifecycle()
    var reload by remember { mutableStateOf(0) }
    val state = loadState("home-$mode", mode, reload) {
        container.catalogFor(mode).home()
    }
    when (state) {
        is RemoteUiState.Loading -> LoadingPane(mode)
        is RemoteUiState.Error -> ErrorPane(state.message, mode, container.settings, onRetry = { reload++ })
        is RemoteUiState.Success -> HomeContentPane(
            home = state.data,
            progress = container.settings.watchProgress.collectAsStateWithLifecycle().value,
            mode = mode,
            initialFocusKey = container.homeFocusKey,
            language = uiLanguage,
            onFocusKeyChange = { container.homeFocusKey = it },
            enrichHero = { hero ->
                val repo = container.catalogFor(mode)
                val detailed = runCatching { repo.item(hero.id) }.getOrNull() ?: hero
                runCatching {
                    container.tvdb.enrich(
                        detailed,
                        includeEpisodes = false,
                        priority = TvdbPriority.HIGH,
                        language = uiLanguage,
                    )
                }.getOrDefault(detailed)
            },
            resolveContinueItem = { id ->
                runCatching { container.catalogFor(mode).item(id) }.getOrNull()
            },
            onOpenItem = onOpenItem,
            onOpenMovies = onOpenMovies,
            onOpenSeries = onOpenSeries,
            onPlay = onPlay,
            onPlayTrailer = onPlayTrailer,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeContentPane(
    home: HomeContent,
    progress: List<WatchProgress>,
    mode: DataMode,
    initialFocusKey: String? = null,
    language: UiLanguage = AppLocale.current,
    onFocusKeyChange: (String) -> Unit = {},
    enrichHero: suspend (MediaItem) -> MediaItem = { it },
    resolveContinueItem: suspend (String) -> MediaItem? = { null },
    onOpenItem: (MediaItem) -> Unit = {},
    onOpenMovies: () -> Unit = {},
    onOpenSeries: () -> Unit = {},
    onPlay: (mediaId: String, episodeId: String?, qualityId: String?) -> Unit = { _, _, _ -> },
    onPlayTrailer: (mediaId: String, trailerUrl: String) -> Unit = { _, _ -> },
) {
    val baseHeroes = remember(home) { home.hero.take(3) }
    val enrichedHeroes by produceState<List<MediaItem>>(
        initialValue = baseHeroes,
        key1 = baseHeroes.map { it.id },
        key2 = mode,
        key3 = language,
    ) {
        value = baseHeroes
        if (baseHeroes.isNotEmpty()) {
            value = baseHeroes.map { hero -> enrichHero(hero) }
        }
    }
    val heroItems = if (enrichedHeroes.isNotEmpty()) enrichedHeroes else baseHeroes
    val configuration = LocalConfiguration.current
    val heroHeight = (configuration.screenHeightDp * 0.58f).coerceIn(300f, 720f).dp
    val continueWidth = (configuration.screenWidthDp * 0.23f).coerceIn(200f, 420f).dp

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusRequests = remember { mutableMapOf<String, FocusRequester>() }
    val heroFocus = remember { FocusRequester() }
    val itemsById = remember(home) {
        (home.hero + home.rows.flatMap { it.items }).associateBy { it.id }
    }

    val sidebarCoordinator = LocalSidebarFocusCoordinator.current
    val screenRoute = LocalScreenRoute.current
    val sidebarPending = sidebarCoordinator != null && sidebarCoordinator.pending &&
        (screenRoute == null || sidebarCoordinator.targetRoute == screenRoute)
    val sidebarGeneration = sidebarCoordinator?.generation ?: 0
    val sidebarEntryPending = remember {
        sidebarCoordinator != null && sidebarCoordinator.pending &&
            (screenRoute == null || sidebarCoordinator.targetRoute == screenRoute)
    }

    // Restore the previously focused poster (or hero) after returning from details.
    LaunchedEffect(Unit) {
        if (sidebarEntryPending) return@LaunchedEffect
        delay(300)
        val requester = if (!initialFocusKey.isNullOrBlank()) focusRequests[initialFocusKey] else null
        runCatching { (requester ?: heroFocus).requestFocus() }
    }
    // Move focus from the sidebar to the first Hero control after sidebar navigation.
    LaunchedEffect(sidebarPending, sidebarGeneration, heroItems.isNotEmpty()) {
        val coordinator = sidebarCoordinator ?: return@LaunchedEffect
        if (!sidebarPending) return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        repeat(8) {
            if (!coordinator.pending || coordinator.generation != sidebarGeneration) return@LaunchedEffect
            val requester = if (heroItems.isNotEmpty()) heroFocus else focusRequests.values.firstOrNull()
            if (requester != null && runCatching { requester.requestFocus() }.isSuccess) {
                coordinator.complete(sidebarGeneration)
                return@LaunchedEffect
            }
            delay(40)
        }
    }
    DisposableEffect(heroItems.map { it.id }) {
        focusRequests["hero"] = heroFocus
        onDispose { if (focusRequests["hero"] === heroFocus) focusRequests.remove("hero") }
    }

    CompositionLocalProvider(
        LocalBringIntoViewSpec provides MinimalBringIntoViewSpec,
        LocalLayoutDirection provides LayoutDirection.Ltr,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(DelfanPalette.Background)
                .testTag("home-list")
                .padding(bottom = ScreenBottomSpacing),
        ) {
            if (heroItems.isNotEmpty()) {
                item(key = "hero") {
                    HeroCarousel(
                        heroes = heroItems,
                        mode = mode,
                        progress = progress,
                        heroHeight = heroHeight,
                        onHeroFocused = {
                            // Focus bring-into-view aligns the focused button to the top edge,
                            // which hides the upper Hero artwork. Always return to the top of
                            // Home when focus enters Hero so the complete Hero stays visible.
                            onFocusKeyChange("hero")
                            scope.launch { listState.scrollToItem(0) }
                        },
                        onPlayFocused = { onFocusKeyChange("hero") },
                        onOpenItem = onOpenItem,
                        onPlay = onPlay,
                        onPlayTrailer = onPlayTrailer,
                        focusRequests = focusRequests,
                        heroFocus = heroFocus,
                    )
                }
            }

            if (progress.isNotEmpty()) {
                item(key = "continue") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 56.dp, end = 56.dp, top = 14.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = tr("ادامه تماشا"),
                                style = MaterialTheme.typography.titleLarge,
                                color = DelfanPalette.TextPrimary,
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 56.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(progress, key = { it.mediaId + (it.episodeId ?: "") }) { p ->
                                val key = "continue:${p.mediaId}:${p.episodeId.orEmpty()}"
                                val requester = remember(key) { FocusRequester() }
                                DisposableEffect(key, requester) {
                                    focusRequests[key] = requester
                                    onDispose {
                                        if (focusRequests[key] === requester) focusRequests.remove(key)
                                    }
                                }
                                ContinueWatchingCard(
                                    progress = p,
                                    item = itemsById[p.mediaId],
                                    onClick = { onPlay(p.mediaId, p.episodeId, null) },
                                    widthDp = continueWidth,
                                    focusRequester = requester,
                                    onFocus = { onFocusKeyChange(key) },
                                    resolveItem = resolveContinueItem,
                                )
                            }
                        }
                    }
                }
            }

            items(home.rows, key = { it.id }) { row ->
                val seeAll: (() -> Unit)? = when (row.id) {
                    "new-movies", "all", "iran", "international", "nostalgia" -> onOpenMovies
                    "new-series", "updated-series" -> onOpenSeries
                    else -> null
                }
                SectionRow(
                    title = tr(row.title),
                    items = row.items,
                    onItemClick = onOpenItem,
                    modifier = Modifier.testTag("home-row-${row.id}"),
                    onSeeAll = seeAll,
                    startPadding = 56,
                    showTitle = false,
                    focusKeyPrefix = "row:${row.id}",
                    focusRequests = focusRequests,
                    onItemFocused = { onFocusKeyChange(it) },
                )
            }

            if (home.rows.isEmpty() && heroItems.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = tr("سرور دلفان در حال حاضر موردی برای نمایش در صفحه اصلی برنگرداند."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = DelfanPalette.TextSecondary,
                        modifier = Modifier.padding(horizontal = 56.dp, vertical = 24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroCarousel(
    heroes: List<MediaItem>,
    mode: DataMode,
    progress: List<WatchProgress>,
    heroHeight: androidx.compose.ui.unit.Dp,
    onHeroFocused: () -> Unit,
    onPlayFocused: () -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onPlay: (mediaId: String, episodeId: String?, qualityId: String?) -> Unit,
    onPlayTrailer: (mediaId: String, trailerUrl: String) -> Unit,
    focusRequests: MutableMap<String, FocusRequester>,
    heroFocus: FocusRequester,
) {
    val pagerState = rememberPagerState(pageCount = { heroes.size })
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home-hero")
            .onFocusChanged { state -> if (state.hasFocus) onHeroFocused() },
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight),
        ) { page ->
            val item = heroes[page]
            val itemProgress = progress.firstOrNull { it.mediaId == item.id }
            HeroBanner(
                item = item,
                mode = mode,
                progress = itemProgress,
                heroHeight = heroHeight,
                playFocus = if (page == 0) heroFocus else remember { FocusRequester() },
                onPlayFocused = onPlayFocused,
                onPlay = {
                    val episodeId = if (item.type == MediaType.SERIES) {
                        itemProgress?.episodeId ?: item.seasons.firstOrNull()?.episodes?.firstOrNull()?.id
                    } else {
                        itemProgress?.episodeId
                    }
                    onPlay(item.id, episodeId, null)
                },
                onDetails = { onOpenItem(item) },
                onPlayTrailer = { url -> onPlayTrailer(item.id, url) },
            )
        }
        // Focusable selector chips so D-pad can move between the three titles.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 56.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            heroes.forEachIndexed { index, item ->
                val selected = pagerState.currentPage == index
                TvChip(
                    text = item.displayTitle(LocalShowEnglishTitles.current).take(28),
                    selected = selected,
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage(index) }
                    },
                )
            }
        }
    }
}

@Composable
private fun HeroBanner(
    item: MediaItem,
    mode: DataMode,
    progress: WatchProgress?,
    heroHeight: androidx.compose.ui.unit.Dp,
    playFocus: FocusRequester,
    onPlayFocused: () -> Unit,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
    onPlayTrailer: (String) -> Unit,
) {
    val context = LocalContext.current
    val tvdb = LocalTvdbRepository.current
    val overview = OverviewSelection.forLanguage(item, AppLocale.current)
    val logoUrl = item.logoUrl?.takeIf { it.startsWith("http") }
    val logoRequest = remember(context, logoUrl) {
        ImageRequest.Builder(context).data(logoUrl).imageCategory(ImageCategory.LOGO).crossfade(true).build()
    }
    val logoHeight = (heroHeight.value * 0.18f).coerceIn(52f, 110f).dp
    val trailerUrl = item.trailerUrl?.takeIf { isPlayableTrailerUrl(it) }
    val year = item.year.takeIf { it > 0 }?.toString()?.toLocalizedDigits()
    val rating = item.tvdbContentRating?.takeIf { it.isNotBlank() }
    val runtime = if (item.type == MediaType.MOVIE) {
        (item.durationMinutes ?: item.tvdbRuntimeMinutes)?.takeIf { it > 0 }
    } else null
    val seasonCount = if (item.type == MediaType.SERIES) {
        item.tvdbSeasonCount ?: item.seasons.size.takeIf { it > 0 }
    } else null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight)
            .background(Color.Black),
    ) {
        BackdropArt(
            item = item,
            modifier = Modifier.fillMaxSize(),
        )
        // Dark gradient on the left for text readability, plus a bottom fade.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.96f),
                            0.34f to Color.Black.copy(alpha = 0.80f),
                            0.62f to Color.Black.copy(alpha = 0.28f),
                            1.0f to Color.Transparent,
                        )
                    )
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.25f),
                            0.58f to Color.Transparent,
                            0.86f to DelfanPalette.Background.copy(alpha = 0.72f),
                            1.0f to DelfanPalette.Background,
                        )
                    )
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 64.dp, end = 64.dp, top = 18.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (item.type == MediaType.SERIES) tr("سریال") else tr("فیلم"),
                    style = MaterialTheme.typography.labelLarge,
                    color = DelfanPalette.Accent,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = tr("دلفان"),
                    style = MaterialTheme.typography.labelLarge,
                    color = DelfanPalette.TextSecondary,
                )
                if (mode == DataMode.SAMPLE || item.isSample) {
                    MetaTag(tr("داده نمونه"))
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .height(logoHeight)
                    .widthIn(max = 460.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (logoUrl != null) {
                    SubcomposeAsyncImage(
                        model = logoRequest,
                        contentDescription = item.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(logoHeight).widthIn(max = 460.dp),
                        onSuccess = { tvdb?.recordImageLoad(true) },
                        onError = { error -> tvdb?.recordImageLoad(false, error.result.throwable) },
                        loading = {
                            Text(
                                text = item.displayTitle(LocalShowEnglishTitles.current),
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = HeroTitleFontSize),
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        error = {
                            Text(
                                text = item.displayTitle(LocalShowEnglishTitles.current),
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = HeroTitleFontSize),
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        success = { SubcomposeAsyncImageContent() },
                    )
                } else {
                    Text(
                        text = item.displayTitle(LocalShowEnglishTitles.current),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = HeroTitleFontSize),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (year != null) {
                    Text(
                        text = year,
                        style = MaterialTheme.typography.labelLarge,
                        color = DelfanPalette.TextSecondary,
                    )
                }
                if (rating != null) {
                    MetaTag(if (rating.all { it.isDigit() }) "${rating.toLocalizedDigits()}+" else rating)
                }
                runtime?.let {
                    Text(
                        text = formatMinutes(it),
                        style = MaterialTheme.typography.labelLarge,
                        color = DelfanPalette.TextSecondary,
                    )
                }
                seasonCount?.takeIf { it > 0 }?.let {
                    Text(
                        text = trf("{0} فصل", it.toLocalizedDigits()),
                        style = MaterialTheme.typography.labelLarge,
                        color = DelfanPalette.TextSecondary,
                    )
                }
                item.imdb?.takeIf { it > 0 }?.let {
                    ImdbBadge(it)
                }
                item.status?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelLarge,
                        color = DelfanPalette.Good,
                    )
                }
            }
            if (overview.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = overview,
                    style = MaterialTheme.typography.bodyLarge,
                    color = DelfanPalette.TextPrimary.copy(alpha = 0.9f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 620.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TvButton(
                    text = if (progress != null) tr("ادامه پخش") else tr("پخش"),
                    onClick = onPlay,
                    style = TvButtonStyle.Primary,
                    icon = Icons.Filled.PlayArrow,
                    focusRequester = playFocus,
                    onFocus = onPlayFocused,
                )
                TvButton(
                    text = tr("جزئیات بیشتر"),
                    onClick = onDetails,
                    style = TvButtonStyle.Secondary,
                    icon = Icons.Filled.Info,
                )
                if (trailerUrl != null) {
                    TvButton(
                        text = tr("تماشای تیزر"),
                        onClick = { onPlayTrailer(trailerUrl) },
                        style = TvButtonStyle.Ghost,
                        icon = Icons.Filled.PlayArrow,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaTag(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = DelfanPalette.TextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun ImdbBadge(rating: Double) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(DelfanPalette.Gold)
                .padding(horizontal = 5.dp, vertical = 2.dp),
        ) {
            Text(
                text = "IMDb",
                style = MaterialTheme.typography.labelMedium,
                color = Color.Black,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
        }
        Text(
            text = formatImdb(rating),
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
    }
}
