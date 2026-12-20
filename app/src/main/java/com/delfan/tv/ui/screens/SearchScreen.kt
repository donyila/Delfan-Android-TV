package com.delfan.tv.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.AppContainer
import com.delfan.tv.common.toLocalizedDigits
import com.delfan.tv.common.tr
import com.delfan.tv.common.trf
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.ui.components.KeyboardLanguage
import com.delfan.tv.ui.components.OnScreenKeyboard
import com.delfan.tv.ui.components.PosterCard
import com.delfan.tv.ui.components.QueryDisplay
import com.delfan.tv.ui.components.RemoteUiState
import com.delfan.tv.ui.components.TvChip
import com.delfan.tv.ui.components.loadState
import com.delfan.tv.ui.SidebarNavigationFocusTarget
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
    var keyboardLanguage by rememberSaveable { mutableStateOf(KeyboardLanguage.PERSIAN) }
    var keyboardVisible by rememberSaveable { mutableStateOf(true) }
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
    val queryFocus = remember { FocusRequester() }
    val compact = LocalConfiguration.current.screenHeightDp < 650

    // After sidebar navigation, move focus to the search input/keyboard control.
    SidebarNavigationFocusTarget(
        ready = true,
        requester = if (keyboardVisible) firstKeyFocus else queryFocus,
    )
    // Focus the first key only when the keyboard is shown, and after a layout switch.
    LaunchedEffect(keyboardLanguage, keyboardVisible) {
        if (keyboardVisible) {
            delay(120)
            runCatching { firstKeyFocus.requestFocus() }
        }
    }
    // When Back hides the keyboard, keep focus on the now-visible search input.
    LaunchedEffect(keyboardVisible) {
        if (!keyboardVisible) {
            delay(60)
            runCatching { queryFocus.requestFocus() }
        }
    }

    // Back hides the keyboard first. It never clears the query or the results.
    BackHandler(enabled = keyboardVisible) {
        keyboardVisible = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background)
            .padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = ScreenBottomSpacing)
            .testTag("search-screen"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = tr("جستجو"),
                style = MaterialTheme.typography.headlineMedium,
                color = DelfanPalette.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = tr("زبان کیبورد"),
                style = MaterialTheme.typography.labelMedium,
                color = DelfanPalette.TextMuted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TvChip(
                    text = "FA",
                    selected = keyboardLanguage == KeyboardLanguage.PERSIAN,
                    onClick = { keyboardLanguage = KeyboardLanguage.PERSIAN },
                )
                TvChip(
                    text = "EN",
                    selected = keyboardLanguage == KeyboardLanguage.ENGLISH,
                    onClick = { keyboardLanguage = KeyboardLanguage.ENGLISH },
                )
            }
        }

        // Upper section: search results stay visible above the keyboard.
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("search-results"),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (query.isBlank()) tr("نتایج") else tr("نتایج جستجو"),
                    style = MaterialTheme.typography.titleMedium,
                    color = DelfanPalette.TextPrimary,
                )
                Text(
                    text = when {
                        query.isBlank() -> tr("حرف‌ها را با کنترل از راه دور انتخاب کنید")
                        state is RemoteUiState.Loading -> tr("در حال جستجو…")
                        state is RemoteUiState.Error -> tr("جستجو ناموفق بود")
                        results.isEmpty() -> tr("موردی یافت نشد")
                        else -> trf("{0} نتیجه", results.size.toLocalizedDigits()) +
                            if (mode == DataMode.REMOTE) tr(" از سرور دلفان") else tr(" نمونه")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = DelfanPalette.TextSecondary,
                )
            }
            when {
                state is RemoteUiState.Error -> {
                    Text(
                        text = tr((state as RemoteUiState.Error).message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = DelfanPalette.Warning,
                    )
                }
                results.isNotEmpty() -> {
                    CompositionLocalProvider(LocalBringIntoViewSpec provides MinimalBringIntoViewSpec) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = if (compact) 56.dp else 84.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("search-results-grid"),
                            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
                            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 12.dp),
                            contentPadding = PaddingValues(bottom = 4.dp, top = 2.dp),
                        ) {
                            items(results, key = { it.id }) { item ->
                                PosterCard(
                                    item = item,
                                    width = null,
                                    compact = compact,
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
                        text = trf("برای «{0}» نتیجه‌ای پیدا نشد. املای عبارت را بررسی کنید.", query),
                        style = MaterialTheme.typography.bodyMedium,
                        color = DelfanPalette.TextSecondary,
                    )
                }
                else -> {
                    if (history.isNotEmpty() && query.isEmpty()) {
                        Text(
                            text = tr("جستجوهای اخیر"),
                            style = MaterialTheme.typography.labelMedium,
                            color = DelfanPalette.TextMuted,
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                        ) {
                            items(history, key = { it }) { q ->
                                TvChip(text = q, onClick = { query = q })
                            }
                        }
                    }
                    if (query.isBlank()) {
                        Text(
                            text = tr("نام فیلم، سریال، ژانر یا بازیگر را وارد کنید."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = DelfanPalette.TextSecondary,
                        )
                    }
                }
            }
        }

        // Bottom section: search input and on-screen keyboard.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search-keyboard"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            QueryDisplay(
                query = query,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search-input"),
                onClick = { keyboardVisible = true },
                active = keyboardVisible,
                focusRequester = queryFocus,
            )
            if (keyboardVisible) {
                OnScreenKeyboard(
                    onKey = { query += it },
                    onBackspace = { query = query.dropLast(1) },
                    onClear = { query = "" },
                    onDone = { keyboardVisible = false },
                    firstFocus = firstKeyFocus,
                    language = keyboardLanguage,
                    dense = compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
