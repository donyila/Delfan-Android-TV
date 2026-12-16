package com.delfan.tv.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.BuildConfig
import com.delfan.tv.R
import com.delfan.tv.domain.repository.SettingsRepository
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.TvButton
import com.delfan.tv.ui.components.TvButtonStyle
import com.delfan.tv.ui.components.TvChip
import com.delfan.tv.ui.theme.DelfanPalette

@Composable
fun SettingsScreen(settings: SettingsRepository) {
    val subtitleScale by settings.subtitleScale.collectAsStateWithLifecycle()
    val autoPlayNext by settings.autoPlayNext.collectAsStateWithLifecycle()
    var message by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 40.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeading(title = "تنظیمات", subtitle = "تنظیمات قابل استفاده بدون سرور")

        SettingsCard(title = "اندازه زیرنویس") {
            Text(
                text = "اندازه متن زیرنویس در پخش‌کننده را انتخاب کنید.",
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.85f to "کوچک", 1.0f to "متوسط", 1.25f to "بزرگ").forEach { (scale, label) ->
                    TvChip(
                        text = label,
                        selected = kotlin.math.abs(subtitleScale - scale) < 0.01f,
                        onClick = { settings.setSubtitleScale(scale) },
                    )
                }
            }
        }

        SettingsCard(title = "پخش خودکار قسمت بعد") {
            Text(
                text = "این گزینه برای پخش سریال‌ها در آینده (پس از اتصال به سرور) استفاده می‌شود.",
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvChip(
                    text = "فعال",
                    selected = autoPlayNext,
                    onClick = { settings.setAutoPlayNext(true) },
                )
                TvChip(
                    text = "غیرفعال",
                    selected = !autoPlayNext,
                    onClick = { settings.setAutoPlayNext(false) },
                )
            }
        }

        SettingsCard(title = "داده‌های محلی") {
            Text(
                text = "تاریخچه تماشا، علاقه‌مندی‌ها و جستجوهای اخیر فقط روی همین دستگاه ذخیره می‌شوند.",
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvButton(
                    text = "پاک کردن تاریخچه تماشا",
                    onClick = {
                        settings.clearProgress()
                        message = "تاریخچه تماشا پاک شد."
                    },
                )
                TvButton(
                    text = "پاک کردن علاقه‌مندی‌ها",
                    onClick = {
                        settings.clearFavorites()
                        message = "علاقه‌مندی‌ها پاک شد."
                    },
                )
                TvButton(
                    text = "پاک کردن تاریخچه جستجو",
                    onClick = {
                        settings.clearSearchHistory()
                        message = "تاریخچه جستجو پاک شد."
                    },
                )
            }
            message?.let {
                Text(text = it, style = MaterialTheme.typography.bodyMedium, color = DelfanPalette.Accent)
            }
        }

        SettingsCard(title = "زبان") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TvChip(text = "فارسی", selected = true, onClick = {})
                Text(
                    text = "زبان رابط کاربری فارسی و راست‌به‌چپ است. تغییر زبان در این نسخه پشتیبانی نمی‌شود.",
                    style = MaterialTheme.typography.labelMedium,
                    color = DelfanPalette.TextMuted,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(DelfanPalette.Surface)
                .border(1.dp, DelfanPalette.Divider, RoundedCornerShape(14.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(
                    painter = painterResource(R.drawable.ic_delfan_logo),
                    contentDescription = null,
                    modifier = Modifier.size(42.dp),
                )
                Column {
                    Text(text = "درباره دلفان", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "نسخه ${BuildConfig.VERSION_NAME} — بازسازی بومی برای Android TV",
                        style = MaterialTheme.typography.labelMedium,
                        color = DelfanPalette.TextSecondary,
                    )
                }
            }
            Text(
                text = "این برنامه یک بازسازی مستقل برای تلویزیون است که بر پایه تحلیل بسته اصلی دلفان ساخته شده است. " +
                    "در این نسخه هیچ سرور، حساب کاربری یا پخش واقعی متصل نیست و همه عنوان‌ها داده نمونه هستند.",
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextSecondary,
            )
            Text(
                text = "فونت فارسی: وزیر (از دارایی‌های بسته اصلی) • ویدیوی نمونه: کلیپ کوتاه نمونه از samplelib.com • " +
                    "پخش‌کننده: AndroidX Media3 (ExoPlayer)",
                style = MaterialTheme.typography.labelMedium,
                color = DelfanPalette.TextMuted,
            )
            Text(
                text = "بسته اصلی: com.delfan.madp نسخه ۱ — نام برنامه: دلفان",
                style = MaterialTheme.typography.labelMedium,
                color = DelfanPalette.TextMuted,
            )
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DelfanPalette.Surface)
            .border(1.dp, DelfanPalette.Divider, RoundedCornerShape(14.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}
