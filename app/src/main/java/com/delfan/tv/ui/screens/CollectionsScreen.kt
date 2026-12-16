package com.delfan.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.delfan.tv.common.toPersianDigits
import com.delfan.tv.domain.model.Collection
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.TvFocusable
import com.delfan.tv.ui.theme.DelfanPalette

private val collectionGradients = listOf(
    listOf(Color(0xFF013C6E), Color(0xFF29B6F6)),
    listOf(Color(0xFF3A1C71), Color(0xFFD76D77)),
    listOf(Color(0xFF134E5E), Color(0xFF71B280)),
    listOf(Color(0xFF41295A), Color(0xFF2F0743)),
)

@Composable
fun CollectionsScreen(
    collections: List<Collection>,
    onOpenCollection: (Collection) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 300.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background),
        contentPadding = PaddingValues(horizontal = 40.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ScreenHeading(
                title = "کالکشن‌ها",
                subtitle = "مجموعه‌های منتخب دلفان",
            )
        }
        items(collections, key = { it.id }) { collection ->
            val index = collections.indexOf(collection)
            CollectionCard(
                collection = collection,
                gradient = collectionGradients[index.mod(collectionGradients.size)],
                onClick = { onOpenCollection(collection) },
            )
        }
    }
}

@Composable
private fun CollectionCard(
    collection: Collection,
    gradient: List<Color>,
    onClick: () -> Unit,
) {
    TvFocusable(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(4.dp),
        shape = RoundedCornerShape(16.dp),
        focusedScale = 1.05f,
        background = DelfanPalette.Surface,
        focusedBackground = DelfanPalette.Blue,
        unfocusedBorder = DelfanPalette.Divider,
        focusedBorder = DelfanPalette.Accent,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(gradient))
                .padding(horizontal = 20.dp, vertical = 22.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = collection.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
                Text(
                    text = collection.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${collection.itemIds.size.toPersianDigits()} عنوان",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.75f),
                )
            }
        }
    }
}

@Composable
fun CollectionDetailScreen(
    collection: Collection?,
    items: List<MediaItem>,
    onOpenItem: (MediaItem) -> Unit,
) {
    CatalogScreen(
        title = collection?.title ?: "کالکشن",
        items = items,
        genres = emptyList(),
        onOpenItem = onOpenItem,
        subtitle = collection?.description,
    )
}
