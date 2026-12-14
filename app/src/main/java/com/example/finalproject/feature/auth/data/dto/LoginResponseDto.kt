package com.example.finalproject.feature.auth.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginResponseDto(
    @SerialName("access_token")
    val token: String,
    @SerialName("token_type")
    val tokenType: String? = null
)