package com.example.finalproject.ui.login

data class LoginUiState (
    val email: String = "",
    val password: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val formError: String? = null,
    val isLoginSuccess: Boolean = false,
    val isLoading: Boolean = false
)