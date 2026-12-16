package com.delfan.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.delfan.tv.domain.repository.AuthRepository
import com.delfan.tv.domain.repository.AuthResult
import com.delfan.tv.ui.components.OnScreenKeyboard
import com.delfan.tv.ui.components.ScreenHeading
import com.delfan.tv.ui.components.TvButton
import com.delfan.tv.ui.components.TvButtonStyle
import com.delfan.tv.ui.components.TvTextField
import com.delfan.tv.ui.theme.DelfanPalette
import kotlinx.coroutines.delay

private enum class LoginField { USERNAME, PASSWORD }

/**
 * Login UI reconstructed from the original activity_login screen.
 * There is no auth server in this build, so submit shows a clear unavailable
 * state and never fakes a successful login.
 */
@Composable
fun LoginScreen(
    auth: AuthRepository,
    onBack: () -> Unit,
) {
    var userName by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var activeField by remember { mutableStateOf<LoginField?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val usernameFocus = remember { FocusRequester() }
    val keyboardFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(150)
        runCatching { usernameFocus.requestFocus() }
    }
    LaunchedEffect(activeField) {
        if (activeField != null) {
            delay(100)
            runCatching { keyboardFocus.requestFocus() }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background)
            .padding(horizontal = 36.dp, vertical = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TvButton(
                text = "بازگشت",
                onClick = onBack,
                style = TvButtonStyle.Ghost,
                icon = Icons.AutoMirrored.Filled.ArrowBack,
            )
            ScreenHeading(
                title = "ورود به حساب کاربری",
                subtitle = "برای ورود، شماره موبایل و رمز عبور خود را وارد کنید",
            )
            Text(
                text = "توجه: سرور احراز هویت دلفان در این نسخه متصل نیست. فرم زیر برای نمایش رابط کاربری است و ورود واقعی انجام نمی‌شود.",
                style = MaterialTheme.typography.bodyMedium,
                color = DelfanPalette.Warning,
            )
            TvTextField(
                label = "شماره موبایل یا نام کاربری",
                value = userName,
                placeholder = "مثلاً ۰۹۱۲۳۴۵۶۷۸۹",
                active = activeField == LoginField.USERNAME,
                onClick = { activeField = LoginField.USERNAME },
                focusRequester = usernameFocus,
            )
            TvTextField(
                label = "رمز ورود",
                value = password,
                placeholder = "رمز عبور",
                active = activeField == LoginField.PASSWORD,
                onClick = { activeField = LoginField.PASSWORD },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvButton(
                    text = "ورود",
                    onClick = {
                        message = when (
                            val result = auth.login(userName.trim(), password)
                        ) {
                            is AuthResult.Unavailable -> result.message
                        }
                        activeField = null
                    },
                    style = TvButtonStyle.Primary,
                )
                TvButton(
                    text = "ثبت‌نام",
                    onClick = {
                        message = when (
                            val result = auth.register(userName.trim(), password)
                        ) {
                            is AuthResult.Unavailable -> result.message
                        }
                        activeField = null
                    },
                )
            }
            message?.let { text ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(DelfanPalette.Surface)
                        .border(1.dp, DelfanPalette.Warning.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(14.dp),
                ) {
                    Text(text = text, style = MaterialTheme.typography.bodyLarge, color = DelfanPalette.TextPrimary)
                }
            }
            Text(
                text = "رمز عبور خود را فراموش کرده‌اید؟ بازیابی رمز نیز به سرور دلفان نیاز دارد.",
                style = MaterialTheme.typography.labelMedium,
                color = DelfanPalette.TextMuted,
            )
        }

        if (activeField != null) {
            Column(
                modifier = Modifier
                    .width(370.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DelfanPalette.BackgroundSoft)
                    .border(1.dp, DelfanPalette.Divider, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (activeField == LoginField.USERNAME) "ورود شماره موبایل" else "ورود رمز عبور",
                    style = MaterialTheme.typography.titleMedium,
                )
                val current = if (activeField == LoginField.USERNAME) userName else password
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DelfanPalette.Surface)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = if (activeField == LoginField.PASSWORD) "•".repeat(current.length) else current,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                OnScreenKeyboard(
                    onKey = { key ->
                        if (activeField == LoginField.USERNAME) {
                            if (userName.length < 20) userName += key
                        } else {
                            if (password.length < 24) password += key
                        }
                    },
                    onBackspace = {
                        if (activeField == LoginField.USERNAME) userName = userName.dropLast(1)
                        else password = password.dropLast(1)
                    },
                    onClear = {
                        if (activeField == LoginField.USERNAME) userName = ""
                        else password = ""
                    },
                    onDone = { activeField = null },
                    firstFocus = keyboardFocus,
                )
            }
        }
    }
}
