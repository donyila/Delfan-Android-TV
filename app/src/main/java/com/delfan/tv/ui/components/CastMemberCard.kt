package com.delfan.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.delfan.tv.ui.theme.DelfanPalette
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext

@Composable
fun CastMemberCard(
    name: String,
    role: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val tvdb = LocalTvdbRepository.current
    val request = remember(context, imageUrl) {
        ImageRequest.Builder(context).data(imageUrl).crossfade(true).build()
    }
    TvFocusable(
        onClick = onClick,
        modifier = modifier.width(116.dp),
        shape = RoundedCornerShape(10.dp),
        focusedScale = 1.08f,
        background = Color.Transparent,
        focusedBackground = Color.Transparent,
        unfocusedBorder = Color.Transparent,
        focusedBorder = Color.White,
        borderWidth = 3,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF3A3A3A), Color(0xFF6A6A6A)))),
                contentAlignment = Alignment.Center,
            ) {
                if (!imageUrl.isNullOrBlank()) {
                    SubcomposeAsyncImage(
                        model = request,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                        loading = { CastInitial(name) },
                        error = { CastInitial(name) },
                        success = { SubcomposeAsyncImageContent() },
                        onSuccess = { tvdb?.recordImageLoad(true) },
                        onError = { error -> tvdb?.recordImageLoad(false, error.result.throwable) },
                    )
                } else {
                    CastInitial(name)
                }
            }
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                color = DelfanPalette.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (role.isNotBlank()) {
                Text(
                    text = role,
                    style = MaterialTheme.typography.labelSmall,
                    color = DelfanPalette.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun CastInitial(name: String) {
    Text(
        text = name.trim().take(1),
        style = MaterialTheme.typography.titleLarge,
        color = Color.White,
    )
}
