package com.delfan.tv.data

import com.delfan.tv.domain.repository.AuthRepository
import com.delfan.tv.domain.repository.AuthResult
import com.delfan.tv.domain.repository.AuthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Offline auth implementation used only when no remote client exists. */
class UnavailableAuthRepository : AuthRepository {

    private val _state = MutableStateFlow<AuthState>(AuthState.Guest)
    override val state: StateFlow<AuthState> = _state.asStateFlow()

    private val message =
        "ورود و ثبت‌نام به سرور دلفان نیاز دارد. در حالت نمونه سرور احراز هویت متصل نیست."

    override suspend fun login(userName: String, password: String): AuthResult = AuthResult.Unavailable(message)

    override suspend fun register(userName: String, password: String): AuthResult = AuthResult.Unavailable(message)

    override suspend fun refresh(): AuthResult = AuthResult.Unavailable(message)

    override fun logout() {
        _state.value = AuthState.Guest
    }
}
