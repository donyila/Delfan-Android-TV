package com.delfan.tv.ui.components

import com.delfan.tv.common.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.SettingsRepository
import com.delfan.tv.ui.theme.DelfanPalette
import kotlinx.coroutines.CancellationException

sealed interface RemoteUiState<out T> {
    data object Loading : RemoteUiState<Nothing>
    data class Success<T>(val data: T) : RemoteUiState<T>
    data class Error(val message: String) : RemoteUiState<Nothing>
}

@Composable
fun <T> loadState(
    key: Any?,
    mode: DataMode,
    reload: Int,
    loader: suspend () -> T,
): RemoteUiState<T> {
    var state by remember(key, mode, reload) { mutableStateOf<RemoteUiState<T>>(RemoteUiState.Loading) }
    LaunchedEffect(key, mode, reload) {
        state = try {
            RemoteUiState.Success(loader())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RemoteUiState.Error(e.message ?: tr("دریافت اطلاعات ناموفق بود."))
        }
    }
    return state
}

@Composable
fun LoadingPane(mode: DataMode, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize().background(DelfanPalette.Background).padding(40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (mode == DataMode.REMOTE) tr("در حال دریافت از سرور دلفان…") else tr("در حال بارگذاری داده نمونه…"),
            style = MaterialTheme.typography.titleMedium,
            color = DelfanPalette.TextSecondary,
        )
    }
}

@Composable
fun ErrorPane(
    message: String,
    mode: DataMode,
    settings: SettingsRepository,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize().background(DelfanPalette.Background).padding(40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = if (mode == DataMode.REMOTE) tr("اتصال به سرور دلفان ناموفق بود") else tr("بارگذاری داده نمونه ناموفق بود"),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = tr(message),
                style = MaterialTheme.typography.bodyLarge,
                color = DelfanPalette.TextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvButton(text = tr("تلاش دوباره"), onClick = onRetry, style = TvButtonStyle.Primary)
                if (mode == DataMode.REMOTE) {
                    TvButton(
                        text = tr("رفتن به حالت نمونه"),
                        onClick = { settings.setDataMode(DataMode.SAMPLE) },
                    )
                }
            }
        }
    }
}
