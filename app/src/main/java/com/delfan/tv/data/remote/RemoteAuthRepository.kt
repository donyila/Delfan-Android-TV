package com.delfan.tv.data.remote

import com.delfan.tv.domain.repository.AuthRepository
import com.delfan.tv.domain.repository.AuthResult
import com.delfan.tv.domain.repository.AuthState
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class RemoteAuthRepository(
    private val client: DelfanApiClient,
    private val store: SecureSessionStore,
    private val settings: SettingsRepository,
) : AuthRepository {

    private val _state = MutableStateFlow<AuthState>(AuthState.Loading)
    override val state: StateFlow<AuthState> = _state.asStateFlow()

    private fun isSecureTransport(): Boolean {
        // The original backend is HTTP-only; HTTPS is accepted if the endpoint is overridden.
        return false
    }

    private fun insecureBlockedMessage(): String =
        "سرور اصلی دلفان فقط HTTP است و ارسال رمز روی HTTP ناامن است. " +
            "برای فعال‌کردن ورود، ابتدا در تنظیمات گزینه «اجازه ورود روی HTTP» را روشن کنید."

    private fun credentialsMayBeSent(): Boolean = settings.insecureLoginAllowed.value

    suspend fun restore() = withContext(Dispatchers.IO) {
        if (settings.dataMode.value == DataMode.SAMPLE) {
            _state.value = AuthState.Unavailable("در حالت نمونه، ورود به سرور غیرفعال است.")
            return@withContext
        }
        val stored = store.load()
        if (stored == null) runCatching { client.resetSession() }
        _state.value = if (stored != null) {
            AuthState.Authenticated(
                userName = stored.userName,
                displayName = stored.displayName,
                subscriptionStatus = stored.subscriptionStatus,
                subscriptionActive = stored.subscriptionActive,
            )
        } else {
            AuthState.Guest
        }
    }

    override suspend fun login(userName: String, password: String): AuthResult {
        if (settings.dataMode.value == DataMode.SAMPLE) {
            return AuthResult.Unavailable("در حالت نمونه، ورود به سرور غیرفعال است.")
        }
        if (userName.isBlank() || password.isBlank()) {
            return AuthResult.InvalidCredentials("شماره موبایل و رمز عبور را وارد کنید.")
        }
        if (!credentialsMayBeSent()) return AuthResult.Error(insecureBlockedMessage())
        return try {
            val raw = client.login(userName.trim(), password)
            val info = DtoParser.loginInfo(raw)
            if (info.login.equals("T", ignoreCase = true)) {
                val token = info.token.ifBlank { error("missing token") }
                store.save(
                    StoredSession(
                        userName = info.userName.ifBlank { userName.trim() },
                        token = token,
                        displayName = info.displayName.ifBlank { null },
                        subscriptionStatus = info.subscriptionStatus.ifBlank { null },
                        subscriptionActive = info.subscriptionActive,
                    )
                )
                client.resetSession()
                _state.value = AuthState.Authenticated(
                    userName = info.userName.ifBlank { userName.trim() },
                    displayName = info.displayName.ifBlank { null },
                    subscriptionStatus = info.subscriptionStatus.ifBlank { null },
                    subscriptionActive = info.subscriptionActive,
                    message = info.message.ifBlank { null },
                )
                AuthResult.Success(info.message.ifBlank { "ورود موفق بود." })
            } else {
                val msg = info.message.ifBlank { "نام کاربری یا رمز ورود اشتباه است." }
                _state.value = AuthState.Error(msg)
                AuthResult.InvalidCredentials(msg)
            }
        } catch (e: DelfanApiException) {
            val msg = e.message ?: "ورود ناموفق بود."
            _state.value = AuthState.Error(msg)
            AuthResult.Error(msg)
        } catch (e: Exception) {
            val msg = "ورود ناموفق بود."
            _state.value = AuthState.Error(msg)
            AuthResult.Error(msg)
        }
    }

    override suspend fun register(userName: String, password: String): AuthResult {
        if (settings.dataMode.value == DataMode.SAMPLE) {
            return AuthResult.Unavailable("در حالت نمونه، ثبت‌نام در سرور غیرفعال است.")
        }
        if (userName.isBlank() || password.isBlank()) {
            return AuthResult.InvalidCredentials("شماره موبایل و رمز عبور را وارد کنید.")
        }
        if (userName.trim().length != 11 || !userName.trim().all { it.isDigit() }) {
            return AuthResult.Error("نام کاربری باید شماره موبایل ۱۱ رقمی باشد.")
        }
        if (!credentialsMayBeSent()) return AuthResult.Error(insecureBlockedMessage())
        return try {
            val raw = client.register(userName.trim(), password)
            val info = DtoParser.loginInfo(raw)
            if (info.login.equals("T", ignoreCase = true) && info.token.isNotBlank()) {
                store.save(
                    StoredSession(
                        userName = info.userName.ifBlank { userName.trim() },
                        token = info.token,
                        displayName = info.displayName.ifBlank { null },
                        subscriptionStatus = info.subscriptionStatus.ifBlank { null },
                        subscriptionActive = info.subscriptionActive,
                    )
                )
                client.resetSession()
                _state.value = AuthState.Authenticated(
                    userName = info.userName.ifBlank { userName.trim() },
                    displayName = info.displayName.ifBlank { null },
                    subscriptionStatus = info.subscriptionStatus.ifBlank { null },
                    subscriptionActive = info.subscriptionActive,
                )
                AuthResult.Success(info.message.ifBlank { "ثبت‌نام انجام شد." })
            } else {
                val msg = info.message.ifBlank { "ثبت‌نام انجام نشد. کد تأیید پیامک‌شده را بررسی کنید." }
                AuthResult.Error(msg)
            }
        } catch (e: DelfanApiException) {
            AuthResult.Error(e.message ?: "ثبت‌نام ناموفق بود.")
        } catch (e: Exception) {
            AuthResult.Error("ثبت‌نام ناموفق بود.")
        }
    }

    override suspend fun refresh(): AuthResult = withContext(Dispatchers.IO) {
        if (settings.dataMode.value == DataMode.SAMPLE) {
            return@withContext AuthResult.Unavailable("در حالت نمونه، حساب سرور فعال نیست.")
        }
        val stored = store.load() ?: return@withContext AuthResult.InvalidCredentials("وارد حساب کاربری نشده‌اید.")
        if (!credentialsMayBeSent()) return@withContext AuthResult.Error(insecureBlockedMessage())
        try {
            val raw = client.refreshAccount(stored.userName, stored.token)
            val info = DtoParser.loginInfo(raw)
            if (info.login.equals("F", ignoreCase = true)) {
                store.clear()
                client.resetSession()
                _state.value = AuthState.Guest
                AuthResult.InvalidCredentials(info.message.ifBlank { "نشست شما منقضی شده است. دوباره وارد شوید." })
            } else {
                val updated = stored.copy(
                    displayName = info.displayName.ifBlank { stored.displayName },
                    subscriptionStatus = info.subscriptionStatus.ifBlank { stored.subscriptionStatus },
                    subscriptionActive = info.subscriptionActive,
                )
                store.save(updated)
                _state.value = AuthState.Authenticated(
                    userName = updated.userName,
                    displayName = updated.displayName,
                    subscriptionStatus = updated.subscriptionStatus,
                    subscriptionActive = updated.subscriptionActive,
                )
                AuthResult.Success("وضعیت حساب به‌روز شد.")
            }
        } catch (e: DelfanApiException) {
            AuthResult.Error(e.message ?: "به‌روزرسانی حساب ناموفق بود.")
        } catch (e: Exception) {
            AuthResult.Error("به‌روزرسانی حساب ناموفق بود.")
        }
    }

    override fun logout() {
        store.clear()
        runCatching { kotlinx.coroutines.runBlocking { client.resetSession() } }
        _state.value = AuthState.Guest
    }
}
