package com.delfan.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.request.CachePolicy
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.delfan.tv.AppContainer
import com.delfan.tv.common.ArtworkSelection
import com.delfan.tv.common.ImageCategory
import com.delfan.tv.common.ImageDiagnostics
import com.delfan.tv.common.imageCategory
import com.delfan.tv.data.tvdb.TvdbPriority
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.ui.theme.DelfanPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ImageTestRow(
    val label: String,
    val category: ImageCategory,
    val status: String,
    val stage: String,
    val host: String,
    val elapsedMs: Long,
    val dimensions: String,
    val detail: String,
)

/**
 * Development-only image diagnostics. It forces real network requests and
 * decodes representative Delfan/TVDB images while showing sanitized results.
 */
@Composable
fun ImageDiagnosticsCard(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var rows by remember { mutableStateOf<List<ImageTestRow>>(emptyList()) }
    var note by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DelfanPalette.Surface, RoundedCornerShape(14.dp))
            .border(1.dp, DelfanPalette.Divider, RoundedCornerShape(14.dp))
            .padding(18.dp)
            .testTag("image-diagnostics-card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = "Image diagnostics (debug)", style = MaterialTheme.typography.titleMedium, color = Color.White)
        Text(
            text = "Tests one Delfan poster, TVDB backdrop, TVDB logo and TVDB cast image through the shared Coil loader. Cache is bypassed.",
            style = MaterialTheme.typography.bodyMedium,
            color = DelfanPalette.TextSecondary,
        )
        TvButton(
            text = if (running) "Testing images..." else "Run image tests",
            onClick = {
                if (running) return@TvButton
                running = true
                rows = emptyList()
                note = null
                ImageDiagnostics.clear()
                scope.launch {
                    val targets = withContext(Dispatchers.IO) { resolveTargets(container) }
                    if (targets.isEmpty()) {
                        note = "No remote catalogue item or image URL was available."
                        running = false
                        return@launch
                    }
                    for (target in targets) {
                        val url = target.third
                        if (url.isNullOrBlank()) {
                            rows = rows + ImageTestRow(
                                label = target.first,
                                category = target.second,
                                status = "Not available",
                                stage = "-",
                                host = "-",
                                elapsedMs = 0L,
                                dimensions = "-",
                                detail = "-",
                            )
                            continue
                        }
                        val request = ImageRequest.Builder(context)
                            .data(url)
                            .imageCategory(target.second)
                            .memoryCachePolicy(CachePolicy.DISABLED)
                            .diskCachePolicy(CachePolicy.DISABLED)
                            .build()
                        val startedAt = System.nanoTime()
                        val result = withContext(Dispatchers.IO) {
                            runCatching { Coil.imageLoader(context).execute(request) }.getOrNull()
                        }
                        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
                        val diagnostic = ImageDiagnostics.last(target.second)
                        val success = result is SuccessResult
                        val drawable = (result as? SuccessResult)?.drawable
                        val width = drawable?.intrinsicWidth?.takeIf { it > 0 }
                        val height = drawable?.intrinsicHeight?.takeIf { it > 0 }
                        val dimensions = if (width != null && height != null) "${width}x$height" else "-"
                        val error = (result as? ErrorResult)?.throwable
                        val detail = when {
                            error != null -> "${error.javaClass.simpleName}: ${ImageDiagnostics.sanitizeMessage(error.message) ?: "-"}"
                            success -> "decoded"
                            else -> "no result"
                        }
                        rows = rows + ImageTestRow(
                            label = target.first,
                            category = target.second,
                            status = if (success) "Success" else "Failure",
                            stage = diagnostic?.stage?.name ?: if (success) "OK" else "UNKNOWN",
                            host = diagnostic?.host ?: ImageDiagnostics.hostOf(url),
                            elapsedMs = elapsedMs,
                            dimensions = dimensions,
                            detail = detail,
                        )
                    }
                    running = false
                }
            },
            modifier = Modifier.testTag("image-diagnostics-run"),
        )
        note?.let {
            Text(text = it, style = MaterialTheme.typography.bodyMedium, color = DelfanPalette.Warning)
        }
        rows.forEach { row ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("image-diagnostic-${row.category.name.lowercase()}"),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "${row.label}: ${row.status}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (row.status == "Success") Color(0xFF67D778) else DelfanPalette.Warning,
                )
                Text(
                    text = "category=${row.category.name} stage=${row.stage} size=${row.dimensions} host=${row.host} elapsedMs=${row.elapsedMs}",
                    style = MaterialTheme.typography.labelMedium,
                    color = DelfanPalette.TextSecondary,
                )
                Text(
                    text = row.detail,
                    style = MaterialTheme.typography.labelMedium,
                    color = DelfanPalette.TextMuted,
                )
            }
        }
    }
}

private suspend fun resolveTargets(
    container: AppContainer,
): List<Triple<String, ImageCategory, String?>> {
    val home = runCatching { container.catalogFor(DataMode.REMOTE).home() }.getOrNull()
    val candidates: List<MediaItem> = buildList {
        home?.hero?.let { addAll(it.take(2)) }
        home?.rows?.forEach { row -> addAll(row.items.take(2)) }
    }.distinctBy { it.id }.take(8)
    if (candidates.isEmpty()) return emptyList()

    var chosen = candidates.first()
    var enriched = runCatching {
        container.tvdb.enrich(
            chosen,
            includeEpisodes = false,
            priority = TvdbPriority.HIGH,
            language = container.settings.uiLanguage.value,
        )
    }.getOrDefault(chosen)
    for (candidate in candidates.drop(1)) {
        if (enriched.backdropUrl != null && enriched.logoUrl != null) break
        val next = runCatching {
            container.tvdb.enrich(
                candidate,
                includeEpisodes = false,
                priority = TvdbPriority.HIGH,
                language = container.settings.uiLanguage.value,
            )
        }.getOrDefault(candidate)
        if ((next.backdropUrl != null && enriched.backdropUrl == null) ||
            (next.logoUrl != null && enriched.logoUrl == null)
        ) {
            chosen = candidate
            enriched = next
        }
    }

    val delfanPoster = enriched.delfanPosterUrl ?: enriched.posterUrl
    val backdrop = enriched.backdropUrl ?: ArtworkSelection.backdrop(enriched).firstOrNull()
    val logo = enriched.logoUrl
    val cast = enriched.tvdbCast.firstOrNull { !it.imageUrl.isNullOrBlank() }?.imageUrl
    return listOf(
        Triple("Delfan poster", ImageCategory.POSTER, delfanPoster),
        Triple("TVDB backdrop", ImageCategory.BACKDROP, backdrop),
        Triple("TVDB logo", ImageCategory.LOGO, logo),
        Triple("TVDB cast", ImageCategory.CAST, cast),
        Triple("TVDB episode still", ImageCategory.EPISODE, chosen.seasons.firstOrNull()?.episodes?.firstOrNull()?.thumbnailUrl),
    )
}
