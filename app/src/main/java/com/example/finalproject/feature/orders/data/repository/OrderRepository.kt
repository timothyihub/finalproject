package com.example.finalproject.feature.orders.data

import com.example.finalproject.data.model.Order

interface OrderRepository {
    suspend fun getOrders(): Result<List<Order>>
    suspend fun getOrder(orderId: String): Result<Order>
}