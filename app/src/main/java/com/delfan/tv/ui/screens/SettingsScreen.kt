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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.delfan.tv.AppContainer
import com.delfan.tv.BuildConfig
import com.delfan.tv.common.toPersianDigits
import com.delfan.tv.R
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.SettingsRepository
import com.delfan.tv.data.tvdb.formatDiagnosticsTime
import com.delfan.tv.data.tvdb.toReport
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.TvButton
import com.delfan.tv.ui.components.TvButtonStyle
import com.delfan.tv.ui.components.TvChip
import com.delfan.tv.ui.theme.DelfanPalette

@Composable
fun SettingsScreen(settings: SettingsRepository, container: AppContainer) {
    val subtitleScale by settings.subtitleScale.collectAsStateWithLifecycle()
    val autoPlayNext by settings.autoPlayNext.collectAsStateWithLifecycle()
    val mode by settings.dataMode.collectAsStateWithLifecycle()
    val insecureAllowed by settings.insecureLoginAllowed.collectAsStateWithLifecycle()
    val showEnglishTitles by settings.showEnglishTitles.collectAsStateWithLifecycle()
    val tvdbDiag by container.tvdb.diagnostics.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    var reportCopied by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 40.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeading(title = "تنظیمات", subtitle = "ترجیح‌های پخش، داده و حساب")

        SettingsCard(title = "حالت داده") {
            Text(
                text = "«سرور دلفان» داده‌ها را از API اصلی دریافت می‌کند. «نمونه آفلاین» از داده‌های نمایشی داخل برنامه استفاده می‌کند و هیچ درخواست شبکه‌ای نمی‌فرستد.",
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvChip(
                    text = "سرور دلفان",
                    selected = mode == DataMode.REMOTE,
                    onClick = { settings.setDataMode(DataMode.REMOTE) },
                )
                TvChip(
                    text = "نمونه آفلاین",
                    selected = mode == DataMode.SAMPLE,
                    onClick = { settings.setDataMode(DataMode.SAMPLE) },
                )
            }
        }

        SettingsCard(title = "وضعیت TVDB") {
            val authLabel = when (tvdbDiag.authenticated) {
                true -> "موفق"
                false -> "ناموفق"
                null -> "هنوز تلاش نشده"
            }
            val lastSuccess = tvdbDiag.lastSuccessAt?.let { formatDiagnosticsTime(it) }
                ?: "هنوز موفقیتی ثبت نشده"
            Text(
                text = if (tvdbDiag.enabled) {
                    "TVDB فعال است. کلید و توکن نمایش داده نمی‌شوند."
                } else {
                    "TVDB غیرفعال است: کلید TVDB در زمان ساخت APK تنظیم نشده است."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (tvdbDiag.enabled) DelfanPalette.TextSecondary else DelfanPalette.Warning,
            )
            Text(
                text = "احراز هویت: $authLabel • آخرین موفقیت: $lastSuccess\n" +
                    "ورود: ${tvdbDiag.authSuccesses.toPersianDigits()} موفق / ${tvdbDiag.authFailures.toPersianDigits()} خطا • " +
                    "جست‌وجو: ${tvdbDiag.searchSuccesses.toPersianDigits()} موفق / ${tvdbDiag.searchFailures.toPersianDigits()} خطا • " +
                    "اطلاعات کامل: ${tvdbDiag.extendedSuccesses.toPersianDigits()} موفق / ${tvdbDiag.extendedFailures.toPersianDigits()} خطا",
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextPrimary,
            )
            Text(
                text = "عناوین بررسی‌شده: ${tvdbDiag.attemptedTitles.toPersianDigits()} • " +
                    "تطبیق‌یافته: ${tvdbDiag.matchedTitles.toPersianDigits()} • " +
                    "بدون تطبیق: ${tvdbDiag.failedTitles.toPersianDigits()}\n" +
                    "دارای Poster: ${tvdbDiag.titlesWithPoster.toPersianDigits()} • " +
                    "Backdrop: ${tvdbDiag.titlesWithBackdrop.toPersianDigits()} • " +
                    "Logo: ${tvdbDiag.titlesWithLogo.toPersianDigits()}",
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextPrimary,
            )
            Text(
                text = "تصاویر: دریافت ${tvdbDiag.imageFetchSuccesses.toPersianDigits()} / خطا ${tvdbDiag.imageFetchFailures.toPersianDigits()} • " +
                    "Decode ${tvdbDiag.imageDecodeSuccesses.toPersianDigits()} / خطا ${tvdbDiag.imageDecodeFailures.toPersianDigits()}\n" +
                    "نمایش موفق: ${tvdbDiag.imageLoadSuccesses.toPersianDigits()} • " +
                    "نمایش ناموفق: ${tvdbDiag.imageLoadFailures.toPersianDigits()} • " +
                    "لغو‌شده: ${tvdbDiag.imageCancelled.toPersianDigits()}",
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextPrimary,
            )
            Text(
                text = "آخرین خطای TVDB: ${tvdbDiag.lastTvdbError ?: "ندارد"}\n" +
                    "آخرین خطای Coil: ${tvdbDiag.lastImageError ?: "ندارد"}",
                style = MaterialTheme.typography.labelMedium,
                color = if (tvdbDiag.lastTvdbError != null || tvdbDiag.lastImageError != null) {
                    DelfanPalette.Warning
                } else {
                    DelfanPalette.TextMuted
                },
            )
            tvdbDiag.lastResult?.let {
                Text(
                    text = "آخرین نتیجه: $it",
                    style = MaterialTheme.typography.labelMedium,
                    color = DelfanPalette.TextMuted,
                )
            }
            TvButton(
                text = if (reportCopied) "گزارش کپی شد" else "کپی گزارش تشخیصی",
                onClick = {
                    val report = tvdbDiag.toReport(BuildConfig.VERSION_NAME)
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(
                        ClipData.newPlainText("Delfan TVDB diagnostics", report)
                    )
                    reportCopied = true
                },
            )
            Text(
                text = "گزارش شامل کلید، توکن یا نشانی کامل تصویر نیست.",
                style = MaterialTheme.typography.labelMedium,
                color = DelfanPalette.TextMuted,
            )
        }

        SettingsCard(title = "امنیت ورود (HTTP)") {
            Text(
                text = "نشانی سرور: ${container.endpointSummary()}\n" +
                    "سرور اصلی دلفان فقط HTTP است. رمز عبور و توکن روی HTTP رمزنگاری نمی‌شوند و ممکن است در شبکه خوانده شوند. " +
                    "به‌صورت پیش‌فرض ارسال رمز و توکن روی HTTP مسدود است.",
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.Warning,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvChip(
                    text = "غیرفعال (پیش‌فرض امن)",
                    selected = !insecureAllowed,
                    onClick = { settings.setInsecureLoginAllowed(false) },
                )
                TvChip(
                    text = "فعال — ریسک را می‌دانم و اجازه می‌دهم",
                    selected = insecureAllowed,
                    onClick = { settings.setInsecureLoginAllowed(true) },
                )
            }
        }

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
                text = "این ترجیح برای پخش پیوسته قسمت‌های سریال ذخیره می‌شود.",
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

        SettingsCard(title = "زبان عنوان‌ها") {
            Text(
                text = "حالت خاموش: عنوان فارسی یا عنوان دریافتی از API دلفان. حالت روشن: عنوان انگلیسی معتبر در صورت وجود (از TVDB یا متادیتای دلفان).",
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.TextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvChip(
                    text = "خاموش",
                    selected = !showEnglishTitles,
                    onClick = { settings.setShowEnglishTitles(false) },
                )
                TvChip(
                    text = "تغییر عناوین به انگلیسی",
                    selected = showEnglishTitles,
                    onClick = { settings.setShowEnglishTitles(true) },
                )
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
                text = if (mode == DataMode.REMOTE) {
                    "این برنامه یک بازسازی مستقل برای تلویزیون است. در حالت سرور دلفان، فهرست، جزئیات، جستجو، مجموعه‌ها و ژانرها از API اصلی دریافت می‌شوند. " +
                        "پخش فقط وقتی مجاز است که سرور StatePlay را T برگرداند؛ این برنامه محدودیت سرور را دور نمی‌زند."
                } else {
                    "این برنامه یک بازسازی مستقل برای تلویزیون است. حالت نمونه آفلاین فعال است و همه عنوان‌ها و ویدیوها داده نمایشی هستند."
                },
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
