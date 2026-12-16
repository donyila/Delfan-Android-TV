package com.delfan.tv.data

import com.delfan.tv.domain.repository.AuthRepository
import com.delfan.tv.domain.repository.AuthResult
import com.delfan.tv.domain.repository.AuthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The original app authenticates against the Delfan server. That server is not
 * available here, so this implementation never reports a fake success.
 */
class UnavailableAuthRepository : AuthRepository {

    private val _state = MutableStateFlow<AuthState>(AuthState.Guest)
    override val state: StateFlow<AuthState> = _state.asStateFlow()

    private val message =
        "ورود و ثبت‌نام به سرور دلفان نیاز دارد. در این نسخه سرور احراز هویت متصل نیست."

    override fun login(userName: String, password: String): AuthResult = AuthResult.Unavailable(message)

    override fun register(userName: String, password: String): AuthResult = AuthResult.Unavailable(message)
}
