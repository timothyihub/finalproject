package com.example.finalproject.feature.orders.ui.detail

import com.example.finalproject.data.model.Order

data class OrderDetailsUiState(
    val orderId: String = "",
    val order: Order? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)