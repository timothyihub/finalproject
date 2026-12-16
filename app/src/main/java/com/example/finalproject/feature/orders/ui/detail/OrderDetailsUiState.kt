package com.example.finalproject.feature.orders.ui.detail

import com.example.finalproject.feature.orders.model.Order

data class OrderDetailsUiState(
    val orderId: String = "",
    val order: Order? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isRefreshing: Boolean = false
)