package com.example.finalproject.feature.auth.data

import com.example.finalproject.feature.auth.data.dto.LoginRequestDto
import com.example.finalproject.feature.auth.data.dto.LoginResponseDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApiService {

    @POST("api/auth/login")
    suspend fun login(
        @Body request: LoginRequestDto
    ): Response<LoginResponseDto>

    @POST("api/auth/logout")
    suspend fun logout(): Response<Unit>
}