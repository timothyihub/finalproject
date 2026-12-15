package com.example.finalproject.core.network

import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(
    private val tokenManager: TokenManager
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val token = tokenManager.getToken()

        // 1. Attach Bearer token if available
        val requestToSend = if (!token.isNullOrBlank()) {
            originalRequest.newBuilder()
                .addHeader("Authorization", "Bearer $token")
                .build()
        } else {
            originalRequest
        }

        // 2. Send the request and inspect the response
        val response = chain.proceed(requestToSend)

        // 3. Handle 401 expired/invalid token (ignore 401 from login endpoint itself)
        val isLoginRequest = originalRequest.url.encodedPath.endsWith("/api/auth/login")
        if (response.code == 401 && !isLoginRequest) {
            tokenManager.onSessionExpired()
        }

        return response
    }
}
