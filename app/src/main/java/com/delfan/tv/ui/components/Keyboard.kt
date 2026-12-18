package com.delfan.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.delfan.tv.common.tr
import com.delfan.tv.ui.theme.DelfanPalette

enum class KeyboardLanguage { PERSIAN, ENGLISH }

private val persianLetterRows = listOf(
    listOf("ا", "ب", "پ", "ت", "ث", "ج", "چ", "ح"),
    listOf("خ", "د", "ذ", "ر", "ز", "ژ", "س", "ش"),
    listOf("ص", "ض", "ط", "ظ", "ع", "غ", "ف", "ق"),
    listOf("ک", "گ", "ل", "م", "ن", "و", "ه", "ی"),
    listOf("۰", "۱", "۲", "۳", "۴"),
    listOf("۵", "۶", "۷", "۸", "۹"),
)

private val englishLetterRows = listOf(
    listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"),
    listOf("A", "S", "D", "F", "G", "H", "J", "K", "L"),
    listOf("Z", "X", "C", "V", "B", "N", "M"),
)

/**
 * Fully D-pad driven on-screen keyboard with Persian and English layouts.
 * No physical keyboard or touch screen is required.
 */
@Composable
fun OnScreenKeyboard(
    onKey: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    onDone: (() -> Unit)? = null,
    firstFocus: FocusRequester? = null,
    language: KeyboardLanguage = KeyboardLanguage.PERSIAN,
) {
    val rows = if (language == KeyboardLanguage.ENGLISH) englishLetterRows else persianLetterRows
    val keyWidth = if (language == KeyboardLanguage.ENGLISH) 42.dp else 42.dp
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        rows.forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEachIndexed { index, key ->
                    TvKey(
                        label = key,
                        modifier = Modifier.width(keyWidth),
                        focusRequester = if (rowIndex == 0 && index == 0) firstFocus else null,
                        onClick = { onKey(key) },
                    )
                }
            }
        }
        val englishKeys = language == KeyboardLanguage.ENGLISH
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvKey(
                label = if (englishKeys) "Space" else tr("فاصله"),
                modifier = Modifier.width(84.dp),
                onClick = { onKey(" ") },
            )
            TvKey(
                label = if (englishKeys) "Backspace" else tr("حذف"),
                modifier = Modifier.width(if (englishKeys) 92.dp else 72.dp),
                onClick = onBackspace,
            )
            TvKey(
                label = if (englishKeys) "Clear" else tr("پاک کردن"),
                modifier = Modifier.width(if (englishKeys) 80.dp else 104.dp),
                onClick = onClear,
            )
            if (onDone != null) {
                TvKey(
                    label = if (englishKeys) "Done" else tr("تأیید"),
                    modifier = Modifier.width(80.dp),
                    highlighted = true,
                    onClick = onDone,
                )
            }
        }
    }
}

@Composable
fun TvKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    focusRequester: FocusRequester? = null,
) {
    TvFocusable(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(8.dp),
        focusedScale = 1.08f,
        background = if (highlighted) DelfanPalette.Blue else DelfanPalette.SurfaceHigh,
        focusedBackground = if (highlighted) DelfanPalette.BlueBright else DelfanPalette.Accent,
        unfocusedBorder = DelfanPalette.Divider,
        focusedBorder = Color.White,
        focusRequester = focusRequester,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            maxLines = 1,
        )
    }
}

/** Read-only text field; pressing OK opens the on-screen keyboard. */
@Composable
fun TvTextField(
    label: String,
    value: String,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    focusRequester: FocusRequester? = null,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = DelfanPalette.TextSecondary)
        TvFocusable(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(10.dp),
            focusedScale = 1.02f,
            background = DelfanPalette.Surface,
            focusedBackground = DelfanPalette.SurfaceFocused,
            unfocusedBorder = if (active) DelfanPalette.Accent else DelfanPalette.Divider,
            focusedBorder = DelfanPalette.Accent,
            focusRequester = focusRequester,
        ) {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                Text(
                    text = value.ifEmpty { placeholder },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (value.isEmpty()) DelfanPalette.TextMuted else DelfanPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Search/query display box. */
@Composable
fun QueryDisplay(query: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(DelfanPalette.Surface)
            .border(1.dp, DelfanPalette.Divider, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = query.ifEmpty { tr("نام فیلم، سریال یا بازیگر را جستجو کنید…") },
            style = MaterialTheme.typography.bodyLarge,
            color = if (query.isEmpty()) DelfanPalette.TextMuted else DelfanPalette.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
