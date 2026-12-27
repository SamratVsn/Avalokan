/*
 * Copyright (C) 2026 Samrat Parajuli
 *
 * This file is part of Avalokan.
 *
 * Avalokan is free software: you can redistribute it and/or modify it under
 * the terms of the GNU Affero General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version.
 *
 * Avalokan is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR
 * A PARTICULAR PURPOSE. See the GNU Affero General Public License for more
 * details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with Avalokan. If not, see <https://www.gnu.org/licenses/>.
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.example.avalokan.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.avalokan.data.auth.AccountInfo
import com.example.avalokan.data.auth.AuthRepository
import com.example.avalokan.data.auth.AuthResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SecurityUiState(
    val account: AccountInfo? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
)

@HiltViewModel
class SecurityViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {
    private val account: StateFlow<AccountInfo?> = authRepository.accountInfo
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _isLoading = MutableStateFlow(false)
    private val _error = MutableStateFlow<String?>(null)
    private val _notice = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SecurityUiState> = combine(
        account, _isLoading, _error, _notice
    ) { accountInfo, loading, error, notice ->
        SecurityUiState(account = accountInfo, isLoading = loading, error = error, notice = notice)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SecurityUiState())

    fun clearFeedback() {
        _error.value = null
        _notice.value = null
    }

    fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
        onSuccess: () -> Unit = {},
    ) {
        if (_isLoading.value) return
        if (newPassword != confirmPassword) {
            _error.value = "New passwords don’t match."
            _notice.value = null
            return
        }
        if (currentPassword.isEmpty()) {
            _error.value = "Enter your current password."
            _notice.value = null
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            _notice.value = null
            val result = authRepository.changePassword(currentPassword, newPassword)
            _isLoading.value = false
            when (result) {
                AuthResult.Success -> {
                    _notice.value = "Password updated. Use your new password next time you sign in."
                    onSuccess()
                }
                is AuthResult.Error -> _error.value = result.message
            }
        }
    }

    fun sendPasswordReset() {
        if (_isLoading.value) return
        viewModelScope.launch {
            val email = authRepository.accountInfo.first()?.email
            if (email.isNullOrBlank()) {
                _error.value = "This account has no email address."
                _notice.value = null
                return@launch
            }
            _isLoading.value = true
            _error.value = null
            _notice.value = null
            val result = authRepository.sendPasswordResetEmail(email)
            _isLoading.value = false
            when (result) {
                AuthResult.Success -> _notice.value =
                    "If an account exists for $email, a password reset link is on its way."
                is AuthResult.Error -> _error.value = result.message
            }
        }
    }

    fun sendVerificationEmail() {
        if (_isLoading.value) return
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            _notice.value = null
            val result = authRepository.sendVerificationEmail()
            _isLoading.value = false
            when (result) {
                AuthResult.Success -> _notice.value =
                    "Verification email sent. Open the link in your inbox to verify your address."
                is AuthResult.Error -> _error.value = result.message
            }
        }
    }
}
