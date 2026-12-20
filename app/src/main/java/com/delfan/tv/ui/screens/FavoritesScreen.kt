package com.delfan.tv.ui.screens

import com.delfan.tv.common.tr
import com.delfan.tv.common.trf
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.AppContainer
import com.delfan.tv.common.toLocalizedDigits
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.repository.AuthState
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.ui.components.ErrorPane
import com.delfan.tv.ui.components.LoadingPane
import com.delfan.tv.ui.components.PosterCard
import com.delfan.tv.ui.components.RemoteUiState
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.TvButton
import com.delfan.tv.ui.components.TvButtonStyle
import com.delfan.tv.ui.components.loadState
import com.delfan.tv.ui.SidebarNavigationFocusTarget
import com.delfan.tv.ui.theme.DelfanPalette
import kotlinx.coroutines.launch

@Composable
fun FavoritesScreen(
    container: AppContainer,
    onOpenItem: (MediaItem) -> Unit,
) {
    val settings = container.settings
    val mode by settings.dataMode.collectAsStateWithLifecycle()
    val authState by container.auth.state.collectAsStateWithLifecycle()
    val localFavorites by settings.favorites.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var remoteReload by remember { mutableStateOf(0) }
    val loggedIn = mode == DataMode.REMOTE && authState is AuthState.Authenticated

    val remoteFavoritesState = loadState(
        key = "favorites-remote-$mode-${(authState as? AuthState.Authenticated)?.userName}-$remoteReload",
        mode = mode,
        reload = remoteReload,
    ) {
        if (loggedIn) container.catalogFor(DataMode.REMOTE).favoriteItems() else emptyList()
    }
    val localFavoriteIds = localFavorites.toList()
    val localFavoritesState = loadState(
        key = "favorites-local-$mode-$localFavoriteIds-$loggedIn",
        mode = mode,
        reload = 0,
    ) {
        if (loggedIn) {
            emptyList()
        } else {
            val repo = container.catalogFor(mode)
            localFavoriteIds.mapNotNull { id -> runCatching { repo.item(id) }.getOrNull() }
        }
    }
    val favoriteItems: List<MediaItem> = when {
        loggedIn -> (remoteFavoritesState as? RemoteUiState.Success)?.data.orEmpty()
        else -> (localFavoritesState as? RemoteUiState.Success)?.data.orEmpty()
    }
    val favoriteState = if (loggedIn) remoteFavoritesState else localFavoritesState
    val firstItemFocus = remember { FocusRequester() }
    val refreshButtonFocus = remember { FocusRequester() }
    val favoriteFocusSettled = when {
        loggedIn -> remoteFavoritesState !is RemoteUiState.Loading
        else -> localFavoritesState !is RemoteUiState.Loading
    }
    val favoriteFirstRequester = when {
        favoriteItems.isNotEmpty() -> firstItemFocus
        loggedIn && favoriteFocusSettled -> refreshButtonFocus
        else -> null
    }
    SidebarNavigationFocusTarget(ready = favoriteFirstRequester != null, requester = favoriteFirstRequester)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background)
            .padding(start = 40.dp, end = 40.dp, top = 20.dp),
    ) {
        ScreenHeading(
            title = tr("علاقه‌مندی‌ها"),
            subtitle = trf("{0} عنوان", favoriteItems.size.toLocalizedDigits()),
        )

        when (favoriteState) {
            is RemoteUiState.Loading -> {
                if (favoriteItems.isEmpty()) LoadingPane(mode)
            }
            is RemoteUiState.Error -> {
                if (favoriteItems.isEmpty()) {
                    ErrorPane(favoriteState.message, mode, settings, onRetry = { remoteReload++ })
                }
            }
            else -> Unit
        }

        if (favoriteItems.isEmpty() && favoriteState !is RemoteUiState.Loading && favoriteState !is RemoteUiState.Error) {
            Text(
                text = if (loggedIn) {
                    tr("فهرست علاقه‌مندی‌های سرور خالی است یا هنوز دریافت نشده است.")
                } else {
                    tr("هنوز عنوانی به علاقه‌مندی‌ها اضافه نکرده‌اید.")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextSecondary,
                modifier = Modifier.padding(top = 12.dp, bottom = ScreenBottomSpacing),
            )
        } else if (favoriteItems.isNotEmpty()) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 88.dp),
                modifier = Modifier.fillMaxSize().testTag("favorites-grid").padding(bottom = ScreenBottomSpacing),
                contentPadding = PaddingValues(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(favoriteItems, key = { _, item -> item.id }) { index, item ->
                    Column(
                        modifier = Modifier.fillMaxWidth().testTag("favorite-item-${item.id}"),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PosterCard(
                            item = item,
                            onClick = { onOpenItem(item) },
                            width = null,
                            focusRequester = if (index == 0) firstItemFocus else null,
                        )
                        TvButton(
                            text = tr("حذف از علاقه‌مندی‌ها"),
                            onClick = {
                                if (loggedIn) {
                                    scope.launch {
                                        container.catalogFor(DataMode.REMOTE).setFavorite(item.id, false)
                                        remoteReload++
                                    }
                                } else {
                                    settings.toggleFavorite(item.id)
                                }
                            },
                            style = TvButtonStyle.Ghost,
                        )
                    }
                }
            }
        }

        if (!loggedIn && favoriteItems.isNotEmpty()) {
            TvButton(
                text = tr("پاک کردن علاقه‌مندی‌ها"),
                onClick = {
                    settings.clearFavorites()
                },
                style = TvButtonStyle.Ghost,
                modifier = Modifier.padding(top = 12.dp, bottom = ScreenBottomSpacing),
            )
        }
        if (loggedIn) {
            TvButton(
                text = tr("به‌روزرسانی فهرست"),
                onClick = { remoteReload++ },
                style = TvButtonStyle.Ghost,
                focusRequester = refreshButtonFocus,
                modifier = Modifier.padding(top = 12.dp, bottom = ScreenBottomSpacing),
            )
        }
    }
}
