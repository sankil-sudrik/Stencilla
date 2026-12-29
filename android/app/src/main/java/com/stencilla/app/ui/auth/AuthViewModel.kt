package com.stencilla.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stencilla.app.data.repository.AuthRepository
import com.stencilla.app.util.ApiErrorParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

private const val MIN_PASSWORD_LENGTH = 8  // matches the backend

data class AuthUiState(
    val isLoading: Boolean = false,
    val isAuthenticated: Boolean = false,
    val isNewAccount: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun login(email: String, password: String) =
        submit(isNewAccount = false) { authRepository.login(email, password) }

    fun register(email: String, password: String, fullName: String?) {
        if (password.length < MIN_PASSWORD_LENGTH) {
            _uiState.update { it.copy(error = "Password must be at least $MIN_PASSWORD_LENGTH characters.") }
            return
        }
        submit(isNewAccount = true) { authRepository.register(email, password, fullName) }
    }

    fun sendResetCode(email: String, onSent: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val sent = authRepository.sendResetCode(email)
            _uiState.update { it.copy(isLoading = false, error = sent.exceptionOrNull()?.let(::messageFor)) }
            if (sent.isSuccess) onSent()
        }
    }

    fun resetPassword(email: String, code: String, new: String) =
        submit(isNewAccount = false) { authRepository.resetPassword(email, code, new) }

    fun clearError() = _uiState.update { it.copy(error = null) }

    private fun submit(isNewAccount: Boolean, request: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            request().fold(
                onSuccess = {
                    _uiState.update { it.copy(isLoading = false, isAuthenticated = true, isNewAccount = isNewAccount) }
                },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, error = messageFor(e)) } },
            )
        }
    }

    private fun messageFor(e: Throwable): String = when ((e as? HttpException)?.code()) {
        400 -> "That email is already registered. Try signing in."
        401 -> "Invalid email or password."
        422 -> "Please enter a valid email address."
        else -> ApiErrorParser.parse(e)
    }
}
