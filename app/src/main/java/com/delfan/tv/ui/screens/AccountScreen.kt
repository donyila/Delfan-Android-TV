package com.delfan.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.common.toPersianDigits
import com.delfan.tv.domain.model.MediaItem
import com.delfan.tv.domain.repository.AuthRepository
import com.delfan.tv.domain.repository.DelfanRepository
import com.delfan.tv.domain.repository.SettingsRepository
import com.delfan.tv.ui.components.ContinueWatchingCard
import com.delfan.tv.ui.components.PosterCard
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.TvButton
import com.delfan.tv.ui.components.TvButtonStyle
import com.delfan.tv.ui.theme.DelfanPalette

@Composable
fun AccountScreen(
    settings: SettingsRepository,
    catalog: DelfanRepository,
    auth: AuthRepository,
    onLogin: () -> Unit,
    onPlay: (mediaId: String, episodeId: String?) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
) {
    val favorites by settings.favorites.collectAsStateWithLifecycle()
    val progress by settings.watchProgress.collectAsStateWithLifecycle()
    val authState by auth.state.collectAsStateWithLifecycle()
    var message by remember { mutableStateOf<String?>(null) }

    val favoriteItems = remember(favorites) { favorites.mapNotNull { catalog.item(it) } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 40.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeading(title = "حساب کاربری", subtitle = "وضعیت حساب و اشتراک")

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(DelfanPalette.Surface)
                .border(1.dp, DelfanPalette.Divider, RoundedCornerShape(14.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = "وارد حساب کاربری نشده‌اید", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "در نسخه اصلی دلفان، ورود، ثبت‌نام و خرید اشتراک از طریق سرور انجام می‌شود. " +
                    "در این بازسازی، سرور در دسترس نیست؛ بنابراین ورود واقعی و وضعیت اشتراک فعال نیست.",
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextSecondary,
            )
            Text(
                text = "وضعیت اشتراک: فاقد اشتراک (نیازمند اتصال به سرور)",
                style = MaterialTheme.typography.labelLarge,
                color = DelfanPalette.Warning,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                TvButton(
                    text = "ورود به حساب کاربری",
                    onClick = onLogin,
                    style = TvButtonStyle.Primary,
                )
                TvButton(text = "ثبت‌نام", onClick = onLogin)
            }
            if (authState is com.delfan.tv.domain.repository.AuthState.Unavailable) {
                Text(
                    text = "وضعیت احراز هویت: سرور در دسترس نیست",
                    style = MaterialTheme.typography.labelMedium,
                    color = DelfanPalette.TextMuted,
                )
            }
        }

        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "علاقه‌مندی‌های این دستگاه",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "${favoriteItems.size.toPersianDigits()} عنوان",
                style = MaterialTheme.typography.labelMedium,
                color = DelfanPalette.TextMuted,
            )
            if (favoriteItems.isNotEmpty()) {
                TvButton(
                    text = "پاک کردن علاقه‌مندی‌ها",
                    onClick = {
                        settings.clearFavorites()
                        message = "فهرست علاقه‌مندی‌های این دستگاه پاک شد."
                    },
                    style = TvButtonStyle.Ghost,
                )
            }
        }
        if (favoriteItems.isEmpty()) {
            Text(
                text = "هنوز چیزی به علاقه‌مندی‌ها اضافه نکرده‌اید. از صفحه جزئیات هر عنوان، دکمه «افزودن به علاقه‌مندی» را انتخاب کنید. " +
                    "این فهرست فقط روی همین دستگاه ذخیره می‌شود.",
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextSecondary,
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(favoriteItems, key = { it.id }) { item ->
                    PosterCard(item = item, onClick = { onOpenItem(item) })
                }
            }
        }

        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = "آخرین بازدیدها", style = MaterialTheme.typography.titleLarge)
            if (progress.isNotEmpty()) {
                TvButton(
                    text = "پاک کردن تاریخچه",
                    onClick = {
                        settings.clearProgress()
                        message = "تاریخچه آخرین بازدیدها پاک شد."
                    },
                    style = TvButtonStyle.Ghost,
                )
            }
        }
        if (progress.isEmpty()) {
            Text(
                text = "تاریخچه تماشا خالی است. پس از پخش هر عنوان، ادامه تماشا اینجا نمایش داده می‌شود.",
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextSecondary,
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(progress, key = { it.mediaId + (it.episodeId ?: "") }) { p ->
                    ContinueWatchingCard(
                        progress = p,
                        item = catalog.item(p.mediaId),
                        onClick = { onPlay(p.mediaId, p.episodeId) },
                    )
                }
            }
        }

        message?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.Accent,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
    }
}
