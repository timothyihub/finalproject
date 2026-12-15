package com.example.finalproject.core.di

import android.content.Context
import com.example.finalproject.core.network.NetworkClient
import com.example.finalproject.core.network.TokenManager
import com.example.finalproject.data.repository.AuthRepository
import com.example.finalproject.feature.auth.data.AuthApiService
import com.example.finalproject.feature.auth.data.repository.RemoteAuthRepository
import com.example.finalproject.feature.orders.data.repository.FakeOrderRepository

class AppContainer(context: Context) {

    val tokenManager = TokenManager(context.applicationContext)

    val networkClient = NetworkClient(tokenManager)

    private val authApiService: AuthApiService by lazy {
        networkClient.createService(AuthApiService::class.java)
    }

    val authRepository: AuthRepository by lazy {
        RemoteAuthRepository(authApiService, tokenManager)
    }

    val orderRepository by lazy {
        FakeOrderRepository()
    }
}
