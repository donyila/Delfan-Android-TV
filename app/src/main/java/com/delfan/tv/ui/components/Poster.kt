package com.delfan.tv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.delfan.tv.common.toPersianDigits
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.WatchProgress
import com.delfan.tv.ui.theme.DelfanPalette

/** Gradient pairs used to paint offline poster art for sample items. */
private val PosterPalettes = listOf(
    listOf(Color(0xFF0B3D6E), Color(0xFF1E88E5)),
    listOf(Color(0xFF3A1C71), Color(0xFFD76D77)),
    listOf(Color(0xFF0F2027), Color(0xFF2C5364)),
    listOf(Color(0xFF1A2980), Color(0xFF26D0CE)),
    listOf(Color(0xFF4A1C40), Color(0xFFB06AB3)),
    listOf(Color(0xFF232526), Color(0xFF6B4F4F)),
    listOf(Color(0xFF134E5E), Color(0xFF71B280)),
    listOf(Color(0xFF3E5151), Color(0xFFDECBA4)),
    listOf(Color(0xFF0F3443), Color(0xFF34E89E)),
    listOf(Color(0xFF41295A), Color(0xFF2F0743)),
    listOf(Color(0xFF16222A), Color(0xFF3A6073)),
    listOf(Color(0xFF5F2C82), Color(0xFF49A09D)),
)

private fun List<List<Color>>.colorFor(index: Int): List<Color> = this[index.mod(size)]

/**
 * Vertical poster artwork. When a remote poster is missing or fails to load,
 * the gradient remains visible as a deliberate placeholder (never a broken icon).
 */
@Composable
fun PosterArt(
    item: MediaItem?,
    modifier: Modifier = Modifier,
    title: String? = null,
    aspectRatio: Float = 2f / 3f,
    showInitial: Boolean = true,
    imageUrl: String? = null,
) {
    val context = LocalContext.current
    val colors = PosterPalettes.colorFor(item?.accentIndex ?: 0)
    val displayTitle = title ?: item?.title.orEmpty()
    val remoteImage = imageUrl ?: item?.posterUrl ?: item?.artworkUrl
    Box(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(colors)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.minDimension * 0.42f,
                center = Offset(size.width * 0.15f, size.height * 0.2f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.minDimension * 0.6f,
                center = Offset(size.width * 0.9f, size.height * 0.85f),
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                    startY = size.height * 0.45f,
                    endY = size.height,
                ),
                topLeft = Offset(0f, 0f),
                size = Size(size.width, size.height),
            )
        }
        if (!remoteImage.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(remoteImage)
                    .crossfade(true)
                    .build(),
                contentDescription = displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (showInitial && displayTitle.isNotBlank()) {
            Text(
                text = displayTitle.trim().take(1),
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.28f),
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

/**
 * Full-bleed backdrop used by Hero and Title Details. Fallback order:
 * TVDB backdrop, Delfan artwork, Delfan poster, then a dark gradient.
 */
@Composable
fun BackdropArt(
    item: MediaItem?,
    modifier: Modifier = Modifier,
    title: String? = null,
    imageUrl: String? = null,
) {
    val context = LocalContext.current
    val displayTitle = title ?: item?.title.orEmpty()
    val model = imageUrl ?: item?.backdropUrl ?: item?.artworkUrl ?: item?.posterUrl
    val colors = PosterPalettes.colorFor((item?.accentIndex ?: 0) + 2)
    Box(
        modifier = modifier.background(Brush.linearGradient(colors.map { it.copy(alpha = 0.55f) })),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 0.7f, size.height * 0.35f),
            )
        }
        if (!model.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(model)
                    .crossfade(true)
                    .build(),
                contentDescription = displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Vertical poster card for movies/series rows and grids. */
@Composable
fun PosterCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Int? = 148,
    showTitle: Boolean = true,
    widthDp: Dp? = null,
    focusRequester: FocusRequester? = null,
    onFocus: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(10.dp)
    val sizeModifier = when {
        widthDp != null -> Modifier.width(widthDp)
        width != null -> Modifier.width(width.dp)
        else -> Modifier.fillMaxWidth()
    }
    Column(modifier = modifier.then(sizeModifier)) {
        TvFocusable(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            focusedScale = 1.08f,
            background = Color.Transparent,
            focusedBackground = Color.Transparent,
            unfocusedBorder = Color.Transparent,
            focusedBorder = Color.White,
            borderWidth = 3,
            focusRequester = focusRequester,
            onFocus = onFocus,
        ) {
            PosterArt(
                item = item,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f),
            )
        }
        if (showTitle) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelLarge,
                color = DelfanPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
            )
            Text(
                text = item.year.takeIf { it > 0 }?.toString()?.toPersianDigits().orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = DelfanPalette.TextMuted,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

/** Landscape card used for "continue watching" entries. */
@Composable
fun ContinueWatchingCard(
    progress: WatchProgress,
    item: MediaItem?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    widthDp: Dp? = null,
    focusRequester: FocusRequester? = null,
    onFocus: (() -> Unit)? = null,
) {
    TvFocusable(
        onClick = onClick,
        modifier = modifier.width(widthDp ?: 240.dp),
        shape = RoundedCornerShape(10.dp),
        focusedScale = 1.06f,
        background = DelfanPalette.Surface,
        focusedBackground = DelfanPalette.SurfaceFocused,
        unfocusedBorder = DelfanPalette.Divider,
        focusedBorder = Color.White,
        borderWidth = 3,
        focusRequester = focusRequester,
        onFocus = onFocus,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box {
                PosterArt(
                    item = item,
                    title = progress.title,
                    aspectRatio = 16f / 9f,
                    modifier = Modifier.fillMaxWidth(),
                    imageUrl = item?.artworkUrl ?: item?.posterUrl,
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(5.dp)
                        .background(Color.White.copy(alpha = 0.28f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.fraction.coerceAtLeast(0.04f))
                            .fillMaxHeight()
                            .background(DelfanPalette.Accent),
                    )
                }
            }
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = progress.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = DelfanPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = progress.subtitle
                    ?: progress.episodeNumber?.let { "قسمت ${it.toPersianDigits()}" }
                    ?: "${(progress.fraction * 100).toInt().toPersianDigits()}٪ تماشا شده"
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelMedium,
                    color = DelfanPalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Non-focusable cast member display (there is no cast-detail screen to open). */
@Composable
fun CastCard(name: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.width(116.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF3A3A3A), Color(0xFF6A6A6A)))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = name.trim().take(1),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
            )
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            color = DelfanPalette.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
