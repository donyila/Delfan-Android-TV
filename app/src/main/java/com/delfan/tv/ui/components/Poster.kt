package com.delfan.tv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.delfan.tv.common.formatImdb
import com.delfan.tv.common.toPersianDigits
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.model.MediaType
import com.delfan.tv.domain.model.label
import com.delfan.tv.ui.theme.DelfanPalette
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage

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

/**
 * Paints a stylised poster/backdrop for a catalogue item.
 * All bundled items are sample data with no remote artwork, so the artwork is
 * generated locally. This keeps every screen complete without internet.
 */
@Composable
fun PosterArt(
    item: MediaItem?,
    modifier: Modifier = Modifier,
    title: String? = null,
    aspectRatio: Float = 2f / 3f,
    showInitial: Boolean = true,
) {
    val colors = PosterPalettes[(item?.accentIndex ?: 0).mod(PosterPalettes.size)]
    val displayTitle = title ?: item?.title.orEmpty()
    val remoteImage = item?.posterUrl ?: item?.artworkUrl
    Box(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .clip(RoundedCornerShape(12.dp))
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
                model = remoteImage,
                contentDescription = displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (remoteImage.isNullOrBlank() && showInitial && displayTitle.isNotBlank()) {
            Text(
                text = displayTitle.trim().take(1),
                fontSize = 64.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.28f),
                modifier = Modifier.align(Alignment.Center),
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
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier.then(
            if (width != null) Modifier.width(width.dp) else Modifier.fillMaxWidth(),
        ),
    ) {
        TvFocusable(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            focusedScale = 1.08f,
            background = Color.Transparent,
            focusedBackground = DelfanPalette.SurfaceFocused,
            unfocusedBorder = Color.Transparent,
            focusedBorder = DelfanPalette.Accent,
        ) {
            Box(modifier = Modifier.padding(4.dp)) {
                PosterArt(
                    item = item,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f),
                )
                if (item.imdb != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = formatImdb(item.imdb),
                            style = MaterialTheme.typography.labelMedium,
                            color = DelfanPalette.Gold,
                        )
                    }
                }
                if (item.type == MediaType.SERIES) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(DelfanPalette.Blue.copy(alpha = 0.9f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "سریال",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
                    }
                }
            }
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
            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.year.toPersianDigits(),
                    style = MaterialTheme.typography.labelMedium,
                    color = DelfanPalette.TextSecondary,
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.labelMedium,
                    color = DelfanPalette.TextMuted,
                )
                Text(
                    text = item.type.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = DelfanPalette.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Landscape card used for "continue watching" entries. */
@Composable
fun ContinueWatchingCard(
    progress: com.delfan.tv.domain.model.WatchProgress,
    item: MediaItem?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvFocusable(
        onClick = onClick,
        modifier = modifier.width(230.dp),
        shape = RoundedCornerShape(12.dp),
        focusedScale = 1.06f,
        background = DelfanPalette.Surface,
        focusedBackground = DelfanPalette.SurfaceFocused,
        unfocusedBorder = DelfanPalette.Divider,
        focusedBorder = DelfanPalette.Accent,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
            Box {
                PosterArt(
                    item = item,
                    title = progress.title,
                    aspectRatio = 16f / 9f,
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.fraction.coerceAtLeast(0.04f))
                            .clip(RoundedCornerShape(50))
                            .background(DelfanPalette.Accent)
                            .padding(vertical = 2.dp),
                    ) {}
                }
            }
            Text(
                text = progress.title,
                style = MaterialTheme.typography.titleMedium,
                color = DelfanPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
            val sub = progress.subtitle ?: progress.episodeNumber?.let { "قسمت ${it.toPersianDigits()}" }
            Text(
                text = sub ?: "${(progress.fraction * 100).toInt().toPersianDigits()}٪ تماشا شده",
                style = MaterialTheme.typography.labelMedium,
                color = DelfanPalette.TextSecondary,
                maxLines = 1,
            )
        }
    }
}

/** Small poster card for cast members in details. */
@Composable
fun CastCard(name: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TvFocusable(
        onClick = onClick,
        modifier = modifier.width(120.dp),
        shape = RoundedCornerShape(12.dp),
        focusedScale = 1.06f,
        background = DelfanPalette.Surface,
        focusedBackground = DelfanPalette.SurfaceFocused,
        unfocusedBorder = DelfanPalette.Divider,
        focusedBorder = DelfanPalette.Accent,
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.linearGradient(listOf(DelfanPalette.Blue, DelfanPalette.BlueBright))),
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
            )
        }
    }
}
