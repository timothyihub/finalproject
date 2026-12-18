package com.example.finalproject.feature.orders.ui.list

import com.example.finalproject.feature.orders.model.Order
import com.example.finalproject.feature.orders.model.OrderStatus

data class OrderListUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val orders: List<Order> = emptyList(),
    val selectedStatus: OrderStatus? = null,
    val errorMessage: String? = null
) {
    val filteredOrders: List<Order>
        get() = if (selectedStatus == null) {
            orders
        } else {
            orders.filter { it.status == selectedStatus }
        }
}
