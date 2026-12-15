package com.example.finalproject.feature.auth.data.repository

import com.example.finalproject.core.network.TokenManager
import com.example.finalproject.core.helper.parseErrorMessage
import com.example.finalproject.core.helper.toFailureResult
import com.example.finalproject.data.repository.AuthRepository
import com.example.finalproject.feature.auth.data.AuthApiService
import com.example.finalproject.feature.auth.data.dto.LoginRequestDto

class RemoteAuthRepository(
    private val apiService: AuthApiService,
    private val tokenManager: TokenManager
) : AuthRepository {

    override suspend fun login(email: String, password: String): Result<Unit> {
        return try {
            val response = apiService.login(
                LoginRequestDto(
                    email = email,
                    password = password
                )
            )

            if (response.isSuccessful && response.body() != null) {
                val token = response.body()!!.token
                tokenManager.saveToken(token)
                Result.success(Unit)
            } else {
                Result.failure(Exception(response.parseErrorMessage("Login failed")))
            }
        } catch (e: Exception) {
            e.toFailureResult()
        }
    }

    override suspend fun logout(): Result<Unit> {
        return try {
            apiService.logout()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tokenManager.clearToken()
        }
    }
}
