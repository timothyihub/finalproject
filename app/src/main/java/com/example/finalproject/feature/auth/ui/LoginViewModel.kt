package com.example.finalproject.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.finalproject.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch


class LoginViewModel(private val authRepository: AuthRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(newEmail: String) {
        _uiState.update {
            it.copy(
                email = newEmail, emailError = null, formError = null, isLoginSuccess = false
            )
        }
    }

    fun onPasswordChange(newPassword: String) {
        _uiState.update {
            it.copy(
                password = newPassword,
                passwordError = null,
                formError = null,
                isLoginSuccess = false
            )
        }
    }

    fun onLoginClick() {
        val current = _uiState.value
        if (current.isLoading) return

        val emailError = when {
            current.email.isBlank() -> "Email is required"
            "@" !in current.email -> "Enter a valid email address"
            else -> null
        }
        val passwordError = when {
            current.password.isBlank() -> "Password is required"
            current.password.length < 8 -> "Password must be at least 8 characters"
            else -> null
        }

        if (emailError != null || passwordError != null) {
            _uiState.update {
                it.copy(
                    emailError = emailError, passwordError = passwordError, isLoginSuccess = false
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    emailError = null,
                    passwordError = null,
                    formError = null,
                    isLoading = true,
                    isLoginSuccess = false
                )
            }

            val result = authRepository.login(current.email, current.password)

            result.onSuccess {
                _uiState.update {
                    it.copy(
                        isLoading = false, isLoginSuccess = true
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        formError = error.message ?: "Unable to sign in",
                        isLoginSuccess = false
                    )
                }
            }
        }
    }
}

class LoginViewModelFactory(
    private val authRepository: AuthRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LoginViewModel::class.java)) {
            return LoginViewModel(authRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}