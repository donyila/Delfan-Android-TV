package com.delfan.tv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.delfan.tv.ui.theme.DelfanPalette

/**
 * Base focusable building block for TV. Scales up, adds a bright border and a
 * lightened background when focused so the focused item is always obvious.
 */
@Composable
fun TvFocusable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    focusedScale: Float = 1.06f,
    background: Color = DelfanPalette.Surface,
    focusedBackground: Color = DelfanPalette.SurfaceFocused,
    unfocusedBorder: Color = Color.Transparent,
    focusedBorder: Color = Color.White,
    borderWidth: Int = 2,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    onFocus: (() -> Unit)? = null,
    onFocusChange: ((Boolean) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(if (focused) focusedScale else 1f, tween(160), label = "tvScale")
    val bgState = animateColorAsState(if (focused) focusedBackground else background, tween(160), label = "tvBg")
    val borderColorState = animateColorAsState(if (focused) focusedBorder else unfocusedBorder, tween(160), label = "tvBorder")
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scaleState.value
                scaleY = scaleState.value
            }
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(bgState.value)
            .border(borderWidth.dp, borderColorState.value, shape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { state ->
                focused = state.isFocused
                onFocusChange?.invoke(state.isFocused)
                if (state.isFocused) onFocus?.invoke()
            }
            .focusProperties { canFocus = enabled }
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

enum class TvButtonStyle { Primary, Secondary, Ghost }

@Composable
fun TvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: TvButtonStyle = TvButtonStyle.Secondary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    onFocus: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(50)
    val bg = when (style) {
        TvButtonStyle.Primary -> DelfanPalette.Blue
        TvButtonStyle.Secondary -> DelfanPalette.SurfaceHigh
        TvButtonStyle.Ghost -> Color.Transparent
    }
    val focusedBg = when (style) {
        TvButtonStyle.Primary -> DelfanPalette.BlueBright
        TvButtonStyle.Secondary -> DelfanPalette.SurfaceFocused
        TvButtonStyle.Ghost -> DelfanPalette.Surface
    }
    TvFocusable(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        focusedScale = 1.06f,
        background = bg,
        focusedBackground = focusedBg,
        unfocusedBorder = if (style == TvButtonStyle.Ghost) DelfanPalette.Divider else Color.Transparent,
        focusedBorder = Color.White,
        enabled = enabled,
        focusRequester = focusRequester,
        onFocus = onFocus,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (style == TvButtonStyle.Primary) Color.White else DelfanPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Small selectable pill, used for filters, seasons and genres. */
@Composable
fun TvChip(
    text: String,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    TvFocusable(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        focusedScale = 1.07f,
        background = if (selected) DelfanPalette.Blue else DelfanPalette.Surface,
        focusedBackground = if (selected) DelfanPalette.BlueBright else DelfanPalette.SurfaceFocused,
        unfocusedBorder = if (selected) DelfanPalette.BlueBright else DelfanPalette.Divider,
        focusedBorder = Color.White,
        focusRequester = focusRequester,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
        )
    }
}

/** Circular Netflix-style action with a small always-visible label for TV clarity. */
@Composable
fun CircleActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    selectedBackground: Color = DelfanPalette.Blue,
    selectedFocusedBackground: Color = DelfanPalette.BlueBright,
    iconTint: Color = Color.White,
    selectedIconTint: Color = Color.White,
    selectedBorder: Color? = null,
    buttonTestTag: String? = null,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TvFocusable(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .then(if (buttonTestTag != null) Modifier.testTag(buttonTestTag) else Modifier),
            shape = CircleShape,
            focusedScale = 1.12f,
            background = if (selected) selectedBackground else Color(0xCC1A1A1A),
            focusedBackground = if (selected) selectedFocusedBackground else DelfanPalette.SurfaceFocused,
            unfocusedBorder = if (selected && selectedBorder != null) selectedBorder else Color.White.copy(alpha = 0.4f),
            focusedBorder = Color.White,
            enabled = enabled,
            focusRequester = focusRequester,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) selectedIconTint else iconTint,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** A rounded info label. Not focusable. */
@Composable
fun InfoBadge(text: String, color: Color = DelfanPalette.Blue, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.22f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelMedium, color = DelfanPalette.TextPrimary, maxLines = 1)
    }
}

/** Small non-focusable row helper for inline metadata. */
@Composable
fun RowScope.MetaText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = DelfanPalette.TextSecondary,
        maxLines = 1,
    )
}
