package com.example.finalproject.feature.orders.ui.log

import com.example.finalproject.feature.orders.model.OrderActivityLog

data class OrderActivityLogUiState(
    val orderId: String = "",
    val isLoading: Boolean = false,
    val orderActivityLog: List<OrderActivityLog> = emptyList(),
    val errorMessage: String? = null,
    val isRefreshing: Boolean = false
)
