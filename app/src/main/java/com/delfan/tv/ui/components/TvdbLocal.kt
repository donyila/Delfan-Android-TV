package com.delfan.tv.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import com.delfan.tv.common.AppLocale
import com.delfan.tv.data.tvdb.TvdbRepository
import com.delfan.tv.domain.model.MediaItem

/**
 * Provided once by DelfanApp so every poster card, related row and catalogue
 * grid can enrich its own item automatically without changing screen APIs.
 */
val LocalTvdbRepository = staticCompositionLocalOf<TvdbRepository?> { null }

/**
 * Progressively enriches a Delfan item from TVDB. The UI receives the original
 * item immediately, then recomposes when TVDB artwork/metadata is ready.
 */
@Composable
fun rememberEnrichedItem(item: MediaItem?): MediaItem? {
    val tvdb = LocalTvdbRepository.current
    val language = AppLocale.current
    val state = produceState<MediaItem?>(
        initialValue = item,
        item?.id,
        item?.title,
        tvdb,
        language,
    ) {
        value = item
        if (item != null && tvdb != null && !item.isSample) {
            value = runCatching { tvdb.enrich(item, language = language) }.getOrDefault(item)
        }
    }
    return if (item == null) null else state.value
}
