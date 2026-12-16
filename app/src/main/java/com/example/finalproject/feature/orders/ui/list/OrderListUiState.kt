package com.example.finalproject.feature.orders.ui.list

import com.example.finalproject.feature.orders.model.Order

data class OrderListUiState(
    val isLoading: Boolean = false,
    val orders: List<Order> = emptyList(),
    val errorMessage: String? = null,
    val isRefreshing: Boolean = false
)